package com.contoh.editor.media

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import com.contoh.editor.domain.Project
import com.contoh.editor.domain.ResolvedAudioLayer
import com.contoh.editor.domain.TimelineClock
import com.contoh.editor.domain.TimelineEngine
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Mixer audio multi-track tersinkronisasi untuk Preview real-time.
 * Menjalankan track audio aktif (klip video + musik/voiceover/TTS) dengan
 * windowed slot allocation (maksimal 4 slot aktif/pre-warm) agar tidak membanjiri decoder.
 */
@OptIn(UnstableApi::class)
class MultiAudioSyncMixer(
    private val context: Context,
    private val clock: TimelineClock,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val players = ConcurrentHashMap<String, AudioSlot>()

    @Volatile
    private var currentProject: Project? = null

    @Volatile
    private var released = false

    private class AudioSlot(
        val id: String,
        val signature: String,
        val player: ExoPlayer,
        var lastSpeed: Float = 1.0f,
        var lastSeekWallMs: Long = 0L,
    )

    private val syncTick = object : Runnable {
        override fun run() {
            if (released || !clock.isPlaying) return
            syncAt(clock.currentPositionMs(), playing = true)
            mainHandler.postDelayed(this, 80L)
        }
    }

    fun updateProject(project: Project) {
        if (released) return
        currentProject = project
        mainHandler.post {
            if (released) return@post
            syncSlotsWindow(project, clock.currentPositionMs())
            syncAt(clock.currentPositionMs(), playing = clock.isPlaying)
        }
    }

    fun onPlayStateChanged(playing: Boolean) {
        mainHandler.removeCallbacks(syncTick)
        mainHandler.post {
            if (released) return@post
            currentProject?.let { syncSlotsWindow(it, clock.currentPositionMs()) }
            syncAt(clock.currentPositionMs(), playing = playing)
            if (playing) mainHandler.post(syncTick)
        }
    }

    fun onSeek(timelineMs: Long) {
        mainHandler.post {
            if (released) return@post
            currentProject?.let { syncSlotsWindow(it, timelineMs) }
            syncAt(timelineMs, playing = clock.isPlaying, forceSeek = true)
        }
    }

    fun recover() {
        mainHandler.post {
            if (released) return@post
            players.values.forEach { slot ->
                runCatching { slot.player.release() }
                PreviewDiagnostics.onAudioDecoderReleased(slot.id)
            }
            players.clear()
            currentProject?.let {
                syncSlotsWindow(it, clock.currentPositionMs())
                syncAt(clock.currentPositionMs(), playing = clock.isPlaying, forceSeek = true)
            }
        }
    }

    private fun selectWindowedLayers(project: Project, nowMs: Long): List<ResolvedAudioLayer> {
        val all = TimelineEngine.resolveAudioLayers(project)
        val active = all.filter { it.isActiveAt(nowMs) }
        val upcoming = all.filter { !it.isActiveAt(nowMs) && it.timelineStartMs in nowMs..(nowMs + PREWARM_AHEAD_MS) }
            .sortedBy { it.timelineStartMs }
        return (active + upcoming).distinctBy { it.id }.take(MAX_ACTIVE_AUDIO_SLOTS)
    }

    private fun syncSlotsWindow(project: Project, nowMs: Long) {
        val needed = selectWindowedLayers(project, nowMs)
        val neededIds = needed.map { it.id }.toSet()

        players.keys.filter { it !in neededIds }.forEach { id ->
            players.remove(id)?.let { slot ->
                runCatching { slot.player.release() }
                PreviewDiagnostics.onAudioDecoderReleased(id)
            }
        }

        needed.forEach { layer ->
            val sig = "${layer.uri}|${layer.sourceInMs}|${layer.sourceOutMs}"
            val existing = players[layer.id]
            if (existing == null || existing.signature != sig) {
                if (existing != null) {
                    runCatching { existing.player.release() }
                    PreviewDiagnostics.onAudioDecoderReleased(layer.id)
                }
                val loadControl = DefaultLoadControl.Builder()
                    .setBufferDurationsMs(1_500, 6_000, 250, 500)
                    .build()
                val p = ExoPlayer.Builder(context)
                    .setLoadControl(loadControl)
                    .setSeekParameters(SeekParameters.CLOSEST_SYNC)
                    .build()
                    .apply {
                        val cfg = MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(layer.sourceInMs)
                            .setEndPositionMs(layer.sourceOutMs)
                            .build()
                        setMediaItem(MediaItem.Builder().setUri(layer.uri).setClippingConfiguration(cfg).build())
                        addListener(object : Player.Listener {
                            override fun onPlayerError(error: PlaybackException) {
                                PreviewDiagnostics.recordError(
                                    PreviewDiagnostics.TAG_DECODER,
                                    "Audio decoder error id=${layer.id} code=${error.errorCodeName}",
                                    error,
                                )
                            }
                        })
                        prepare()
                    }
                PreviewDiagnostics.onAudioDecoderCreated(layer.id)
                players[layer.id] = AudioSlot(layer.id, sig, p)
            }
        }
    }

    private fun syncAt(timelineMs: Long, playing: Boolean, forceSeek: Boolean = false) {
        val proj = currentProject ?: return
        if (playing) {
            syncSlotsWindow(proj, timelineMs)
        }
        val allLayers = TimelineEngine.resolveAudioLayers(proj)
        val nowWall = System.currentTimeMillis()
        allLayers.forEach { layer ->
            val slot = players[layer.id] ?: return@forEach
            val p = slot.player
            if (!layer.isActiveAt(timelineMs)) {
                if (p.isPlaying) p.pause()
                return@forEach
            }
            p.volume = layer.effectiveVolumeAt(timelineMs).coerceIn(0f, 1f)
            val targetSpeed = layer.speed.coerceIn(0.1f, 100f)
            if (abs(slot.lastSpeed - targetSpeed) > 0.01f) {
                slot.lastSpeed = targetSpeed
                p.setPlaybackSpeed(targetSpeed)
            }
            val targetSourceMs = (layer.sourceTimeMs(timelineMs) - layer.sourceInMs).coerceAtLeast(0L)
            if (playing) {
                val drift = abs(p.currentPosition - targetSourceMs)
                val canCorrectDrift = (nowWall - slot.lastSeekWallMs) >= DRIFT_COOLDOWN_MS
                if (forceSeek || (drift > DRIFT_THRESHOLD_MS && canCorrectDrift)) {
                    slot.lastSeekWallMs = nowWall
                    p.seekTo(targetSourceMs)
                }
                if (!p.isPlaying && p.playbackState != Player.STATE_ENDED) {
                    p.play()
                }
            } else {
                if (p.isPlaying) p.pause()
                if (forceSeek && abs(p.currentPosition - targetSourceMs) > 25L) {
                    slot.lastSeekWallMs = nowWall
                    p.seekTo(targetSourceMs)
                }
            }
        }
    }

    fun release() {
        if (released) return
        released = true
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post {
            players.values.forEach { slot ->
                runCatching { slot.player.release() }
                PreviewDiagnostics.onAudioDecoderReleased(slot.id)
            }
            players.clear()
        }
    }

    companion object {
        private const val MAX_ACTIVE_AUDIO_SLOTS = 4
        private const val PREWARM_AHEAD_MS = 3_000L
        private const val DRIFT_THRESHOLD_MS = 320L
        private const val DRIFT_COOLDOWN_MS = 600L
    }
}
