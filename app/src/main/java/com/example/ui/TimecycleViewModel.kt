package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AutoSaveStatus
import com.example.core.BatchOpType
import com.example.core.BatchTargetScope
import com.example.core.ColorMath
import com.example.core.CompareMode
import com.example.core.DiffEntry
import com.example.core.GlobalBatch
import com.example.core.GtaTimeSlots
import com.example.core.ParamEdit
import com.example.core.ParameterCategory
import com.example.core.ParameterEncyclopedia
import com.example.core.ParameterItem
import com.example.core.PresetGradingEngine
import com.example.core.PreviewSceneState
import com.example.core.RgbColorGroup
import com.example.core.SessionStorage
import com.example.core.TargetFileCatalog
import com.example.core.TimecycleTemplate
import com.example.core.TimecycleTemplates
import com.example.core.WorkspaceFileItem
import com.example.core.WorkspaceSelectionFilter
import com.example.core.XmlTimecycleEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

enum class StudioTab(val label: String) {
    STUDIO("Studio"),
    COLORS("Warna"),
    PARAMETERS("Parameter"),
    WORKSPACE("Import / Export"),
}

data class TimecycleUiState(
    val isLoading: Boolean = false,
    val showModifierImportWarning: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val filename: String = "preset_nve_style.xml",
    val isTemplate: Boolean = true,
    val activeTemplateId: String = TimecycleTemplates.defaultTemplate.id,
    val activeSourceNote: String = TimecycleTemplates.defaultTemplate.sourceNote,
    val rootTagName: String = "timecycle_keyframe_data",
    val selectedTab: StudioTab = StudioTab.STUDIO,
    val previewHour: Float = 19.0f,
    val activeSlotIndex: Int = 8,
    val isPlayingCycle: Boolean = false,
    val compareOriginal: Boolean = false,
    val compareMode: CompareMode = CompareMode.SPLIT,
    val useByteRgbMode: Boolean = true,
    val isPreviewExpanded: Boolean = false,
    val previewScene: PreviewSceneState? = null,
    val originalPreviewScene: PreviewSceneState? = null,
    val parameters: List<ParameterItem> = emptyList(),
    val colorGroups: List<RgbColorGroup> = emptyList(),
    val groupNames: List<String> = emptyList(),
    val selectedGroup: String = ALL_GROUPS,
    val selectedCategory: ParameterCategory = ParameterCategory.ALL,
    val searchQuery: String = "",
    val onlyModified: Boolean = false,
    val selectedParamIds: Set<String> = emptySet(),
    val editingColorGroup: RgbColorGroup? = null,
    val editingParameter: ParameterItem? = null,
    val isBatchSheetOpen: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val undoLabel: String? = null,
    val redoLabel: String? = null,
    val modifiedCount: Int = 0,
    val totalCount: Int = 0,
    val diffEntries: List<DiffEntry> = emptyList(),
    val pendingExportBytes: ByteArray? = null,
    val pendingExportFilename: String = "edited_timecycle.xml",
    // XML Auto-Save State
    val hasWritableSourceUri: Boolean = false,
    val autoSaveEnabled: Boolean = true,
    val autoSaveStatus: AutoSaveStatus = AutoSaveStatus.IDLE,
    val lastSavedTimeLabel: String? = null,
    val hasAutoBackup: Boolean = false,
    // Multi-file / 21-target XML & ZIP Workspace
    val workspaceFiles: List<WorkspaceFileItem> = emptyList(),
    val workspaceActivePath: String? = null,
    val workspaceArchiveName: String? = null,
    val workspaceWeatherMatched: Int = 0,
    val workspaceModifierMatched: Int = 0,
    val workspaceMissingTargets: List<String> = emptyList(),
    val activePresetGradeId: String? = null,
    val dataVersion: Int = 0,
) {
    val selectedWorkspaceCount: Int get() = workspaceFiles.count { it.isSelected }
    val hasMultiWorkspace: Boolean get() = workspaceFiles.isNotEmpty()
    val isModifierFile: Boolean get() = rootTagName == "timecycle_modifier_data"
    val filteredParameters: List<ParameterItem>
        get() {
            val q = searchQuery.trim()
            return parameters.filter { p ->
                (selectedGroup == ALL_GROUPS || p.group == selectedGroup) &&
                    (selectedCategory == ParameterCategory.ALL || p.category == selectedCategory) &&
                    (!onlyModified || p.isModified) &&
                    (q.isEmpty() || p.tagName.contains(q, ignoreCase = true) || p.group.contains(q, ignoreCase = true) ||
                        ParameterEncyclopedia.lookup(p.tagName)?.let { exp ->
                            exp.english.contains(q, ignoreCase = true) || exp.indonesian.contains(q, ignoreCase = true)
                        } == true)
            }
        }

    val filteredColorGroups: List<RgbColorGroup>
        get() {
            val q = searchQuery.trim()
            return colorGroups.filter { cg ->
                (selectedGroup == ALL_GROUPS || cg.group == selectedGroup) &&
                    (selectedCategory == ParameterCategory.ALL || cg.category == selectedCategory) &&
                    (!onlyModified || cg.isModified) &&
                    (q.isEmpty() || cg.displayLabel.contains(q, ignoreCase = true) ||
                        cg.baseName.contains(q, ignoreCase = true) ||
                        cg.group.contains(q, ignoreCase = true) ||
                        ParameterEncyclopedia.lookupColor(cg.baseName)?.let { exp ->
                            exp.english.contains(q, ignoreCase = true) || exp.indonesian.contains(q, ignoreCase = true)
                        } == true)
            }
        }

    companion object {
        const val ALL_GROUPS = "Semua Grup"
    }
}

class TimecycleViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionStorage = SessionStorage(application)
    private val backupDir = File(application.filesDir, "rpf_backups").apply { mkdirs() }
    private var engine: XmlTimecycleEngine? = null
    private var sourceUri: Uri? = null
    private var hasBackedUpCurrentUri = false
    private var cycleJob: Job? = null
    private var autoSaveJob: Job? = null
    private var sessionPersistJob: Job? = null
    private val sessionPersistLock = Any()
    // Multi-file workspace backing maps (keyed by entry path)
    private val workspaceOriginalBytes = LinkedHashMap<String, ByteArray>()
    private val workspaceCurrentBytes = LinkedHashMap<String, ByteArray>()
    private data class WorkspaceBatchHistory(
        val before: Map<String, ByteArray>,
        val after: Map<String, ByteArray>,
    )
    private val workspaceUndo = java.util.ArrayDeque<WorkspaceBatchHistory>()
    private val workspaceRedo = java.util.ArrayDeque<WorkspaceBatchHistory>()

    private fun recordWorkspaceBatch(before: Map<String, ByteArray>, paths: Set<String>) {
        val changed = paths.filter { path ->
            val old = before[path]
            val now = workspaceCurrentBytes[path]
            old != null && now != null && !old.contentEquals(now)
        }
        if (changed.isEmpty()) return
        workspaceUndo.addFirst(WorkspaceBatchHistory(
            changed.associateWith { before.getValue(it) },
            changed.associateWith { workspaceCurrentBytes.getValue(it) },
        ))
        workspaceRedo.clear()
        fun historyBytes(entry: WorkspaceBatchHistory): Long =
            entry.before.values.sumOf { it.size.toLong() } + entry.after.values.sumOf { it.size.toLong() }
        var retainedBytes = workspaceUndo.sumOf { historyBytes(it) }
        // Keep the newest operation intact even if it exceeds the soft budget.
        while (workspaceUndo.size > 1 && (workspaceUndo.size > 10 || retainedBytes > 64L * 1024 * 1024)) {
            retainedBytes -= historyBytes(workspaceUndo.removeLast())
        }
    }

    private fun workspaceMatches(snapshot: Map<String, ByteArray>): Boolean =
        snapshot.all { (path, bytes) -> workspaceCurrentBytes[path]?.contentEquals(bytes) == true }

    private fun restoreWorkspaceBatch(redo: Boolean): Boolean {
        if (_uiState.value.isLoading) return true
        val from = if (redo) workspaceRedo else workspaceUndo
        val to = if (redo) workspaceUndo else workspaceRedo
        val entry = from.peekFirst() ?: return false
        flushActiveEngineToWorkspace()
        if (!workspaceMatches(if (redo) entry.before else entry.after)) {
            // History no longer matches the files (for example after an unrecorded change).
            // Drop stale entries so the undo and redo buttons reflect real state.
            workspaceUndo.clear()
            workspaceRedo.clear()
            _uiState.update {
                it.copy(
                    canUndo = engine?.canUndo() == true,
                    canRedo = engine?.canRedo() == true,
                    undoLabel = engine?.undoLabel(),
                    redoLabel = engine?.redoLabel(),
                )
            }
            return false
        }
        val target = if (redo) entry.after else entry.before
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val originals = workspaceOriginalBytes.toMap()
                val restored = withContext(Dispatchers.Default) {
                    target.mapValues { (path, bytes) ->
                        val eng = XmlTimecycleEngine(originals[path] ?: bytes)
                        val saved = XmlTimecycleEngine(bytes).snapshotParameters().associateBy { it.id }
                        val edits = eng.snapshotParameters().mapNotNull { param ->
                            val prior = saved[param.id]
                            if (prior != null && prior.currentRaw != param.currentRaw && prior.tokens.size == param.tokens.size)
                                ParamEdit(param.id, param.currentRaw, prior.currentRaw)
                            else null
                        }
                        if (edits.isNotEmpty()) eng.applyEditsAtomic("Pulihkan Batch", edits)
                        eng
                    }
                }
                for ((path, eng) in restored) {
                    workspaceCurrentBytes[path] = target.getValue(path)
                    workspaceModCounts[path] = eng.modifiedCount()
                    if (path == workspaceActivePathRef) engine = eng
                }
                from.removeFirst()
                to.addFirst(entry)
                _uiState.update { it.copy(workspaceFiles = buildWorkspaceFileItems()) }
                syncStateFromEngine(status = "${if (redo) "Redo" else "Undo"} batch: ${target.size} file")
                persistSessionAsync()
            } catch (err: kotlinx.coroutines.CancellationException) {
                throw err
            } catch (err: Exception) {
                _uiState.update { it.copy(errorMessage = err.message ?: "Pemulihan batch gagal.") }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
        return true
    }

    private val workspaceKinds = LinkedHashMap<String, TargetFileCatalog.TargetKind?>()
    private val workspaceModCounts = LinkedHashMap<String, Int>()
    private val workspaceSelected = LinkedHashSet<String>()
    private var workspaceActivePathRef: String? = null
    private var workspaceArchiveNameRef: String? = null

    private val _uiState = MutableStateFlow(TimecycleUiState(isLoading = true))
    val uiState: StateFlow<TimecycleUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) { sessionStorage.loadSession() }
            if (restored != null) {
                val success = loadBytesInternal(
                    bytes = restored.originalBytes,
                    filename = restored.filename,
                    isTemplate = restored.isTemplate,
                    templateId = if (restored.isTemplate) {
                        TimecycleTemplates.all.find { it.filename == restored.filename }?.id ?: ""
                    } else "",
                    sourceNote = if (restored.isTemplate) {
                        TimecycleTemplates.all.find { it.filename == restored.filename }?.sourceNote.orEmpty()
                    } else "File Sesi Terakhir",
                    initialSlot = restored.activeSlot,
                )
                if (success) {
                    applySessionOverridesIfChanged(restored.currentBytes)
                    return@launch
                }
            }
            loadTemplate(TimecycleTemplates.defaultTemplate)
        }
    }

    private suspend fun applySessionOverridesIfChanged(savedCurrentBytes: ByteArray) {
        val currentEngine = engine ?: return
        val restoredDiff = withContext(Dispatchers.Default) {
            runCatching {
                val savedEngine = XmlTimecycleEngine(savedCurrentBytes)
                val savedMap = savedEngine.snapshotParameters().associateBy { it.id }
                currentEngine.snapshotParameters().mapNotNull { orig ->
                    val saved = savedMap[orig.id]
                    if (saved != null && saved.currentRaw != orig.currentRaw &&
                        saved.tokens.size == orig.tokens.size
                    ) {
                        ParamEdit(orig.id, orig.currentRaw, saved.currentRaw)
                    } else null
                }
            }.getOrNull().orEmpty()
        }
        if (restoredDiff.isNotEmpty()) {
            currentEngine.applyEditsAtomic("Pulihkan Sesi", restoredDiff)
            syncStateFromEngine(status = "Sesi sebelumnya dipulihkan (${restoredDiff.size} perubahan)")
        }
    }

    fun selectTab(tab: StudioTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun togglePreviewExpanded() {
        _uiState.update { it.copy(isPreviewExpanded = !it.isPreviewExpanded) }
    }

    fun toggleCompareOriginal() {
        _uiState.update { it.copy(compareOriginal = !it.compareOriginal) }
    }

    fun setCompareMode(mode: CompareMode) {
        _uiState.update { it.copy(compareMode = mode, compareOriginal = true) }
    }

    fun toggleColorUnitMode() {
        _uiState.update { it.copy(useByteRgbMode = !it.useByteRgbMode) }
    }

    fun toggleAutoSave() {
        val next = !_uiState.value.autoSaveEnabled
        _uiState.update {
            it.copy(
                autoSaveEnabled = next,
                autoSaveStatus = if (next) AutoSaveStatus.IDLE else AutoSaveStatus.DISABLED,
                statusMessage = if (next) "Auto-Save diaktifkan" else "Auto-Save dimatikan",
            )
        }
        if (next && _uiState.value.modifiedCount > 0 && sourceUri != null) {
            scheduleAutoSave()
        }
    }

    fun setOnlyModified(enabled: Boolean) {
        _uiState.update { it.copy(onlyModified = enabled) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    private fun previewGroup(): String? {
        val state = _uiState.value
        return state.selectedGroup.takeUnless { it == TimecycleUiState.ALL_GROUPS }
            ?: state.groupNames.firstOrNull { it.endsWith("region: URBAN", ignoreCase = true) }
            ?: state.groupNames.firstOrNull { it != TimecycleUiState.ALL_GROUPS }
    }

    fun selectGroup(group: String) {
        if (group !in _uiState.value.groupNames) return
        if (engine?.isModifierFile == true && group == TimecycleUiState.ALL_GROUPS) {
            _uiState.update { it.copy(errorMessage = "Pilih satu modifier untuk menjaga performa editor.") }
            return
        }
        _uiState.update { it.copy(selectedGroup = group, selectedParamIds = emptySet(), editingColorGroup = null, editingParameter = null) }
        syncStateFromEngine()
    }

    fun selectCategory(category: ParameterCategory) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun setPreviewHour(hour: Float) {
        val h = ((hour % 24f) + 24f) % 24f
        val slot = GtaTimeSlots.nearestSlotIndex(h)
        val e = engine
        val live = e?.takeUnless { it.isModifierFile }?.samplePreviewScene(h, useOriginal = false, group = previewGroup())
        val orig = e?.takeUnless { it.isModifierFile }?.samplePreviewScene(h, useOriginal = true, group = previewGroup())
        _uiState.update {
            it.copy(
                previewHour = h,
                activeSlotIndex = slot,
                previewScene = live,
                originalPreviewScene = orig,
            )
        }
    }

    fun selectSlot(slotIndex: Int) {
        val clamped = slotIndex.coerceIn(0, GtaTimeSlots.HOURS.lastIndex)
        val hour = GtaTimeSlots.HOURS[clamped].toFloat()
        val e = engine
        _uiState.update {
            it.copy(
                activeSlotIndex = clamped,
                previewHour = hour,
                previewScene = e?.takeUnless { it.isModifierFile }?.samplePreviewScene(hour, useOriginal = false, group = previewGroup()),
                originalPreviewScene = e?.takeUnless { it.isModifierFile }?.samplePreviewScene(hour, useOriginal = true, group = previewGroup()),
            )
        }
    }

    fun togglePlayCycle() {
        if (engine?.isModifierFile == true) {
            cycleJob?.cancel()
            _uiState.update { it.copy(isPlayingCycle = false) }
            return
        }
        val currentlyPlaying = _uiState.value.isPlayingCycle
        if (currentlyPlaying) {
            cycleJob?.cancel()
            cycleJob = null
            _uiState.update { it.copy(isPlayingCycle = false) }
        } else {
            _uiState.update { it.copy(isPlayingCycle = true) }
            cycleJob = viewModelScope.launch {
                while (isActive) {
                    val nextHour = (_uiState.value.previewHour + 0.08f) % 24f
                    setPreviewHour(nextHour)
                    delay(32L)
                }
            }
        }
    }

    fun loadTemplate(template: TimecycleTemplate) {
        val current = _uiState.value
        // CRITICAL: Never overwrite an imported user XML / ZIP file with a synthetic template!
        if (!current.isTemplate) {
            applyPresetGrade(template.id)
            return
        }
        viewModelScope.launch {
            autoSaveJob?.cancel()
            sourceUri = null
            hasBackedUpCurrentUri = false
            clearWorkspaceState()
            loadBytesInternal(
                bytes = template.xmlContent.toByteArray(Charsets.UTF_8),
                filename = template.filename,
                isTemplate = true,
                templateId = template.id,
                sourceNote = template.sourceNote,
                initialSlot = _uiState.value.activeSlotIndex,
            )
            _uiState.update {
                it.copy(
                    hasWritableSourceUri = false,
                    autoSaveStatus = AutoSaveStatus.IDLE,
                    hasAutoBackup = false,
                    activePresetGradeId = null,
                )
            }
            persistSession()
        }
    }

    /**
     * Non-destructively grade the currently imported XML file in-place using real GTA V tags.
     * Preserves comments, attributes, regions, modifiers, untouched tags, and formatting.
     */
    private fun presetRegion(): String? = _uiState.value.selectedGroup.substringAfterLast(" / ").takeIf { it.startsWith("region: ", ignoreCase = true) }

    fun applyPresetGrade(profileId: String) {
        val e = engine ?: return
        val profile = PresetGradingEngine.byId(profileId) ?: return
        viewModelScope.launch {
            val count = withContext(Dispatchers.Default) {
                val edits = PresetGradingEngine.computeEditsForEngine(e, profile, presetRegion())
                if (edits.isNotEmpty()) {
                    e.applyEditsAtomic("Grade: ${profile.title}", edits)
                }
                edits.size
            }
            _uiState.update {
                it.copy(
                    activePresetGradeId = profile.id,
                    activeSourceNote = if (count > 0) {
                        "${profile.sourceNote} • $count param diedit non-destruktif (file asli tetap utuh)"
                    } else {
                        "Tidak ada tag cocok untuk ${profile.title} pada file ini"
                    },
                )
            }
            syncStateFromEngine(
                status = if (count > 0) "Preset ${profile.title} diterapkan ke XML impor ($count param)"
                else "Preset ${profile.title}: tidak ada parameter cocok",
            )
            flushActiveEngineToWorkspace()
            persistSessionAsync()
            scheduleAutoSave()
        }
    }

    fun applyPresetToSelectedWorkspaceFiles(profileId: String) {
        val profile = PresetGradingEngine.byId(profileId) ?: return
        if (workspaceOriginalBytes.isEmpty()) {
            applyPresetGrade(profileId)
            return
        }
        val targets = workspaceSelected.toSet()
        if (targets.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Pilih minimal 1 file XML pada daftar Target 21 File.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            flushActiveEngineToWorkspace()
            val before = workspaceCurrentBytes.toMap()
            val result = withContext(Dispatchers.Default) {
                GlobalBatch.applyPreset(
                    currentFiles = workspaceCurrentBytes,
                    originalFiles = workspaceOriginalBytes,
                    names = targets,
                    profile = profile,
                    includeWeather = true,
                    includeModifiers = true,
                    region = presetRegion(),
                )
            }
            workspaceCurrentBytes.clear()
            workspaceCurrentBytes.putAll(result.files)
            recordWorkspaceBatch(before, result.files.keys)
            for (path in targets) {
                val orig = workspaceOriginalBytes[path]
                val cur = workspaceCurrentBytes[path]
                if (orig != null && cur != null) {
                    workspaceModCounts[path] = if (orig.contentEquals(cur)) 0 else {
                        runCatching { XmlTimecycleEngine(cur) }.getOrNull()?.let {
                            if (path == workspaceActivePathRef) result.changedValues else 1
                        } ?: 1
                    }
                }
            }
            // Refresh active file engine with its updated bytes while keeping originalBytes as diff baseline
            val activePath = workspaceActivePathRef
            if (activePath != null && activePath in targets) {
                val orig = workspaceOriginalBytes[activePath]
                val cur = workspaceCurrentBytes[activePath]
                if (orig != null && cur != null) {
                    val freshEngine = withContext(Dispatchers.Default) {
                        runCatching {
                            val eng = XmlTimecycleEngine(orig)
                            val saved = XmlTimecycleEngine(cur).snapshotParameters().associateBy { it.id }
                            val edits = eng.snapshotParameters().mapNotNull { p ->
                                val c = saved[p.id]
                                if (c != null && c.currentRaw != p.currentRaw) ParamEdit(p.id, p.currentRaw, c.currentRaw) else null
                            }
                            if (edits.isNotEmpty()) eng.applyEditsAtomic("Restore workspace", edits)
                            eng
                        }.getOrNull()
                    }
                    if (freshEngine != null) {
                        engine = freshEngine
                        workspaceModCounts[activePath] = freshEngine.modifiedCount()
                    }
                }
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    activePresetGradeId = profile.id,
                    workspaceFiles = buildWorkspaceFileItems(),
                )
            }
            syncStateFromEngine(
                status = "Preset ${profile.title} diterapkan ke ${result.changedFiles} file (${result.changedValues} param)",
            )
            persistSessionAsync()
        }
    }

    private var modifierImportDecision: kotlinx.coroutines.CompletableDeferred<Boolean>? = null

    fun resolveModifierImport(accepted: Boolean) {
        modifierImportDecision?.complete(accepted)
    }

    private suspend fun confirmModifierImport(): Boolean {
        val decision = kotlinx.coroutines.CompletableDeferred<Boolean>()
        modifierImportDecision = decision
        _uiState.update { it.copy(showModifierImportWarning = true) }
        return try {
            decision.await()
        } finally {
            modifierImportDecision = null
            _uiState.update { it.copy(showModifierImportWarning = false) }
        }
    }

    fun openDocumentFromUri(uri: Uri) = openDocumentsFromUris(listOf(uri))

    fun openDocumentsFromUris(uris: List<Uri>) {
        if (uris.isEmpty() || _uiState.value.isLoading) return
        viewModelScope.launch {
            autoSaveJob?.cancel()
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val loadedList = withContext(Dispatchers.IO) {
                runCatching {
                    val cr = getApplication<Application>().contentResolver
                    require(uris.size <= 1000) { "Too many import files (max 1000)." }
                    var totalBytes = 0L
                    val names = HashSet<String>()
                    uris.map { uri ->
                        runCatching {
                            cr.takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                            )
                        }
                        val name = cr.query(uri, null, null, null, null)?.use { c ->
                            if (c.moveToFirst()) {
                                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                if (idx >= 0) c.getString(idx) else null
                            } else null
                        } ?: "timecycle.xml"
                        require(names.add(name.lowercase(java.util.Locale.ROOT))) { "Duplicate import filename: $name" }
                        require(!name.endsWith(".rpf", ignoreCase = true)) { "RPF7 tidak didukung. Ekstrak XML terlebih dahulu atau impor ZIP." }
                        val bytes = cr.openInputStream(uri)?.use { input ->
                            val out = ByteArrayOutputStream()
                            val buf = ByteArray(16384)
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                require(totalBytes + out.size() + n <= MAX_FILE_BYTES) {
                                    "Ukuran file melebihi batas 96 MB."
                                }
                                out.write(buf, 0, n)
                            }
                            out.toByteArray()
                        } ?: error("Tidak dapat membaca file '$name' dari penyimpanan.")
                        totalBytes += bytes.size
                        Triple(uri, name, bytes)
                    }
                }
            }

            loadedList.onSuccess { items ->
                val first = items.first()
                if (items.any { looksLikeRpf7(it.third) }) {
                    _uiState.update { it.copy(isLoading = false, errorMessage = "RPF7 tidak didukung. Ekstrak XML terlebih dahulu.") }
                    return@onSuccess
                }
                // Single ZIP archive -> extract all XMLs into multi-file workspace
                if (items.size == 1 && (first.second.endsWith(".zip", ignoreCase = true) || looksLikeZip(first.third))) {
                    openZipIntoWorkspace(first.second, first.third)
                    return@onSuccess
                }
                // Multiple files (or single XML file)
                val xmlItems = items.filter { !it.second.endsWith(".rpf", true) }
                if (xmlItems.isEmpty()) {
                    _uiState.update { it.copy(isLoading = false, errorMessage = "Tidak ada file XML valid yang dipilih.") }
                    return@onSuccess
                }
                if (xmlItems.size == 1) {
                    val (uri, name, bytes) = xmlItems.first()
                    val modifier = withContext(Dispatchers.Default) {
                        GlobalBatch.detectKind(bytes) == TargetFileCatalog.TargetKind.MODIFIER ||
                            TargetFileCatalog.classifyByName(name) == TargetFileCatalog.TargetKind.MODIFIER
                    }
                    if (modifier && !confirmModifierImport()) {
                        _uiState.update { it.copy(isLoading = false) }
                        return@onSuccess
                    }
                    sourceUri = uri
                    hasBackedUpCurrentUri = false
                    clearWorkspaceState()
                    val ok = loadBytesInternal(
                        bytes = bytes,
                        filename = name,
                        isTemplate = false,
                        templateId = "",
                        sourceNote = "File XML Asli • Auto-Save langsung • Edit preset non-destruktif",
                        initialSlot = 8,
                    )
                    if (ok) {
                        _uiState.update {
                            it.copy(
                                hasWritableSourceUri = true,
                                autoSaveStatus = if (it.autoSaveEnabled) AutoSaveStatus.IDLE else AutoSaveStatus.DISABLED,
                                hasAutoBackup = false,
                                activePresetGradeId = null,
                            )
                        }
                        persistSession()
                    }
                } else {
                    // Multi-select XML and/or ZIP import into workspace (e.g. 21 target files!)
                    val merged = withContext(Dispatchers.IO) {
                        runCatching {
                            val entryMap = LinkedHashMap<String, ByteArray>()
                            var firstZipName: String? = null
                            for ((_, name, bytes) in xmlItems) {
                                if (name.endsWith(".zip", true) || looksLikeZip(bytes)) {
                                    if (firstZipName == null) firstZipName = name
                                    val entries = GlobalBatch.read(bytes.inputStream())
                                    for ((path, data) in entries) {
                                        require(!entryMap.containsKey(path)) { "Duplicate import filename: $path" }
                                        entryMap[path] = data
                                    }
                                } else {
                                    require(!entryMap.containsKey(name)) { "Duplicate import filename: $name" }
                                    entryMap[name] = bytes
                                }
                            }
                            entryMap to firstZipName
                        }
                    }
                    merged.onFailure { err ->
                        _uiState.update {
                            it.copy(isLoading = false, errorMessage = err.message ?: "Gagal membaca file impor.")
                        }
                        return@onSuccess
                    }
                    val (entryMap, archiveName) = merged.getOrThrow()
                    loadEntriesIntoWorkspace(archiveName = archiveName, rawEntries = entryMap)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Gagal membuka file.",
                    )
                }
            }
        }
    }

    private suspend fun openZipIntoWorkspace(archiveName: String, zipBytes: ByteArray) {
        val readRes = withContext(Dispatchers.IO) {
            runCatching { GlobalBatch.read(zipBytes.inputStream()) }
        }
        readRes.onSuccess { entries ->
            loadEntriesIntoWorkspace(archiveName = archiveName, rawEntries = entries)
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = err.message ?: "Gagal membaca arsip ZIP '$archiveName'.",
                )
            }
        }
    }

    private suspend fun loadEntriesIntoWorkspace(archiveName: String?, rawEntries: Map<String, ByteArray>) {

        val xmlPaths = TargetFileCatalog.sortPaths(rawEntries.keys.filter { it.endsWith(".xml", true) })
        if (xmlPaths.isEmpty()) {
            _uiState.update { it.copy(isLoading = false, errorMessage = "Tidak ada file XML ditemukan.") }
            return
        }
        val detectedKinds = withContext(Dispatchers.Default) {
            xmlPaths.associateWith { path ->
                val b = rawEntries[path] ?: return@associateWith null
                GlobalBatch.detectKind(b) ?: TargetFileCatalog.classifyByName(path)
            }
        }
        if (detectedKinds.values.any { it == TargetFileCatalog.TargetKind.MODIFIER } && !confirmModifierImport()) {
            _uiState.update { it.copy(isLoading = false) }
            return
        }
        sourceUri = null
        hasBackedUpCurrentUri = false
        clearWorkspaceState()
        workspaceArchiveNameRef = archiveName

        // Keep non-XML entries too so ZIP round-trip never drops anything
        for ((k, v) in rawEntries) {
            workspaceOriginalBytes[k] = v
            workspaceCurrentBytes[k] = v
            if (k.endsWith(".xml", true)) {
                workspaceKinds[k] = detectedKinds[k]
                workspaceModCounts[k] = 0
                workspaceSelected.add(k)
            }
        }

        // Prefer w_extrasunny.xml or w_clear.xml or first weather file for immediate visual preview
        val initialPath = xmlPaths.firstOrNull { TargetFileCatalog.canonicalName(it) == "w_extrasunny.xml" }
            ?: xmlPaths.firstOrNull { TargetFileCatalog.canonicalName(it) == "w_clear.xml" }
            ?: xmlPaths.firstOrNull { workspaceKinds[it] == TargetFileCatalog.TargetKind.WEATHER }
            ?: xmlPaths.first()

        val coverage = TargetFileCatalog.computeCoverage(xmlPaths)
        val ok = loadBytesInternal(
            bytes = workspaceCurrentBytes[initialPath]!!,
            filename = TargetFileCatalog.baseName(initialPath),
            isTemplate = false,
            templateId = "",
            sourceNote = if (archiveName != null) "ZIP: $archiveName (${coverage.totalMatched}/21 target)"
            else "Multi-XML (${coverage.totalMatched}/21 target)",
            initialSlot = 8,
        )
        // Never bind the active path to an engine that failed to load. Otherwise the old
        // engine could flush its bytes into the new workspace file on the next edit.
        workspaceActivePathRef = if (ok) initialPath else null
        if (!ok) engine = null
        _uiState.update {
            it.copy(
                hasWritableSourceUri = false,
                autoSaveStatus = AutoSaveStatus.IDLE,
                hasAutoBackup = false,
                activePresetGradeId = null,
                workspaceFiles = buildWorkspaceFileItems(),
                workspaceActivePath = if (ok) initialPath else null,
                workspaceArchiveName = archiveName,
                workspaceWeatherMatched = coverage.weatherMatched,
                workspaceModifierMatched = coverage.modifierMatched,
                workspaceMissingTargets = coverage.missingFiles,
                parameters = if (ok) it.parameters else emptyList(),
                colorGroups = if (ok) it.colorGroups else emptyList(),
                previewScene = if (ok) it.previewScene else null,
                originalPreviewScene = if (ok) it.originalPreviewScene else null,
                statusMessage = if (ok) {
                    "Dimuat ${xmlPaths.size} XML (${coverage.weatherMatched}/17 Weather • ${coverage.modifierMatched}/4 Modifier)"
                } else it.statusMessage,
            )
        }
        if (ok) persistSessionAsync()
    }

    fun switchWorkspaceFile(path: String) {
        if (_uiState.value.isLoading || path == workspaceActivePathRef || path !in workspaceCurrentBytes) return
        viewModelScope.launch {
            flushActiveEngineToWorkspace()
            val origBytes = workspaceOriginalBytes[path] ?: workspaceCurrentBytes[path]!!
            val curBytes = workspaceCurrentBytes[path]!!
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val engRes = withContext(Dispatchers.Default) {
                runCatching {
                    val eng = XmlTimecycleEngine(origBytes)
                    if (!origBytes.contentEquals(curBytes)) {
                        val curEng = XmlTimecycleEngine(curBytes)
                        val curMap = curEng.snapshotParameters().associateBy { it.id }
                        val edits = eng.snapshotParameters().mapNotNull { orig ->
                            val saved = curMap[orig.id]
                            if (saved != null && saved.currentRaw != orig.currentRaw && saved.tokens.size == orig.tokens.size) {
                                ParamEdit(orig.id, orig.currentRaw, saved.currentRaw)
                            } else null
                        }
                        if (edits.isNotEmpty()) eng.applyEditsAtomic("Pulihkan Edit File", edits)
                    }
                    eng
                }
            }
            engRes.onSuccess { loaded ->
                workspaceActivePathRef = path
                engine = loaded
                if (loaded.isModifierFile) {
                    cycleJob?.cancel()
                    cycleJob = null
                    _uiState.update { it.copy(isPlayingCycle = false) }
                }
                workspaceModCounts[path] = loaded.modifiedCount()
                val slot = _uiState.value.activeSlotIndex.coerceIn(0, GtaTimeSlots.HOURS.lastIndex)
                val hour = GtaTimeSlots.HOURS[slot].toFloat()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        filename = TargetFileCatalog.baseName(path),
                        isTemplate = false,
                        rootTagName = loaded.rootTagName,
                        groupNames = if (loaded.isModifierFile) loaded.groupNames else listOf(TimecycleUiState.ALL_GROUPS) + loaded.groupNames,
                        selectedGroup = loaded.groupNames.firstOrNull { it.endsWith("region: URBAN", ignoreCase = true) }
                            ?: (if (loaded.isModifierFile) loaded.groupNames.firstOrNull() else null)
                            ?: TimecycleUiState.ALL_GROUPS,
                        selectedCategory = ParameterCategory.ALL,
                        selectedParamIds = emptySet(),
                        searchQuery = "",
                        onlyModified = false,
                        compareOriginal = false,
                        activeSlotIndex = slot,
                        previewHour = hour,
                        workspaceActivePath = path,
                        workspaceFiles = buildWorkspaceFileItems(),
                    )
                }
                syncStateFromEngine(status = "Aktif: ${TargetFileCatalog.baseName(path)}")
                persistSessionAsync()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Gagal membuka '${TargetFileCatalog.baseName(path)}'.",
                    )
                }
            }
        }
    }

    fun setBatchWorkspaceTargets(paths: Set<String>) {
        if (_uiState.value.isLoading) return
        workspaceSelected.clear()
        workspaceSelected.addAll(paths.filter { it in workspaceCurrentBytes && it.endsWith(".xml", true) })
        _uiState.update { it.copy(workspaceFiles = buildWorkspaceFileItems()) }
    }

    fun toggleWorkspaceFileSelected(path: String) {
        if (_uiState.value.isLoading || path !in workspaceCurrentBytes || !path.endsWith(".xml", true)) return
        if (path in workspaceSelected) workspaceSelected.remove(path) else workspaceSelected.add(path)
        _uiState.update { it.copy(workspaceFiles = buildWorkspaceFileItems()) }
    }

    fun applyWorkspaceSelectionFilter(filter: WorkspaceSelectionFilter) {
        if (_uiState.value.isLoading) return
        val xmlKeys = workspaceCurrentBytes.keys.filter { it.endsWith(".xml", true) }
        workspaceSelected.clear()
        when (filter) {
            WorkspaceSelectionFilter.ALL -> workspaceSelected.addAll(xmlKeys)
            WorkspaceSelectionFilter.WEATHER -> workspaceSelected.addAll(xmlKeys.filter { workspaceKinds[it] == TargetFileCatalog.TargetKind.WEATHER })
            WorkspaceSelectionFilter.MODIFIER -> workspaceSelected.addAll(xmlKeys.filter { workspaceKinds[it] == TargetFileCatalog.TargetKind.MODIFIER })
            WorkspaceSelectionFilter.NONE -> Unit
        }
        _uiState.update { it.copy(workspaceFiles = buildWorkspaceFileItems()) }
    }

    fun exportWorkspaceZip() {
        if (workspaceCurrentBytes.isEmpty()) return
        viewModelScope.launch {
            try {
            flushActiveEngineToWorkspace()
            val (bytes, name) = withContext(Dispatchers.Default) {
                val out = ByteArrayOutputStream()
                val files = workspaceCurrentBytes.toMap()
                GlobalBatch.validateUntouched(workspaceOriginalBytes, files, workspaceKinds.keys.filter { it.endsWith(".xml", true) }.toSet())
                for ((path, original) in workspaceOriginalBytes) {
                    val current = files[path] ?: error("File hilang: $path")
                    if (path.endsWith(".xml", true) && path in workspaceKinds) {
                        XmlTimecycleEngine.validateExport(original, current)
                    }
                }
                GlobalBatch.write(files, out)
                val archiveBytes = out.toByteArray()
                GlobalBatch.validateArchive(files, archiveBytes.inputStream())
                val base = workspaceArchiveNameRef?.removeSuffix(".zip") ?: "timecycle_21_target"
                archiveBytes to "${base}_edited.zip"
            }
            _uiState.update {
                it.copy(
                    pendingExportBytes = bytes,
                    pendingExportFilename = name,
                )
            }
            } catch (err: kotlinx.coroutines.CancellationException) {
                throw err
            } catch (err: Exception) {
                _uiState.update { it.copy(pendingExportBytes = null, errorMessage = err.message ?: "Validasi ekspor gagal.") }
            }
        }
    }

    private fun clearWorkspaceState() {
        workspaceUndo.clear()
        workspaceRedo.clear()
        workspaceOriginalBytes.clear()
        workspaceCurrentBytes.clear()
        workspaceKinds.clear()
        workspaceModCounts.clear()
        workspaceSelected.clear()
        workspaceActivePathRef = null
        workspaceArchiveNameRef = null
        _uiState.update {
            it.copy(
                workspaceFiles = emptyList(),
                workspaceActivePath = null,
                workspaceArchiveName = null,
                workspaceWeatherMatched = 0,
                workspaceModifierMatched = 0,
                workspaceMissingTargets = emptyList(),
            )
        }
    }

    private fun flushActiveEngineToWorkspace() {
        val path = workspaceActivePathRef ?: return
        val e = engine ?: return
        if (path !in workspaceCurrentBytes) return
        val bytes = e.exportBytes()
        if (workspaceCurrentBytes[path]?.contentEquals(bytes) != true) workspaceCurrentBytes[path] = bytes
        workspaceModCounts[path] = e.modifiedCount()
        _uiState.update { it.copy(workspaceFiles = buildWorkspaceFileItems()) }
    }

    private fun buildWorkspaceFileItems(): List<WorkspaceFileItem> {
        val xmlPaths = TargetFileCatalog.sortPaths(workspaceCurrentBytes.keys.filter { it.endsWith(".xml", true) })
        return xmlPaths.map { path ->
            WorkspaceFileItem(
                path = path,
                filename = TargetFileCatalog.baseName(path),
                kind = workspaceKinds[path],
                isKnownTarget = TargetFileCatalog.isKnownTarget(path),
                isSelected = path in workspaceSelected,
                isActive = path == workspaceActivePathRef,
                modifiedCount = workspaceModCounts[path] ?: 0,
                sizeBytes = workspaceCurrentBytes[path]?.size ?: 0,
            )
        }
    }



    private suspend fun loadBytesInternal(
        bytes: ByteArray,
        filename: String,
        isTemplate: Boolean,
        templateId: String,
        sourceNote: String,
        initialSlot: Int,
    ): Boolean {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        val result = withContext(Dispatchers.Default) {
            runCatching { XmlTimecycleEngine(bytes) }
        }
        return result.fold(
            onSuccess = { loaded ->
                engine = loaded
                if (loaded.isModifierFile) {
                    cycleJob?.cancel()
                    cycleJob = null
                    _uiState.update { it.copy(isPlayingCycle = false) }
                }
                val slot = initialSlot.coerceIn(0, GtaTimeSlots.HOURS.lastIndex)
                val hour = GtaTimeSlots.HOURS[slot].toFloat()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        filename = filename,
                        isTemplate = isTemplate,
                        activeTemplateId = templateId,
                        activeSourceNote = sourceNote,
                        rootTagName = loaded.rootTagName,
                        groupNames = if (loaded.isModifierFile) loaded.groupNames else listOf(TimecycleUiState.ALL_GROUPS) + loaded.groupNames,
                        selectedGroup = loaded.groupNames.firstOrNull { it.endsWith("region: URBAN", ignoreCase = true) }
                            ?: (if (loaded.isModifierFile) loaded.groupNames.firstOrNull() else null)
                            ?: TimecycleUiState.ALL_GROUPS,
                        selectedCategory = ParameterCategory.ALL,
                        selectedParamIds = emptySet(),
                        searchQuery = "",
                        onlyModified = false,
                        compareOriginal = false,
                        activeSlotIndex = slot,
                        previewHour = hour,
                        statusMessage = if (isTemplate) "Preset dimuat: $filename" else "File dimuat: $filename (${loaded.totalParameterCount()} param)",
                    )
                }
                syncStateFromEngine()
                true
            },
            onFailure = { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "File XML bukan format timecycle GTA V yang didukung.",
                    )
                }
                false
            },
        )
    }

    fun restoreOriginal() {
        val e = engine ?: return
        viewModelScope.launch {
            val bytes = workspaceActivePathRef?.let { workspaceOriginalBytes[it] } ?: e.originalBytes
            val current = _uiState.value
            loadBytesInternal(
                bytes = bytes,
                filename = current.filename,
                isTemplate = current.isTemplate,
                templateId = current.activeTemplateId,
                sourceNote = current.activeSourceNote,
                initialSlot = current.activeSlotIndex,
            )
            _uiState.update { it.copy(activePresetGradeId = null) }
            flushActiveEngineToWorkspace()
            persistSession()
            scheduleAutoSave()
            _uiState.update { it.copy(statusMessage = "Semua nilai dikembalikan ke awal.") }
        }
    }

    fun undo() {
        if (restoreWorkspaceBatch(false)) return
        val cmd = engine?.undo()
        if (cmd == null) {
            syncStateFromEngine()
            return
        }
        syncStateFromEngine(status = "Undo: ${cmd.label}")
        flushActiveEngineToWorkspace()
        persistSessionAsync()
        scheduleAutoSave()
    }

    fun redo() {
        if (restoreWorkspaceBatch(true)) return
        val cmd = engine?.redo()
        if (cmd == null) {
            syncStateFromEngine()
            return
        }
        syncStateFromEngine(status = "Redo: ${cmd.label}")
        flushActiveEngineToWorkspace()
        persistSessionAsync()
        scheduleAutoSave()
    }

    fun openColorPicker(group: RgbColorGroup) {
        _uiState.update { it.copy(editingColorGroup = group) }
    }

    fun openColorPickerByKeyword(keyword: String) {
        val candidates = colorKeywordAliases(keyword)
        val group = previewGroup()
        val scopedColors = _uiState.value.colorGroups.filter { group == null || it.group == group }
        val cg = candidates.firstNotNullOfOrNull { kw ->
            scopedColors.firstOrNull { it.baseName.equals(kw, ignoreCase = true) }
        } ?: candidates.firstNotNullOfOrNull { kw ->
            scopedColors.firstOrNull { it.baseName.contains(kw, ignoreCase = true) }
        }
        if (cg != null) {
            _uiState.update { it.copy(editingColorGroup = cg) }
        } else {
            _uiState.update { it.copy(statusMessage = "Grup warna tidak tersedia di file XML ini.") }
        }
    }

    private fun colorKeywordAliases(keyword: String): List<String> = when (keyword) {
        "sky_horizon_col" -> listOf("sky_horizon_col", "sky_azimuth_transition_col", "sky_azimuth_east_col", "fog_east_col")
        "cloud_edge_col" -> listOf("cloud_edge_col", "sky_cloud_mid_col", "sky_cloud_base_col", "sky_small_cloud_col")
        "water_col" -> listOf("water_col", "water_reflection_col", "postfx_correct_col", "light_dir_col")
        else -> listOf(keyword)
    }

    fun closeColorPicker() {
        _uiState.update { it.copy(editingColorGroup = null) }
    }

    fun applyColorPick(
        colorGroup: RgbColorGroup,
        r: Float,
        g: Float,
        b: Float,
        slotIndices: Set<Int>,
        closeAfter: Boolean = true,
    ) {
        val e = engine ?: return
        val changed = e.editColorGroup(colorGroup, r, g, b, slotIndices)
        if (changed) {
            syncStateFromEngine(
                status = "Warna ${colorGroup.displayLabel} diperbarui (${slotIndices.size} slot)",
            )
            flushActiveEngineToWorkspace()
            persistSessionAsync()
            scheduleAutoSave()
        }
        if (closeAfter) {
            _uiState.update { it.copy(editingColorGroup = null) }
        } else {
            val refreshed = e.snapshotColorGroups(colorGroup.group).find { it.id == colorGroup.id }
            _uiState.update { it.copy(editingColorGroup = refreshed) }
        }
    }

    fun openParameterEditor(param: ParameterItem) {
        _uiState.update { it.copy(editingParameter = param) }
    }

    fun closeParameterEditor() {
        _uiState.update { it.copy(editingParameter = null) }
    }

    fun applyModifierScalar(paramId: String, value: Float, rangeMode: String): String? {
        val e = engine ?: return "Editor belum siap."
        return try {
            require(_uiState.value.parameters.any { it.id == paramId && it.group == _uiState.value.selectedGroup })
            if (e.editModifierScalar(paramId, value, rangeMode)) {
                syncStateFromEngine()
                flushActiveEngineToWorkspace()
                persistSessionAsync()
                scheduleAutoSave()
            }
            null
        } catch (t: Exception) {
            t.message ?: "Invalid modifier value."
        }
    }

    fun applyParameterRaw(paramId: String, newRaw: String): String? {
        val e = engine ?: return "Editor belum siap."
        return try {
            val changed = e.editParameterRaw(paramId, newRaw, "Edit ${e.parameterById(paramId)?.tagName ?: "Param"}")
            if (changed) {
                syncStateFromEngine(status = "Parameter diperbarui")
                flushActiveEngineToWorkspace()
                persistSessionAsync()
                scheduleAutoSave()
            }
            _uiState.update { it.copy(editingParameter = null) }
            null
        } catch (t: Throwable) {
            t.message ?: "Nilai tidak valid."
        }
    }

    fun updateScalarByKeyword(keyword: String, newValue: Float) {
        val e = engine ?: return
        val state = _uiState.value
        val group = previewGroup()
        val scopedParams = state.parameters.filter { group == null || it.group == group }
        val candidates = when (keyword) {
            "postfx_saturation" -> listOf("postfx_saturation", "postfx_desaturation")
            "cloud_density" -> listOf("cloud_density", "sky_cloud_overall_strength", "sky_cloud_density_mult")
            "light_artificial_ext_mult" -> listOf("light_artificial_ext_mult", "light_artificial_ext_down_intensity")
            else -> listOf(keyword)
        }
        val param = candidates.firstNotNullOfOrNull { kw ->
            scopedParams.firstOrNull { it.tagName.equals(kw, ignoreCase = true) }
        } ?: candidates.firstNotNullOfOrNull { kw ->
            scopedParams.firstOrNull { it.tagName.contains(kw, ignoreCase = true) }
        } ?: return

        val slot = state.activeSlotIndex.coerceIn(0, (param.slotCount - 1).coerceAtLeast(0))
        val tokens = param.tokens.toMutableList()
        if (tokens[slot] == ParameterItem.PLACEHOLDER) return
        tokens[slot] = ColorMath.formatLikeToken(newValue.toDouble(), param.initialTokens[slot])
        runCatching {
            val changed = e.editParameterRaw(param.id, tokens.joinToString(" "), "Sesuaikan ${param.tagName}")
            if (changed) {
                syncStateFromEngine()
                flushActiveEngineToWorkspace()
                persistSessionAsync()
                scheduleAutoSave()
            }
        }
    }

    fun toggleParamSelection(paramId: String) {
        _uiState.update { state ->
            val next = if (paramId in state.selectedParamIds) {
                state.selectedParamIds - paramId
            } else {
                state.selectedParamIds + paramId
            }
            state.copy(selectedParamIds = next)
        }
    }

    fun selectAllFiltered() {
        val ids = _uiState.value.filteredParameters.map { it.id }.toSet()
        _uiState.update { it.copy(selectedParamIds = ids) }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedParamIds = emptySet()) }
    }

    fun selectColorGroupParams(colorGroup: RgbColorGroup) {
        val ids = setOf(colorGroup.rParamId, colorGroup.gParamId, colorGroup.bParamId)
        _uiState.update { state ->
            val allSelected = ids.all { it in state.selectedParamIds }
            val next = if (allSelected) state.selectedParamIds - ids else state.selectedParamIds + ids
            state.copy(selectedParamIds = next)
        }
    }

    fun openBatchSheet() {
        _uiState.update { it.copy(isBatchSheetOpen = true) }
    }

    fun closeBatchSheet() {
        _uiState.update { it.copy(isBatchSheetOpen = false) }
    }

    private data class WorkspaceBatchResult(
        val path: String,
        val bytes: ByteArray,
        val modifiedCount: Int,
        val changedCount: Int,
        val activeEngine: XmlTimecycleEngine?,
    )

    fun executeBatchEdit(
        scope: BatchTargetScope,
        slotIndices: Set<Int>,
        opType: BatchOpType,
        numericArg: Double,
        tintRgb: Triple<Float, Float, Float>,
        categories: Set<com.example.core.ParameterCategory> = emptySet(),
    ) {
        val e = engine ?: return
        val state = _uiState.value
        if (state.isLoading) return
        val scopeTargets = when (scope) {
            BatchTargetScope.ALL -> state.parameters.map { it.id }.toSet()
            BatchTargetScope.SELECTED -> state.selectedParamIds
            BatchTargetScope.FILTERED -> state.filteredParameters.map { it.id }.toSet()
            BatchTargetScope.ACTIVE_GROUP -> {
                if (state.selectedGroup == TimecycleUiState.ALL_GROUPS) {
                    state.parameters.map { it.id }.toSet()
                } else {
                    state.parameters.filter { it.group == state.selectedGroup }.map { it.id }.toSet()
                }
            }
        }
        val targets = state.parameters.filter { matchesEditGroup(it.group, state.selectedGroup) && it.id in scopeTargets && (categories.isEmpty() || it.category in categories) }.map { it.id }.toSet()
        if (targets.isEmpty() || slotIndices.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Pilih minimal 1 parameter dan 1 slot waktu.") }
            return
        }
        if (workspaceCurrentBytes.isNotEmpty()) {
            if (state.isLoading) return
            val paths = workspaceSelected.toSet()
            if (paths.isEmpty()) {
                _uiState.update { it.copy(errorMessage = "Pilih minimal 1 file XML di Workspace.") }
                return
            }
            val selectedTags = state.parameters.filter { it.id in targets }.map { it.tagName }.toSet()
            viewModelScope.launch {
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
                try {
                    flushActiveEngineToWorkspace()
                    val originals = workspaceOriginalBytes.toMap()
                    val currents = workspaceCurrentBytes.toMap()
                    val activePath = workspaceActivePathRef
                    val results = withContext(Dispatchers.Default) {
                        paths.mapNotNull { path ->
                            val current = currents[path] ?: return@mapNotNull null
                            val original = originals[path] ?: current
                            val eng = XmlTimecycleEngine(original)
                            if (!original.contentEquals(current)) {
                                val saved = XmlTimecycleEngine(current).snapshotParameters().associateBy { it.id }
                                val edits = eng.snapshotParameters().mapNotNull { param ->
                                    val prior = saved[param.id]
                                    if (prior != null && prior.currentRaw != param.currentRaw && prior.tokens.size == param.tokens.size)
                                        ParamEdit(param.id, param.currentRaw, prior.currentRaw)
                                    else null
                                }
                                if (edits.isNotEmpty()) eng.applyEditsAtomic("Pulihkan Edit File", edits)
                            }
                            val ids = eng.snapshotParameters().filter { param ->
                                if (!matchesEditGroup(param.group, state.selectedGroup)) false
                                else if (categories.isNotEmpty() && param.category !in categories) false
                                else if (scope == BatchTargetScope.ALL) true
                                else if (path == activePath) param.id in targets
                                else param.tagName in selectedTags
                            }.map { it.id }
                            val count = eng.applyBatchOperation(
                                targetIds = ids,
                                slotIndices = slotIndices,
                                opType = opType,
                                numericArg = numericArg,
                                activeSlotIndex = state.activeSlotIndex,
                                tintRgb = tintRgb,
                            )
                            if (count > 0) {
                                WorkspaceBatchResult(path, eng.exportBytes(), eng.modifiedCount(), count,
                                    if (path == activePath) eng else null)
                            } else null
                        }
                    }
                    for (result in results) {
                        workspaceCurrentBytes[result.path] = result.bytes
                        workspaceModCounts[result.path] = result.modifiedCount
                        result.activeEngine?.let { engine = it }
                    }
                    recordWorkspaceBatch(currents, paths)
                    _uiState.update { it.copy(isBatchSheetOpen = false, workspaceFiles = buildWorkspaceFileItems()) }
                    syncStateFromEngine(status = "Batch: ${results.size} file, ${results.sumOf { it.changedCount }} parameter diubah")
                    persistSessionAsync()
                } catch (err: kotlinx.coroutines.CancellationException) {
                    throw err
                } catch (err: Exception) {
                    _uiState.update { it.copy(errorMessage = err.message ?: "Batch workspace gagal.") }
                } finally {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
            return
        }
        viewModelScope.launch {
            val count = withContext(Dispatchers.Default) {
                e.applyBatchOperation(
                    targetIds = targets,
                    slotIndices = slotIndices,
                    opType = opType,
                    numericArg = numericArg,
                    activeSlotIndex = state.activeSlotIndex,
                    tintRgb = tintRgb,
                )
            }
            _uiState.update { it.copy(isBatchSheetOpen = false) }
            syncStateFromEngine(
                status = if (count > 0) "Batch selesai: $count parameter diubah (${slotIndices.size} slot)"
                else "Tidak ada nilai yang berubah.",
            )
            flushActiveEngineToWorkspace()
            persistSessionAsync()
            scheduleAutoSave()
        }
    }

    private fun matchesEditGroup(group: String, selected: String): Boolean {
        if (selected == TimecycleUiState.ALL_GROUPS) return true
        val region = selected.substringAfterLast(" / ").takeIf { it.startsWith("region: ", ignoreCase = true) }
        return if (region != null) group.substringAfterLast(" / ").equals(region, ignoreCase = true)
        else group == selected
    }

    private fun applyMacroToEngine(e: XmlTimecycleEngine, macroId: String, selectedGroup: String): Int {
        val parameters = e.snapshotParameters().filter { matchesEditGroup(it.group, selectedGroup) }
                return when (macroId) {
                    "brighter_day" -> {
                        val ids = parameters.filter {
                            "sun" in it.tagName.lowercase() || "light" in it.tagName.lowercase() ||
                                "sky_zenith" in it.tagName.lowercase()
                        }.map { it.id }
                        e.applyBatchOperation(ids, GtaTimeSlots.DAY_INDICES, BatchOpType.MULTIPLY, 1.15)
                    }
                    "less_fog" -> {
                        val ids = parameters.filter { "fog_density" in it.tagName.lowercase() }.map { it.id }
                        e.applyBatchOperation(ids, GtaTimeSlots.ALL_INDICES, BatchOpType.MULTIPLY, 0.72)
                    }
                    "warm_sunset" -> {
                        val ids = parameters.filter {
                            "sky_" in it.tagName.lowercase() || "cloud_" in it.tagName.lowercase() ||
                                "fog_col" in it.tagName.lowercase()
                        }.map { it.id }
                        e.applyBatchOperation(
                            ids, GtaTimeSlots.SUNSET_INDICES, BatchOpType.RGB_TINT,
                            tintRgb = Triple(1.18f, 0.96f, 0.78f),
                        )
                    }
                    "cool_night" -> {
                        val ids = parameters.filter {
                            "sky_" in it.tagName.lowercase() || "fog_col" in it.tagName.lowercase()
                        }.map { it.id }
                        e.applyBatchOperation(
                            ids, GtaTimeSlots.NIGHT_INDICES, BatchOpType.RGB_TINT,
                            tintRgb = Triple(0.86f, 0.98f, 1.24f),
                        )
                    }
                    "boost_bloom" -> {
                        val ids = parameters.filter {
                            "bloom" in it.tagName.lowercase() || "sun_hdr" in it.tagName.lowercase()
                        }.map { it.id }
                        e.applyBatchOperation(ids, GtaTimeSlots.ALL_INDICES, BatchOpType.MULTIPLY, 1.32)
                    }
                    "reset_all" -> {
                        e.applyBatchOperation(parameters.map { it.id }, GtaTimeSlots.ALL_INDICES, BatchOpType.RESET)
                    }
                    else -> 0
                }
    }

    fun executeBatchMacro(macroId: String) {
        val e = engine ?: return
        val state = _uiState.value
        if (workspaceCurrentBytes.isNotEmpty()) {
            if (state.isLoading) return
            val paths = workspaceSelected.toSet()
            if (paths.isEmpty()) {
                _uiState.update { it.copy(errorMessage = "Pilih minimal 1 file XML di Workspace.") }
                return
            }
            viewModelScope.launch {
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
                try {
                    flushActiveEngineToWorkspace()
                    val originals = workspaceOriginalBytes.toMap()
                    val currents = workspaceCurrentBytes.toMap()
                    val activePath = workspaceActivePathRef
                    val results = withContext(Dispatchers.Default) {
                        paths.mapNotNull { path ->
                            val current = currents[path] ?: return@mapNotNull null
                            val original = originals[path] ?: current
                            val eng = XmlTimecycleEngine(original)
                            if (!original.contentEquals(current)) {
                                val saved = XmlTimecycleEngine(current).snapshotParameters().associateBy { it.id }
                                val edits = eng.snapshotParameters().mapNotNull { param ->
                                    val prior = saved[param.id]
                                    if (prior != null && prior.currentRaw != param.currentRaw && prior.tokens.size == param.tokens.size)
                                        ParamEdit(param.id, param.currentRaw, prior.currentRaw)
                                    else null
                                }
                                if (edits.isNotEmpty()) eng.applyEditsAtomic("Pulihkan Edit File", edits)
                            }
                            val count = applyMacroToEngine(eng, macroId, state.selectedGroup)
                            if (count > 0) {
                                WorkspaceBatchResult(path, eng.exportBytes(), eng.modifiedCount(), count,
                                    if (path == activePath) eng else null)
                            } else null
                        }
                    }
                    for (result in results) {
                        workspaceCurrentBytes[result.path] = result.bytes
                        workspaceModCounts[result.path] = result.modifiedCount
                        result.activeEngine?.let { engine = it }
                    }
                    recordWorkspaceBatch(currents, paths)
                    _uiState.update { it.copy(isBatchSheetOpen = false, workspaceFiles = buildWorkspaceFileItems()) }
                    syncStateFromEngine(status = "Macro: ${results.size} file, ${results.sumOf { it.changedCount }} parameter diubah")
                    persistSessionAsync()
                } catch (err: kotlinx.coroutines.CancellationException) {
                    throw err
                } catch (err: Exception) {
                    _uiState.update { it.copy(errorMessage = err.message ?: "Macro workspace gagal.") }
                } finally {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
            return
        }
        viewModelScope.launch {
            val count = withContext(Dispatchers.Default) {
                applyMacroToEngine(e, macroId, state.selectedGroup)
            }
            _uiState.update { it.copy(isBatchSheetOpen = false) }
            syncStateFromEngine(
                status = if (count > 0) "Macro batch diterapkan ($count parameter diubah)" else "Tidak ada parameter cocok.",
            )
            flushActiveEngineToWorkspace()
            persistSessionAsync()
            scheduleAutoSave()
        }
    }

    fun saveDirectNow() {
        autoSaveJob?.cancel()
        viewModelScope.launch {
            performDirectSaveToSourceUri(showToast = true)
        }
    }

    private fun scheduleAutoSave() {
        val state = _uiState.value
        if (!state.autoSaveEnabled || sourceUri == null) {
            if (!state.autoSaveEnabled) {
                _uiState.update { it.copy(autoSaveStatus = AutoSaveStatus.DISABLED) }
            }
            return
        }
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            _uiState.update { it.copy(autoSaveStatus = AutoSaveStatus.SAVING) }
            delay(650L)
            performDirectSaveToSourceUri(showToast = false)
        }
    }

    private suspend fun performDirectSaveToSourceUri(showToast: Boolean) {
        val uri = sourceUri ?: return
        val e = engine ?: return

        _uiState.update { it.copy(autoSaveStatus = AutoSaveStatus.SAVING) }

        val res = withContext(Dispatchers.IO) {
            runCatching {
                val xmlBytes = e.exportValidatedBytes()
                val cr = getApplication<Application>().contentResolver

                if (!hasBackedUpCurrentUri) {
                    val backupBytes = e.originalBytes
                    val backupName = safeBackupName(_uiState.value.filename)
                    File(backupDir, backupName).writeBytes(backupBytes)
                    hasBackedUpCurrentUri = true
                }

                val outBytes = xmlBytes

                val stream = runCatching { cr.openOutputStream(uri, "rwt") }.getOrNull()
                    ?: cr.openOutputStream(uri, "wt")
                    ?: error("File tidak mengizinkan penulisan langsung (read-only). Gunakan tombol Ekspor.")
                stream.use { it.write(outBytes) }
                outBytes.size
            }
        }

        res.onSuccess { byteSize ->
            val timeLabel = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
                .format(java.util.Date())
            _uiState.update {
                it.copy(
                    autoSaveStatus = AutoSaveStatus.SAVED,
                    lastSavedTimeLabel = timeLabel,
                    hasAutoBackup = hasBackedUpCurrentUri,
                    statusMessage = if (showToast) {
                        "XML disimpan langsung (${byteSize / 1024} KB)"
                    } else it.statusMessage,
                )
            }
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    autoSaveStatus = AutoSaveStatus.ERROR,
                    errorMessage = if (showToast) err.message ?: "Gagal menyimpan langsung." else it.errorMessage,
                )
            }
        }
    }

    fun prepareExport(backupOriginal: Boolean) {
        val e = engine ?: return
        viewModelScope.launch {
            try {
            val (bytes, suggested) = withContext(Dispatchers.Default) {
                when {
                    backupOriginal -> {
                        e.originalBytes to "original_${_uiState.value.filename}"
                    }
                    else -> {
                        e.exportValidatedBytes() to "edited_${_uiState.value.filename}"
                    }
                }
            }
            _uiState.update {
                it.copy(
                    pendingExportBytes = bytes,
                    pendingExportFilename = suggested,
                )
            }
            } catch (err: kotlinx.coroutines.CancellationException) {
                throw err
            } catch (err: Exception) {
                _uiState.update { it.copy(pendingExportBytes = null, errorMessage = err.message ?: "Validasi ekspor gagal.") }
            }
        }
    }

    fun writePendingExport(uri: Uri) {
        val bytes = _uiState.value.pendingExportBytes ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver
                        .openOutputStream(uri, "wt")?.use { out ->
                            out.write(bytes)
                        } ?: error("Tidak dapat membuka file output.")
                }
            }
            res.onSuccess {
                _uiState.update {
                    it.copy(
                        pendingExportBytes = null,
                        statusMessage = "File berhasil diekspor (${bytes.size / 1024} KB)",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        pendingExportBytes = null,
                        errorMessage = err.message ?: "Gagal menyimpan file.",
                    )
                }
            }
        }
    }

    fun clearPendingExport() {
        _uiState.update { it.copy(pendingExportBytes = null) }
    }

    private fun syncStateFromEngine(status: String? = null) {
        val e = engine ?: return
        val hour = _uiState.value.previewHour
        val selected = _uiState.value.selectedGroup
        val scope = selected.takeIf { e.isModifierFile && it != TimecycleUiState.ALL_GROUPS }
        val params = e.snapshotParameters(scope)
        val colors = e.snapshotColorGroups(scope)
        val diffs = e.diffEntries()
        val live = e.takeUnless { it.isModifierFile }?.samplePreviewScene(hour, useOriginal = false, group = previewGroup())
        val orig = e.takeUnless { it.isModifierFile }?.samplePreviewScene(hour, useOriginal = true, group = previewGroup())
        _uiState.update { state ->
            state.copy(
                parameters = params,
                colorGroups = colors,
                previewScene = live,
                originalPreviewScene = orig,
                canUndo = e.canUndo() || workspaceUndo.isNotEmpty(),
                canRedo = e.canRedo() || workspaceRedo.isNotEmpty(),
                undoLabel = e.undoLabel(),
                redoLabel = e.redoLabel(),
                modifiedCount = e.modifiedCount(),
                totalCount = e.totalParameterCount(),
                diffEntries = diffs,
                dataVersion = state.dataVersion + 1,
                statusMessage = status ?: state.statusMessage,
            )
        }
    }

    private fun persistSessionAsync() {
        sessionPersistJob?.cancel()
        sessionPersistJob = viewModelScope.launch(Dispatchers.IO) {
            delay(250L)
            persistSession()
        }
    }

    /**
     * Flush the debounced session snapshot when the activity leaves the foreground.
     * This bypasses the debounce so recent edits are queued for durable storage promptly.
     */
    fun flushSessionNow() {
        sessionPersistJob?.cancel()
        sessionPersistJob = viewModelScope.launch(Dispatchers.IO) {
            persistSession()
        }
    }

    private fun persistSession(): Boolean = synchronized(sessionPersistLock) {
        val e = engine ?: return@synchronized true
        val state = _uiState.value
        val saved = runCatching {
            sessionStorage.saveSession(
                filename = state.filename,
                isTemplate = state.isTemplate,
                activeSlot = state.activeSlotIndex,
                originalBytes = e.originalBytes,
                currentBytes = e.exportBytes(),
            )
        }.getOrDefault(false)

        if (!saved) {
            _uiState.update {
                it.copy(statusMessage = "Gagal menyimpan sesi pemulihan. Periksa ruang penyimpanan perangkat.")
            }
        }
        saved
    }

    override fun onCleared() {
        super.onCleared()
        cycleJob?.cancel()
        autoSaveJob?.cancel()
        sessionPersistJob?.cancel()
    }

    companion object {
        private const val MAX_FILE_BYTES = 96 * 1024 * 1024

        private fun safeBackupName(filename: String): String {
            val base = TargetFileCatalog.baseName(filename)
            val cleaned = base
                .map { ch -> if (ch.isLetterOrDigit() || ch == '.' || ch == '_' || ch == '-') ch else '_' }
                .joinToString("")
                .trim('.')
            val safe = cleaned.ifEmpty { "timecycle.xml" }.take(120)
            return "backup_$safe"
        }

        private fun looksLikeRpf7(bytes: ByteArray): Boolean {
            if (bytes.size < 4) return false
            val bb = java.nio.ByteBuffer.wrap(bytes, 0, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            val magic = bb.getInt(0)
            return magic == 0x52504637 || magic == 0x37465052
        }

        private fun looksLikeZip(bytes: ByteArray): Boolean {
            if (bytes.size < 4) return false
            return bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte() &&
                (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte() || bytes[2] == 0x07.toByte())
        }
    }
}
