package com.livesklad.callerid.data.local

import com.livesklad.callerid.calls.history.CallHistoryEntry
import com.livesklad.callerid.calls.history.CallHistorySnapshot
import kotlinx.coroutines.flow.Flow

interface CallHistoryStore {
    fun observe(limit: Int): Flow<List<CallHistoryEntry>>
    suspend fun find(entryId: Long): CallHistoryEntry?
    suspend fun details(entryId: Long): CallHistorySnapshot?
    suspend fun record(entry: CallHistoryEntry, details: CallHistorySnapshot? = null)
    suspend fun clear()
}
