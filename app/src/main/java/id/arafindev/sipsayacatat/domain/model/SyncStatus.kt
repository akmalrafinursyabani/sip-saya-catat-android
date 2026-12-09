package id.arafindev.sipsayacatat.domain.model

/**
 * Pure Kotlin (KMP-ready) sync state for local-first notes.
 */
enum class SyncStatus {
    LOCAL_ONLY,
    PENDING_SYNC,
    SYNCED
}
