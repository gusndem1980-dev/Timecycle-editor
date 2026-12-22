package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Water
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ColorMath
import com.example.core.GtaTimeSlots
import com.example.core.TimecycleTemplate
import com.example.core.TimecycleTemplates
import com.example.ui.TimecycleUiState
import com.example.ui.theme.ElevatedControl
import com.example.ui.theme.GunmetalCard
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PacificCyan
import com.example.ui.theme.SunsetAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun StudioScreen(
    state: TimecycleUiState,
    onSelectTemplate: (TimecycleTemplate) -> Unit,
    onOpenColorKeyword: (String) -> Unit,
    onUpdateScalar: (keyword: String, value: Float) -> Unit,
    onOpenBatchEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scene = state.previewScene
    val slot = state.activeSlotIndex

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Template Presets Row
        item(key = "templates_section") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Preset Komunitas (NVE, QuantV, Chromatic…)",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextSecondary,
                    )
                    Text(
                        text = "${state.modifiedCount} diubah",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = if (state.modifiedCount > 0) SunsetAmber else TextSecondary,
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TimecycleTemplates.all, key = { it.id }) { tpl ->
                        val active = state.isTemplate && state.activeTemplateId == tpl.id
                        Surface(
                            color = if (active) Color(tpl.accentHex).copy(alpha = 0.16f) else GunmetalCard,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) Color(tpl.accentHex) else HairlineBorder,
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectTemplate(tpl) }
                                .testTag("template_${tpl.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(tpl.accentHex)),
                                )
                                Column {
                                    Text(
                                        text = tpl.title,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = if (active) Color.White else TextPrimary,
                                    )
                                    Text(
                                        text = tpl.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
                if (state.activeSourceNote.isNotBlank()) {
                    Text(
                        text = state.activeSourceNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = PacificCyan,
                    )
                }
            }
        }

        // Quick RGB Swatches Grid
        if (scene != null) {
            item(key = "quick_rgb_grid") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Warna Cepat • ${GtaTimeSlots.labelFor(slot, 13)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextSecondary,
                        )
                        Surface(
                            color = ElevatedControl,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenBatchEdit() }
                                .testTag("studio_batch_shortcut"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Filled.Layers,
                                    contentDescription = null,
                                    tint = SunsetAmber,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text("Batch Edit", style = MaterialTheme.typography.labelSmall, color = SunsetAmber)
                            }
                        }
                    }

                    val quickSwatches = listOf(
                        Triple("Langit Atas", "sky_zenith_col", scene.zenithColor),
                        Triple("Horizon", "sky_horizon_col", scene.horizonColor),
                        Triple("Matahari", "sky_sun_col", scene.sunColor),
                        Triple("Awan", "cloud_edge_col", scene.cloudEdgeColor),
                        Triple("Kabut", "fog_col", scene.fogColor),
                        Triple("Air Laut", "water_col", scene.waterColor),
                    )
                    for (pair in quickSwatches.chunked(2)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { (title, keyword, color) ->
                                QuickColorCard(
                                    title = title,
                                    color = color,
                                    hex = ColorMath.rgbToHex(color.red, color.green, color.blue),
                                    onClick = { onOpenColorKeyword(keyword) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // Quick PostFX & Atmosphere Sliders
            item(key = "atmosphere_sliders") {
                Surface(
                    color = GunmetalCard,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, HairlineBorder.copy(alpha = 0.75f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(bottom = 4.dp),
                        ) {
                            Icon(
                                Icons.Filled.Tune,
                                contentDescription = null,
                                tint = PacificCyan,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "PostFX & Atmosfer",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                        }

                        QuickSliderRow(
                            icon = Icons.Filled.WbSunny,
                            label = "Exposure",
                            value = scene.exposure,
                            range = -1.0f..1.0f,
                            display = "%+.2f".format(scene.exposure),
                            accent = SunsetAmber,
                            onChange = { onUpdateScalar("postfx_exposure", it) },
                        )
                        QuickSliderRow(
                            icon = Icons.Filled.Colorize,
                            label = "Saturation",
                            value = scene.saturation,
                            range = 0.2f..1.8f,
                            display = "%.2f".format(scene.saturation),
                            accent = Color(0xFFF72585),
                            onChange = { onUpdateScalar("postfx_saturation", it) },
                        )
                        QuickSliderRow(
                            icon = Icons.Filled.Tune,
                            label = "Contrast",
                            value = scene.contrast,
                            range = 0.6f..1.5f,
                            display = "%.2f".format(scene.contrast),
                            accent = PacificCyan,
                            onChange = { onUpdateScalar("postfx_correct_contrast", it) },
                        )
                        QuickSliderRow(
                            icon = Icons.Filled.WbSunny,
                            label = "Bloom",
                            value = scene.bloomIntensity,
                            range = 0.0f..1.6f,
                            display = "%.2f".format(scene.bloomIntensity),
                            accent = SunsetAmber,
                            onChange = { onUpdateScalar("postfx_intensity_bloom", it) },
                        )
                        QuickSliderRow(
                            icon = Icons.Filled.Cloud,
                            label = "Kepadatan Awan",
                            value = scene.cloudDensity,
                            range = 0.0f..1.0f,
                            display = "%.2f".format(scene.cloudDensity),
                            accent = Color(0xFFCBD5E1),
                            onChange = { onUpdateScalar("cloud_density", it) },
                        )
                        QuickSliderRow(
                            icon = Icons.Filled.Water,
                            label = "Kepadatan Kabut",
                            value = scene.fogDensity,
                            range = 0.0f..1.0f,
                            display = "%.2f".format(scene.fogDensity),
                            accent = PacificCyan,
                            onChange = { onUpdateScalar("fog_density", it) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickColorCard(
    title: String,
    color: Color,
    hex: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = GunmetalCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, HairlineBorder.copy(alpha = 0.75f)),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("quick_color_$title"),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(color)
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = hex,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun QuickSliderRow(
    icon: ImageVector,
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: String,
    accent: Color,
    onChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            }
            Text(
                text = display,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                color = accent,
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = ElevatedControl,
            ),
        )
    }
}
