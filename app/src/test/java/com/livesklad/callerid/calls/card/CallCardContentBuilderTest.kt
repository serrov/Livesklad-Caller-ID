package com.livesklad.callerid.calls.card

import com.livesklad.callerid.calls.CallDetectionState
import com.livesklad.callerid.calls.CallPhase
import com.livesklad.callerid.calls.LookupStatus
import com.livesklad.callerid.calls.history.CallHistorySnapshot
import com.livesklad.callerid.calls.history.HistoryOrderSnapshot
import com.livesklad.callerid.domain.model.Customer
import com.livesklad.callerid.domain.model.Order
import com.livesklad.callerid.domain.model.PaymentKind
import com.livesklad.callerid.settings.CardDisplayOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallCardContentBuilderTest {

    @Test
    fun foundCustomerBuildsCardForRingingCall() {
        val state = foundState(
            orders = listOf(
                order(number = "1001", paymentText = "К оплате: 1 000 ₽"),
                order(number = "1002", paymentText = "Оплачен", kind = PaymentKind.PAID)
            )
        )

        val content = CallCardContentBuilder.build(state, hideDetails = false)

        assertEquals("Иван", content?.customerName)
        assertEquals(2, content?.orders?.size)
        assertEquals("1001", content?.orders?.get(0)?.number)
        assertEquals("Готов", content?.orders?.get(0)?.statusName)
        assertEquals("Samsung Galaxy S9", content?.orders?.get(0)?.device)
        assertEquals("Не включается", content?.orders?.get(0)?.problem)
        assertEquals("Мастер", content?.orders?.get(0)?.masterName)
        assertEquals("К оплате: 1 000 ₽", content?.orders?.get(0)?.paymentText)
        assertEquals(PaymentKind.REMAINING, content?.orders?.get(0)?.paymentKind)
        assertEquals(0, content?.hiddenOrdersCount)
        assertFalse(content?.privacyHidden ?: true)
    }

    @Test
    fun privacyHidesCustomerAndOrders() {
        val state = foundState(
            orders = listOf(order(number = "1001"))
        )

        val content = CallCardContentBuilder.build(state, hideDetails = true)

        assertNull(content?.customerName)
        assertTrue(content?.orders?.isEmpty() ?: false)
        assertEquals(0, content?.hiddenOrdersCount)
        assertTrue(content?.privacyHidden ?: false)
    }

    @Test
    fun notFoundReturnsNoCard() {
        val state = CallDetectionState(
            phase = CallPhase.RINGING,
            lookupStatus = LookupStatus.NOT_FOUND
        )

        assertNull(CallCardContentBuilder.build(state, hideDetails = false))
    }

    @Test
    fun answeredCallReturnsNoCard() {
        val state = foundState(orders = listOf(order(number = "1001")))
            .copy(phase = CallPhase.ACTIVE)

        assertNull(CallCardContentBuilder.build(state, hideDetails = false))
    }

    @Test
    fun limitsVisibleOrders() {
        val state = foundState(
            orders = (1..5).map { index -> order(number = "100$index") }
        )

        val content = CallCardContentBuilder.build(state, hideDetails = false)

        assertEquals(CallCardContentBuilder.MAX_VISIBLE_ORDERS, content?.orders?.size)
        assertEquals(2, content?.hiddenOrdersCount)
    }

    @Test
    fun cardWithoutOrdersStillShowsCustomer() {
        val content = CallCardContentBuilder.build(
            foundState(orders = emptyList()),
            hideDetails = false
        )

        assertEquals("Иван", content?.customerName)
        assertTrue(content?.orders?.isEmpty() ?: false)
        assertEquals(0, content?.hiddenOrdersCount)
    }

    @Test
    fun displayOptionsLimitOrders() {
        val state = foundState(
            orders = (1..3).map { index -> order(number = "100$index") }
        )

        val content = CallCardContentBuilder.build(
            state,
            hideDetails = false,
            options = com.livesklad.callerid.settings.CardDisplayOptions(maxOrders = 1)
        )

        assertEquals(1, content?.orders?.size)
        assertEquals(2, content?.hiddenOrdersCount)
    }

    @Test
    fun onlyWithDebtFiltersPaidOrders() {
        val state = foundState(
            orders = listOf(
                order(number = "1001", paymentText = "К оплате: 1 000 ₽"),
                order(
                    number = "1002",
                    paymentText = "Оплачен",
                    kind = PaymentKind.PAID
                )
            )
        )

        val content = CallCardContentBuilder.build(
            state,
            hideDetails = false,
            options = com.livesklad.callerid.settings.CardDisplayOptions(
                onlyWithDebt = true
            )
        )

        assertEquals(1, content?.orders?.size)
        assertEquals("1001", content?.orders?.first()?.number)
        assertEquals(1, content?.totalOrdersCount)
    }

    @Test
    fun closedOrdersShownWhenNoActive() {
        val state = foundState(
            orders = emptyList(),
            closedOrders = listOf(closedOrder()),
            closedOrdersTotal = 3
        )

        val content = CallCardContentBuilder.build(state, hideDetails = false)!!

        assertTrue(content.orders.isEmpty())
        assertEquals(0, content.activeOrdersTotal)
        assertEquals(3, content.closedOrdersCount)
        assertEquals("9001", content.lastClosedOrder?.number)
        assertEquals("Выдан", content.lastClosedOrder?.statusName)
        assertTrue(content.lastClosedText?.startsWith("Закрыт: ") == true)
        assertTrue(content.lastClosedText?.contains("назад") == true)
    }

    @Test
    fun closedOrdersHiddenWhenActiveOrdersExist() {
        val state = foundState(
            orders = listOf(order(number = "1001")),
            closedOrders = listOf(closedOrder()),
            closedOrdersTotal = 3
        )

        val content = CallCardContentBuilder.build(state, hideDetails = false)!!

        assertEquals(0, content.closedOrdersCount)
        assertNull(content.lastClosedOrder)
    }

    @Test
    fun closedOrdersHiddenByOption() {
        val state = foundState(
            orders = emptyList(),
            closedOrders = listOf(closedOrder()),
            closedOrdersTotal = 3
        )

        val content = CallCardContentBuilder.build(
            state,
            hideDetails = false,
            options = com.livesklad.callerid.settings.CardDisplayOptions(
                showClosedOrders = false
            )
        )!!

        assertEquals(0, content.closedOrdersCount)
        assertNull(content.lastClosedOrder)
    }

    @Test
    fun closedOrdersHiddenWhenDebtFilterHidesActive() {
        val state = foundState(
            orders = listOf(
                order(number = "1002", paymentText = "Оплачен", kind = PaymentKind.PAID)
            ),
            closedOrders = listOf(closedOrder()),
            closedOrdersTotal = 3
        )

        val content = CallCardContentBuilder.build(
            state,
            hideDetails = false,
            options = com.livesklad.callerid.settings.CardDisplayOptions(
                onlyWithDebt = true
            )
        )!!

        assertTrue(content.orders.isEmpty())
        assertEquals(1, content.activeOrdersTotal)
        assertEquals(0, content.closedOrdersCount)
        assertNull(content.lastClosedOrder)
    }

    @Test
    fun closedTextFallsBackToCreatedAt() {
        val state = foundState(
            orders = emptyList(),
            closedOrders = listOf(closedOrder(closedAt = null)),
            closedOrdersTotal = 1
        )

        val content = CallCardContentBuilder.build(state, hideDetails = false)!!

        assertTrue(
            content.lastClosedText?.startsWith("Последний заказ от ") == true
        )
    }

    @Test
    fun closedTextShowsUnknownWhenNoDates() {
        val state = foundState(
            orders = emptyList(),
            closedOrders = listOf(closedOrder(closedAt = null, createdAt = null)),
            closedOrdersTotal = 1
        )

        val content = CallCardContentBuilder.build(state, hideDetails = false)!!

        assertEquals("Дата закрытия неизвестна", content.lastClosedText)
    }

    @Test
    fun privacyHidesClosedOrders() {
        val state = foundState(
            orders = emptyList(),
            closedOrders = listOf(closedOrder()),
            closedOrdersTotal = 3
        )

        val content = CallCardContentBuilder.build(state, hideDetails = true)!!

        assertEquals(0, content.closedOrdersCount)
        assertNull(content.lastClosedOrder)
    }

    @Test
    fun historyCardShowsAllSavedOrdersDespiteUiLimit() {
        val snapshot = CallHistorySnapshot(
            fromCache = false,
            isStale = false,
            closedOrdersCount = 0,
            orders = (1..5).map { number ->
                historyOrder("100$number")
            }
        )

        val content = CallCardContentBuilder.buildFromSnapshot(
            customerName = "Иван",
            snapshot = snapshot,
            options = CardDisplayOptions(maxOrders = 1)
        )!!

        assertEquals(5, content.orders.size)
        assertEquals(5, content.totalOrdersCount)
        assertEquals(0, content.hiddenOrdersCount)
    }

    @Test
    fun historyCardCollapsedShowsFirstOrderWithFullCount() {
        val snapshot = CallHistorySnapshot(
            fromCache = false,
            isStale = false,
            closedOrdersCount = 0,
            orders = (1..4).map { number ->
                historyOrder("100$number")
            }
        )

        val content = CallCardContentBuilder.buildFromSnapshot(
            customerName = "Иван",
            snapshot = snapshot,
            maxVisibleOrders = 1
        )!!

        assertEquals(1, content.orders.size)
        assertEquals("1001", content.orders.first().number)
        assertEquals(4, content.totalOrdersCount)
        assertEquals(0, content.hiddenOrdersCount)
    }

    @Test
    fun historyCardUsesCurrentDebtFilter() {
        val snapshot = CallHistorySnapshot(
            fromCache = false,
            isStale = false,
            closedOrdersCount = 0,
            orders = listOf(
                historyOrder("1001", PaymentKind.REMAINING),
                historyOrder("1002", PaymentKind.PAID)
            )
        )

        val content = CallCardContentBuilder.buildFromSnapshot(
            customerName = "Иван",
            snapshot = snapshot,
            options = CardDisplayOptions(onlyWithDebt = true)
        )!!

        assertEquals(1, content.orders.size)
        assertEquals("1001", content.orders.first().number)
        assertEquals(2, content.activeOrdersTotal)
    }

    @Test
    fun historyCardShowsSavedClosedFallback() {
        val snapshot = CallHistorySnapshot(
            fromCache = true,
            isStale = false,
            closedOrdersCount = 3,
            lastClosedOrder = historyOrder(
                number = "9001",
                kind = PaymentKind.PAID,
                closed = true
            ),
            orders = emptyList()
        )

        val content = CallCardContentBuilder.buildFromSnapshot(
            customerName = "Иван",
            snapshot = snapshot
        )!!

        assertEquals(3, content.closedOrdersCount)
        assertEquals("9001", content.lastClosedOrder?.number)
        assertFalse(content.lastClosedOrder?.isUrgent ?: true)
        assertTrue(content.lastClosedText?.startsWith("Закрыт: ") == true)
    }

    @Test
    fun historyCardRespectsClosedOrdersOption() {
        val snapshot = CallHistorySnapshot(
            fromCache = false,
            isStale = false,
            closedOrdersCount = 3,
            lastClosedOrder = historyOrder("9001", closed = true),
            orders = emptyList()
        )

        val content = CallCardContentBuilder.buildFromSnapshot(
            customerName = "Иван",
            snapshot = snapshot,
            options = CardDisplayOptions(showClosedOrders = false)
        )!!

        assertEquals(0, content.closedOrdersCount)
        assertNull(content.lastClosedOrder)
    }

    @Test
    fun historyCardWithoutSnapshotIsUnavailable() {
        assertNull(
            CallCardContentBuilder.buildFromSnapshot(
                customerName = "Иван",
                snapshot = null
            )
        )
    }

    private fun historyOrder(
        number: String,
        kind: PaymentKind = PaymentKind.REMAINING,
        closed: Boolean = false
    ) = HistoryOrderSnapshot(
        id = "history-$number",
        number = number,
        statusName = if (closed) "Выдан" else "Готов",
        device = "Samsung Galaxy S9",
        problem = "Не включается",
        masterName = "Мастер",
        shopName = "Мастерская",
        serialNumber = "SN-$number",
        paymentText = if (kind == PaymentKind.PAID) "Оплачен" else "К оплате: 1 000 ₽",
        paymentKind = kind.name,
        isUrgent = true,
        createdAt = "2026-11-30T10:00:00Z",
        closedAt = if (closed) "2026-12-01T10:00:00Z" else null
    )

    private fun foundState(
        orders: List<Order>,
        closedOrders: List<Order> = emptyList(),
        closedOrdersTotal: Int = 0
    ): CallDetectionState =
        CallDetectionState(
            phase = CallPhase.RINGING,
            lookupStatus = LookupStatus.FOUND,
            customer = Customer(
                id = "customer-1",
                name = "Иван",
                phones = listOf("+79991234567"),
                rating = null
            ),
            orders = orders,
            closedOrders = closedOrders,
            closedOrdersTotal = closedOrdersTotal,
            updatedAt = 1_000L
        )

    private fun order(
        number: String,
        paymentText: String = "К оплате: 1 000 ₽",
        kind: PaymentKind = PaymentKind.REMAINING
    ) = Order(
        id = "order-$number",
        number = number,
        statusName = "Готов",
        statusType = "finish",
        statusColor = "#00AA00",
        device = "Samsung Galaxy S9",
        typeDevice = null,
        serialNumber = null,
        problem = "Не включается",
        createdAt = "2026-11-30T10:00:00Z",
        soldPrice = 1_000.0,
        paidAmount = 0.0,
        paymentText = paymentText,
        paymentKind = kind,
        isClosed = false,
        shopName = null,
        masterName = "Мастер"
    )

    private fun closedOrder(
        number: String = "9001",
        closedAt: String? = "2026-11-12T10:00:00Z",
        createdAt: String? = "2026-11-01T10:00:00Z"
    ) = Order(
        id = "closed-$number",
        number = number,
        statusName = "Выдан",
        statusType = "closed",
        statusColor = "#8C9597",
        device = "Samsung Galaxy S9",
        typeDevice = null,
        serialNumber = null,
        problem = "Замена экрана",
        createdAt = createdAt,
        soldPrice = 1_000.0,
        paidAmount = 1_000.0,
        paymentText = "Оплачен",
        paymentKind = PaymentKind.PAID,
        isClosed = true,
        shopName = null,
        masterName = "Мастер",
        closedAt = closedAt
    )
}
