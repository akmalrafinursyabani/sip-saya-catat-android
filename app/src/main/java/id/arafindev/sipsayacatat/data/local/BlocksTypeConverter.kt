package id.arafindev.sipsayacatat.data.local

import androidx.room.TypeConverter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import id.arafindev.sipsayacatat.domain.model.Block
import id.arafindev.sipsayacatat.domain.model.SyncStatus

/**
 * Room TypeConverter powered by Moshi to store structured JSON blocks (`blocksJson`)
 * and `SyncStatus` cleanly inside SQLite.
 */
class BlocksTypeConverter(
    moshi: Moshi = MoshiProvider.moshi
) {
    private val blockListType = Types.newParameterizedType(List::class.java, BlockJson::class.java)
    private val adapter = moshi.adapter<List<BlockJson>>(blockListType)

    @TypeConverter
    fun fromBlocks(blocks: List<Block>): String =
        adapter.toJson(blocks.map { it.toJsonModel() })

    @TypeConverter
    fun toBlocks(json: String): List<Block> {
        if (json.isBlank()) return emptyList()
        val parsed = runCatching { adapter.fromJson(json) }.getOrNull().orEmpty()
        return parsed.map { it.toDomain() }
    }

    @TypeConverter
    fun fromSyncStatus(status: SyncStatus): String = status.name

    @TypeConverter
    fun toSyncStatus(value: String): SyncStatus =
        SyncStatus.entries.firstOrNull { it.name == value } ?: SyncStatus.LOCAL_ONLY
}
