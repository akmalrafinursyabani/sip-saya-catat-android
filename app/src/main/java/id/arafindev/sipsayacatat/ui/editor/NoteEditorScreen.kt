package id.arafindev.sipsayacatat.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.arafindev.sipsayacatat.R
import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle
import id.arafindev.sipsayacatat.domain.model.TextSpan
import id.arafindev.sipsayacatat.ui.components.FriendlyStateBanner
import id.arafindev.sipsayacatat.ui.theme.SipSayaCatatTheme

@Composable
fun NoteEditorScreen(viewModel: NoteEditorViewModel, onNavigateBack: () -> Unit, modifier: Modifier = Modifier) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val handleBack: () -> Unit = {
        viewModel.flushSaveNow()
        onNavigateBack()
    }

    BackHandler(onBack = handleBack)

    NoteEditorContent(
        uiState = uiState,
        onNavigateBack = handleBack,
        onDeleteNote = { viewModel.onDeleteCurrentNote(onDeleted = onNavigateBack) },
        onTitleChange = viewModel::onTitleChange,
        onDocumentTextChange = viewModel::onDocumentTextChange,
        onDocumentSelectionChange = viewModel::onDocumentSelectionChange,
        onSelectBlockType = viewModel::onChangeBlockType,
        onToggleInlineStyle = viewModel::onToggleInlineStyle,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorContent(
    uiState: NoteEditorUiState,
    onNavigateBack: () -> Unit,
    onDeleteNote: () -> Unit,
    onTitleChange: (String) -> Unit,
    onDocumentTextChange: (newText: String, start: Int, end: Int) -> Unit,
    onDocumentSelectionChange: (start: Int, end: Int) -> Unit,
    onSelectBlockType: (BlockType) -> Unit,
    onToggleInlineStyle: (InlineStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val saveBadgeText = when (uiState.saveStatus) {
        EditorSaveStatus.SAVING -> stringResource(R.string.editor_status_saving)
        EditorSaveStatus.SAVED -> stringResource(R.string.editor_status_saved_local)
        EditorSaveStatus.IDLE -> null
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_navigate_back)
                        )
                    }
                },
                title = {
                    if (!uiState.isLoading && !uiState.isMissingOnDevice && saveBadgeText != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = saveBadgeText,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                },
                actions = {
                    if (!uiState.isLoading && !uiState.isMissingOnDevice) {
                        IconButton(
                            onClick = onDeleteNote,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.cd_delete_current_note),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (!uiState.isLoading && !uiState.isMissingOnDevice) {
                FormattingToolbar(
                    activeBlockType = uiState.activeBlockType,
                    activeInlineStyles = uiState.activeTypingStyles,
                    onSelectBlockType = onSelectBlockType,
                    onToggleInlineStyle = onToggleInlineStyle
                )
            }
        }
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            uiState.isMissingOnDevice -> {
                val missingMessage = if (uiState.isGuestMode) {
                    stringResource(R.string.error_note_missing_device_guest)
                } else {
                    stringResource(R.string.error_note_missing_device_signed_in)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(20.dp)
                ) {
                    FriendlyStateBanner(
                        message = missingMessage,
                        actionLabel = stringResource(R.string.action_back_to_notes),
                        onActionClick = onNavigateBack
                    )
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    TitleInputField(
                        title = uiState.title,
                        onTitleChange = onTitleChange
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    UnifiedDocumentCanvas(
                        noteId = uiState.noteId,
                        blocks = uiState.blocks,
                        activeBlockType = uiState.activeBlockType,
                        selectionStart = uiState.selectionStart,
                        selectionEnd = uiState.selectionEnd,
                        selectionVersion = uiState.selectionVersion,
                        onTextChange = onDocumentTextChange,
                        onSelectionChange = onDocumentSelectionChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TitleInputField(title: String, onTitleChange: (String) -> Unit) {
    val titleStyle = MaterialTheme.typography.displaySmall.copy(
        color = MaterialTheme.colorScheme.onBackground
    )
    BasicTextField(
        value = title,
        onValueChange = onTitleChange,
        textStyle = titleStyle,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { heading() },
        decorationBox = { innerTextField ->
            Box(modifier = Modifier.fillMaxWidth()) {
                if (title.isEmpty()) {
                    Text(
                        text = stringResource(R.string.editor_title_placeholder),
                        style = titleStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    )
                }
                innerTextField()
            }
        }
    )
}

/**
 * Single seamless full-height document canvas filling all leftover vertical space,
 * rendering every Structured JSON Block (`H1–H3`, `Body`) and inline style (`B/I/U`)
 * inside one smooth `BasicTextField`.
 */
@Composable
private fun UnifiedDocumentCanvas(
    noteId: String,
    blocks: List<Block>,
    activeBlockType: BlockType,
    selectionStart: Int,
    selectionEnd: Int,
    selectionVersion: Int,
    onTextChange: (newText: String, start: Int, end: Int) -> Unit,
    onSelectionChange: (start: Int, end: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val typography = MaterialTheme.typography
    val listMarkerColor = MaterialTheme.colorScheme.primary
    val annotated = remember(blocks, typography, listMarkerColor) {
        BlockSpanMapper.toDocumentAnnotatedString(blocks, typography, listMarkerColor)
    }

    var localSelection by remember(noteId, selectionVersion) {
        mutableStateOf(
            TextRange(
                selectionStart.coerceIn(0, annotated.length),
                selectionEnd.coerceIn(0, annotated.length)
            )
        )
    }

    val clampedSelection = TextRange(
        start = localSelection.start.coerceIn(0, annotated.length),
        end = localSelection.end.coerceIn(0, annotated.length)
    )
    val fieldValue = TextFieldValue(
        annotatedString = annotated,
        selection = clampedSelection
    )

    val canvasBaseStyle = if (annotated.text.isEmpty()) {
        BlockSpanMapper.toTextStyle(activeBlockType, typography).copy(
            color = MaterialTheme.colorScheme.onBackground
        )
    } else {
        typography.bodyLarge.copy(
            color = MaterialTheme.colorScheme.onBackground
        )
    }

    BasicTextField(
        value = fieldValue,
        onValueChange = { updated ->
            localSelection = updated.selection
            if (updated.text != annotated.text) {
                onTextChange(updated.text, updated.selection.start, updated.selection.end)
            } else {
                onSelectionChange(updated.selection.start, updated.selection.end)
            }
        },
        textStyle = canvasBaseStyle,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = modifier,
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 24.dp)
            ) {
                if (annotated.text.isEmpty()) {
                    Text(
                        text = stringResource(R.string.editor_block_placeholder),
                        style = canvasBaseStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    )
                }
                innerTextField()
            }
        }
    )
}

private val SampleEditorBlocks = listOf(
    Block(
        id = "blk_1",
        type = BlockType.H2,
        spans = listOf(TextSpan("Indomaret"))
    ),
    Block(
        id = "blk_2",
        type = BlockType.BULLET_LIST,
        spans = listOf(TextSpan("Telur 2kg"))
    ),
    Block(
        id = "blk_3",
        type = BlockType.BULLET_LIST,
        spans = listOf(
            TextSpan("Daging sapi ", listOf(InlineStyle.BOLD)),
            TextSpan("5kg")
        )
    ),
    Block(
        id = "blk_4",
        type = BlockType.NUMBERED_LIST,
        spans = listOf(TextSpan("Checkout via QRIS"))
    ),
    Block(
        id = "blk_5",
        type = BlockType.NUMBERED_LIST,
        spans = listOf(TextSpan("Simpan struk belanja", listOf(InlineStyle.ITALIC)))
    )
)

@Preview(showBackground = true, name = "Note Editor — Light")
@Composable
private fun NoteEditorLightPreview() {
    SipSayaCatatTheme(darkTheme = false) {
        NoteEditorContent(
            uiState = NoteEditorUiState(
                isLoading = false,
                noteId = "preview-1",
                title = "Product Sync",
                blocks = SampleEditorBlocks,
                selectionStart = 45,
                selectionEnd = 45,
                activeTypingStyles = setOf(InlineStyle.BOLD, InlineStyle.UNDERLINE),
                saveStatus = EditorSaveStatus.SAVED
            ),
            onNavigateBack = {},
            onDeleteNote = {},
            onTitleChange = {},
            onDocumentTextChange = { _, _, _ -> },
            onDocumentSelectionChange = { _, _ -> },
            onSelectBlockType = {},
            onToggleInlineStyle = {}
        )
    }
}

@Preview(showBackground = true, name = "Note Editor — Dark")
@Composable
private fun NoteEditorDarkPreview() {
    SipSayaCatatTheme(darkTheme = true) {
        NoteEditorContent(
            uiState = NoteEditorUiState(
                isLoading = false,
                noteId = "preview-1",
                title = "Product Sync",
                blocks = SampleEditorBlocks,
                selectionStart = 0,
                selectionEnd = 0,
                activeTypingStyles = setOf(InlineStyle.ITALIC),
                saveStatus = EditorSaveStatus.SAVING
            ),
            onNavigateBack = {},
            onDeleteNote = {},
            onTitleChange = {},
            onDocumentTextChange = { _, _, _ -> },
            onDocumentSelectionChange = { _, _ -> },
            onSelectBlockType = {},
            onToggleInlineStyle = {}
        )
    }
}

@Preview(showBackground = true, name = "Note Editor — Empty Full-Height Canvas")
@Composable
private fun NoteEditorEmptyCanvasPreview() {
    SipSayaCatatTheme(darkTheme = false) {
        NoteEditorContent(
            uiState = NoteEditorUiState(
                isLoading = false,
                noteId = "preview-2",
                title = "Michael",
                blocks = listOf(Block(id = "blk_1", type = BlockType.BODY, spans = listOf(TextSpan("")))),
                saveStatus = EditorSaveStatus.SAVED
            ),
            onNavigateBack = {},
            onDeleteNote = {},
            onTitleChange = {},
            onDocumentTextChange = { _, _, _ -> },
            onDocumentSelectionChange = { _, _ -> },
            onSelectBlockType = {},
            onToggleInlineStyle = {}
        )
    }
}

@Preview(showBackground = true, name = "Note Editor — Missing On Device")
@Composable
private fun NoteEditorMissingPreview() {
    SipSayaCatatTheme(darkTheme = false) {
        NoteEditorContent(
            uiState = NoteEditorUiState(
                isLoading = false,
                isMissingOnDevice = true,
                isGuestMode = true
            ),
            onNavigateBack = {},
            onDeleteNote = {},
            onTitleChange = {},
            onDocumentTextChange = { _, _, _ -> },
            onDocumentSelectionChange = { _, _ -> },
            onSelectBlockType = {},
            onToggleInlineStyle = {}
        )
    }
}
