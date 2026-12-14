package id.arafindev.sipsayacatat

import id.arafindev.sipsayacatat.data.remote.NoOpAppLogger
import id.arafindev.sipsayacatat.domain.model.ApiErrorKind
import id.arafindev.sipsayacatat.domain.model.ApiFailure
import id.arafindev.sipsayacatat.domain.model.AppResult
import id.arafindev.sipsayacatat.domain.model.AuthSession
import id.arafindev.sipsayacatat.domain.model.AuthUser
import id.arafindev.sipsayacatat.domain.model.RecoveryActionType
import id.arafindev.sipsayacatat.domain.model.SyncSummary
import id.arafindev.sipsayacatat.domain.repository.NoteSyncRepository
import id.arafindev.sipsayacatat.ui.sync.SyncBannerType
import id.arafindev.sipsayacatat.ui.sync.SyncViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SyncViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `fresh first login triggers automatic upload and shows initial upload banner`() = runTest {
        val fakeRepo = FakeSyncRepository(
            nextResult = AppResult.Success(
                SyncSummary(
                    pushedCount = 3,
                    appliedCount = 3,
                    skippedCount = 0,
                    pulledCount = 3,
                    serverTime = "2026-12-14T10:00:00.000Z",
                    wasInitialSync = true
                )
            )
        )
        val vm = SyncViewModel(fakeRepo, NoOpAppLogger, mutationSyncDebounceMs = 100L)

        vm.onSessionChanged(
            AuthSession(
                token = "jwt",
                user = AuthUser("u1", "akmal@example.com", "2026-12-14T00:00:00.000Z"),
                lastSyncedAt = null
            )
        )
        advanceUntilIdle()

        assertEquals(1, fakeRepo.calls)
        assertEquals(SyncBannerType.INITIAL_UPLOAD_COMPLETE, vm.uiState.value.bannerType)
        assertEquals("2026-12-14T10:00:00.000Z", vm.uiState.value.lastSyncedAt)
        assertNull(vm.uiState.value.syncError)
    }

    @Test
    fun `rapid local note edits debounce into a single quiet background sync`() = runTest {
        val fakeRepo = FakeSyncRepository()
        val vm = SyncViewModel(fakeRepo, NoOpAppLogger, mutationSyncDebounceMs = 500L)

        vm.onSessionChanged(
            AuthSession(
                token = "jwt",
                user = AuthUser("u1", "akmal@example.com", "2026-12-14T00:00:00.000Z"),
                lastSyncedAt = "2026-12-14T09:00:00.000Z"
            )
        )
        advanceUntilIdle()
        assertEquals(1, fakeRepo.calls)

        vm.onLocalNoteMutated()
        advanceTimeBy(200L)
        vm.onLocalNoteMutated()
        advanceTimeBy(200L)
        vm.onLocalNoteMutated()
        advanceUntilIdle()

        assertEquals(2, fakeRepo.calls)
        assertNull(vm.uiState.value.bannerType)
    }

    @Test
    fun `manual sync failure surfaces offline error with retry action`() = runTest {
        val fakeRepo = FakeSyncRepository(
            nextResult = AppResult.Failure(
                ApiFailure(kind = ApiErrorKind.OFFLINE, action = RecoveryActionType.RETRY)
            )
        )
        val vm = SyncViewModel(fakeRepo, NoOpAppLogger)

        vm.syncNow(showSuccessBanner = true)
        advanceUntilIdle()

        assertEquals(ApiErrorKind.OFFLINE, vm.uiState.value.syncError?.kind)
        assertEquals(RecoveryActionType.RETRY, vm.uiState.value.syncError?.action)
    }

    private class FakeSyncRepository(
        private val nextResult: AppResult<SyncSummary> = AppResult.Success(
            SyncSummary(
                pushedCount = 1,
                appliedCount = 1,
                skippedCount = 0,
                pulledCount = 1,
                serverTime = "2026-12-14T10:00:00.000Z",
                wasInitialSync = false
            )
        )
    ) : NoteSyncRepository {
        var calls = 0
        override suspend fun syncNow(): AppResult<SyncSummary> {
            calls++
            return nextResult
        }
    }
}
