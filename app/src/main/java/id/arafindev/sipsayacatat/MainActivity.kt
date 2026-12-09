package id.arafindev.sipsayacatat

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import id.arafindev.sipsayacatat.data.local.AppDatabase
import id.arafindev.sipsayacatat.data.repository.NoteRepositoryImpl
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
                val noteListViewModel: NoteListViewModel = viewModel(
                    factory = NoteListViewModel.Factory(noteRepository)
                )
                val currentTag = currentAppLanguageTag()
                NoteListScreen(
                    viewModel = noteListViewModel,
                    currentLanguageTag = currentTag,
                    onToggleLanguage = { toggleLanguage(currentTag) },
                    onNoteClick = { /* Wired to NoteEditorScreen in T1.4 */ }
                )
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
}
