package com.livesklad.callerid.domain.model

data class Order(
    val id: String,
    val number: String,
    val statusName: String,
    val statusType: String?,
    val statusColor: String?,
    val device: String,
    val typeDevice: String?,
    val serialNumber: String?,
    val problem: String?,
    val createdAt: String?,
    val soldPrice: Double,
    val paidAmount: Double,
    val paymentText: String?,
    val paymentKind: PaymentKind,
    val isClosed: Boolean,
    val shopName: String?,
    val masterName: String? = null,
    val isUrgent: Boolean = false,
    val closedAt: String? = null
)
