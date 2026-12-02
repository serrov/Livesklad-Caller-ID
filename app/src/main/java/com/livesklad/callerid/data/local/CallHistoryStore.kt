package com.livesklad.callerid.data.local

import com.livesklad.callerid.calls.history.CallHistoryEntry
import kotlinx.coroutines.flow.Flow

interface CallHistoryStore {
    fun observe(limit: Int): Flow<List<CallHistoryEntry>>
    suspend fun record(entry: CallHistoryEntry)
    suspend fun clear()
}
