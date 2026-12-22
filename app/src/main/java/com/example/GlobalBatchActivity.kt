package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.example.core.GlobalBatch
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
import com.example.ui.theme.TimecycleLabTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GlobalBatchActivity : ComponentActivity() {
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

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun BatchScreen(onBack: () -> Unit) {
        var files by remember { mutableStateOf<Map<String, ByteArray>>(emptyMap()) }
        var original by remember { mutableStateOf(files) }
        var selected by remember { mutableStateOf(setOf<String>()) }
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
        var status by remember { mutableStateOf("Impor arsip ZIP berisi XML timecycle") }
        var busy by remember { mutableStateOf(false) }
        val jobs = rememberCoroutineScope()

        fun work(block: suspend () -> Unit) {
            busy = true
            jobs.launch {
                try {
                    block()
                } catch (e: Exception) {
                    status = e.message ?: "Terjadi kesalahan"
                } finally {
                    busy = false
                }
            }
        }

        val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                work {
                    val loaded = withContext(Dispatchers.IO) { contentResolver.openInputStream(uri)!!.use { GlobalBatch.read(it) } }
                    files = loaded
                    original = loaded
                    selected = loaded.keys.filter { it.endsWith(".xml", true) }.toSet()
                    preview = null
                    undo = null
                    redo = null
                    status = "Berhasil memuat ${selected.size} file XML"
                }
            }
        }
        val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri != null) {
                work {
                    withContext(Dispatchers.IO) { contentResolver.openOutputStream(uri)!!.use { GlobalBatch.write(files, it) } }
                    status = "ZIP berhasil diekspor"
                }
            }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TextPrimary)
                    }
                    Column {
                        Text("Global Batch ZIP", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                        Text(status, style = MaterialTheme.typography.bodySmall, color = PacificCyan)
                    }
                }
                if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = SunsetAmber)

                Surface(
                    color = GunmetalCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { open.launch(arrayOf("*/*")) },
                                enabled = !busy,
                                colors = ButtonDefaults.buttonColors(containerColor = SunsetAmber, contentColor = ObsidianBg),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(" Impor ZIP")
                            }
                            Button(
                                onClick = { save.launch("timecycle-edited.zip") },
                                enabled = !busy && files.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(containerColor = PacificCyan, contentColor = ObsidianBg),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(" Ekspor ZIP")
                            }
                        }
                        if (files.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("${selected.size} XML dipilih", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                Row {
                                    TextButton(onClick = { selected = files.keys.filter { it.endsWith(".xml", true) }.toSet(); preview = null }, enabled = !busy) { Text("Semua", color = PacificCyan) }
                                    TextButton(onClick = { selected = emptySet(); preview = null }, enabled = !busy) { Text("Hapus", color = TextSecondary) }
                                }
                            }
                            files.keys.filter { it.endsWith(".xml", true) }.forEach { name ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = name in selected,
                                        onCheckedChange = { checked ->
                                            selected = if (checked) selected + name else selected - name
                                            preview = null
                                        },
                                        enabled = !busy,
                                    )
                                    Text(name, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily), color = TextPrimary)
                                }
                            }
                        }
                    }
                }

                Surface(
                    color = GunmetalCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Tipe Target", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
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
                        OutlinedTextField(
                            value = tags,
                            onValueChange = { tags = it; preview = null },
                            label = { Text("Nama parameter (pisah koma)") },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = group,
                            onValueChange = { group = it; preview = null },
                            label = { Text("Region / modifier (kosong = semua)") },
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
                        Text("Operasi", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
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
                                label = { Text("Maksimum") },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    work {
                                        val i = if (slot.isBlank()) null else slot.toInt().also { require(it in 1..(if (scope == "Weather") 13 else 2)) } - 1
                                        val r = withContext(Dispatchers.Default) {
                                            GlobalBatch.apply(files, selected, tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet(), scope, group.trim(), i, op, value.toDouble(), if (op == "Clamp") upper.toDouble() else 0.0)
                                        }
                                        preview = r
                                        status = "Preview: ${r.changedFiles} file, ${r.changedValues} nilai berubah"
                                    }
                                },
                                enabled = !busy && selected.isNotEmpty(),
                                modifier = Modifier.weight(1f),
                            ) { Text("Preview") }
                            Button(
                                onClick = {
                                    preview?.let {
                                        undo = files
                                        redo = null
                                        files = it.files
                                        status = "Batch diterapkan (${it.changedValues} nilai)"
                                        preview = null
                                    }
                                },
                                enabled = !busy && (preview?.changedFiles ?: 0) > 0,
                                colors = ButtonDefaults.buttonColors(containerColor = SunsetAmber, contentColor = ObsidianBg),
                                modifier = Modifier.weight(1f),
                            ) { Text("Terapkan") }
                        }
                        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { undo?.let { redo = files; files = it; undo = null; preview = null; status = "Undo selesai" } }, enabled = !busy && undo != null) { Text("Undo", color = SunsetAmber) }
                            TextButton(onClick = { redo?.let { undo = files; files = it; redo = null; preview = null; status = "Redo selesai" } }, enabled = !busy && redo != null) { Text("Redo", color = SunsetAmber) }
                            TextButton(onClick = { undo = files; files = original; redo = null; preview = null; status = "Original dipulihkan" }, enabled = !busy && original.isNotEmpty()) { Text("Pulihkan", color = TextSecondary) }
                        }
                    }
                }
            }
        }
    }
}
