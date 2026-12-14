package id.arafindev.sipsayacatat.ui.editor

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import id.arafindev.sipsayacatat.R
import id.arafindev.sipsayacatat.ui.theme.SipSayaCatatTheme

object DeleteDialogTestTags {
    const val DIALOG = "delete_confirmation_dialog"
    const val CONFIRM_BUTTON = "delete_confirm_button"
    const val CANCEL_BUTTON = "delete_cancel_button"
}

/**
 * Destructive delete confirmation dialog with a 3-second left-to-right danger fill countdown:
 * - Starts muted/disabled and smoothly sweeps active danger color from left to right in sync
 *   with the remaining countdown duration.
 * - Dismissible via Cancel or the system Back button (`dismissOnBackPress = true`), while
 *   ignoring accidental taps outside (`dismissOnClickOutside = false`).
 */
@Composable
fun DeleteNoteConfirmationDialog(
    isGuestMode: Boolean,
    countdownRemainingMs: Long,
    countdownTotalMs: Long,
    isConfirmEnabled: Boolean,
    isDeleting: Boolean,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val safeTotalMs = countdownTotalMs.coerceAtLeast(1L)
    val clampedRemainingMs = countdownRemainingMs.coerceIn(0L, safeTotalMs)
    val initialProgress = if (isConfirmEnabled || clampedRemainingMs <= 0L) {
        1f
    } else {
        (1f - clampedRemainingMs.toFloat() / safeTotalMs.toFloat()).coerceIn(0f, 1f)
    }

    val fillProgress = remember { Animatable(initialProgress) }

    LaunchedEffect(Unit) {
        if (clampedRemainingMs > 0L) {
            fillProgress.snapTo(initialProgress)
            fillProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = clampedRemainingMs.toInt(),
                    easing = LinearEasing
                )
            )
        } else {
            fillProgress.snapTo(1f)
        }
    }

    val countdownSeconds = ((clampedRemainingMs + 999L) / 1000L).toInt().coerceAtLeast(0)
    val confirmLabel = if (isConfirmEnabled) {
        stringResource(R.string.action_delete)
    } else {
        stringResource(R.string.action_delete_countdown, countdownSeconds.coerceAtLeast(1))
    }
    val lockedAnnouncement = stringResource(
        R.string.cd_delete_countdown_locked,
        countdownSeconds.coerceAtLeast(1)
    )

    AlertDialog(
        modifier = Modifier.testTag(DeleteDialogTestTags.DIALOG),
        onDismissRequest = {
            if (!isDeleting) {
                onDismiss()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !isDeleting,
            dismissOnClickOutside = false
        ),
        title = {
            Text(
                text = stringResource(R.string.delete_confirm_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = stringResource(
                    if (isGuestMode) {
                        R.string.delete_confirm_body_local
                    } else {
                        R.string.delete_confirm_body_synced
                    }
                ),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            AnimatedDangerConfirmButton(
                label = confirmLabel,
                lockedDescription = if (isConfirmEnabled) null else lockedAnnouncement,
                fillFraction = if (isConfirmEnabled) 1f else fillProgress.value,
                enabled = isConfirmEnabled,
                onClick = onConfirmDelete
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isDeleting,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag(DeleteDialogTestTags.CANCEL_BUTTON)
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    )
}

@Composable
private fun AnimatedDangerConfirmButton(
    label: String,
    lockedDescription: String?,
    fillFraction: Float,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    val clampedFill = fillFraction.coerceIn(0f, 1f)
    val mutedBackground = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
    val mutedText = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
    val mutedBorder = MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
    val activeBackground = MaterialTheme.colorScheme.error
    val activeText = MaterialTheme.colorScheme.onError
    val borderColor = if (enabled) activeBackground else mutedBorder

    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 104.dp, minHeight = 48.dp)
            .clip(shape)
            .border(BorderStroke(1.dp, borderColor), shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .semantics {
                if (lockedDescription != null) {
                    contentDescription = lockedDescription
                }
            }
            .testTag(DeleteDialogTestTags.CONFIRM_BUTTON),
        contentAlignment = Alignment.Center
    ) {
        // Layer 1: Muted / dulled danger state (visible to the right of the fill wave)
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(mutedBackground)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = mutedText,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
        )

        // Layer 2: Active danger fill sweeping smoothly left-to-right with crisp onError text
        if (clampedFill > 0f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawWithContent {
                        clipRect(right = size.width * clampedFill) {
                            this@drawWithContent.drawContent()
                        }
                    }
                    .background(activeBackground),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = activeText,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Delete Dialog — Countdown 50% (Light)")
@Composable
private fun DeleteDialogCountdownLightPreview() {
    SipSayaCatatTheme(darkTheme = false) {
        DeleteNoteConfirmationDialog(
            isGuestMode = false,
            countdownRemainingMs = 1_500L,
            countdownTotalMs = 3_000L,
            isConfirmEnabled = false,
            isDeleting = false,
            onConfirmDelete = {},
            onDismiss = {}
        )
    }
}

@Preview(showBackground = true, name = "Delete Dialog — Unlocked Ready (Dark)")
@Composable
private fun DeleteDialogUnlockedDarkPreview() {
    SipSayaCatatTheme(darkTheme = true) {
        DeleteNoteConfirmationDialog(
            isGuestMode = true,
            countdownRemainingMs = 0L,
            countdownTotalMs = 3_000L,
            isConfirmEnabled = true,
            isDeleting = false,
            onConfirmDelete = {},
            onDismiss = {}
        )
    }
}
