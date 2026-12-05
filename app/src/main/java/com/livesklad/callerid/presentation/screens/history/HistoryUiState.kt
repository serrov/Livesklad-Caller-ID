package com.livesklad.callerid.presentation.screens.history

import com.livesklad.callerid.calls.history.CallHistoryEntry
import com.livesklad.callerid.calls.history.CallHistorySnapshot
import com.livesklad.callerid.settings.CardDisplayOptions

data class HistoryUiState(
    val entries: List<CallHistoryEntry> = emptyList(),
    val historyEnabled: Boolean = false,
    val detailsByEntryId: Map<Long, CallHistorySnapshot?> = emptyMap(),
    val loadingDetails: Set<Long> = emptySet(),
    val expandedEntryId: Long? = null,
    val cardOptions: CardDisplayOptions = CardDisplayOptions()
)
