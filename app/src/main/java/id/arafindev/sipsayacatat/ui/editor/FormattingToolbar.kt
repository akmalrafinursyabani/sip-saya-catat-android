package id.arafindev.sipsayacatat.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import id.arafindev.sipsayacatat.R
import id.arafindev.sipsayacatat.domain.model.BlockType
import id.arafindev.sipsayacatat.domain.model.InlineStyle
import id.arafindev.sipsayacatat.ui.theme.SipSayaCatatTheme

/**
 * Sticky bottom rich-text formatting toolbar pinned above the software keyboard (`imePadding`).
 * Groups Headings/Body, Inline styles (B/I/U), and Lists (`•`, `1.`, `a.`) in a smooth scrollable
 * bar where every control meets 48dp touch height and localized A11y semantics.
 */
@Composable
fun FormattingToolbar(
    activeBlockType: BlockType,
    activeInlineStyles: Set<InlineStyle>,
    onSelectBlockType: (BlockType) -> Unit,
    onToggleInlineStyle: (InlineStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FormatChipButton(
                    label = stringResource(R.string.format_heading_1),
                    description = stringResource(R.string.cd_format_heading_1),
                    isSelected = activeBlockType == BlockType.H1,
                    onClick = { onSelectBlockType(BlockType.H1) }
                )
                FormatChipButton(
                    label = stringResource(R.string.format_heading_2),
                    description = stringResource(R.string.cd_format_heading_2),
                    isSelected = activeBlockType == BlockType.H2,
                    onClick = { onSelectBlockType(BlockType.H2) }
                )
                FormatChipButton(
                    label = stringResource(R.string.format_heading_3),
                    description = stringResource(R.string.cd_format_heading_3),
                    isSelected = activeBlockType == BlockType.H3,
                    onClick = { onSelectBlockType(BlockType.H3) }
                )
                FormatChipButton(
                    label = stringResource(R.string.format_body),
                    description = stringResource(R.string.cd_format_body),
                    isSelected = activeBlockType == BlockType.BODY,
                    onClick = { onSelectBlockType(BlockType.BODY) }
                )

                ToolbarDivider()

                FormatChipButton(
                    label = stringResource(R.string.format_bold),
                    description = stringResource(R.string.cd_format_bold),
                    isSelected = InlineStyle.BOLD in activeInlineStyles,
                    fontWeight = FontWeight.Bold,
                    onClick = { onToggleInlineStyle(InlineStyle.BOLD) }
                )
                FormatChipButton(
                    label = stringResource(R.string.format_italic),
                    description = stringResource(R.string.cd_format_italic),
                    isSelected = InlineStyle.ITALIC in activeInlineStyles,
                    fontStyle = FontStyle.Italic,
                    onClick = { onToggleInlineStyle(InlineStyle.ITALIC) }
                )
                FormatChipButton(
                    label = stringResource(R.string.format_underline),
                    description = stringResource(R.string.cd_format_underline),
                    isSelected = InlineStyle.UNDERLINE in activeInlineStyles,
                    textDecoration = TextDecoration.Underline,
                    onClick = { onToggleInlineStyle(InlineStyle.UNDERLINE) }
                )

                ToolbarDivider()

                FormatChipButton(
                    label = stringResource(R.string.format_bullet_list),
                    description = stringResource(R.string.cd_format_bullet_list),
                    isSelected = activeBlockType == BlockType.BULLET_LIST,
                    fontWeight = FontWeight.Bold,
                    onClick = { onSelectBlockType(BlockType.BULLET_LIST) }
                )
                FormatChipButton(
                    label = stringResource(R.string.format_numbered_list),
                    description = stringResource(R.string.cd_format_numbered_list),
                    isSelected = activeBlockType == BlockType.NUMBERED_LIST,
                    onClick = { onSelectBlockType(BlockType.NUMBERED_LIST) }
                )
                FormatChipButton(
                    label = stringResource(R.string.format_alpha_list),
                    description = stringResource(R.string.cd_format_alpha_list),
                    isSelected = activeBlockType == BlockType.ALPHA_LIST,
                    onClick = { onSelectBlockType(BlockType.ALPHA_LIST) }
                )
            }
        }
    }
}

@Composable
private fun ToolbarDivider() {
    VerticalDivider(
        modifier = Modifier
            .height(26.dp)
            .padding(horizontal = 2.dp),
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

@Composable
private fun FormatChipButton(
    label: String,
    description: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.SemiBold,
    fontStyle: FontStyle = FontStyle.Normal,
    textDecoration: TextDecoration = TextDecoration.None
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    }
    val contentColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val borderStroke = if (isSelected) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }

    Surface(
        onClick = onClick,
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(10.dp),
        border = borderStroke,
        modifier = modifier
            .defaultMinSize(minWidth = 44.dp, minHeight = 48.dp)
            .semantics {
                role = Role.Button
                selected = isSelected
                contentDescription = description
            }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                maxLines = 1,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = fontWeight,
                    fontStyle = fontStyle,
                    textDecoration = textDecoration
                )
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 420, name = "Formatting Toolbar — Light")
@Composable
private fun FormattingToolbarLightPreview() {
    SipSayaCatatTheme(darkTheme = false) {
        FormattingToolbar(
            activeBlockType = BlockType.ALPHA_LIST,
            activeInlineStyles = setOf(InlineStyle.BOLD, InlineStyle.UNDERLINE),
            onSelectBlockType = {},
            onToggleInlineStyle = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 420, name = "Formatting Toolbar — Dark")
@Composable
private fun FormattingToolbarDarkPreview() {
    SipSayaCatatTheme(darkTheme = true) {
        FormattingToolbar(
            activeBlockType = BlockType.NUMBERED_LIST,
            activeInlineStyles = setOf(InlineStyle.ITALIC),
            onSelectBlockType = {},
            onToggleInlineStyle = {}
        )
    }
}
