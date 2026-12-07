package com.contoh.editor.domain

/** Evaluator murni untuk interpolasi keyframe (linear dan ease) yang dipakai preview dan ekspor. */
object KeyframeEvaluator {
    fun evaluate(
        keyframes: List<Keyframe>,
        targetId: String,
        property: KeyframeProperty,
        localTimeMs: Long,
        defaultValue: Float,
    ): Float {
        val pts = keyframes
            .filter { it.targetId == targetId && it.property == property }
            .sortedBy { it.timeMs }
        if (pts.isEmpty()) return defaultValue
        if (localTimeMs <= pts.first().timeMs) return pts.first().value
        if (localTimeMs >= pts.last().timeMs) return pts.last().value

        for (i in 0 until pts.lastIndex) {
            val a = pts[i]
            val b = pts[i + 1]
            if (localTimeMs in a.timeMs..b.timeMs) {
                val span = (b.timeMs - a.timeMs).toFloat()
                if (span <= 0f) return b.value
                val t = ((localTimeMs - a.timeMs) / span).coerceIn(0f, 1f)
                val eased = applyEasing(t, b.easing)
                return a.value + (b.value - a.value) * eased
            }
        }
        return defaultValue
    }

    fun applyEasing(t: Float, easing: KeyframeEasing): Float {
        val x = t.coerceIn(0f, 1f)
        return when (easing) {
            KeyframeEasing.LINEAR -> x
            KeyframeEasing.EASE_IN -> x * x
            KeyframeEasing.EASE_OUT -> 1f - (1f - x) * (1f - x)
            KeyframeEasing.EASE_IN_OUT -> if (x < 0.5f) 2f * x * x else 1f - (-2f * x + 2f) * (-2f * x + 2f) / 2f
        }
    }
}
