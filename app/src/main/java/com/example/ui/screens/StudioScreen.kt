package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Compare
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.stringResource
import com.example.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ColorMath
import com.example.core.CompareMode
import com.example.core.GtaTimeSlots
import com.example.core.TimecycleTemplate
import com.example.core.TimecycleTemplates
import com.example.ui.TimecycleUiState
import com.example.ui.theme.ElevatedControl
import com.example.ui.theme.GunmetalCard
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IrisAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PacificCyan
import com.example.ui.theme.RoseNeon
import com.example.ui.theme.SunsetAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun StudioScreen(
    state: TimecycleUiState,
    onSelectTemplate: (TimecycleTemplate) -> Unit,
    onApplyPresetToWorkspace: (String) -> Unit,
    onOpenColorKeyword: (String) -> Unit,
    onUpdateScalar: (keyword: String, value: Float) -> Unit,
    onOpenBatchEdit: () -> Unit,
    onLaunchCompare: (CompareMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingPreset by remember { mutableStateOf<TimecycleTemplate?>(null) }
    pendingPreset?.let { tpl ->
        AlertDialog(
            onDismissRequest = { pendingPreset = null },
            title = { Text(stringResource(R.string.performance_warning_title)) },
            text = { Text(stringResource(R.string.performance_warning_body)) },
            confirmButton = { TextButton(onClick = { pendingPreset = null; onSelectTemplate(tpl) }) { Text(stringResource(R.string.performance_continue)) } },
            dismissButton = { TextButton(onClick = { pendingPreset = null }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
    val scene = state.previewScene
    val origScene = state.originalPreviewScene
    val slot = state.activeSlotIndex

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Quick Before/After Compare Launch Banner (smoothly appears as soon as any edit is made)
        item(key = "compare_banner") {
            AnimatedVisibility(
                visible = state.modifiedCount > 0,
                enter = expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(240)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(180)),
            ) {
                Surface(
                    color = GunmetalCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.dp,
                        Brush.horizontalGradient(
                            listOf(SunsetAmber.copy(alpha = 0.65f), IrisAccent.copy(alpha = 0.55f), PacificCyan.copy(alpha = 0.55f)),
                        ),
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Surface(
                                color = SunsetAmber.copy(alpha = 0.16f),
                                shape = CircleShape,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Compare,
                                    contentDescription = null,
                                    tint = SunsetAmber,
                                    modifier = Modifier.padding(7.dp).size(16.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = "${state.modifiedCount} Perubahan Aktif",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = stringResource(R.string.ui_local_5),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            QuickCompareActionPill("Split", state.compareOriginal && state.compareMode == CompareMode.SPLIT) {
                                onLaunchCompare(CompareMode.SPLIT)
                            }
                            QuickCompareActionPill("Fade", state.compareOriginal && state.compareMode == CompareMode.CROSSFADE) {
                                onLaunchCompare(CompareMode.CROSSFADE)
                            }
                        }
                    }
                }
            }
        }

        // Template Presets Row
        item(key = "templates_section") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (state.isTemplate) "Preset Atmosfer" else "Grade Preset (Non-Destruktif)",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = if (state.modifiedCount > 0) "${state.modifiedCount} diubah" else "Original",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = if (state.modifiedCount > 0) SunsetAmber else TextSecondary,
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TimecycleTemplates.all, key = { it.id }) { tpl ->
                        val active = if (state.isTemplate) {
                            state.activeTemplateId == tpl.id
                        } else {
                            state.activePresetGradeId == tpl.id
                        }
                        val accent = Color(tpl.accentHex)
                        val bg by animateColorAsState(
                            targetValue = if (active) accent.copy(alpha = 0.16f) else GunmetalCard,
                            animationSpec = tween(220),
                            label = "tpl_bg_${tpl.id}",
                        )
                        val border by animateColorAsState(
                            targetValue = if (active) accent else HairlineBorder.copy(alpha = 0.8f),
                            animationSpec = tween(220),
                            label = "tpl_bd_${tpl.id}",
                        )
                        Surface(
                            color = bg,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(if (active) 1.5.dp else 1.dp, border),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    if (tpl.title.contains("colourful", true) || tpl.title.contains("colorful", true)) pendingPreset = tpl
                                    else onSelectTemplate(tpl)
                                }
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
                                        .background(accent),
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
                if (!state.isTemplate && state.workspaceFiles.size > 1 && state.activePresetGradeId != null) {
                    Surface(
                        color = PacificCyan.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, PacificCyan.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onApplyPresetToWorkspace(state.activePresetGradeId) }
                            .testTag("apply_preset_all_workspace"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Filled.Layers, contentDescription = null, tint = PacificCyan, modifier = Modifier.size(15.dp))
                            Text(
                                text = "Terapkan grade ini ke ${state.selectedWorkspaceCount} file terpilih",
                                style = MaterialTheme.typography.labelSmall,
                                color = PacificCyan,
                            )
                        }
                    }
                }
                if (state.activeSourceNote.isNotBlank()) {
                    Text(
                        text = state.activeSourceNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = PacificCyan.copy(alpha = 0.9f),
                    )
                }
            }
        }

        // Quick RGB Swatches Grid with Split Before/After Preview!
        if (scene != null && origScene != null) {
            item(key = "quick_rgb_grid") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Warna Cepat • ${GtaTimeSlots.labelFor(slot, 13)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Surface(
                            color = ElevatedControl,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, SunsetAmber.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenBatchEdit() }
                                .testTag("studio_batch_shortcut"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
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

                    data class SwatchSpec(val title: String, val keyword: String, val before: Color, val after: Color)
                    val quickSwatches = listOf(
                        SwatchSpec("Langit Atas", "sky_zenith_col", origScene.zenithColor, scene.zenithColor),
                        SwatchSpec("Horizon", "sky_horizon_col", origScene.horizonColor, scene.horizonColor),
                        SwatchSpec("Matahari", "sky_sun_col", origScene.sunColor, scene.sunColor),
                        SwatchSpec("Awan", "cloud_edge_col", origScene.cloudEdgeColor, scene.cloudEdgeColor),
                        SwatchSpec("Kabut", "fog_col", origScene.fogColor, scene.fogColor),
                        SwatchSpec("Air Laut", "water_col", origScene.waterColor, scene.waterColor),
                    )
                    for (pair in quickSwatches.chunked(2)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { spec ->
                                QuickColorCard(
                                    title = spec.title,
                                    beforeColor = spec.before,
                                    afterColor = spec.after,
                                    onClick = { onOpenColorKeyword(spec.keyword) },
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
                    border = BorderStroke(1.dp, HairlineBorder.copy(alpha = 0.8f)),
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
                                text = stringResource(R.string.ui_local_6),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                        }

                        Text(
                            text = stringResource(R.string.performance_warning_body),
                            color = SunsetAmber,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        fun findParam(aliases: List<String>) = aliases.firstNotNullOfOrNull { kw ->
                            state.parameters.firstOrNull {
                                val group = if (state.selectedGroup == TimecycleUiState.ALL_GROUPS)
                                    state.groupNames.firstOrNull { g -> g.endsWith("region: URBAN", true) }
                                        ?: state.groupNames.firstOrNull { g -> g != TimecycleUiState.ALL_GROUPS }
                                else state.selectedGroup
                                (group == null || it.group == group) && it.tagName.equals(kw, ignoreCase = true)
                            }
                        }

                        fun sliderMeta(aliases: List<String>, fallbackRange: ClosedFloatingPointRange<Float>): Triple<String, Float, Float>? {
                            val p = findParam(aliases) ?: return null
                            val idx = slot.coerceIn(0, (p.slotCount - 1).coerceAtLeast(0))
                            val cur = p.numericAt(idx)?.toFloat() ?: return null
                            val init = p.initialNumericAt(idx)?.toFloat() ?: cur
                            return Triple(p.tagName, cur, init)
                        }

                        val exp = sliderMeta(listOf("postfx_exposure"), -1.5f..2.0f)
                        if (exp != null) {
                            QuickSliderRow(
                                icon = Icons.Filled.WbSunny,
                                label = "Exposure",
                                value = exp.second,
                                initialValue = exp.third,
                                range = -1.5f..2.0f,
                                display = "%+.2f".format(exp.second),
                                accent = SunsetAmber,
                                onChange = { onUpdateScalar(exp.first, it) },
                            )
                        }
                        val sat = sliderMeta(listOf("postfx_desaturation", "postfx_saturation"), 0.0f..2.0f)
                        if (sat != null) {
                            QuickSliderRow(
                                icon = Icons.Filled.Colorize,
                                label = if (sat.first == "postfx_desaturation") "Desaturation" else "Saturation",
                                value = sat.second,
                                initialValue = sat.third,
                                range = 0.0f..2.0f,
                                display = "%.2f".format(sat.second),
                                accent = RoseNeon,
                                onChange = { onUpdateScalar(sat.first, it) },
                            )
                        }
                        val contrast = sliderMeta(listOf("postfx_correct_contrast", "postfx_contrast"), 0.5f..1.6f)
                        if (contrast != null) {
                            QuickSliderRow(icon = Icons.Filled.Tune, label = "Contrast", value = contrast.second,
                                initialValue = contrast.third, range = 0.5f..1.6f, display = "%.2f".format(contrast.second),
                                accent = SunsetAmber, onChange = { onUpdateScalar(contrast.first, it) })
                        }
                        val lightDir = sliderMeta(listOf("light_dir_mult"), 0.0f..30.0f)
                        if (lightDir != null) {
                            val maxR = if (lightDir.first == "light_dir_mult") maxOf(25f, lightDir.third * 2f) else 1.6f
                            val minR = if (lightDir.first == "light_dir_mult") 0f else 0.5f
                            QuickSliderRow(
                                icon = Icons.Filled.Tune,
                                label = if (lightDir.first == "light_dir_mult") "Light Dir Mult" else "Contrast",
                                value = lightDir.second,
                                initialValue = lightDir.third,
                                range = minR..maxR,
                                display = "%.2f".format(lightDir.second),
                                accent = PacificCyan,
                                onChange = { onUpdateScalar(lightDir.first, it) },
                            )
                        }
                        val bloom = sliderMeta(listOf("postfx_intensity_bloom"), 0.0f..2.5f)
                        if (bloom != null) {
                            QuickSliderRow(
                                icon = Icons.Filled.WbSunny,
                                label = "Bloom",
                                value = bloom.second,
                                initialValue = bloom.third,
                                range = 0.0f..maxOf(1.6f, bloom.third * 2.5f),
                                display = "%.2f".format(bloom.second),
                                accent = SunsetAmber,
                                onChange = { onUpdateScalar(bloom.first, it) },
                            )
                        }
                        val cloud = sliderMeta(listOf("sky_cloud_overall_strength", "cloud_density"), 0.0f..1.5f)
                        if (cloud != null) {
                            QuickSliderRow(
                                icon = Icons.Filled.Cloud,
                                label = stringResource(R.string.ui_local_7),
                                value = cloud.second,
                                initialValue = cloud.third,
                                range = 0.0f..1.5f,
                                display = "%.2f".format(cloud.second),
                                accent = Color(0xFFCBD5E1),
                                onChange = { onUpdateScalar(cloud.first, it) },
                            )
                        }
                        val fog = sliderMeta(listOf("fog_density"), 0.0f..10.0f)
                        if (fog != null) {
                            val maxFog = when {
                                fog.third > 20f -> maxOf(150f, fog.third * 1.6f)
                                fog.third > 2f -> maxOf(10f, fog.third * 2.2f)
                                else -> 5.0f
                            }
                            QuickSliderRow(
                                icon = Icons.Filled.Water,
                                label = stringResource(R.string.ui_local_8),
                                value = fog.second,
                                initialValue = fog.third,
                                range = 0.0f..maxFog,
                                display = "%.2f".format(fog.second),
                                accent = PacificCyan,
                                onChange = { onUpdateScalar(fog.first, it) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickCompareActionPill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = if (active) SunsetAmber else ElevatedControl,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() },
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (active) ObsidianBg else TextPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun QuickColorCard(
    title: String,
    beforeColor: Color,
    afterColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val changed = ColorMath.rgbToHex(beforeColor.red, beforeColor.green, beforeColor.blue) !=
        ColorMath.rgbToHex(afterColor.red, afterColor.green, afterColor.blue)
    val smoothAfter by animateColorAsState(afterColor, tween(280), label = "qc_$title")
    val borderColor by animateColorAsState(
        targetValue = if (changed) SunsetAmber.copy(alpha = 0.65f) else HairlineBorder.copy(alpha = 0.75f),
        animationSpec = tween(220),
        label = "qcb_$title",
    )

    Surface(
        color = GunmetalCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor),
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
            // Split Before/After swatch when modified
            Row(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
            ) {
                if (changed) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight().background(beforeColor))
                    Box(modifier = Modifier.weight(1f).fillMaxHeight().background(smoothAfter))
                } else {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight().background(smoothAfter))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (changed) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(SunsetAmber),
                        )
                    }
                }
                Text(
                    text = ColorMath.rgbToHex(smoothAfter.red, smoothAfter.green, smoothAfter.blue),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = if (changed) SunsetAmber else TextSecondary,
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
    initialValue: Float,
    range: ClosedFloatingPointRange<Float>,
    display: String,
    accent: Color,
    onChange: (Float) -> Unit,
) {
    val delta = value - initialValue
    val changed = kotlin.math.abs(delta) > 0.009f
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
                if (changed) {
                    Surface(
                        color = accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(5.dp),
                    ) {
                        Text(
                            text = "%+.2f".format(delta),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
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
