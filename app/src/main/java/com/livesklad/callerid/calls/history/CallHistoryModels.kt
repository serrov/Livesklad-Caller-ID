package com.livesklad.callerid.calls.history

import com.livesklad.callerid.calls.LookupStatus

enum class HistoryResult {
    FOUND,
    NOT_FOUND,
    AMBIGUOUS,
    NOT_CONFIGURED,
    ERROR,
    INVALID,
    UNKNOWN
}

data class CallHistoryEntry(
    val id: Long = 0L,
    val callId: Long,
    val timestamp: Long,
    val normalizedNumber: String?,
    val hidden: Boolean,
    val result: HistoryResult,
    val customerName: String?,
    val ordersCount: Int,
    val hasDetails: Boolean = false
)

fun LookupStatus.toHistoryResult(): HistoryResult? = when (this) {
    LookupStatus.NONE,
    LookupStatus.LOOKING_UP -> null

    LookupStatus.FOUND -> HistoryResult.FOUND
    LookupStatus.NOT_FOUND -> HistoryResult.NOT_FOUND
    LookupStatus.AMBIGUOUS -> HistoryResult.AMBIGUOUS
    LookupStatus.NOT_CONFIGURED -> HistoryResult.NOT_CONFIGURED
    LookupStatus.INVALID -> HistoryResult.INVALID
    LookupStatus.ERROR -> HistoryResult.ERROR
}
