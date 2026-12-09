package com.contoh.editor.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.contoh.editor.data.ProjectRepository
import com.contoh.editor.domain.AudioItem
import com.contoh.editor.domain.BlendMode
import com.contoh.editor.domain.ClipAspectMode
import com.contoh.editor.domain.Clip
import com.contoh.editor.domain.EditCommands
import com.contoh.editor.domain.EffectKind
import com.contoh.editor.domain.Keyframe
import com.contoh.editor.domain.KeyframeProperty
import com.contoh.editor.domain.UserFont
import com.contoh.editor.domain.VideoTemplate
import com.contoh.editor.domain.Project
import com.contoh.editor.domain.SpeedPoint
import com.contoh.editor.domain.StickerItem
import com.contoh.editor.domain.TextItem
import com.contoh.editor.domain.UndoStack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class EditorViewModel(private val projectId: String, private val repo: ProjectRepository) : ViewModel() {
    private var stack: UndoStack? = null
    private val _project = MutableStateFlow<Project?>(null)
    val project: StateFlow<Project?> = _project
    val canUndo = MutableStateFlow(false)
    val canRedo = MutableStateFlow(false)
    val notFound = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            val p = repo.load(projectId)
            if (p == null) notFound.value = true else { stack = UndoStack(p); publish() }
        }
    }

    val selectedId = MutableStateFlow<String?>(null)
    val selectedTextId = MutableStateFlow<String?>(null)
    val selectedAudioId = MutableStateFlow<String?>(null)
    val selectedStickerId = MutableStateFlow<String?>(null)

    fun select(id: String?) {
        selectedId.value = id
        if (id != null) {
            selectedTextId.value = null
            selectedAudioId.value = null
            selectedStickerId.value = null
        }
    }

    fun selectText(id: String?) {
        selectedTextId.value = id
        if (id != null) {
            selectedId.value = null
            selectedAudioId.value = null
            selectedStickerId.value = null
        }
    }

    fun selectAudio(id: String?) {
        selectedAudioId.value = id
        if (id != null) {
            selectedId.value = null
            selectedTextId.value = null
            selectedStickerId.value = null
        }
    }

    fun selectSticker(id: String?) {
        selectedStickerId.value = id
        if (id != null) {
            selectedId.value = null
            selectedTextId.value = null
            selectedAudioId.value = null
        }
    }

    fun trim(inMs: Long, outMs: Long) {
        val id = selectedId.value ?: return
        edit { EditCommands.trim(it, id, inMs, outMs) }
    }

    fun trimClip(clipId: String, inMs: Long, outMs: Long) {
        edit { EditCommands.trim(it, clipId, inMs, outMs) }
    }

    fun split(globalMs: Long) = edit { EditCommands.splitAt(it, globalMs) }

    fun deleteSelected() {
        val id = selectedId.value ?: return
        edit { EditCommands.delete(it, id) }
        selectedId.value = null
    }

    fun move(delta: Int) {
        val id = selectedId.value ?: return
        edit { EditCommands.move(it, id, delta) }
    }

    fun moveClipTo(clipId: String, toIndex: Int) = edit { EditCommands.moveClipTo(it, clipId, toIndex) }
    fun setAspect(w: Int, h: Int) = edit { EditCommands.setAspect(it, w, h) }
    fun setClipAspectMode(clipId: String, mode: ClipAspectMode) = edit { EditCommands.setClipAspectMode(it, clipId, mode) }
    fun addClip(c: Clip) = edit { EditCommands.addClip(it, c) }
    fun addClips(clips: List<Clip>) = edit { EditCommands.addClips(it, clips) }
    fun setClipVolume(clipId: String, volume: Float) = edit { EditCommands.setClipVolume(it, clipId, volume) }

    // --- Overlay & M4 ---
    fun addOverlayClip(c: Clip, startMs: Long) {
        edit { EditCommands.addOverlayClip(it, c, startMs) }
        selectedId.value = c.id
    }

    fun transformOverlay(clipId: String, posX: Float? = null, posY: Float? = null, scale: Float? = null, rotationDeg: Float? = null, opacity: Float? = null) =
        edit { EditCommands.transformOverlay(it, clipId, posX, posY, scale, rotationDeg, opacity) }

    fun setOverlayTiming(clipId: String, startMs: Long) =
        edit { EditCommands.setOverlayTiming(it, clipId, startMs) }

    fun setOverlayLayer(clipId: String, trackIndex: Int, zOrder: Int) = edit { p ->
        p.copy(clips = p.clips.map { c ->
            if (c.id != clipId) c else c.copy(trackIndex = trackIndex.coerceIn(1, 3), zOrder = zOrder.coerceAtLeast(1))
        })
    }

    fun setOverlayBlendMode(clipId: String, blendMode: BlendMode) = edit { p ->
        p.copy(clips = p.clips.map { c -> if (c.id != clipId) c else c.copy(blendMode = blendMode) })
    }

    fun setOverlayAspectMode(clipId: String, aspectMode: ClipAspectMode) = edit { p ->
        p.copy(clips = p.clips.map { c -> if (c.id != clipId) c else c.copy(aspectMode = aspectMode) })
    }

    fun setOverlayCrop(clipId: String, left: Float, top: Float, right: Float, bottom: Float) = edit { p ->
        p.copy(clips = p.clips.map { c ->
            if (c.id != clipId) c else c.copy(
                cropLeft = left.coerceIn(0f, 0.8f),
                cropTop = top.coerceIn(0f, 0.8f),
                cropRight = right.coerceIn(0.2f, 1f),
                cropBottom = bottom.coerceIn(0.2f, 1f),
            )
        })
    }

    fun setClipSpeed(clipId: String, speed: Float) =
        edit { EditCommands.setClipSpeed(it, clipId, speed) }

    fun setClipSpeedCurve(clipId: String, points: List<SpeedPoint>) =
        edit { EditCommands.setClipSpeedCurve(it, clipId, points) }

    fun toggleReverse(clipId: String) =
        edit { EditCommands.toggleReverse(it, clipId) }

    fun freezeFrame(clipId: String, atGlobalMs: Long) =
        edit { EditCommands.freezeFrame(it, clipId, atGlobalMs) }

    fun applyClipEffect(clipId: String, kind: EffectKind, presetKey: String, intensity: Float = 1f, durationMs: Long? = null, params: Map<String, Float> = emptyMap()) =
        edit { EditCommands.applyClipEffect(it, clipId, kind, presetKey, intensity, durationMs, params) }

    fun removeClipEffect(clipId: String, kind: EffectKind) =
        edit { EditCommands.removeClipEffect(it, clipId, kind) }

    fun addSticker(item: StickerItem) {
        edit { EditCommands.addSticker(it, item) }
        selectedStickerId.value = item.id
    }

    fun transformSticker(id: String, posX: Float? = null, posY: Float? = null, scale: Float? = null, rotationDeg: Float? = null) =
        edit { EditCommands.transformSticker(it, id, posX, posY, scale, rotationDeg) }

    fun setStickerTiming(id: String, startMs: Long, durationMs: Long) =
        edit { EditCommands.setStickerTiming(it, id, startMs, durationMs) }

    fun deleteSticker(id: String) {
        edit { EditCommands.deleteSticker(it, id) }
        if (selectedStickerId.value == id) selectedStickerId.value = null
    }

    // --- Teks ---
    fun addText(item: TextItem) {
        edit { EditCommands.addText(it, item) }
        selectedTextId.value = item.id
    }

    fun updateText(id: String, content: String, fontKey: String, sizeSp: Float, colorArgb: Int) =
        edit { EditCommands.updateText(it, id, content, fontKey, sizeSp, colorArgb) }

    fun moveTextPosition(id: String, posX: Float, posY: Float) =
        edit { EditCommands.moveTextPosition(it, id, posX, posY) }

    fun setTextTiming(id: String, startMs: Long, durationMs: Long) =
        edit { EditCommands.setTextTiming(it, id, startMs, durationMs) }

    fun deleteText(id: String) {
        edit { EditCommands.deleteText(it, id) }
        if (selectedTextId.value == id) selectedTextId.value = null
    }

    // --- Audio ---
    fun addAudio(item: AudioItem) {
        edit { EditCommands.addAudio(it, item) }
        selectedAudioId.value = item.id
    }

    fun setAudioVolume(id: String, volume: Float) =
        edit { EditCommands.setAudioVolume(it, id, volume) }

    fun setAudioTiming(id: String, startMs: Long, inMs: Long, outMs: Long) =
        edit { EditCommands.setAudioTiming(it, id, startMs, inMs, outMs) }

    fun deleteAudio(id: String) {
        edit { EditCommands.deleteAudio(it, id) }
        if (selectedAudioId.value == id) selectedAudioId.value = null
    }


    // --- M5: Captions, Template, Font, Fade, Keyframe ---
    fun addCaptions(captions: List<TextItem>) = edit { EditCommands.addCaptions(it, captions) }
    fun mergeTextWithNext(id: String) = edit { EditCommands.mergeTextWithNext(it, id) }
    fun splitTextLine(id: String, splitIdx: Int) = edit { EditCommands.splitTextLine(it, id, splitIdx) }
    fun applyTextTemplate(id: String, templateKey: String, fontKey: String, sizeSp: Float, colorArgb: Int) =
        edit { EditCommands.applyTextTemplate(it, id, templateKey, fontKey, sizeSp, colorArgb) }
    fun addUserFont(font: UserFont) = edit { EditCommands.addUserFont(it, font) }
    fun setAudioFade(id: String, fadeInMs: Long, fadeOutMs: Long) = edit { EditCommands.setAudioFade(it, id, fadeInMs, fadeOutMs) }
    fun upsertKeyframe(kf: Keyframe) = edit { EditCommands.upsertKeyframe(it, kf) }
    fun deleteKeyframe(targetId: String, prop: KeyframeProperty, timeMs: Long) = edit { EditCommands.deleteKeyframe(it, targetId, prop, timeMs) }


    // --- M6: Noise Reduction, Low-Quality Preview, Auto Cut, Tracking, Template ---
    fun setNoiseReduction(clipId: String, enabled: Boolean, threshold: Float) =
        edit { EditCommands.setNoiseReduction(it, clipId, enabled, threshold) }
    fun setLowQualityPreview(enabled: Boolean) = edit { EditCommands.setLowQualityPreview(it, enabled) }
    fun applyAutoCuts(clipId: String, cutsMs: List<Long>) = edit { EditCommands.applyAutoCuts(it, clipId, cutsMs) }
    fun applyTrackingKeyframes(targetId: String, kfs: List<Keyframe>) =
        edit { EditCommands.applyTrackingKeyframes(it, targetId, kfs) }
    val favoriteTemplateIds = MutableStateFlow<Set<String>>(emptySet())
    fun toggleFavoriteTemplate(templateId: String) {
        val cur = favoriteTemplateIds.value
        favoriteTemplateIds.value = if (templateId in cur) cur - templateId else cur + templateId
    }
    fun applyTemplate(tpl: VideoTemplate) = edit { EditCommands.applyTemplate(it, tpl, it.mainClips.ifEmpty { it.clips }) }

    fun undo() { stack?.undo(); publish(save = true) }
    fun redo() { stack?.redo(); publish(save = true) }

    private fun edit(f: (Project) -> Project) {
        val s = stack ?: return
        s.push(f(s.current))
        publish(save = true)
    }

    private fun publish(save: Boolean = false) {
        val s = stack ?: return
        _project.value = s.current
        canUndo.value = s.canUndo
        canRedo.value = s.canRedo
        if (save) viewModelScope.launch { repo.save(s.current) }
    }
}
