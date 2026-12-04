package com.livesklad.callerid.calls.history

import com.livesklad.callerid.calls.CallDetectionState
import com.livesklad.callerid.calls.LookupStatus
import com.livesklad.callerid.domain.model.Order
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class CallHistorySnapshot(
    val version: Int = CURRENT_VERSION,
    val fromCache: Boolean,
    val isStale: Boolean,
    val closedOrdersCount: Int,
    val lastClosedOrder: HistoryOrderSnapshot? = null,
    val orders: List<HistoryOrderSnapshot> = emptyList()
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

@Serializable
data class HistoryOrderSnapshot(
    val id: String,
    val number: String,
    val statusName: String,
    val statusColor: String? = null,
    val device: String,
    val problem: String? = null,
    val masterName: String? = null,
    val shopName: String? = null,
    val serialNumber: String? = null,
    val paymentText: String? = null,
    val paymentKind: String,
    val isUrgent: Boolean,
    val createdAt: String? = null,
    val closedAt: String? = null
)

object CallHistorySnapshotCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun encode(snapshot: CallHistorySnapshot): String =
        json.encodeToString(CallHistorySnapshot.serializer(), snapshot)

    fun isSupportedVersion(version: Int): Boolean =
        version in 1..CallHistorySnapshot.CURRENT_VERSION

    fun decode(value: String?, version: Int): CallHistorySnapshot? {
        if (value.isNullOrBlank()) return null
        if (!isSupportedVersion(version)) return null
        return try {
            json.decodeFromString(CallHistorySnapshot.serializer(), value)
        } catch (_: Exception) {
            null
        }
    }
}

fun CallDetectionState.toHistorySnapshot(): CallHistorySnapshot? {
    if (lookupStatus != LookupStatus.FOUND) return null

    return CallHistorySnapshot(
        fromCache = fromCache,
        isStale = isStale,
        closedOrdersCount = closedOrdersTotal,
        lastClosedOrder = closedOrders.firstOrNull()?.toHistoryOrder(),
        orders = orders.map { it.toHistoryOrder() }
    )
}

private fun Order.toHistoryOrder(): HistoryOrderSnapshot =
    HistoryOrderSnapshot(
        id = id,
        number = number,
        statusName = statusName,
        statusColor = statusColor,
        device = device,
        problem = problem,
        masterName = masterName,
        shopName = shopName,
        serialNumber = serialNumber,
        paymentText = paymentText,
        paymentKind = paymentKind.name,
        isUrgent = isUrgent,
        createdAt = createdAt,
        closedAt = closedAt
    )
