package com.example.ui.components

import com.example.ui.localizedLabel
import com.example.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.GtaTimeSlots
import com.example.core.ParameterItem
import com.example.core.ParameterEncyclopedia
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.GunmetalCard
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PacificCyan
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SunsetAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParameterEditSheet(
    parameter: ParameterItem,
    activeSlotIndex: Int,
    onApply: (String) -> String?,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val slotValues = remember(parameter.id) {
        mutableStateListOf<String>().apply { addAll(parameter.tokens) }
    }
    var rawMode by remember { mutableStateOf(false) }
    var rawText by remember(parameter.id) { mutableStateOf(parameter.currentRaw) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var showInfo by remember(parameter.id) { mutableStateOf(false) }
    val english = LocalContext.current.resources.configuration.locales[0].language == "en"
    if (showInfo) {
        val explanation = ParameterEncyclopedia.lookup(parameter.tagName)
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text(parameter.tagName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(parameter.category.localizedLabel())
                    Text(parameter.group)
                    Text(if (english) "Values: ${parameter.slotCount}" else "Jumlah nilai: ${parameter.slotCount}")
                    explanation?.range?.let { range ->
                        Text(
                            text = if (english) "Typical range: $range" else "Rentang umum: $range",
                            color = TextSecondary,
                        )
                    }
                    Text(
                        text = if (english) "Meaning / technical note" else "Arti / keterangan teknis",
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(if (explanation == null) {
                        if (english) "Meaning has not been identified. Change cautiously and test in game."
                        else "Arti belum teridentifikasi. Ubah secara hati-hati dan uji di game."
                    } else if (english) explanation.english else explanation.indonesian)
                    if (explanation != null) {
                        Text(
                            text = when (explanation.meaningConfidence) {
                                "unknown" -> if (english) "Meaning not identified" else "Arti belum teridentifikasi"
                                else -> if (english) "Technical interpretation; not an official Rockstar definition"
                                    else "Interpretasi teknis; bukan definisi resmi Rockstar"
                            },
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    if (explanation?.performanceWarning == true) {
                        Text(stringResource(R.string.performance_warning_body), color = SunsetAmber)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text("OK") } },
        )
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = parameter.tagName,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = SunsetAmber,
                    )
                    Text(
                        text = parameter.group,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                TextButton(onClick = { showInfo = true }) { Text("Info") }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = TextSecondary)
                }
            }

            if (parameter.hasPlaceholder) {
                Surface(
                    color = PacificCyan.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PacificCyan.copy(alpha = 0.4f)),
                ) {
                    Text(
                        text = stringResource(R.string.batch_ui_14),
                        style = MaterialTheme.typography.bodySmall,
                        color = PacificCyan,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            // Dual Before (dashed cyan) vs After (solid amber) 24h Curve Sparkline!
            if (slotValues.size >= 2) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DualParameterSparkline(
                        initialValues = parameter.initialTokens.map { it.toDoubleOrNull()?.toFloat() },
                        currentValues = slotValues.map { it.toDoubleOrNull()?.toFloat() },
                        activeIndex = activeSlotIndex.coerceIn(0, slotValues.lastIndex),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(88.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.batch_ui_15), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text(stringResource(R.string.batch_ui_16), style = MaterialTheme.typography.labelSmall, color = SunsetAmber)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        if (rawMode) {
                            val parts = rawText.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                            if (parts.size == slotValues.size) {
                                slotValues.clear()
                                slotValues.addAll(parts)
                            }
                        }
                        rawMode = false
                        errorMsg = null
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Per Slot (${slotValues.size})", color = if (!rawMode) SunsetAmber else TextSecondary)
                }
                OutlinedButton(
                    onClick = {
                        rawText = slotValues.joinToString(" ")
                        rawMode = true
                        errorMsg = null
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.batch_ui_17), color = if (rawMode) SunsetAmber else TextSecondary)
                }
            }

            if (rawMode) {
                OutlinedTextField(
                    value = rawText,
                    onValueChange = {
                        rawText = it
                        errorMsg = null
                    },
                    label = { Text("Nilai Vektor XML (${parameter.slotCount} token)") },
                    minLines = 3,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                    modifier = Modifier.fillMaxWidth().testTag("param_raw_input"),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in slotValues.indices step 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SlotField(
                                index = i,
                                total = slotValues.size,
                                value = slotValues[i],
                                isHighlighted = i == activeSlotIndex,
                                isPlaceholder = parameter.initialTokens.getOrNull(i) == ParameterItem.PLACEHOLDER,
                                onValueChange = {
                                    slotValues[i] = it
                                    errorMsg = null
                                },
                                modifier = Modifier.weight(1f),
                            )
                            if (i + 1 < slotValues.size) {
                                SlotField(
                                    index = i + 1,
                                    total = slotValues.size,
                                    value = slotValues[i + 1],
                                    isHighlighted = (i + 1) == activeSlotIndex,
                                    isPlaceholder = parameter.initialTokens.getOrNull(i + 1) == ParameterItem.PLACEHOLDER,
                                    onValueChange = {
                                        slotValues[i + 1] = it
                                        errorMsg = null
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Box(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Text(text = errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = CoralAlert)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        slotValues.clear()
                        slotValues.addAll(parameter.initialTokens)
                        rawText = parameter.initialRaw
                        errorMsg = null
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Reset", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = {
                        val payload = if (rawMode) rawText else slotValues.joinToString(" ")
                        val err = onApply(payload)
                        if (err != null) errorMsg = err
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SunsetAmber, contentColor = ObsidianBg),
                    modifier = Modifier.weight(1.5f).testTag("param_apply_button"),
                ) {
                    Text(stringResource(R.string.batch_ui_18))
                }
            }
        }
    }
}

@Composable
private fun SlotField(
    index: Int,
    total: Int,
    value: String,
    isHighlighted: Boolean,
    isPlaceholder: Boolean,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        label = {
            Text(
                text = GtaTimeSlots.labelFor(index, total) + if (isPlaceholder) " (tpl)" else "",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = if (isHighlighted) SunsetAmber else TextSecondary,
            )
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
        modifier = modifier,
    )
}

@Composable
private fun DualParameterSparkline(
    initialValues: List<Float?>,
    currentValues: List<Float?>,
    activeIndex: Int,
    modifier: Modifier = Modifier,
) {
    val allNums = (initialValues + currentValues).filterNotNull()
    val minV = allNums.minOrNull() ?: 0f
    val maxV = allNums.maxOrNull() ?: 1f
    val range = (maxV - minV).takeIf { it > 0.0001f } ?: 1f

    Surface(
        color = GunmetalCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = modifier,
    ) {
        Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Canvas(modifier = Modifier.fillMaxWidth().height(66.dp)) {
                val count = maxOf(initialValues.size, currentValues.size).coerceAtLeast(2)

                // Original dashed reference curve
                val origPts = initialValues.mapIndexedNotNull { i, v ->
                    v?.let {
                        val x = (i.toFloat() / (count - 1)) * size.width
                        val y = size.height - ((it - minV) / range) * (size.height - 8.dp.toPx()) - 4.dp.toPx()
                        Offset(x, y)
                    }
                }
                if (origPts.size >= 2) {
                    val origPath = Path().apply {
                        moveTo(origPts.first().x, origPts.first().y)
                        for (i in 1 until origPts.size) lineTo(origPts[i].x, origPts[i].y)
                    }
                    drawPath(
                        origPath,
                        color = TextSecondary.copy(alpha = 0.65f),
                        style = Stroke(
                            width = 1.6.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                            cap = StrokeCap.Round,
                        ),
                    )
                }

                // Live edited amber curve
                val curPts = currentValues.mapIndexedNotNull { i, v ->
                    v?.let {
                        val x = (i.toFloat() / (count - 1)) * size.width
                        val y = size.height - ((it - minV) / range) * (size.height - 8.dp.toPx()) - 4.dp.toPx()
                        Offset(x, y)
                    }
                }
                if (curPts.size >= 2) {
                    val line = Path().apply {
                        moveTo(curPts.first().x, curPts.first().y)
                        for (i in 1 until curPts.size) lineTo(curPts[i].x, curPts[i].y)
                    }
                    val fill = Path().apply {
                        addPath(line)
                        lineTo(curPts.last().x, size.height)
                        lineTo(curPts.first().x, size.height)
                        close()
                    }
                    drawPath(
                        fill,
                        brush = Brush.verticalGradient(
                            listOf(SunsetAmber.copy(alpha = 0.28f), Color.Transparent),
                        ),
                    )
                    drawPath(
                        line,
                        color = SunsetAmber,
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                for (i in currentValues.indices) {
                    val v = currentValues[i] ?: continue
                    val x = (i.toFloat() / (count - 1)) * size.width
                    val y = size.height - ((v - minV) / range) * (size.height - 8.dp.toPx()) - 4.dp.toPx()
                    if (i == activeIndex) {
                        drawCircle(color = SunsetAmber.copy(alpha = 0.35f), radius = 8.dp.toPx(), center = Offset(x, y))
                        drawCircle(color = Color.White, radius = 4.dp.toPx(), center = Offset(x, y))
                    } else {
                        drawCircle(color = PacificCyan.copy(alpha = 0.85f), radius = 2.5.dp.toPx(), center = Offset(x, y))
                    }
                }
            }
        }
    }
}
