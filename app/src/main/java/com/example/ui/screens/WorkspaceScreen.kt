package com.example.ui.screens

import com.example.R
import androidx.compose.ui.res.stringResource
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
    onSaveDirectNow: () -> Unit,
    onExportXml: () -> Unit,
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
    var showGuide by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (showGuide) {
        val english = androidx.compose.ui.platform.LocalContext.current.resources.configuration.locales[0].language == "en"
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showGuide = false },
            title = { Text("How It Works") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(if (english) "Back up your original GTA V files before editing." else "Cadangkan file original GTA V sebelum mengedit.")
                    Text(if (english) "1. Import XML or ZIP.\n2. Select a file and region or modifier.\n3. Edit parameters and inspect the preview.\n4. Export and test in GTA V." else "1. Import XML atau ZIP.\n2. Pilih file dan region atau modifier.\n3. Edit parameter dan periksa preview.\n4. Export dan uji di GTA V.")
                    HorizontalDivider(color = HairlineBorder)
                    Text(
                        if (english) "Main Timecycle — Weather & Time" else "Timecycle Utama — Cuaca & Waktu",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PacificCyan,
                    )
                    Text("w_clear.xml • w_rain.xml • w_extrasunny.xml")
                    Text(if (english)
                        "These files define the base visual environment for each weather, time and region. They control sky and cloud colors, sunlight, moonlight, sunrise and sunset, night brightness, fog, shadows and reflections."
                    else
                        "File ini mengatur visual dasar berdasarkan cuaca, waktu dan region: warna langit dan awan, cahaya matahari dan bulan, sunrise dan sunset, kecerahan malam, kabut, bayangan dan refleksi.")
                    Text(if (english)
                        "URBAN: Los Santos and surrounding urban areas.\nGLOBAL: Paleto Bay, Blaine County and surrounding countryside.\nALL: edits both regions when supported. Preview uses URBAN when available."
                    else
                        "URBAN: Los Santos dan wilayah perkotaan sekitarnya.\nGLOBAL: Paleto Bay, Blaine County dan wilayah pedesaan sekitarnya.\nALL: mengedit kedua region pada operasi yang mendukungnya. Preview menggunakan URBAN jika tersedia.")
                    Text(if (english)
                        "The Vinewood Hills area is an approximate transition observed in game, not an official boundary. Start with small adjustments to weather files before editing modifiers."
                    else
                        "Sekitar Vinewood Hills merupakan perkiraan wilayah transisi berdasarkan pengujian dalam game, bukan batas resmi. Mulai dari perubahan kecil pada file cuaca sebelum mengedit modifier.")
                    HorizontalDivider(color = HairlineBorder)
                    Text(
                        "Timecycle Modifiers",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PacificCyan,
                    )
                    Text("timecycle_mods_1.xml — timecycle_mods_4.xml")
                    Text(if (english)
                        "Modifiers alter or blend with the base timecycle in specific game contexts. Their effects depend on activation, intensity and game state. The four files are not separate day, night or weather categories."
                    else
                        "Modifier mengubah atau berpadu dengan timecycle dasar dalam konteks tertentu. Efeknya bergantung pada aktivasi, intensitas dan kondisi game. Keempat file bukan kategori siang, malam atau cuaca yang terpisah.")
                    Text(if (english)
                        "Examples: underwater blue-green tint and fog; house, garage and FIB interior lighting; camera overlays and scanlines; drunk effects, night vision, thermal vision, explosions, depth of field and cutscene effects. Exact activation varies by modifier and game version."
                    else
                        "Contoh: warna biru-hijau dan kabut bawah air; pencahayaan interior rumah, garasi dan FIB; overlay kamera dan scanline; efek mabuk, night vision, thermal vision, ledakan, depth of field dan cutscene. Aktivasi spesifik bergantung pada modifier dan versi game.")
                    Text(if (english)
                        "Select the intended modifier group, change one parameter at a time, compare Original and Modified, and use Undo if necessary. Preserve secondary tokens unless their purpose is known. Export a copy, install it using a compatible RPF editor and test the relevant scene in GTA V."
                    else
                        "Pilih grup modifier yang dituju, ubah satu parameter setiap kali, bandingkan Original dan Modified, lalu gunakan Undo bila perlu. Pertahankan token kedua jika fungsinya belum diketahui. Ekspor salinan, pasang melalui RPF editor yang kompatibel dan uji adegan terkait di GTA V.")
                    Text(
                        if (english)
                            "Advanced users only: incorrect modifier edits can cause white or black screens, broken interior lighting, excessive blur, FPS drops and incorrect mission or cutscene visuals. Always keep an original backup."
                        else
                            "Khusus pengguna berpengalaman: kesalahan edit modifier dapat menyebabkan layar putih atau hitam, pencahayaan interior rusak, blur berlebihan, FPS drop dan gangguan visual misi atau cutscene. Selalu simpan backup original.",
                        color = SunsetAmber,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(if (english) "Preview is a simulation, not direct RAGE Engine rendering." else "Preview merupakan simulasi, bukan rendering langsung RAGE Engine.")
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showGuide = false }) {
                    Text(if (english) "Close" else "Tutup")
                }
            },
        )
    }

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
                    HairlineBorder.copy(alpha = 0.8f),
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
                                state.isTemplate -> SunsetAmber.copy(alpha = 0.16f)
                                else -> EmeraldLive.copy(alpha = 0.16f)
                            },
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = when {
                                    state.isTemplate -> "PRESET"
                                    state.isModifierFile -> "MODIFIER"
                                    else -> "XML ASLI"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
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
                            Text(stringResource(R.string.ui_local_14))
                        }
                    }

                    OutlinedButton(
                        onClick = { showGuide = true },
                        modifier = Modifier.fillMaxWidth().testTag("how_it_works_button"),
                    ) {
                        Text("How It Works")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (state.hasMultiWorkspace) {
                            Button(
                                onClick = onExportWorkspaceZip,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = ObsidianBg),
                                modifier = Modifier.weight(1f).testTag("export_workspace_zip_button"),
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(stringResource(R.string.ui_local_15))
                            }
                        }
                        OutlinedButton(
                            onClick = onExportXml,
                            modifier = Modifier.weight(1f).testTag("export_xml_button"),
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(stringResource(R.string.ui_local_16))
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
                                Text(stringResource(R.string.ui_local_17))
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
                            Text(stringResource(R.string.ui_local_18))
                        }
                        OutlinedButton(
                            onClick = onRestoreOriginal,
                            enabled = state.modifiedCount > 0,
                            modifier = Modifier.weight(1f).testTag("restore_original_button"),
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(stringResource(R.string.ui_local_19))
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
                                Text(stringResource(R.string.ui_local_20), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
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
                        Text(stringResource(R.string.ui_local_21), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.ui_local_22), style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            val statusText = when (state.autoSaveStatus) {
                                AutoSaveStatus.SAVED -> "Tersimpan otomatis ${state.lastSavedTimeLabel.orEmpty()}"
                                AutoSaveStatus.SAVING -> "Menyimpan perubahan…"
                                AutoSaveStatus.ERROR -> "Gagal menulis langsung — gunakan Ekspor"
                                AutoSaveStatus.DISABLED -> "Mati (simpan manual)"
                                AutoSaveStatus.IDLE -> if (state.hasWritableSourceUri) "Aktif • debounce 0.6 dtk" else "Buka XML dari penyimpanan untuk aktif"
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
                            text = stringResource(R.string.ui_local_23),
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
                            Text(stringResource(R.string.ui_local_24), style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text(
                                text = stringResource(R.string.ui_local_25),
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
                            Text(stringResource(R.string.ui_local_26), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Text(
                            text = "${state.diffEntries.size} diubah",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = if (state.diffEntries.isNotEmpty()) SunsetAmber else EmeraldLive,
                        )
                    }

                    if (state.diffEntries.isEmpty()) {
                        Text(
                            text = stringResource(R.string.ui_local_27),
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

        item(key = "about_app_card") {
            Surface(
                color = GunmetalCard,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, PacificCyan.copy(alpha = 0.4f)),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val indonesian = androidx.compose.ui.platform.LocalContext.current.resources.configuration.locales[0].language == "id"
                    Text(if (indonesian) "Informasi Aplikasi" else "About App", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("Timecycle Lab", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text("Version " + com.example.BuildConfig.VERSION_NAME + " (" + com.example.BuildConfig.VERSION_CODE + ")", color = TextSecondary)
                    Text("Developer: Gusndem", color = TextPrimary)
                    Text(com.example.BuildConfig.APPLICATION_ID, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }
    }
}

