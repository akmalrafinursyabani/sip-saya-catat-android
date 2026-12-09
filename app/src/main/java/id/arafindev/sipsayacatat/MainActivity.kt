package id.arafindev.sipsayacatat

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import id.arafindev.sipsayacatat.data.local.AppDatabase
import id.arafindev.sipsayacatat.data.repository.NoteRepositoryImpl
import id.arafindev.sipsayacatat.ui.editor.NoteEditorScreen
import id.arafindev.sipsayacatat.ui.editor.NoteEditorViewModel
import id.arafindev.sipsayacatat.ui.notes.NoteListScreen
import id.arafindev.sipsayacatat.ui.notes.NoteListViewModel
import id.arafindev.sipsayacatat.ui.theme.SipSayaCatatTheme

class MainActivity : AppCompatActivity() {

    private val noteRepository by lazy {
        val db = AppDatabase.getInstance(applicationContext)
        NoteRepositoryImpl(noteDao = db.noteDao())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SipSayaCatatTheme {
                val navController = rememberNavController()
                val currentTag = currentAppLanguageTag()

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_NOTE_LIST
                ) {
                    composable(route = ROUTE_NOTE_LIST) {
                        val noteListViewModel: NoteListViewModel = viewModel(
                            factory = NoteListViewModel.Factory(noteRepository)
                        )
                        NoteListScreen(
                            viewModel = noteListViewModel,
                            currentLanguageTag = currentTag,
                            onToggleLanguage = { toggleLanguage(currentTag) },
                            onNoteClick = { noteId ->
                                navController.navigate("editor/$noteId")
                            }
                        )
                    }

                    composable(
                        route = ROUTE_NOTE_EDITOR,
                        arguments = listOf(navArgument(ARG_NOTE_ID) { type = NavType.StringType })
                    ) { backStackEntry ->
                        val noteId = backStackEntry.arguments?.getString(ARG_NOTE_ID).orEmpty()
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

    private fun currentAppLanguageTag(): String {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        val activeLocale = if (!appLocales.isEmpty) {
            appLocales[0]
        } else {
            resources.configuration.locales[0]
        }
        return activeLocale?.language ?: "en"
    }

    private fun toggleLanguage(currentTag: String) {
        val nextTag = if (currentTag.startsWith("in") || currentTag.startsWith("id")) "en" else "in"
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(nextTag))
    }

    companion object {
        private const val ROUTE_NOTE_LIST = "notes"
        private const val ARG_NOTE_ID = "noteId"
        private const val ROUTE_NOTE_EDITOR = "editor/{$ARG_NOTE_ID}"
    }
}
