package id.arafindev.sipsayacatat.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.arafindev.sipsayacatat.R
import id.arafindev.sipsayacatat.domain.model.ApiErrorKind
import id.arafindev.sipsayacatat.domain.model.ApiFailure
import id.arafindev.sipsayacatat.domain.model.RecoveryActionType
import id.arafindev.sipsayacatat.ui.components.FriendlyStateBanner
import id.arafindev.sipsayacatat.ui.components.toLocalizedCopy
import id.arafindev.sipsayacatat.ui.theme.SipSayaCatatTheme

@Composable
fun SignInScreen(
    viewModel: AuthViewModel,
    onNavigateBack: () -> Unit,
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.authSucceededEvent) {
        if (uiState.authSucceededEvent) {
            viewModel.consumeAuthSucceededEvent()
            onAuthSuccess()
        }
    }

    SignInContent(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSelectMode = viewModel::selectMode,
        onEmailChanged = viewModel::onEmailChanged,
        onPasswordChanged = viewModel::onPasswordChanged,
        onSubmit = viewModel::submit,
        onErrorAction = { failure ->
            when {
                failure.kind == ApiErrorKind.EMAIL_ALREADY_EXISTS ||
                    failure.action == RecoveryActionType.SIGN_IN -> viewModel.selectMode(AuthMode.SIGN_IN)
                failure.action == RecoveryActionType.RETRY -> viewModel.submit()
                else -> viewModel.clearFeedback()
            }
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignInContent(
    uiState: AuthUiState,
    onNavigateBack: () -> Unit,
    onSelectMode: (AuthMode) -> Unit,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onErrorAction: (ApiFailure) -> Unit,
    modifier: Modifier = Modifier
) {
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    val screenTitle = if (uiState.mode == AuthMode.SIGN_IN) {
        stringResource(R.string.auth_title_sign_in)
    } else {
        stringResource(R.string.auth_title_register)
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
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
                    Text(
                        text = screenTitle,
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
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.auth_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AuthModeChip(
                    label = stringResource(R.string.auth_tab_sign_in),
                    selected = uiState.mode == AuthMode.SIGN_IN,
                    enabled = !uiState.isSubmitting,
                    onClick = { onSelectMode(AuthMode.SIGN_IN) },
                    modifier = Modifier.weight(1f)
                )
                AuthModeChip(
                    label = stringResource(R.string.auth_tab_register),
                    selected = uiState.mode == AuthMode.REGISTER,
                    enabled = !uiState.isSubmitting,
                    onClick = { onSelectMode(AuthMode.REGISTER) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (uiState.apiError != null) {
                val copy = uiState.apiError.toLocalizedCopy()
                FriendlyStateBanner(
                    title = copy.titleRes?.let { stringResource(it) },
                    message = stringResource(copy.bodyRes),
                    actionLabel = copy.actionLabelRes?.let { stringResource(it) },
                    onActionClick = copy.actionLabelRes?.let { { onErrorAction(uiState.apiError) } },
                    isError = true
                )
            }

            OutlinedTextField(
                value = uiState.email,
                onValueChange = onEmailChanged,
                enabled = !uiState.isSubmitting,
                singleLine = true,
                label = { Text(stringResource(R.string.auth_email_label)) },
                placeholder = { Text(stringResource(R.string.auth_email_placeholder)) },
                isError = uiState.emailError != null,
                supportingText = uiState.emailError?.let {
                    { Text(stringResource(R.string.auth_validation_email)) }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = uiState.password,
                onValueChange = onPasswordChanged,
                enabled = !uiState.isSubmitting,
                singleLine = true,
                label = { Text(stringResource(R.string.auth_password_label)) },
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            painter = painterResource(
                                id = if (passwordVisible) {
                                    R.drawable.ic_visibility_off_24
                                } else {
                                    R.drawable.ic_visibility_24
                                }
                            ),
                            contentDescription = if (passwordVisible) {
                                stringResource(R.string.auth_hide_password)
                            } else {
                                stringResource(R.string.auth_show_password)
                            },
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                isError = uiState.passwordError != null,
                supportingText = {
                    when (uiState.passwordError) {
                        AuthFieldError.PASSWORD_REQUIRED ->
                            Text(stringResource(R.string.auth_validation_password_required))
                        AuthFieldError.PASSWORD_TOO_SHORT ->
                            Text(stringResource(R.string.auth_validation_password_min))
                        else -> if (uiState.mode == AuthMode.REGISTER) {
                            Text(stringResource(R.string.auth_password_hint_register))
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = onSubmit,
                enabled = !uiState.isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
            ) {
                if (uiState.isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (uiState.mode == AuthMode.SIGN_IN) {
                            stringResource(R.string.auth_loading_sign_in)
                        } else {
                            stringResource(R.string.auth_loading_register)
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                } else {
                    Text(
                        text = if (uiState.mode == AuthMode.SIGN_IN) {
                            stringResource(R.string.auth_submit_sign_in)
                        } else {
                            stringResource(R.string.auth_submit_register)
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onNavigateBack,
                    enabled = !uiState.isSubmitting,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(
                        text = stringResource(R.string.auth_continue_guest),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AuthModeChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        enabled = enabled,
        onClick = onClick,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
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

@Preview(showBackground = true, name = "Sign In — Light")
@Composable
private fun SignInLightPreview() {
    SipSayaCatatTheme(darkTheme = false) {
        SignInContent(
            uiState = AuthUiState(email = "akmal@example.com"),
            onNavigateBack = {},
            onSelectMode = {},
            onEmailChanged = {},
            onPasswordChanged = {},
            onSubmit = {},
            onErrorAction = {}
        )
    }
}

@Preview(showBackground = true, name = "Register — Conflict Error Dark")
@Composable
private fun RegisterConflictDarkPreview() {
    SipSayaCatatTheme(darkTheme = true) {
        SignInContent(
            uiState = AuthUiState(
                mode = AuthMode.REGISTER,
                email = "akmal@example.com",
                apiError = ApiFailure(
                    kind = ApiErrorKind.EMAIL_ALREADY_EXISTS,
                    action = RecoveryActionType.SIGN_IN
                )
            ),
            onNavigateBack = {},
            onSelectMode = {},
            onEmailChanged = {},
            onPasswordChanged = {},
            onSubmit = {},
            onErrorAction = {}
        )
    }
}
