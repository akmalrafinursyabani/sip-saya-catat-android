package id.arafindev.sipsayacatat.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import id.arafindev.sipsayacatat.R
import id.arafindev.sipsayacatat.domain.model.ApiFailure
import id.arafindev.sipsayacatat.domain.model.AuthSession
import id.arafindev.sipsayacatat.domain.model.AuthUser
import id.arafindev.sipsayacatat.domain.model.RecoveryActionType
import id.arafindev.sipsayacatat.domain.model.ThemeMode
import id.arafindev.sipsayacatat.domain.util.NoteDateFormatter
import id.arafindev.sipsayacatat.ui.auth.AccountStatusMessage
import id.arafindev.sipsayacatat.ui.components.FriendlyStateBanner
import id.arafindev.sipsayacatat.ui.components.toLocalizedCopy
import id.arafindev.sipsayacatat.ui.sync.SyncBannerType
import id.arafindev.sipsayacatat.ui.sync.SyncUiState
import id.arafindev.sipsayacatat.ui.theme.SipSayaCatatTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    currentLanguageTag: String,
    authSession: AuthSession?,
    syncUiState: SyncUiState,
    accountStatusMessage: AccountStatusMessage?,
    accountApiError: ApiFailure?,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onOpenSignIn: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    unsyncedSignOutCount: Int? = null,
    isSyncingBeforeSignOut: Boolean = false,
    onSyncAndSignOut: () -> Unit = {},
    onConfirmSignOutAnyway: () -> Unit = {},
    onDismissSignOutWarning: () -> Unit = {}
) {
    val isIndonesian = currentLanguageTag.startsWith("in", ignoreCase = true) ||
        currentLanguageTag.startsWith("id", ignoreCase = true)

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
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() }
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SettingsCard(
                title = stringResource(R.string.settings_appearance_title),
                subtitle = stringResource(R.string.settings_appearance_subtitle)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsOptionChip(
                        label = stringResource(R.string.theme_system),
                        selected = themeMode == ThemeMode.SYSTEM,
                        onClick = { onSelectThemeMode(ThemeMode.SYSTEM) },
                        modifier = Modifier.weight(1f)
                    )
                    SettingsOptionChip(
                        label = stringResource(R.string.theme_light),
                        selected = themeMode == ThemeMode.LIGHT,
                        onClick = { onSelectThemeMode(ThemeMode.LIGHT) },
                        modifier = Modifier.weight(1f)
                    )
                    SettingsOptionChip(
                        label = stringResource(R.string.theme_dark),
                        selected = themeMode == ThemeMode.DARK,
                        onClick = { onSelectThemeMode(ThemeMode.DARK) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            SettingsCard(
                title = stringResource(R.string.settings_language_title),
                subtitle = stringResource(R.string.settings_language_subtitle)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsOptionChip(
                        label = stringResource(R.string.language_english_full),
                        selected = !isIndonesian,
                        onClick = { onSelectLanguage("en") },
                        modifier = Modifier.weight(1f)
                    )
                    SettingsOptionChip(
                        label = stringResource(R.string.language_indonesian_full),
                        selected = isIndonesian,
                        onClick = { onSelectLanguage("in") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            SettingsCard(
                title = stringResource(R.string.settings_sync_title),
                subtitle = if (authSession != null) {
                    stringResource(R.string.settings_sync_signed_in_subtitle, authSession.user.email)
                } else {
                    stringResource(R.string.settings_sync_guest_body)
                }
            ) {
                val activeError = syncUiState.syncError ?: accountApiError
                if (activeError != null) {
                    val copy = activeError.toLocalizedCopy()
                    FriendlyStateBanner(
                        title = copy.titleRes?.let { stringResource(it) },
                        message = stringResource(copy.bodyRes),
                        actionLabel = copy.actionLabelRes?.let { stringResource(it) },
                        onActionClick = copy.actionLabelRes?.let {
                            {
                                when (activeError.action) {
                                    RecoveryActionType.SIGN_IN -> onOpenSignIn()
                                    else -> onSyncNow()
                                }
                            }
                        },
                        isError = true
                    )
                } else if (syncUiState.bannerType != null) {
                    val syncMessageRes = when (syncUiState.bannerType) {
                        SyncBannerType.INITIAL_UPLOAD_COMPLETE -> R.string.status_sync_initial_upload
                        SyncBannerType.ALL_CAUGHT_UP -> R.string.status_sync_success
                    }
                    FriendlyStateBanner(message = stringResource(syncMessageRes))
                } else if (accountStatusMessage != null) {
                    val statusRes = when (accountStatusMessage) {
                        AccountStatusMessage.SESSION_VERIFIED -> R.string.settings_sync_verified_message
                        AccountStatusMessage.SIGNED_OUT -> R.string.settings_sync_signed_out_message
                    }
                    FriendlyStateBanner(message = stringResource(statusRes))
                }

                if (authSession == null) {
                    Button(
                        onClick = onOpenSignIn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_sign_in_to_sync),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                } else {
                    val lastSyncedRaw = syncUiState.lastSyncedAt ?: authSession.lastSyncedAt
                    val syncSubtitle = if (lastSyncedRaw != null) {
                        stringResource(
                            R.string.settings_sync_last_synced,
                            NoteDateFormatter.format(lastSyncedRaw, currentLanguageTag)
                        )
                    } else {
                        stringResource(R.string.settings_sync_not_synced_yet)
                    }
                    Text(
                        text = syncSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onSyncNow,
                            enabled = !syncUiState.isSyncing,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            if (syncUiState.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.status_sync_in_progress),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.action_sync_now),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            enabled = !syncUiState.isSyncing && !isSyncingBeforeSignOut,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_sync_sign_out),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }

    if (unsyncedSignOutCount != null) {
        val hasUnsynced = unsyncedSignOutCount > 0
        AlertDialog(
            onDismissRequest = onDismissSignOutWarning,
            properties = DialogProperties(
                dismissOnBackPress = !isSyncingBeforeSignOut,
                dismissOnClickOutside = false
            ),
            title = {
                Text(
                    text = stringResource(
                        if (hasUnsynced) R.string.sign_out_unsynced_title else R.string.sign_out_confirm_title
                    ),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = if (hasUnsynced) {
                        stringResource(R.string.sign_out_unsynced_body, unsyncedSignOutCount)
                    } else {
                        stringResource(R.string.sign_out_confirm_body)
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                if (hasUnsynced) {
                    Button(
                        onClick = onSyncAndSignOut,
                        enabled = !isSyncingBeforeSignOut,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        if (isSyncingBeforeSignOut) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = stringResource(R.string.action_sync_and_sign_out),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onConfirmSignOutAnyway,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_sync_sign_out),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = onDismissSignOutWarning,
                        enabled = !isSyncingBeforeSignOut,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    if (hasUnsynced) {
                        TextButton(
                            onClick = onConfirmSignOutAnyway,
                            enabled = !isSyncingBeforeSignOut,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.action_sign_out_anyway),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(title: String, subtitle: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            content()
        }
    }
}

@Composable
private fun SettingsOptionChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
            selectedBorderColor = MaterialTheme.colorScheme.primary
        ),
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge
            )
        },
        modifier = modifier.defaultMinSize(minHeight = 48.dp)
    )
}

@Preview(showBackground = true, name = "Settings — Light (Guest)")
@Composable
private fun SettingsLightPreview() {
    SipSayaCatatTheme(darkTheme = false) {
        SettingsScreen(
            themeMode = ThemeMode.SYSTEM,
            currentLanguageTag = "en",
            authSession = null,
            syncUiState = SyncUiState(),
            accountStatusMessage = null,
            accountApiError = null,
            onSelectThemeMode = {},
            onSelectLanguage = {},
            onOpenSignIn = {},
            onSyncNow = {},
            onSignOut = {}
        )
    }
}

@Preview(showBackground = true, name = "Settings — Dark (Signed In)")
@Composable
private fun SettingsDarkPreview() {
    SipSayaCatatTheme(darkTheme = true) {
        SettingsScreen(
            themeMode = ThemeMode.DARK,
            currentLanguageTag = "in",
            authSession = AuthSession(
                token = "preview",
                user = AuthUser(
                    id = "user-1",
                    email = "akmal@example.com",
                    createdAt = "2026-12-14T00:00:00.000Z"
                ),
                lastSyncedAt = "2026-12-14T09:00:00.000Z"
            ),
            syncUiState = SyncUiState(
                lastSyncedAt = "2026-12-14T09:00:00.000Z",
                bannerType = SyncBannerType.ALL_CAUGHT_UP
            ),
            accountStatusMessage = null,
            accountApiError = null,
            onSelectThemeMode = {},
            onSelectLanguage = {},
            onOpenSignIn = {},
            onSyncNow = {},
            onSignOut = {}
        )
    }
}
