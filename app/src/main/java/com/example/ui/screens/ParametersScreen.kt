package com.example.ui.screens

import com.example.ui.localizedLabel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.GtaTimeSlots
import com.example.core.ParameterCategory
import com.example.core.ParameterEncyclopedia
import com.example.core.ParameterItem
import com.example.ui.TimecycleUiState
import com.example.ui.theme.CoralAlert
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
fun ParametersScreen(
    state: TimecycleUiState,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (ParameterCategory) -> Unit,
    onToggleOnlyModified: () -> Unit,
    onToggleSelectParam: (String) -> Unit,
    onSelectAllFiltered: () -> Unit,
    onClearSelection: () -> Unit,
    onEditParameter: (ParameterItem) -> Unit,
    onOpenBatchSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = state.filteredParameters

    Box(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text(stringResource(R.string.ui_local_12)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TextSecondary) },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.cd_clear_search))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("param_search_input"),
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item {
                    FilterChip(
                        selected = state.onlyModified,
                        onClick = onToggleOnlyModified,
                        label = { Text("Diubah (${state.modifiedCount})", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SunsetAmber,
                            selectedLabelColor = ObsidianBg,
                            containerColor = ElevatedControl,
                            labelColor = TextSecondary,
                        ),
                        modifier = Modifier.testTag("filter_only_modified"),
                    )
                }
                items(ParameterCategory.entries) { cat ->
                    FilterChip(
                        selected = state.selectedCategory == cat,
                        onClick = { onSelectCategory(cat) },
                        label = { Text(cat.localizedLabel(), style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PacificCyan,
                            selectedLabelColor = ObsidianBg,
                            containerColor = GunmetalCard,
                            labelColor = TextSecondary,
                        ),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${rows.size}/${state.totalCount} param • Slot ${GtaTimeSlots.labelFor(state.activeSlotIndex, 13)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Surface(
                    color = ElevatedControl,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            if (state.selectedParamIds.size == rows.size && rows.isNotEmpty()) onClearSelection()
                            else onSelectAllFiltered()
                        }
                        .testTag("select_all_params"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Filled.SelectAll, contentDescription = null, tint = PacificCyan, modifier = Modifier.size(14.dp))
                        Text(
                            text = if (state.selectedParamIds.size == rows.size && rows.isNotEmpty()) "Batal" else "Pilih Semua",
                            style = MaterialTheme.typography.labelSmall,
                            color = PacificCyan,
                        )
                    }
                }
            }

            if (rows.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.ui_local_13),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(rows, key = { it.id }) { param ->
                        val isSelected = param.id in state.selectedParamIds
                        ParameterRowCard(
                            param = param,
                            activeSlotIndex = state.activeSlotIndex,
                            isSelected = isSelected,
                            onToggleSelect = { onToggleSelectParam(param.id) },
                            onEdit = { onEditParameter(param) },
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = state.selectedParamIds.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Surface(
                color = ElevatedControl,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, SunsetAmber.copy(alpha = 0.7f)),
                shadowElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${state.selectedParamIds.size} parameter dipilih",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                    )
                    Button(
                        onClick = onOpenBatchSheet,
                        colors = ButtonDefaults.buttonColors(containerColor = SunsetAmber, contentColor = ObsidianBg),
                        modifier = Modifier.testTag("floating_batch_edit_button"),
                    ) {
                        Icon(Icons.Filled.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Batch Edit")
                    }
                }
            }
        }
    }
}

@Composable
private fun ParameterRowCard(
    param: ParameterItem,
    activeSlotIndex: Int,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onEdit: () -> Unit,
) {
    val slotChanged = param.isSlotModified(activeSlotIndex)
    val english = LocalConfiguration.current.locales[0].language == "en"
    val explanation = ParameterEncyclopedia.lookup(param.tagName)
    val borderColor by animateColorAsState(
        targetValue = when {
            isSelected -> SunsetAmber
            param.isModified -> SunsetAmber.copy(alpha = 0.45f)
            else -> HairlineBorder.copy(alpha = 0.7f)
        },
        animationSpec = tween(200),
        label = "pr_border",
    )

    Surface(
        color = GunmetalCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onEdit() }
            .testTag("param_row_${param.tagName}"),
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onToggleSelect,
                modifier = Modifier.testTag("param_check_${param.tagName}"),
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                    contentDescription = "Pilih parameter",
                    tint = if (isSelected) SunsetAmber else TextSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = param.tagName,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = if (param.isModified) SunsetAmber else TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (param.isModified) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(SunsetAmber),
                        )
                    }
                    if (param.hasPlaceholder) {
                        Surface(
                            color = PacificCyan.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = "TPL",
                                style = MaterialTheme.typography.labelSmall,
                                color = PacificCyan,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Text(
                    text = "${param.category.localizedLabel()} • ${param.slotCount} slot",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                if (explanation != null) {
                    Text(
                        text = if (english) explanation.english else explanation.indonesian,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (slotChanged) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = param.initialDisplayValueAt(activeSlotIndex),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            textDecoration = TextDecoration.LineThrough,
                        ),
                        color = CoralAlert.copy(alpha = 0.85f),
                    )
                    Surface(
                        color = SunsetAmber.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(7.dp),
                    ) {
                        Text(
                            text = param.displayValueAt(activeSlotIndex),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = SunsetAmber,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }
            } else {
                Surface(
                    color = ElevatedControl,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = param.displayValueAt(activeSlotIndex),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = PacificCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}
