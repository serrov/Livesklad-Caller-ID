package com.livesklad.callerid.calls.history

import com.livesklad.callerid.calls.CallDetectionCoordinator
import com.livesklad.callerid.calls.CallDetectionState
import com.livesklad.callerid.data.local.CallHistoryStore
import com.livesklad.callerid.settings.AppSettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class CallHistoryRecorder(
    private val settingsStore: AppSettingsStore,
    private val historyStore: CallHistoryStore,
    private val coordinator: CallDetectionCoordinator,
    private val scope: CoroutineScope
) {

    private var lastRecordedCallId: Long? = null

    fun start() {
        scope.launch {
            coordinator.state.collect { state ->
                if (state.callId == 0L) return@collect
                if (!settingsStore.historyEnabled.value) return@collect

                val result = state.lookupStatus.toHistoryResult() ?: return@collect

                if (lastRecordedCallId == state.callId) return@collect
                lastRecordedCallId = state.callId

                historyStore.record(
                    CallHistoryEntry(
                        callId = state.callId,
                        timestamp = state.callId,
                        normalizedNumber = state.normalizedNumber,
                        hidden = state.hidden,
                        result = result,
                        customerName = state.customer?.name,
                        ordersCount = state.orders.size
                    ),
                    details = state.toHistorySnapshot()
                )
            }
        }
    }
}
