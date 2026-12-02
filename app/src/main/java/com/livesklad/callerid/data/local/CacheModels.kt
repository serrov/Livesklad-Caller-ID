package com.livesklad.callerid.data.local

import com.livesklad.callerid.data.livesklad.mapper.StatusCatalog
import com.livesklad.callerid.domain.model.Customer
import com.livesklad.callerid.domain.model.Order

enum class LookupType {
    FOUND,
    NOT_FOUND
}

data class CachedLookup(
    val type: LookupType,
    val customerId: String?,
    val expiresAt: Long
) {
    fun isFresh(nowMillis: Long): Boolean = expiresAt > nowMillis
}

data class CachedFound(
    val customer: Customer,
    val orders: List<Order>,
    val closedTotal: Int = 0
)

data class CachedStatusCatalog(
    val catalog: StatusCatalog,
    val expiresAt: Long
)

object CacheTtl {
    const val POSITIVE_MS = 10 * 60 * 1000L
    const val NEGATIVE_MS = 2 * 60 * 1000L
    const val STATUS_MS = 24 * 60 * 60 * 1000L
}
