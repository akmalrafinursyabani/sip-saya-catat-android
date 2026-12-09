package id.arafindev.sipsayacatat.domain.model

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        fun fromStoredName(value: String?): ThemeMode = entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}
