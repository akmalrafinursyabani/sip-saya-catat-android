package id.arafindev.sipsayacatat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle
import id.arafindev.sipsayacatat.domain.model.Note
import id.arafindev.sipsayacatat.domain.model.SyncStatus
import id.arafindev.sipsayacatat.domain.model.TextSpan
import id.arafindev.sipsayacatat.ui.editor.DeleteDialogTestTags
import id.arafindev.sipsayacatat.ui.editor.NoteEditorContent
import id.arafindev.sipsayacatat.ui.editor.NoteEditorUiState
import id.arafindev.sipsayacatat.ui.notes.NoteListContent
import id.arafindev.sipsayacatat.ui.notes.NoteListUiState
import id.arafindev.sipsayacatat.ui.theme.SipSayaCatatTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NoteJourneyComposeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun resString(resId: Int, vararg args: Any): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(resId, *args)

    @Test
    fun noteList_whenSearchingAndClearing_filtersMatchingNotesAndRestoresAll() {
        val allNotes = listOf(
            sampleNote(id = "n1", title = "Sprint Kickoff", body = "Review sync architecture"),
            sampleNote(id = "n2", title = "Grocery List", body = "Buy coffee and milk")
        )

        composeRule.setContent {
            var query by remember { mutableStateOf("") }
            val filtered = allNotes.filter { note ->
                query.isBlank() ||
                    note.title.contains(query, ignoreCase = true) ||
                    note.fullPlainText().contains(query, ignoreCase = true)
            }
            SipSayaCatatTheme {
                NoteListContent(
                    uiState = NoteListUiState(
                        isLoading = false,
                        searchQuery = query,
                        notes = filtered
                    ),
                    currentLanguageTag = "en",
                    onSearchQueryChange = { query = it },
                    onSortOrderChange = {},
                    onCreateNote = {},
                    onNoteClick = {},
                    onDeleteNote = {}
                )
            }
        }

        // Both notes visible initially
        composeRule.onNodeWithText("Sprint Kickoff").assertIsDisplayed()
        composeRule.onNodeWithText("Grocery List").assertIsDisplayed()

        // Filter by "Sprint"
        composeRule.onNodeWithText(resString(R.string.action_search_notes)).performTextInput("Sprint")
        composeRule.onNodeWithText("Sprint Kickoff").assertIsDisplayed()
        composeRule.onNodeWithText("Grocery List").assertDoesNotExist()

        // Clear search restores all notes
        composeRule.onNodeWithContentDescription(resString(R.string.cd_clear_search)).performClick()
        composeRule.onNodeWithText("Grocery List").assertIsDisplayed()
    }

    @Test
    fun noteList_whenQueryMatchesNothing_showsEmptySearchCard() {
        val allNotes = listOf(sampleNote(id = "n1", title = "Sprint Kickoff", body = "Agenda"))

        composeRule.setContent {
            var query by remember { mutableStateOf("") }
            val filtered = allNotes.filter { it.title.contains(query, ignoreCase = true) }
            SipSayaCatatTheme {
                NoteListContent(
                    uiState = NoteListUiState(
                        isLoading = false,
                        searchQuery = query,
                        notes = filtered
                    ),
                    currentLanguageTag = "en",
                    onSearchQueryChange = { query = it },
                    onSortOrderChange = {},
                    onCreateNote = {},
                    onNoteClick = {},
                    onDeleteNote = {}
                )
            }
        }

        composeRule.onNodeWithText(resString(R.string.action_search_notes)).performTextInput("zzzz-no-match")
        composeRule.onNodeWithText(resString(R.string.empty_search_title)).assertIsDisplayed()
    }

    @Test
    fun noteEditor_whenTappingToolbarButtons_selectsHeadingAndTogglesBold() {
        var selectedBlockType: BlockType? = null
        var toggledInlineStyle: InlineStyle? = null

        composeRule.setContent {
            var blockType by remember { mutableStateOf(BlockType.BODY) }
            var typingStyles by remember { mutableStateOf<Set<InlineStyle>>(emptySet()) }

            SipSayaCatatTheme {
                NoteEditorContent(
                    uiState = NoteEditorUiState(
                        isLoading = false,
                        noteId = "editor-1",
                        title = "Meeting Notes",
                        blocks = listOf(
                            Block(
                                id = "blk_1",
                                type = blockType,
                                spans = listOf(TextSpan("Action items"))
                            )
                        ),
                        activeTypingStyles = typingStyles
                    ),
                    onNavigateBack = {},
                    onDeleteNote = {},
                    onTitleChange = {},
                    onDocumentTextChange = { _, _, _ -> },
                    onDocumentSelectionChange = { _, _ -> },
                    onSelectBlockType = { type ->
                        selectedBlockType = type
                        blockType = type
                    },
                    onToggleInlineStyle = { style ->
                        toggledInlineStyle = style
                        typingStyles = if (style in typingStyles) {
                            typingStyles - style
                        } else {
                            typingStyles + style
                        }
                    }
                )
            }
        }

        val h1Button = composeRule.onNodeWithContentDescription(resString(R.string.cd_format_heading_1))
        val boldButton = composeRule.onNodeWithContentDescription(resString(R.string.cd_format_bold))

        h1Button.assertIsDisplayed().performClick()
        h1Button.assertIsSelected()
        assertEquals(BlockType.H1, selectedBlockType)

        boldButton.assertIsDisplayed().performClick()
        boldButton.assertIsSelected()
        assertEquals(InlineStyle.BOLD, toggledInlineStyle)
    }

    @Test
    fun noteList_whenTappingTrashIcon_locksConfirmDuringCountdownAndAllowsCancel() {
        var confirmCalls = 0

        composeRule.setContent {
            var pendingDeletedId by remember { mutableStateOf<String?>(null) }
            SipSayaCatatTheme {
                NoteListContent(
                    NoteListUiState(
                        isLoading = false,
                        notes = listOf(sampleNote("n1", "Sprint Kickoff", "Agenda")),
                        pendingDeleteNoteId = pendingDeletedId,
                        deleteCountdownRemainingMs = 1_500L
                    ),
                    currentLanguageTag = "en",
                    onSearchQueryChange = {},
                    onSortOrderChange = {},
                    onCreateNote = {},
                    onNoteClick = {},
                    onDeleteNote = { noteid -> pendingDeletedId = noteid },
                    onConfirmDeleteNote = { confirmCalls++ },
                    onDismissDeleteConfirmation = { pendingDeletedId = null }
                )
            }
        }

        composeRule.onNodeWithContentDescription(resString(R.string.cd_delete_note, "Sprint Kickoff"))
            .performClick()

        val deleteDialogDefault = composeRule.onNodeWithTag(DeleteDialogTestTags.DIALOG)
        val deleteDialogConfirm =
            composeRule.onNodeWithTag(DeleteDialogTestTags.CONFIRM_BUTTON)
        val deleteDialogCancel =
            composeRule.onNodeWithTag(DeleteDialogTestTags.CANCEL_BUTTON)

        deleteDialogDefault.assertIsDisplayed()
        deleteDialogConfirm.assertIsNotEnabled()
        deleteDialogCancel.assertIsEnabled().performClick()
        deleteDialogDefault.assertDoesNotExist()
        assertEquals(0, confirmCalls)
        composeRule.onNodeWithText("Sprint Kickoff").assertIsDisplayed()
    }

    private fun sampleNote(id: String, title: String, body: String): Note = Note(
        id = id,
        title = title,
        blocks = listOf(Block("blk_1", BlockType.BODY, listOf(TextSpan(body)))),
        createdAt = "2026-12-14T08:00:00.000Z",
        updatedAt = "2026-12-14T09:00:00.000Z",
        syncStatus = SyncStatus.LOCAL_ONLY
    )
}
