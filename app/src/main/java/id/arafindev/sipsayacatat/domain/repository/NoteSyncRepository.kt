package id.arafindev.sipsayacatat.domain.repository

import id.arafindev.sipsayacatat.domain.model.AppResult
import id.arafindev.sipsayacatat.domain.model.SyncSummary

/**
 * Pure-Kotlin contract for two-way Local-First LWW synchronization (KMP-ready).
 */
interface NoteSyncRepository {
    suspend fun syncNow(): AppResult<SyncSummary>
}
