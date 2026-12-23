package com.example.core

/** Preview-only lighting approximation. */
object ModifierLightingPreview {
    fun intensity(values: Map<String, Float>, night: Boolean): Float {
        val direct = (values["light_dir_mult"] ?: 1f).coerceIn(0f, 4f)
        val ambient = (values["light_amb_mult"] ?: values["ambient_mult"] ?: 1f).coerceIn(0f, 4f)
        return (direct * (if (night) .15f else .65f) + ambient * (if (night) .85f else .35f)).coerceIn(0f, 3f)
    }
    fun channel(values: Map<String, Float>, channel: String): Float =
        (values["light_dir_col_" + channel] ?: 1f).coerceIn(0f, 2f)
    fun artificial(values: Map<String, Float>): Float =
        (values["light_artificial_intensity"] ?: values["light_artificial_mult"] ?: 1f).coerceIn(0f, 3f)
    fun shadow(values: Map<String, Float>): Float =
        (values["shadow_intensity"] ?: 1f).coerceIn(0f, 1f)
}
