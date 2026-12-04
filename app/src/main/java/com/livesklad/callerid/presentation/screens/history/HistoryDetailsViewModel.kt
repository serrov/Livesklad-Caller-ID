package com.livesklad.callerid.presentation.screens.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.livesklad.callerid.CallerIdApplication
import com.livesklad.callerid.calls.card.CallCardContent
import com.livesklad.callerid.calls.card.CallCardContentBuilder
import com.livesklad.callerid.calls.history.CallHistoryEntry
import com.livesklad.callerid.calls.history.HistoryResult
import com.livesklad.callerid.settings.CardDisplayOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class HistoryDetailsUiState(
    val isLoading: Boolean = true,
    val entry: CallHistoryEntry? = null,
    val content: CallCardContent? = null,
    val cardOptions: CardDisplayOptions = CardDisplayOptions()
)

class HistoryDetailsViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    private val container = (application as CallerIdApplication).container
    private val historyStore = container.historyStore
    private val settingsStore = container.settingsStore
    private val entryId: Long = savedStateHandle["entryId"] ?: 0L

    private val _uiState = MutableStateFlow(HistoryDetailsUiState())
    val uiState: StateFlow<HistoryDetailsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val entry = historyStore.find(entryId)
            val snapshot = if (entry?.hasDetails == true) {
                historyStore.details(entryId)
            } else {
                null
            }
            val options = settingsStore.cardDisplayOptions.value
            val content = if (entry?.result == HistoryResult.FOUND) {
                CallCardContentBuilder.buildFromSnapshot(
                    customerName = entry.customerName,
                    snapshot = snapshot,
                    options = options
                )
            } else {
                null
            }
            _uiState.value = HistoryDetailsUiState(
                isLoading = false,
                entry = entry,
                content = content,
                cardOptions = options
            )
        }
    }
}
