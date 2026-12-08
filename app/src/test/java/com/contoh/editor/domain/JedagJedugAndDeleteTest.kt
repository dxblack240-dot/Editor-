package com.contoh.editor.domain

import com.contoh.editor.data.InMemoryProjectRepository
import com.contoh.editor.media.VisualCatalog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JedagJedugAndDeleteTest {

    @Test
    fun repositoryDelete_removesProject() = runTest {
        val p = Project(name = "Proyek Uji")
        InMemoryProjectRepository.save(p)
        InMemoryProjectRepository.delete(p.id)
        assertNull(InMemoryProjectRepository.load(p.id))
        assertTrue(InMemoryProjectRepository.observeAll().first().none { it.id == p.id })
    }

    @Test
    fun jedagJedugMotion_pulsesScaleOnBeat() {
        val clip = Clip(id = "c1", uri = "file:///a.mp4", sourceDurationMs = 3000L)
        val fx = ClipEffect(clipId = "c1", kind = EffectKind.EFFECT, presetKey = "jj_bass_zoom", intensity = 1f)
        val atBeat = ClipMotion.evaluate(clip, emptyList(), listOf(fx), localMs = 0L, durationMs = 3000L)
        val offBeat = ClipMotion.evaluate(clip, emptyList(), listOf(fx), localMs = 420L, durationMs = 3000L)
        assertTrue(atBeat.scale > offBeat.scale)
    }

    @Test
    fun applyJedagJedugTemplate_attachesBeatEffectAndFlashTransition() {
        val clip = Clip(id = "c1", uri = "file:///a.mp4", sourceDurationMs = 5000L)
        val base = Project(name = "Test", clips = listOf(clip))
        val tpl = VisualCatalog.videoTemplates.first { it.id == "tpl_jj_bass_128" }
        val updated = EditCommands.applyTemplate(base, tpl, base.clips)
        assertEquals(5, updated.clips.size)
        assertTrue(updated.effects.any { it.kind == EffectKind.EFFECT && it.presetKey == "jj_bass_zoom" })
        assertTrue(updated.effects.any { it.kind == EffectKind.TRANSITION_OUT && it.presetKey == "flash" })
    }

    @Test
    fun expandedCatalogs_meetMinimumCounts() {
        assertTrue(TextFontKey.entries.size >= 10)
        assertTrue(VisualCatalog.filters.size >= 20)
        assertTrue(VisualCatalog.stickers.size >= 36)
        assertTrue(VisualCatalog.videoTemplates.count { it.effectKey?.startsWith("jj_") == true } >= 3)
    }
}
