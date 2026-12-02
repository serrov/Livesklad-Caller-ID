package com.livesklad.callerid.presentation.screens.history

import com.livesklad.callerid.calls.history.CallHistoryEntry

data class HistoryUiState(
    val entries: List<CallHistoryEntry> = emptyList(),
    val historyEnabled: Boolean = false
)
