package com.example.core

/**
 * Non-destructive preset grading profiles that EDIT real GTA V XML tags in-place
 * (preserving comments, attributes, regions, modifiers, untouched tags, and token formatting)
 * instead of overwriting imported files with synthetic templates.
 */
object PresetGradingEngine {

    data class GradeProfile(
        val id: String,
        val title: String,
        val subtitle: String,
        val sourceNote: String,
        val accentHex: Long,
        // Sky / Atmosphere RGB multipliers
        val zenithTint: Triple<Double, Double, Double>,
        val azimuthTint: Triple<Double, Double, Double>,
        val sunTint: Triple<Double, Double, Double>,
        val cloudTint: Triple<Double, Double, Double>,
        val fogTint: Triple<Double, Double, Double>,
        val lightDirTint: Triple<Double, Double, Double>,
        val ambientTint: Triple<Double, Double, Double>,
        val waterTint: Triple<Double, Double, Double>,
        // Scalar multipliers & offsets (weather 13-slot & modifier value slot 0)
        val lightDirMult: Double,
        val sunHdrMult: Double,
        val fogDensityMult: Double,
        val cloudStrengthMult: Double,
        val artificialExtMult: Double,
        val exposureOffset: Double,
        val desaturationMult: Double, // GTA V postfx_desaturation: 0 = full color, 1 = grayscale. Higher mult = richer color.
        val bloomMult: Double,
        val correctColTint: Triple<Double, Double, Double>,
        val shiftColTint: Triple<Double, Double, Double>,
    )

    val profiles: List<GradeProfile> = listOf(
        GradeProfile(
            id = "nve_style",
            title = "NVE Style",
            subtitle = "Photorealistic SoCal",
            sourceNote = "Grade non-destruktif inspirasi NaturalVision Evolved",
            accentHex = 0xFFFFB347L,
            zenithTint = Triple(0.92, 1.00, 1.10),
            azimuthTint = Triple(1.04, 1.00, 1.04),
            sunTint = Triple(1.06, 0.98, 0.90),
            cloudTint = Triple(1.02, 1.00, 0.98),
            fogTint = Triple(0.98, 1.00, 1.06),
            lightDirTint = Triple(1.04, 0.99, 0.94),
            ambientTint = Triple(0.96, 1.00, 1.08),
            waterTint = Triple(0.90, 1.02, 1.10),
            lightDirMult = 1.08,
            sunHdrMult = 1.10,
            fogDensityMult = 0.85,
            cloudStrengthMult = 1.00,
            artificialExtMult = 1.10,
            exposureOffset = 0.05,
            desaturationMult = 1.04,
            bloomMult = 1.12,
            correctColTint = Triple(1.02, 1.00, 0.98),
            shiftColTint = Triple(1.02, 1.00, 0.96),
        ),
        GradeProfile(
            id = "quantv_style",
            title = "QuantV Style",
            subtitle = "Vibrant Contrast",
            sourceNote = "Grade non-destruktif inspirasi QuantV",
            accentHex = 0xFF38D6FFL,
            zenithTint = Triple(0.84, 1.02, 1.24),
            azimuthTint = Triple(1.12, 0.98, 1.12),
            sunTint = Triple(1.10, 0.96, 0.84),
            cloudTint = Triple(1.08, 1.00, 1.06),
            fogTint = Triple(0.95, 1.02, 1.14),
            lightDirTint = Triple(1.08, 1.00, 0.92),
            ambientTint = Triple(0.90, 1.02, 1.18),
            waterTint = Triple(0.84, 1.08, 1.24),
            lightDirMult = 1.20,
            sunHdrMult = 1.25,
            fogDensityMult = 0.72,
            cloudStrengthMult = 1.12,
            artificialExtMult = 1.30,
            exposureOffset = 0.12,
            desaturationMult = 1.18,
            bloomMult = 1.35,
            correctColTint = Triple(1.04, 1.02, 1.08),
            shiftColTint = Triple(1.05, 0.99, 0.95),
        ),
        GradeProfile(
            id = "chromatic",
            title = "Chromatic",
            subtitle = "Teal & Orange Grade",
            sourceNote = "Grade non-destruktif Chromatic / Cinema LUT",
            accentHex = 0xFFF472B6L,
            zenithTint = Triple(0.76, 1.06, 1.18),
            azimuthTint = Triple(1.18, 0.94, 0.86),
            sunTint = Triple(1.16, 0.90, 0.72),
            cloudTint = Triple(1.10, 0.96, 0.88),
            fogTint = Triple(0.86, 1.04, 1.08),
            lightDirTint = Triple(1.14, 0.94, 0.80),
            ambientTint = Triple(0.78, 1.06, 1.14),
            waterTint = Triple(0.72, 1.14, 1.16),
            lightDirMult = 1.15,
            sunHdrMult = 1.18,
            fogDensityMult = 0.92,
            cloudStrengthMult = 1.08,
            artificialExtMult = 1.22,
            exposureOffset = 0.08,
            desaturationMult = 1.22,
            bloomMult = 1.28,
            correctColTint = Triple(1.06, 1.00, 0.96),
            shiftColTint = Triple(1.08, 0.96, 0.88),
        ),
        GradeProfile(
            id = "enhanced_visualv",
            title = "Enhanced",
            subtitle = "Clean Neutral",
            sourceNote = "Grade non-destruktif inspirasi VisualV (bersih netral)",
            accentHex = 0xFF34D399L,
            zenithTint = Triple(0.88, 1.04, 1.16),
            azimuthTint = Triple(0.94, 1.02, 1.10),
            sunTint = Triple(1.00, 1.00, 1.04),
            cloudTint = Triple(0.98, 1.00, 1.04),
            fogTint = Triple(0.92, 1.02, 1.12),
            lightDirTint = Triple(0.98, 1.00, 1.04),
            ambientTint = Triple(0.92, 1.02, 1.12),
            waterTint = Triple(0.88, 1.04, 1.14),
            lightDirMult = 1.04,
            sunHdrMult = 1.04,
            fogDensityMult = 0.68,
            cloudStrengthMult = 0.95,
            artificialExtMult = 1.00,
            exposureOffset = 0.02,
            desaturationMult = 0.96,
            bloomMult = 0.88,
            correctColTint = Triple(0.96, 1.00, 1.04),
            shiftColTint = Triple(0.96, 1.00, 1.04),
        ),
        GradeProfile(
            id = "realistic_redux",
            title = "Realistic",
            subtitle = "Deep Shadows",
            sourceNote = "Grade non-destruktif inspirasi Redux / Photoreal",
            accentHex = 0xFFFF8C42L,
            zenithTint = Triple(0.90, 0.94, 0.98),
            azimuthTint = Triple(1.06, 0.96, 0.88),
            sunTint = Triple(1.08, 0.95, 0.84),
            cloudTint = Triple(0.98, 0.96, 0.94),
            fogTint = Triple(1.00, 0.98, 0.94),
            lightDirTint = Triple(1.06, 0.97, 0.90),
            ambientTint = Triple(0.90, 0.92, 0.96),
            waterTint = Triple(0.88, 0.94, 0.98),
            lightDirMult = 1.12,
            sunHdrMult = 1.16,
            fogDensityMult = 1.10,
            cloudStrengthMult = 1.06,
            artificialExtMult = 1.16,
            exposureOffset = -0.06,
            desaturationMult = 0.88,
            bloomMult = 1.18,
            correctColTint = Triple(1.02, 0.98, 0.94),
            shiftColTint = Triple(1.03, 0.98, 0.94),
        ),
        GradeProfile(
            id = "extrasunny",
            title = "EXTRASUNNY",
            subtitle = "Golden Hour",
            sourceNote = "Grade non-destruktif suasana cerah ekstrem",
            accentHex = 0xFFFBBF24L,
            zenithTint = Triple(0.92, 1.00, 1.12),
            azimuthTint = Triple(1.06, 1.00, 0.96),
            sunTint = Triple(1.12, 0.98, 0.84),
            cloudTint = Triple(1.04, 1.00, 0.96),
            fogTint = Triple(1.00, 1.00, 1.04),
            lightDirTint = Triple(1.08, 0.99, 0.90),
            ambientTint = Triple(0.94, 1.00, 1.08),
            waterTint = Triple(0.90, 1.02, 1.10),
            lightDirMult = 1.10,
            sunHdrMult = 1.12,
            fogDensityMult = 0.85,
            cloudStrengthMult = 0.95,
            artificialExtMult = 1.10,
            exposureOffset = 0.08,
            desaturationMult = 1.06,
            bloomMult = 1.18,
            correctColTint = Triple(1.03, 1.00, 0.96),
            shiftColTint = Triple(1.04, 0.99, 0.94),
        ),
        GradeProfile(
            id = "clear_neon",
            title = "Neon Night",
            subtitle = "Twilight Vice",
            sourceNote = "Grade non-destruktif Twilight / Synthwave",
            accentHex = 0xFFA78BFAL,
            zenithTint = Triple(1.18, 0.78, 1.32),
            azimuthTint = Triple(1.24, 0.78, 1.28),
            sunTint = Triple(1.18, 0.80, 1.18),
            cloudTint = Triple(1.14, 0.84, 1.24),
            fogTint = Triple(1.10, 0.82, 1.28),
            lightDirTint = Triple(1.12, 0.86, 1.22),
            ambientTint = Triple(1.08, 0.82, 1.26),
            waterTint = Triple(0.96, 0.84, 1.30),
            lightDirMult = 1.10,
            sunHdrMult = 1.20,
            fogDensityMult = 0.95,
            cloudStrengthMult = 1.08,
            artificialExtMult = 1.35,
            exposureOffset = 0.14,
            desaturationMult = 1.24,
            bloomMult = 1.45,
            correctColTint = Triple(1.06, 0.94, 1.12),
            shiftColTint = Triple(1.10, 0.92, 1.14),
        ),
        GradeProfile(
            id = "foggy_coast",
            title = "FOGGY_COAST",
            subtitle = "Kabut Pesisir",
            sourceNote = "Grade non-destruktif suasana kabut pesisir",
            accentHex = 0xFF94A3B8L,
            zenithTint = Triple(0.90, 1.00, 1.08),
            azimuthTint = Triple(0.96, 1.00, 1.04),
            sunTint = Triple(0.98, 1.00, 1.04),
            cloudTint = Triple(1.02, 1.02, 1.04),
            fogTint = Triple(0.96, 1.02, 1.10),
            lightDirTint = Triple(0.98, 1.00, 1.06),
            ambientTint = Triple(0.94, 1.02, 1.10),
            waterTint = Triple(0.90, 1.02, 1.10),
            lightDirMult = 0.94,
            sunHdrMult = 0.92,
            fogDensityMult = 1.35,
            cloudStrengthMult = 1.15,
            artificialExtMult = 1.05,
            exposureOffset = -0.04,
            desaturationMult = 0.90,
            bloomMult = 0.95,
            correctColTint = Triple(0.98, 1.00, 1.04),
            shiftColTint = Triple(0.98, 1.00, 1.04),
        ),
    )

    fun byId(id: String): GradeProfile? = profiles.firstOrNull { it.id == id }

    /**
     * Build atomic, idempotent edits against the engine's ORIGINAL tokens so switching
     * between presets never compounds values or destroys the imported XML structure.
     */
    fun computeEditsForEngine(
        engine: XmlTimecycleEngine,
        profile: GradeProfile,
        region: String? = null,
    ): List<ParamEdit> {
        val isModifier = engine.rootTagName == "timecycle_modifier_data"
        val edits = mutableListOf<ParamEdit>()
        for (param in engine.snapshotParameters()) {
            if (region != null && !param.group.substringAfterLast(" / ").equals(region, ignoreCase = true)) continue
            val tag = param.tagName.lowercase()
            val slotLimit = if (isModifier) 1 else param.initialTokens.size
            val newTokens = param.initialTokens.toMutableList()
            var changed = false

            for (i in 0 until slotLimit.coerceAtMost(newTokens.size)) {
                val initTok = param.initialTokens[i]
                if (initTok == ParameterItem.PLACEHOLDER) continue
                val origVal = initTok.toDoubleOrNull() ?: continue
                val nextVal = transformTagValue(tag, origVal, profile) ?: continue
                if (!nextVal.isFinite()) continue
                val formatted = ColorMath.formatLikeToken(nextVal, initTok)
                if (formatted != param.tokens[i]) {
                    changed = true
                }
                newTokens[i] = formatted
            }

            val afterRaw = newTokens.joinToString(" ")
            // Always emit edit if either differs from current (to apply OR cleanly revert uninvolved tags when switching presets)
            if (changed || afterRaw != param.currentRaw) {
                if (afterRaw != param.currentRaw) {
                    edits.add(ParamEdit(param.id, param.currentRaw, afterRaw))
                }
            }
        }
        return edits
    }

    /**
     * Apply a preset profile directly to raw XML bytes (used by multi-file Workspace & Global Batch ZIP).
     * Returns pair of (updatedBytes, changedValueCount).
     */
    fun applyToXmlBytes(
        originalBytes: ByteArray,
        profile: GradeProfile,
    ): Pair<ByteArray, Int> {
        val engine = XmlTimecycleEngine(originalBytes)
        val edits = computeEditsForEngine(engine, profile)
        if (edits.isEmpty()) return originalBytes to 0
        engine.applyEditsAtomic("Preset: ${profile.title}", edits)
        return engine.exportBytes() to edits.size
    }

    /**
     * Returns the transformed value for a real GTA V tag name, or null if this tag
     * should remain strictly untouched by preset grading.
     */
    private fun transformTagValue(tag: String, orig: Double, p: GradeProfile): Double? {
        // Exact channel helper
        fun channel(tint: Triple<Double, Double, Double>, suffix: String): Double {
            val mult = when (suffix) {
                "r" -> tint.first
                "g" -> tint.second
                "b" -> tint.third
                else -> 1.0
            }
            return (orig * mult).coerceAtLeast(0.0)
        }

        // Sky zenith
        if (tag.startsWith("sky_zenith_col_") || tag.startsWith("sky_zenith_transition_col_")) {
            val suf = tag.substringAfterLast('_')
            if (suf in RGB) return channel(p.zenithTint, suf)
        }
        // Sky azimuth / horizon
        if (tag.startsWith("sky_azimuth_east_col_") || tag.startsWith("sky_azimuth_west_col_") ||
            tag.startsWith("sky_azimuth_transition_col_") || tag.startsWith("sky_horizon_col_")
        ) {
            val suf = tag.substringAfterLast('_')
            if (suf in RGB) return channel(p.azimuthTint, suf)
        }
        // Sun & moon color
        if (tag.startsWith("sky_sun_col_") || tag.startsWith("sky_sun_disc_col_")) {
            val suf = tag.substringAfterLast('_')
            if (suf in RGB) return channel(p.sunTint, suf)
        }
        // Clouds (real GTA V names + legacy aliases)
        if (tag.startsWith("sky_cloud_mid_col_") || tag.startsWith("sky_cloud_base_col_") ||
            tag.startsWith("sky_cloud_shadow_col_") || tag.startsWith("sky_small_cloud_col_") ||
            tag.startsWith("cloud_base_col_") || tag.startsWith("cloud_edge_col_")
        ) {
            val suf = tag.substringAfterLast('_')
            if (suf in RGB) return channel(p.cloudTint, suf)
        }
        // Fog & haze colors
        if (tag.startsWith("fog_col_") || tag.startsWith("fog_near_col_") ||
            tag.startsWith("fog_east_col_") || tag.startsWith("fog_haze_col_") ||
            tag.startsWith("fog_moon_col_")
        ) {
            val suf = tag.substringAfterLast('_')
            if (suf in RGB) return channel(p.fogTint, suf)
        }
        // Lighting colors
        if (tag.startsWith("light_dir_col_")) {
            val suf = tag.substringAfterLast('_')
            if (suf in RGB) return channel(p.lightDirTint, suf)
        }
        if (tag.startsWith("light_natural_amb_down_col_") || tag.startsWith("light_natural_amb_up_col_") ||
            tag.startsWith("light_directional_amb_col_") || tag.startsWith("light_amb_down_col_")
        ) {
            val suf = tag.substringAfterLast('_')
            if (suf in RGB) return channel(p.ambientTint, suf)
        }
        // Water colors
        if (tag.startsWith("water_col_") || tag.startsWith("water_reflection_col_")) {
            val suf = tag.substringAfterLast('_')
            if (suf in RGB) return channel(p.waterTint, suf)
        }
        // PostFX color correction / shift
        if (tag.startsWith("postfx_correct_col_")) {
            val suf = tag.substringAfterLast('_')
            if (suf in RGB) return channel(p.correctColTint, suf)
        }
        if (tag.startsWith("postfx_shift_col_")) {
            val suf = tag.substringAfterLast('_')
            if (suf in RGB) return channel(p.shiftColTint, suf)
        }

        // Scalar parameters (only scale non-zero values when multiplying so 0 stays 0 where game intends off)
        return when (tag) {
            "light_dir_mult" -> if (orig > 0.0) (orig * p.lightDirMult).coerceAtLeast(0.0) else orig
            "sky_sun_hdr" -> if (orig > 0.0) (orig * p.sunHdrMult).coerceAtLeast(0.0) else orig
            "fog_density" -> if (orig > 0.0) (orig * p.fogDensityMult).coerceAtLeast(0.0) else orig
            "sky_cloud_overall_strength", "cloud_density" ->
                if (orig > 0.0) (orig * p.cloudStrengthMult).coerceAtLeast(0.0) else orig
            "light_artificial_ext_down_intensity", "light_artificial_ext_up_intensity", "light_artificial_ext_mult" ->
                if (orig > 0.0) (orig * p.artificialExtMult).coerceAtLeast(0.0) else orig
            "postfx_exposure" -> (orig + p.exposureOffset).coerceIn(-4.0, 4.0)
            // Higher postfx_desaturation means less color, so richer profiles divide it.
            "postfx_desaturation" ->
                if (orig > 0.0) (orig / p.desaturationMult).coerceIn(0.0, 2.5) else orig
            "postfx_saturation" ->
                if (orig > 0.0) (orig * p.desaturationMult).coerceIn(0.0, 2.5) else orig
            "postfx_intensity_bloom" ->
                if (orig > 0.0) (orig * p.bloomMult).coerceAtLeast(0.0) else orig
            else -> null
        }
    }

    private val RGB = setOf("r", "g", "b")
}
