package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.ColorMath
import com.example.core.GtaTimeSlots
import com.example.core.ParameterEncyclopedia
import com.example.core.RgbColorGroup
import com.example.ui.theme.ElevatedControl
import com.example.ui.theme.GunmetalCard
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PacificCyan
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SunsetAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt


private val CinematicPresets = listOf(
    Color(0xFFFFB347),
    Color(0xFFFF6B35),
    Color(0xFFF472B6),
    Color(0xFF38D6FF),
    Color(0xFF1E4D8C),
    Color(0xFFB6C7D6),
    Color(0xFFDDE6F0),
    Color(0xFF34D399),
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RgbColorPickerSheet(
    colorGroup: RgbColorGroup,
    activeSlotIndex: Int,
    useByteRgbMode: Boolean,
    onToggleUnitMode: () -> Unit,
    onApply: (r: Float, g: Float, b: Float, slotIndices: Set<Int>) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialTriple = remember(colorGroup.id, activeSlotIndex) {
        colorGroup.rgbAt(activeSlotIndex)
    }
    val initialHsv = remember(initialTriple) {
        ColorMath.rgbToHsv(initialTriple.first, initialTriple.second, initialTriple.third)
    }

    var red by remember(colorGroup.id, activeSlotIndex) { mutableFloatStateOf(initialTriple.first.coerceIn(0f, 1f)) }
    var green by remember(colorGroup.id, activeSlotIndex) { mutableFloatStateOf(initialTriple.second.coerceIn(0f, 1f)) }
    var blue by remember(colorGroup.id, activeSlotIndex) { mutableFloatStateOf(initialTriple.third.coerceIn(0f, 1f)) }
    var hue by remember(colorGroup.id, activeSlotIndex) { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember(colorGroup.id, activeSlotIndex) { mutableFloatStateOf(initialHsv[1]) }
    var value by remember(colorGroup.id, activeSlotIndex) { mutableFloatStateOf(initialHsv[2]) }
    var hexInput by remember(colorGroup.id, activeSlotIndex) {
        mutableStateOf(ColorMath.rgbToHex(initialTriple.first, initialTriple.second, initialTriple.third))
    }
    var selectedSlots by remember(colorGroup.id, activeSlotIndex, colorGroup.slotCount) {
        mutableStateOf(setOf(activeSlotIndex.coerceIn(0, (colorGroup.slotCount - 1).coerceAtLeast(0))))
    }

    fun syncFromRgb(nr: Float, ng: Float, nb: Float) {
        red = nr.coerceIn(0f, 1f)
        green = ng.coerceIn(0f, 1f)
        blue = nb.coerceIn(0f, 1f)
        val hsv = ColorMath.rgbToHsv(red, green, blue)
        hue = hsv[0]
        sat = hsv[1]
        value = hsv[2]
        hexInput = ColorMath.rgbToHex(red, green, blue)
    }

    fun syncFromHsv(nh: Float, ns: Float, nv: Float) {
        hue = ((nh % 360f) + 360f) % 360f
        sat = ns.coerceIn(0f, 1f)
        value = nv.coerceIn(0f, 1f)
        val (nr, ng, nb) = ColorMath.hsvToRgb(hue, sat, value)
        red = nr
        green = ng
        blue = nb
        hexInput = ColorMath.rgbToHex(red, green, blue)
    }

    val currentColor by animateColorAsState(ColorMath.rgbToColor(red, green, blue), tween(120), label = "picker_cur")
    val originalColor = colorGroup.initialColorAt(activeSlotIndex)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = TextPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = colorGroup.displayLabel,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    Text(
                        text = "${colorGroup.baseName} • ${GtaTimeSlots.labelFor(activeSlotIndex, colorGroup.slotCount)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = TextSecondary,
                    )
                    ParameterEncyclopedia.lookupColor(colorGroup.baseName)?.let { explanation ->
                        val english = LocalConfiguration.current.locales[0].language == "en"
                        Text(
                            text = if (english) explanation.english else explanation.indonesian,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary.copy(alpha = 0.85f),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("color_picker_close"),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = TextSecondary)
                }
            }

            // Labeled Split Before/After Swatch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier
                            .height(54.dp)
                            .width(108.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp)),
                    ) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().background(originalColor))
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().background(currentColor))
                    }
                    Row(modifier = Modifier.width(108.dp), horizontalArrangement = Arrangement.SpaceAround) {
                        Text("ASLI", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily), color = TextSecondary)
                        Text("BARU", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily), color = SunsetAmber)
                    }
                }

                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        hexInput = raw.take(7)
                        ColorMath.parseHex(raw)?.let { (pr, pg, pb) ->
                            red = pr
                            green = pg
                            blue = pb
                            val hsv = ColorMath.rgbToHsv(pr, pg, pb)
                            hue = hsv[0]
                            sat = hsv[1]
                            value = hsv[2]
                        }
                    },
                    label = { Text("HEX", style = MaterialTheme.typography.labelSmall) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                    modifier = Modifier.weight(1f).testTag("hex_color_input"),
                )

                Surface(
                    color = ElevatedControl,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onToggleUnitMode() }
                        .testTag("toggle_rgb_unit"),
                ) {
                    Text(
                        text = if (useByteRgbMode) "0–255" else "0–1",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = SunsetAmber,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                    )
                }
            }

            SvGradientPad(
                hue = hue,
                saturation = sat,
                value = value,
                onChange = { ns, nv -> syncFromHsv(hue, ns, nv) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .testTag("rgb_sv_pad"),
            )

            HueRainbowBar(
                hue = hue,
                onChange = { nh -> syncFromHsv(nh, sat, value) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .testTag("rgb_hue_bar"),
            )

            Surface(
                color = GunmetalCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, HairlineBorder.copy(alpha = 0.7f)),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    ChannelSliderRow("R", red, Color(0xFFFF5C5C), useByteRgbMode) { syncFromRgb(it, green, blue) }
                    ChannelSliderRow("G", green, Color(0xFF4ADE80), useByteRgbMode) { syncFromRgb(red, it, blue) }
                    ChannelSliderRow("B", blue, PacificCyan, useByteRgbMode) { syncFromRgb(red, green, it) }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Palet Cepat GTA V", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    CinematicPresets.forEach { preset ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable { syncFromRgb(preset.red, preset.green, preset.blue) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(preset)
                                    .border(
                                        width = if (ColorMath.rgbToHex(preset.red, preset.green, preset.blue) == hexInput) 2.dp else 1.dp,
                                        color = if (ColorMath.rgbToHex(preset.red, preset.green, preset.blue) == hexInput) Color.White else HairlineBorder,
                                        shape = CircleShape,
                                    ),
                            )
                        }
                    }
                }
            }

            if (!colorGroup.isInlineVector && colorGroup.slotCount > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Terapkan ke Slot Waktu (${selectedSlots.size}/${colorGroup.slotCount})", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { selectedSlots = (0 until colorGroup.slotCount).toSet() }) { Text("Pilih Semua") }
                        OutlinedButton(onClick = { selectedSlots = emptySet() }) { Text("Hapus Pilihan") }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        (0 until colorGroup.slotCount).forEach { item ->
                            FilterChip(
                                selected = item in selectedSlots,
                                onClick = { selectedSlots = if (item in selectedSlots) selectedSlots - item else selectedSlots + item },
                                label = { Text(GtaTimeSlots.labelFor(item, colorGroup.slotCount), style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SunsetAmber,
                                    selectedLabelColor = ObsidianBg,
                                    containerColor = ElevatedControl,
                                    labelColor = TextSecondary,
                                ),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { syncFromRgb(initialTriple.first, initialTriple.second, initialTriple.third) },
                    modifier = Modifier.weight(1f).testTag("color_picker_reset"),
                ) {
                    Text("Reset")
                }
                Button(
                    onClick = {
                        val targets = when {
                            colorGroup.isInlineVector || colorGroup.slotCount == 1 -> setOf(0)
                            else -> selectedSlots
                        }
                        onApply(red, green, blue, targets)
                    },
                    enabled = colorGroup.isInlineVector || colorGroup.slotCount == 1 || selectedSlots.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = SunsetAmber, contentColor = ObsidianBg),
                    modifier = Modifier.weight(1.6f).testTag("color_picker_apply"),
                ) {
                    Text("Terapkan Warna")
                }
            }
        }
    }
}

@Composable
private fun SvGradientPad(
    hue: Float,
    saturation: Float,
    value: Float,
    onChange: (sat: Float, value: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pureHueColor = remember(hue) {
        val (r, g, b) = ColorMath.hsvToRgb(hue, 1f, 1f)
        ColorMath.rgbToColor(r, g, b)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
            .pointerInput(hue) {
                detectTapGestures { offset ->
                    val s = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val v = 1f - (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onChange(s, v)
                }
            }
            .pointerInput(hue) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val s = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val v = 1f - (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onChange(s, v)
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(170.dp)) {
            drawRect(brush = Brush.horizontalGradient(listOf(Color.White, pureHueColor)))
            drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
            val px = saturation * size.width
            val py = (1f - value) * size.height
            drawCircle(color = Color.Black.copy(alpha = 0.6f), radius = 12.dp.toPx(), center = Offset(px, py), style = Stroke(3.dp.toPx()))
            drawCircle(color = Color.White, radius = 10.dp.toPx(), center = Offset(px, py), style = Stroke(2.5.dp.toPx()))
        }
    }
}

@Composable
private fun HueRainbowBar(
    hue: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spectrum = remember {
        listOf(
            Color(0xFFFF0000),
            Color(0xFFFFFF00),
            Color(0xFF00FF00),
            Color(0xFF00FFFF),
            Color(0xFF0000FF),
            Color(0xFFFF00FF),
            Color(0xFFFF0000),
        )
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(17.dp))
            .border(1.dp, HairlineBorder, RoundedCornerShape(17.dp))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val h = ((offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)) * 360f
                    onChange(h)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val h = ((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)) * 360f
                    onChange(h)
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(34.dp)) {
            drawRect(brush = Brush.horizontalGradient(spectrum))
            val x = (hue / 360f).coerceIn(0f, 1f) * size.width
            drawCircle(color = ObsidianBg, radius = 12.dp.toPx(), center = Offset(x, size.height / 2f), style = Stroke(3.dp.toPx()))
            drawCircle(color = Color.White, radius = 10.dp.toPx(), center = Offset(x, size.height / 2f), style = Stroke(2.5.dp.toPx()))
        }
    }
}

@Composable
private fun ChannelSliderRow(
    channel: String,
    value: Float,
    tint: Color,
    useByteMode: Boolean,
    onChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = channel,
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
            color = tint,
            modifier = Modifier.width(16.dp),
        )
        Slider(
            value = value,
            onValueChange = onChange,
            colors = SliderDefaults.colors(
                thumbColor = tint,
                activeTrackColor = tint,
                inactiveTrackColor = ElevatedControl,
            ),
            modifier = Modifier.weight(1f),
        )
        Text(
            text = if (useByteMode) "${(value * 255f).roundToInt()}" else "%.2f".format(value),
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
            color = TextPrimary,
            modifier = Modifier.width(40.dp),
        )
    }
}
