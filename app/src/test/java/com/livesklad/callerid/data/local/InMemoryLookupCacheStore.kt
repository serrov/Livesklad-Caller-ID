package com.livesklad.callerid.data.local

import com.livesklad.callerid.data.livesklad.mapper.StatusCatalog
import com.livesklad.callerid.domain.model.Customer
import com.livesklad.callerid.domain.model.Order

class InMemoryLookupCacheStore : LookupCacheStore {

    private val lookups = mutableMapOf<String, CachedLookup>()
    private val found = mutableMapOf<String, CachedFound>()
    private var statusCatalog: CachedStatusCatalog? = null

    override suspend fun getLookup(normalizedPhone: String): CachedLookup? =
        lookups[normalizedPhone]

    override suspend fun getFound(normalizedPhone: String): CachedFound? =
        found[normalizedPhone]

    override suspend fun putFound(
        normalizedPhone: String,
        customer: Customer,
        orders: List<Order>,
        ttlMillis: Long,
        closedTotal: Int
    ) {
        val now = System.currentTimeMillis()
        lookups[normalizedPhone] = CachedLookup(
            type = LookupType.FOUND,
            customerId = customer.id,
            expiresAt = now + ttlMillis
        )
        found[normalizedPhone] = CachedFound(customer, orders, closedTotal)
    }

    override suspend fun putNotFound(normalizedPhone: String, ttlMillis: Long) {
        val now = System.currentTimeMillis()
        lookups[normalizedPhone] = CachedLookup(
            type = LookupType.NOT_FOUND,
            customerId = null,
            expiresAt = now + ttlMillis
        )
        found.remove(normalizedPhone)
    }

    override suspend fun getStatusCatalog(): CachedStatusCatalog? = statusCatalog

    override suspend fun putStatusCatalog(catalog: StatusCatalog, ttlMillis: Long) {
        val now = System.currentTimeMillis()
        statusCatalog = CachedStatusCatalog(
            catalog = catalog,
            expiresAt = now + ttlMillis
        )
    }

    override suspend fun clear() {
        lookups.clear()
        found.clear()
        statusCatalog = null
    }
}
