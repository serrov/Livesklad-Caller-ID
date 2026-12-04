package com.livesklad.callerid.calls.history

import com.livesklad.callerid.calls.CallDetectionState
import com.livesklad.callerid.calls.CallPhase
import com.livesklad.callerid.calls.LookupStatus
import com.livesklad.callerid.data.local.room.CallHistoryEntity
import com.livesklad.callerid.data.local.room.toDomain
import com.livesklad.callerid.data.local.room.toSnapshot
import com.livesklad.callerid.domain.model.Customer
import com.livesklad.callerid.domain.model.Order
import com.livesklad.callerid.domain.model.PaymentKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallHistorySnapshotTest {

    @Test
    fun snapshotRoundTripsAllOrders() {
        val snapshot = CallHistorySnapshot(
            fromCache = true,
            isStale = false,
            closedOrdersCount = 4,
            lastClosedOrder = order("9001", closed = true).toSnapshot(),
            orders = listOf(
                order("1001").toSnapshot(),
                order("1002", paymentKind = PaymentKind.PAID).toSnapshot()
            )
        )

        val encoded = CallHistorySnapshotCodec.encode(snapshot)
        val decoded = CallHistorySnapshotCodec.decode(
            encoded,
            CallHistorySnapshot.CURRENT_VERSION
        )

        assertEquals(snapshot, decoded)
        assertEquals(2, decoded?.orders?.size)
        assertEquals(4, decoded?.closedOrdersCount)
    }

    @Test
    fun corruptSnapshotIsIgnored() {
        assertNull(CallHistorySnapshotCodec.decode("{broken", 1))
    }

    @Test
    fun unknownFutureSnapshotVersionIsIgnored() {
        val encoded = CallHistorySnapshotCodec.encode(
            CallHistorySnapshot(
                fromCache = false,
                isStale = false,
                closedOrdersCount = 0
            )
        )

        assertNull(
            CallHistorySnapshotCodec.decode(
                encoded,
                CallHistorySnapshot.CURRENT_VERSION + 1
            )
        )
    }

    @Test
    fun stateSnapshotContainsEveryActiveOrderAndClosedFallback() {
        val closed = order("9001", closed = true)
        val state = CallDetectionState(
            phase = CallPhase.RINGING,
            lookupStatus = LookupStatus.FOUND,
            customer = customer(),
            orders = (1..5).map { number -> order("100$number") },
            closedOrders = listOf(closed),
            closedOrdersTotal = 7,
            fromCache = true,
            isStale = true
        )

        val snapshot = state.toHistorySnapshot()

        assertNotNull(snapshot)
        assertEquals(5, snapshot?.orders?.size)
        assertEquals(7, snapshot?.closedOrdersCount)
        assertEquals("9001", snapshot?.lastClosedOrder?.number)
        assertTrue(snapshot?.fromCache == true)
        assertTrue(snapshot?.isStale == true)
    }

    @Test
    fun notFoundStateHasNoSnapshot() {
        val state = CallDetectionState(
            phase = CallPhase.RINGING,
            lookupStatus = LookupStatus.NOT_FOUND
        )

        assertNull(state.toHistorySnapshot())
    }

    @Test
    fun entityRestoresSnapshotFromJson() {
        val snapshot = CallHistorySnapshot(
            fromCache = false,
            isStale = false,
            closedOrdersCount = 1,
            lastClosedOrder = order("9001", closed = true).toSnapshot(),
            orders = listOf(order("1001").toSnapshot())
        )

        val entity = CallHistoryEntity(
            callId = 1,
            timestamp = 2,
            normalizedNumber = "+79991234567",
            hidden = false,
            resultType = HistoryResult.FOUND.name,
            customerName = "Иван",
            ordersCount = 1,
            detailsJson = CallHistorySnapshotCodec.encode(snapshot),
            detailsVersion = CallHistorySnapshot.CURRENT_VERSION
        )

        val entry = entity.toDomain()

        assertTrue(entry.hasDetails)
        assertEquals(snapshot, entity.toSnapshot())
        assertEquals("1001", entity.toSnapshot()?.orders?.first()?.number)
    }

    @Test
    fun oldEntityWithoutSnapshotStillMaps() {
        val entity = CallHistoryEntity(
            callId = 1,
            timestamp = 2,
            normalizedNumber = "+79991234567",
            hidden = false,
            resultType = HistoryResult.FOUND.name,
            customerName = "Иван",
            ordersCount = 3
        )

        val entry = entity.toDomain()

        assertFalse(entry.hasDetails)
        assertNull(entity.toSnapshot())
        assertEquals(3, entry.ordersCount)
        assertFalse(entry.hidden)
    }

    private fun customer() = Customer(
        id = "customer-1",
        name = "Иван",
        phones = listOf("+79991234567"),
        rating = null
    )

    private fun order(
        number: String,
        paymentKind: PaymentKind = PaymentKind.REMAINING,
        closed: Boolean = false
    ) = Order(
        id = "order-$number",
        number = number,
        statusName = if (closed) "Выдан" else "Готов",
        statusType = if (closed) "closed" else "finish",
        statusColor = "#00AA00",
        device = "Samsung Galaxy S9",
        typeDevice = null,
        serialNumber = "SN-$number",
        problem = "Не включается",
        createdAt = "2026-11-30T10:00:00Z",
        soldPrice = 1_000.0,
        paidAmount = 0.0,
        paymentText = if (paymentKind == PaymentKind.PAID) "Оплачен" else "К оплате: 1 000 ₽",
        paymentKind = paymentKind,
        isClosed = closed,
        shopName = "Мастерская",
        masterName = "Мастер",
        isUrgent = true,
        closedAt = if (closed) "2026-12-01T10:00:00Z" else null
    )

    private fun Order.toSnapshot() = HistoryOrderSnapshot(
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
}
