package com.livesklad.callerid.presentation.screens.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.livesklad.callerid.CallerIdApplication
import com.livesklad.callerid.calls.history.CallHistoryEntry
import com.livesklad.callerid.data.local.room.RoomCallHistoryStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HistoryViewModel(application: Application) : AndroidViewModel(application) {

    private val historyStore = (application as CallerIdApplication).container.historyStore
    private val settingsStore = (application as CallerIdApplication).container.settingsStore

    private val _uiState = MutableStateFlow(
        HistoryUiState(
            historyEnabled = settingsStore.historyEnabled.value,
            cardOptions = settingsStore.cardDisplayOptions.value
        )
    )
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                historyStore.observe(RoomCallHistoryStore.MAX_ENTRIES),
                settingsStore.historyEnabled,
                settingsStore.cardDisplayOptions
            ) { entries, enabled, options ->
                Triple(entries, enabled, options)
            }.collect { (entries, enabled, options) ->
                _uiState.update { current ->
                    val ids = entries.mapTo(mutableSetOf()) { it.id }
                    current.copy(
                        entries = entries,
                        historyEnabled = enabled,
                        cardOptions = options,
                        detailsByEntryId = current.detailsByEntryId
                            .filterKeys { it in ids },
                        loadingDetails = current.loadingDetails
                            .filterTo(mutableSetOf()) { it in ids },
                        expandedEntryId = current.expandedEntryId
                            ?.takeIf { it in ids }
                    )
                }
            }
        }
    }

    fun setHistoryEnabled(value: Boolean) {
        settingsStore.setHistoryEnabled(value)
    }

    fun loadDetails(entry: CallHistoryEntry) {
        val current = _uiState.value
        if (!entry.hasDetails) return
        if (current.detailsByEntryId.containsKey(entry.id)) return
        if (entry.id in current.loadingDetails) return

        _uiState.update {
            it.copy(loadingDetails = it.loadingDetails + entry.id)
        }
        viewModelScope.launch {
            val snapshot = historyStore.details(entry.id)
            _uiState.update { state ->
                if (state.entries.none { it.id == entry.id }) {
                    state.copy(loadingDetails = state.loadingDetails - entry.id)
                } else {
                    state.copy(
                        detailsByEntryId = state.detailsByEntryId +
                            (entry.id to snapshot),
                        loadingDetails = state.loadingDetails - entry.id
                    )
                }
            }
        }
    }

    fun toggleExpanded(entryId: Long) {
        _uiState.update { state ->
            state.copy(
                expandedEntryId = if (state.expandedEntryId == entryId) {
                    null
                } else {
                    entryId
                }
            )
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyStore.clear()
            _uiState.update {
                it.copy(
                    entries = emptyList(),
                    detailsByEntryId = emptyMap(),
                    loadingDetails = emptySet(),
                    expandedEntryId = null
                )
            }
        }
    }
}
