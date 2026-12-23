package com.example.core

import kotlin.math.exp

/** Synthetic preview mapping only; distances and heights are illustrative, not RAGE units. */
object ModifierFogPreview {
    fun opacity(values: Map<String, Float>, distance: Float, height: Float): Float {
        fun value(tag: String, fallback: Float) = values[tag]?.takeIf { it.isFinite() } ?: fallback
        val density = value("fog_density", 0f).coerceIn(0f, 10f)
        val start = value("fog_start", 0f).coerceIn(0f, 1000f)
        val falloff = value("fog_falloff", 0f).coerceIn(0f, 10f)
        val base = value("fog_base_height", 0f).coerceIn(-1000f, 1000f)
        val alpha = value("fog_alpha", 1f).coerceIn(0f, 1f)
        val haze = value("fog_haze_density", 0f).coerceIn(0f, 1f)
        val depth = (distance - start).coerceAtLeast(0f) / 200f
        val heightFactor = exp(-falloff * (height - base).coerceAtLeast(0f) / 100f)
        val fog = (1f - exp(-density * depth)) * heightFactor * alpha
        return (fog + (1f - fog) * haze * (distance / 1000f).coerceIn(0f, 1f)).coerceIn(0f, 1f)
    }
}
