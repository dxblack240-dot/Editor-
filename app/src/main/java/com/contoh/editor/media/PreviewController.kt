package com.contoh.editor.media

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.contoh.editor.domain.Project
import com.contoh.editor.domain.TimelineClock

/**
 * Pengontrol preview terpadu yang mengoordinasikan [TimelineClock],
 * [GlCompositorEngine] (OpenGL ES 3.0 multi-video/image compositing), dan
 * [MultiAudioSyncMixer].
 */
@OptIn(UnstableApi::class)
class PreviewController(
    context: Context,
    onError: (String) -> Unit = {},
    onRecovered: () -> Unit = {},
) {
    val clock = TimelineClock(0L)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val glEngine = GlCompositorEngine(context, clock, onError, onRecovered)
    private val audioMixer = MultiAudioSyncMixer(context, clock)

    private var pendingEffectRender: Runnable? = null

    fun attachSurface(surface: Surface, width: Int, height: Int) {
        glEngine.attachSurface(surface, width, height)
    }

    fun resizeSurface(width: Int, height: Int) {
        glEngine.resizeSurface(width, height)
    }

    fun detachSurface() {
        glEngine.detachSurface()
    }

    fun setScrubbingMode(enabled: Boolean) {
        glEngine.setScrubbingMode(enabled)
    }

    /**
     * Memperbarui proyek dengan debounce ringan (16ms) untuk perubahan slider efek
     * agar tidak membanjiri GPU, tanpa pernah membangun ulang decoder yang masih aktif.
     */
    fun updateProject(project: Project) {
        clock.totalDurationMs = project.totalDurationMs
        glEngine.updateProject(project)
        audioMixer.updateProject(project)
        pendingEffectRender?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable { glEngine.requestRender() }
        pendingEffectRender = r
        mainHandler.postDelayed(r, 16L)
    }

    fun play() {
        if (clock.totalDurationMs > 0L && clock.currentPositionMs() >= clock.totalDurationMs) {
            seekTo(0L)
        }
        clock.play()
        glEngine.onPlayStateChanged(true)
        audioMixer.onPlayStateChanged(true)
    }

    fun pause() {
        clock.pause()
        glEngine.onPlayStateChanged(false)
        audioMixer.onPlayStateChanged(false)
    }

    fun seekTo(timelineMs: Long) {
        clock.seekTo(timelineMs)
        glEngine.onSeek(timelineMs)
        audioMixer.onSeek(timelineMs)
    }

    fun recover() {
        glEngine.recover(forceResetLimit = true)
        audioMixer.recover()
    }

    fun currentPositionMs(): Long = clock.currentPositionMs()
    fun isPlaying(): Boolean = clock.isPlaying

    fun release() {
        pendingEffectRender?.let { mainHandler.removeCallbacks(it) }
        glEngine.release()
        audioMixer.release()
    }
}
