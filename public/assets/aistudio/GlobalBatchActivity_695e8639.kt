package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.GlobalBatch
import com.example.ui.theme.TimecycleLabTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GlobalBatchActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { TimecycleLabTheme { BatchScreen() } } }
    @Composable private fun BatchScreen() {
        var files by remember { mutableStateOf<Map<String, ByteArray>>(emptyMap()) }; var original by remember { mutableStateOf(files) }
        var selected by remember { mutableStateOf(setOf<String>()) }; var preview by remember { mutableStateOf<GlobalBatch.Result?>(null) }
        var undo by remember { mutableStateOf<Map<String, ByteArray>?>(null) }; var redo by remember { mutableStateOf<Map<String, ByteArray>?>(null) }
        var tags by remember { mutableStateOf("light_dir_mult") }; var group by remember { mutableStateOf("") }; var slot by remember { mutableStateOf("") }
        var scope by remember { mutableStateOf("Weather") }; var op by remember { mutableStateOf("Multiply") }; var value by remember { mutableStateOf("1.2") }; var upper by remember { mutableStateOf("1") }
        var status by remember { mutableStateOf("Import a timecycle ZIP") }; var busy by remember { mutableStateOf(false) }; val jobs = rememberCoroutineScope()
        fun work(block: suspend () -> Unit) { busy=true; jobs.launch { try { block() } catch(e: Exception) { status=e.message ?: "Error" } finally { busy=false } } }
        val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if(uri != null) work { val loaded=withContext(Dispatchers.IO) { contentResolver.openInputStream(uri)!!.use { GlobalBatch.read(it) } }; files=loaded; original=loaded; selected=loaded.keys.filter { it.endsWith(".xml",true) }.toSet(); preview=null; undo=null; redo=null; status="Loaded ${selected.size} XML" } }
        val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri -> if(uri != null) work { withContext(Dispatchers.IO) { contentResolver.openOutputStream(uri)!!.use { GlobalBatch.write(files,it) } }; status="ZIP exported" } }
        Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Global Batch Editor", style=MaterialTheme.typography.headlineSmall)
            Text(status); if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Button({open.launch(arrayOf("*/*"))}, enabled=!busy) { Text("Import ZIP") }
            Row { TextButton({selected=files.keys.filter { it.endsWith(".xml",true) }.toSet(); preview=null},enabled=!busy){Text("Select all")}; TextButton({selected=emptySet(); preview=null},enabled=!busy){Text("Clear") } }
            Text("${selected.size} XML selected")
            files.keys.filter { it.endsWith(".xml",true) }.forEach { name -> Row { Checkbox(name in selected,{ checked -> selected=if(checked) selected+name else selected-name; preview=null },enabled=!busy); Text(name,Modifier.padding(top=12.dp)) } }
            Text("Target type")
            Row { listOf("Weather","Modifier").forEach { s -> FilterChip(scope==s,{scope=s; slot=""; preview=null},{Text(s)},enabled=!busy) } }
            OutlinedTextField(tags,{tags=it;preview=null},label={Text("Exact parameter names (comma separated)")},enabled=!busy)
            OutlinedTextField(group,{group=it;preview=null},label={Text("Region / modifier name (blank = all)")},enabled=!busy)
            OutlinedTextField(slot,{slot=it;preview=null},label={Text(if(scope=="Weather") "Keyframe 1–13 (blank = all)" else "Value 1–2 (blank = both)")},enabled=!busy)
            listOf(listOf("Set","Add","Subtract"),listOf("Multiply","Percent","Clamp")).forEach { row -> Row { row.forEach { s -> FilterChip(op==s,{op=s;preview=null},{Text(s)},enabled=!busy) } } }
            OutlinedTextField(value,{value=it;preview=null},label={Text(if(op=="Clamp") "Minimum" else "Value")},enabled=!busy)
            if(op=="Clamp") OutlinedTextField(upper,{upper=it;preview=null},label={Text("Maximum")},enabled=!busy)
            Button({ work { val i=if(slot.isBlank()) null else slot.toInt().also { require(it in 1..(if(scope=="Weather") 13 else 2)) }-1; val r=withContext(Dispatchers.Default){GlobalBatch.apply(files,selected,tags.split(',').map{it.trim()}.filter{it.isNotEmpty()}.toSet(),scope,group.trim(),i,op,value.toDouble(),if(op=="Clamp") upper.toDouble() else 0.0)}; preview=r; status="Preview: ${r.changedFiles} files, ${r.changedValues} values" } },enabled=!busy && selected.isNotEmpty()){Text("Preview changes")}
            Button({preview?.let { undo=files; redo=null; files=it.files; status="Batch applied"; preview=null }},enabled=!busy && (preview?.changedFiles ?: 0)>0){Text("Apply batch")}
            Row { TextButton({undo?.let { redo=files; files=it; undo=null; preview=null; status="Undone" }},enabled=!busy && undo!=null){Text("Undo")}; TextButton({redo?.let { undo=files; files=it; redo=null; preview=null; status="Redone" }},enabled=!busy && redo!=null){Text("Redo")}; TextButton({undo=files; files=original; redo=null; preview=null; status="Original restored"},enabled=!busy && original.isNotEmpty()){Text("Restore") } }
            Button({save.launch("timecycle-edited.zip")},enabled=!busy && files.isNotEmpty()){Text("Export ZIP")}
        }
    }
}
