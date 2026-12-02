package com.livesklad.callerid.calls

import android.telephony.TelephonyManager
import android.util.Log
import com.livesklad.callerid.data.livesklad.LiveSkladRepository
import com.livesklad.callerid.data.livesklad.api.LiveSkladException
import com.livesklad.callerid.domain.model.Customer
import com.livesklad.callerid.domain.model.LookupResult
import com.livesklad.callerid.domain.model.Order
import com.livesklad.callerid.util.PhoneNumberNormalizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class CallSource {
    SCREENING,
    PHONE_STATE
}

enum class CallPhase {
    IDLE,
    RINGING,
    ACTIVE,
    ENDED
}

enum class LookupStatus {
    NONE,
    LOOKING_UP,
    FOUND,
    NOT_FOUND,
    AMBIGUOUS,
    NOT_CONFIGURED,
    INVALID,
    ERROR
}

data class CallDetectionState(
    val callId: Long = 0L,
    val phase: CallPhase = CallPhase.IDLE,
    val source: CallSource? = null,
    val normalizedNumber: String? = null,
    val hidden: Boolean = false,
    val numberLength: Int = 0,
    val lookupStatus: LookupStatus = LookupStatus.NONE,
    val customer: Customer? = null,
    val orders: List<Order> = emptyList(),
    val fromCache: Boolean = false,
    val isStale: Boolean = false,
    val error: String? = null,
    val updatedAt: Long = 0L,
    val closedOrders: List<Order> = emptyList(),
    val closedOrdersTotal: Int = 0
)

class CallDetectionCoordinator(
    private val repository: LiveSkladRepository,
    private val normalizer: PhoneNumberNormalizer,
    private val scope: CoroutineScope
) {

    private val _state = MutableStateFlow(CallDetectionState())
    val state: StateFlow<CallDetectionState> = _state.asStateFlow()

    private val deduplicator = CallEventDeduplicator()
    private var lookupJob: Job? = null

    fun onIncomingCall(
        rawNumber: String?,
        hidden: Boolean,
        source: CallSource,
        timestampMillis: Long = System.currentTimeMillis()
    ) {
        val normalized = normalizer.normalize(rawNumber)
        val effectiveHidden = hidden || normalized.isHidden
        val key = when {
            effectiveHidden -> "HIDDEN"
            normalized.e164 != null -> normalized.e164
            else -> "INVALID"
        }

        if (deduplicator.isDuplicate(key, timestampMillis)) {
            Log.d(TAG, "event=incoming_duplicate source=$source hidden=$effectiveHidden")
            return
        }

        lookupJob?.cancel()
        _state.value = CallDetectionState(
            callId = timestampMillis,
            phase = CallPhase.RINGING,
            source = source,
            normalizedNumber = normalized.e164,
            hidden = effectiveHidden,
            numberLength = normalized.e164?.length ?: 0,
            lookupStatus = if (effectiveHidden || normalized.e164 == null) {
                LookupStatus.INVALID
            } else {
                LookupStatus.LOOKING_UP
            },
            updatedAt = timestampMillis
        )

        Log.d(
            TAG,
            "event=incoming source=$source hidden=$effectiveHidden length=${normalized.e164?.length ?: 0}"
        )

        val e164 = normalized.e164
        if (effectiveHidden || e164 == null) return

        lookupJob = scope.launch {
            try {
                val result = repository.lookup(e164)
                when (result) {
                    is LookupResult.Found -> {
                        _state.update {
                            it.copy(
                                lookupStatus = LookupStatus.FOUND,
                                customer = result.customer,
                                orders = result.orders,
                                closedOrders = result.closedOrders,
                                closedOrdersTotal = result.closedOrdersTotal,
                                fromCache = result.fromCache,
                                isStale = result.isStale,
                                updatedAt = System.currentTimeMillis()
                            )
                        }
                        Log.d(
                            TAG,
                            "event=lookup result=found orders=${result.orders.size} " +
                                "closed=${result.closedOrdersTotal} " +
                                "fromCache=${result.fromCache} stale=${result.isStale}"
                        )
                    }

                    is LookupResult.NotFound -> {
                        _state.update {
                            it.copy(
                                lookupStatus = LookupStatus.NOT_FOUND,
                                updatedAt = System.currentTimeMillis()
                            )
                        }
                        Log.d(TAG, "event=lookup result=not_found fromCache=${result.fromCache}")
                    }

                    is LookupResult.Ambiguous -> {
                        _state.update {
                            it.copy(
                                lookupStatus = LookupStatus.AMBIGUOUS,
                                updatedAt = System.currentTimeMillis()
                            )
                        }
                        Log.d(
                            TAG,
                            "event=lookup result=ambiguous candidates=${result.candidates.size}"
                        )
                    }

                    is LookupResult.NotConfigured -> {
                        _state.update {
                            it.copy(
                                lookupStatus = LookupStatus.NOT_CONFIGURED,
                                updatedAt = System.currentTimeMillis()
                            )
                        }
                        Log.d(TAG, "event=lookup result=not_configured")
                    }

                    is LookupResult.InvalidNumber -> {
                        _state.update {
                            it.copy(
                                lookupStatus = LookupStatus.INVALID,
                                updatedAt = System.currentTimeMillis()
                            )
                        }
                        Log.d(TAG, "event=lookup result=invalid_number")
                    }
                }
            } catch (e: LiveSkladException) {
                _state.update {
                    it.copy(
                        lookupStatus = LookupStatus.ERROR,
                        error = e.message,
                        updatedAt = System.currentTimeMillis()
                    )
                }
                Log.d(TAG, "event=lookup result=error type=${e::class.simpleName}")
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        lookupStatus = LookupStatus.ERROR,
                        error = "lookup_failed",
                        updatedAt = System.currentTimeMillis()
                    )
                }
                Log.d(TAG, "event=lookup result=error type=${e::class.simpleName}")
            }
        }
    }

    fun onCallStateChanged(state: Int) {
        val phase = when (state) {
            TelephonyManager.CALL_STATE_RINGING -> CallPhase.RINGING
            TelephonyManager.CALL_STATE_OFFHOOK -> CallPhase.ACTIVE
            TelephonyManager.CALL_STATE_IDLE -> CallPhase.ENDED
            else -> return
        }

        if (phase == CallPhase.ENDED) {
            deduplicator.reset()
        }

        _state.update {
            it.copy(
                phase = phase,
                updatedAt = System.currentTimeMillis()
            )
        }
        Log.d(TAG, "event=call_state phase=$phase")
    }

    private companion object {
        const val TAG = "LiveSkladCalls"
    }
}
