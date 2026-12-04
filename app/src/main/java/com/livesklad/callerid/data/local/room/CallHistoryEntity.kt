package com.livesklad.callerid.data.local.room

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.livesklad.callerid.calls.history.CallHistoryEntry
import com.livesklad.callerid.calls.history.CallHistorySnapshot
import com.livesklad.callerid.calls.history.CallHistorySnapshotCodec
import com.livesklad.callerid.calls.history.HistoryResult
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "call_history",
    indices = [Index(value = ["callId"], unique = true)]
)
data class CallHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val callId: Long,
    val timestamp: Long,
    val normalizedNumber: String?,
    val hidden: Boolean,
    val resultType: String,
    val customerName: String?,
    val ordersCount: Int,
    val detailsJson: String? = null,
    val detailsVersion: Int = 0
)

@Dao
interface CallHistoryDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: CallHistoryEntity): Long

    @Query("SELECT * FROM call_history ORDER BY timestamp DESC LIMIT :limit")
    fun observe(limit: Int): Flow<List<CallHistoryEntity>>

    @Query("SELECT * FROM call_history WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): CallHistoryEntity?

    @Query("DELETE FROM call_history")
    suspend fun clear()

    @Query(
        "DELETE FROM call_history WHERE id NOT IN " +
            "(SELECT id FROM call_history ORDER BY timestamp DESC LIMIT :limit)"
    )
    suspend fun trim(limit: Int)
}

fun CallHistoryEntity.toDomain(): CallHistoryEntry {
    val result = try {
        HistoryResult.valueOf(resultType)
    } catch (_: IllegalArgumentException) {
        HistoryResult.UNKNOWN
    }
    return CallHistoryEntry(
        id = id,
        callId = callId,
        timestamp = timestamp,
        normalizedNumber = normalizedNumber,
        hidden = hidden,
        result = result,
        customerName = customerName,
        ordersCount = ordersCount,
        hasDetails = !detailsJson.isNullOrBlank() &&
            CallHistorySnapshotCodec.isSupportedVersion(detailsVersion)
    )
}

fun CallHistoryEntity.toSnapshot(): CallHistorySnapshot? =
    CallHistorySnapshotCodec.decode(detailsJson, detailsVersion)
