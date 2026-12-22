package com.example.core

/**
 * Canonical 21 target XML files provided by the user as the GTA V editing reference:
 * 17 weather keyframe files (`w_*.xml`) + 4 modifier files (`timecycle_mods_*.xml`).
 */
object TargetFileCatalog {

    enum class TargetKind(val label: String) {
        WEATHER("Weather"),
        MODIFIER("Modifier"),
    }

    data class TargetSpec(
        val filename: String,
        val kind: TargetKind,
        val displayName: String,
    )

    val MODIFIER_FILES: List<String> = listOf(
        "timecycle_mods_1.xml",
        "timecycle_mods_2.xml",
        "timecycle_mods_3.xml",
        "timecycle_mods_4.xml",
    )

    val WEATHER_FILES: List<String> = listOf(
        "w_blizzard.xml",
        "w_clear.xml",
        "w_clearing.xml",
        "w_clouds.xml",
        "w_extrasunny.xml",
        "w_foggy.xml",
        "w_halloween.xml",
        "w_neutral.xml",
        "w_overcast.xml",
        "w_rain.xml",
        "w_rainhalloween.xml",
        "w_smog.xml",
        "w_snow.xml",
        "w_snowhalloween.xml",
        "w_snowlight.xml",
        "w_thunder.xml",
        "w_xmas.xml",
    )

    val ALL_TARGETS: List<TargetSpec> = (
        MODIFIER_FILES.map {
            TargetSpec(
                filename = it,
                kind = TargetKind.MODIFIER,
                displayName = it.removeSuffix(".xml").replace('_', ' ').uppercase(),
            )
        } + WEATHER_FILES.map {
            TargetSpec(
                filename = it,
                kind = TargetKind.WEATHER,
                displayName = it.removePrefix("w_").removeSuffix(".xml").uppercase(),
            )
        }
    )

    val TOTAL_TARGET_COUNT: Int = ALL_TARGETS.size // 21

    private val weatherSet = WEATHER_FILES.toSet()
    private val modifierSet = MODIFIER_FILES.toSet()
    private val hashSuffixRegex = Regex("_[0-9a-f]{8}(?=\\.xml$)", RegexOption.IGNORE_CASE)

    /** Extract base filename from any ZIP entry path (supports forward/back slashes). */
    fun baseName(path: String): String =
        path.substringAfterLast('/').substringAfterLast('\\')

    /** Normalize an imported filename so it matches canonical names even with path or hash suffix. */
    fun canonicalName(pathOrName: String): String =
        baseName(pathOrName).lowercase().replace(hashSuffixRegex, "")

    fun classifyByName(pathOrName: String): TargetKind? {
        val norm = canonicalName(pathOrName)
        return when {
            norm in weatherSet -> TargetKind.WEATHER
            norm in modifierSet -> TargetKind.MODIFIER
            norm.startsWith("w_") && norm.endsWith(".xml") -> TargetKind.WEATHER
            norm.startsWith("timecycle_mods") && norm.endsWith(".xml") -> TargetKind.MODIFIER
            else -> null
        }
    }

    fun isKnownTarget(pathOrName: String): Boolean {
        val norm = canonicalName(pathOrName)
        return norm in weatherSet || norm in modifierSet
    }

    data class CoverageReport(
        val weatherMatched: Int,
        val modifierMatched: Int,
        val missingFiles: List<String>,
        val extraFiles: List<String>,
    ) {
        val totalMatched: Int get() = weatherMatched + modifierMatched
        val isComplete: Boolean get() = totalMatched == TOTAL_TARGET_COUNT && missingFiles.isEmpty()
    }

    fun computeCoverage(loadedPaths: Collection<String>): CoverageReport {
        val matchedSet = LinkedHashSet<String>()
        val extra = mutableListOf<String>()
        for (p in loadedPaths) {
            if (!p.endsWith(".xml", ignoreCase = true)) continue
            val norm = canonicalName(p)
            if (norm in weatherSet || norm in modifierSet) {
                matchedSet.add(norm)
            } else {
                extra.add(baseName(p))
            }
        }
        val weatherMatched = WEATHER_FILES.count { it in matchedSet }
        val modifierMatched = MODIFIER_FILES.count { it in matchedSet }
        val missing = ALL_TARGETS.map { it.filename }.filter { it !in matchedSet }
        return CoverageReport(
            weatherMatched = weatherMatched,
            modifierMatched = modifierMatched,
            missingFiles = missing,
            extraFiles = extra,
        )
    }

    fun sortPaths(paths: Collection<String>): List<String> = paths.sortedWith(
        compareBy<String>(
            {
                when (classifyByName(it)) {
                    TargetKind.MODIFIER -> 0
                    TargetKind.WEATHER -> 1
                    null -> 2
                }
            },
            { canonicalName(it) },
            { it.lowercase() },
        ),
    )
}
