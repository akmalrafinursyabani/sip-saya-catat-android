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
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import id.arafindev.sipsayacatat.domain.model.ThemeMode
import id.arafindev.sipsayacatat.ui.auth.AuthViewModel
import id.arafindev.sipsayacatat.ui.auth.SignInScreen
import id.arafindev.sipsayacatat.ui.editor.NoteEditorScreen
import id.arafindev.sipsayacatat.ui.editor.NoteEditorViewModel
import id.arafindev.sipsayacatat.ui.notes.NoteListScreen
import id.arafindev.sipsayacatat.ui.notes.NoteListViewModel
import id.arafindev.sipsayacatat.ui.settings.SettingsScreen
import id.arafindev.sipsayacatat.ui.theme.SipSayaCatatTheme
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val noteRepository by lazy {
        val db = AppDatabase.getInstance(applicationContext)
        NoteRepositoryImpl(noteDao = db.noteDao())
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
            val authSession by authViewModel.session.collectAsStateWithLifecycle()
            val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()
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

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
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
                                isCheckingSession = authUiState.isCheckingSession,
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
                                onVerifySession = authViewModel::verifySession,
                                onSignOut = authViewModel::signOut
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
                                    noteRepository = noteRepository
                                )
                            )
                            NoteEditorScreen(
                                viewModel = editorViewModel,
                                onNavigateBack = { navController.popBackStack() }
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
    }
}
