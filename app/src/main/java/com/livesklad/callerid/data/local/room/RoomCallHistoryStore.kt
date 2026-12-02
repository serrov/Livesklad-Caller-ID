package com.livesklad.callerid.data.local.room

import com.livesklad.callerid.calls.history.CallHistoryEntry
import com.livesklad.callerid.data.local.CallHistoryStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomCallHistoryStore(
    private val database: AppDatabase
) : CallHistoryStore {

    private val dao = database.historyDao()

    override fun observe(limit: Int): Flow<List<CallHistoryEntry>> =
        dao.observe(limit).map { entities -> entities.map { it.toDomain() } }

    override suspend fun record(entry: CallHistoryEntry) {
        val inserted = dao.insert(
            CallHistoryEntity(
                callId = entry.callId,
                timestamp = entry.timestamp,
                normalizedNumber = entry.normalizedNumber,
                hidden = entry.hidden,
                resultType = entry.result.name,
                customerName = entry.customerName,
                ordersCount = entry.ordersCount
            )
        )
        if (inserted != -1L) {
            dao.trim(MAX_ENTRIES)
        }
    }

    override suspend fun clear() {
        dao.clear()
    }

    companion object {
        const val MAX_ENTRIES = 200
    }
}
