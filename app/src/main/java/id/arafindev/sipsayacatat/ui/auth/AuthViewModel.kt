package id.arafindev.sipsayacatat.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.arafindev.sipsayacatat.data.remote.AppLogger
import id.arafindev.sipsayacatat.data.remote.LogTags
import id.arafindev.sipsayacatat.data.remote.NoOpAppLogger
import id.arafindev.sipsayacatat.domain.model.ApiFailure
import id.arafindev.sipsayacatat.domain.model.AppResult
import id.arafindev.sipsayacatat.domain.model.AuthSession
import id.arafindev.sipsayacatat.domain.model.SyncSummary
import id.arafindev.sipsayacatat.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthMode {
    SIGN_IN,
    REGISTER
}

enum class AuthFieldError {
    INVALID_EMAIL,
    PASSWORD_REQUIRED,
    PASSWORD_TOO_SHORT
}

enum class AccountStatusMessage {
    SESSION_VERIFIED,
    SIGNED_OUT
}

data class AuthUiState(
    val mode: AuthMode = AuthMode.SIGN_IN,
    val email: String = "",
    val password: String = "",
    val isSubmitting: Boolean = false,
    val isCheckingSession: Boolean = false,
    val unsyncedSignOutCount: Int? = null,
    val isSyncingBeforeSignOut: Boolean = false,
    val emailError: AuthFieldError? = null,
    val passwordError: AuthFieldError? = null,
    val apiError: ApiFailure? = null,
    val statusMessage: AccountStatusMessage? = null,
    val authSucceededEvent: Boolean = false
)

class AuthViewModel(private val authRepository: AuthRepository, private val logger: AppLogger = NoOpAppLogger) :
    ViewModel() {

    val session: StateFlow<AuthSession?> = authRepository.session.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null
    )

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun selectMode(mode: AuthMode) {
        _uiState.update { state ->
            state.copy(
                mode = mode,
                emailError = null,
                passwordError = null,
                apiError = null
            )
        }
    }

    fun onEmailChanged(email: String) {
        _uiState.update { state ->
            state.copy(
                email = email,
                emailError = null,
                apiError = null
            )
        }
    }

    fun onPasswordChanged(password: String) {
        _uiState.update { state ->
            state.copy(
                password = password,
                passwordError = null,
                apiError = null
            )
        }
    }

    fun submit() {
        val current = _uiState.value
        if (current.isSubmitting) return

        val trimmedEmail = current.email.trim()
        val emailError = if (!isValidEmail(trimmedEmail)) AuthFieldError.INVALID_EMAIL else null
        val passwordError = when {
            current.mode == AuthMode.REGISTER && current.password.length < MIN_PASSWORD_LENGTH ->
                AuthFieldError.PASSWORD_TOO_SHORT
            current.mode == AuthMode.SIGN_IN && current.password.isEmpty() ->
                AuthFieldError.PASSWORD_REQUIRED
            else -> null
        }

        if (emailError != null || passwordError != null) {
            logger.d(
                LogTags.AUTH,
                "Client validation blocked ${current.mode} (emailError=$emailError, passwordError=$passwordError)"
            )
            _uiState.update { it.copy(emailError = emailError, passwordError = passwordError) }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    emailError = null,
                    passwordError = null,
                    apiError = null,
                    statusMessage = null
                )
            }

            val result = when (current.mode) {
                AuthMode.SIGN_IN -> authRepository.login(trimmedEmail, current.password)
                AuthMode.REGISTER -> authRepository.register(trimmedEmail, current.password)
            }

            when (result) {
                is AppResult.Success -> {
                    logger.d(LogTags.AUTH, "Auth flow ${current.mode} completed cleanly")
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            password = "",
                            apiError = null,
                            statusMessage = AccountStatusMessage.SESSION_VERIFIED,
                            authSucceededEvent = true
                        )
                    }
                }
                is AppResult.Failure -> {
                    logger.w(LogTags.AUTH, "Auth flow ${current.mode} failed with kind=${result.error.kind}")
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            apiError = result.error
                        )
                    }
                }
            }
        }
    }

    fun verifySession() {
        if (_uiState.value.isCheckingSession) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCheckingSession = true,
                    apiError = null,
                    statusMessage = null
                )
            }
            when (val result = authRepository.refreshCurrentUser()) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isCheckingSession = false,
                            statusMessage = AccountStatusMessage.SESSION_VERIFIED
                        )
                    }
                }
                is AppResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isCheckingSession = false,
                            apiError = result.error
                        )
                    }
                }
            }
        }
    }

    fun requestSignOut() {
        viewModelScope.launch {
            val unsyncedCount = authRepository.countUnsyncedNotes()
            if (unsyncedCount > 0) {
                logger.d(
                    LogTags.AUTH,
                    "Sign-out paused: found $unsyncedCount unsynced note(s), prompting user"
                )
                _uiState.update {
                    it.copy(
                        unsyncedSignOutCount = unsyncedCount,
                        apiError = null
                    )
                }
            } else {
                performSignOut()
            }
        }
    }

    fun dismissSignOutWarning() {
        if (_uiState.value.isSyncingBeforeSignOut) return
        _uiState.update { it.copy(unsyncedSignOutCount = null) }
    }

    fun confirmSyncAndSignOut(syncAction: suspend () -> AppResult<SyncSummary>) {
        if (_uiState.value.isSyncingBeforeSignOut) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingBeforeSignOut = true, apiError = null) }
            when (val result = syncAction()) {
                is AppResult.Success -> {
                    logger.d(LogTags.AUTH, "Pre-sign-out sync succeeded; proceeding with clean sign-out")
                    performSignOut()
                }
                is AppResult.Failure -> {
                    logger.w(
                        LogTags.AUTH,
                        "Pre-sign-out sync failed (kind=${result.error.kind}); keeping user signed in"
                    )
                    _uiState.update {
                        it.copy(
                            isSyncingBeforeSignOut = false,
                            unsyncedSignOutCount = null,
                            apiError = result.error
                        )
                    }
                }
            }
        }
    }

    fun confirmSignOutAnyway() {
        if (_uiState.value.isSyncingBeforeSignOut) return
        viewModelScope.launch {
            performSignOut()
        }
    }

    fun signOut() {
        viewModelScope.launch {
            performSignOut()
        }
    }

    private suspend fun performSignOut() {
        authRepository.signOut()
        _uiState.update {
            it.copy(
                password = "",
                unsyncedSignOutCount = null,
                isSyncingBeforeSignOut = false,
                apiError = null,
                statusMessage = AccountStatusMessage.SIGNED_OUT
            )
        }
    }

    fun consumeAuthSucceededEvent() {
        _uiState.update { it.copy(authSucceededEvent = false) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(apiError = null, statusMessage = null) }
    }

    class Factory(private val authRepository: AuthRepository, private val logger: AppLogger = NoOpAppLogger) :
        ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(AuthViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return AuthViewModel(authRepository = authRepository, logger = logger) as T
        }
    }

    companion object {
        private const val MIN_PASSWORD_LENGTH = 8
        private val EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

        fun isValidEmail(email: String): Boolean =
            email.isNotBlank() && email.length <= 254 && EMAIL_REGEX.matches(email)
    }
}
