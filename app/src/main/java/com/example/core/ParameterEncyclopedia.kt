package com.example.core

data class ParameterExplanation(val english: String, val indonesian: String, val performanceWarning: Boolean = false)

object ParameterEncyclopedia {
    private val entries = mapOf(
        "postfx_correct_contrast" to ParameterExplanation("Contrast adjustment. Higher values may increase separation between dark and bright tones.", "Penyesuaian kontras. Nilai tinggi dapat memperbesar perbedaan antara bagian gelap dan terang.", true),
        "postfx_contrast" to ParameterExplanation("Contrast-related adjustment; exact response depends on the renderer.", "Penyesuaian terkait kontras; respons tepat bergantung pada renderer.", true),
        "postfx_saturation" to ParameterExplanation("Color saturation adjustment; higher values may produce stronger colors.", "Penyesuaian saturasi warna; nilai tinggi dapat menghasilkan warna lebih kuat.", true),
        "postfx_desaturation" to ParameterExplanation("Desaturation adjustment; increasing it generally reduces color intensity.", "Penyesuaian desaturasi; peningkatan umumnya mengurangi intensitas warna.", true),
        "postfx_exposure" to ParameterExplanation("Exposure-related adjustment affecting perceived scene brightness.", "Penyesuaian terkait exposure yang memengaruhi kecerahan adegan."),
        "postfx_intensity_bloom" to ParameterExplanation("Bloom intensity adjustment affecting glow around bright areas.", "Penyesuaian intensitas bloom yang memengaruhi pijar di sekitar area terang.", true),
        "light_dir_mult" to ParameterExplanation("Directional lighting multiplier.", "Pengali pencahayaan terarah.")
    )

    fun lookup(tag: String): ParameterExplanation? = entries[tag.lowercase()]
}
