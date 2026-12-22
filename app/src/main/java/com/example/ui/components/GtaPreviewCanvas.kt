package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ColorMath
import com.example.core.CompareMode
import com.example.core.GtaTimeSlots
import com.example.core.PreviewSceneState
import com.example.ui.theme.ElevatedControl
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GunmetalCard
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HairlineBright
import com.example.ui.theme.IrisAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PacificCyan
import com.example.ui.theme.SunsetAmber
import com.example.ui.theme.SunsetAmberDeep
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun GtaPreviewCanvas(
    scene: PreviewSceneState,
    originalScene: PreviewSceneState?,
    compareOriginal: Boolean,
    compareMode: CompareMode,
    modifiedCount: Int,
    isExpanded: Boolean,
    activeLabel: String,
    height: Dp,
    onHourScrub: (Float) -> Unit,
    onToggleCompare: () -> Unit,
    onSelectCompareMode: (CompareMode) -> Unit,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()

    // Smooth split divider position (animates gracefully when toggled on)
    val splitAnim = remember { Animatable(0.5f) }
    // Smooth crossfade blend ratio (0f = ASLI, 1f = EDIT)
    var manualFadeTarget by remember { mutableFloatStateOf(1f) }
    var isAutoSweeping by remember { mutableStateOf(false) }
    var isPeekingOriginal by remember { mutableStateOf(false) }

    // Trigger an elegant sweep animation when entering compare mode
    LaunchedEffect(compareOriginal, compareMode) {
        if (compareOriginal && compareMode == CompareMode.SPLIT) {
            splitAnim.snapTo(0.84f)
            splitAnim.animateTo(
                targetValue = 0.5f,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessLow,
                ),
            )
        } else if (compareOriginal && compareMode == CompareMode.CROSSFADE) {
            isAutoSweeping = true
        } else {
            isAutoSweeping = false
        }
    }

    // Auto-sweep oscillator for Crossfade mode so users can watch Before ↔ After dissolve smoothly
    val infiniteTransition = rememberInfiniteTransition(label = "compare_sweep")
    val autoSweepValue by infiniteTransition.animateFloat(
        initialValue = 0.0f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sweep_progress",
    )

    val effectiveFadeTarget = when {
        isPeekingOriginal -> 0f
        compareOriginal && compareMode == CompareMode.CROSSFADE && isAutoSweeping -> autoSweepValue
        compareOriginal && compareMode == CompareMode.CROSSFADE -> manualFadeTarget
        else -> 1f
    }

    val smoothFade by animateFloatAsState(
        targetValue = effectiveFadeTarget,
        animationSpec = if (isAutoSweeping && compareOriginal && compareMode == CompareMode.CROSSFADE) {
            tween(durationMillis = 60)
        } else {
            tween(durationMillis = 360, easing = FastOutSlowInEasing)
        },
        label = "fade_blend",
    )

    // Smoothly transition atmospheric colors whenever edits, presets, or undo/redo happen
    val animatedZenith by animateColorAsState(scene.zenithColor, tween(340, easing = FastOutSlowInEasing), label = "zenith")
    val animatedAzimuth by animateColorAsState(scene.azimuthColor, tween(340, easing = FastOutSlowInEasing), label = "azimuth")
    val animatedHorizon by animateColorAsState(scene.horizonColor, tween(340, easing = FastOutSlowInEasing), label = "horizon")
    val animatedSun by animateColorAsState(scene.sunColor, tween(340, easing = FastOutSlowInEasing), label = "sun")
    val animatedMoon by animateColorAsState(scene.moonColor, tween(340, easing = FastOutSlowInEasing), label = "moon")
    val animatedCloudBase by animateColorAsState(scene.cloudBaseColor, tween(340, easing = FastOutSlowInEasing), label = "cloudB")
    val animatedCloudEdge by animateColorAsState(scene.cloudEdgeColor, tween(340, easing = FastOutSlowInEasing), label = "cloudE")
    val animatedFog by animateColorAsState(scene.fogColor, tween(340, easing = FastOutSlowInEasing), label = "fog")
    val animatedAmbient by animateColorAsState(scene.ambientColor, tween(340, easing = FastOutSlowInEasing), label = "amb")
    val animatedDir by animateColorAsState(scene.directionalColor, tween(340, easing = FastOutSlowInEasing), label = "dir")
    val animatedWater by animateColorAsState(scene.waterColor, tween(340, easing = FastOutSlowInEasing), label = "water")

    val animatedExposure by animateFloatAsState(scene.exposure, tween(300, easing = FastOutSlowInEasing), label = "exp")
    val animatedContrast by animateFloatAsState(scene.contrast, tween(300, easing = FastOutSlowInEasing), label = "con")
    val animatedSat by animateFloatAsState(scene.saturation, tween(300, easing = FastOutSlowInEasing), label = "sat")
    val animatedBloom by animateFloatAsState(scene.bloomIntensity, tween(300, easing = FastOutSlowInEasing), label = "blm")
    val animatedCloudDensity by animateFloatAsState(scene.cloudDensity, tween(300, easing = FastOutSlowInEasing), label = "cld")
    val animatedFogDensity by animateFloatAsState(scene.fogDensity, tween(300, easing = FastOutSlowInEasing), label = "fgd")
    val animatedSunSize by animateFloatAsState(scene.sunSize, tween(300, easing = FastOutSlowInEasing), label = "ssz")
    val animatedSunIntensity by animateFloatAsState(scene.sunIntensity, tween(300, easing = FastOutSlowInEasing), label = "sin")

    val smoothedScene = scene.copy(
        zenithColor = animatedZenith,
        azimuthColor = animatedAzimuth,
        horizonColor = animatedHorizon,
        sunColor = animatedSun,
        moonColor = animatedMoon,
        cloudBaseColor = animatedCloudBase,
        cloudEdgeColor = animatedCloudEdge,
        fogColor = animatedFog,
        ambientColor = animatedAmbient,
        directionalColor = animatedDir,
        waterColor = animatedWater,
        exposure = animatedExposure,
        contrast = animatedContrast,
        saturation = animatedSat,
        bloomIntensity = animatedBloom,
        cloudDensity = animatedCloudDensity,
        fogDensity = animatedFogDensity,
        sunSize = animatedSunSize,
        sunIntensity = animatedSunIntensity,
    )

    val displayBorderColor by animateColorAsState(
        targetValue = when {
            compareOriginal -> SunsetAmber.copy(alpha = 0.85f)
            isPeekingOriginal -> PacificCyan.copy(alpha = 0.85f)
            else -> HairlineBright.copy(alpha = 0.65f)
        },
        animationSpec = tween(260),
        label = "preview_border",
    )

    val outerShape = RoundedCornerShape(22.dp)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .shadow(
                    elevation = if (compareOriginal) 14.dp else 8.dp,
                    shape = outerShape,
                    ambientColor = if (compareOriginal) SunsetAmber.copy(alpha = 0.35f) else Color.Black,
                    spotColor = if (compareOriginal) SunsetAmber.copy(alpha = 0.4f) else Color.Black,
                )
                .clip(outerShape)
                .border(width = if (compareOriginal) 1.5.dp else 1.dp, color = displayBorderColor, shape = outerShape)
                .background(ObsidianBg)
                .testTag("gta_preview_canvas")
                .semantics {
                    contentDescription = "Preview atmosfer GTA V jam ${GtaTimeSlots.formatHour(scene.hour)}"
                },
        ) {
            AnimatedContent(
                targetState = compareOriginal && compareMode == CompareMode.SIDE_BY_SIDE && originalScene != null,
                transitionSpec = {
                    (fadeIn(tween(300, easing = FastOutSlowInEasing)))
                        .togetherWith(fadeOut(tween(220, easing = FastOutSlowInEasing)))
                },
                label = "compare_layout_mode",
            ) { isSideBySide ->
                if (isSideBySide && originalScene != null) {
                    // Dual synchronized Before / After side-by-side view
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ObsidianBg)
                            .pointerInput(scene.hour) {
                                detectHorizontalDragGestures { change, dragAmount ->
                                    change.consume()
                                    val w = size.width.coerceAtLeast(1)
                                    onHourScrub(scene.hour + (dragAmount / w) * 12f)
                                }
                            },
                    ) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawLosSantosScene(originalScene)
                            }
                            CompareCornerBadge(
                                text = stringResource(R.string.compare_before),
                                accent = false,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(width = 2.dp, height = height)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(SunsetAmber.copy(alpha = 0.4f), SunsetAmber, SunsetAmber.copy(alpha = 0.4f)),
                                    ),
                                ),
                        )
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawLosSantosScene(smoothedScene)
                            }
                            CompareCornerBadge(
                                text = stringResource(R.string.compare_after),
                                accent = true,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp),
                            )
                        }
                    }
                } else {
                    // Single unified canvas: Normal / Split Wipe / Crossfade Blend / Hold-to-Peek
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(compareOriginal, compareMode, scene.hour) {
                                detectHorizontalDragGestures { change, dragAmount ->
                                    change.consume()
                                    val widthPx = size.width.coerceAtLeast(1)
                                    if (compareOriginal && compareMode == CompareMode.SPLIT) {
                                        val next = (splitAnim.value + dragAmount / widthPx).coerceIn(0.06f, 0.94f)
                                        scope.launch { splitAnim.snapTo(next) }
                                    } else if (compareOriginal && compareMode == CompareMode.CROSSFADE) {
                                        isAutoSweeping = false
                                        manualFadeTarget = (manualFadeTarget + dragAmount / widthPx).coerceIn(0f, 1f)
                                    } else {
                                        val deltaHours = (dragAmount / widthPx) * 12f
                                        onHourScrub(scene.hour + deltaHours)
                                    }
                                }
                            },
                    ) {
                        val renderedScene = if (originalScene != null && smoothFade < 0.999f) {
                            ColorMath.lerpScene(originalScene, smoothedScene, smoothFade)
                        } else {
                            smoothedScene
                        }

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawLosSantosScene(renderedScene)

                            if (compareOriginal && compareMode == CompareMode.SPLIT && originalScene != null) {
                                val frac = splitAnim.value
                                val splitX = size.width * frac
                                clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                                    drawLosSantosScene(originalScene)
                                }
                                // Soft ambient glow behind the divider line
                                drawLine(
                                    color = SunsetAmber.copy(alpha = 0.28f),
                                    start = Offset(splitX, 0f),
                                    end = Offset(splitX, size.height),
                                    strokeWidth = 10.dp.toPx(),
                                )
                                // Crisp vertical split line
                                drawLine(
                                    color = Color.White.copy(alpha = 0.96f),
                                    start = Offset(splitX, 0f),
                                    end = Offset(splitX, size.height),
                                    strokeWidth = 2.dp.toPx(),
                                )
                                // Center tactile drag handle
                                val cy = size.height * 0.52f
                                drawCircle(
                                    color = ObsidianBg.copy(alpha = 0.82f),
                                    radius = 15.dp.toPx(),
                                    center = Offset(splitX, cy),
                                )
                                drawCircle(
                                    color = SunsetAmber,
                                    radius = 15.dp.toPx(),
                                    center = Offset(splitX, cy),
                                    style = Stroke(width = 2.dp.toPx()),
                                )
                                // Left / Right chevrons inside knob
                                val chev = Path().apply {
                                    moveTo(splitX - 3.5.dp.toPx(), cy - 4.dp.toPx())
                                    lineTo(splitX - 7.dp.toPx(), cy)
                                    lineTo(splitX - 3.5.dp.toPx(), cy + 4.dp.toPx())
                                    moveTo(splitX + 3.5.dp.toPx(), cy - 4.dp.toPx())
                                    lineTo(splitX + 7.dp.toPx(), cy)
                                    lineTo(splitX + 3.5.dp.toPx(), cy + 4.dp.toPx())
                                }
                                drawPath(
                                    path = chev,
                                    color = Color.White,
                                    style = Stroke(width = 1.6.dp.toPx()),
                                )
                            }
                        }

                        // Floating bottom labels synchronized with split / fade / normal state
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            when {
                                isPeekingOriginal -> {
                                    CompareCornerBadge(text = "ASLI (TAHAN)", accent = false)
                                    CompareCornerBadge(text = "Lepas untuk Edit", accent = false)
                                }
                                compareOriginal && compareMode == CompareMode.SPLIT -> {
                                    CompareCornerBadge(
                                        text = stringResource(R.string.compare_before),
                                        accent = false,
                                        modifier = Modifier.alpha((splitAnim.value * 4f).coerceIn(0f, 1f)),
                                    )
                                    CompareCornerBadge(
                                        text = stringResource(R.string.compare_after),
                                        accent = true,
                                        modifier = Modifier.alpha(((1f - splitAnim.value) * 4f).coerceIn(0f, 1f)),
                                    )
                                }
                                compareOriginal && compareMode == CompareMode.CROSSFADE -> {
                                    val pct = (smoothFade * 100f).roundToInt()
                                    CompareCornerBadge(
                                        text = if (pct < 50) "ASLI ${100 - pct}%" else "EDIT $pct%",
                                        accent = pct >= 50,
                                    )
                                    Surface(
                                        color = IrisAccent.copy(alpha = 0.85f),
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Text(
                                            text = if (isAutoSweeping) "Auto Fade" else "Geser ↔ Blend",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ObsidianBg,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                                else -> {
                                    CompareCornerBadge(text = GtaTimeSlots.periodForHour(scene.hour), accent = false)
                                    CompareCornerBadge(text = "Geser ↔ jam", accent = false)
                                }
                            }
                        }
                    }
                }
            }

            // Top Glassmorphic HUD Overlay
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = ObsidianBg.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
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
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = Color.White,
                        )
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(if (modifiedCount > 0) SunsetAmber else EmeraldLive),
                        )
                        Text(
                            text = activeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Quick Hold-to-Peek Before/After Button
                    if (originalScene != null && !compareOriginal) {
                        Surface(
                            color = if (isPeekingOriginal) PacificCyan else ObsidianBg.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isPeekingOriginal) PacificCyan else Color.White.copy(alpha = 0.14f),
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onPress = {
                                            isPeekingOriginal = true
                                            tryAwaitRelease()
                                            isPeekingOriginal = false
                                        },
                                    )
                                }
                                .testTag("preview_peek_button"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Visibility,
                                    contentDescription = "Tahan untuk melihat versi asli",
                                    tint = if (isPeekingOriginal) ObsidianBg else PacificCyan,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    // Toggle Comparison Drawer (Split / Fade / Side-by-Side)
                    Surface(
                        color = if (compareOriginal) SunsetAmber else ObsidianBg.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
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

                    // Fullscreen / Expand Toggle
                    Surface(
                        color = ObsidianBg.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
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
        }

        // Animated Before / After Comparison Mode Control Strip
        AnimatedVisibility(
            visible = compareOriginal && originalScene != null,
            enter = expandVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(220)),
            exit = shrinkVertically(tween(200)) + fadeOut(tween(180)),
        ) {
            Surface(
                color = GunmetalCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SunsetAmber.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CompareModeChip(
                            icon = Icons.Filled.Splitscreen,
                            label = stringResource(R.string.compare_mode_split),
                            selected = compareMode == CompareMode.SPLIT,
                            onClick = { onSelectCompareMode(CompareMode.SPLIT) },
                            modifier = Modifier.weight(1f).testTag("compare_mode_split"),
                        )
                        CompareModeChip(
                            icon = Icons.Filled.Gradient,
                            label = stringResource(R.string.compare_mode_crossfade),
                            selected = compareMode == CompareMode.CROSSFADE,
                            onClick = { onSelectCompareMode(CompareMode.CROSSFADE) },
                            modifier = Modifier.weight(1f).testTag("compare_mode_fade"),
                        )
                        CompareModeChip(
                            icon = Icons.Filled.ViewColumn,
                            label = stringResource(R.string.compare_mode_side),
                            selected = compareMode == CompareMode.SIDE_BY_SIDE,
                            onClick = { onSelectCompareMode(CompareMode.SIDE_BY_SIDE) },
                            modifier = Modifier.weight(1f).testTag("compare_mode_side"),
                        )
                    }

                    // Contextual Blend / Split slider for precision animated inspection
                    AnimatedVisibility(visible = compareMode == CompareMode.CROSSFADE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                color = if (isAutoSweeping) IrisAccent else ElevatedControl,
                                shape = CircleShape,
                            ) {
                                IconButton(
                                    onClick = { isAutoSweeping = !isAutoSweeping },
                                    modifier = Modifier.testTag("compare_auto_fade_toggle"),
                                ) {
                                    Icon(
                                        imageVector = if (isAutoSweeping) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = "Auto fade sebelum dan sesudah",
                                        tint = if (isAutoSweeping) ObsidianBg else IrisAccent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Text(
                                text = "ASLI",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = TextSecondary,
                            )
                            Slider(
                                value = smoothFade,
                                onValueChange = {
                                    isAutoSweeping = false
                                    manualFadeTarget = it
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = IrisAccent,
                                    activeTrackColor = SunsetAmber,
                                    inactiveTrackColor = ElevatedControl,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "EDIT",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = SunsetAmber,
                            )
                        }
                    }

                    AnimatedVisibility(visible = compareMode == CompareMode.SPLIT) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Posisi Split",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                            Slider(
                                value = splitAnim.value,
                                onValueChange = { v -> scope.launch { splitAnim.snapTo(v) } },
                                valueRange = 0.06f..0.94f,
                                colors = SliderDefaults.colors(
                                    thumbColor = SunsetAmber,
                                    activeTrackColor = SunsetAmber,
                                    inactiveTrackColor = ElevatedControl,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${(splitAnim.value * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = SunsetAmber,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareModeChip(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) SunsetAmber else ElevatedControl,
        animationSpec = tween(200),
        label = "chip_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) ObsidianBg else TextSecondary,
        animationSpec = tween(200),
        label = "chip_fg",
    )
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
            Text(
                text = " $label",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = fg,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CompareCornerBadge(
    text: String,
    accent: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (accent) {
            SunsetAmber.copy(alpha = 0.92f)
        } else {
            ObsidianBg.copy(alpha = 0.68f)
        },
        shape = RoundedCornerShape(8.dp),
        border = if (!accent) BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)) else null,
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = if (accent) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (accent) ObsidianBg else Color.White.copy(alpha = 0.92f),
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
            0.46f to azimuth,
            0.82f to horizon,
            1.0f to ColorMath.lerpColor(horizon, fogCol, 0.58f),
            startY = 0f,
            endY = horizonY + h * 0.08f,
        ),
        size = Size(w, horizonY + h * 0.08f),
    )

    // 2. Stars fading smoothly at twilight & night
    val nightAlpha = when {
        scene.hour < 5.0f -> 0.88f
        scene.hour < 6.8f -> (1f - (scene.hour - 5.0f) / 1.8f) * 0.88f
        scene.hour < 18.8f -> 0f
        scene.hour < 20.6f -> ((scene.hour - 18.8f) / 1.8f) * 0.88f
        else -> 0.88f
    }
    if (nightAlpha > 0.02f) {
        for (i in 0 until 42) {
            val sx = ((i * 73 + 17) % 100) / 100f * w
            val sy = ((i * 41 + 9) % 52) / 100f * h
            val twinkle = 0.55f + 0.45f * sin(scene.hour * 3.5f + i * 1.9f).toFloat()
            drawCircle(
                color = Color.White.copy(alpha = nightAlpha * twinkle * 0.88f),
                radius = if (i % 5 == 0) 1.7.dp.toPx() else 0.95.dp.toPx(),
                center = Offset(sx, sy),
            )
        }
    }

    // 3. Sun arc & Moon arc
    val sunX: Float
    val sunY: Float
    if (scene.hour in 5.0f..20.2f) {
        val progress = ((scene.hour - 5.0f) / 15.2f).coerceIn(0f, 1f)
        val angle = PI * (1.0 - progress)
        sunX = w * (0.14f + 0.72f * progress)
        sunY = horizonY - (sin(angle).toFloat() * h * 0.50f) + h * 0.02f

        val bloomRadius = h * (0.30f + 0.16f * scene.bloomIntensity) * (0.75f + 0.25f * scene.sunSize)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    sunCol.copy(alpha = (0.52f * scene.sunIntensity * 0.75f).coerceIn(0.16f, 0.85f)),
                    ColorMath.lerpColor(sunCol, horizon, 0.45f).copy(alpha = (0.28f * scene.bloomIntensity).coerceIn(0.06f, 0.48f)),
                    Color.Transparent,
                ),
                center = Offset(sunX, sunY),
                radius = bloomRadius,
            ),
            radius = bloomRadius,
            center = Offset(sunX, sunY),
        )
        val discR = (10f + 9f * scene.sunSize).dp.toPx()
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.98f), sunCol.copy(alpha = 0.94f), sunCol.copy(alpha = 0f)),
                center = Offset(sunX, sunY),
                radius = discR * 1.45f,
            ),
            radius = discR * 1.45f,
            center = Offset(sunX, sunY),
        )
    } else {
        val nightProgress = if (scene.hour >= 20.2f) {
            (scene.hour - 20.2f) / 8.8f
        } else {
            (scene.hour + 3.8f) / 8.8f
        }.coerceIn(0f, 1f)
        val angle = PI * (1.0 - nightProgress)
        sunX = w * (0.18f + 0.64f * nightProgress)
        sunY = horizonY - (sin(angle).toFloat() * h * 0.44f)
        val moonHalo = h * 0.22f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(moonCol.copy(alpha = 0.34f), Color.Transparent),
                center = Offset(sunX, sunY),
                radius = moonHalo,
            ),
            radius = moonHalo,
            center = Offset(sunX, sunY),
        )
        drawCircle(color = moonCol.copy(alpha = 0.96f), radius = 11.dp.toPx(), center = Offset(sunX, sunY))
        drawCircle(
            color = zenith.copy(alpha = 0.88f),
            radius = 9.5.dp.toPx(),
            center = Offset(sunX + 4.dp.toPx(), sunY - 2.dp.toPx()),
        )
    }

    // 4. Layered soft clouds
    if (scene.cloudDensity > 0.05f) {
        val drift = (scene.hour * 18f) % w
        val alpha = (0.20f + scene.cloudDensity * 0.64f).coerceIn(0f, 0.90f)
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
                color = cloudEdge.copy(alpha = alpha * 0.62f),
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
                fogCol.copy(alpha = (0.18f + scene.fogDensity * 0.62f).coerceIn(0.10f, 0.82f)),
                horizon.copy(alpha = (0.20f + scene.fogDensity * 0.45f).coerceIn(0.10f, 0.68f)),
            ),
            startY = horizonY - h * 0.26f,
            endY = horizonY + h * 0.04f,
        ),
        topLeft = Offset(0f, horizonY - h * 0.26f),
        size = Size(w, h * 0.30f),
    )

    // 7. Los Santos Downtown skyline
    val buildingBase = ColorMath.lerpColor(
        Color(0xFF0A0E14),
        ColorMath.lerpColor(ambCol, fogCol, 0.45f),
        (0.20f + scene.fogDensity * 0.42f).coerceIn(0.12f, 0.68f),
    )
    val rimLightColor = ColorMath.lerpColor(sunCol, dirCol, 0.5f).copy(alpha = 0.24f)

    data class Building(val x: Float, val width: Float, val height: Float, val spire: Boolean = false)
    val buildings = listOf(
        Building(0.03f, 0.055f, 0.12f),
        Building(0.09f, 0.045f, 0.17f),
        Building(0.145f, 0.06f, 0.14f),
        Building(0.22f, 0.05f, 0.20f),
        Building(0.278f, 0.065f, 0.26f),
        Building(0.352f, 0.072f, 0.38f, spire = true),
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
        drawRect(
            color = rimLightColor,
            topLeft = Offset(if (sunX > bx + bw / 2f) bx + bw - 2.dp.toPx() else bx, by),
            size = Size(2.dp.toPx(), bh),
        )
        if (b.spire) {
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
                                color = (if (seed == 0) coolWindow else warmWindow).copy(alpha = windowGlow * 0.75f),
                                topLeft = Offset(wx, wy),
                                size = Size(bw * 0.14f, 2.5.dp.toPx()),
                            )
                        }
                    }
                }
            }
        }
    }

    // 8. Shimmering Pacific water & sun/moon reflection column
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

    val reflectColor = if (scene.hour in 5.0f..20.2f) sunCol else moonCol
    val waterH = h - horizonY
    for (i in 0 until 9) {
        val ry = horizonY + (i + 0.6f) * (waterH / 9.5f)
        val spread = (16f + i * 16f).dp.toPx()
        val jitter = sin(scene.hour * 6f + i * 2.1f) * 8f
        drawRect(
            color = reflectColor.copy(alpha = (0.36f - i * 0.03f).coerceAtLeast(0.05f) * (0.5f + 0.5f * scene.bloomIntensity)),
            topLeft = Offset(sunX - spread * 0.5f + jitter, ry),
            size = Size(spread, 2.2.dp.toPx()),
        )
    }

    // 9. Foreground palm silhouettes
    val fgColor = Color(0xFF070A0F)
    drawPalmSilhouette(x = w * 0.11f, baseY = h * 0.96f, height = h * 0.34f, lean = 16.dp.toPx(), color = fgColor)
    drawPalmSilhouette(x = w * 0.90f, baseY = h * 0.98f, height = h * 0.38f, lean = -18.dp.toPx(), color = fgColor)

    if (windowGlow > 0.15f) {
        for (i in 0..8) {
            val lx = w * (0.06f + i * 0.11f)
            val ly = horizonY + 1.dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(SunsetAmberDeep.copy(alpha = windowGlow * 0.72f), Color.Transparent),
                    center = Offset(lx, ly),
                    radius = 12.dp.toPx(),
                ),
                radius = 12.dp.toPx(),
                center = Offset(lx, ly),
            )
            drawCircle(color = Color.White.copy(alpha = windowGlow * 0.85f), radius = 1.6.dp.toPx(), center = Offset(lx, ly))
        }
    }

    // 10. Subtle cinema vignette
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f)),
            center = Offset(w * 0.5f, h * 0.5f),
            radius = maxOf(w, h) * 0.74f,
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
