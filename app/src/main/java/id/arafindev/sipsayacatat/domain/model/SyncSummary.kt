package id.arafindev.sipsayacatat.domain.model

/**
 * Pure-Kotlin summary of a completed two-way LWW sync cycle (KMP-ready).
 */
data class SyncSummary(
    val pushedCount: Int,
    val appliedCount: Int,
    val skippedCount: Int,
    val pulledCount: Int,
    val serverTime: String,
    val wasInitialSync: Boolean,
    val newlyPulledNoteIds: List<String> = emptyList()
)
