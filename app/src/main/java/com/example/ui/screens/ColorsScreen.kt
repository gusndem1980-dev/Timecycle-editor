package com.example.ui.screens

import com.example.ui.localizedLabel
import com.example.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ColorMath
import com.example.core.GtaTimeSlots
import com.example.core.ParameterCategory
import com.example.core.ParameterEncyclopedia
import com.example.core.RgbColorGroup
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
fun ColorsScreen(
    state: TimecycleUiState,
    onSelectCategory: (ParameterCategory) -> Unit,
    onOpenColorPicker: (RgbColorGroup) -> Unit,
    onToggleSelectColorGroup: (RgbColorGroup) -> Unit,
    onToggleUnitMode: () -> Unit,
    onOpenBatchEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val groups = state.filteredColorGroups
    val categories = listOf(
        ParameterCategory.ALL,
        ParameterCategory.SKY,
        ParameterCategory.SUN_MOON,
        ParameterCategory.CLOUDS,
        ParameterCategory.FOG_HAZE,
        ParameterCategory.LIGHT,
        ParameterCategory.WATER,
    )

    Column(modifier = modifier) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item {
                FilterChip(
                    selected = state.useByteRgbMode,
                    onClick = onToggleUnitMode,
                    label = {
                        Text(
                            if (state.useByteRgbMode) "0–255" else "HDR 0–1",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PacificCyan,
                        selectedLabelColor = ObsidianBg,
                        containerColor = ElevatedControl,
                        labelColor = SunsetAmber,
                    ),
                    modifier = Modifier.testTag("colors_unit_chip"),
                )
            }
            items(categories) { cat ->
                FilterChip(
                    selected = state.selectedCategory == cat,
                    onClick = { onSelectCategory(cat) },
                    label = { Text(cat.localizedLabel(), style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SunsetAmber,
                        selectedLabelColor = ObsidianBg,
                        containerColor = GunmetalCard,
                        labelColor = TextSecondary,
                    ),
                )
            }
        }

        if (groups.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(36.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.ColorLens, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(36.dp))
                    Text(stringResource(R.string.ui_local_9), color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "header_info") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${groups.size} kanal warna • Slot ${GtaTimeSlots.labelFor(state.activeSlotIndex, 13)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        if (state.selectedParamIds.isNotEmpty()) {
                            Surface(
                                color = SunsetAmber,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenBatchEdit() },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Filled.Layers, contentDescription = null, tint = ObsidianBg, modifier = Modifier.size(14.dp))
                                    Text("Tint (${state.selectedParamIds.size})", style = MaterialTheme.typography.labelSmall, color = ObsidianBg)
                                }
                            }
                        }
                    }
                }
                items(groups, key = { it.id }) { cg ->
                    val allSelected = setOf(cg.rParamId, cg.gParamId, cg.bParamId).all { it in state.selectedParamIds }
                    ColorGroupCard(
                        colorGroup = cg,
                        activeSlotIndex = state.activeSlotIndex,
                        useByteMode = state.useByteRgbMode,
                        isSelected = allSelected,
                        onTapPick = { onOpenColorPicker(cg) },
                        onToggleSelect = { onToggleSelectColorGroup(cg) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ColorGroupCard(
    colorGroup: RgbColorGroup,
    activeSlotIndex: Int,
    useByteMode: Boolean,
    isSelected: Boolean,
    onTapPick: () -> Unit,
    onToggleSelect: () -> Unit,
) {
    val english = LocalConfiguration.current.locales[0].language == "en"
    val explanation = ParameterEncyclopedia.lookupColor(colorGroup.baseName)
    val activeColor by animateColorAsState(colorGroup.colorAt(activeSlotIndex), tween(240), label = "cg_col")
    val beforeColor = colorGroup.initialColorAt(activeSlotIndex)
    val (rr, gg, bb) = colorGroup.rgbAt(activeSlotIndex)
    val hex = ColorMath.rgbToHex(rr, gg, bb)
    val rgbReadout = if (useByteMode) {
        "R ${(rr * 255).toInt().coerceIn(0, 255)}  G ${(gg * 255).toInt().coerceIn(0, 255)}  B ${(bb * 255).toInt().coerceIn(0, 255)}"
    } else {
        "R %.2f  G %.2f  B %.2f".format(rr, gg, bb)
    }
    val borderColor by animateColorAsState(
        targetValue = when {
            isSelected -> SunsetAmber
            colorGroup.isModified -> SunsetAmber.copy(alpha = 0.55f)
            else -> HairlineBorder.copy(alpha = 0.75f)
        },
        animationSpec = tween(220),
        label = "cg_border",
    )

    Surface(
        color = GunmetalCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onTapPick() }
            .testTag("color_card_${colorGroup.baseName}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.5.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                ) {
                    if (colorGroup.isModified) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().background(beforeColor))
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().background(activeColor))
                    } else {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().background(activeColor))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = colorGroup.displayLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (colorGroup.isModified) {
                            Surface(
                                color = SunsetAmber.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(5.dp),
                            ) {
                                Text(
                                    text = "EDITED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SunsetAmber,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "$hex  •  $rgbReadout",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = TextSecondary,
                        maxLines = 1,
                    )
                    if (explanation != null) {
                        Text(
                            text = if (english) explanation.english else explanation.indonesian,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                        Text(
                            text = if (english) "Technical interpretation" else "Interpretasi teknis",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary.copy(alpha = 0.65f),
                            maxLines = 1,
                        )
                    }
                }
                IconButton(onClick = onToggleSelect) {
                    Icon(
                        imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                        contentDescription = "Pilih untuk batch",
                        tint = if (isSelected) SunsetAmber else TextSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // Dual 24-Hour Gradient Strip when modified (Top: ASLI, Bottom: EDIT)
            if (colorGroup.colors.size >= 2) {
                if (colorGroup.isModified && colorGroup.initialColors.size >= 2) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(Brush.horizontalGradient(colorGroup.initialColors))
                                .border(0.5.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp))
                                .background(Brush.horizontalGradient(colorGroup.colors))
                                .border(0.5.dp, SunsetAmber.copy(alpha = 0.4f), RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp)),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(stringResource(R.string.ui_local_10), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text(stringResource(R.string.ui_local_11), style = MaterialTheme.typography.labelSmall, color = SunsetAmber)
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(Brush.horizontalGradient(colorGroup.colors))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(7.dp)),
                    )
                }
            }
        }
    }
}
