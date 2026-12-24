package com.example

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.ui.TimecycleUiState
import com.example.ui.screens.WorkspaceScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WorkspaceGuideTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun guideOpensBeforeImportAndCloses() {
        compose.setContent {
            MaterialTheme {
                WorkspaceScreen(
                    state = TimecycleUiState(),
                    onOpenMultiXml = {},
                    onOpenZip = {},
                    onSaveDirectNow = {},
                    onExportXml = {},
                    onExportWorkspaceZip = {},
                    onSwitchWorkspaceFile = {},
                    onToggleWorkspaceFileSelected = {},
                    onApplyWorkspaceSelectionFilter = {},
                    onBackupOriginal = {},
                    onRestoreOriginal = {},
                    onToggleAutoSave = {},
                    onToggleUnitMode = {},
                )
            }
        }
        compose.onNodeWithTag("how_it_works_button").performClick()
        compose.onNodeWithText("Timecycle Modifiers", substring = false).assertExists()
        val english = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().resources.configuration.locales[0].language == "en"
        compose.onNodeWithText(if (english) "Close" else "Tutup").performClick()
        compose.onNodeWithTag("how_it_works_button").assertExists()
    }
}
