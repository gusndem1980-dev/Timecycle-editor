package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ColorMath
import com.example.core.GtaTimeSlots
import com.example.core.PreviewSceneState
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SunsetAmber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GtaPreviewCanvas(
    scene: PreviewSceneState,
    originalScene: PreviewSceneState?,
    compareOriginal: Boolean,
    isExpanded: Boolean,
    activeLabel: String,
    height: Dp,
    onHourScrub: (Float) -> Unit,
    onToggleCompare: () -> Unit,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var splitFraction by remember { mutableFloatStateOf(0.5f) }

    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .border(1.dp, HairlineBorder.copy(alpha = 0.85f), shape)
            .background(ObsidianBg)
            .testTag("gta_preview_canvas")
            .semantics {
                contentDescription = "Preview atmosfer GTA V jam ${GtaTimeSlots.formatHour(scene.hour)}"
            }
            .pointerInput(compareOriginal, scene.hour) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    val widthPx = size.width.coerceAtLeast(1)
                    if (compareOriginal) {
                        splitFraction = (splitFraction + dragAmount / widthPx).coerceIn(0.08f, 0.92f)
                    } else {
                        val deltaHours = (dragAmount / widthPx) * 12f
                        onHourScrub(scene.hour + deltaHours)
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawLosSantosScene(scene)

            if (compareOriginal && originalScene != null) {
                val splitX = size.width * splitFraction
                clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                    drawLosSantosScene(originalScene)
                }
                // Crisp split divider line & knob
                drawLine(
                    color = Color.White.copy(alpha = 0.92f),
                    start = Offset(splitX, 0f),
                    end = Offset(splitX, size.height),
                    strokeWidth = 2.dp.toPx(),
                )
                drawCircle(
                    color = ObsidianBg.copy(alpha = 0.85f),
                    radius = 12.dp.toPx(),
                    center = Offset(splitX, size.height * 0.5f),
                )
                drawCircle(
                    color = SunsetAmber,
                    radius = 10.dp.toPx(),
                    center = Offset(splitX, size.height * 0.5f),
                )
            }
        }

        // Top HUD Overlay
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = ObsidianBg.copy(alpha = 0.68f),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val periodIcon = when {
                        scene.hour in 7f..17f -> Icons.Filled.WbSunny
                        scene.hour in 5f..7f || scene.hour in 17f..20.5f -> Icons.Filled.WbTwilight
                        else -> Icons.Filled.Nightlight
                    }
                    Icon(
                        imageVector = periodIcon,
                        contentDescription = null,
                        tint = SunsetAmber,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = GtaTimeSlots.formatHour(scene.hour),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = Color.White,
                    )
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(EmeraldLive),
                    )
                    Text(
                        text = activeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    color = if (compareOriginal) SunsetAmber else ObsidianBg.copy(alpha = 0.68f),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (compareOriginal) SunsetAmber else Color.White.copy(alpha = 0.14f),
                    ),
                ) {
                    IconButton(
                        onClick = onToggleCompare,
                        modifier = Modifier.testTag("preview_compare_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Compare,
                            contentDescription = stringResource(R.string.cd_compare),
                            tint = if (compareOriginal) ObsidianBg else Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Surface(
                    color = ObsidianBg.copy(alpha = 0.68f),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                ) {
                    IconButton(
                        onClick = onToggleExpand,
                        modifier = Modifier.testTag("preview_expand_button"),
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                            contentDescription = stringResource(R.string.cd_fullscreen),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Bottom hint / compare labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (compareOriginal) {
                PreviewPill(text = "ASLI")
                PreviewPill(text = "EDIT", accent = true)
            } else {
                PreviewPill(text = GtaTimeSlots.periodForHour(scene.hour))
                PreviewPill(text = "Geser ↔ jam")
            }
        }
    }
}

@Composable
private fun PreviewPill(text: String, accent: Boolean = false) {
    Surface(
        color = if (accent) SunsetAmber.copy(alpha = 0.9f) else ObsidianBg.copy(alpha = 0.58f),
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (accent) ObsidianBg else Color.White.copy(alpha = 0.88f),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

private fun DrawScope.drawLosSantosScene(scene: PreviewSceneState) {
    val w = size.width
    val h = size.height
    val horizonY = h * 0.68f

    fun grade(c: Color): Color = ColorMath.applyExposureAndGrade(
        c,
        exposure = scene.exposure,
        contrast = scene.contrast,
        saturation = scene.saturation,
    )

    val zenith = grade(scene.zenithColor)
    val azimuth = grade(scene.azimuthColor)
    val horizon = grade(scene.horizonColor)
    val sunCol = grade(scene.sunColor)
    val moonCol = grade(scene.moonColor)
    val cloudBase = grade(scene.cloudBaseColor)
    val cloudEdge = grade(scene.cloudEdgeColor)
    val fogCol = grade(scene.fogColor)
    val ambCol = grade(scene.ambientColor)
    val dirCol = grade(scene.directionalColor)
    val waterCol = grade(scene.waterColor)

    // 1. Multi-stop atmospheric sky gradient
    drawRect(
        brush = Brush.verticalGradient(
            0.0f to zenith,
            0.48f to azimuth,
            0.84f to horizon,
            1.0f to ColorMath.lerpColor(horizon, fogCol, 0.55f),
            startY = 0f,
            endY = horizonY + h * 0.08f,
        ),
        size = Size(w, horizonY + h * 0.08f),
    )

    // 2. Stars fading in smoothly at twilight & night
    val nightAlpha = when {
        scene.hour < 5.0f -> 0.85f
        scene.hour < 6.8f -> (1f - (scene.hour - 5.0f) / 1.8f) * 0.85f
        scene.hour < 18.8f -> 0f
        scene.hour < 20.6f -> ((scene.hour - 18.8f) / 1.8f) * 0.85f
        else -> 0.85f
    }
    if (nightAlpha > 0.02f) {
        for (i in 0 until 38) {
            val sx = ((i * 73 + 17) % 100) / 100f * w
            val sy = ((i * 41 + 9) % 52) / 100f * h
            val twinkle = 0.55f + 0.45f * sin(scene.hour * 3.5f + i * 1.9f).toFloat()
            drawCircle(
                color = Color.White.copy(alpha = nightAlpha * twinkle * 0.85f),
                radius = if (i % 5 == 0) 1.8.dp.toPx() else 1.0.dp.toPx(),
                center = Offset(sx, sy),
            )
        }
    }

    // 3. Sun arc (05:30 -> 19:45) and Moon arc (19:30 -> 05:30)
    val sunX: Float
    val sunY: Float
    if (scene.hour in 5.0f..20.2f) {
        val progress = ((scene.hour - 5.0f) / 15.2f).coerceIn(0f, 1f)
        val angle = PI * (1.0 - progress)
        sunX = w * (0.14f + 0.72f * progress)
        sunY = horizonY - (sin(angle).toFloat() * h * 0.50f) + h * 0.02f

        val bloomRadius = h * (0.28f + 0.14f * scene.bloomIntensity) * (0.75f + 0.25f * scene.sunSize)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    sunCol.copy(alpha = (0.48f * scene.sunIntensity * 0.75f).coerceIn(0.15f, 0.82f)),
                    ColorMath.lerpColor(sunCol, horizon, 0.45f).copy(alpha = (0.24f * scene.bloomIntensity).coerceIn(0.05f, 0.45f)),
                    Color.Transparent,
                ),
                center = Offset(sunX, sunY),
                radius = bloomRadius,
            ),
            radius = bloomRadius,
            center = Offset(sunX, sunY),
        )
        // Disc core
        val discR = (10f + 9f * scene.sunSize).dp.toPx()
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.96f), sunCol.copy(alpha = 0.92f), sunCol.copy(alpha = 0f)),
                center = Offset(sunX, sunY),
                radius = discR * 1.4f,
            ),
            radius = discR * 1.4f,
            center = Offset(sunX, sunY),
        )
    } else {
        // Moon position
        val nightProgress = if (scene.hour >= 20.2f) {
            (scene.hour - 20.2f) / 8.8f
        } else {
            (scene.hour + 3.8f) / 8.8f
        }.coerceIn(0f, 1f)
        val angle = PI * (1.0 - nightProgress)
        sunX = w * (0.18f + 0.64f * nightProgress)
        sunY = horizonY - (sin(angle).toFloat() * h * 0.44f)
        val moonHalo = h * 0.20f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(moonCol.copy(alpha = 0.30f), Color.Transparent),
                center = Offset(sunX, sunY),
                radius = moonHalo,
            ),
            radius = moonHalo,
            center = Offset(sunX, sunY),
        )
        drawCircle(color = moonCol.copy(alpha = 0.94f), radius = 11.dp.toPx(), center = Offset(sunX, sunY))
        drawCircle(
            color = zenith.copy(alpha = 0.85f),
            radius = 9.5.dp.toPx(),
            center = Offset(sunX + 4.dp.toPx(), sunY - 2.dp.toPx()),
        )
    }

    // 4. Layered soft atmospheric clouds
    if (scene.cloudDensity > 0.05f) {
        val drift = (scene.hour * 18f) % w
        val alpha = (0.20f + scene.cloudDensity * 0.62f).coerceIn(0f, 0.88f)
        val cloudSpecs = listOf(
            Triple(0.18f, 0.22f, 0.28f),
            Triple(0.56f, 0.16f, 0.34f),
            Triple(0.84f, 0.28f, 0.26f),
            Triple(0.36f, 0.35f, 0.32f),
        )
        for ((bx, by, bw) in cloudSpecs) {
            val cx = ((bx * w + drift) % (w * 1.35f)) - w * 0.18f
            val cy = by * h
            val cw = bw * w
            val ch = cw * 0.22f
            drawOval(
                brush = Brush.verticalGradient(
                    colors = listOf(cloudEdge.copy(alpha = alpha), cloudBase.copy(alpha = alpha * 0.72f)),
                    startY = cy - ch,
                    endY = cy + ch,
                ),
                topLeft = Offset(cx - cw * 0.5f, cy - ch * 0.5f),
                size = Size(cw, ch),
            )
            drawOval(
                color = cloudEdge.copy(alpha = alpha * 0.65f),
                topLeft = Offset(cx - cw * 0.28f, cy - ch * 0.85f),
                size = Size(cw * 0.56f, ch * 0.85f),
            )
        }
    }

    // 5. Distant Vinewood hills silhouette
    val hillColor = ColorMath.lerpColor(
        ColorMath.lerpColor(ambCol, horizon, 0.35f),
        fogCol,
        (0.25f + scene.fogDensity * 0.55f).coerceIn(0f, 0.85f),
    )
    val hillsPath = Path().apply {
        moveTo(0f, horizonY)
        cubicTo(w * 0.12f, horizonY - h * 0.14f, w * 0.25f, horizonY - h * 0.18f, w * 0.39f, horizonY - h * 0.08f)
        cubicTo(w * 0.52f, horizonY - h * 0.16f, w * 0.68f, horizonY - h * 0.22f, w * 0.84f, horizonY - h * 0.09f)
        cubicTo(w * 0.92f, horizonY - h * 0.13f, w * 0.97f, horizonY - h * 0.06f, w, horizonY - h * 0.04f)
        lineTo(w, horizonY)
        close()
    }
    drawPath(path = hillsPath, color = hillColor)

    // 6. Volumetric horizon haze / fog band
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                fogCol.copy(alpha = (0.18f + scene.fogDensity * 0.60f).coerceIn(0.10f, 0.80f)),
                horizon.copy(alpha = (0.20f + scene.fogDensity * 0.45f).coerceIn(0.10f, 0.65f)),
            ),
            startY = horizonY - h * 0.26f,
            endY = horizonY + h * 0.04f,
        ),
        topLeft = Offset(0f, horizonY - h * 0.26f),
        size = Size(w, h * 0.30f),
    )

    // 7. Los Santos Downtown Skyscraper Silhouette
    val buildingBase = ColorMath.lerpColor(
        Color(0xFF0A0E14),
        ColorMath.lerpColor(ambCol, fogCol, 0.45f),
        (0.20f + scene.fogDensity * 0.42f).coerceIn(0.12f, 0.68f),
    )
    val rimLightColor = ColorMath.lerpColor(sunCol, dirCol, 0.5f).copy(alpha = 0.22f)

    data class Building(val x: Float, val width: Float, val height: Float, val spire: Boolean = false)
    val buildings = listOf(
        Building(0.03f, 0.055f, 0.12f),
        Building(0.09f, 0.045f, 0.17f),
        Building(0.145f, 0.06f, 0.14f),
        Building(0.22f, 0.05f, 0.20f),
        Building(0.278f, 0.065f, 0.26f),
        Building(0.352f, 0.072f, 0.38f, spire = true), // Maze Bank-inspired hero tower
        Building(0.432f, 0.058f, 0.28f),
        Building(0.498f, 0.068f, 0.22f),
        Building(0.576f, 0.052f, 0.30f),
        Building(0.638f, 0.062f, 0.19f),
        Building(0.71f, 0.05f, 0.23f),
        Building(0.77f, 0.068f, 0.16f),
        Building(0.848f, 0.052f, 0.13f),
        Building(0.91f, 0.065f, 0.10f),
    )

    val windowGlow = (scene.streetLightGlow * 0.95f).coerceIn(0f, 1f)
    val warmWindow = Color(0xFFFFD382)
    val coolWindow = Color(0xFF8BE9FD)

    for ((idx, b) in buildings.withIndex()) {
        val bx = b.x * w
        val bw = b.width * w
        val bh = b.height * h
        val by = horizonY - bh

        drawRoundRect(
            color = buildingBase,
            topLeft = Offset(bx, by),
            size = Size(bw, bh + 2f),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
        // Subtle directional rim edge
        drawRect(
            color = rimLightColor,
            topLeft = Offset(if (sunX > bx + bw / 2f) bx + bw - 2.dp.toPx() else bx, by),
            size = Size(2.dp.toPx(), bh),
        )
        if (b.spire) {
            // Iconic cylindrical crown + antenna
            drawRect(
                color = buildingBase,
                topLeft = Offset(bx + bw * 0.18f, by - h * 0.03f),
                size = Size(bw * 0.64f, h * 0.035f),
            )
            drawLine(
                color = buildingBase,
                start = Offset(bx + bw * 0.5f, by - h * 0.03f),
                end = Offset(bx + bw * 0.5f, by - h * 0.09f),
                strokeWidth = 2.dp.toPx(),
            )
            if (windowGlow > 0.1f) {
                drawCircle(
                    color = Color(0xFFFF4D6D).copy(alpha = windowGlow),
                    radius = 2.4.dp.toPx(),
                    center = Offset(bx + bw * 0.5f, by - h * 0.09f),
                )
            }
        }
        // Lit windows emerging at dusk & night
        if (windowGlow > 0.08f) {
            val cols = 3
            val rows = (bh / 11.dp.toPx()).toInt().coerceIn(2, 12)
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val seed = (idx * 31 + r * 17 + c * 13) % 7
                    if (seed < 3) {
                        val wx = bx + bw * (0.20f + c * 0.25f)
                        val wy = by + 6.dp.toPx() + r * 9.dp.toPx()
                        if (wy < horizonY - 4.dp.toPx()) {
                            drawRect(
                                color = (if (seed == 0) coolWindow else warmWindow).copy(alpha = windowGlow * 0.72f),
                                topLeft = Offset(wx, wy),
                                size = Size(bw * 0.14f, 2.5.dp.toPx()),
                            )
                        }
                    }
                }
            }
        }
    }

    // 8. Shimmering coastal Pacific water & sun/moon reflection column
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                ColorMath.lerpColor(horizon, waterCol, 0.55f),
                waterCol,
                ColorMath.lerpColor(waterCol, Color(0xFF060A10), 0.58f),
            ),
            startY = horizonY,
            endY = h,
        ),
        topLeft = Offset(0f, horizonY),
        size = Size(w, h - horizonY),
    )

    // Reflection shimmer strips
    val reflectColor = if (scene.hour in 5.0f..20.2f) sunCol else moonCol
    val waterH = h - horizonY
    for (i in 0 until 9) {
        val ry = horizonY + (i + 0.6f) * (waterH / 9.5f)
        val spread = (16f + i * 16f).dp.toPx()
        val jitter = sin(scene.hour * 6f + i * 2.1f) * 8f
        drawRect(
            color = reflectColor.copy(alpha = (0.34f - i * 0.03f).coerceAtLeast(0.05f) * (0.5f + 0.5f * scene.bloomIntensity)),
            topLeft = Offset(sunX - spread * 0.5f + jitter, ry),
            size = Size(spread, 2.2.dp.toPx()),
        )
    }

    // 9. Foreground Los Santos boulevard & palm silhouettes
    val fgColor = Color(0xFF070A0F)
    drawPalmSilhouette(x = w * 0.11f, baseY = h * 0.96f, height = h * 0.34f, lean = 16.dp.toPx(), color = fgColor)
    drawPalmSilhouette(x = w * 0.90f, baseY = h * 0.98f, height = h * 0.38f, lean = -18.dp.toPx(), color = fgColor)

    // Subtle glowing shoreline / boulevard streetlights at night
    if (windowGlow > 0.15f) {
        for (i in 0..8) {
            val lx = w * (0.06f + i * 0.11f)
            val ly = horizonY + 1.dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(SunsetAmber.copy(alpha = windowGlow * 0.72f), Color.Transparent),
                    center = Offset(lx, ly),
                    radius = 12.dp.toPx(),
                ),
                radius = 12.dp.toPx(),
                center = Offset(lx, ly),
            )
            drawCircle(color = Color.White.copy(alpha = windowGlow * 0.8f), radius = 1.6.dp.toPx(), center = Offset(lx, ly))
        }
    }

    // 10. Subtle cinematic vignette & post-FX fog wash
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f)),
            center = Offset(w * 0.5f, h * 0.5f),
            radius = maxOf(w, h) * 0.72f,
        ),
        size = Size(w, h),
    )
}

private fun DrawScope.drawPalmSilhouette(
    x: Float,
    baseY: Float,
    height: Float,
    lean: Float,
    color: Color,
) {
    val topX = x + lean
    val topY = baseY - height
    val trunk = Path().apply {
        moveTo(x - 3.dp.toPx(), baseY)
        quadraticTo(x + lean * 0.35f, baseY - height * 0.5f, topX - 1.5.dp.toPx(), topY)
        lineTo(topX + 1.5.dp.toPx(), topY)
        quadraticTo(x + lean * 0.35f + 4.dp.toPx(), baseY - height * 0.5f, x + 4.dp.toPx(), baseY)
        close()
    }
    drawPath(trunk, color)

    val angles = listOf(-165.0, -135.0, -100.0, -60.0, -25.0, 10.0)
    val leafLen = height * 0.38f
    for (deg in angles) {
        val rad = Math.toRadians(deg)
        val endX = topX + (cos(rad) * leafLen).toFloat()
        val endY = topY + (sin(rad) * leafLen * 0.65f).toFloat() + 10.dp.toPx()
        val ctrlX = topX + (cos(rad) * leafLen * 0.55f).toFloat()
        val ctrlY = topY + (sin(rad) * leafLen * 0.45f).toFloat() - 6.dp.toPx()
        val leaf = Path().apply {
            moveTo(topX, topY)
            quadraticTo(ctrlX, ctrlY, endX, endY)
            quadraticTo(ctrlX, ctrlY + 6.dp.toPx(), topX, topY + 3.dp.toPx())
            close()
        }
        drawPath(leaf, color)
    }
}
