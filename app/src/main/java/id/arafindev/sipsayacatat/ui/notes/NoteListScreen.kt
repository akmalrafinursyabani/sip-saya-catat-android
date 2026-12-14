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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.arafindev.sipsayacatat.R
import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle
import id.arafindev.sipsayacatat.domain.model.Note
import id.arafindev.sipsayacatat.domain.model.NoteSortOrder
import id.arafindev.sipsayacatat.domain.model.RecoveryActionType
import id.arafindev.sipsayacatat.domain.model.SyncStatus
import id.arafindev.sipsayacatat.domain.model.TextSpan
import id.arafindev.sipsayacatat.domain.search.HighlightRange
import id.arafindev.sipsayacatat.domain.search.SearchHighlighter
import id.arafindev.sipsayacatat.domain.util.NoteDateFormatter
import id.arafindev.sipsayacatat.ui.components.FriendlyStateBanner
import id.arafindev.sipsayacatat.ui.components.toLocalizedCopy
import id.arafindev.sipsayacatat.ui.editor.DeleteNoteConfirmationDialog
import id.arafindev.sipsayacatat.ui.sync.SyncBannerType
import id.arafindev.sipsayacatat.ui.sync.SyncUiState
import id.arafindev.sipsayacatat.ui.theme.SipSayaCatatTheme

@Composable
fun NoteListScreen(
    viewModel: NoteListViewModel,
    currentLanguageTag: String,
    isSignedIn: Boolean,
    signedInEmail: String?,
    syncUiState: SyncUiState,
    onSyncNow: () -> Unit,
    onOpenSignIn: () -> Unit,
    onNoteClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    NoteListContent(
        uiState = uiState.copy(isGuestMode = !isSignedIn),
        currentLanguageTag = currentLanguageTag,
        signedInEmail = signedInEmail,
        syncUiState = syncUiState,
        onSyncNow = onSyncNow,
        onOpenSignIn = onOpenSignIn,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onSortOrderChange = viewModel::onSortOrderChange,
        onCreateNote = {
            viewModel.onCreateNote(onCreated = onNoteClick)
        },
        onNoteClick = onNoteClick,
        onDeleteNote = viewModel::onRequestDeleteNote,
        onConfirmDeleteNote = viewModel::onConfirmDeleteNote,
        onDismissDeleteConfirmation = viewModel::onDismissDeleteConfirmation,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteListContent(
    uiState: NoteListUiState,
    currentLanguageTag: String,
    onSearchQueryChange: (String) -> Unit,
    onSortOrderChange: (NoteSortOrder) -> Unit,
    onCreateNote: () -> Unit,
    onNoteClick: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier,
    onConfirmDeleteNote: () -> Unit = {},
    onDismissDeleteConfirmation: () -> Unit = {},
    signedInEmail: String? = null,
    syncUiState: SyncUiState = SyncUiState(),
    onSyncNow: () -> Unit = {},
    onOpenSignIn: () -> Unit = {}
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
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
                    if (!uiState.isGuestMode) {
                        IconButton(
                            onClick = onSyncNow,
                            enabled = !syncUiState.isSyncing,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            if (syncUiState.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_sync_24),
                                    contentDescription = stringResource(R.string.cd_sync_notes),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!uiState.isGuestMode && !signedInEmail.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.home_welcome_user, signedInEmail),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (uiState.isGuestMode) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.status_guest_mode),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onOpenSignIn,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.status_guest_mode_cta),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            } else if (syncUiState.syncError != null) {
                val copy = syncUiState.syncError.toLocalizedCopy()
                FriendlyStateBanner(
                    title = copy.titleRes?.let { stringResource(it) },
                    message = stringResource(copy.bodyRes),
                    actionLabel = copy.actionLabelRes?.let { stringResource(it) },
                    onActionClick = copy.actionLabelRes?.let {
                        {
                            when (syncUiState.syncError.action) {
                                RecoveryActionType.SIGN_IN -> onOpenSignIn()
                                else -> onSyncNow()
                            }
                        }
                    },
                    isError = true
                )
            } else if (syncUiState.isSyncing) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.status_sync_in_progress),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else if (syncUiState.bannerType != null) {
                val messageRes = when (syncUiState.bannerType) {
                    SyncBannerType.INITIAL_UPLOAD_COMPLETE -> R.string.status_sync_initial_upload
                    SyncBannerType.ALL_CAUGHT_UP -> R.string.status_sync_success
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = stringResource(messageRes),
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

            SortFilterRow(
                selectedSort = uiState.sortOrder,
                onSelectSort = onSortOrderChange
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
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(items = uiState.notes, key = { it.id }) { note ->
                            NoteListCard(
                                note = note,
                                searchQuery = uiState.searchQuery,
                                currentLanguageTag = currentLanguageTag,
                                onClick = { onNoteClick(note.id) },
                                onDelete = { onDeleteNote(note.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.pendingDeleteNoteId != null) {
        DeleteNoteConfirmationDialog(
            isGuestMode = uiState.isGuestMode,
            countdownRemainingMs = uiState.deleteCountdownRemainingMs,
            countdownTotalMs = uiState.deleteCountdownTotalMs,
            isConfirmEnabled = uiState.isDeleteConfirmEnabled,
            isDeleting = uiState.isDeleting,
            onConfirmDelete = onConfirmDeleteNote,
            onDismiss = onDismissDeleteConfirmation
        )
    }
}

@Composable
private fun SortFilterRow(selectedSort: NoteSortOrder, onSelectSort: (NoteSortOrder) -> Unit) {
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = selectedSort == NoteSortOrder.LATEST,
            onClick = { onSelectSort(NoteSortOrder.LATEST) },
            colors = chipColors,
            border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = selectedSort == NoteSortOrder.LATEST,
                borderColor = MaterialTheme.colorScheme.outlineVariant,
                selectedBorderColor = MaterialTheme.colorScheme.primary
            ),
            label = {
                Text(
                    text = stringResource(R.string.sort_latest),
                    style = MaterialTheme.typography.labelLarge
                )
            },
            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
        )
        FilterChip(
            selected = selectedSort == NoteSortOrder.OLDEST,
            onClick = { onSelectSort(NoteSortOrder.OLDEST) },
            colors = chipColors,
            border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = selectedSort == NoteSortOrder.OLDEST,
                borderColor = MaterialTheme.colorScheme.outlineVariant,
                selectedBorderColor = MaterialTheme.colorScheme.primary
            ),
            label = {
                Text(
                    text = stringResource(R.string.sort_oldest),
                    style = MaterialTheme.typography.labelLarge
                )
            },
            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
        )
    }
}

@Composable
private fun NoteListCard(
    note: Note,
    searchQuery: String,
    currentLanguageTag: String,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val displayTitle = note.title.ifBlank { stringResource(R.string.note_untitled) }
    val fullBody = note.fullPlainText()
    val snippetResult = SearchHighlighter.buildBodySnippet(fullBodyText = fullBody, query = searchQuery)
    val previewFallback = stringResource(R.string.note_empty_preview)
    val previewText = snippetResult.text.ifBlank { previewFallback }

    val highlightBg = MaterialTheme.colorScheme.primaryContainer
    val highlightFg = MaterialTheme.colorScheme.onPrimaryContainer

    val highlightedTitle = buildHighlightedText(
        text = displayTitle,
        ranges = SearchHighlighter.findMatchRanges(displayTitle, searchQuery),
        highlightBackground = highlightBg,
        highlightForeground = highlightFg
    )
    val highlightedPreview = buildHighlightedText(
        text = previewText,
        ranges = if (snippetResult.text.isNotBlank()) snippetResult.highlightRanges else emptyList(),
        highlightBackground = highlightBg,
        highlightForeground = highlightFg
    )

    val formattedDate = NoteDateFormatter.format(
        isoTimestamp = note.updatedAt,
        languageTag = currentLanguageTag
    )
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
                    text = highlightedTitle,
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
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Text(
                text = highlightedPreview,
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
                    text = formattedDate,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun buildHighlightedText(
    text: String,
    ranges: List<HighlightRange>,
    highlightBackground: Color,
    highlightForeground: Color
): AnnotatedString {
    if (ranges.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        ranges.forEach { range ->
            val safeStart = range.start.coerceIn(0, text.length)
            val safeEnd = range.end.coerceIn(safeStart, text.length)
            if (safeEnd > safeStart) {
                addStyle(
                    style = SpanStyle(
                        background = highlightBackground,
                        color = highlightForeground,
                        fontWeight = FontWeight.Bold
                    ),
                    start = safeStart,
                    end = safeEnd
                )
            }
        }
    }
}

@Composable
private fun EmptyNotesCard(isSearchActive: Boolean, modifier: Modifier = Modifier) {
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
        title = "Weekend Breakfast Ideas",
        blocks = listOf(
            Block(
                id = "blk_1",
                type = BlockType.BODY,
                spans = listOf(
                    TextSpan(
                        "Morning prep checklist for Sunday brunch with friends and family, " +
                            "including warm sourdough toast, fresh fruit, coffee, and sides such as fried egg and avocado."
                    )
                )
            )
        ),
        createdAt = "2026-12-12T09:00:00Z",
        updatedAt = "2026-12-12T10:15:00Z",
        syncStatus = SyncStatus.LOCAL_ONLY
    ),
    Note(
        id = "550e8400-e29b-41d4-a716-446655440002",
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
        createdAt = "2026-12-08T14:00:00Z",
        updatedAt = "2026-12-08T16:30:00Z",
        syncStatus = SyncStatus.SYNCED
    )
)

@Preview(showBackground = true, name = "Note List — Light (EN Date)")
@Composable
private fun NoteListLightPreview() {
    SipSayaCatatTheme(darkTheme = false) {
        NoteListContent(
            uiState = NoteListUiState(isLoading = false, notes = SamplePreviewNotes),
            currentLanguageTag = "en",
            onSearchQueryChange = {},
            onSortOrderChange = {},
            onCreateNote = {},
            onNoteClick = {},
            onDeleteNote = {}
        )
    }
}

@Preview(showBackground = true, name = "Note List — Search Highlight Snippet")
@Composable
private fun NoteListSearchHighlightPreview() {
    SipSayaCatatTheme(darkTheme = false) {
        NoteListContent(
            uiState = NoteListUiState(
                isLoading = false,
                searchQuery = "fried",
                notes = listOf(SamplePreviewNotes.first())
            ),
            currentLanguageTag = "en",
            onSearchQueryChange = {},
            onSortOrderChange = {},
            onCreateNote = {},
            onNoteClick = {},
            onDeleteNote = {}
        )
    }
}

@Preview(showBackground = true, name = "Note List — Dark (ID Date & Oldest)")
@Composable
private fun NoteListDarkPreview() {
    SipSayaCatatTheme(darkTheme = true) {
        NoteListContent(
            uiState = NoteListUiState(
                isLoading = false,
                sortOrder = NoteSortOrder.OLDEST,
                notes = SamplePreviewNotes.reversed()
            ),
            currentLanguageTag = "in",
            onSearchQueryChange = {},
            onSortOrderChange = {},
            onCreateNote = {},
            onNoteClick = {},
            onDeleteNote = {}
        )
    }
}

@Preview(showBackground = true, name = "Note List — Empty")
@Composable
private fun NoteListEmptyLightPreview() {
    SipSayaCatatTheme(darkTheme = false) {
        NoteListContent(
            uiState = NoteListUiState(isLoading = false, notes = emptyList()),
            currentLanguageTag = "en",
            onSearchQueryChange = {},
            onSortOrderChange = {},
            onCreateNote = {},
            onNoteClick = {},
            onDeleteNote = {}
        )
    }
}
