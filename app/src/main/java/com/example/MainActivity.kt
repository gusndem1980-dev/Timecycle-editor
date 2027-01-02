package com.example

import android.os.Bundle
import android.content.Context
import android.content.res.Configuration
import java.util.Locale
import androidx.compose.ui.platform.LocalContext
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import kotlinx.coroutines.flow.collect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AutoSaveStatus
import com.example.core.TimecycleTemplates
import com.example.ui.StudioTab
import com.example.ui.TimecycleUiState
import com.example.ui.TimecycleViewModel
import com.example.ui.components.BatchEditSheet
import com.example.ui.components.GtaPreviewCanvas
import com.example.ui.components.ParameterEditSheet
import com.example.ui.components.RgbColorPickerSheet
import com.example.ui.components.TimeSlotScrubber
import com.example.ui.screens.ColorsScreen
import com.example.ui.screens.ParametersScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.theme.AmbientAmberGlow
import com.example.ui.theme.AmbientCyanGlow
import com.example.ui.theme.CoralAlert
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

class MainActivity : ComponentActivity() {

    private val viewModel: TimecycleViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        val language = newBase.getSharedPreferences("ui_settings", Context.MODE_PRIVATE).getString("language", "") ?: ""
        val config = Configuration(newBase.resources.configuration)
        if (language.isNotEmpty()) config.setLocale(Locale.forLanguageTag(language))
        super.attachBaseContext(if (language.isEmpty()) newBase else newBase.createConfigurationContext(config))
    }

    override fun onStop() {
        viewModel.flushSessionNow()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(SlateSurface.toArgb()),
        )
        setContent {
            TimecycleLabTheme {
                TimecycleLabApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun TimecycleLabApp(viewModel: TimecycleViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    if (state.showModifierImportWarning) {
        val english = androidx.compose.ui.platform.LocalContext.current.resources.configuration.locales[0].language == "en"
        AlertDialog(
            onDismissRequest = { viewModel.resolveModifierImport(false) },
            title = { Text(if (english) "Advanced Users Only" else "Khusus Pengguna Berpengalaman") },
            text = { Text(if (english)
                "This import contains timecycle modifiers. Incorrect edits may cause white or black screens, broken lighting, FPS drops or mission visual issues. Keep an original backup before continuing."
            else
                "Impor ini mengandung timecycle modifier. Kesalahan edit dapat menyebabkan layar putih atau hitam, pencahayaan rusak, FPS drop atau gangguan visual misi. Simpan backup original sebelum melanjutkan.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { viewModel.resolveModifierImport(true) }) {
                    Text(if (english) "I Understand, Continue" else "Saya Paham, Lanjutkan")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { viewModel.resolveModifierImport(false) }) {
                    Text(if (english) "Cancel" else "Batal")
                }
            },
        )
    }

    val snackbarHostState = remember { SnackbarHostState() }
    var showRestoreConfirm by remember { mutableStateOf(false) }

    val openMultiDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.openDocumentsFromUris(uris)
    }

    val openZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.openDocumentFromUri(uri)
    }

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        if (uri != null) viewModel.writePendingExport(uri) else viewModel.clearPendingExport()
    }

    LaunchedEffect(state.pendingExportBytes) {
        if (state.pendingExportBytes != null) {
            createDocLauncher.launch(state.pendingExportFilename)
        }
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatus()
    }

    BackHandler(enabled = state.isPreviewExpanded) { viewModel.togglePreviewExpanded() }
    BackHandler(enabled = !state.isPreviewExpanded && state.selectedTab != StudioTab.STUDIO) {
        viewModel.selectTab(StudioTab.STUDIO)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .drawBehind {
                // Subtle cinematic ambient studio glows (amber top-left, cyan mid-right)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AmbientAmberGlow, Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.06f),
                        radius = size.width * 0.72f,
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.12f, size.height * 0.06f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AmbientCyanGlow, Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.34f),
                        radius = size.width * 0.65f,
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.92f, size.height * 0.34f),
                )
            },
    ) {
        val isExpandedWidth = maxWidth >= 720.dp

        if (isExpandedWidth) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                NavigationRail(
                    containerColor = SlateSurface.copy(alpha = 0.92f),
                    header = {
                        IconButton(onClick = { viewModel.openBatchSheet() }) {
                            Icon(Icons.Filled.Layers, contentDescription = stringResource(R.string.cd_batch_edit), tint = PacificCyan)
                        }
                        IconButton(onClick = { viewModel.undo() }, enabled = state.canUndo) {
                            Icon(
                                Icons.AutoMirrored.Filled.Undo,
                                contentDescription = stringResource(R.string.cd_undo),
                                tint = if (state.canUndo) SunsetAmber else TextSecondary.copy(alpha = 0.35f),
                            )
                        }
                        IconButton(onClick = { viewModel.redo() }, enabled = state.canRedo) {
                            Icon(
                                Icons.AutoMirrored.Filled.Redo,
                                contentDescription = stringResource(R.string.cd_redo),
                                tint = if (state.canRedo) SunsetAmber else TextSecondary.copy(alpha = 0.35f),
                            )
                        }
                    },
                ) {
                    Spacer(Modifier.height(12.dp))
                    StudioTab.entries.forEach { tab ->
                        val selected = state.selectedTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(tab) },
                            icon = { TabIcon(tab, selected) },
                            label = { Text(localizedTabLabel(tab), style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = ObsidianBg,
                                selectedTextColor = SunsetAmber,
                                indicatorColor = SunsetAmber,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                            ),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    StudioTopBar(
                        state = state,
                        onOpenBatch = { viewModel.openBatchSheet() },
                        onUndo = { viewModel.undo() },
                        onRedo = { viewModel.redo() },
                        statusBarPadding = false,
                    )
                    val showSelectors = state.selectedTab != StudioTab.WORKSPACE
                    if (showSelectors && state.rootTagName == "timecycle_modifier_data") {
                        ModifierSelector(state, viewModel::selectGroup)
                    }
                    if (showSelectors && state.groupNames.count { it.contains("region: ", ignoreCase = true) } > 1) {
                        RegionSelector(state = state, onSelect = viewModel::selectGroup)
                    }
                    AnimatedTabContent(
                        state = state,
                        viewModel = viewModel,
                        onOpenMultiXml = { openMultiDocLauncher.launch(arrayOf("text/xml", "application/xml", "*/*")) },
                        onOpenZip = {
                            openZipLauncher.launch(
                                arrayOf(
                                    "application/zip",
                                    "application/x-zip-compressed",
                                    "application/x-zip",
                                    "application/octet-stream",
                                    "*/*",
                                ),
                            )
                        },
                        onRequestRestore = { showRestoreConfirm = true },
                        modifier = Modifier.weight(1f),
                    )
                }

                Column(
                    modifier = Modifier
                        .width(400.dp)
                        .fillMaxHeight()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (state.rootTagName == "timecycle_modifier_data") {
                        ModifierSelector(state, viewModel::selectGroup)
                    }
                    state.previewScene?.let { scene ->
                        GtaPreviewCanvas(
                            scene = scene,
                            originalScene = state.originalPreviewScene,
                            compareOriginal = state.compareOriginal,
                            compareMode = state.compareMode,
                            modifiedCount = state.modifiedCount,
                            isExpanded = state.isPreviewExpanded,
                            activeLabel = activeSceneBadge(state),
                            height = 290.dp,
                            onHourScrub = viewModel::setPreviewHour,
                            onToggleCompare = viewModel::toggleCompareOriginal,
                            onSelectCompareMode = viewModel::setCompareMode,
                            onToggleExpand = viewModel::togglePreviewExpanded,
                        )
                    }
                    if (state.rootTagName != "timecycle_modifier_data") TimeSlotScrubber(
                        activeSlotIndex = state.activeSlotIndex,
                        isPlaying = state.isPlayingCycle,
                        onSelectSlot = viewModel::selectSlot,
                        onTogglePlay = viewModel::togglePlayCycle,
                    )
                }
            }
        } else {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    StudioTopBar(
                        state = state,
                        onOpenBatch = { viewModel.openBatchSheet() },
                        onUndo = { viewModel.undo() },
                        onRedo = { viewModel.redo() },
                    )
                },
                bottomBar = {
                    NavigationBar(
                        containerColor = SlateSurface.copy(alpha = 0.96f),
                        tonalElevation = 4.dp,
                    ) {
                        StudioTab.entries.forEach { tab ->
                            val selected = state.selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { TabIcon(tab, selected) },
                                label = {
                                    Text(
                                        text = localizedTabLabel(tab),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ObsidianBg,
                                    selectedTextColor = SunsetAmber,
                                    indicatorColor = SunsetAmber,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    val showPreview = state.selectedTab != StudioTab.WORKSPACE
                    if (showPreview && state.rootTagName == "timecycle_modifier_data") {
                        ModifierSelector(state, viewModel::selectGroup)
                    }
                    if (showPreview && state.groupNames.count { it.contains("region: ", ignoreCase = true) } > 1) {
                        RegionSelector(state = state, onSelect = viewModel::selectGroup)
                    }
                    if (showPreview && state.previewScene != null) {
                        val previewHeight = when {
                            state.isPreviewExpanded -> 310.dp
                            state.selectedTab == StudioTab.STUDIO -> 212.dp
                            else -> 136.dp
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = 6.dp, bottom = 6.dp)
                                .animateContentSize(animationSpec = spring(dampingRatio = 0.82f)),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            GtaPreviewCanvas(
                                scene = state.previewScene!!,
                                originalScene = state.originalPreviewScene,
                                compareOriginal = state.compareOriginal,
                                compareMode = state.compareMode,
                                modifiedCount = state.modifiedCount,
                                isExpanded = state.isPreviewExpanded,
                                activeLabel = activeSceneBadge(state),
                                height = previewHeight,
                                onHourScrub = viewModel::setPreviewHour,
                                onToggleCompare = viewModel::toggleCompareOriginal,
                                onSelectCompareMode = viewModel::setCompareMode,
                                onToggleExpand = viewModel::togglePreviewExpanded,
                            )
                            TimeSlotScrubber(
                                activeSlotIndex = state.activeSlotIndex,
                                isPlaying = state.isPlayingCycle,
                                onSelectSlot = viewModel::selectSlot,
                                onTogglePlay = viewModel::togglePlayCycle,
                            )
                        }
                    }

                    AnimatedTabContent(
                        state = state,
                        viewModel = viewModel,
                        onOpenMultiXml = { openMultiDocLauncher.launch(arrayOf("text/xml", "application/xml", "*/*")) },
                        onOpenZip = {
                            openZipLauncher.launch(
                                arrayOf(
                                    "application/zip",
                                    "application/x-zip-compressed",
                                    "application/x-zip",
                                    "application/octet-stream",
                                    "*/*",
                                ),
                            )
                        },
                        onRequestRestore = { showRestoreConfirm = true },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = GunmetalCard,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, HairlineBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(color = SunsetAmber)
                        Text(stringResource(R.string.ui_local_0), style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                }
            }
        }
    }

    state.editingColorGroup?.let { cg ->
        RgbColorPickerSheet(
            colorGroup = cg,
            activeSlotIndex = state.activeSlotIndex,
            useByteRgbMode = state.useByteRgbMode,
            onToggleUnitMode = viewModel::toggleColorUnitMode,
            onApply = { r, g, b, slots -> viewModel.applyColorPick(cg, r, g, b, slots) },
            onDismiss = viewModel::closeColorPicker,
        )
    }

    state.editingParameter?.let { param ->
        ParameterEditSheet(
            parameter = param,
            activeSlotIndex = state.activeSlotIndex,
            onApply = { newRaw -> viewModel.applyParameterRaw(param.id, newRaw) },
            onDismiss = viewModel::closeParameterEditor,
        )
    }

    if (state.isBatchSheetOpen) {
        BatchEditSheet(
            totalCount = state.totalCount,
            selectedCount = state.selectedParamIds.size,
            filteredCount = state.filteredParameters.size,
            activeGroupLabel = state.selectedGroup,
            activeSlotIndex = state.activeSlotIndex,
            onExecute = { scope, slots, op, num, tint, categories -> viewModel.executeBatchEdit(scope, slots, op, num, tint, categories) },
            parameters = state.parameters,
            selectedParamIds = state.selectedParamIds,
            filteredParamIds = state.filteredParameters.map { it.id }.toSet(),
            workspaceMode = state.workspaceFiles.isNotEmpty(),
            fileTargets = state.workspaceFiles.map {
                com.example.ui.components.BatchFileTarget(it.path, it.filename, it.kind?.name.orEmpty(), it.isActive, it.isSelected)
            },
            onFileTargetsChanged = viewModel::setBatchWorkspaceTargets,
            workspaceFileNames = state.workspaceFiles.filter { it.isSelected }.map { it.filename },
            onExecuteMacro = { macroId -> viewModel.executeBatchMacro(macroId) },
            onDismiss = viewModel::closeBatchSheet,
        )
    }


    state.errorMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = viewModel::clearError,
            containerColor = GunmetalCard,
            title = { Text(stringResource(R.string.ui_local_1), color = TextPrimary) },
            text = { Text(msg, color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = viewModel::clearError) { Text("OK", color = SunsetAmber) }
            },
        )
    }

    if (showRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
            containerColor = GunmetalCard,
            title = { Text(stringResource(R.string.ui_local_2), color = TextPrimary) },
            text = {
                Text(
                    "Semua perubahan (${state.modifiedCount} parameter) akan dikembalikan ke isi file semula.",
                    color = TextSecondary,
                )
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirm = false }) { Text(stringResource(R.string.ui_local_3), color = TextSecondary) }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRestoreConfirm = false
                        viewModel.restoreOriginal()
                    },
                ) {
                    Text(stringResource(R.string.ui_local_4), color = SunsetAmber)
                }
            },
        )
    }
}

@Composable
private fun StudioTopBar(
    state: TimecycleUiState,
    onOpenBatch: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    statusBarPadding: Boolean = true,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (statusBarPadding) Modifier.statusBarsPadding() else Modifier)
            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Timecycle Lab",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            LanguageSelector()
            IconButton(onClick = onOpenBatch, modifier = Modifier.size(48.dp).testTag("topbar_batch_button")) {
                Icon(Icons.Filled.Layers, contentDescription = stringResource(R.string.cd_batch_edit), tint = PacificCyan)
            }
            IconButton(onClick = onUndo, enabled = state.canUndo, modifier = Modifier.size(48.dp).testTag("topbar_undo_button")) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = stringResource(R.string.cd_undo),
                    tint = if (state.canUndo) SunsetAmber else TextSecondary.copy(alpha = 0.35f))
            }
            IconButton(onClick = onRedo, enabled = state.canRedo, modifier = Modifier.size(48.dp).testTag("topbar_redo_button")) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = stringResource(R.string.cd_redo),
                    tint = if (state.canRedo) SunsetAmber else TextSecondary.copy(alpha = 0.35f))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "${state.filename} • ${state.totalCount} param",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (state.modifiedCount > 0) {
                Surface(color = SunsetAmber.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = "${state.modifiedCount} EDIT",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = SunsetAmber,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            if (state.hasWritableSourceUri) {
                val dotColor = when (state.autoSaveStatus) {
                    AutoSaveStatus.SAVED -> EmeraldLive
                    AutoSaveStatus.SAVING -> SunsetAmber
                    AutoSaveStatus.ERROR -> CoralAlert
                    else -> TextSecondary
                }
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
            }
        }
    }
}

@Composable
private fun AnimatedTabContent(
    state: TimecycleUiState,
    viewModel: TimecycleViewModel,
    onOpenMultiXml: () -> Unit,
    onOpenZip: () -> Unit,
    onRequestRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = state.selectedTab,
        transitionSpec = {
            val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
            (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 18 * dir })
                .togetherWith(
                    fadeOut(tween(150)) +
                        slideOutHorizontally(tween(180)) { -it / 22 * dir },
                )
        },
        modifier = modifier,
        label = "studio_tab_transition",
    ) { tab ->
        when (tab) {
            StudioTab.STUDIO -> if (state.rootTagName == "timecycle_modifier_data") {
                ModifierStudioPanel(state, viewModel, Modifier.fillMaxSize())
            } else StudioScreen(
                state = state,
                onSelectTemplate = viewModel::loadTemplate,
                onApplyPresetToWorkspace = viewModel::applyPresetToSelectedWorkspaceFiles,
                onOpenColorKeyword = viewModel::openColorPickerByKeyword,
                onUpdateScalar = viewModel::updateScalarByKeyword,
                onOpenBatchEdit = viewModel::openBatchSheet,
                onLaunchCompare = viewModel::setCompareMode,
                modifier = Modifier.fillMaxSize(),
            )
            StudioTab.COLORS -> ColorsScreen(
                state = state,
                onSelectCategory = viewModel::selectCategory,
                onOpenColorPicker = viewModel::openColorPicker,
                onToggleSelectColorGroup = viewModel::selectColorGroupParams,
                onToggleUnitMode = viewModel::toggleColorUnitMode,
                onOpenBatchEdit = viewModel::openBatchSheet,
                modifier = Modifier.fillMaxSize(),
            )
            StudioTab.PARAMETERS -> ParametersScreen(
                state = state,
                onSearchChange = viewModel::setSearchQuery,
                onSelectCategory = viewModel::selectCategory,
                onToggleOnlyModified = { viewModel.setOnlyModified(!state.onlyModified) },
                onToggleSelectParam = viewModel::toggleParamSelection,
                onSelectAllFiltered = viewModel::selectAllFiltered,
                onClearSelection = viewModel::clearSelection,
                onEditParameter = viewModel::openParameterEditor,
                onOpenBatchSheet = viewModel::openBatchSheet,
                modifier = Modifier.fillMaxSize(),
            )
            StudioTab.WORKSPACE -> WorkspaceScreen(
                state = state,
                onOpenMultiXml = onOpenMultiXml,
                onOpenZip = onOpenZip,
                onSaveDirectNow = viewModel::saveDirectNow,
                onExportXml = { viewModel.prepareExport(backupOriginal = false) },
                onExportWorkspaceZip = viewModel::exportWorkspaceZip,
                onSwitchWorkspaceFile = viewModel::switchWorkspaceFile,
                onToggleWorkspaceFileSelected = viewModel::toggleWorkspaceFileSelected,
                onApplyWorkspaceSelectionFilter = viewModel::applyWorkspaceSelectionFilter,
                onBackupOriginal = { viewModel.prepareExport(backupOriginal = true) },
                onRestoreOriginal = onRequestRestore,
                onToggleAutoSave = viewModel::toggleAutoSave,
                onToggleUnitMode = viewModel::toggleColorUnitMode,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun localizedTabLabel(tab: StudioTab): String {
    val english = LocalContext.current.resources.configuration.locales[0].language == "en"
    return when (tab) {
        StudioTab.COLORS -> if (english) "Colors" else "Warna"
        StudioTab.PARAMETERS -> if (english) "Parameters" else "Parameter"
        else -> tab.label
    }
}

@Composable
private fun TabIcon(tab: StudioTab, selected: Boolean) {
    val icon = when (tab) {
        StudioTab.STUDIO -> if (selected) Icons.Filled.Palette else Icons.Outlined.Palette
        StudioTab.COLORS -> if (selected) Icons.Filled.ColorLens else Icons.Outlined.ColorLens
        StudioTab.PARAMETERS -> if (selected) Icons.Filled.List else Icons.Outlined.List
        StudioTab.WORKSPACE -> if (selected) Icons.Filled.FolderOpen else Icons.Outlined.FolderOpen
    }
    Icon(imageVector = icon, contentDescription = localizedTabLabel(tab), modifier = Modifier.size(22.dp))
}

private fun activeSceneBadge(state: TimecycleUiState): String {
    return if (state.isTemplate) {
        TimecycleTemplates.all.find { it.id == state.activeTemplateId }?.title ?: "PRESET"
    } else {
        state.filename.substringBeforeLast('.').take(12).uppercase()
    }
}

@Composable
private fun RegionSelector(state: TimecycleUiState, onSelect: (String) -> Unit) {
    val regions = state.groupNames.filter { it.contains("region: ", ignoreCase = true) }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Region", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        for (group in regions + TimecycleUiState.ALL_GROUPS) {
            val label = if (group == TimecycleUiState.ALL_GROUPS) "ALL" else group.substringAfterLast("region: ")
            FilterChip(
                selected = state.selectedGroup == group,
                onClick = { onSelect(group) },
                label = { Text(label) },
                modifier = Modifier.testTag("region_" + label.lowercase()),
            )
        }
    }
    val english = LocalContext.current.resources.configuration.locales[0].language == "en"
    val description = when {
        state.selectedGroup == TimecycleUiState.ALL_GROUPS ->
            if (english) "All regions • Preview: URBAN when available" else "Semua region • Preview: URBAN jika tersedia"
        state.selectedGroup.endsWith("region: GLOBAL", ignoreCase = true) ->
            if (english) "Paleto Bay, Blaine County & surrounding countryside" else "Paleto Bay, Blaine County dan pedesaan sekitarnya"
        state.selectedGroup.endsWith("region: URBAN", ignoreCase = true) ->
            if (english) "Los Santos & surrounding urban areas" else "Los Santos dan perkotaan sekitarnya"
        else -> state.selectedGroup.substringAfterLast("region: ")
    }
    Text(
        description,
        style = MaterialTheme.typography.labelSmall,
        color = TextSecondary,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("region_description"),
    )
}

@Composable
private fun LanguageSelector() {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("ui_settings", Context.MODE_PRIVATE)
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) {
        Text((prefs.getString("language", "") ?: "").uppercase().ifEmpty { "AUTO" })
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Language / Bahasa") },
            text = {
                Column {
                    for ((code, label) in listOf("" to "System Default", "en" to "English", "id" to "Bahasa Indonesia")) {
                        TextButton(onClick = {
                            prefs.edit().putString("language", code).apply()
                            open = false
                            (context as? android.app.Activity)?.recreate()
                        }) { Text(label) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("OK") } },
        )
    }
}


@Composable
private fun ModifierSelector(state: TimecycleUiState, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val groups = remember(state.groupNames, query) {
        state.groupNames.filter { it.substringAfterLast("modifier: ").contains(query.trim(), ignoreCase = true) }
    }
    TextButton(onClick = { query = ""; open = true }, modifier = Modifier.fillMaxWidth()) {
        Text("Modifier: " + state.selectedGroup.substringAfterLast("modifier: ") +
            " (" + state.parameters.size + ")", maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Modifier (" + groups.size + "/" + state.groupNames.size + ")") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = query, onValueChange = { query = it },
                    label = { Text(if (LocalContext.current.resources.configuration.locales[0].language != "en") "Cari modifier" else "Search modifier") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(groups, key = { it }) { group ->
                        TextButton(onClick = { onSelect(group); open = false }, modifier = Modifier.fillMaxWidth()) {
                            Text((if (group == state.selectedGroup) "✓ " else "") + group.substringAfterLast("modifier: "))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text("OK") } }
    )
}


@Composable
private fun ModifierStudioPanel(state: TimecycleUiState, viewModel: TimecycleViewModel, modifier: Modifier) {
    val english = LocalContext.current.resources.configuration.locales[0].language == "en"
    fun localizedHeading(heading: String): String = if (english) heading else when (heading) {
        "Blur & Depth of Field" -> "Blur & Kedalaman Fokus"
        "Fog & Haze" -> "Kabut & Haze"
        "Post Processing" -> "Pascaproses"
        "Lighting & Ambient" -> "Pencahayaan & Ambient"
        "Advanced Parameters" -> "Parameter Lanjutan"
        "Fog & Blur Quick Controls" -> "Kontrol Cepat Kabut & Blur"
        "Depth of Field Controls" -> "Kontrol Kedalaman Fokus"
        "Lighting & Ambient Controls" -> "Kontrol Pencahayaan & Ambient"
        "PostFX Controls" -> "Kontrol PostFX"
        else -> heading
    }

    var rangeMode by remember { mutableStateOf("Safe") }
    var previewDraft by remember(state.selectedGroup, state.parameters) { mutableStateOf<Pair<String, String>?>(null) }
    var renderedDraft by remember(state.selectedGroup, state.parameters) { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(state.selectedGroup, state.parameters) {
        androidx.compose.runtime.snapshotFlow { previewDraft }.collect { pending ->
            renderedDraft = pending
            if (pending != null) kotlinx.coroutines.delay(33L)
        }
    }
    val parameterIndices = remember(state.parameters) {
        state.parameters.mapIndexed { index, parameter -> parameter.id to index }.toMap()
    }
    val previewParameters = remember(state.parameters, renderedDraft) {
        val pending = renderedDraft
        val index = pending?.let { parameterIndices[it.first] }
        if (pending == null || index == null) state.parameters else {
            val p = state.parameters[index]
            if (p.tokens.isEmpty() || p.tokens[0] == pending.second) state.parameters else {
                val tokens = p.tokens.toMutableList().apply { this[0] = pending.second }
                state.parameters.toMutableList().apply {
                    this[index] = p.copy(currentRaw = tokens.joinToString(" "), tokens = tokens)
                }
            }
        }
    }
    val sections = remember(state.parameters) {
        state.parameters.groupBy { p ->
            val tag = p.tagName.lowercase()
            when {
                "blur" in tag || "dof" in tag -> "Blur & Depth of Field"
                "fog" in tag || "haze" in tag -> "Fog & Haze"
                "postfx" in tag || "bloom" in tag || "exposure" in tag -> "Post Processing"
                "light" in tag || "ambient" in tag -> "Lighting & Ambient"
                else -> "Advanced Parameters"
            }
        }
    }
    val quickSections = remember(state.parameters) {
        val quickTags = setOf("fog_density", "fog_start", "fog_falloff", "fog_alpha", "fog_base_height", "fog_haze_density", "screen_blur_intensity", "environmental_blur_size", "postfx_motionblurlength")
        val dofTags = setOf("dof_blur_far", "dof_blur_mid", "dof_far", "dof_enable_hq", "dof_hq_farplane_in", "dof_hq_farplane_out", "dof_hq_nearplane_in", "dof_hq_nearplane_out", "dof_hq_shallowdof", "dof_hq_smallblur")
        val lightingTags = state.parameters.map { it.tagName.lowercase() }.filter { tag ->
            (tag.startsWith("light_") || tag.startsWith("ambient_")) &&
                (tag.endsWith("_mult") || tag.endsWith("_intensity") || tag.endsWith("_strength"))
        }.toSet()
        val postFxTags = setOf("postfx_correct_contrast", "postfx_contrast", "postfx_saturation", "postfx_desaturation", "postfx_exposure", "postfx_intensity_bloom")
        listOf("Fog & Blur Quick Controls" to quickTags, "Depth of Field Controls" to dofTags, "Lighting & Ambient Controls" to lightingTags, "PostFX Controls" to postFxTags).map { (heading, tags) ->
            heading to state.parameters.filter { it.tagName.lowercase() in tags && it.tokens.firstOrNull()?.toFloatOrNull()?.isFinite() == true }
        }
    }
    Column(modifier = modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    com.example.ui.components.ModifierPreviewPanel(previewParameters)
    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Text("Modifier Studio", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            Text(state.selectedGroup.substringAfterLast("modifier: "), color = TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Safe", "Advanced", "Expert").forEach { mode ->
                    androidx.compose.material3.FilterChip(selected = rangeMode == mode, onClick = { rangeMode = mode }, label = { Text(mode) })
                }
            }
            Text(if (rangeMode == "Expert") "Raw editing: no recommended numeric bounds." else "Relative slider limits only; not verified GTA V safety limits. Raw editing remains available in Expert.", style = MaterialTheme.typography.bodySmall)
        }
        for ((heading, quickParams) in quickSections) {
        if (quickParams.isNotEmpty()) {
            item { Text(localizedHeading(heading), style = MaterialTheme.typography.titleMedium)
                if (heading == "PostFX Controls") Text(if (english) "Test contrast and bloom changes in game. Slider ranges are not validated engine limits." else "Uji perubahan kontras dan bloom di game. Rentang slider bukan batas engine yang terverifikasi.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            items(quickParams, key = { "quick:" + it.id }) { parameter ->
                val current = parameter.tokens.first().toFloat()
                val original = parameter.initialTokens.firstOrNull()?.toFloatOrNull()?.takeIf { it.isFinite() } ?: current
                var draft by remember(parameter.id, parameter.currentRaw) { mutableStateOf(current) }
                val bounds = com.example.core.ModifierRangeRegistry.bounds(parameter.tagName, original, current, rangeMode)
                val (lower, upper) = bounds
                var editError by remember(parameter.id) { mutableStateOf<String?>(null) }
                val commit: (Float) -> Unit = { value ->
                    editError = viewModel.applyModifierScalar(parameter.id, value, rangeMode)
                    previewDraft = null
                    renderedDraft = null
                    if (editError != null) draft = current
                }
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text(parameter.tagName, color = MaterialTheme.colorScheme.onSurface)
                    Text(if (draft == current) parameter.tokens[0] else com.example.core.ModifierRangeRegistry.quantizedToken(parameter.tagName, draft, original, parameter.initialTokens[0], bounds, rangeMode), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    editError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Text("Range: $lower .. $upper | Step: ${com.example.core.ModifierRangeRegistry.step(parameter.tagName, bounds)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    if (current < lower || current > upper) Text(if (english) "Current value outside selected range" else "Nilai saat ini di luar rentang pilihan", color = MaterialTheme.colorScheme.error)
                    if (parameter.tagName.equals("dof_enable_hq", true)) {
                        androidx.compose.material3.Switch(checked = draft != 0f, onCheckedChange = { enabled -> draft = if (enabled) 1f else 0f; commit(draft) })
                    } else androidx.compose.material3.Slider(
                        value = draft.coerceIn(lower, upper),
                        onValueChange = {
                            draft = it
                            previewDraft = parameter.id to com.example.core.ModifierRangeRegistry.quantizedToken(parameter.tagName, it, original, parameter.initialTokens[0], bounds, rangeMode)
                        },
                        onValueChangeFinished = { commit(draft) },
                        valueRange = lower..upper,
                    )
                    Row {
                        TextButton(enabled = rangeMode == "Expert", onClick = { viewModel.openParameterEditor(parameter) }) { Text(if (english) "Edit value" else "Edit nilai") }
                        TextButton(onClick = { draft = original; commit(original) }) { Text(if (english) "Reset" else "Atur ulang") }
                    }
                }
            }
        }
        }
        if (state.colorGroups.isNotEmpty()) {
            item { Text(if (english) "RGB Colors" else "Warna RGB", style = MaterialTheme.typography.titleMedium) }
            items(state.colorGroups, key = { "color:" + it.id }) { color ->
                TextButton(enabled = rangeMode == "Expert", onClick = { viewModel.openColorPicker(color) }, modifier = Modifier.fillMaxWidth()) {
                    Text(color.displayLabel)
                }
            }
        }
        sections.forEach { (section, parameters) ->
            item(key = "section:" + section) {
                Text(section + " (" + parameters.size + ")", style = MaterialTheme.typography.titleMedium)
            }
            items(parameters, key = { "param:" + it.id }) { parameter ->
                TextButton(enabled = rangeMode == "Expert", onClick = { viewModel.openParameterEditor(parameter) }, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(parameter.tagName)
                        Text(parameter.currentRaw, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
}
