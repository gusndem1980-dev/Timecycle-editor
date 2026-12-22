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
import com.example.core.DiffEntry
import com.example.core.GtaTimeSlots
import com.example.core.ParamEdit
import com.example.core.ParameterCategory
import com.example.core.ParameterItem
import com.example.core.PreviewSceneState
import com.example.core.RgbColorGroup
import com.example.core.Rpf7Archive
import com.example.core.SessionStorage
import com.example.core.TimecycleTemplate
import com.example.core.TimecycleTemplates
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
    WORKSPACE("File & CI"),
}

data class TimecycleUiState(
    val isLoading: Boolean = false,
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
    // RPF7 & Auto-Save State
    val isRpfOpen: Boolean = false,
    val rpfArchiveName: String = "",
    val rpfEncryptionLabel: String = "",
    val rpfActiveEntryIndex: Int = -1,
    val rpfActiveEntryPath: String = "",
    val rpfEntries: List<Rpf7Archive.RpfFileItem> = emptyList(),
    val isRpfBrowserOpen: Boolean = false,
    val hasWritableSourceUri: Boolean = false,
    val autoSaveEnabled: Boolean = true,
    val autoSaveStatus: AutoSaveStatus = AutoSaveStatus.IDLE,
    val lastSavedTimeLabel: String? = null,
    val hasAutoBackup: Boolean = false,
    val dataVersion: Int = 0,
) {
    val filteredParameters: List<ParameterItem>
        get() {
            val q = searchQuery.trim()
            return parameters.filter { p ->
                (selectedGroup == ALL_GROUPS || p.group == selectedGroup) &&
                    (selectedCategory == ParameterCategory.ALL || p.category == selectedCategory) &&
                    (!onlyModified || p.isModified) &&
                    (q.isEmpty() || p.tagName.contains(q, ignoreCase = true) || p.group.contains(q, ignoreCase = true))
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
                        cg.group.contains(q, ignoreCase = true))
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
    private var activeRpf: Rpf7Archive? = null
    private var sourceUri: Uri? = null
    private var hasBackedUpCurrentUri = false
    private var cycleJob: Job? = null
    private var autoSaveJob: Job? = null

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

    fun openRpfBrowser() {
        if (activeRpf != null) {
            _uiState.update { it.copy(isRpfBrowserOpen = true) }
        }
    }

    fun closeRpfBrowser() {
        _uiState.update { it.copy(isRpfBrowserOpen = false) }
    }

    fun setOnlyModified(enabled: Boolean) {
        _uiState.update { it.copy(onlyModified = enabled) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectGroup(group: String) {
        _uiState.update { it.copy(selectedGroup = group) }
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
        val live = e?.samplePreviewScene(h, useOriginal = false)
        val orig = e?.samplePreviewScene(h, useOriginal = true)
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
                previewScene = e?.samplePreviewScene(hour, useOriginal = false),
                originalPreviewScene = e?.samplePreviewScene(hour, useOriginal = true),
            )
        }
    }

    fun togglePlayCycle() {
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
        viewModelScope.launch {
            autoSaveJob?.cancel()
            activeRpf = null
            sourceUri = null
            hasBackedUpCurrentUri = false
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
                    isRpfOpen = false,
                    rpfArchiveName = "",
                    rpfEntries = emptyList(),
                    rpfActiveEntryIndex = -1,
                    rpfActiveEntryPath = "",
                    hasWritableSourceUri = false,
                    autoSaveStatus = AutoSaveStatus.IDLE,
                    hasAutoBackup = false,
                )
            }
            persistSession()
        }
    }

    /**
     * Opens either a standalone `.xml` file OR a GTA V `.rpf` (RPF7 OPEN) archive via SAF.
     */
    fun openDocumentFromUri(uri: Uri) {
        viewModelScope.launch {
            autoSaveJob?.cancel()
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val cr = getApplication<Application>().contentResolver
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
                    val bytes = cr.openInputStream(uri)?.use { input ->
                        val out = ByteArrayOutputStream()
                        val buf = ByteArray(16384)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            require(out.size() + n <= MAX_FILE_BYTES) {
                                "Ukuran file melebihi batas 96 MB."
                            }
                            out.write(buf, 0, n)
                        }
                        out.toByteArray()
                    } ?: error("Tidak dapat membaca file dari penyimpanan.")
                    name to bytes
                }
            }
            result.onSuccess { (name, bytes) ->
                val isRpf = name.endsWith(".rpf", ignoreCase = true) || looksLikeRpf7(bytes)
                if (isRpf) {
                    openRpfArchive(uri, name, bytes)
                } else {
                    activeRpf = null
                    sourceUri = uri
                    hasBackedUpCurrentUri = false
                    val ok = loadBytesInternal(
                        bytes = bytes,
                        filename = name,
                        isTemplate = false,
                        templateId = "",
                        sourceNote = "File XML SAF • Auto-Save langsung",
                        initialSlot = 8,
                    )
                    if (ok) {
                        _uiState.update {
                            it.copy(
                                isRpfOpen = false,
                                rpfArchiveName = "",
                                rpfEntries = emptyList(),
                                rpfActiveEntryIndex = -1,
                                rpfActiveEntryPath = "",
                                hasWritableSourceUri = true,
                                autoSaveStatus = if (it.autoSaveEnabled) AutoSaveStatus.IDLE else AutoSaveStatus.DISABLED,
                                hasAutoBackup = false,
                            )
                        }
                        persistSession()
                    }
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

    private suspend fun openRpfArchive(uri: Uri, archiveName: String, bytes: ByteArray) {
        val parsed = withContext(Dispatchers.Default) {
            runCatching { Rpf7Archive.parse(bytes) }
        }
        parsed.onSuccess { rpf ->
            if (!rpf.isEditable) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Arsip '$archiveName' menggunakan enkripsi ${rpf.encryptionLabel}.\n\n" +
                            "Untuk keamanan dan legalitas, Timecycle Lab hanya mengedit langsung arsip RPF7 terbuka (OPEN/NONE). " +
                            "Silakan simpan ulang sebagai OPEN lewat OpenIV atau CodeWalker terlebih dahulu.",
                    )
                }
                return
            }
            activeRpf = rpf
            sourceUri = uri
            hasBackedUpCurrentUri = false
            val xmlCandidates = rpf.fileEntries.filter { it.isXmlLike && !it.isEncrypted }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isRpfOpen = true,
                    rpfArchiveName = archiveName,
                    rpfEncryptionLabel = rpf.encryptionLabel,
                    rpfEntries = rpf.fileEntries,
                    hasWritableSourceUri = true,
                    isRpfBrowserOpen = true,
                    autoSaveStatus = if (it.autoSaveEnabled) AutoSaveStatus.IDLE else AutoSaveStatus.DISABLED,
                    statusMessage = "RPF7 dibuka: $archiveName (${xmlCandidates.size} XML tersedia)",
                )
            }
            // Automatically preview the first editable timecycle XML if found
            val firstTimecycle = xmlCandidates.firstOrNull {
                "timecycle" in it.name.lowercase() || it.name.lowercase().startsWith("w_")
            } ?: xmlCandidates.firstOrNull()
            if (firstTimecycle != null) {
                selectRpfEntry(firstTimecycle, closeSheet = false)
            }
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = err.message ?: "Gagal membaca arsip RPF7.",
                )
            }
        }
    }

    fun selectRpfEntry(entry: Rpf7Archive.RpfFileItem, closeSheet: Boolean = true) {
        val rpf = activeRpf ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val extracted = withContext(Dispatchers.Default) {
                runCatching { rpf.readFileBytes(entry.entryIndex) }
            }
            extracted.onSuccess { xmlBytes ->
                val ok = loadBytesInternal(
                    bytes = xmlBytes,
                    filename = entry.name,
                    isTemplate = false,
                    templateId = "",
                    sourceNote = "RPF: ${_uiState.value.rpfArchiveName} • ${entry.path}",
                    initialSlot = 8,
                )
                if (ok) {
                    _uiState.update {
                        it.copy(
                            rpfActiveEntryIndex = entry.entryIndex,
                            rpfActiveEntryPath = entry.path,
                            isRpfBrowserOpen = if (closeSheet) false else it.isRpfBrowserOpen,
                            statusMessage = "Mengedit di dalam RPF: ${entry.name}",
                        )
                    }
                    persistSession()
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Gagal mengekstrak '${entry.name}' dari RPF.",
                    )
                }
            }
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
                        groupNames = listOf(TimecycleUiState.ALL_GROUPS) + loaded.groupNames,
                        selectedGroup = TimecycleUiState.ALL_GROUPS,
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
            val bytes = e.originalBytes
            val current = _uiState.value
            loadBytesInternal(
                bytes = bytes,
                filename = current.filename,
                isTemplate = current.isTemplate,
                templateId = current.activeTemplateId,
                sourceNote = current.activeSourceNote,
                initialSlot = current.activeSlotIndex,
            )
            persistSession()
            scheduleAutoSave()
            _uiState.update { it.copy(statusMessage = "Semua nilai dikembalikan ke awal.") }
        }
    }

    fun undo() {
        val cmd = engine?.undo() ?: return
        syncStateFromEngine(status = "Undo: ${cmd.label}")
        persistSessionAsync()
        scheduleAutoSave()
    }

    fun redo() {
        val cmd = engine?.redo() ?: return
        syncStateFromEngine(status = "Redo: ${cmd.label}")
        persistSessionAsync()
        scheduleAutoSave()
    }

    fun openColorPicker(group: RgbColorGroup) {
        _uiState.update { it.copy(editingColorGroup = group) }
    }

    fun openColorPickerByKeyword(keyword: String) {
        val cg = _uiState.value.colorGroups.firstOrNull {
            it.baseName.equals(keyword, ignoreCase = true)
        } ?: _uiState.value.colorGroups.firstOrNull {
            it.baseName.contains(keyword, ignoreCase = true)
        }
        if (cg != null) {
            _uiState.update { it.copy(editingColorGroup = cg) }
        }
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
            persistSessionAsync()
            scheduleAutoSave()
        }
        if (closeAfter) {
            _uiState.update { it.copy(editingColorGroup = null) }
        } else {
            val refreshed = e.snapshotColorGroups().find { it.id == colorGroup.id }
            _uiState.update { it.copy(editingColorGroup = refreshed) }
        }
    }

    fun openParameterEditor(param: ParameterItem) {
        _uiState.update { it.copy(editingParameter = param) }
    }

    fun closeParameterEditor() {
        _uiState.update { it.copy(editingParameter = null) }
    }

    fun applyParameterRaw(paramId: String, newRaw: String): String? {
        val e = engine ?: return "Editor belum siap."
        return try {
            val changed = e.editParameterRaw(paramId, newRaw, "Edit ${e.parameterById(paramId)?.tagName ?: "Param"}")
            if (changed) {
                syncStateFromEngine(status = "Parameter diperbarui")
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
        val param = state.parameters.firstOrNull {
            it.tagName.equals(keyword, ignoreCase = true)
        } ?: state.parameters.firstOrNull {
            it.tagName.contains(keyword, ignoreCase = true)
        } ?: return

        val slot = state.activeSlotIndex.coerceIn(0, (param.slotCount - 1).coerceAtLeast(0))
        val tokens = param.tokens.toMutableList()
        if (tokens[slot] == ParameterItem.PLACEHOLDER) return
        tokens[slot] = ColorMath.formatLikeToken(newValue.toDouble(), param.initialTokens[slot])
        runCatching {
            val changed = e.editParameterRaw(param.id, tokens.joinToString(" "), "Sesuaikan ${param.tagName}")
            if (changed) {
                syncStateFromEngine()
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

    fun executeBatchEdit(
        scope: BatchTargetScope,
        slotIndices: Set<Int>,
        opType: BatchOpType,
        numericArg: Double,
        tintRgb: Triple<Float, Float, Float>,
    ) {
        val e = engine ?: return
        val state = _uiState.value
        val targets = when (scope) {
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
        if (targets.isEmpty() || slotIndices.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Pilih minimal 1 parameter dan 1 slot waktu.") }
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
            persistSessionAsync()
            scheduleAutoSave()
        }
    }

    /**
     * One-tap studio batch macros for common GTA V look-dev adjustments.
     */
    fun executeBatchMacro(macroId: String) {
        val e = engine ?: return
        val state = _uiState.value
        viewModelScope.launch {
            val count = withContext(Dispatchers.Default) {
                when (macroId) {
                    "brighter_day" -> {
                        val ids = state.parameters.filter {
                            "sun" in it.tagName.lowercase() || "light" in it.tagName.lowercase() ||
                                "sky_zenith" in it.tagName.lowercase()
                        }.map { it.id }
                        e.applyBatchOperation(ids, GtaTimeSlots.DAY_INDICES, BatchOpType.MULTIPLY, 1.15)
                    }
                    "less_fog" -> {
                        val ids = state.parameters.filter { "fog_density" in it.tagName.lowercase() }.map { it.id }
                        e.applyBatchOperation(ids, GtaTimeSlots.ALL_INDICES, BatchOpType.MULTIPLY, 0.72)
                    }
                    "warm_sunset" -> {
                        val ids = state.parameters.filter {
                            "sky_" in it.tagName.lowercase() || "cloud_" in it.tagName.lowercase() ||
                                "fog_col" in it.tagName.lowercase()
                        }.map { it.id }
                        e.applyBatchOperation(
                            ids, GtaTimeSlots.SUNSET_INDICES, BatchOpType.RGB_TINT,
                            tintRgb = Triple(1.18f, 0.96f, 0.78f),
                        )
                    }
                    "cool_night" -> {
                        val ids = state.parameters.filter {
                            "sky_" in it.tagName.lowercase() || "fog_col" in it.tagName.lowercase()
                        }.map { it.id }
                        e.applyBatchOperation(
                            ids, GtaTimeSlots.NIGHT_INDICES, BatchOpType.RGB_TINT,
                            tintRgb = Triple(0.86f, 0.98f, 1.24f),
                        )
                    }
                    "boost_bloom" -> {
                        val ids = state.parameters.filter {
                            "bloom" in it.tagName.lowercase() || "sun_hdr" in it.tagName.lowercase()
                        }.map { it.id }
                        e.applyBatchOperation(ids, GtaTimeSlots.ALL_INDICES, BatchOpType.MULTIPLY, 1.32)
                    }
                    "reset_all" -> {
                        e.applyBatchOperation(state.parameters.map { it.id }, GtaTimeSlots.ALL_INDICES, BatchOpType.RESET)
                    }
                    else -> 0
                }
            }
            _uiState.update { it.copy(isBatchSheetOpen = false) }
            syncStateFromEngine(
                status = if (count > 0) "Macro batch diterapkan ($count parameter diubah)" else "Tidak ada parameter cocok.",
            )
            persistSessionAsync()
            scheduleAutoSave()
        }
    }

    /**
     * Manually saves right now directly to the original SAF XML/RPF URI.
     */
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
        val rpf = activeRpf
        val entryIdx = _uiState.value.rpfActiveEntryIndex

        _uiState.update { it.copy(autoSaveStatus = AutoSaveStatus.SAVING) }

        val res = withContext(Dispatchers.IO) {
            runCatching {
                val xmlBytes = e.exportBytes()
                val cr = getApplication<Application>().contentResolver

                // Safety backup of original untouched source bytes on first overwrite
                if (!hasBackedUpCurrentUri) {
                    val backupBytes = rpf?.sourceBytes ?: e.originalBytes
                    val backupName = if (rpf != null) "backup_${_uiState.value.rpfArchiveName}" else "backup_${_uiState.value.filename}"
                    File(backupDir, backupName).writeBytes(backupBytes)
                    hasBackedUpCurrentUri = true
                }

                val outBytes: ByteArray
                if (rpf != null && entryIdx >= 0) {
                    val rebuilt = rpf.replaceFileAndRebuild(entryIdx, xmlBytes)
                    activeRpf = Rpf7Archive.parse(rebuilt)
                    outBytes = rebuilt
                } else {
                    outBytes = xmlBytes
                }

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
                    rpfEntries = activeRpf?.fileEntries ?: it.rpfEntries,
                    statusMessage = if (showToast) {
                        if (rpf != null) "RPF disimpan langsung (${byteSize / 1024} KB)"
                        else "XML disimpan langsung (${byteSize / 1024} KB)"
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

    /**
     * Prepares export bytes:
     * - `exportRpf = true`: exports rebuilt full `.rpf` archive via CreateDocument
     * - `backupOriginal = true`: exports untouched original `.rpf` or `.xml`
     * - otherwise: exports edited `.xml`
     */
    fun prepareExport(backupOriginal: Boolean, exportRpf: Boolean = false) {
        val e = engine ?: return
        val rpf = activeRpf
        val entryIdx = _uiState.value.rpfActiveEntryIndex
        viewModelScope.launch {
            val (bytes, suggested) = withContext(Dispatchers.Default) {
                when {
                    exportRpf && rpf != null && entryIdx >= 0 -> {
                        val rebuilt = rpf.replaceFileAndRebuild(entryIdx, e.exportBytes())
                        rebuilt to "edited_${_uiState.value.rpfArchiveName}"
                    }
                    backupOriginal && rpf != null -> {
                        rpf.sourceBytes to "original_${_uiState.value.rpfArchiveName}"
                    }
                    backupOriginal -> {
                        e.originalBytes to "original_${_uiState.value.filename}"
                    }
                    else -> {
                        e.exportBytes() to "edited_${_uiState.value.filename}"
                    }
                }
            }
            _uiState.update {
                it.copy(
                    pendingExportBytes = bytes,
                    pendingExportFilename = suggested,
                )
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
        val params = e.snapshotParameters()
        val colors = e.snapshotColorGroups()
        val diffs = e.diffEntries()
        val live = e.samplePreviewScene(hour, useOriginal = false)
        val orig = e.samplePreviewScene(hour, useOriginal = true)
        _uiState.update { state ->
            state.copy(
                parameters = params,
                colorGroups = colors,
                previewScene = live,
                originalPreviewScene = orig,
                canUndo = e.canUndo(),
                canRedo = e.canRedo(),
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
        viewModelScope.launch(Dispatchers.IO) { persistSession() }
    }

    private fun persistSession() {
        val e = engine ?: return
        val state = _uiState.value
        runCatching {
            sessionStorage.saveSession(
                filename = state.filename,
                isTemplate = state.isTemplate,
                activeSlot = state.activeSlotIndex,
                originalBytes = e.originalBytes,
                currentBytes = e.exportBytes(),
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        cycleJob?.cancel()
        autoSaveJob?.cancel()
    }

    companion object {
        private const val MAX_FILE_BYTES = 96 * 1024 * 1024

        private fun looksLikeRpf7(bytes: ByteArray): Boolean {
            if (bytes.size < 4) return false
            val bb = java.nio.ByteBuffer.wrap(bytes, 0, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            val magic = bb.getInt(0)
            return magic == Rpf7Archive.MAGIC_RPF7_STD || magic == Rpf7Archive.MAGIC_RPF7_ALT
        }
    }
}
