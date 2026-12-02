package com.livesklad.callerid.domain.model

import com.livesklad.callerid.util.NormalizedPhone

sealed interface LookupResult {

    data class Found(
        val customer: Customer,
        val orders: List<Order>,
        val fromCache: Boolean = false,
        val isStale: Boolean = false,
        val closedOrders: List<Order> = emptyList(),
        val closedOrdersTotal: Int = 0
    ) : LookupResult

    data class NotFound(
        val phone: NormalizedPhone,
        val fromCache: Boolean = false
    ) : LookupResult

    data class Ambiguous(
        val phone: NormalizedPhone,
        val candidates: List<Customer>
    ) : LookupResult

    data class InvalidNumber(
        val phone: NormalizedPhone
    ) : LookupResult

    data object NotConfigured : LookupResult
}

data class ConnectionTestResult(
    val remainRequest: Int?,
    val shopCount: Int
)
