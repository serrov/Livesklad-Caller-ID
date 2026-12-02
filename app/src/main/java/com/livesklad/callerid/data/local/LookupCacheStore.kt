package com.livesklad.callerid.data.local

import com.livesklad.callerid.data.livesklad.mapper.StatusCatalog
import com.livesklad.callerid.domain.model.Customer
import com.livesklad.callerid.domain.model.Order

interface LookupCacheStore {

    suspend fun getLookup(normalizedPhone: String): CachedLookup?

    suspend fun getFound(normalizedPhone: String): CachedFound?

    suspend fun putFound(
        normalizedPhone: String,
        customer: Customer,
        orders: List<Order>,
        ttlMillis: Long,
        closedTotal: Int = 0
    )

    suspend fun putNotFound(
        normalizedPhone: String,
        ttlMillis: Long
    )

    suspend fun getStatusCatalog(): CachedStatusCatalog?

    suspend fun putStatusCatalog(
        catalog: StatusCatalog,
        ttlMillis: Long
    )

    suspend fun clear()
}
