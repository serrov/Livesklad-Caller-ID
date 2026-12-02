package com.livesklad.callerid.calls.card

import android.content.Context
import com.livesklad.callerid.calls.CallDetectionCoordinator
import com.livesklad.callerid.calls.CallPhase
import com.livesklad.callerid.calls.LookupStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class CallCardPresenter(
    private val context: Context,
    private val coordinator: CallDetectionCoordinator,
    private val scope: CoroutineScope
) {

    private var shownForLookupAt: Long? = null

    fun start() {
        scope.launch {
            coordinator.state.collect { state ->
                when {
                    state.phase == CallPhase.ENDED || state.phase == CallPhase.IDLE -> {
                        shownForLookupAt = null
                    }

                    state.phase == CallPhase.RINGING &&
                        state.lookupStatus == LookupStatus.FOUND &&
                        state.customer != null &&
                        shownForLookupAt != state.updatedAt -> {
                        shownForLookupAt = state.updatedAt
                        CallCardService.start(context)
                    }
                }
            }
        }
    }
}
