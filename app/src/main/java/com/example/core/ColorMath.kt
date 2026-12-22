package com.example.core

import androidx.compose.ui.graphics.Color
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure Kotlin color space & circular time-slot interpolation math for GTA V timecycle data.
 */
object ColorMath {

    fun rgbToColor(r: Float, g: Float, b: Float): Color {
        return Color(
            red = r.coerceIn(0f, 1f),
            green = g.coerceIn(0f, 1f),
            blue = b.coerceIn(0f, 1f),
            alpha = 1f,
        )
    }

    /**
     * Tone-maps HDR values (> 1.0) gracefully into displayable sRGB for swatches.
     */
    fun hdrRgbToDisplayColor(r: Float, g: Float, b: Float): Color {
        val peak = max(1f, max(r, max(g, b)))
        val scale = if (peak > 1f) 1f / peak else 1f
        return Color(
            red = (r.coerceAtLeast(0f) * scale).coerceIn(0f, 1f),
            green = (g.coerceAtLeast(0f) * scale).coerceIn(0f, 1f),
            blue = (b.coerceAtLeast(0f) * scale).coerceIn(0f, 1f),
            alpha = 1f,
        )
    }

    fun rgbToHex(r: Float, g: Float, b: Float): String {
        val ri = (r.coerceIn(0f, 1f) * 255f).roundToInt()
        val gi = (g.coerceIn(0f, 1f) * 255f).roundToInt()
        val bi = (b.coerceIn(0f, 1f) * 255f).roundToInt()
        return String.format(Locale.US, "#%02X%02X%02X", ri, gi, bi)
    }

    fun parseHex(input: String): Triple<Float, Float, Float>? {
        val cleaned = input.trim().removePrefix("#").uppercase(Locale.US)
        if (cleaned.length != 6 && cleaned.length != 3) return null
        return try {
            val full = if (cleaned.length == 3) {
                "${cleaned[0]}${cleaned[0]}${cleaned[1]}${cleaned[1]}${cleaned[2]}${cleaned[2]}"
            } else {
                cleaned
            }
            val r = full.substring(0, 2).toInt(16) / 255f
            val g = full.substring(2, 4).toInt(16) / 255f
            val b = full.substring(4, 6).toInt(16) / 255f
            Triple(r, g, b)
        } catch (_: NumberFormatException) {
            null
        }
    }

    fun rgbToHsv(r: Float, g: Float, b: Float): FloatArray {
        val rf = r.coerceIn(0f, 1f)
        val gf = g.coerceIn(0f, 1f)
        val bf = b.coerceIn(0f, 1f)
        val maxC = max(rf, max(gf, bf))
        val minC = min(rf, min(gf, bf))
        val delta = maxC - minC

        val h = when {
            delta == 0f -> 0f
            maxC == rf -> 60f * (((gf - bf) / delta) % 6f)
            maxC == gf -> 60f * (((bf - rf) / delta) + 2f)
            else -> 60f * (((rf - gf) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        val s = if (maxC == 0f) 0f else delta / maxC
        return floatArrayOf(h, s, maxC)
    }

    fun hsvToRgb(h: Float, s: Float, v: Float): Triple<Float, Float, Float> {
        val hh = ((h % 360f) + 360f) % 360f
        val ss = s.coerceIn(0f, 1f)
        val vv = v.coerceIn(0f, 1f)
        val c = vv * ss
        val x = c * (1f - abs((hh / 60f) % 2f - 1f))
        val m = vv - c
        val (r1, g1, b1) = when {
            hh < 60f -> Triple(c, x, 0f)
            hh < 120f -> Triple(x, c, 0f)
            hh < 180f -> Triple(0f, c, x)
            hh < 240f -> Triple(0f, x, c)
            hh < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Triple(r1 + m, g1 + m, b1 + m)
    }

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    fun lerpColor(a: Color, b: Color, t: Float): Color {
        val f = t.coerceIn(0f, 1f)
        return Color(
            red = a.red + (b.red - a.red) * f,
            green = a.green + (b.green - a.green) * f,
            blue = a.blue + (b.blue - a.blue) * f,
            alpha = a.alpha + (b.alpha - a.alpha) * f,
        )
    }

    /**
     * Smoothly interpolates two entire atmospheric PreviewSceneState frames
     * for buttery crossfade & animated edit transitions.
     */
    fun lerpScene(from: PreviewSceneState, to: PreviewSceneState, t: Float): PreviewSceneState {
        val f = t.coerceIn(0f, 1f)
        if (f <= 0f) return from
        if (f >= 1f) return to
        return PreviewSceneState(
            hour = lerp(from.hour, to.hour, f),
            zenithColor = lerpColor(from.zenithColor, to.zenithColor, f),
            azimuthColor = lerpColor(from.azimuthColor, to.azimuthColor, f),
            horizonColor = lerpColor(from.horizonColor, to.horizonColor, f),
            sunColor = lerpColor(from.sunColor, to.sunColor, f),
            sunSize = lerp(from.sunSize, to.sunSize, f),
            sunIntensity = lerp(from.sunIntensity, to.sunIntensity, f),
            moonColor = lerpColor(from.moonColor, to.moonColor, f),
            cloudBaseColor = lerpColor(from.cloudBaseColor, to.cloudBaseColor, f),
            cloudEdgeColor = lerpColor(from.cloudEdgeColor, to.cloudEdgeColor, f),
            cloudDensity = lerp(from.cloudDensity, to.cloudDensity, f),
            fogColor = lerpColor(from.fogColor, to.fogColor, f),
            fogDensity = lerp(from.fogDensity, to.fogDensity, f),
            ambientColor = lerpColor(from.ambientColor, to.ambientColor, f),
            directionalColor = lerpColor(from.directionalColor, to.directionalColor, f),
            waterColor = lerpColor(from.waterColor, to.waterColor, f),
            exposure = lerp(from.exposure, to.exposure, f),
            contrast = lerp(from.contrast, to.contrast, f),
            saturation = lerp(from.saturation, to.saturation, f),
            bloomIntensity = lerp(from.bloomIntensity, to.bloomIntensity, f),
            streetLightGlow = lerp(from.streetLightGlow, to.streetLightGlow, f),
        )
    }

    /**
     * Smoothly samples a 13-slot GTA V keyframe parameter at any fractional hour [0f..24f).
     */
    fun sampleSlotsAtHour(values: List<Float>, hour: Float, default: Float = 0f): Float {
        if (values.isEmpty()) return default
        if (values.size == 1) return values[0]
        if (values.size != GtaTimeSlots.HOURS.size) {
            val idx = ((hour / 24f) * values.size).toInt().coerceIn(0, values.lastIndex)
            return values[idx]
        }
        val h = ((hour % 24f) + 24f) % 24f
        val hours = GtaTimeSlots.HOURS
        for (i in hours.indices) {
            val startH = hours[i].toFloat()
            val nextIdx = (i + 1) % hours.size
            val endH = if (nextIdx == 0) 24f else hours[nextIdx].toFloat()
            if (h in startH..endH) {
                val span = (endH - startH).coerceAtLeast(0.001f)
                val t = smoothstep(((h - startH) / span).coerceIn(0f, 1f))
                return lerp(values[i], values[nextIdx], t)
            }
        }
        return values[0]
    }

    fun smoothstep(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    fun applyExposureAndGrade(color: Color, exposure: Float, contrast: Float, saturation: Float): Color {
        val gain = 2f.pow(exposure.coerceIn(-2.0f, 2.0f) * 0.55f)
        var r = color.red * gain
        var g = color.green * gain
        var b = color.blue * gain
        val c = contrast.coerceIn(0.4f, 1.8f)
        r = (r - 0.5f) * c + 0.5f
        g = (g - 0.5f) * c + 0.5f
        b = (b - 0.5f) * c + 0.5f
        val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
        val s = saturation.coerceIn(0f, 2.2f)
        r = luma + (r - luma) * s
        g = luma + (g - luma) * s
        b = luma + (b - luma) * s
        return Color(
            red = r.coerceIn(0f, 1f),
            green = g.coerceIn(0f, 1f),
            blue = b.coerceIn(0f, 1f),
            alpha = color.alpha,
        )
    }

    fun formatFloat(value: Double, decimals: Int = 4): String {
        if (!value.isFinite()) return "0.0000"
        val pattern = "%.${decimals.coerceIn(0, 6)}f"
        return String.format(Locale.US, pattern, value)
            .let { if (decimals > 2) it.trimEnd('0').trimEnd('.').let { s -> if ("." !in s) "$s.00" else if (s.substringAfter('.').length == 1) "${s}0" else s } else it }
    }

    fun formatLikeToken(value: Double, templateToken: String): String {
        if (templateToken == ParameterItem.PLACEHOLDER) return ParameterItem.PLACEHOLDER
        val decimals = if ('.' in templateToken) {
            templateToken.substringAfter('.').length.coerceIn(1, 5)
        } else {
            if (value == value.roundToInt().toDouble() && abs(value) >= 1.0) 0 else 2
        }
        return String.format(Locale.US, "%.${decimals}f", value)
    }
}
