package com.livesklad.callerid.calls.card

import com.livesklad.callerid.calls.CallDetectionState
import com.livesklad.callerid.calls.CallPhase
import com.livesklad.callerid.calls.LookupStatus
import com.livesklad.callerid.calls.history.CallHistorySnapshot
import com.livesklad.callerid.calls.history.HistoryOrderSnapshot
import com.livesklad.callerid.domain.model.Order
import com.livesklad.callerid.domain.model.PaymentKind
import com.livesklad.callerid.settings.CardDisplayOptions
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

data class CallCardOrder(
    val number: String,
    val statusName: String,
    val statusColor: String?,
    val device: String,
    val paymentText: String?,
    val paymentKind: PaymentKind,
    val problem: String?,
    val masterName: String?,
    val shopName: String?,
    val serialNumber: String?,
    val isUrgent: Boolean,
    val ageText: String?
)

data class CallCardContent(
    val customerName: String?,
    val orders: List<CallCardOrder>,
    val hiddenOrdersCount: Int,
    val totalOrdersCount: Int,
    val fromCache: Boolean,
    val isStale: Boolean,
    val privacyHidden: Boolean,
    val activeOrdersTotal: Int = totalOrdersCount,
    val closedOrdersCount: Int = 0,
    val lastClosedOrder: CallCardOrder? = null,
    val lastClosedText: String? = null
)

object CallCardContentBuilder {

    const val MAX_VISIBLE_ORDERS = 3

    private val DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    fun build(
        state: CallDetectionState,
        hideDetails: Boolean,
        options: CardDisplayOptions = CardDisplayOptions()
    ): CallCardContent? {
        if (state.phase != CallPhase.RINGING) return null
        if (state.lookupStatus != LookupStatus.FOUND) return null

        val customer = state.customer ?: return null

        if (hideDetails) {
            return CallCardContent(
                customerName = null,
                orders = emptyList(),
                hiddenOrdersCount = 0,
                totalOrdersCount = 0,
                fromCache = state.fromCache,
                isStale = state.isStale,
                privacyHidden = true
            )
        }

        val filteredOrders = if (options.onlyWithDebt) {
            state.orders.filter { it.paymentKind == PaymentKind.REMAINING }
        } else {
            state.orders
        }
        val visibleOrders = filteredOrders.take(options.maxOrders)

        val hasActiveOrders = state.orders.isNotEmpty()
        val showClosed = !hasActiveOrders &&
            options.showClosedOrders &&
            state.closedOrdersTotal > 0 &&
            state.closedOrders.isNotEmpty()
        val lastClosed = if (showClosed) state.closedOrders.first() else null

        return CallCardContent(
            customerName = customer.name,
            orders = visibleOrders.map { order ->
                order.toCardOrder(orderAgeText(order.createdAt))
            },
            hiddenOrdersCount = (filteredOrders.size - visibleOrders.size).coerceAtLeast(0),
            totalOrdersCount = filteredOrders.size,
            fromCache = state.fromCache,
            isStale = state.isStale,
            privacyHidden = false,
            activeOrdersTotal = state.orders.size,
            closedOrdersCount = if (showClosed) state.closedOrdersTotal else 0,
            lastClosedOrder = lastClosed
                ?.toCardOrder(ageText = null)
                ?.copy(isUrgent = false),
            lastClosedText = lastClosed?.let { closedText(it) }
        )
    }

    private fun Order.toCardOrder(ageText: String?): CallCardOrder = CallCardOrder(
        number = number,
        statusName = statusName,
        statusColor = statusColor,
        device = device,
        paymentText = paymentText,
        paymentKind = paymentKind,
        problem = problem,
        masterName = masterName,
        shopName = shopName,
        serialNumber = serialNumber,
        isUrgent = isUrgent,
        ageText = ageText
    )

    fun buildFromSnapshot(
        customerName: String?,
        snapshot: CallHistorySnapshot?,
        options: CardDisplayOptions = CardDisplayOptions(),
        maxVisibleOrders: Int? = null
    ): CallCardContent? {
        if (snapshot == null) return null

        val filteredOrders = if (options.onlyWithDebt) {
            snapshot.orders.filter { it.paymentKind == PaymentKind.REMAINING.name }
        } else {
            snapshot.orders
        }
        val visibleOrders = maxVisibleOrders?.let { filteredOrders.take(it) }
            ?: filteredOrders

        val hasActiveOrders = snapshot.orders.isNotEmpty()
        val showClosed = !hasActiveOrders &&
            options.showClosedOrders &&
            snapshot.closedOrdersCount > 0 &&
            snapshot.lastClosedOrder != null
        val lastClosed = if (showClosed) snapshot.lastClosedOrder else null

        return CallCardContent(
            customerName = customerName,
            orders = visibleOrders.map { order ->
                order.toCardOrder(orderAgeText(order.createdAt))
            },
            hiddenOrdersCount = 0,
            totalOrdersCount = filteredOrders.size,
            fromCache = snapshot.fromCache,
            isStale = snapshot.isStale,
            privacyHidden = false,
            activeOrdersTotal = snapshot.orders.size,
            closedOrdersCount = if (showClosed) snapshot.closedOrdersCount else 0,
            lastClosedOrder = lastClosed
                ?.toCardOrder(ageText = null)
                ?.copy(isUrgent = false),
            lastClosedText = lastClosed?.let { closedText(it.closedAt, it.createdAt) }
        )
    }

    private fun HistoryOrderSnapshot.toCardOrder(ageText: String?): CallCardOrder =
        CallCardOrder(
            number = number,
            statusName = statusName,
            statusColor = statusColor,
            device = device,
            paymentText = paymentText,
            paymentKind = PaymentKind.entries.firstOrNull { it.name == paymentKind }
                ?: PaymentKind.NONE,
            problem = problem,
            masterName = masterName,
            shopName = shopName,
            serialNumber = serialNumber,
            isUrgent = isUrgent,
            ageText = ageText
        )

    private fun closedText(order: Order): String =
        closedText(order.closedAt, order.createdAt)

    private fun closedText(closedAt: String?, createdAt: String?): String {
        closedAt?.let { value ->
            parseInstant(value)?.let { instant ->
                val date = formatDate(instant)
                val age = closedAgeText(instant)
                return if (age != null) "Закрыт: $date · $age" else "Закрыт: $date"
            }
        }
        createdAt?.let { value ->
            parseInstant(value)?.let { instant ->
                return "Последний заказ от ${formatDate(instant)}"
            }
        }
        return "Дата закрытия неизвестна"
    }

    private fun parseInstant(value: String): Instant? =
        try {
            Instant.parse(value)
        } catch (_: Exception) {
            null
        }

    private fun formatDate(instant: Instant): String =
        DATE_FORMAT.format(instant.atZone(ZoneId.systemDefault()).toLocalDate())

    private fun closedAgeText(instant: Instant): String? {
        val closedDate = instant.atZone(ZoneId.systemDefault()).toLocalDate()
        val today = LocalDate.now()
        val days = ChronoUnit.DAYS.between(closedDate, today)

        if (days <= 0) return "сегодня"
        if (days == 1L) return "вчера"
        if (days < 30) return "$days ${daysWord(days)} назад"

        val period = Period.between(closedDate, today)
        return when {
            period.years > 0 ->
                "${period.years} ${yearsWord(period.years.toLong())} назад"
            period.months > 0 ->
                "${period.months} ${monthsWord(period.months.toLong())} назад"
            else -> "$days ${daysWord(days)} назад"
        }
    }

    private fun orderAgeText(createdAt: String?): String? {
        if (createdAt.isNullOrBlank()) return null
        return try {
            val created = Instant.parse(createdAt)
            val now = Instant.now()
            val days = Duration.between(created, now).toDays()
            when {
                days >= 1L -> "$days ${daysWord(days)} в работе"
                else -> {
                    val hours = Duration.between(created, now).toHours()
                    if (hours >= 1L) "$hours ч в работе" else "только что"
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun daysWord(days: Long): String {
        val mod100 = days % 100
        val mod10 = days % 10
        return when {
            mod100 in 11..14 -> "дней"
            mod10 == 1L -> "день"
            mod10 in 2..4 -> "дня"
            else -> "дней"
        }
    }

    private fun monthsWord(months: Long): String {
        val mod100 = months % 100
        val mod10 = months % 10
        return when {
            mod100 in 11..14 -> "месяцев"
            mod10 == 1L -> "месяц"
            mod10 in 2..4 -> "месяца"
            else -> "месяцев"
        }
    }

    private fun yearsWord(years: Long): String {
        val mod100 = years % 100
        val mod10 = years % 10
        return when {
            mod100 in 11..14 -> "лет"
            mod10 == 1L -> "год"
            mod10 in 2..4 -> "года"
            else -> "лет"
        }
    }
}
