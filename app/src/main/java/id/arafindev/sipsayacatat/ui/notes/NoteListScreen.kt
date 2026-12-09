package id.arafindev.sipsayacatat.ui.notes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.arafindev.sipsayacatat.R
import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle
import id.arafindev.sipsayacatat.domain.model.Note
import id.arafindev.sipsayacatat.domain.model.SyncStatus
import id.arafindev.sipsayacatat.domain.model.TextSpan
import id.arafindev.sipsayacatat.ui.theme.SipSayaCatatTheme
import kotlinx.coroutines.launch

@Composable
fun NoteListScreen(
    viewModel: NoteListViewModel,
    currentLanguageTag: String,
    onToggleLanguage: () -> Unit,
    onNoteClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val editorComingSoonMsg = stringResource(R.string.note_editor_coming_soon)

    NoteListContent(
        uiState = uiState,
        currentLanguageTag = currentLanguageTag,
        snackbarHostState = snackbarHostState,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onCreateNote = {
            viewModel.onCreateNote()
            scope.launch {
                snackbarHostState.showSnackbar(editorComingSoonMsg)
            }
        },
        onNoteClick = { noteId ->
            onNoteClick(noteId)
            scope.launch {
                snackbarHostState.showSnackbar(editorComingSoonMsg)
            }
        },
        onDeleteNote = viewModel::onDeleteNote,
        onToggleLanguage = onToggleLanguage,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteListContent(
    uiState: NoteListUiState,
    currentLanguageTag: String,
    onSearchQueryChange: (String) -> Unit,
    onCreateNote: () -> Unit,
    onNoteClick: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onToggleLanguage: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    val languageToggleCd = stringResource(R.string.cd_language_toggle)
    val languageLabel = if (currentLanguageTag.startsWith("in") || currentLanguageTag.startsWith("id")) {
        stringResource(R.string.language_id)
    } else {
        stringResource(R.string.language_en)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() }
                    )
                },
                actions = {
                    OutlinedButton(
                        onClick = onToggleLanguage,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .semantics { contentDescription = languageToggleCd }
                    ) {
                        Text(
                            text = languageLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateNote,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.action_new_note),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (uiState.isGuestMode) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = stringResource(R.string.status_guest_mode),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                placeholder = {
                    Text(
                        text = stringResource(R.string.action_search_notes),
                        style = MaterialTheme.typography.bodyLarge
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Clear,
                                contentDescription = stringResource(R.string.cd_clear_search)
                            )
                        }
                    }
                }
            )

            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                uiState.notes.isEmpty() -> {
                    EmptyNotesCard(
                        isSearchActive = uiState.isSearchActive,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(items = uiState.notes, key = { it.id }) { note ->
                            NoteListCard(
                                note = note,
                                onClick = { onNoteClick(note.id) },
                                onDelete = { onDeleteNote(note.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteListCard(
    note: Note,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val displayTitle = note.title.ifBlank { stringResource(R.string.note_untitled) }
    val previewText = note.plainTextPreview().ifBlank { stringResource(R.string.note_empty_preview) }
    val syncLabel = when (note.syncStatus) {
        SyncStatus.LOCAL_ONLY -> stringResource(R.string.note_status_local)
        SyncStatus.PENDING_SYNC -> stringResource(R.string.note_status_pending)
        SyncStatus.SYNCED -> stringResource(R.string.note_status_synced)
    }

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 14.dp, end = 8.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.cd_delete_note, displayTitle),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = previewText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 8.dp)
            )

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = syncLabel,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = note.updatedAt.take(10),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyNotesCard(
    isSearchActive: Boolean,
    modifier: Modifier = Modifier
) {
    val title = if (isSearchActive) {
        stringResource(R.string.empty_search_title)
    } else {
        stringResource(R.string.empty_notes_title)
    }
    val body = if (isSearchActive) {
        stringResource(R.string.empty_search_body)
    } else {
        stringResource(R.string.empty_notes_body)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private val SamplePreviewNotes = listOf(
    Note(
        id = "550e8400-e29b-41d4-a716-446655440001",
        title = "Sprint 1 Kickoff",
        blocks = listOf(
            Block(
                id = "blk_1",
                type = BlockType.H1,
                spans = listOf(TextSpan("Meeting Agenda"))
            ),
            Block(
                id = "blk_2",
                type = BlockType.BODY,
                spans = listOf(
                    TextSpan("Finalize "),
                    TextSpan("Room + Moshi", listOf(InlineStyle.BOLD, InlineStyle.UNDERLINE)),
                    TextSpan(" before Day 3.")
                )
            )
        ),
        createdAt = "2026-12-09T09:00:00Z",
        updatedAt = "2026-12-09T10:15:00Z",
        syncStatus = SyncStatus.LOCAL_ONLY
    ),
    Note(
        id = "550e8400-e29b-41d4-a716-446655440002",
        title = "Design System — Soft Green A11y",
        blocks = listOf(
            Block(
                id = "blk_1",
                type = BlockType.BODY,
                spans = listOf(
                    TextSpan("WCAG 2.1 AA contrast verified for Light & Dark palettes with Plus Jakarta Sans.")
                )
            )
        ),
        createdAt = "2026-12-08T14:00:00Z",
        updatedAt = "2026-12-08T16:30:00Z",
        syncStatus = SyncStatus.SYNCED
    )
)

@Preview(showBackground = true, name = "Note List — Light (Populated)")
@Composable
private fun NoteListLightPreview() {
    SipSayaCatatTheme(darkTheme = false) {
        NoteListContent(
            uiState = NoteListUiState(isLoading = false, notes = SamplePreviewNotes),
            currentLanguageTag = "en",
            onSearchQueryChange = {},
            onCreateNote = {},
            onNoteClick = {},
            onDeleteNote = {},
            onToggleLanguage = {}
        )
    }
}

@Preview(showBackground = true, name = "Note List — Dark (Populated)")
@Composable
private fun NoteListDarkPreview() {
    SipSayaCatatTheme(darkTheme = true) {
        NoteListContent(
            uiState = NoteListUiState(isLoading = false, notes = SamplePreviewNotes),
            currentLanguageTag = "id",
            onSearchQueryChange = {},
            onCreateNote = {},
            onNoteClick = {},
            onDeleteNote = {},
            onToggleLanguage = {}
        )
    }
}

@Preview(showBackground = true, name = "Note List — Light (Empty)")
@Composable
private fun NoteListEmptyLightPreview() {
    SipSayaCatatTheme(darkTheme = false) {
        NoteListContent(
            uiState = NoteListUiState(isLoading = false, notes = emptyList()),
            currentLanguageTag = "en",
            onSearchQueryChange = {},
            onCreateNote = {},
            onNoteClick = {},
            onDeleteNote = {},
            onToggleLanguage = {}
        )
    }
}

@Preview(showBackground = true, name = "Note List — Search Empty")
@Composable
private fun NoteListSearchEmptyPreview() {
    SipSayaCatatTheme(darkTheme = false) {
        NoteListContent(
            uiState = NoteListUiState(
                isLoading = false,
                searchQuery = "Trello",
                notes = emptyList()
            ),
            currentLanguageTag = "en",
            onSearchQueryChange = {},
            onCreateNote = {},
            onNoteClick = {},
            onDeleteNote = {},
            onToggleLanguage = {}
        )
    }
}
