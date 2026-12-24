package com.example

import com.example.ui.localizedLabel
import androidx.compose.ui.res.stringResource
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Difference
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.example.core.GlobalBatch
import com.example.core.PresetGradingEngine
import com.example.core.TargetFileCatalog
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.ElevatedControl
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GunmetalCard
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PacificCyan
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SunsetAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TimecycleLabTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class GlobalBatchActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        val language = newBase.getSharedPreferences("ui_settings", android.content.Context.MODE_PRIVATE).getString("language", "") ?: ""
        val config = android.content.res.Configuration(newBase.resources.configuration)
        if (language.isNotEmpty()) config.setLocale(java.util.Locale.forLanguageTag(language))
        super.attachBaseContext(if (language.isEmpty()) newBase else newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(SlateSurface.toArgb()),
        )
        setContent {
            TimecycleLabTheme {
                BatchScreen(onBack = { finish() })
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String {
        return contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) c.getString(idx) else null
            } else null
        } ?: "file.xml"
    }

    private fun readUriBytes(uri: Uri, limit: Long = 96L * 1024 * 1024): ByteArray {
        return contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16384)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                require(out.size().toLong() + n <= limit) { "Ukuran file melebihi 96 MB" }
                out.write(buf, 0, n)
            }
            out.toByteArray()
        } ?: error("Tidak dapat membaca file dari penyimpanan.")
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun BatchScreen(onBack: () -> Unit) {
        val english = androidx.compose.ui.platform.LocalContext.current.resources.configuration.locales[0].language == "en"
        fun tr(en: String, id: String) = if (english) en else id
        var files by remember { mutableStateOf<Map<String, ByteArray>>(emptyMap()) }
        var original by remember { mutableStateOf<Map<String, ByteArray>>(emptyMap()) }
        var fileKinds by remember { mutableStateOf<Map<String, TargetFileCatalog.TargetKind?>>(emptyMap()) }
        var selected by remember { mutableStateOf(setOf<String>()) }
        var fileSearch by remember { mutableStateOf("") }
        var batchMode by remember { mutableStateOf("Preset") } // "Preset" | "Parameter"
        var activePresetId by remember { mutableStateOf(PresetGradingEngine.profiles.first().id) }
        var presetWeather by remember { mutableStateOf(true) }
        var presetModifier by remember { mutableStateOf(true) }
        var preview by remember { mutableStateOf<GlobalBatch.Result?>(null) }
        var undo by remember { mutableStateOf<Map<String, ByteArray>?>(null) }
        var redo by remember { mutableStateOf<Map<String, ByteArray>?>(null) }
        var tags by remember { mutableStateOf("light_dir_mult") }
        var group by remember { mutableStateOf("") }
        var slot by remember { mutableStateOf("") }
        var scope by remember { mutableStateOf("Weather") }
        var op by remember { mutableStateOf("Multiply") }
        var value by remember { mutableStateOf("1.2") }
        var upper by remember { mutableStateOf("1") }
        var status by remember { mutableStateOf(tr("Import ZIP or select multiple XML files (21 target files)", "Impor ZIP atau pilih banyak file XML (target 21 file)")) }
        var busy by remember { mutableStateOf(false) }
        val jobs = rememberCoroutineScope()
        var importDecision by remember { mutableStateOf<kotlinx.coroutines.CompletableDeferred<Boolean>?>(null) }
        importDecision?.let { decision ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { decision.complete(false) },
                title = { Text(if (english) "Advanced Users Only" else "Khusus Pengguna Berpengalaman") },
                text = { Text(if (english)
                    "This import contains timecycle modifiers. Incorrect edits may cause white or black screens, broken lighting, FPS drops or mission visual issues. Keep an original backup before continuing."
                else
                    "Impor ini mengandung timecycle modifier. Kesalahan edit dapat menyebabkan layar putih atau hitam, pencahayaan rusak, FPS drop atau gangguan visual misi. Simpan backup original sebelum melanjutkan.") },
                confirmButton = { TextButton(onClick = { decision.complete(true) }) { Text(if (english) "I Understand, Continue" else "Saya Paham, Lanjutkan") } },
                dismissButton = { TextButton(onClick = { decision.complete(false) }) { Text(if (english) "Cancel" else "Batal") } },
            )
        }

        fun work(block: suspend () -> Unit) {
            if (busy) return
            busy = true
            jobs.launch {
                try {
                    block()
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    status = e.message ?: tr("An error occurred", "Terjadi kesalahan")
                } finally {
                    busy = false
                }
            }
        }

        suspend fun loadFilesMap(loaded: Map<String, ByteArray>, label: String) {
            val xmlNames = TargetFileCatalog.sortPaths(loaded.keys.filter { it.endsWith(".xml", true) })
            require(xmlNames.isNotEmpty()) { tr("No XML files found", "Tidak ada file XML ditemukan") }
            val kinds = withContext(Dispatchers.Default) {
                xmlNames.associateWith { name ->
                    GlobalBatch.detectKind(loaded[name]!!) ?: TargetFileCatalog.classifyByName(name)
                }
            }
            if (kinds.values.any { it == TargetFileCatalog.TargetKind.MODIFIER }) {
                val decision = kotlinx.coroutines.CompletableDeferred<Boolean>()
                importDecision = decision
                val accepted = try { decision.await() } finally { importDecision = null }
                if (!accepted) return
            }
            files = loaded
            original = loaded
            fileKinds = kinds
            selected = xmlNames.toSet()
            preview = null
            undo = null
            redo = null
            val cov = TargetFileCatalog.computeCoverage(xmlNames)
            status = "$label: ${xmlNames.size} XML (${cov.weatherMatched}/17 Weather • ${cov.modifierMatched}/4 Mod)"
        }

        fun runPresetPreview(profileId: String, incWeather: Boolean, incMod: Boolean) {
            val profile = PresetGradingEngine.byId(profileId) ?: return
            if (selected.isEmpty()) return
            work {
                val r = withContext(Dispatchers.Default) {
                    GlobalBatch.applyPreset(
                        currentFiles = files,
                        originalFiles = original,
                        names = selected,
                        profile = profile,
                        includeWeather = incWeather,
                        includeModifiers = incMod,
                    )
                }
                preview = r
                status = "Preview ${profile.title}: ${r.changedFiles} file, ${r.changedValues} param"
            }
        }

        val openZip = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                work {
                    val loaded = withContext(Dispatchers.IO) {
                        contentResolver.openInputStream(uri)?.use { GlobalBatch.read(it) }
                            ?: error(tr("Unable to open ZIP archive", "Tidak dapat membuka arsip ZIP"))
                    }
                    loadFilesMap(loaded, tr("ZIP loaded", "ZIP dimuat"))
                }
            }
        }

        val openMultiXml = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNotEmpty()) {
                work {
                    val loaded = withContext(Dispatchers.IO) {
                        val map = LinkedHashMap<String, ByteArray>()
                        require(uris.size <= 1000) { "Too many import files (max 1000)." }
                        val limit = 96L * 1024 * 1024
                        var total = 0L
                        val names = HashSet<String>()
                        for (uri in uris) {
                            val name = queryDisplayName(uri)
                            val bytes = readUriBytes(uri, limit - total)
                            val entries = if (name.endsWith(".zip", true))
                                GlobalBatch.read(bytes.inputStream()) else mapOf(name to bytes)
                            for ((path, data) in entries) {
                                require(names.add(path.lowercase(java.util.Locale.ROOT))) { "Duplicate import filename: $path" }
                                require(map.size < 1000 && total + data.size <= limit) { "Import exceeds 1000 entries or 96 MB." }
                                map[path] = data
                                total += data.size
                            }
                        }
                        map
                    }
                    loadFilesMap(loaded, tr("Multi-XML loaded", "Multi-XML dimuat"))
                }
            }
        }

        val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri != null) {
                work {
                    withContext(Dispatchers.IO) {
                        val snapshot = files.toMap()
                        val archive = java.io.ByteArrayOutputStream()
                        GlobalBatch.write(snapshot, archive)
                        val bytes = archive.toByteArray()
                        GlobalBatch.validateArchive(snapshot, bytes.inputStream())
                        contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) }
                            ?: error("Tidak dapat menyimpan arsip ZIP")
                    }
                    status = tr("ZIP exported (${files.keys.count { it.endsWith(".xml", true) }} XML)", "ZIP berhasil diekspor (${files.keys.count { it.endsWith(".xml", true) }} XML)")
                }
            }
        }

        val xmlNames = remember(files) { TargetFileCatalog.sortPaths(files.keys.filter { it.endsWith(".xml", true) }) }
        val filteredNames = remember(xmlNames, fileSearch) {
            val q = fileSearch.trim()
            if (q.isEmpty()) xmlNames else xmlNames.filter { it.contains(q, ignoreCase = true) }
        }
        val coverage = remember(xmlNames) { TargetFileCatalog.computeCoverage(xmlNames) }
        val weatherCount = remember(xmlNames, fileKinds) {
            xmlNames.count { fileKinds[it] == TargetFileCatalog.TargetKind.WEATHER }
        }
        val modifierCount = remember(xmlNames, fileKinds) {
            xmlNames.count { fileKinds[it] == TargetFileCatalog.TargetKind.MODIFIER }
        }

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
        ) { innerPadding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("batch_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Global Batch • 21 Target XML", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text(status, style = MaterialTheme.typography.bodySmall, color = PacificCyan, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = SunsetAmber)

                // Import & Export Card
                Surface(
                    color = GunmetalCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    // Explicit ZIP MIME types + wildcard fallback for Xiaomi/HyperOS/OEM file pickers
                                    openZip.launch(
                                        arrayOf(
                                            "application/zip",
                                            "application/x-zip-compressed",
                                            "application/x-zip",
                                            "application/octet-stream",
                                            "*/*",
                                        ),
                                    )
                                },
                                enabled = !busy,
                                colors = ButtonDefaults.buttonColors(containerColor = SunsetAmber, contentColor = ObsidianBg),
                                modifier = Modifier.weight(1f).testTag("batch_import_zip_button"),
                            ) {
                                Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(stringResource(R.string.batch_ui_19))
                            }
                            Button(
                                onClick = {
                                    openMultiXml.launch(
                                        arrayOf("text/xml", "application/xml", "*/*"),
                                    )
                                },
                                enabled = !busy,
                                colors = ButtonDefaults.buttonColors(containerColor = PacificCyan, contentColor = ObsidianBg),
                                modifier = Modifier.weight(1f).testTag("batch_import_multi_xml_button"),
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(" Multi XML")
                            }
                        }

                        if (files.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { save.launch("timecycle_21_edited.zip") },
                                enabled = !busy && files.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth().testTag("batch_export_zip_button"),
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, tint = EmeraldLive, modifier = Modifier.size(18.dp))
                                Text(tr(" Export ZIP (${xmlNames.size} XML)", " Ekspor ZIP (${xmlNames.size} XML)"), color = EmeraldLive)
                            }

                            // 21-Target Coverage Indicator
                            Surface(
                                color = ElevatedControl,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (coverage.isComplete) EmeraldLive.copy(alpha = 0.45f) else SunsetAmber.copy(alpha = 0.4f),
                                ),
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(
                                                Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = if (coverage.isComplete) EmeraldLive else SunsetAmber,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = "Target: ${coverage.totalMatched}/${TargetFileCatalog.TOTAL_TARGET_COUNT} file acuan",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = TextPrimary,
                                            )
                                        }
                                        Text(
                                            text = "${coverage.weatherMatched}/17 W • ${coverage.modifierMatched}/4 M",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                            color = if (coverage.isComplete) EmeraldLive else SunsetAmber,
                                        )
                                    }
                                    if (coverage.missingFiles.isNotEmpty()) {
                                        Text(
                                            text = "Belum dimuat: ${coverage.missingFiles.take(4).joinToString(", ")}" +
                                                if (coverage.missingFiles.size > 4) " +${coverage.missingFiles.size - 4} lagi" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                        )
                                    }
                                }
                            }

                            // Selection header + quick chips
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(tr("${selected.size}/${xmlNames.size} XML selected", "${selected.size}/${xmlNames.size} XML dipilih"), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                Text(
                                    text = stringResource(R.string.batch_ui_20),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                )
                            }

                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                BatchSelectChip("Semua (${xmlNames.size})") {
                                    selected = xmlNames.toSet()
                                    preview = null
                                }
                                BatchSelectChip("Weather ($weatherCount)") {
                                    selected = xmlNames.filter { fileKinds[it] == TargetFileCatalog.TargetKind.WEATHER }.toSet()
                                    preview = null
                                }
                                BatchSelectChip("Modifier ($modifierCount)") {
                                    selected = xmlNames.filter { fileKinds[it] == TargetFileCatalog.TargetKind.MODIFIER }.toSet()
                                    preview = null
                                }
                                BatchSelectChip("Hapus") {
                                    selected = emptySet()
                                    preview = null
                                }
                            }

                            OutlinedTextField(
                                value = fileSearch,
                                onValueChange = { fileSearch = it },
                                placeholder = { Text(stringResource(R.string.batch_ui_21)) },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TextSecondary) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 320.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                filteredNames.forEach { name ->
                                    val isChecked = name in selected
                                    val kind = fileKinds[name]
                                    val isModified = original[name]?.let { orig -> !orig.contentEquals(files[name]) } == true
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isChecked) ElevatedControl.copy(alpha = 0.7f) else Color.Transparent)
                                            .clickable(enabled = !busy) {
                                                selected = if (isChecked) selected - name else selected + name
                                                preview = null
                                            }
                                            .padding(horizontal = 4.dp, vertical = 2.dp),
                                    ) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { checked ->
                                                selected = if (checked) selected + name else selected - name
                                                preview = null
                                            },
                                            enabled = !busy,
                                        )
                                        Text(
                                            text = TargetFileCatalog.baseName(name),
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                            color = if (isChecked) TextPrimary else TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (isModified) {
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
                                            color = if (kind == TargetFileCatalog.TargetKind.MODIFIER) {
                                                PacificCyan.copy(alpha = 0.14f)
                                            } else {
                                                SunsetAmber.copy(alpha = 0.14f)
                                            },
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.padding(end = 6.dp),
                                        ) {
                                            Text(
                                                text = if (kind == TargetFileCatalog.TargetKind.MODIFIER) "MOD" else "WTH",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                color = if (kind == TargetFileCatalog.TargetKind.MODIFIER) PacificCyan else SunsetAmber,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Batch Edit Controls Card
                Surface(
                    color = GunmetalCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Mode Switcher: Preset (Non-Destruktif) vs Aturan Parameter
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            FilterChip(
                                selected = batchMode == "Preset",
                                onClick = { batchMode = "Preset"; preview = null },
                                leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(stringResource(R.string.batch_ui_22)) },
                                enabled = !busy,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SunsetAmber,
                                    selectedLabelColor = ObsidianBg,
                                    selectedLeadingIconColor = ObsidianBg,
                                    containerColor = ElevatedControl,
                                    labelColor = TextSecondary,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            FilterChip(
                                selected = batchMode == "Parameter",
                                onClick = { batchMode = "Parameter"; preview = null },
                                leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(stringResource(R.string.batch_ui_23)) },
                                enabled = !busy,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PacificCyan,
                                    selectedLabelColor = ObsidianBg,
                                    selectedLeadingIconColor = ObsidianBg,
                                    containerColor = ElevatedControl,
                                    labelColor = TextSecondary,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                        }

                        if (batchMode == "Preset") {
                            Text(
                                text = stringResource(R.string.batch_ui_24),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = presetWeather,
                                    onClick = { presetWeather = !presetWeather; preview = null },
                                    label = { Text("Weather ($weatherCount)") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SunsetAmber.copy(alpha = 0.22f),
                                        selectedLabelColor = SunsetAmber,
                                        containerColor = ElevatedControl,
                                        labelColor = TextSecondary,
                                    ),
                                )
                                FilterChip(
                                    selected = presetModifier,
                                    onClick = { presetModifier = !presetModifier; preview = null },
                                    label = { Text("Modifier ($modifierCount)") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PacificCyan.copy(alpha = 0.22f),
                                        selectedLabelColor = PacificCyan,
                                        containerColor = ElevatedControl,
                                        labelColor = TextSecondary,
                                    ),
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                PresetGradingEngine.profiles.forEach { profile ->
                                    val isSelected = activePresetId == profile.id
                                    val accent = Color(profile.accentHex)
                                    Surface(
                                        color = if (isSelected) accent.copy(alpha = 0.2f) else ElevatedControl,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) accent else HairlineBorder),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(enabled = !busy) {
                                                activePresetId = profile.id
                                                if (selected.isNotEmpty() && (presetWeather || presetModifier)) {
                                                    runPresetPreview(profile.id, presetWeather, presetModifier)
                                                }
                                            },
                                    ) {
                                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                            Text(
                                                text = profile.title,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (isSelected) Color.White else TextPrimary,
                                            )
                                            Text(profile.subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                        }
                                    }
                                }
                            }
                        } else {
                            Text(stringResource(R.string.batch_ui_25), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Weather", "Modifier").forEach { s ->
                                    FilterChip(
                                        selected = scope == s,
                                        onClick = { scope = s; slot = ""; preview = null },
                                        label = { Text(s) },
                                        enabled = !busy,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SunsetAmber,
                                            selectedLabelColor = ObsidianBg,
                                            containerColor = ElevatedControl,
                                            labelColor = TextSecondary,
                                        ),
                                    )
                                }
                            }
                            // Quick real GTA V tag chips
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val quickTags = listOf(
                                    "light_dir_mult",
                                    "fog_density",
                                    "postfx_exposure",
                                    "postfx_desaturation",
                                    "postfx_intensity_bloom",
                                    "sky_sun_hdr",
                                )
                                quickTags.forEach { t ->
                                    BatchSelectChip(t) {
                                        tags = t
                                        preview = null
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = tags,
                                onValueChange = { tags = it; preview = null },
                                label = { Text(stringResource(R.string.batch_ui_26)) },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = group,
                                onValueChange = { group = it; preview = null },
                                label = { Text(stringResource(R.string.batch_ui_27)) },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = slot,
                                onValueChange = { slot = it; preview = null },
                                label = { Text(if (scope == "Weather") "Keyframe 1–13 (kosong = semua)" else "Nilai 1–2 (kosong = keduanya)") },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(stringResource(R.string.batch_ui_28), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Set", "Add", "Subtract", "Multiply", "Percent", "Clamp").forEach { s ->
                                    FilterChip(
                                        selected = op == s,
                                        onClick = { op = s; preview = null },
                                        label = { Text(s, style = MaterialTheme.typography.labelSmall) },
                                        enabled = !busy,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = PacificCyan,
                                            selectedLabelColor = ObsidianBg,
                                            containerColor = ElevatedControl,
                                            labelColor = TextSecondary,
                                        ),
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = value,
                                onValueChange = { value = it; preview = null },
                                label = { Text(if (op == "Clamp") "Minimum" else "Nilai") },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (op == "Clamp") {
                                OutlinedTextField(
                                    value = upper,
                                    onValueChange = { upper = it; preview = null },
                                    label = { Text(stringResource(R.string.batch_ui_29)) },
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        // Preview & Apply Row
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    if (batchMode == "Preset") {
                                        runPresetPreview(activePresetId, presetWeather, presetModifier)
                                    } else {
                                        work {
                                            val i = if (slot.isBlank()) null else slot.toInt().also {
                                                require(it in 1..(if (scope == "Weather") 13 else 2)) { "Rentang keyframe tidak valid" }
                                            } - 1
                                            val r = withContext(Dispatchers.Default) {
                                                GlobalBatch.apply(
                                                    files = files,
                                                    names = selected,
                                                    tags = tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
                                                    scope = scope,
                                                    group = group.trim(),
                                                    slot = i,
                                                    op = op,
                                                    value = value.replace(',', '.').toDouble(),
                                                    upper = if (op == "Clamp") upper.replace(',', '.').toDouble() else 0.0,
                                                )
                                            }
                                            preview = r
                                            status = tr("Preview: ${r.changedFiles} files, ${r.changedValues} values changed", "Preview: ${r.changedFiles} file, ${r.changedValues} nilai berubah")
                                        }
                                    }
                                },
                                enabled = !busy && selected.isNotEmpty(),
                                modifier = Modifier.weight(1f).testTag("batch_preview_button"),
                            ) { Text("Preview") }
                            Button(
                                onClick = {
                                    preview?.let {
                                        undo = files
                                        redo = null
                                        files = it.files
                                        status = tr("Applied to ${it.changedFiles} files (${it.changedValues} values)", "Diterapkan ke ${it.changedFiles} file (${it.changedValues} nilai)")
                                        preview = null
                                    }
                                },
                                enabled = !busy && (preview?.changedFiles ?: 0) > 0,
                                colors = ButtonDefaults.buttonColors(containerColor = SunsetAmber, contentColor = ObsidianBg),
                                modifier = Modifier.weight(1f).testTag("batch_apply_button"),
                            ) { Text(stringResource(R.string.batch_ui_13)) }
                        }

                        // Diff Preview Card
                        AnimatedVisibility(visible = preview != null && preview!!.diffSamples.isNotEmpty()) {
                            preview?.let { res ->
                                Surface(
                                    color = ElevatedControl.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, PacificCyan.copy(alpha = 0.35f)),
                                ) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Filled.Difference, contentDescription = null, tint = PacificCyan, modifier = Modifier.size(16.dp))
                                            Text(
                                                text = "Preview Diff (${res.changedFiles} file • ${res.changedValues} perubahan)",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = PacificCyan,
                                            )
                                        }
                                        res.diffSamples.take(6).forEachIndexed { idx, d ->
                                            if (idx > 0) HorizontalDivider(color = HairlineBorder.copy(alpha = 0.4f))
                                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                Text(
                                                    text = "${d.fileName} • ${d.tagName}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                    color = SunsetAmber,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "- ${d.beforeRaw}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                    color = CoralAlert,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "+ ${d.afterRaw}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                    color = EmeraldLive,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                            TextButton(
                                onClick = { undo?.let { redo = files; files = it; undo = null; preview = null; status = tr("Undo complete", "Undo selesai") } },
                                enabled = !busy && undo != null,
                            ) { Text("Undo", color = SunsetAmber) }
                            TextButton(
                                onClick = { redo?.let { undo = files; files = it; redo = null; preview = null; status = tr("Redo complete", "Redo selesai") } },
                                enabled = !busy && redo != null,
                            ) { Text("Redo", color = SunsetAmber) }
                            TextButton(
                                onClick = { undo = files; files = original; redo = null; preview = null; status = tr("Original restored", "Original dipulihkan") },
                                enabled = !busy && original.isNotEmpty(),
                            ) { Text(stringResource(R.string.batch_ui_30), color = TextSecondary) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchSelectChip(label: String, onClick: () -> Unit) {
    Surface(
        color = ElevatedControl,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, HairlineBorder.copy(alpha = 0.7f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() },
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PacificCyan,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}
