package com.contoh.editor.domain

import java.util.UUID

object EditRules {
    const val MIN_CLIP_MS = 100L
    const val MIN_TEXT_MS = 200L
    const val MIN_AUDIO_MS = 200L
    const val MIN_STICKER_MS = 200L
    const val MIN_TRANSITION_MS = 100L
    const val MAX_TRANSITION_MS = 2_000L
    const val DEFAULT_FREEZE_MS = 3_000L
    const val MIN_SPEED = 0.1f
    const val MAX_SPEED = 100f
    const val MAX_CURVE_SPEED = 10f
    const val MIN_TEXT_SIZE_SP = 12f
    const val MAX_TEXT_SIZE_SP = 64f
    const val MAX_VOLUME = 2.0f
}

/** Fungsi murni: tidak menyentuh Android, jadi mudah dites dan mendukung undo/redo. */
object EditCommands {
    fun trim(p: Project, clipId: String, inMs: Long, outMs: Long): Project = p.copy(
        clips = p.clips.map { c ->
            if (c.id != clipId) c else {
                val newIn = inMs.coerceIn(0, (c.sourceDurationMs - EditRules.MIN_CLIP_MS).coerceAtLeast(0))
                val newOut = outMs.coerceIn(
                    (newIn + EditRules.MIN_CLIP_MS).coerceAtMost(c.sourceDurationMs),
                    c.sourceDurationMs,
                )
                c.copy(sourceInMs = newIn, sourceOutMs = newOut)
            }
        },
    )

    /** Belah klip di waktu sumber [atSourceMs]. Tidak berbuat apa-apa bila titik terlalu dekat ke tepi. */
    fun split(p: Project, clipId: String, atSourceMs: Long): Project {
        val idx = p.clips.indexOfFirst { it.id == clipId }
        if (idx < 0) return p
        val c = p.clips[idx]
        if (atSourceMs - c.sourceInMs < EditRules.MIN_CLIP_MS || c.sourceOutMs - atSourceMs < EditRules.MIN_CLIP_MS) return p
        val left = c.copy(sourceOutMs = atSourceMs)
        val right = c.copy(id = UUID.randomUUID().toString(), sourceInMs = atSourceMs)
        return p.copy(clips = p.clips.toMutableList().apply { set(idx, left); add(idx + 1, right) })
    }

    /** Belah di waktu timeline (global) pada track utama. */
    fun splitAt(p: Project, globalMs: Long): Project {
        var acc = 0L
        for (c in p.mainClips) {
            if (globalMs >= acc && globalMs < acc + c.timelineDurationMs) {
                val relSource = ((globalMs - acc) * c.effectiveSpeed).toLong()
                return split(p, c.id, c.sourceInMs + relSource)
            }
            acc += c.timelineDurationMs
        }
        return p
    }

    fun move(p: Project, clipId: String, delta: Int): Project {
        val main = p.mainClips.toMutableList()
        val i = main.indexOfFirst { it.id == clipId }
        val j = i + delta
        if (i < 0 || j !in main.indices) return p
        val t = main[i]
        main[i] = main[j]
        main[j] = t
        return p.copy(clips = main + p.overlayClips)
    }

    fun moveClipTo(p: Project, clipId: String, toIndex: Int): Project {
        val main = p.mainClips.toMutableList()
        val from = main.indexOfFirst { it.id == clipId }
        if (from < 0) return p
        val dest = toIndex.coerceIn(0, main.lastIndex)
        if (from == dest) return p
        val item = main.removeAt(from)
        main.add(dest, item)
        return p.copy(clips = main + p.overlayClips)
    }

    fun setAspect(p: Project, w: Int, h: Int): Project = if (w > 0 && h > 0) p.copy(aspectW = w, aspectH = h) else p

    fun addClip(p: Project, c: Clip): Project = p.copy(clips = p.clips + c)

    fun addClips(p: Project, clips: List<Clip>): Project =
        if (clips.isEmpty()) p else p.copy(clips = p.clips + clips)

    fun delete(p: Project, clipId: String): Project = p.copy(
        clips = p.clips.filterNot { it.id == clipId },
        effects = p.effects.filterNot { it.clipId == clipId },
    )

    fun setClipVolume(p: Project, clipId: String, volume: Float): Project {
        val clamped = volume.coerceIn(0f, EditRules.MAX_VOLUME)
        return p.copy(clips = p.clips.map { if (it.id == clipId) it.copy(volume = clamped) else it })
    }

    // --- Overlay (M4) ---

    fun addOverlayClip(p: Project, clip: Clip, startMs: Long): Project {
        val overlay = clip.copy(
            trackKind = TrackKind.OVERLAY,
            timelineStartMs = startMs.coerceAtLeast(0L),
            scale = 0.5f,
        )
        return p.copy(clips = p.clips + overlay)
    }

    fun transformOverlay(
        p: Project,
        clipId: String,
        posX: Float? = null,
        posY: Float? = null,
        scale: Float? = null,
        rotationDeg: Float? = null,
        opacity: Float? = null,
    ): Project = p.copy(
        clips = p.clips.map { c ->
            if (c.id != clipId || c.trackKind != TrackKind.OVERLAY) c else c.copy(
                posX = (posX ?: c.posX).coerceIn(0f, 1f),
                posY = (posY ?: c.posY).coerceIn(0f, 1f),
                scale = (scale ?: c.scale).coerceIn(0.2f, 3.0f),
                rotationDeg = rotationDeg ?: c.rotationDeg,
                opacity = (opacity ?: c.opacity).coerceIn(0f, 1f),
            )
        },
    )

    fun setOverlayTiming(p: Project, clipId: String, startMs: Long): Project = p.copy(
        clips = p.clips.map { c ->
            if (c.id != clipId || c.trackKind != TrackKind.OVERLAY) c
            else c.copy(timelineStartMs = startMs.coerceAtLeast(0L))
        },
    )

    // --- Kecepatan, Kurva, Freeze, Reverse (M4) ---

    fun setClipSpeed(p: Project, clipId: String, speed: Float): Project {
        val clamped = speed.coerceIn(EditRules.MIN_SPEED, EditRules.MAX_SPEED)
        return p.copy(
            clips = p.clips.map { c ->
                if (c.id != clipId) c else c.copy(speed = clamped, speedCurve = emptyList())
            },
        )
    }

    fun setClipSpeedCurve(p: Project, clipId: String, points: List<SpeedPoint>): Project {
        if (points.size < 2) return p
        val safe = points.map {
            SpeedPoint(
                fraction = it.fraction.coerceIn(0f, 1f),
                speed = it.speed.coerceIn(EditRules.MIN_SPEED, EditRules.MAX_CURVE_SPEED),
            )
        }.sortedBy { it.fraction }
        return p.copy(
            clips = p.clips.map { c ->
                if (c.id != clipId) c else c.copy(speedCurve = safe)
            },
        )
    }

    fun toggleReverse(p: Project, clipId: String): Project = p.copy(
        clips = p.clips.map { c ->
            if (c.id != clipId || c.isImage) c else c.copy(isReversed = !c.isReversed)
        },
    )

    /** Sisipkan klip bingkai beku berdurasi [freezeDurationMs] pada waktu global [atGlobalMs]. */
    fun freezeFrame(p: Project, clipId: String, atGlobalMs: Long, freezeDurationMs: Long = EditRules.DEFAULT_FREEZE_MS): Project {
        val main = p.mainClips
        val targetIdx = main.indexOfFirst { it.id == clipId }
        if (targetIdx < 0) return p
        val c = main[targetIdx]
        val safeFreezeDur = freezeDurationMs.coerceAtLeast(EditRules.MIN_CLIP_MS)

        var clipStartGlobal = 0L
        for (i in 0 until targetIdx) clipStartGlobal += main[i].timelineDurationMs
        val relGlobal = (atGlobalMs - clipStartGlobal).coerceIn(0L, c.timelineDurationMs)
        val atSourceMs = (c.sourceInMs + (relGlobal * c.effectiveSpeed).toLong()).coerceIn(c.sourceInMs, c.sourceOutMs)

        val freezeClip = Clip(
            uri = c.uri,
            sourceDurationMs = 30_000L,
            sourceInMs = 0L,
            sourceOutMs = safeFreezeDur,
            displayName = (c.displayName ?: "Klip") + " (Beku)",
            isImage = true,
            volume = 0f,
        )

        val newMain = mutableListOf<Clip>()
        for (i in main.indices) {
            if (i != targetIdx) {
                newMain.add(main[i])
            } else {
                val canSplit = atSourceMs - c.sourceInMs >= EditRules.MIN_CLIP_MS &&
                    c.sourceOutMs - atSourceMs >= EditRules.MIN_CLIP_MS
                if (canSplit) {
                    newMain.add(c.copy(sourceOutMs = atSourceMs))
                    newMain.add(freezeClip)
                    newMain.add(c.copy(id = UUID.randomUUID().toString(), sourceInMs = atSourceMs))
                } else if (relGlobal <= c.timelineDurationMs / 2) {
                    newMain.add(freezeClip)
                    newMain.add(c)
                } else {
                    newMain.add(c)
                    newMain.add(freezeClip)
                }
            }
        }
        return p.copy(clips = newMain + p.overlayClips)
    }

    // --- Efek, Filter, Adjust, Animasi, Transisi (M4) ---

    fun applyClipEffect(
        p: Project,
        clipId: String,
        kind: EffectKind,
        presetKey: String,
        intensity: Float = 1.0f,
        durationMs: Long? = null,
        params: Map<String, Float> = emptyMap(),
    ): Project {
        val clip = p.clips.firstOrNull { it.id == clipId } ?: return p
        val safeDuration = if (kind == EffectKind.TRANSITION_OUT || kind == EffectKind.ANIMATION_IN || kind == EffectKind.ANIMATION_OUT || kind == EffectKind.ANIMATION_COMBO) {
            val requested = (durationMs ?: 500L).coerceAtLeast(EditRules.MIN_TRANSITION_MS)
            val maxAllowed = if (kind == EffectKind.TRANSITION_OUT) {
                val main = p.mainClips
                val idx = main.indexOfFirst { it.id == clipId }
                if (idx < 0 || idx >= main.lastIndex) return p
                val next = main[idx + 1]
                minOf(clip.timelineDurationMs, next.timelineDurationMs, EditRules.MAX_TRANSITION_MS)
                    .coerceAtLeast(EditRules.MIN_TRANSITION_MS)
            } else {
                clip.timelineDurationMs.coerceAtLeast(EditRules.MIN_TRANSITION_MS)
            }
            requested.coerceAtMost(maxAllowed)
        } else {
            durationMs
        }

        val effect = ClipEffect(
            clipId = clipId,
            kind = kind,
            presetKey = presetKey,
            intensity = intensity.coerceIn(0f, 1f),
            durationMs = safeDuration,
            params = params,
        )
        val filtered = p.effects.filterNot { it.clipId == clipId && it.kind == kind }
        return p.copy(effects = filtered + effect)
    }

    fun removeClipEffect(p: Project, clipId: String, kind: EffectKind): Project =
        p.copy(effects = p.effects.filterNot { it.clipId == clipId && it.kind == kind })

    // --- Stiker (M4) ---

    fun addSticker(p: Project, item: StickerItem): Project {
        val safe = item.copy(
            startMs = item.startMs.coerceAtLeast(0L),
            durationMs = item.durationMs.coerceAtLeast(EditRules.MIN_STICKER_MS),
            posX = item.posX.coerceIn(0f, 1f),
            posY = item.posY.coerceIn(0f, 1f),
            scale = item.scale.coerceIn(0.2f, 3.0f),
        )
        return p.copy(stickers = p.stickers + safe)
    }

    fun transformSticker(
        p: Project,
        stickerId: String,
        posX: Float? = null,
        posY: Float? = null,
        scale: Float? = null,
        rotationDeg: Float? = null,
    ): Project = p.copy(
        stickers = p.stickers.map { s ->
            if (s.id != stickerId) s else s.copy(
                posX = (posX ?: s.posX).coerceIn(0f, 1f),
                posY = (posY ?: s.posY).coerceIn(0f, 1f),
                scale = (scale ?: s.scale).coerceIn(0.2f, 3.0f),
                rotationDeg = rotationDeg ?: s.rotationDeg,
            )
        },
    )

    fun setStickerTiming(p: Project, stickerId: String, startMs: Long, durationMs: Long): Project = p.copy(
        stickers = p.stickers.map { s ->
            if (s.id != stickerId) s else s.copy(
                startMs = startMs.coerceAtLeast(0L),
                durationMs = durationMs.coerceAtLeast(EditRules.MIN_STICKER_MS),
            )
        },
    )

    fun deleteSticker(p: Project, stickerId: String): Project =
        p.copy(stickers = p.stickers.filterNot { it.id == stickerId })

    // --- Teks (M3) ---

    fun addText(p: Project, item: TextItem): Project {
        if (item.content.isBlank()) return p
        val safeItem = item.copy(
            startMs = item.startMs.coerceAtLeast(0L),
            durationMs = item.durationMs.coerceAtLeast(EditRules.MIN_TEXT_MS),
            sizeSp = item.sizeSp.coerceIn(EditRules.MIN_TEXT_SIZE_SP, EditRules.MAX_TEXT_SIZE_SP),
            posX = item.posX.coerceIn(0f, 1f),
            posY = item.posY.coerceIn(0f, 1f),
        )
        return p.copy(textItems = p.textItems + safeItem)
    }

    fun updateText(
        p: Project,
        textId: String,
        content: String? = null,
        fontKey: String? = null,
        sizeSp: Float? = null,
        colorArgb: Int? = null,
    ): Project {
        if (content != null && content.isBlank()) return p
        return p.copy(
            textItems = p.textItems.map { t ->
                if (t.id != textId) t else t.copy(
                    content = content ?: t.content,
                    fontKey = fontKey ?: t.fontKey,
                    sizeSp = (sizeSp ?: t.sizeSp).coerceIn(EditRules.MIN_TEXT_SIZE_SP, EditRules.MAX_TEXT_SIZE_SP),
                    colorArgb = colorArgb ?: t.colorArgb,
                )
            },
        )
    }

    fun moveTextPosition(p: Project, textId: String, posX: Float, posY: Float): Project = p.copy(
        textItems = p.textItems.map { t ->
            if (t.id != textId) t else t.copy(
                posX = posX.coerceIn(0f, 1f),
                posY = posY.coerceIn(0f, 1f),
            )
        },
    )

    fun setTextTiming(p: Project, textId: String, startMs: Long, durationMs: Long): Project = p.copy(
        textItems = p.textItems.map { t ->
            if (t.id != textId) t else t.copy(
                startMs = startMs.coerceAtLeast(0L),
                durationMs = durationMs.coerceAtLeast(EditRules.MIN_TEXT_MS),
            )
        },
    )

    fun deleteText(p: Project, textId: String): Project =
        p.copy(textItems = p.textItems.filterNot { it.id == textId })

    // --- Audio (M3) ---

    fun addAudio(p: Project, item: AudioItem): Project {
        val safeIn = item.sourceInMs.coerceIn(0L, (item.sourceDurationMs - EditRules.MIN_AUDIO_MS).coerceAtLeast(0L))
        val safeOut = item.sourceOutMs.coerceIn(
            (safeIn + EditRules.MIN_AUDIO_MS).coerceAtMost(item.sourceDurationMs),
            item.sourceDurationMs,
        )
        val safeItem = item.copy(
            startMs = item.startMs.coerceAtLeast(0L),
            sourceInMs = safeIn,
            sourceOutMs = safeOut,
            volume = item.volume.coerceIn(0f, EditRules.MAX_VOLUME),
        )
        return p.copy(audioItems = p.audioItems + safeItem)
    }

    fun setAudioVolume(p: Project, audioId: String, volume: Float): Project {
        val clamped = volume.coerceIn(0f, EditRules.MAX_VOLUME)
        return p.copy(audioItems = p.audioItems.map { if (it.id == audioId) it.copy(volume = clamped) else it })
    }

    fun setAudioTiming(p: Project, audioId: String, startMs: Long, inMs: Long, outMs: Long): Project = p.copy(
        audioItems = p.audioItems.map { a ->
            if (a.id != audioId) a else {
                val safeIn = inMs.coerceIn(0L, (a.sourceDurationMs - EditRules.MIN_AUDIO_MS).coerceAtLeast(0L))
                val safeOut = outMs.coerceIn(
                    (safeIn + EditRules.MIN_AUDIO_MS).coerceAtMost(a.sourceDurationMs),
                    a.sourceDurationMs,
                )
                a.copy(
                    startMs = startMs.coerceAtLeast(0L),
                    sourceInMs = safeIn,
                    sourceOutMs = safeOut,
                )
            }
        },
    )

    fun deleteAudio(p: Project, audioId: String): Project =
        p.copy(audioItems = p.audioItems.filterNot { it.id == audioId })

    // --- M5: Auto Captions, Template Teks, Font, Fade Audio, Keyframe, Watermark ---

    fun addCaptions(p: Project, captions: List<TextItem>): Project {
        val valid = captions.filter { it.content.isNotBlank() }.map {
            it.copy(
                source = TextSource.CAPTION,
                startMs = it.startMs.coerceAtLeast(0L),
                durationMs = it.durationMs.coerceAtLeast(EditRules.MIN_TEXT_MS),
            )
        }
        return if (valid.isEmpty()) p else p.copy(textItems = p.textItems + valid)
    }

    fun mergeTextWithNext(p: Project, textId: String): Project {
        val sorted = p.textItems.sortedBy { it.startMs }
        val idx = sorted.indexOfFirst { it.id == textId }
        if (idx < 0 || idx >= sorted.lastIndex) return p
        val cur = sorted[idx]
        val nxt = sorted[idx + 1]
        val endMs = maxOf(cur.startMs + cur.durationMs, nxt.startMs + nxt.durationMs)
        val merged = cur.copy(
            content = "${cur.content.trim()} ${nxt.content.trim()}".trim(),
            durationMs = (endMs - cur.startMs).coerceAtLeast(EditRules.MIN_TEXT_MS),
        )
        val result = sorted.toMutableList().apply {
            set(idx, merged)
            removeAt(idx + 1)
        }
        return p.copy(textItems = result)
    }

    fun splitTextLine(p: Project, textId: String, splitCharIndex: Int): Project {
        val item = p.textItems.firstOrNull { it.id == textId } ?: return p
        val trimmed = item.content.trim()
        if (trimmed.length < 2 || item.durationMs < EditRules.MIN_TEXT_MS * 2) return p
        val splitAt = splitCharIndex.coerceIn(1, trimmed.lastIndex)
        val leftText = trimmed.substring(0, splitAt).trim()
        val rightText = trimmed.substring(splitAt).trim()
        if (leftText.isEmpty() || rightText.isEmpty()) return p
        val halfDur = item.durationMs / 2
        val left = item.copy(content = leftText, durationMs = halfDur)
        val right = item.copy(
            id = UUID.randomUUID().toString(),
            content = rightText,
            startMs = item.startMs + halfDur,
            durationMs = (item.durationMs - halfDur).coerceAtLeast(EditRules.MIN_TEXT_MS),
        )
        val nextList = p.textItems.flatMap { if (it.id == textId) listOf(left, right) else listOf(it) }
        return p.copy(textItems = nextList)
    }

    fun applyTextTemplate(
        p: Project,
        textId: String,
        templateKey: String,
        fontKey: String,
        sizeSp: Float,
        colorArgb: Int,
    ): Project = p.copy(
        textItems = p.textItems.map { t ->
            if (t.id != textId) t else t.copy(
                templateKey = templateKey,
                fontKey = fontKey,
                sizeSp = sizeSp.coerceIn(EditRules.MIN_TEXT_SIZE_SP, EditRules.MAX_TEXT_SIZE_SP),
                colorArgb = colorArgb,
            )
        },
    )

    fun addUserFont(p: Project, font: UserFont): Project {
        if (font.filePath.isBlank() || p.userFonts.any { it.filePath == font.filePath }) return p
        return p.copy(userFonts = p.userFonts + font)
    }

    fun setAudioFade(p: Project, audioId: String, fadeInMs: Long, fadeOutMs: Long): Project = p.copy(
        audioItems = p.audioItems.map { a ->
            if (a.id != audioId) a else {
                val maxFade = a.durationMs
                a.copy(
                    fadeInMs = fadeInMs.coerceIn(0L, maxFade),
                    fadeOutMs = fadeOutMs.coerceIn(0L, maxFade),
                )
            }
        },
    )

    fun upsertKeyframe(p: Project, kf: Keyframe): Project {
        val safe = kf.copy(timeMs = kf.timeMs.coerceAtLeast(0L))
        val filtered = p.keyframes.filterNot {
            it.targetId == safe.targetId && it.property == safe.property && it.timeMs == safe.timeMs
        }
        return p.copy(keyframes = filtered + safe)
    }

    fun deleteKeyframe(p: Project, targetId: String, property: KeyframeProperty, timeMs: Long): Project =
        p.copy(
            keyframes = p.keyframes.filterNot {
                it.targetId == targetId && it.property == property && it.timeMs == timeMs
            },
        )

    fun setWatermarkEnabled(p: Project, enabled: Boolean): Project = p.copy(watermarkEnabled = enabled)

    // --- M6: Noise Reduction, Low-Quality Preview, Auto Cut, Tracking, Template ---

    fun setNoiseReduction(p: Project, clipId: String, enabled: Boolean, threshold: Float): Project {
        val safeThresh = threshold.coerceIn(0.01f, 0.3f)
        return p.copy(
            clips = p.clips.map { c ->
                if (c.id != clipId || c.isImage) c else c.copy(noiseReductionEnabled = enabled, noiseThreshold = safeThresh)
            },
        )
    }

    fun setLowQualityPreview(p: Project, enabled: Boolean): Project = p.copy(lowQualityPreview = enabled)

    /** Terapkan titik potong (relatif terhadap klip dalam ms) menjadi beberapa klip di timeline. */
    fun applyAutoCuts(p: Project, clipId: String, relativeCutPointsMs: List<Long>): Project {
        val sortedCuts = relativeCutPointsMs.distinct().sorted()
        if (sortedCuts.isEmpty()) return p
        var cur = p
        val target = cur.clips.firstOrNull { it.id == clipId } ?: return p
        var activeClipId = target.id
        var prevSourceMs = target.sourceInMs
        for (relMs in sortedCuts) {
            val cutSourceMs = target.sourceInMs + relMs
            if (cutSourceMs - prevSourceMs >= EditRules.MIN_CLIP_MS && target.sourceOutMs - cutSourceMs >= EditRules.MIN_CLIP_MS) {
                val beforeIds = cur.clips.map { it.id }.toSet()
                cur = split(cur, activeClipId, cutSourceMs)
                val newRight = cur.clips.firstOrNull { it.id !in beforeIds }
                if (newRight != null) {
                    activeClipId = newRight.id
                    prevSourceMs = cutSourceMs
                }
            }
        }
        return cur
    }

    fun applyTrackingKeyframes(p: Project, targetId: String, generated: List<Keyframe>): Project {
        val cleaned = p.keyframes.filterNot {
            it.targetId == targetId && (it.property == KeyframeProperty.POS_X || it.property == KeyframeProperty.POS_Y)
        }
        return p.copy(keyframes = cleaned + generated)
    }

    fun setClipAspectMode(p: Project, clipId: String, aspectMode: ClipAspectMode): Project =
        p.copy(clips = p.clips.map { c -> if (c.id == clipId) c.copy(aspectMode = aspectMode) else c })

    fun applyTemplate(p: Project, template: VideoTemplate, providedClips: List<Clip>): Project {
        val pool = providedClips.filter { it.trackKind == TrackKind.MAIN }.ifEmpty { providedClips }
        if (pool.isEmpty() || template.slots.isEmpty()) return p
        val safeSpeed = template.speed.coerceIn(0.25f, 4.0f)
        val slottedClips = template.slots.mapIndexed { idx, slot ->
            val src = pool[idx % pool.size]
            val pass = idx / pool.size
            if (src.isImage) {
                src.copy(
                    id = UUID.randomUUID().toString(),
                    sourceInMs = 0L,
                    sourceOutMs = slot.durationMs.coerceIn(EditRules.MIN_CLIP_MS, src.sourceDurationMs.coerceAtLeast(EditRules.MIN_CLIP_MS)),
                    speed = safeSpeed,
                    trackKind = TrackKind.MAIN,
                )
            } else {
                val desiredSourceDur = (slot.durationMs * safeSpeed).toLong().coerceIn(EditRules.MIN_CLIP_MS, src.sourceDurationMs)
                val maxStart = (src.sourceDurationMs - desiredSourceDur).coerceAtLeast(0L)
                val startOffset = if (maxStart > 0L && pass > 0) ((pass * desiredSourceDur) % (maxStart + 1L)) else 0L
                src.copy(
                    id = UUID.randomUUID().toString(),
                    sourceInMs = startOffset,
                    sourceOutMs = (startOffset + desiredSourceDur).coerceAtMost(src.sourceDurationMs),
                    speed = safeSpeed,
                    trackKind = TrackKind.MAIN,
                )
            }
        }
        val texts = if (!template.defaultText.isNullOrBlank()) {
            listOf(
                TextItem(
                    content = template.defaultText,
                    startMs = 0L,
                    durationMs = slottedClips.first().timelineDurationMs,
                    fontKey = template.textFontKey,
                    colorArgb = template.textColorArgb,
                )
            )
        } else {
            p.textItems
        }
        val overlayIds = p.overlayClips.map { it.id }.toSet()
        val preservedOverlayEffects = p.effects.filter { it.clipId in overlayIds }
        val tplEffects = buildList {
            addAll(preservedOverlayEffects)
            slottedClips.forEachIndexed { idx, c ->
                template.filterKey?.let { fk ->
                    add(ClipEffect(clipId = c.id, kind = EffectKind.FILTER, presetKey = fk, intensity = template.filterIntensity))
                }
                template.effectKey?.let { ek ->
                    add(ClipEffect(clipId = c.id, kind = EffectKind.EFFECT, presetKey = ek, intensity = 0.9f))
                }
                template.animInKey?.let { ai ->
                    add(ClipEffect(clipId = c.id, kind = EffectKind.ANIMATION_IN, presetKey = ai, durationMs = 350L))
                }
                template.animOutKey?.let { ao ->
                    add(ClipEffect(clipId = c.id, kind = EffectKind.ANIMATION_OUT, presetKey = ao, durationMs = 350L))
                }
                template.animComboKey?.let { ac ->
                    add(ClipEffect(clipId = c.id, kind = EffectKind.ANIMATION_COMBO, presetKey = ac, durationMs = 500L))
                }
                if (idx < slottedClips.lastIndex && template.transitionKey != null) {
                    add(ClipEffect(clipId = c.id, kind = EffectKind.TRANSITION_OUT, presetKey = template.transitionKey, durationMs = 280L))
                }
            }
        }
        return p.copy(
            aspectW = template.aspectW,
            aspectH = template.aspectH,
            clips = slottedClips + p.overlayClips,
            effects = tplEffects,
            textItems = texts,
        )
    }


}

class UndoStack(initial: Project) {
    private val past = ArrayDeque<Project>()
    private val future = ArrayDeque<Project>()
    var current: Project = initial
        private set

    val canUndo get() = past.isNotEmpty()
    val canRedo get() = future.isNotEmpty()

    fun push(next: Project) {
        if (next == current) return
        past.addLast(current); current = next; future.clear()
    }
    fun undo(): Project { if (past.isNotEmpty()) { future.addFirst(current); current = past.removeLast() }; return current }
    fun redo(): Project { if (future.isNotEmpty()) { past.addLast(current); current = future.removeFirst() }; return current }
}
