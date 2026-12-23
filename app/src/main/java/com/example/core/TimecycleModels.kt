package com.example.core

import androidx.compose.ui.graphics.Color

/**
 * Standard GTA V 13-slot keyframe hours.
 */
object GtaTimeSlots {
    val HOURS: IntArray = intArrayOf(0, 5, 6, 7, 9, 12, 16, 18, 19, 20, 21, 22, 23)
    val LABELS: List<String> = listOf(
        "00:00", "05:00", "06:00", "07:00", "09:00",
        "12:00", "16:00", "18:00", "19:00", "20:00",
        "21:00", "22:00", "23:00",
    )
    val SHORT_LABELS: List<String> = listOf(
        "00", "05", "06", "07", "09", "12", "16", "18", "19", "20", "21", "22", "23",
    )
    val PERIOD_NAMES: List<String> = listOf(
        "Tengah Malam", "Dini Hari", "Fajar", "Pagi Awal", "Pagi",
        "Siang", "Sore", "Senja Awal", "Sunset", "Petang",
        "Malam Awal", "Malam", "Larut Malam",
    )

    val ALL_INDICES: Set<Int> = (0 until HOURS.size).toSet()
    val DAY_INDICES: Set<Int> = setOf(3, 4, 5, 6)
    val SUNSET_INDICES: Set<Int> = setOf(7, 8, 9)
    val NIGHT_INDICES: Set<Int> = setOf(0, 1, 10, 11, 12)
    val DAWN_INDICES: Set<Int> = setOf(1, 2, 3)

    fun labelFor(index: Int, totalSlots: Int): String {
        return if (totalSlots == HOURS.size && index in LABELS.indices) {
            LABELS[index]
        } else {
            "Slot ${index + 1}"
        }
    }

    fun shortLabelFor(index: Int, totalSlots: Int): String {
        return if (totalSlots == HOURS.size && index in SHORT_LABELS.indices) {
            SHORT_LABELS[index]
        } else {
            "#${index + 1}"
        }
    }

    fun periodForHour(hour: Float): String {
        val h = ((hour % 24f) + 24f) % 24f
        return when {
            h < 4.5f -> "Tengah Malam"
            h < 5.75f -> "Dini Hari"
            h < 7.0f -> "Fajar"
            h < 10.5f -> "Pagi"
            h < 15.5f -> "Siang"
            h < 17.75f -> "Sore"
            h < 19.75f -> "Golden Hour"
            h < 21.0f -> "Senja"
            else -> "Malam"
        }
    }

    fun formatHour(hour: Float): String {
        val normalized = ((hour % 24f) + 24f) % 24f
        val h = normalized.toInt().coerceIn(0, 23)
        val m = ((normalized - h) * 60f).toInt().coerceIn(0, 59)
        return "%02d:%02d".format(h, m)
    }

    fun nearestSlotIndex(hour: Float): Int {
        val h = ((hour % 24f) + 24f) % 24f
        var best = 0
        var bestDist = Float.MAX_VALUE
        for (i in HOURS.indices) {
            val dRaw = kotlin.math.abs(HOURS[i] - h)
            val dist = minOf(dRaw, 24f - dRaw)
            if (dist < bestDist) {
                bestDist = dist
                best = i
            }
        }
        return best
    }
}

enum class CompareMode(val label: String) {
    SPLIT("Split"),
    CROSSFADE("Fade"),
    SIDE_BY_SIDE("Samping"),
}

enum class ParameterCategory(val label: String) {
    ALL("Semua"),
    SKY("Langit"),
    SUN_MOON("Matahari"),
    MOON("Bulan"),
    LIGHT("Cahaya"),
    FOG_HAZE("Kabut"),
    CLOUDS("Awan"),
    WATER("Air"),
    POSTFX("PostFX"),
    VEGETATION("Vegetasi"),
    SHADOWS("Bayangan"),
    OTHER("Lainnya");

    companion object {
        fun classify(tagName: String): ParameterCategory {
            val n = tagName.lowercase()
            val words = n.split('_').toSet()
            return when {
                n.startsWith("postfx") || n.startsWith("tonemap") ||
                    "exposure" in words || "bloom" in words || "vignette" in words ||
                    "saturat" in n || "contrast" in words ||
                    "colour_correct" in n || "color_correct" in n -> POSTFX
                "cloud" in n -> CLOUDS
                "fog" in n || "haze" in n || "aerial" in n -> FOG_HAZE
                "water" in words || "ocean" in words || "river" in words -> WATER
                "vegetation" in words || "grass" in words || "tree" in words ||
                    "trees" in words || "foliage" in words -> VEGETATION
                "shadow" in words || "shadows" in words -> SHADOWS
                "moon" in words -> MOON
                "sun" in words || "sunlight" in words -> SUN_MOON
                "sky" in words || "zenith" in words || "azimuth" in words ||
                    "horizon" in words || "star" in words || "stars" in words -> SKY
                "light" in words || "lighting" in words || "amb" in words ||
                    "ambient" in words || "dir" in words || "emissive" in words -> LIGHT
                "bright" in words || "brightness" in words -> POSTFX
                else -> OTHER
            }
        }
    }
}

data class ParameterItem(
    val id: String,
    val group: String,
    val tagName: String,
    val initialRaw: String,
    val currentRaw: String,
    val tokens: List<String>,
    val initialTokens: List<String>,
    val category: ParameterCategory,
    val hasPlaceholder: Boolean,
) {
    val slotCount: Int get() = tokens.size
    val isModified: Boolean get() = currentRaw != initialRaw

    fun numericAt(slotIndex: Int): Double? {
        val t = tokens.getOrNull(slotIndex.coerceIn(0, (tokens.size - 1).coerceAtLeast(0))) ?: return null
        return if (t == PLACEHOLDER) null else t.toDoubleOrNull()
    }

    fun initialNumericAt(slotIndex: Int): Double? {
        val t = initialTokens.getOrNull(slotIndex.coerceIn(0, (initialTokens.size - 1).coerceAtLeast(0))) ?: return null
        return if (t == PLACEHOLDER) null else t.toDoubleOrNull()
    }

    fun displayValueAt(slotIndex: Int): String {
        return tokens.getOrNull(slotIndex.coerceIn(0, (tokens.size - 1).coerceAtLeast(0))) ?: ""
    }

    fun initialDisplayValueAt(slotIndex: Int): String {
        return initialTokens.getOrNull(slotIndex.coerceIn(0, (initialTokens.size - 1).coerceAtLeast(0))) ?: ""
    }

    fun isSlotModified(slotIndex: Int): Boolean {
        val idx = slotIndex.coerceIn(0, (tokens.size - 1).coerceAtLeast(0))
        return tokens.getOrNull(idx) != initialTokens.getOrNull(idx)
    }

    companion object {
        const val PLACEHOLDER = "P.PPPP"
    }
}

data class RgbColorGroup(
    val id: String,
    val baseName: String,
    val displayLabel: String,
    val group: String,
    val category: ParameterCategory,
    val rParamId: String,
    val gParamId: String,
    val bParamId: String,
    val isInlineVector: Boolean,
    val slotCount: Int,
    val isModified: Boolean,
    val colors: List<Color>,
    val initialColors: List<Color>,
    val rawChannels: List<Triple<Float, Float, Float>>,
    val initialRawChannels: List<Triple<Float, Float, Float>>,
) {
    fun colorAt(slotIndex: Int): Color {
        if (colors.isEmpty()) return Color.White
        return colors[slotIndex.coerceIn(0, colors.lastIndex)]
    }

    fun initialColorAt(slotIndex: Int): Color {
        if (initialColors.isEmpty()) return colorAt(slotIndex)
        return initialColors[slotIndex.coerceIn(0, initialColors.lastIndex)]
    }

    fun rgbAt(slotIndex: Int): Triple<Float, Float, Float> {
        if (rawChannels.isEmpty()) return Triple(1f, 1f, 1f)
        return rawChannels[slotIndex.coerceIn(0, rawChannels.lastIndex)]
    }

    fun initialRgbAt(slotIndex: Int): Triple<Float, Float, Float> {
        if (initialRawChannels.isEmpty()) return rgbAt(slotIndex)
        return initialRawChannels[slotIndex.coerceIn(0, initialRawChannels.lastIndex)]
    }
}

data class ParamEdit(
    val paramId: String,
    val beforeRaw: String,
    val afterRaw: String,
)

data class UndoCommand(
    val label: String,
    val edits: List<ParamEdit>,
)

data class DiffEntry(
    val paramId: String,
    val tagName: String,
    val group: String,
    val beforeRaw: String,
    val afterRaw: String,
)

data class PreviewSceneState(
    val hour: Float,
    val zenithColor: Color,
    val azimuthColor: Color,
    val horizonColor: Color,
    val sunColor: Color,
    val sunSize: Float,
    val sunIntensity: Float,
    val moonColor: Color,
    val cloudBaseColor: Color,
    val cloudEdgeColor: Color,
    val cloudDensity: Float,
    val fogColor: Color,
    val fogDensity: Float,
    val ambientColor: Color,
    val directionalColor: Color,
    val waterColor: Color,
    val exposure: Float,
    val contrast: Float,
    val saturation: Float,
    val bloomIntensity: Float,
    val streetLightGlow: Float,
)

enum class BatchOpType(val label: String, val hint: String) {
    MULTIPLY("Kalikan (×)", "Contoh: 1.15 untuk +15% kecerahan"),
    OFFSET("Tambah (+/-)", "Contoh: 0.05 atau -0.05"),
    SET("Set Tetap", "Ganti semua slot terpilih ke angka ini"),
    COPY_ACTIVE_SLOT("Salin Slot Aktif", "Terapkan nilai slot saat ini ke rentang slot"),
    RGB_TINT("Tint RGB", "Kalikan kanal warna R/G/B dengan warna pilihan"),
    RESET("Reset Asli", "Kembalikan ke nilai awal XML"),
}

enum class BatchTargetScope(val label: String) {
    ALL("Semua Param"),
    SELECTED("Terpilih"),
    FILTERED("Hasil Filter"),
    ACTIVE_GROUP("Grup Aktif"),
}

enum class AutoSaveStatus(val label: String) {
    IDLE("Auto-Save Siap"),
    SAVING("Menyimpan…"),
    SAVED("Tersimpan"),
    DISABLED("Auto-Save Mati"),
    ERROR("Gagal Simpan"),
}

data class TimecycleTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val sourceNote: String,
    val filename: String,
    val accentHex: Long,
    val xmlContent: String,
)

enum class WorkspaceSelectionFilter(val label: String) {
    ALL("Semua"),
    WEATHER("Weather"),
    MODIFIER("Modifier"),
    NONE("Hapus"),
}

data class WorkspaceFileItem(
    val path: String,
    val filename: String,
    val kind: TargetFileCatalog.TargetKind?,
    val isKnownTarget: Boolean,
    val isSelected: Boolean,
    val isActive: Boolean,
    val modifiedCount: Int,
    val sizeBytes: Int,
)

