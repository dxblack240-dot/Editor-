package com.contoh.editor.media

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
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
 * Menjalankan seluruh track audio aktif (audio klip video utama/overlay + musik/voiceover/TTS)
 * secara bersamaan mengikuti [TimelineClock], lengkap dengan gain & fade-in/fade-out.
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
    )

    private val syncTick = object : Runnable {
        override fun run() {
            if (released || !clock.isPlaying) return
            syncAt(clock.currentPositionMs(), playing = true)
            mainHandler.postDelayed(this, 60L)
        }
    }

    fun updateProject(project: Project) {
        if (released) return
        currentProject = project
        val layers = TimelineEngine.resolveAudioLayers(project)
        val activeIds = layers.map { it.id }.toSet()

        mainHandler.post {
            if (released) return@post
            players.keys.filter { it !in activeIds }.forEach { id ->
                players.remove(id)?.player?.release()
            }
            layers.forEach { layer ->
                val sig = "${layer.uri}|${layer.sourceInMs}|${layer.sourceOutMs}"
                val existing = players[layer.id]
                if (existing == null || existing.signature != sig) {
                    existing?.player?.release()
                    val p = ExoPlayer.Builder(context)
                        .setSeekParameters(SeekParameters.CLOSEST_SYNC)
                        .build()
                        .apply {
                            val cfg = MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(layer.sourceInMs)
                                .setEndPositionMs(layer.sourceOutMs)
                                .build()
                            setMediaItem(MediaItem.Builder().setUri(layer.uri).setClippingConfiguration(cfg).build())
                            prepare()
                        }
                    players[layer.id] = AudioSlot(layer.id, sig, p)
                }
            }
            syncAt(clock.currentPositionMs(), playing = clock.isPlaying)
        }
    }

    fun onPlayStateChanged(playing: Boolean) {
        mainHandler.removeCallbacks(syncTick)
        mainHandler.post {
            if (released) return@post
            syncAt(clock.currentPositionMs(), playing = playing)
            if (playing) mainHandler.post(syncTick)
        }
    }

    fun onSeek(timelineMs: Long) {
        mainHandler.post {
            if (released) return@post
            syncAt(timelineMs, playing = clock.isPlaying, forceSeek = true)
        }
    }

    private fun syncAt(timelineMs: Long, playing: Boolean, forceSeek: Boolean = false) {
        val proj = currentProject ?: return
        val allLayers = TimelineEngine.resolveAudioLayers(proj)
        allLayers.forEach { layer ->
            val slot = players[layer.id] ?: return@forEach
            val p = slot.player
            if (!layer.isActiveAt(timelineMs)) {
                if (p.isPlaying) p.pause()
                return@forEach
            }
            p.volume = layer.effectiveVolumeAt(timelineMs).coerceIn(0f, 1f)
            p.setPlaybackSpeed(layer.speed.coerceIn(0.1f, 100f))
            val targetSourceMs = (layer.sourceTimeMs(timelineMs) - layer.sourceInMs).coerceAtLeast(0L)
            if (playing) {
                if (!p.isPlaying || forceSeek || abs(p.currentPosition - targetSourceMs) > 120L) {
                    p.seekTo(targetSourceMs)
                }
                if (!p.isPlaying) p.play()
            } else {
                if (p.isPlaying) p.pause()
                if (forceSeek) p.seekTo(targetSourceMs)
            }
        }
    }

    fun release() {
        if (released) return
        released = true
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post {
            players.values.forEach { it.player.release() }
            players.clear()
        }
    }
}
