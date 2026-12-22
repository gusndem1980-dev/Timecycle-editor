package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Difference
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AutoSaveStatus
import com.example.core.TargetFileCatalog
import com.example.core.WorkspaceSelectionFilter
import com.example.ui.TimecycleUiState
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.ElevatedControl
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GunmetalCard
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PacificCyan
import com.example.ui.theme.SunsetAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkspaceScreen(
    state: TimecycleUiState,
    onOpenMultiXml: () -> Unit,
    onOpenZip: () -> Unit,
    onOpenRpfBrowser: () -> Unit,
    onSaveDirectNow: () -> Unit,
    onExportXml: () -> Unit,
    onExportRpf: () -> Unit,
    onExportWorkspaceZip: () -> Unit,
    onSwitchWorkspaceFile: (String) -> Unit,
    onToggleWorkspaceFileSelected: (String) -> Unit,
    onApplyWorkspaceSelectionFilter: (WorkspaceSelectionFilter) -> Unit,
    onBackupOriginal: () -> Unit,
    onRestoreOriginal: () -> Unit,
    onToggleAutoSave: () -> Unit,
    onToggleUnitMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAllDiffs by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "file_card") {
            Surface(
                color = GunmetalCard,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.dp,
                    if (state.isRpfOpen) PacificCyan.copy(alpha = 0.6f) else HairlineBorder.copy(alpha = 0.8f),
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.filename,
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = when {
                                    state.isRpfOpen -> "RPF: ${state.rpfArchiveName} • ${state.rpfEntries.size} file"
                                    state.hasMultiWorkspace -> "${state.workspaceFiles.size} XML dimuat • ${state.totalCount} param aktif"
                                    else -> "<${state.rootTagName}> • ${state.totalCount} parameter • ${state.colorGroups.size} grup RGB"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            color = when {
                                state.isRpfOpen -> PacificCyan.copy(alpha = 0.16f)
                                state.isTemplate -> SunsetAmber.copy(alpha = 0.16f)
                                else -> EmeraldLive.copy(alpha = 0.16f)
                            },
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = when {
                                    state.isRpfOpen -> "RPF7 OPEN"
                                    state.isTemplate -> "PRESET"
                                    state.isModifierFile -> "MODIFIER"
                                    else -> "XML ASLI"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    state.isRpfOpen -> PacificCyan
                                    state.isTemplate -> SunsetAmber
                                    else -> EmeraldLive
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onOpenMultiXml,
                            colors = ButtonDefaults.buttonColors(containerColor = SunsetAmber, contentColor = ObsidianBg),
                            modifier = Modifier.weight(1f).testTag("open_xml_button"),
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(" Multi XML")
                        }
                        Button(
                            onClick = onOpenZip,
                            colors = ButtonDefaults.buttonColors(containerColor = PacificCyan, contentColor = ObsidianBg),
                            modifier = Modifier.weight(1f).testTag("open_zip_button"),
                        ) {
                            Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(" Impor ZIP")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (state.isRpfOpen) {
                            OutlinedButton(
                                onClick = onOpenRpfBrowser,
                                modifier = Modifier.weight(1f).testTag("browse_rpf_button"),
                            ) {
                                Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Isi RPF")
                            }
                        } else if (state.hasMultiWorkspace) {
                            Button(
                                onClick = onExportWorkspaceZip,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = ObsidianBg),
                                modifier = Modifier.weight(1f).testTag("export_workspace_zip_button"),
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Ekspor ZIP")
                            }
                        }
                        OutlinedButton(
                            onClick = onExportXml,
                            modifier = Modifier.weight(1f).testTag("export_xml_button"),
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Ekspor XML")
                        }
                    }

                    if (state.hasWritableSourceUri) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onSaveDirectNow,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = ObsidianBg),
                                modifier = Modifier.weight(1f).testTag("save_direct_button"),
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(if (state.isRpfOpen) " Simpan ke RPF" else " Simpan Langsung")
                            }
                            if (state.isRpfOpen) {
                                OutlinedButton(
                                    onClick = onExportRpf,
                                    modifier = Modifier.weight(1f).testTag("export_rpf_button"),
                                ) {
                                    Text("Salin RPF")
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onBackupOriginal,
                            modifier = Modifier.weight(1f).testTag("backup_xml_button"),
                        ) {
                            Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(if (state.isRpfOpen) " Backup RPF" else " Backup Asli")
                        }
                        OutlinedButton(
                            onClick = onRestoreOriginal,
                            enabled = state.modifiedCount > 0,
                            modifier = Modifier.weight(1f).testTag("restore_original_button"),
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Pulihkan")
                        }
                    }
                }
            }
        }

        // 21-Target Multi-XML / ZIP Workspace Card
        if (state.hasMultiWorkspace) {
            item(key = "workspace_21_card") {
                val matchedTotal = state.workspaceWeatherMatched + state.workspaceModifierMatched
                val isComplete = matchedTotal == TargetFileCatalog.TOTAL_TARGET_COUNT && state.workspaceMissingTargets.isEmpty()
                Surface(
                    color = GunmetalCard,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isComplete) EmeraldLive.copy(alpha = 0.5f) else SunsetAmber.copy(alpha = 0.5f),
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Daftar Target 21 XML", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = "$matchedTotal/21 acuan (${state.workspaceWeatherMatched}/17 Weather • ${state.workspaceModifierMatched}/4 Modifier)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isComplete) EmeraldLive else SunsetAmber,
                                )
                            }
                            Text(
                                text = "${state.selectedWorkspaceCount}/${state.workspaceFiles.size}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                color = PacificCyan,
                            )
                        }

                        if (state.workspaceMissingTargets.isNotEmpty()) {
                            Text(
                                text = "Belum ada: ${state.workspaceMissingTargets.take(5).joinToString(", ")}" +
                                    if (state.workspaceMissingTargets.size > 5) " +${state.workspaceMissingTargets.size - 5} lagi" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            WorkspaceSelectionFilter.entries.forEach { f ->
                                Surface(
                                    color = ElevatedControl,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onApplyWorkspaceSelectionFilter(f) },
                                ) {
                                    Text(
                                        text = f.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (f == WorkspaceSelectionFilter.NONE) TextSecondary else PacificCyan,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 300.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            state.workspaceFiles.forEach { item ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                item.isActive -> SunsetAmber.copy(alpha = 0.16f)
                                                item.isSelected -> ElevatedControl.copy(alpha = 0.65f)
                                                else -> Color.Transparent
                                            },
                                        )
                                        .clickable { onSwitchWorkspaceFile(item.path) }
                                        .padding(end = 8.dp),
                                ) {
                                    Checkbox(
                                        checked = item.isSelected,
                                        onCheckedChange = { onToggleWorkspaceFileSelected(item.path) },
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.filename,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = if (item.isActive) FontWeight.Bold else FontWeight.Normal,
                                            ),
                                            color = if (item.isActive) SunsetAmber else TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (item.modifiedCount > 0) {
                                        Surface(
                                            color = SunsetAmber.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.padding(end = 4.dp),
                                        ) {
                                            Text(
                                                text = "EDIT",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SunsetAmber,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    Surface(
                                        color = if (item.kind == TargetFileCatalog.TargetKind.MODIFIER) {
                                            PacificCyan.copy(alpha = 0.14f)
                                        } else {
                                            SunsetAmber.copy(alpha = 0.14f)
                                        },
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        Text(
                                            text = if (item.kind == TargetFileCatalog.TargetKind.MODIFIER) "MOD" else "WTH",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                            color = if (item.kind == TargetFileCatalog.TargetKind.MODIFIER) PacificCyan else SunsetAmber,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "settings_card") {
            Surface(
                color = GunmetalCard,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, HairlineBorder.copy(alpha = 0.8f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Settings, contentDescription = null, tint = PacificCyan, modifier = Modifier.size(18.dp))
                        Text("Auto-Save & Preferensi", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Save Langsung ke File / RPF", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            val statusText = when (state.autoSaveStatus) {
                                AutoSaveStatus.SAVED -> "Tersimpan otomatis ${state.lastSavedTimeLabel.orEmpty()}"
                                AutoSaveStatus.SAVING -> "Menyimpan perubahan…"
                                AutoSaveStatus.ERROR -> "Gagal menulis langsung — gunakan Ekspor"
                                AutoSaveStatus.DISABLED -> "Mati (simpan manual)"
                                AutoSaveStatus.IDLE -> if (state.hasWritableSourceUri) "Aktif • debounce 0.6 dtk" else "Buka XML/RPF dari penyimpanan untuk aktif"
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = when (state.autoSaveStatus) {
                                    AutoSaveStatus.SAVED -> EmeraldLive
                                    AutoSaveStatus.SAVING -> SunsetAmber
                                    AutoSaveStatus.ERROR -> CoralAlert
                                    else -> TextSecondary
                                },
                            )
                        }
                        Switch(
                            checked = state.autoSaveEnabled,
                            onCheckedChange = { onToggleAutoSave() },
                            modifier = Modifier.testTag("autosave_switch"),
                        )
                    }

                    if (state.hasAutoBackup) {
                        Text(
                            text = "Cadangan otomatis file asli tersimpan aman sebelum penimpaan pertama.",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldLive,
                        )
                    }

                    HorizontalDivider(color = HairlineBorder.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Format RGB 0–255", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text(
                                text = "Matikan untuk nilai HDR desimal 0.00–1.00",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        Switch(
                            checked = state.useByteRgbMode,
                            onCheckedChange = { onToggleUnitMode() },
                        )
                    }
                }
            }
        }

        item(key = "diff_card") {
            Surface(
                color = GunmetalCard,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, HairlineBorder.copy(alpha = 0.8f)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.Difference, contentDescription = null, tint = SunsetAmber, modifier = Modifier.size(18.dp))
                            Text("Ringkasan Perubahan", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Text(
                            text = "${state.diffEntries.size} diubah",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = if (state.diffEntries.isNotEmpty()) SunsetAmber else EmeraldLive,
                        )
                    }

                    if (state.diffEntries.isEmpty()) {
                        Text(
                            text = "Belum ada perubahan dibanding file awal. Edit warna atau parameter untuk melihat diff di sini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    } else {
                        val visibleDiffs = if (showAllDiffs) state.diffEntries else state.diffEntries.take(5)
                        visibleDiffs.forEachIndexed { idx, entry ->
                            if (idx > 0) HorizontalDivider(color = HairlineBorder.copy(alpha = 0.5f))
                            Column(
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ElevatedControl.copy(alpha = 0.45f))
                                    .padding(10.dp),
                            ) {
                                Text(
                                    text = entry.tagName,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    color = SunsetAmber,
                                )
                                Text(
                                    text = "- ${entry.beforeRaw}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = CoralAlert,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "+ ${entry.afterRaw}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = EmeraldLive,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (state.diffEntries.size > 5) {
                            OutlinedButton(
                                onClick = { showAllDiffs = !showAllDiffs },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(if (showAllDiffs) "Tampilkan Ringkas" else "Lihat Semua (${state.diffEntries.size})")
                            }
                        }
                    }
                }
            }
        }

        item(key = "github_cicd_card") {
            Surface(
                color = GunmetalCard,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, PacificCyan.copy(alpha = 0.4f)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Code, contentDescription = null, tint = PacificCyan, modifier = Modifier.size(20.dp))
                        Column {
                            Text("GitHub Actions CI/CD", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "Workflow build & rilis otomatis siap pakai",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }

                    PipelineRow("CI Build & Test", ".github/workflows/android-ci.yml", "JDK 21 • SDK 37")
                    PipelineRow("Release & Deploy", ".github/workflows/android-release.yml", "Tag v* • APK & AAB")
                    PipelineRow("Panduan Setup", "docs/GITHUB_CICD_GUIDE.md", "Secrets & Keystore")
                }
            }
        }
    }
}

@Composable
private fun PipelineRow(title: String, path: String, badge: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ElevatedControl.copy(alpha = 0.65f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldLive, modifier = Modifier.size(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
            Text(
                text = path,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Surface(
            color = PacificCyan.copy(alpha = 0.14f),
            shape = RoundedCornerShape(6.dp),
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = PacificCyan,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            )
        }
    }
}
