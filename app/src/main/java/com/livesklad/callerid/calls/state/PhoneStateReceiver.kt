package com.livesklad.callerid.calls.state

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import android.util.Log
import com.livesklad.callerid.CallerIdApplication
import com.livesklad.callerid.calls.CallSource

class PhoneStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val app = context.applicationContext as CallerIdApplication
        val coordinator = app.container.callDetectionCoordinator

        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                Log.d(
                    TAG,
                    "event=phone_state state=ringing has_number=${!number.isNullOrBlank()}"
                )
                if (number.isNullOrBlank()) {
                    // Второй broadcast без номера; номер обработает screening или первый broadcast.
                    return
                }
                coordinator.onIncomingCall(
                    rawNumber = number,
                    hidden = false,
                    source = CallSource.PHONE_STATE
                )
            }

            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                coordinator.onCallStateChanged(TelephonyManager.CALL_STATE_OFFHOOK)
            }

            TelephonyManager.EXTRA_STATE_IDLE -> {
                coordinator.onCallStateChanged(TelephonyManager.CALL_STATE_IDLE)
            }
        }
    }

    private companion object {
        const val TAG = "LiveSkladCalls"
    }
}
