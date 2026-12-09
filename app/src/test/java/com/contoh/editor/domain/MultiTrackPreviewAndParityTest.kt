package com.contoh.editor.domain

import com.contoh.editor.media.TemplateCatalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiTrackPreviewAndParityTest {

    private fun mainClip(id: String, durMs: Long = 5_000L, speed: Float = 1f) = Clip(
        id = id,
        uri = "content://video/$id",
        sourceDurationMs = durMs,
        trackKind = TrackKind.MAIN,
        speed = speed,
    )

    private fun overlayClip(
        id: String,
        startMs: Long,
        durMs: Long = 3_000L,
        trackIndex: Int = 1,
        zOrder: Int = trackIndex * 100,
        isImage: Boolean = false,
        aspectMode: ClipAspectMode = ClipAspectMode.FIT,
        blendMode: BlendMode = BlendMode.NORMAL,
    ) = Clip(
        id = id,
        uri = "content://overlay/$id",
        sourceDurationMs = durMs,
        trackKind = TrackKind.OVERLAY,
        timelineStartMs = startMs,
        trackIndex = trackIndex,
        zOrder = zOrder,
        isImage = isImage,
        aspectMode = aspectMode,
        blendMode = blendMode,
    )

    @Test
    fun twoSimultaneousVideoTracksResolveInZOrder() {
        val p = Project(
            id = "p1",
            name = "Two Tracks",
            clips = listOf(
                mainClip("v1", 6_000L),
                overlayClip("v2", startMs = 1_000L, durMs = 3_000L, trackIndex = 1, zOrder = 10),
            ),
        )
        val snapOutside = TimelineEngine.snapshotAt(p, 500L)
        assertEquals(listOf("v1"), snapOutside.videoLayers.map { it.clip.id })

        val snapOverlap = TimelineEngine.snapshotAt(p, 2_000L)
        assertEquals(listOf("v1", "v2"), snapOverlap.videoLayers.map { it.clip.id })
        assertEquals(1_000L, snapOverlap.videoLayers[1].sourceTimeMs(2_000L))
    }

    @Test
    fun threeSimultaneousVideoTracksAndImageOverlaySortCorrectly() {
        val p = Project(
            id = "p2",
            name = "Three Tracks + Image",
            clips = listOf(
                mainClip("t1", 10_000L),
                overlayClip("t3", startMs = 2_000L, durMs = 4_000L, trackIndex = 2, zOrder = 300),
                overlayClip("t2", startMs = 1_000L, durMs = 5_000L, trackIndex = 1, zOrder = 100),
                overlayClip("img", startMs = 2_500L, durMs = 2_000L, trackIndex = 3, zOrder = 400, isImage = true),
            ),
        )
        val snap = TimelineEngine.snapshotAt(p, 3_000L)
        assertEquals(listOf("t1", "t2", "t3", "img"), snap.videoLayers.map { it.clip.id })
        assertTrue(snap.videoLayers.last().clip.isImage)
    }

    @Test
    fun pictureInPictureAndSideBySideLayouts() {
        val pip = overlayClip("pip", startMs = 0L, aspectMode = ClipAspectMode.PIP)
        val pipCfg = EffectConfigurationResolver.resolve(pip, emptyList(), emptyList(), 500L, 3_000L)
        assertEquals(0.78f, pipCfg.posX, 0.001f)
        assertEquals(0.22f, pipCfg.posY, 0.001f)
        assertEquals(0.34f, pipCfg.scale, 0.001f)

        val left = overlayClip("sbsL", startMs = 0L, aspectMode = ClipAspectMode.SIDE_BY_SIDE_LEFT)
        val right = overlayClip("sbsR", startMs = 0L, aspectMode = ClipAspectMode.SIDE_BY_SIDE_RIGHT)
        val leftCfg = EffectConfigurationResolver.resolve(left, emptyList(), emptyList(), 0L, 3_000L)
        val rightCfg = EffectConfigurationResolver.resolve(right, emptyList(), emptyList(), 0L, 3_000L)
        assertEquals(0.25f, leftCfg.posX, 0.001f)
        assertEquals(0.75f, rightCfg.posX, 0.001f)
        assertEquals(0.5f, leftCfg.scale, 0.001f)
        assertEquals(0.5f, rightCfg.scale, 0.001f)
    }

    @Test
    fun videoWithTextStickersAndMultipleAudioTracks() {
        val p = Project(
            id = "p3",
            name = "Full Multi-Track",
            clips = listOf(mainClip("m1", 8_000L)),
            textItems = listOf(TextItem(id = "txt1", content = "Halo", startMs = 1_000L, durationMs = 2_000L)),
            stickers = listOf(StickerItem(id = "stk1", stickerKey = "🔥", startMs = 1_500L, durationMs = 2_000L)),
            audioItems = listOf(
                AudioItem(id = "bgm", uri = "content://a/bgm", startMs = 0L, sourceDurationMs = 8_000L, volume = 0.8f, fadeInMs = 1_000L),
                AudioItem(id = "vo", uri = "content://a/vo", startMs = 1_000L, sourceDurationMs = 3_000L, volume = 1.0f),
            ),
        )
        val snap = TimelineEngine.snapshotAt(p, 2_000L)
        assertEquals(1, snap.activeTexts.size)
        assertEquals(1, snap.activeStickers.size)
        // Main clip audio + bgm + vo = 3 active audio layers simultaneously
        assertEquals(3, snap.audioLayers.size)

        val snapFade = TimelineEngine.snapshotAt(p, 500L)
        val bgmLayer = snapFade.audioLayers.first { it.id == "bgm" }
        assertEquals(0.4f, bgmLayer.effectiveVolumeAt(500L), 0.01f)
    }

    @Test
    fun overlappingTransitionsAndTimelineScrubbing() {
        val c1 = mainClip("c1", 4_000L)
        val c2 = mainClip("c2", 4_000L)
        val fx = ClipEffect(clipId = "c1", kind = EffectKind.TRANSITION_OUT, presetKey = "fade", durationMs = 500L)
        val p = Project(id = "p4", name = "Trans", clips = listOf(c1, c2), effects = listOf(fx))

        val snapMidTrans = TimelineEngine.snapshotAt(p, 3_750L)
        val layer1 = snapMidTrans.videoLayers.single()
        assertEquals(0.5f, layer1.transitionOutProgress(3_750L), 0.01f)

        val clock = TimelineClock(0L).apply { totalDurationMs = p.totalDurationMs }
        clock.seekTo(5_500L)
        assertEquals(5_500L, clock.currentPositionMs())
        val snapSeek = TimelineEngine.snapshotAt(p, clock.currentPositionMs())
        assertEquals("c2", snapSeek.videoLayers.single().clip.id)
        assertEquals(1_500L, snapSeek.videoLayers.single().sourceTimeMs(5_500L))
    }

    @Test
    fun realTimeFilterAdjustChromaAndExportParity() {
        val clip = overlayClip("ov", startMs = 0L, blendMode = BlendMode.SCREEN)
        val effects = listOf(
            ClipEffect(
                clipId = "ov",
                kind = EffectKind.ADJUST,
                presetKey = "custom",
                params = mapOf(
                    "brightness" to 0.2f,
                    "contrast" to 0.3f,
                    "saturation" to -0.1f,
                    "exposure" to 0.4f,
                    "temperature" to 0.25f,
                    "tint" to -0.15f,
                    "blur" to 0.3f,
                    "sharpen" to 0.2f,
                ),
            ),
            ClipEffect(
                clipId = "ov",
                kind = EffectKind.CHROMA_KEY,
                presetKey = "green",
                params = mapOf("tolerance" to 0.3f, "softness" to 0.1f),
            ),
        )
        val cfg = EffectConfigurationResolver.resolve(clip, effects, emptyList(), 500L, 3_000L)
        assertEquals(0.2f, cfg.brightness, 0.001f)
        assertEquals(0.3f, cfg.contrast, 0.001f)
        assertEquals(0.4f, cfg.exposure, 0.001f)
        assertEquals(0.25f, cfg.temperature, 0.001f)
        assertEquals(-0.15f, cfg.tint, 0.001f)
        assertEquals(0.3f, cfg.blur, 0.001f)
        assertEquals(0.2f, cfg.sharpen, 0.001f)
        assertTrue(cfg.chromaEnabled)
        assertEquals(BlendMode.SCREEN, cfg.blendMode)

        val pLow = Project(id = "p5", name = "LowQ", aspectW = 9, aspectH = 16, lowQualityPreview = true)
        val pHigh = pLow.copy(lowQualityPreview = false)
        assertEquals(480, RenderConfiguration.forPreview(pLow).width)
        assertEquals(720, RenderConfiguration.forPreview(pHigh).width)
        assertEquals(1080, RenderConfiguration.forExport(pHigh, 1080).width)

        // BlendMode secara eksplisit didokumentasikan sebagai PREVIEW_ENHANCED (tidak diklaim identik di ekspor)
        val blendEntry = FeatureSupportMatrix.entries.first { it.name.contains("Blend Modes") }
        assertTrue(blendEntry.preview)
        assertFalse(blendEntry.export)
    }

    @Test
    fun aspectFitCalculatorHandlesPortraitLandscapeSquareWithoutCropping() {
        val portrait = 9f / 16f
        val landscape = 16f / 9f
        val square = 1f

        val pInP = AspectFitCalculator.compute(portrait, portrait, ClipAspectMode.FIT)
        assertEquals(1f, pInP.scaleX, 0.001f)
        assertEquals(1f, pInP.scaleY, 0.001f)

        val pInL = AspectFitCalculator.compute(portrait, landscape, ClipAspectMode.FIT)
        assertEquals(portrait / landscape, pInL.scaleX, 0.001f)
        assertEquals(1f, pInL.scaleY, 0.001f)

        val lInP = AspectFitCalculator.compute(landscape, portrait, ClipAspectMode.FIT)
        assertEquals(1f, lInP.scaleX, 0.001f)
        assertEquals(portrait / landscape, lInP.scaleY, 0.001f)

        val sInP = AspectFitCalculator.compute(square, portrait, ClipAspectMode.FIT)
        assertEquals(1f, sInP.scaleX, 0.001f)
        assertEquals(portrait, sInP.scaleY, 0.001f)

        val lFillInP = AspectFitCalculator.compute(landscape, portrait, ClipAspectMode.FILL)
        assertTrue(lFillInP.scaleX >= 1f && lFillInP.scaleY >= 1f)
    }

    @Test
    fun cropZoomAndRotationResolveConsistentlyForPreviewAndExport() {
        val clip = mainClip("c_crop", 6_000L).copy(
            scale = 1.4f,
            rotationDeg = 45f,
            cropLeft = 0.1f,
            cropTop = 0.15f,
            cropRight = 0.9f,
            cropBottom = 0.85f,
            aspectMode = ClipAspectMode.FIT,
        )
        val cfg = EffectConfigurationResolver.resolve(clip, emptyList(), emptyList(), 1_000L, 6_000L)
        assertEquals(1.4f, cfg.scale, 0.001f)
        assertEquals(45f, cfg.rotationDeg, 0.001f)
        assertEquals(0.1f, cfg.cropLeft, 0.001f)
        assertEquals(0.15f, cfg.cropTop, 0.001f)
        assertEquals(0.9f, cfg.cropRight, 0.001f)
        assertEquals(0.85f, cfg.cropBottom, 0.001f)
        assertEquals(ClipAspectMode.FIT, cfg.aspectMode)
    }

    @Test
    fun templateCatalogCoversAllEightCategoriesWithDistinctConfigs() {
        val all = TemplateCatalog.all
        assertTrue(all.size >= 50)
        assertEquals(all.size, all.map { it.id }.distinct().size)
        val coveredCategories = all.map { it.category }.toSet()
        assertEquals(TemplateCategory.entries.toSet(), coveredCategories)
        all.forEach { tpl ->
            assertTrue(tpl.slots.isNotEmpty())
            assertTrue(tpl.aspectW > 0 && tpl.aspectH > 0)
            assertTrue(tpl.speed > 0f)
        }
    }

    @Test
    fun applyTemplateHandlesFewerAndMoreClipsAndAppliesFullConfig() {
        val base = Project(
            id = "p_tpl",
            name = "Tpl Test",
            clips = listOf(
                mainClip("m1", 10_000L),
                overlayClip("ov1", startMs = 500L, durMs = 2_000L),
            ),
        )
        val tpl = TemplateCatalog.all.first { it.id == "tpl_cinematic_film" }
        val appliedFewer = EditCommands.applyTemplate(base, tpl, base.mainClips)
        assertEquals(tpl.slots.size, appliedFewer.mainClips.size)
        assertEquals(1, appliedFewer.overlayClips.size)
        assertEquals(tpl.aspectW, appliedFewer.aspectW)
        assertEquals(tpl.aspectH, appliedFewer.aspectH)
        assertTrue(appliedFewer.effects.any { it.kind == EffectKind.FILTER && it.presetKey == tpl.filterKey })
        assertTrue(appliedFewer.effects.any { it.kind == EffectKind.EFFECT && it.presetKey == tpl.effectKey })
        assertTrue(appliedFewer.effects.any { it.kind == EffectKind.TRANSITION_OUT && it.presetKey == tpl.transitionKey })
        assertTrue(appliedFewer.effects.any { it.kind == EffectKind.ANIMATION_IN && it.presetKey == tpl.animInKey })
        assertTrue(appliedFewer.effects.any { it.kind == EffectKind.ANIMATION_OUT && it.presetKey == tpl.animOutKey })
        assertEquals(tpl.textFontKey, appliedFewer.textItems.first().fontKey)

        // Empty media -> no-op
        assertEquals(base, EditCommands.applyTemplate(base, tpl, emptyList()))

        // More clips than slots -> maps cleanly to slot count
        val manyClips = (1..8).map { mainClip("c$it", 5_000L) }
        val appliedMore = EditCommands.applyTemplate(base, tpl, manyClips)
        assertEquals(tpl.slots.size, appliedMore.mainClips.size)
    }

    @Test
    fun setClipAspectModeTogglesFitAndFill() {
        val p = Project(id = "p_mode", name = "Mode", clips = listOf(mainClip("m1", 5_000L)))
        assertEquals(ClipAspectMode.FIT, p.mainClips.first().aspectMode)
        val filled = EditCommands.setClipAspectMode(p, "m1", ClipAspectMode.FILL)
        assertEquals(ClipAspectMode.FILL, filled.mainClips.first().aspectMode)
        val refit = EditCommands.setClipAspectMode(filled, "m1", ClipAspectMode.FIT)
        assertEquals(ClipAspectMode.FIT, refit.mainClips.first().aspectMode)
    }

    @Test
    fun repeatedTemplateSwitchingAndUndoRedoPreserveValidRangesAndLayers() {
        val initial = Project(
            id = "p_switch",
            name = "Switch Test",
            clips = listOf(mainClip("m1", 6_000L)),
            audioItems = listOf(AudioItem(id = "a1", uri = "content://a/1", sourceDurationMs = 5_000L)),
        )
        val stack = UndoStack(initial)
        val t1 = TemplateCatalog.all.first { it.id == "tpl_jj_bass_128" }
        val t2 = TemplateCatalog.all.first { it.id == "tpl_cinematic_film" }

        val p1 = EditCommands.applyTemplate(stack.current, t1, stack.current.mainClips)
        stack.push(p1)
        p1.mainClips.forEach { c ->
            assertTrue(c.sourceInMs >= 0L)
            assertTrue(c.sourceOutMs <= c.sourceDurationMs)
            assertTrue(c.durationMs >= EditRules.MIN_CLIP_MS)
        }
        assertEquals(1, p1.audioItems.size)
        val snapMid = TimelineEngine.snapshotAt(p1, p1.totalDurationMs / 2)
        assertTrue(snapMid.videoLayers.isNotEmpty())

        val p2 = EditCommands.applyTemplate(stack.current, t2, stack.current.mainClips)
        stack.push(p2)
        assertEquals(t2.aspectW, p2.aspectW)
        assertEquals(t2.aspectH, p2.aspectH)

        val undone = stack.undo()
        assertEquals(t1.aspectW, undone.aspectW)
        assertEquals(t1.aspectH, undone.aspectH)
        val undoneToInitial = stack.undo()
        assertEquals(1, undoneToInitial.mainClips.size)
        assertEquals("m1", undoneToInitial.mainClips.first().id)
        val redone = stack.redo()
        assertEquals(t1.slots.size, redone.mainClips.size)
    }
}
