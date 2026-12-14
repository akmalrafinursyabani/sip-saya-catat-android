package id.arafindev.sipsayacatat

import id.arafindev.sipsayacatat.data.remote.NoOpAppLogger
import id.arafindev.sipsayacatat.domain.model.ApiErrorKind
import id.arafindev.sipsayacatat.domain.model.ApiFailure
import id.arafindev.sipsayacatat.domain.model.AppResult
import id.arafindev.sipsayacatat.domain.model.AuthSession
import id.arafindev.sipsayacatat.domain.model.AuthUser
import id.arafindev.sipsayacatat.domain.model.RecoveryActionType
import id.arafindev.sipsayacatat.domain.model.SyncSummary
import id.arafindev.sipsayacatat.domain.repository.AuthRepository
import id.arafindev.sipsayacatat.ui.auth.AccountStatusMessage
import id.arafindev.sipsayacatat.ui.auth.AuthFieldError
import id.arafindev.sipsayacatat.ui.auth.AuthMode
import id.arafindev.sipsayacatat.ui.auth.AuthViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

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
    fun `client validation blocks invalid email and short registration password before calling api`() = runTest {
        val fakeRepo = FakeAuthRepository()
        val vm = AuthViewModel(fakeRepo, NoOpAppLogger)

        vm.selectMode(AuthMode.REGISTER)
        vm.onEmailChanged("not-an-email")
        vm.onPasswordChanged("short")
        vm.submit()
        advanceUntilIdle()

        assertEquals(0, fakeRepo.registerCalls)
        assertEquals(AuthFieldError.INVALID_EMAIL, vm.uiState.value.emailError)
        assertEquals(AuthFieldError.PASSWORD_TOO_SHORT, vm.uiState.value.passwordError)
    }

    @Test
    fun `successful sign in clears password and emits auth success event`() = runTest {
        val fakeRepo = FakeAuthRepository()
        val vm = AuthViewModel(fakeRepo, NoOpAppLogger)

        vm.onEmailChanged("akmal@example.com")
        vm.onPasswordChanged("secretPass123")
        vm.submit()
        advanceUntilIdle()

        assertEquals(1, fakeRepo.loginCalls)
        assertEquals("", vm.uiState.value.password)
        assertTrue(vm.uiState.value.authSucceededEvent)
        assertNull(vm.uiState.value.apiError)
        assertEquals(AccountStatusMessage.SESSION_VERIFIED, vm.uiState.value.statusMessage)
    }

    @Test
    fun `register conflict surfaces email already exists error and mode switch clears it`() = runTest {
        val fakeRepo = FakeAuthRepository(
            nextRegisterResult = AppResult.Failure(
                ApiFailure(
                    kind = ApiErrorKind.EMAIL_ALREADY_EXISTS,
                    action = RecoveryActionType.SIGN_IN
                )
            )
        )
        val vm = AuthViewModel(fakeRepo, NoOpAppLogger)

        vm.selectMode(AuthMode.REGISTER)
        vm.onEmailChanged("akmal@example.com")
        vm.onPasswordChanged("secretPass123")
        vm.submit()
        advanceUntilIdle()

        assertEquals(ApiErrorKind.EMAIL_ALREADY_EXISTS, vm.uiState.value.apiError?.kind)
        assertFalse(vm.uiState.value.authSucceededEvent)

        vm.selectMode(AuthMode.SIGN_IN)
        assertEquals(AuthMode.SIGN_IN, vm.uiState.value.mode)
        assertNull(vm.uiState.value.apiError)
    }

    @Test
    fun `requestSignOut always asks for confirmation even when all notes are already synced`() = runTest {
        val fakeRepo = FakeAuthRepository(unsyncedCount = 0)
        val vm = AuthViewModel(fakeRepo, NoOpAppLogger)

        vm.requestSignOut()
        advanceUntilIdle()

        assertEquals(0, fakeRepo.signOutCalls)
        assertEquals(0, vm.uiState.value.unsyncedSignOutCount)

        vm.confirmSignOutAnyway()
        advanceUntilIdle()

        assertEquals(1, fakeRepo.signOutCalls)
        assertNull(vm.uiState.value.unsyncedSignOutCount)
        assertEquals(AccountStatusMessage.SIGNED_OUT, vm.uiState.value.statusMessage)
    }

    @Test
    fun `requestSignOut pauses and warns when unsynced notes exist, then syncs before signing out`() = runTest {
        val fakeRepo = FakeAuthRepository(unsyncedCount = 2)
        val vm = AuthViewModel(fakeRepo, NoOpAppLogger)

        vm.requestSignOut()
        advanceUntilIdle()

        assertEquals(0, fakeRepo.signOutCalls)
        assertEquals(2, vm.uiState.value.unsyncedSignOutCount)

        // Failed offline sync keeps user signed in and surfaces error
        vm.confirmSyncAndSignOut {
            AppResult.Failure(ApiFailure(kind = ApiErrorKind.OFFLINE, action = RecoveryActionType.RETRY))
        }
        advanceUntilIdle()
        assertEquals(0, fakeRepo.signOutCalls)
        assertEquals(ApiErrorKind.OFFLINE, vm.uiState.value.apiError?.kind)

        // Successful sync proceeds cleanly to sign out
        vm.requestSignOut()
        advanceUntilIdle()
        vm.confirmSyncAndSignOut {
            AppResult.Success(
                SyncSummary(
                    pushedCount = 2,
                    appliedCount = 2,
                    skippedCount = 0,
                    pulledCount = 2,
                    serverTime = "2026-12-14T11:00:00.000Z",
                    wasInitialSync = false
                )
            )
        }
        advanceUntilIdle()
        assertEquals(1, fakeRepo.signOutCalls)
        assertNull(vm.uiState.value.unsyncedSignOutCount)
        assertEquals(AccountStatusMessage.SIGNED_OUT, vm.uiState.value.statusMessage)
    }

    private class FakeAuthRepository(
        private val nextLoginResult: AppResult<AuthSession>? = null,
        private val nextRegisterResult: AppResult<AuthSession>? = null,
        private val nextRefreshResult: AppResult<AuthSession>? = null,
        private val unsyncedCount: Int = 0
    ) : AuthRepository {

        private val _session = MutableStateFlow<AuthSession?>(null)
        override val session: Flow<AuthSession?> = _session

        var loginCalls = 0
        var registerCalls = 0
        var signOutCalls = 0

        override suspend fun register(email: String, password: String): AppResult<AuthSession> {
            registerCalls++
            val result = nextRegisterResult ?: AppResult.Success(sampleSession(email))
            if (result is AppResult.Success) _session.value = result.data
            return result
        }

        override suspend fun login(email: String, password: String): AppResult<AuthSession> {
            loginCalls++
            val result = nextLoginResult ?: AppResult.Success(sampleSession(email))
            if (result is AppResult.Success) _session.value = result.data
            return result
        }

        override suspend fun refreshCurrentUser(): AppResult<AuthSession> =
            nextRefreshResult ?: AppResult.Success(sampleSession("akmal@example.com"))

        override suspend fun countUnsyncedNotes(): Int = unsyncedCount

        override suspend fun signOut() {
            signOutCalls++
            _session.value = null
        }

        private fun sampleSession(email: String) = AuthSession(
            token = "jwt-token",
            user = AuthUser(
                id = "user-1",
                email = email,
                createdAt = "2026-12-14T00:00:00.000Z"
            )
        )
    }
}
