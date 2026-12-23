package com.example.ui.components

import com.example.ui.localizedLabel
import com.example.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ui.TimecycleUiState
import com.example.core.ParameterCategory
import com.example.core.ParameterItem
import com.example.core.BatchOpType
import com.example.core.BatchTargetScope
import com.example.core.ColorMath
import com.example.core.GtaTimeSlots
import com.example.ui.theme.CoralAlert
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

data class BatchFileTarget(
    val path: String,
    val name: String,
    val kind: String,
    val active: Boolean,
    val selected: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BatchEditSheet(
    totalCount: Int,
    selectedCount: Int,
    filteredCount: Int,
    activeGroupLabel: String,
    activeSlotIndex: Int,
    onExecute: (
        scope: BatchTargetScope,
        slotIndices: Set<Int>,
        opType: BatchOpType,
        numericArg: Double,
        tintRgb: Triple<Float, Float, Float>,
        categories: Set<ParameterCategory>,
    ) -> Unit,
    onExecuteMacro: (macroId: String) -> Unit,
    onDismiss: () -> Unit,
    workspaceFileNames: List<String> = emptyList(),
    workspaceMode: Boolean = false,
    fileTargets: List<BatchFileTarget> = emptyList(),
    onFileTargetsChanged: (Set<String>) -> Unit = {},
    parameters: List<ParameterItem> = emptyList(),
    selectedParamIds: Set<String> = emptySet(),
    filteredParamIds: Set<String> = emptySet(),
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var scope by remember {
        mutableStateOf(
            when {
                selectedCount > 0 -> BatchTargetScope.SELECTED
                filteredCount > 0 && filteredCount < totalCount -> BatchTargetScope.FILTERED
                else -> BatchTargetScope.FILTERED
            },
        )
    }
    var opType by remember { mutableStateOf(BatchOpType.MULTIPLY) }
    var numericInput by remember { mutableStateOf("1.10") }
    var selectedSlots by remember { mutableStateOf(GtaTimeSlots.ALL_INDICES) }
    var tintR by remember { mutableFloatStateOf(1.0f) }
    var tintG by remember { mutableFloatStateOf(0.92f) }
    var tintB by remember { mutableFloatStateOf(0.82f) }
    var inputError by remember { mutableStateOf<String?>(null) }
    var pendingMacro by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showFileTargets by remember { mutableStateOf(false) }
    val selectedPaths = fileTargets.filter { it.selected }.map { it.path }.toSet()
    val hasFiles = !workspaceMode || workspaceFileNames.isNotEmpty()

    var categories by remember { mutableStateOf(emptySet<ParameterCategory>()) }
    val baseCount = when (scope) {
        BatchTargetScope.ALL -> totalCount
        BatchTargetScope.SELECTED -> selectedCount
        BatchTargetScope.FILTERED -> filteredCount
        BatchTargetScope.ACTIVE_GROUP -> parameters.count { activeGroupLabel == TimecycleUiState.ALL_GROUPS || it.group == activeGroupLabel }
    }

    val targetCount = if (categories.isEmpty()) baseCount else parameters.count { p ->
        p.category in categories && when (scope) {
            BatchTargetScope.ALL -> true
            BatchTargetScope.SELECTED -> p.id in selectedParamIds
            BatchTargetScope.FILTERED -> p.id in filteredParamIds
            BatchTargetScope.ACTIVE_GROUP -> activeGroupLabel == TimecycleUiState.ALL_GROUPS || p.group == activeGroupLabel
        }
    }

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(color = SunsetAmber.copy(alpha = 0.16f), shape = RoundedCornerShape(10.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Layers,
                            contentDescription = null,
                            tint = SunsetAmber,
                            modifier = Modifier.padding(8.dp).size(20.dp),
                        )
                    }
                    Column {
                        Text("Batch Editing & Macro", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text(stringResource(R.string.batch_ui_0), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("batch_sheet_close")) {
                    Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = TextSecondary)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.batch_ui_1), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Text(if (workspaceMode) "${workspaceFileNames.size} file XML terpilih di Workspace" else "File aktif",
                    style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                if (workspaceMode) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuickMaskChip("Semua") { onFileTargetsChanged(fileTargets.map { it.path }.toSet()) }
                        QuickMaskChip("Weather") { onFileTargetsChanged(fileTargets.filter { it.kind == "WEATHER" }.map { it.path }.toSet()) }
                        QuickMaskChip("Modifier") { onFileTargetsChanged(fileTargets.filter { it.kind == "MODIFIER" }.map { it.path }.toSet()) }
                        QuickMaskChip("Aktif") { onFileTargetsChanged(fileTargets.filter { it.active }.map { it.path }.toSet()) }
                        QuickMaskChip("Kosong") { onFileTargetsChanged(emptySet()) }
                    }
                    OutlinedButton(onClick = { showFileTargets = !showFileTargets }) {
                        Text(if (showFileTargets) "Tutup daftar file" else "Pilih file individual")
                    }
                    if (showFileTargets) {
                        fileTargets.forEach { file ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                androidx.compose.material3.Checkbox(
                                    checked = file.selected,
                                    onCheckedChange = { checked ->
                                        onFileTargetsChanged(if (checked) selectedPaths + file.path else selectedPaths - file.path)
                                    },
                                )
                                Column {
                                    Text(file.name + if (file.active) " (aktif)" else "", style = MaterialTheme.typography.bodyMedium)
                                    Text(file.path, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                    Text(if (hasFiles) workspaceFileNames.joinToString(", ") else "Pilih file di Workspace terlebih dahulu.",
                        style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }

            Surface(
                color = GunmetalCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, PacificCyan.copy(alpha = 0.35f)),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = PacificCyan, modifier = Modifier.size(16.dp))
                        Text(stringResource(R.string.batch_ui_2), style = MaterialTheme.typography.labelLarge, color = PacificCyan)
                    }
                    val macros = listOf(
                        "brighter_day" to "+15% Terang Siang",
                        "less_fog" to "-28% Kabut",
                        "warm_sunset" to "Hangatkan Senja",
                        "cool_night" to "Malam Sejuk",
                        "boost_bloom" to "Boost Bloom",
                        "reset_all" to "Reset Semua",
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        macros.forEach { (id, label) ->
                            Surface(
                                color = ElevatedControl,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = hasFiles) { pendingMacro = id to label }
                                    .testTag("batch_macro_$id"),
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (id == "reset_all") CoralAlert else SunsetAmber,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.batch_ui_3), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BatchTargetScope.entries.forEach { item ->
                        val countLabel = when (item) {
                            BatchTargetScope.ALL -> "Semua ($totalCount)"
                            BatchTargetScope.SELECTED -> "Terpilih ($selectedCount)"
                            BatchTargetScope.FILTERED -> "Filter ($filteredCount)"
                            BatchTargetScope.ACTIVE_GROUP -> activeGroupLabel
                        }
                        FilterChip(
                            selected = scope == item,
                            onClick = { scope = item },
                            label = { Text(countLabel, style = MaterialTheme.typography.labelSmall) },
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

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.batch_ui_4), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = categories.isEmpty(), onClick = { categories = emptySet() }, label = { Text(stringResource(R.string.batch_ui_5)) })
                    ParameterCategory.entries.filter { it != ParameterCategory.ALL }.forEach { category ->
                        FilterChip(selected = category in categories,
                            onClick = { categories = if (category in categories) categories - category else categories + category },
                            label = { Text(category.localizedLabel()) })
                    }
                }
                Text(stringResource(R.string.batch_ui_6), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.batch_ui_7), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BatchOpType.entries.forEach { op ->
                        FilterChip(
                            selected = opType == op,
                            onClick = {
                                opType = op
                                inputError = null
                                numericInput = when (op) {
                                    BatchOpType.MULTIPLY -> "1.10"
                                    BatchOpType.OFFSET -> "0.05"
                                    BatchOpType.SET -> "0.50"
                                    else -> numericInput
                                }
                            },
                            label = { Text(op.label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PacificCyan,
                                selectedLabelColor = ObsidianBg,
                                containerColor = ElevatedControl,
                                labelColor = TextSecondary,
                            ),
                        )
                    }
                }
                Text(text = opType.hint, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }

            when (opType) {
                BatchOpType.MULTIPLY, BatchOpType.OFFSET, BatchOpType.SET -> {
                    OutlinedTextField(
                        value = numericInput,
                        onValueChange = { numericInput = it; inputError = null },
                        label = {
                            Text(
                                when (opType) {
                                    BatchOpType.MULTIPLY -> "Faktor Pengali"
                                    BatchOpType.OFFSET -> "Nilai Tambah / Kurang"
                                    else -> "Nilai Tetap Baru"
                                },
                            )
                        },
                        isError = inputError != null,
                        supportingText = inputError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFamily),
                        modifier = Modifier.fillMaxWidth().testTag("batch_numeric_input"),
                    )
                    val presets = when (opType) {
                        BatchOpType.MULTIPLY -> listOf("0.80", "0.90", "1.10", "1.25", "1.50")
                        BatchOpType.OFFSET -> listOf("-0.10", "-0.05", "+0.05", "+0.10", "+0.20")
                        else -> listOf("0.00", "0.25", "0.50", "0.75", "1.00")
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        presets.forEach { preset ->
                            Surface(
                                color = ElevatedControl,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { numericInput = preset.removePrefix("+") },
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                    Text(
                                        text = preset,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = SunsetAmber,
                                    )
                                }
                            }
                        }
                    }
                }
                BatchOpType.RGB_TINT -> {
                    Surface(color = GunmetalCard, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, HairlineBorder)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(stringResource(R.string.batch_ui_8), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(ColorMath.hdrRgbToDisplayColor(tintR, tintG, tintB))
                                        .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                                )
                            }
                            TintSliderRow("R", tintR, Color(0xFFFF5C5C)) { tintR = it }
                            TintSliderRow("G", tintG, Color(0xFF4ADE80)) { tintG = it }
                            TintSliderRow("B", tintB, PacificCyan) { tintB = it }
                        }
                    }
                }
                BatchOpType.COPY_ACTIVE_SLOT -> {
                    Surface(color = GunmetalCard, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, HairlineBorder)) {
                        Text(
                            text = "Nilai dari slot ${GtaTimeSlots.labelFor(activeSlotIndex, 13)} akan disalin ke semua slot terpilih.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
                BatchOpType.RESET -> Unit
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Slot Waktu (${selectedSlots.size}/13)", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        QuickMaskChip("Semua") { selectedSlots = GtaTimeSlots.ALL_INDICES }
                        QuickMaskChip("Siang") { selectedSlots = GtaTimeSlots.DAY_INDICES }
                        QuickMaskChip("Senja") { selectedSlots = GtaTimeSlots.SUNSET_INDICES }
                        QuickMaskChip("Malam") { selectedSlots = GtaTimeSlots.NIGHT_INDICES }
                        QuickMaskChip("Kosong") { selectedSlots = emptySet() }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    GtaTimeSlots.SHORT_LABELS.forEachIndexed { idx, lbl ->
                        val active = idx in selectedSlots
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) SunsetAmber else ElevatedControl)
                                .clickable { selectedSlots = if (active) selectedSlots - idx else selectedSlots + idx }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = if (active) ObsidianBg else TextSecondary,
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.batch_ui_9), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Text("${if (workspaceMode) workspaceFileNames.size else 1} file • $targetCount parameter referensi • ${selectedSlots.size} slot",
                    style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text("Operasi: ${opType.label}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                if (scope == BatchTargetScope.ALL) Text(stringResource(R.string.batch_ui_10),
                    style = MaterialTheme.typography.bodySmall, color = CoralAlert)
                if (workspaceMode) Text(stringResource(R.string.batch_ui_11), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.batch_ui_12)) }
                Button(
                    onClick = {
                        val needsNumber = opType in setOf(BatchOpType.MULTIPLY, BatchOpType.OFFSET, BatchOpType.SET)
                        val parsed = if (needsNumber) numericInput.replace(',', '.').toDoubleOrNull() else 1.0
                        if (needsNumber && (parsed == null || !parsed.isFinite())) {
                            inputError = "Masukkan angka valid"
                            return@Button
                        }
                        onExecute(scope, selectedSlots, opType, parsed ?: 1.0, Triple(tintR, tintG, tintB), categories)
                    },
                    enabled = hasFiles && targetCount > 0 && selectedSlots.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = SunsetAmber, contentColor = ObsidianBg),
                    modifier = Modifier.weight(1.6f).testTag("batch_apply_button"),
                ) {
                    Text("Terapkan ($targetCount)")
                }
            }
        }
    }
    pendingMacro?.let { (id, label) ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingMacro = null },
            title = { Text(label) },
            text = { Text("Terapkan macro ke ${if (workspaceMode) workspaceFileNames.size else 1} file? " +
                if (id == "reset_all") "Parameter akan dikembalikan ke nilai asli." else "Macro menggunakan parameter dan slot waktu bawaannya.") },
            confirmButton = { Button(onClick = { pendingMacro = null; onExecuteMacro(id) }) { Text(stringResource(R.string.batch_ui_13)) } },
            dismissButton = { OutlinedButton(onClick = { pendingMacro = null }) { Text(stringResource(R.string.batch_ui_12)) } },
        )
    }
}

@Composable
private fun TintSliderRow(label: String, value: Float, tint: Color, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
            color = tint,
            modifier = Modifier.size(18.dp),
        )
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..1.6f,
            colors = SliderDefaults.colors(thumbColor = tint, activeTrackColor = tint, inactiveTrackColor = ElevatedControl),
            modifier = Modifier.weight(1f),
        )
        Text(text = "%.2f".format(value), style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily), color = TextPrimary)
    }
}

@Composable
private fun QuickMaskChip(label: String, onClick: () -> Unit) {
    Surface(
        color = ElevatedControl,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() },
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = PacificCyan, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
    }
}
