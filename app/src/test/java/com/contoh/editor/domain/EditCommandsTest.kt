package com.contoh.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import com.contoh.editor.media.AudioChunker
import com.contoh.editor.media.AutoCutAnalyzer
import com.contoh.editor.media.VisualCatalog
import org.junit.Assert.assertTrue
import org.junit.Test

class EditCommandsTest {
    private val clip = Clip(id = "c1", uri = "content://x", sourceDurationMs = 10_000)
    private val p = Project(id = "p1", name = "T", clips = listOf(clip))

    @Test fun trimMengubahTitikAwalDanAkhir() {
        val r = EditCommands.trim(p, "c1", 1_000, 4_000).clips.single()
        assertEquals(3_000, r.durationMs)
    }

    @Test fun trimMenjagaDurasiMinimum() {
        val r = EditCommands.trim(p, "c1", 5_000, 5_000).clips.single()
        assertTrue(r.durationMs >= EditRules.MIN_CLIP_MS)
    }

    @Test fun trimTidakMelewatiDurasiSumber() {
        val r = EditCommands.trim(p, "c1", -50, 99_999).clips.single()
        assertEquals(0, r.sourceInMs)
        assertEquals(10_000, r.sourceOutMs)
    }

    @Test fun splitMembelahDua() {
        val r = EditCommands.split(p, "c1", 4_000)
        assertEquals(2, r.clips.size)
        assertEquals(10_000, r.totalDurationMs)
    }

    @Test fun splitDiTepiTidakBerbuatApaApa() {
        assertEquals(p, EditCommands.split(p, "c1", 50))
        assertEquals(p, EditCommands.split(p, "c1", 9_990))
    }

    @Test fun undoRedo() {
        val s = UndoStack(p)
        s.push(EditCommands.trim(p, "c1", 0, 5_000))
        assertTrue(s.canUndo)
        assertEquals(10_000, s.undo().totalDurationMs)
        assertTrue(s.canRedo)
        assertEquals(5_000, s.redo().totalDurationMs)
        assertFalse(s.canRedo)
    }

    @Test fun splitAtDanMovePadaDuaKlip() {
        val two = EditCommands.splitAt(p, 4_000)
        assertEquals(2, two.clips.size)
        assertEquals(4_000, two.clips[0].durationMs)
        val moved = EditCommands.move(two, two.clips[0].id, 1)
        assertEquals(6_000, moved.clips[0].durationMs)
        assertEquals(two, EditCommands.move(two, two.clips[0].id, -1))
    }

    @Test fun deleteDanAspek() {
        val two = EditCommands.splitAt(p, 4_000)
        assertEquals(1, EditCommands.delete(two, two.clips[0].id).clips.size)
        assertEquals(16, EditCommands.setAspect(p, 9, 16).aspectH)
        assertEquals(p, EditCommands.setAspect(p, 0, 16))
    }

    // --- Tes Unit M3 ---

    @Test fun addClipsMultiPilihDanVolumeKlip() {
        val foto = Clip(id = "img1", uri = "content://img", sourceDurationMs = 30_000, sourceOutMs = 3_000, isImage = true)
        val p2 = EditCommands.addClips(p, listOf(foto))
        assertEquals(2, p2.clips.size)
        assertEquals(13_000, p2.totalDurationMs)

        val pVol = EditCommands.setClipVolume(p2, "c1", 5.0f)
        assertEquals(EditRules.MAX_VOLUME, pVol.clips[0].volume, 0.001f)
        val pMute = EditCommands.setClipVolume(p2, "c1", -1.0f)
        assertEquals(0f, pMute.clips[0].volume, 0.001f)
    }

    @Test fun tambahEditDanValidasiTeks() {
        val blank = TextItem(id = "t0", content = "   ")
        assertEquals(p, EditCommands.addText(p, blank))

        val item = TextItem(id = "t1", content = "Judul", startMs = 500, durationMs = 2_000)
        val p1 = EditCommands.addText(p, item)
        assertEquals(1, p1.textItems.size)

        // Update ke teks kosong harus ditolak
        assertEquals(p1, EditCommands.updateText(p1, "t1", content = "  "))

        val p2 = EditCommands.updateText(p1, "t1", content = "Baru", fontKey = TextFontKey.SERIF.key, sizeSp = 100f, colorArgb = 0xFFFF0000.toInt())
        val updated = p2.textItems.single()
        assertEquals("Baru", updated.content)
        assertEquals(TextFontKey.SERIF.key, updated.fontKey)
        assertEquals(EditRules.MAX_TEXT_SIZE_SP, updated.sizeSp, 0.01f)
        assertEquals(0xFFFF0000.toInt(), updated.colorArgb)
    }

    @Test fun gesturPosisiDanWaktuTeks() {
        val item = TextItem(id = "t1", content = "Halo")
        val p1 = EditCommands.addText(p, item)
        val pMoved = EditCommands.moveTextPosition(p1, "t1", -0.5f, 1.5f)
        assertEquals(0f, pMoved.textItems.single().posX, 0.001f)
        assertEquals(1f, pMoved.textItems.single().posY, 0.001f)

        val pTimed = EditCommands.setTextTiming(pMoved, "t1", -100L, 10L)
        assertEquals(0L, pTimed.textItems.single().startMs)
        assertEquals(EditRules.MIN_TEXT_MS, pTimed.textItems.single().durationMs)

        val pDeleted = EditCommands.deleteText(pTimed, "t1")
        assertTrue(pDeleted.textItems.isEmpty())
    }

    @Test fun tambahVolumeTimingDanHapusAudio() {
        val audio = AudioItem(id = "a1", uri = "content://a", source = AudioSource.LOCAL, startMs = 0L, sourceDurationMs = 15_000L)
        val p1 = EditCommands.addAudio(p, audio)
        assertEquals(1, p1.audioItems.size)

        val pVol = EditCommands.setAudioVolume(p1, "a1", 1.5f)
        assertEquals(1.5f, pVol.audioItems.single().volume, 0.001f)

        val pTimed = EditCommands.setAudioTiming(pVol, "a1", 1_000L, 500L, 550L)
        assertEquals(1_000L, pTimed.audioItems.single().startMs)
        assertTrue(pTimed.audioItems.single().durationMs >= EditRules.MIN_AUDIO_MS)

        val pDel = EditCommands.deleteAudio(pTimed, "a1")
        assertTrue(pDel.audioItems.isEmpty())
    }

    @Test fun undoRedoTeksDanAudio() {
        val stack = UndoStack(p)
        val t = TextItem(id = "t1", content = "Tes")
        val a = AudioItem(id = "a1", uri = "content://a", sourceDurationMs = 5_000L)
        stack.push(EditCommands.addText(stack.current, t))
        stack.push(EditCommands.addAudio(stack.current, a))
        stack.push(EditCommands.setAudioVolume(stack.current, "a1", 0.5f))

        assertEquals(0.5f, stack.current.audioItems.single().volume, 0.001f)
        stack.undo()
        assertEquals(1.0f, stack.current.audioItems.single().volume, 0.001f)
        stack.undo()
        assertTrue(stack.current.audioItems.isEmpty())
        assertEquals(1, stack.current.textItems.size)
        stack.redo()
        assertEquals(1, stack.current.audioItems.size)
    }

    // --- Tes Unit M4 (dan moveClipTo) ---

    @Test fun moveClipToMengubahUrutan() {
        val c2 = Clip(id = "c2", uri = "content://y", sourceDurationMs = 5_000)
        val c3 = Clip(id = "c3", uri = "content://z", sourceDurationMs = 2_000)
        val p3 = EditCommands.addClips(p, listOf(c2, c3))
        val reordered = EditCommands.moveClipTo(p3, "c3", 0)
        assertEquals(listOf("c3", "c1", "c2"), reordered.mainClips.map { it.id })
    }

    @Test fun kecepatanEkstremDanKurva() {
        val slow = EditCommands.setClipSpeed(p, "c1", 0.01f).mainClips.single()
        assertEquals(EditRules.MIN_SPEED, slow.speed, 0.001f)
        assertEquals(100_000L, slow.timelineDurationMs)

        val fast = EditCommands.setClipSpeed(p, "c1", 500f).mainClips.single()
        assertEquals(EditRules.MAX_SPEED, fast.speed, 0.001f)
        assertEquals(100L, fast.timelineDurationMs)

        val curved = EditCommands.setClipSpeedCurve(
            p, "c1", listOf(SpeedPoint(0f, 0.01f), SpeedPoint(1f, 50f)),
        ).mainClips.single()
        assertEquals(2, curved.speedCurve.size)
        assertEquals(EditRules.MIN_SPEED, curved.speedCurve[0].speed, 0.001f)
        assertEquals(EditRules.MAX_CURVE_SPEED, curved.speedCurve[1].speed, 0.001f)
    }

    @Test fun freezeDiUjungKlipDanTengah() {
        val atStart = EditCommands.freezeFrame(p, "c1", 0L)
        assertEquals(2, atStart.mainClips.size)
        assertTrue(atStart.mainClips[0].isImage)
        assertEquals(EditRules.DEFAULT_FREEZE_MS, atStart.mainClips[0].durationMs)

        val atEnd = EditCommands.freezeFrame(p, "c1", 10_000L)
        assertEquals(2, atEnd.mainClips.size)
        assertTrue(atEnd.mainClips[1].isImage)

        val atMid = EditCommands.freezeFrame(p, "c1", 4_000L)
        assertEquals(3, atMid.mainClips.size)
        assertTrue(atMid.mainClips[1].isImage)
        assertEquals(13_000L, atMid.totalDurationMs)
    }

    @Test fun transisiLebihPanjangDariKlipDibatasi() {
        val shortA = Clip(id = "a", uri = "content://a", sourceDurationMs = 1_000)
        val shortB = Clip(id = "b", uri = "content://b", sourceDurationMs = 1_500)
        val pShort = Project(id = "ps", name = "S", clips = listOf(shortA, shortB))

        val pTrans = EditCommands.applyClipEffect(pShort, "a", EffectKind.TRANSITION_OUT, "fade", 1f, 5_000L)
        val trans = pTrans.effects.single()
        assertEquals(1_000L, trans.durationMs)

        // Klip terakhir tidak boleh punya transisi keluar
        val noNext = EditCommands.applyClipEffect(pShort, "b", EffectKind.TRANSITION_OUT, "fade", 1f, 500L)
        assertTrue(noNext.effects.isEmpty())
    }

    @Test fun reverseKlipPanjangDanFoto() {
        val longClip = Clip(id = "long", uri = "content://l", sourceDurationMs = 60_000)
        val pLong = Project(id = "pl", name = "L", clips = listOf(longClip))
        assertTrue(EditCommands.toggleReverse(pLong, "long").mainClips.single().isReversed)

        val photo = Clip(id = "img", uri = "content://i", sourceDurationMs = 30_000, sourceOutMs = 3_000, isImage = true)
        val pImg = Project(id = "pi", name = "I", clips = listOf(photo))
        assertFalse(EditCommands.toggleReverse(pImg, "img").mainClips.single().isReversed)
    }

    @Test fun overlayMelewatiDurasiUtamaDanStiker() {
        val ov = Clip(id = "ov1", uri = "content://ov", sourceDurationMs = 5_000)
        val pOv = EditCommands.addOverlayClip(p, ov, 8_000L)
        assertEquals(1, pOv.overlayClips.size)
        // Overlay 8_000 + 5_000 = 13_000 ms melewati durasi utama (10 dtk),
        // jadi total timeline mengikuti akhir track terpanjang (lihat Project.totalDurationMs).
        assertEquals(10_000L, pOv.mainClips.sumOf { it.timelineDurationMs })
        assertEquals(13_000L, pOv.totalDurationMs)

        val pTr = EditCommands.transformOverlay(pOv, "ov1", posX = 2f, scale = 10f, opacity = -1f)
        val transformed = pTr.overlayClips.single()
        assertEquals(1f, transformed.posX, 0.001f)
        assertEquals(3f, transformed.scale, 0.001f)
        assertEquals(0f, transformed.opacity, 0.001f)

        val st = StickerItem(id = "s1", stickerKey = "⭐", startMs = 1_000L, durationMs = 2_000L)
        val pSt = EditCommands.addSticker(pTr, st)
        val pStMoved = EditCommands.transformSticker(pSt, "s1", scale = 2.0f, rotationDeg = 45f)
        assertEquals(45f, pStMoved.stickers.single().rotationDeg, 0.001f)
        assertTrue(EditCommands.deleteSticker(pStMoved, "s1").stickers.isEmpty())
    }

    @Test fun efekFilterAdjustAnimasiDanUndoRedo() {
        val stack = UndoStack(p)
        stack.push(EditCommands.applyClipEffect(stack.current, "c1", EffectKind.FILTER, "warm_sunset", 0.7f))
        stack.push(EditCommands.applyClipEffect(stack.current, "c1", EffectKind.ADJUST, "adjust", 1f, null, mapOf("brightness" to 0.2f)))
        stack.push(EditCommands.applyClipEffect(stack.current, "c1", EffectKind.ANIMATION_IN, "fade_in", 1f, 500L))
        assertEquals(3, stack.current.effects.size)

        stack.undo()
        assertEquals(2, stack.current.effects.size)
        stack.redo()
        assertEquals(3, stack.current.effects.size)
    }

    // --- Tes Unit M5 ---

    @Test fun interpolasiKeyframeLinearDanEase() {
        val k1 = Keyframe(id = "k1", targetId = "c1", property = KeyframeProperty.SCALE, timeMs = 0L, value = 1.0f, easing = KeyframeEasing.LINEAR)
        val k2 = Keyframe(id = "k2", targetId = "c1", property = KeyframeProperty.SCALE, timeMs = 1_000L, value = 2.0f, easing = KeyframeEasing.LINEAR)
        val pKf = EditCommands.upsertKeyframe(EditCommands.upsertKeyframe(p, k1), k2)

        assertEquals(1.0f, KeyframeEvaluator.evaluate(pKf.keyframes, "c1", KeyframeProperty.SCALE, -100L, 1f), 0.001f)
        assertEquals(1.5f, KeyframeEvaluator.evaluate(pKf.keyframes, "c1", KeyframeProperty.SCALE, 500L, 1f), 0.001f)
        assertEquals(2.0f, KeyframeEvaluator.evaluate(pKf.keyframes, "c1", KeyframeProperty.SCALE, 2_000L, 1f), 0.001f)

        val kEase = k2.copy(easing = KeyframeEasing.EASE_IN)
        val pEase = EditCommands.upsertKeyframe(pKf, kEase)
        // Pada t=0.5, ease_in = 0.25 -> 1.0 + 0.25 = 1.25
        assertEquals(1.25f, KeyframeEvaluator.evaluate(pEase.keyframes, "c1", KeyframeProperty.SCALE, 500L, 1f), 0.001f)

        val pDel = EditCommands.deleteKeyframe(pEase, "c1", KeyframeProperty.SCALE, 0L)
        assertEquals(1, pDel.keyframes.size)
    }

    @Test fun captionGeserWaktuGabungDanBelah() {
        val c1 = TextItem(id = "cap1", content = "Halo dunia", startMs = 0L, durationMs = 1_000L, source = TextSource.CAPTION)
        val c2 = TextItem(id = "cap2", content = "apa kabar", startMs = 1_000L, durationMs = 1_000L, source = TextSource.CAPTION)
        val pCap = EditCommands.addCaptions(p, listOf(c1, c2))
        assertEquals(2, pCap.textItems.size)

        val pShifted = EditCommands.setTextTiming(pCap, "cap1", 200L, 1_200L)
        assertEquals(200L, pShifted.textItems.first().startMs)

        val pMerged = EditCommands.mergeTextWithNext(pShifted, "cap1")
        assertEquals(1, pMerged.textItems.size)
        assertEquals("Halo dunia apa kabar", pMerged.textItems.single().content)
        assertEquals(1_800L, pMerged.textItems.single().durationMs)

        val pSplit = EditCommands.splitTextLine(pMerged, "cap1", 10)
        assertEquals(2, pSplit.textItems.size)
        assertEquals("Halo dunia", pSplit.textItems[0].content)
        assertEquals("apa kabar", pSplit.textItems[1].content)
    }

    @Test fun fadeAudioInDanOut() {
        val a = AudioItem(id = "a1", uri = "content://a", sourceDurationMs = 4_000L)
        val p1 = EditCommands.addAudio(p, a)
        val pFade = EditCommands.setAudioFade(p1, "a1", 1_500L, 99_000L)
        val updated = pFade.audioItems.single()
        assertEquals(1_500L, updated.fadeInMs)
        assertEquals(4_000L, updated.fadeOutMs) // dibatasi durasi item audio
    }

    @Test fun pemecahanAudioPerBagian() {
        assertTrue(AudioChunker.chunkSamples(FloatArray(0)).isEmpty())
        val samples65s = FloatArray(65 * AudioChunker.SAMPLE_RATE_HZ)
        val chunks = AudioChunker.chunkSamples(samples65s)
        assertEquals(3, chunks.size)
        assertEquals(AudioChunker.CHUNK_SAMPLES, chunks[0].size)
        assertEquals(AudioChunker.CHUNK_SAMPLES, chunks[1].size)
        assertEquals(5 * AudioChunker.SAMPLE_RATE_HZ, chunks[2].size)
    }

    @Test fun templateTeksFontDanWatermark() {
        val t = TextItem(id = "t1", content = "Tes")
        val p1 = EditCommands.addText(p, t)
        val pTpl = EditCommands.applyTextTemplate(p1, "t1", "judul_tegas", "builtin:sans", 34f, -1)
        assertEquals("judul_tegas", pTpl.textItems.single().templateKey)

        val font = UserFont(id = "f1", displayName = "Custom", filePath = "/data/user/0/f1.ttf")
        val pFont = EditCommands.addUserFont(EditCommands.addUserFont(pTpl, font), font)
        assertEquals(1, pFont.userFonts.size)

        assertFalse(pFont.watermarkEnabled)
        assertTrue(EditCommands.setWatermarkEnabled(pFont, true).watermarkEnabled)
    }

    // --- Tes Unit M6 ---

    @Test fun deteksiJedaUcapanDanApplyAutoCuts() {
        // 0..1s bicara (0.2), 1..2s senyap (0.01), 2..3s bicara (0.2)
        val energies = FloatArray(30) { i -> if (i in 10..19) 0.01f else 0.2f }
        val cuts = AutoCutAnalyzer.detectSpeechPauses(energies, windowMs = 100L, silenceThreshold = 0.04f, minSilenceMs = 500L)
        assertEquals(listOf(1_000L, 2_000L), cuts)

        val splitProject = EditCommands.applyAutoCuts(p, "c1", cuts)
        assertEquals(3, splitProject.mainClips.size)
        assertEquals(10_000L, splitProject.totalDurationMs)
    }

    @Test fun deteksiOnsetBeat() {
        val energies = floatArrayOf(0.05f, 0.05f, 0.30f, 0.05f, 0.05f, 0.05f, 0.05f, 0.05f, 0.05f, 0.05f, 0.40f)
        val beats = AutoCutAnalyzer.detectBeatOnsets(energies, windowMs = 50L, sensitivity = 1.6f, minBeatGapMs = 350L)
        assertEquals(listOf(100L, 500L), beats)
    }

    @Test fun modelTemplateBerslotDanTracking() {
        val tpl = VisualCatalog.videoTemplates.first { it.id == "tpl_sorotan_3" } // 3 slot: 2s, 3s, 2s
        val stack = UndoStack(p)
        stack.push(EditCommands.applyTemplate(stack.current, tpl, listOf(clip)))
        assertEquals(3, stack.current.mainClips.size)
        assertEquals(7_000L, stack.current.totalDurationMs)
        assertEquals(1, stack.current.textItems.size)

        stack.undo()
        assertEquals(1, stack.current.mainClips.size)
        assertEquals(10_000L, stack.current.totalDurationMs)

        val pNoise = EditCommands.setNoiseReduction(p, "c1", true, 0.12f)
        assertTrue(pNoise.mainClips.single().noiseReductionEnabled)
        assertEquals(0.12f, pNoise.mainClips.single().noiseThreshold, 0.001f)

        val pLow = EditCommands.setLowQualityPreview(pNoise, true)
        assertTrue(pLow.lowQualityPreview)
    }
}
