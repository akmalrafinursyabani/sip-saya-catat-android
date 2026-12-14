package id.arafindev.sipsayacatat

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.TextSpan
import id.arafindev.sipsayacatat.ui.editor.DeleteDialogTestTags
import id.arafindev.sipsayacatat.ui.editor.DeleteNoteConfirmationDialog
import id.arafindev.sipsayacatat.ui.editor.NoteEditorContent
import id.arafindev.sipsayacatat.ui.editor.NoteEditorUiState
import id.arafindev.sipsayacatat.ui.theme.SipSayaCatatTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NoteEditorDeleteDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun deleteDialog_locksConfirmButtonDuringCountdownAndAllowsCancel() {
        var confirmCalls = 0
        var dismissCalls = 0

        composeRule.setContent {
            SipSayaCatatTheme {
                DeleteNoteConfirmationDialog(
                    isGuestMode = true,
                    countdownRemainingMs = 1_500L,
                    countdownTotalMs = 2_000L,
                    isConfirmEnabled = false,
                    isDeleting = false,
                    onConfirmDelete = { confirmCalls++ },
                    onDismiss = { dismissCalls++ }
                )
            }
        }

        composeRule.onNodeWithTag(DeleteDialogTestTags.DIALOG).assertIsDisplayed()
        composeRule.onNodeWithTag(DeleteDialogTestTags.CONFIRM_BUTTON).assertIsNotEnabled()
        composeRule.onNodeWithTag(DeleteDialogTestTags.CANCEL_BUTTON).assertIsEnabled()

        composeRule.onNodeWithTag(DeleteDialogTestTags.CANCEL_BUTTON).performClick()
        assertEquals(0, confirmCalls)
        assertEquals(1, dismissCalls)
    }

    @Test
    fun deleteDialog_enablesConfirmButtonOnceCountdownCompletes() {
        var confirmCalls = 0

        composeRule.setContent {
            SipSayaCatatTheme {
                NoteEditorContent(
                    uiState = NoteEditorUiState(
                        isLoading = false,
                        noteId = "ui-test-1",
                        title = "Delete Me",
                        blocks = listOf(
                            Block(
                                id = "blk_1",
                                type = BlockType.BODY,
                                spans = listOf(TextSpan("Sample"))
                            )
                        ),
                        showDeleteConfirmation = true,
                        deleteCountdownRemainingMs = 0L,
                        deleteCountdownTotalMs = 2_000L
                    ),
                    onNavigateBack = {},
                    onDeleteNote = {},
                    onConfirmDeleteNote = { confirmCalls++ },
                    onDismissDeleteConfirmation = {},
                    onTitleChange = {},
                    onDocumentTextChange = { _, _, _ -> },
                    onDocumentSelectionChange = { _, _ -> },
                    onSelectBlockType = {},
                    onToggleInlineStyle = {}
                )
            }
        }

        composeRule.onNodeWithTag(DeleteDialogTestTags.CONFIRM_BUTTON)
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()

        assertEquals(1, confirmCalls)
    }
}
