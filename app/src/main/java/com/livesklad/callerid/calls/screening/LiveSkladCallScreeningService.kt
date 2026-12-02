package com.livesklad.callerid.calls.screening

import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.TelecomManager
import android.util.Log
import com.livesklad.callerid.CallerIdApplication
import com.livesklad.callerid.calls.CallSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LiveSkladCallScreeningService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        // Сначала разрешаем звонок. Система не начнёт звонить, пока не получит ответ.
        respondToCall(callDetails, allowedResponse())

        val direction = callDetails.callDirection
        val presentation = callDetails.handlePresentation
        val rawHandle = callDetails.handle?.schemeSpecificPart
        val hidden = presentation == TelecomManager.PRESENTATION_RESTRICTED ||
            presentation == TelecomManager.PRESENTATION_UNKNOWN ||
            rawHandle.isNullOrBlank()

        Log.d(
            TAG,
            "event=on_screen_call direction=$direction presentation=$presentation " +
                "has_handle=${!rawHandle.isNullOrBlank()}"
        )

        if (direction != Call.Details.DIRECTION_INCOMING) {
            return
        }

        val app = application as CallerIdApplication
        val creationTimeMillis = callDetails.creationTimeMillis

        // Инициализация Room/Keystore/Retrofit не должна задерживать возврат из onScreenCall.
        backgroundScope.launch {
            val coordinator = app.container.callDetectionCoordinator
            coordinator.onIncomingCall(
                rawNumber = rawHandle,
                hidden = hidden,
                source = CallSource.SCREENING,
                timestampMillis = creationTimeMillis
            )
        }
    }

    private fun allowedResponse(): CallResponse =
        CallResponse.Builder()
            .setDisallowCall(false)
            .setRejectCall(false)
            .setSilenceCall(false)
            .setSkipCallLog(false)
            .setSkipNotification(false)
            .build()

    private companion object {
        const val TAG = "LiveSkladCalls"
        val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
