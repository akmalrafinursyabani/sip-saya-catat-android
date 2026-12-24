package id.arafindev.sipsayacatat.ui.sync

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
import id.arafindev.sipsayacatat.domain.repository.NoteSyncRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SyncBannerType {
    ALL_CAUGHT_UP,
    INITIAL_UPLOAD_COMPLETE
}

data class SyncUiState(
    val isSyncing: Boolean = false,
    val lastSyncedAt: String? = null,
    val lastSummary: SyncSummary? = null,
    val bannerType: SyncBannerType? = null,
    val syncError: ApiFailure? = null
)

sealed interface SyncUiEvent {
    data class NewNoteSynced(val noteId: String, val count: Int) : SyncUiEvent
}

class SyncViewModel(
    private val syncRepository: NoteSyncRepository,
    private val logger: AppLogger = NoOpAppLogger,
    private val mutationSyncDebounceMs: Long = DEFAULT_MUTATION_DEBOUNCE_MS
) : ViewModel() {

    private val _uiState = MutableStateFlow(SyncUiState())
    val uiState: StateFlow<SyncUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<SyncUiEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<SyncUiEvent> = _events.asSharedFlow()

    private var lastObservedSessionUserId: String? = null
    private var isSignedIn: Boolean = false
    private var debouncedSyncJob: Job? = null

    fun onSessionChanged(session: AuthSession?) {
        isSignedIn = session != null
        _uiState.update { it.copy(lastSyncedAt = session?.lastSyncedAt) }

        if (session == null) {
            lastObservedSessionUserId = null
            debouncedSyncJob?.cancel()
            _uiState.update {
                it.copy(
                    isSyncing = false,
                    bannerType = null,
                    syncError = null,
                    lastSummary = null
                )
            }
            return
        }

        val isFreshLogin = lastObservedSessionUserId != session.user.id
        lastObservedSessionUserId = session.user.id

        if (isFreshLogin) {
            logger.d(
                LogTags.SYNC,
                "Session activated for userId=${session.user.id}; launching automatic sync"
            )
            syncNow(showSuccessBanner = session.lastSyncedAt == null)
        }
    }

    fun onAppResumed() {
        if (!isSignedIn || _uiState.value.isSyncing) return
        logger.d(LogTags.SYNC, "App resumed while signed in; running quiet delta sync")
        syncNow(showSuccessBanner = false)
    }

    fun onForegroundPollTick() {
        if (!isSignedIn || _uiState.value.isSyncing) return
        logger.d(LogTags.SYNC, "Foreground poll tick while signed in; running quiet delta sync")
        syncNow(showSuccessBanner = false)
    }

    fun onLocalNoteMutated() {
        if (!isSignedIn) return
        debouncedSyncJob?.cancel()
        debouncedSyncJob = viewModelScope.launch {
            delay(mutationSyncDebounceMs)
            logger.d(LogTags.SYNC, "Local note change detected; running quiet background sync")
            syncNow(showSuccessBanner = false)
        }
    }

    fun syncNow(showSuccessBanner: Boolean = true) {
        if (_uiState.value.isSyncing) return
        viewModelScope.launch {
            executeSync(showSuccessBanner = showSuccessBanner)
        }
    }

    suspend fun syncAndAwait(showSuccessBanner: Boolean = false): AppResult<SyncSummary> =
        executeSync(showSuccessBanner = showSuccessBanner)

    fun dismissBanner() {
        _uiState.update { it.copy(bannerType = null, syncError = null) }
    }

    private suspend fun executeSync(showSuccessBanner: Boolean): AppResult<SyncSummary> {
        _uiState.update {
            it.copy(
                isSyncing = true,
                syncError = null
            )
        }

        return when (val result = syncRepository.syncNow()) {
            is AppResult.Success -> {
                val summary = result.data
                val banner = when {
                    summary.wasInitialSync && summary.pushedCount > 0 -> SyncBannerType.INITIAL_UPLOAD_COMPLETE
                    showSuccessBanner -> SyncBannerType.ALL_CAUGHT_UP
                    else -> null
                }
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        lastSyncedAt = summary.serverTime,
                        lastSummary = summary,
                        bannerType = banner,
                        syncError = null
                    )
                }
                if (!summary.wasInitialSync && summary.newlyPulledNoteIds.isNotEmpty()) {
                    _events.tryEmit(
                        SyncUiEvent.NewNoteSynced(
                            noteId = summary.newlyPulledNoteIds.first(),
                            count = summary.newlyPulledNoteIds.size
                        )
                    )
                }
                result
            }

            is AppResult.Failure -> {
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        bannerType = null,
                        syncError = result.error
                    )
                }
                result
            }
        }
    }

    override fun onCleared() {
        debouncedSyncJob?.cancel()
        super.onCleared()
    }

    class Factory(private val syncRepository: NoteSyncRepository, private val logger: AppLogger = NoOpAppLogger) :
        ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(SyncViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return SyncViewModel(syncRepository = syncRepository, logger = logger) as T
        }
    }

    companion object {
        private const val DEFAULT_MUTATION_DEBOUNCE_MS = 1_000L
    }
}
