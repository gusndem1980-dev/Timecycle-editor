package com.example.core

/** Editor policy, not verified game engine limits. */
object ModifierRangeRegistry {
    fun bounds(tagName: String, original: Float, current: Float, rangeMode: String): Pair<Float, Float> {
        require(original.isFinite() && current.isFinite())
        val tag = tagName.lowercase()
        val booleanControl = tag == "dof_enable_hq"
        val normalizedControl = tag in setOf("fog_alpha", "dof_blur_far", "dof_blur_mid", "dof_hq_shallowdof", "dof_hq_smallblur")
        val nonNegativeControl = tag in setOf("fog_density", "fog_start", "fog_falloff", "fog_haze_density", "screen_blur_intensity", "environmental_blur_size", "postfx_motionblurlength", "dof_far", "dof_hq_farplane_in", "dof_hq_farplane_out", "dof_hq_nearplane_in", "dof_hq_nearplane_out", "postfx_intensity_bloom")
        val baseSpan = maxOf(kotlin.math.abs(original), 0.1f)
        val factor = if (rangeMode == "Safe") 0.5f else 3f
        val proposedLower = original - baseSpan * factor
        val proposedUpper = original + baseSpan * factor
        val lower = when {
            booleanControl -> 0f
            rangeMode == "Expert" -> minOf(0f, original, current)
            normalizedControl -> proposedLower.coerceIn(0f, 0.999f)
            nonNegativeControl -> maxOf(0f, proposedLower)
            else -> proposedLower
        }
        val upper = when {
            booleanControl -> 1f
            rangeMode == "Expert" -> maxOf(0f, original, current) + baseSpan
            normalizedControl -> proposedUpper.coerceIn(lower + 0.001f, 1f)
            else -> maxOf(lower + 0.001f, proposedUpper)
        }
        return lower to upper
    }

    fun boundedValue(value: Float, original: Float, bounds: Pair<Float, Float>, rangeMode: String): Float {
        require(value.isFinite())
        return if (rangeMode == "Expert" || value == original) value else value.coerceIn(bounds.first, bounds.second)
    }
    fun step(tagName: String, bounds: Pair<Float, Float>): Double {
        val tag = tagName.lowercase()
        val preferred = when {
            tag == "dof_enable_hq" -> 1.0
            tag == "dof_far" || "plane_" in tag || tag == "fog_start" || tag == "fog_base_height" -> 1.0
            else -> 0.001
        }
        val width = bounds.second.toDouble() - bounds.first.toDouble()
        return if (tag == "dof_enable_hq") 1.0 else minOf(preferred, width / 10.0).coerceAtLeast(0.000001)
    }

    fun quantizedToken(tagName: String, value: Float, original: Float, originalToken: String, bounds: Pair<Float, Float>, rangeMode: String): String {
        require(value.isFinite())
        if (value == original) return originalToken
        val bounded = boundedValue(value, original, bounds, rangeMode).toDouble()
        val step = step(tagName, bounds)
        val rounded = (kotlin.math.round(bounded / step) * step).coerceIn(bounds.first.toDouble(), bounds.second.toDouble())
        return java.math.BigDecimal.valueOf(rounded).setScale(6, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    }
}
