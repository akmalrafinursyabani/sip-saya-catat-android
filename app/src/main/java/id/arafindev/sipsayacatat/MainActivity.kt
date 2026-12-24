package id.arafindev.sipsayacatat

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import id.arafindev.sipsayacatat.data.local.AppDatabase
import id.arafindev.sipsayacatat.data.local.AppPreferences
import id.arafindev.sipsayacatat.data.local.DataStoreAuthSessionStorage
import id.arafindev.sipsayacatat.data.remote.ApiErrorMapper
import id.arafindev.sipsayacatat.data.remote.LogcatAppLogger
import id.arafindev.sipsayacatat.data.remote.NetworkClientFactory
import id.arafindev.sipsayacatat.data.repository.AuthRepositoryImpl
import id.arafindev.sipsayacatat.data.repository.NoteRepositoryImpl
import id.arafindev.sipsayacatat.data.repository.NoteSyncRepositoryImpl
import id.arafindev.sipsayacatat.domain.model.ThemeMode
import id.arafindev.sipsayacatat.ui.auth.AccountStatusMessage
import id.arafindev.sipsayacatat.ui.auth.AuthViewModel
import id.arafindev.sipsayacatat.ui.auth.SignInScreen
import id.arafindev.sipsayacatat.ui.editor.NoteEditorScreen
import id.arafindev.sipsayacatat.ui.editor.NoteEditorViewModel
import id.arafindev.sipsayacatat.ui.notes.NoteListScreen
import id.arafindev.sipsayacatat.ui.notes.NoteListViewModel
import id.arafindev.sipsayacatat.ui.settings.SettingsScreen
import id.arafindev.sipsayacatat.ui.sync.SyncUiEvent
import id.arafindev.sipsayacatat.ui.sync.SyncViewModel
import id.arafindev.sipsayacatat.ui.theme.SipSayaCatatTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class MainActivity : AppCompatActivity() {

    private var onLocalNoteMutatedCallback: (() -> Unit)? = null

    private val database by lazy {
        AppDatabase.getInstance(applicationContext)
    }

    private val noteRepository by lazy {
        NoteRepositoryImpl(
            noteDao = database.noteDao(),
            isSignedIn = { authSessionStorage.currentTokenOrNull() != null },
            onLocalChange = { onLocalNoteMutatedCallback?.invoke() }
        )
    }

    private val appPreferences by lazy {
        AppPreferences(applicationContext)
    }

    private val authSessionStorage by lazy {
        DataStoreAuthSessionStorage(
            context = applicationContext,
            logger = LogcatAppLogger
        )
    }

    private val api by lazy {
        NetworkClientFactory.createApi(
            tokenProvider = { authSessionStorage.currentTokenOrNull() },
            logger = LogcatAppLogger
        )
    }

    private val authRepository by lazy {
        AuthRepositoryImpl(
            api = api,
            sessionStorage = authSessionStorage,
            noteDao = database.noteDao(),
            errorMapper = ApiErrorMapper(logger = LogcatAppLogger),
            logger = LogcatAppLogger
        )
    }

    private val noteSyncRepository by lazy {
        NoteSyncRepositoryImpl(
            noteDao = database.noteDao(),
            api = api,
            sessionStorage = authSessionStorage,
            errorMapper = ApiErrorMapper(logger = LogcatAppLogger),
            logger = LogcatAppLogger
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode by appPreferences.themeMode.collectAsStateWithLifecycle(
                initialValue = ThemeMode.SYSTEM
            )
            val authViewModel: AuthViewModel = viewModel(
                factory = AuthViewModel.Factory(
                    authRepository = authRepository,
                    logger = LogcatAppLogger
                )
            )
            val syncViewModel: SyncViewModel = viewModel(
                factory = SyncViewModel.Factory(
                    syncRepository = noteSyncRepository,
                    logger = LogcatAppLogger
                )
            )
            val authSession by authViewModel.session.collectAsStateWithLifecycle()
            val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()
            val syncUiState by syncViewModel.uiState.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(authUiState.statusMessage, authSession?.user?.email) {
                when (authUiState.statusMessage) {
                    AccountStatusMessage.SESSION_VERIFIED -> {
                        val email = authSession?.user?.email ?: return@LaunchedEffect
                        snackbarHostState.showSnackbar(
                            getString(R.string.snackbar_signed_in, email)
                        )
                        authViewModel.clearFeedback()
                    }
                    AccountStatusMessage.SIGNED_OUT -> {
                        snackbarHostState.showSnackbar(
                            getString(R.string.snackbar_signed_out)
                        )
                        authViewModel.clearFeedback()
                    }
                    null -> Unit
                }
            }

            DisposableEffect(syncViewModel) {
                onLocalNoteMutatedCallback = { syncViewModel.onLocalNoteMutated() }
                onDispose { onLocalNoteMutatedCallback = null }
            }

            LaunchedEffect(authSession?.user?.id, authSession?.lastSyncedAt) {
                syncViewModel.onSessionChanged(authSession)
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, syncViewModel) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        syncViewModel.onAppResumed()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }
            val useDarkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val scope = rememberCoroutineScope()

            SipSayaCatatTheme(darkTheme = useDarkTheme) {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route
                val showBottomBar = currentRoute == ROUTE_NOTE_LIST || currentRoute == ROUTE_SETTINGS
                val currentTag = currentAppLanguageTag()

                LaunchedEffect(authSession?.user?.id, currentRoute, lifecycleOwner) {
                    if (authSession == null || currentRoute != ROUTE_NOTE_LIST) return@LaunchedEffect
                    lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                        while (true) {
                            delay(FOREGROUND_SYNC_INTERVAL_MS)
                            syncViewModel.onForegroundPollTick()
                        }
                    }
                }

                LaunchedEffect(syncViewModel, navController) {
                    syncViewModel.events.collect { event ->
                        when (event) {
                            is SyncUiEvent.NewNoteSynced -> {
                                val message = if (event.count == 1) {
                                    getString(R.string.snackbar_new_note_synced)
                                } else {
                                    getString(R.string.snackbar_new_notes_synced, event.count)
                                }
                                snackbarHostState.currentSnackbarData?.dismiss()
                                val actionResult = withTimeoutOrNull(NEW_NOTE_SNACKBAR_DURATION_MS) {
                                    snackbarHostState.showSnackbar(
                                        message = message,
                                        actionLabel = getString(R.string.action_see_new_note),
                                        duration = SnackbarDuration.Indefinite
                                    )
                                }
                                if (actionResult == SnackbarResult.ActionPerformed) {
                                    navController.navigate("editor/${event.noteId}") {
                                        launchSingleTop = true
                                    }
                                }
                            }
                        }
                    }
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (showBottomBar) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                val itemColors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                NavigationBarItem(
                                    selected = currentRoute == ROUTE_NOTE_LIST,
                                    onClick = {
                                        navController.navigate(ROUTE_NOTE_LIST) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    colors = itemColors,
                                    icon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.List,
                                            contentDescription = null
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(R.string.nav_notes),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                )
                                NavigationBarItem(
                                    selected = currentRoute == ROUTE_SETTINGS,
                                    onClick = {
                                        navController.navigate(ROUTE_SETTINGS) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    colors = itemColors,
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Filled.Settings,
                                            contentDescription = null
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(R.string.nav_settings),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                )
                            }
                        }
                    }
                ) { outerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_NOTE_LIST,
                        modifier = Modifier.padding(bottom = outerPadding.calculateBottomPadding())
                    ) {
                        composable(route = ROUTE_NOTE_LIST) {
                            val noteListViewModel: NoteListViewModel = viewModel(
                                factory = NoteListViewModel.Factory(noteRepository)
                            )
                            NoteListScreen(
                                viewModel = noteListViewModel,
                                currentLanguageTag = currentTag,
                                isSignedIn = authSession != null,
                                signedInEmail = authSession?.user?.email,
                                syncUiState = syncUiState,
                                onSyncNow = { syncViewModel.syncNow(showSuccessBanner = true) },
                                onOpenSignIn = {
                                    authViewModel.clearFeedback()
                                    navController.navigate(ROUTE_SIGN_IN)
                                },
                                onNoteClick = { noteId ->
                                    navController.navigate("editor/$noteId")
                                }
                            )
                        }

                        composable(route = ROUTE_SETTINGS) {
                            SettingsScreen(
                                themeMode = themeMode,
                                currentLanguageTag = currentTag,
                                authSession = authSession,
                                syncUiState = syncUiState,
                                accountStatusMessage = authUiState.statusMessage,
                                accountApiError = authUiState.apiError,
                                onSelectThemeMode = { mode ->
                                    scope.launch { appPreferences.setThemeMode(mode) }
                                },
                                onSelectLanguage = { tag ->
                                    applyLanguage(tag)
                                },
                                onOpenSignIn = {
                                    authViewModel.clearFeedback()
                                    navController.navigate(ROUTE_SIGN_IN)
                                },
                                onSyncNow = { syncViewModel.syncNow(showSuccessBanner = true) },
                                onSignOut = {
                                    syncViewModel.dismissBanner()
                                    authViewModel.requestSignOut()
                                },
                                unsyncedSignOutCount = authUiState.unsyncedSignOutCount,
                                isSyncingBeforeSignOut = authUiState.isSyncingBeforeSignOut,
                                onSyncAndSignOut = {
                                    authViewModel.confirmSyncAndSignOut {
                                        syncViewModel.syncAndAwait(showSuccessBanner = false)
                                    }
                                },
                                onConfirmSignOutAnyway = authViewModel::confirmSignOutAnyway,
                                onDismissSignOutWarning = authViewModel::dismissSignOutWarning
                            )
                        }

                        composable(route = ROUTE_SIGN_IN) {
                            SignInScreen(
                                viewModel = authViewModel,
                                onNavigateBack = { navController.popBackStack() },
                                onAuthSuccess = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = ROUTE_NOTE_EDITOR,
                            arguments = listOf(navArgument(ARG_NOTE_ID) { type = NavType.StringType })
                        ) { entry ->
                            val noteId = entry.arguments?.getString(ARG_NOTE_ID).orEmpty()
                            val editorViewModel: NoteEditorViewModel = viewModel(
                                key = "editor_$noteId",
                                factory = NoteEditorViewModel.Factory(
                                    noteId = noteId,
                                    noteRepository = noteRepository,
                                    isGuestMode = authSession == null
                                )
                            )
                            NoteEditorScreen(
                                viewModel = editorViewModel,
                                onNavigateBack = { navController.popBackStack() },
                                signedInEmail = authSession?.user?.email,
                                isSyncing = syncUiState.isSyncing,
                                onSyncMissingNote = { syncViewModel.syncAndAwait(showSuccessBanner = false) },
                                onOpenSignIn = {
                                    authViewModel.clearFeedback()
                                    navController.navigate(ROUTE_SIGN_IN)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun currentAppLanguageTag(): String {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        val activeLocale = if (!appLocales.isEmpty) {
            appLocales[0]
        } else {
            resources.configuration.locales[0]
        }
        return activeLocale?.language ?: "en"
    }

    private fun applyLanguage(languageTag: String) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(languageTag))
    }

    companion object {
        private const val ROUTE_NOTE_LIST = "notes"
        private const val ROUTE_SETTINGS = "settings"
        private const val ROUTE_SIGN_IN = "sign_in"
        private const val ARG_NOTE_ID = "noteId"
        private const val ROUTE_NOTE_EDITOR = "editor/{$ARG_NOTE_ID}"
        private const val FOREGROUND_SYNC_INTERVAL_MS = 20_000L
        private const val NEW_NOTE_SNACKBAR_DURATION_MS = 5_000L
    }
}
