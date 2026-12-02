package com.livesklad.callerid.data.livesklad.mapper

import com.livesklad.callerid.data.livesklad.dto.OrderDto
import com.livesklad.callerid.domain.model.Order
import com.livesklad.callerid.domain.model.OrderPayment

fun OrderDto.toDomain(catalog: StatusCatalog): Order {
    val statusId = status?.id
    val statusName = status?.name?.trim().orEmpty().ifBlank { "Без статуса" }
    val isClosed = catalog.isClosed(statusId, statusName)

    val soldPrice = summ?.soldPrice ?: summ?.price ?: 0.0
    val paidAmount = cash?.summ ?: 0.0
    val payment = OrderPayment.calculate(soldPrice, paidAmount, statusName)

    val deviceName = device?.trim().orEmpty()
        .ifBlank { typeDevice?.trim().orEmpty() }
        .ifBlank { "Устройство не указано" }

    return Order(
        id = id,
        number = number?.trim().orEmpty(),
        statusName = statusName,
        statusType = status?.type,
        statusColor = status?.color,
        device = deviceName,
        typeDevice = typeDevice,
        serialNumber = sn,
        problem = problem
            .map(String::trim)
            .filter(String::isNotEmpty)
            .joinToString("; ")
            .ifBlank { null },
        createdAt = dateCreate,
        soldPrice = soldPrice,
        paidAmount = paidAmount,
        paymentText = payment.text,
        paymentKind = payment.kind,
        isClosed = isClosed,
        shopName = shop?.name,
        masterName = manager?.name?.trim()?.ifBlank { null },
        isUrgent = isUrgent == true,
        closedAt = dateClose
    )
}
