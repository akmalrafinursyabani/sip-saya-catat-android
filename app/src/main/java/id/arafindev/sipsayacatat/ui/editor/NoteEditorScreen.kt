package id.arafindev.sipsayacatat.ui.editor

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.focus.onFocusChanged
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
        onBlockTextChange = viewModel::onBlockTextChange,
        onBlockSelectionChange = viewModel::onBlockSelectionChange,
        onSelectBlockType = viewModel::onChangeBlockType,
        onToggleInlineStyle = viewModel::onToggleInlineStyle,
        onAddBlock = { viewModel.onAddBlock() },
        onRemoveBlock = viewModel::onRemoveOrMergeBlock,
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
    onBlockTextChange: (blockId: String, newText: String, start: Int, end: Int) -> Unit,
    onBlockSelectionChange: (blockId: String, start: Int, end: Int) -> Unit,
    onSelectBlockType: (BlockType) -> Unit,
    onToggleInlineStyle: (InlineStyle) -> Unit,
    onAddBlock: () -> Unit,
    onRemoveBlock: (String) -> Unit,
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
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TitleInputField(
                        title = uiState.title,
                        onTitleChange = onTitleChange
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    uiState.blocks.forEach { block ->
                        RichTextBlockItem(
                            block = block,
                            isActive = block.id == uiState.activeBlockId,
                            canRemove = uiState.blocks.size > 1,
                            activeSelectionStart = if (block.id == uiState.activeBlockId) {
                                uiState.activeSelectionStart
                            } else {
                                0
                            },
                            activeSelectionEnd = if (block.id == uiState.activeBlockId) {
                                uiState.activeSelectionEnd
                            } else {
                                0
                            },
                            onTextChange = { text, start, end ->
                                onBlockTextChange(block.id, text, start, end)
                            },
                            onSelectionChange = { start, end ->
                                onBlockSelectionChange(block.id, start, end)
                            },
                            onRemove = { onRemoveBlock(block.id) }
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    OutlinedButton(
                        onClick = onAddBlock,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.cd_add_block),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.editor_add_block),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(32.dp))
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
                innerTextField()
            }
        }
    )
}

@Composable
private fun RichTextBlockItem(
    block: Block,
    isActive: Boolean,
    canRemove: Boolean,
    activeSelectionStart: Int,
    activeSelectionEnd: Int,
    onTextChange: (newText: String, start: Int, end: Int) -> Unit,
    onSelectionChange: (start: Int, end: Int) -> Unit,
    onRemove: () -> Unit
) {
    val annotated = remember(block.spans) { BlockSpanMapper.toAnnotatedString(block.spans) }
    val blockTextStyle = BlockSpanMapper.toTextStyle(block.type, MaterialTheme.typography).copy(
        color = MaterialTheme.colorScheme.onBackground
    )

    var localSelection by remember(block.id) {
        mutableStateOf(
            TextRange(
                activeSelectionStart.coerceIn(0, annotated.length),
                activeSelectionEnd.coerceIn(0, annotated.length)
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

    val placeholderText = if (block.type == BlockType.BODY) {
        stringResource(R.string.editor_block_placeholder)
    } else {
        stringResource(R.string.editor_heading_placeholder)
    }

    val containerColor = if (isActive) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.background
    }
    val borderStroke = if (isActive) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    } else {
        null
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = containerColor,
        shape = RoundedCornerShape(12.dp),
        border = borderStroke
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.Top
        ) {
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
                textStyle = blockTextStyle,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 36.dp)
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            onSelectionChange(clampedSelection.start, clampedSelection.end)
                        }
                    },
                decorationBox = { innerTextField ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (annotated.text.isEmpty()) {
                            Text(
                                text = placeholderText,
                                style = blockTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            )
                        }
                        innerTextField()
                    }
                }
            )

            if (canRemove && isActive) {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_remove_block),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private val SampleEditorBlocks = listOf(
    Block(
        id = "blk_1",
        type = BlockType.H1,
        spans = listOf(TextSpan("Sprint 1 Kickoff"))
    ),
    Block(
        id = "blk_2",
        type = BlockType.H2,
        spans = listOf(TextSpan("Key Decisions"))
    ),
    Block(
        id = "blk_3",
        type = BlockType.BODY,
        spans = listOf(
            TextSpan("Use "),
            TextSpan("Structured JSON Blocks", listOf(InlineStyle.BOLD, InlineStyle.UNDERLINE)),
            TextSpan(" so Android and Web stay "),
            TextSpan("effortlessly in sync", listOf(InlineStyle.ITALIC)),
            TextSpan(".")
        )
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
                activeBlockId = "blk_3",
                activeTypingStyles = setOf(InlineStyle.BOLD, InlineStyle.UNDERLINE),
                saveStatus = EditorSaveStatus.SAVED
            ),
            onNavigateBack = {},
            onDeleteNote = {},
            onTitleChange = {},
            onBlockTextChange = { _, _, _, _ -> },
            onBlockSelectionChange = { _, _, _ -> },
            onSelectBlockType = {},
            onToggleInlineStyle = {},
            onAddBlock = {},
            onRemoveBlock = {}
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
                activeBlockId = "blk_1",
                activeTypingStyles = setOf(InlineStyle.ITALIC),
                saveStatus = EditorSaveStatus.SAVING
            ),
            onNavigateBack = {},
            onDeleteNote = {},
            onTitleChange = {},
            onBlockTextChange = { _, _, _, _ -> },
            onBlockSelectionChange = { _, _, _ -> },
            onSelectBlockType = {},
            onToggleInlineStyle = {},
            onAddBlock = {},
            onRemoveBlock = {}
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
            onBlockTextChange = { _, _, _, _ -> },
            onBlockSelectionChange = { _, _, _ -> },
            onSelectBlockType = {},
            onToggleInlineStyle = {},
            onAddBlock = {},
            onRemoveBlock = {}
        )
    }
}
