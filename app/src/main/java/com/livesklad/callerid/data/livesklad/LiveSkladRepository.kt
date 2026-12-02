package com.livesklad.callerid.data.livesklad

import android.util.Log
import com.livesklad.callerid.data.livesklad.api.ApiErrorMapper
import com.livesklad.callerid.data.livesklad.api.LiveSkladApi
import com.livesklad.callerid.data.livesklad.api.LiveSkladException
import com.livesklad.callerid.data.livesklad.api.TokenManager
import com.livesklad.callerid.data.livesklad.mapper.StatusCatalog
import com.livesklad.callerid.data.livesklad.mapper.toDomain
import com.livesklad.callerid.data.local.CacheTtl
import com.livesklad.callerid.data.local.CacheTtlProvider
import com.livesklad.callerid.data.local.DefaultCacheTtlProvider
import com.livesklad.callerid.data.local.LookupCacheStore
import com.livesklad.callerid.data.local.LookupType
import com.livesklad.callerid.domain.model.ConnectionTestResult
import com.livesklad.callerid.domain.model.LookupResult
import com.livesklad.callerid.domain.model.Order
import com.livesklad.callerid.settings.CredentialsProvider
import com.livesklad.callerid.util.NormalizedPhone
import com.livesklad.callerid.util.PhoneNumberNormalizer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

class LiveSkladRepository(
    private val api: LiveSkladApi,
    private val tokenManager: TokenManager,
    private val credentialsProvider: CredentialsProvider,
    private val normalizer: PhoneNumberNormalizer,
    private val cacheStore: LookupCacheStore,
    private val ttlProvider: CacheTtlProvider = DefaultCacheTtlProvider
) {

    suspend fun testConnection(login: String, password: String): ConnectionTestResult {
        val authResponse = execute { api.auth(login, password) }
        if (!authResponse.isSuccessful) {
            throw ApiErrorMapper.map(authResponse)
        }

        val auth = authResponse.body()
            ?: throw LiveSkladException.Malformed(IllegalStateException("Empty auth response"))

        val shopsResponse = execute { api.getShops(auth.token) }
        if (!shopsResponse.isSuccessful) {
            throw ApiErrorMapper.map(shopsResponse)
        }

        return ConnectionTestResult(
            remainRequest = auth.remainRequest,
            shopCount = shopsResponse.body()?.data?.size ?: 0
        )
    }

    suspend fun lookup(rawNumber: String): LookupResult {
        val normalized = normalizer.normalize(rawNumber)

        if (normalized.isHidden) {
            return LookupResult.InvalidNumber(normalized)
        }

        val e164 = normalized.e164
        if (!normalized.isValid || e164 == null) {
            return LookupResult.InvalidNumber(normalized)
        }

        val now = System.currentTimeMillis()
        val cachedLookup = readCachedLookup(e164)

        if (cachedLookup != null && cachedLookup.isFresh(now)) {
            when (cachedLookup.type) {
                LookupType.FOUND -> {
                    val cached = readCachedFound(e164, isStale = false)
                    if (cached != null) return cached
                }

                LookupType.NOT_FOUND -> {
                    return LookupResult.NotFound(normalized, fromCache = true)
                }
            }
        }

        if (credentialsProvider.load() == null) {
            return readCachedFound(e164, isStale = true)
                ?: LookupResult.NotConfigured
        }

        return try {
            val result = fetchFromApi(e164, normalized)
            cacheResult(e164, result)
            result
        } catch (e: LiveSkladException) {
            readCachedFound(e164, isStale = true) ?: throw e
        }
    }

    suspend fun clearCache() {
        cacheStore.clear()
    }

    private suspend fun fetchFromApi(
        e164: String,
        normalized: NormalizedPhone
    ): LookupResult {
        val response = tokenManager.withToken { token ->
            api.searchCounteragents(
                token = token,
                phone = e164,
                page = 1,
                pageSize = 50
            )
        }

        val exactMatches = response.data
            .filter { dto ->
                dto.phones.any { phone -> normalizer.toE164OrNull(phone) == e164 }
            }
            .distinctBy { it.id }

        if (exactMatches.isEmpty()) {
            return LookupResult.NotFound(normalized)
        }

        val customers = exactMatches.map { it.toDomain(normalizer) }

        if (customers.size > 1) {
            return LookupResult.Ambiguous(
                phone = normalized,
                candidates = customers
            )
        }

        val customerDto = exactMatches.first()
        val catalog = loadStatusCatalog()
        val activeOrders = loadActiveOrders(customerDto.id, catalog)
        val closed = if (activeOrders.isEmpty()) {
            loadClosedOrders(customerDto.id, catalog)
        } else {
            ClosedOrdersResult(emptyList(), 0)
        }

        return LookupResult.Found(
            customer = customers.first(),
            orders = activeOrders,
            closedOrders = closed.orders,
            closedOrdersTotal = closed.total
        )
    }

    private suspend fun cacheResult(e164: String, result: LookupResult) {
        runCatching {
            when (result) {
                is LookupResult.Found -> cacheStore.putFound(
                    normalizedPhone = e164,
                    customer = result.customer,
                    orders = result.orders + result.closedOrders,
                    ttlMillis = ttlProvider.positiveTtlMillis(),
                    closedTotal = result.closedOrdersTotal
                )

                is LookupResult.NotFound -> cacheStore.putNotFound(
                    normalizedPhone = e164,
                    ttlMillis = ttlProvider.negativeTtlMillis()
                )

                else -> Unit
            }
        }
    }

    private suspend fun readCachedLookup(e164: String) =
        runCatching { cacheStore.getLookup(e164) }.getOrNull()

    private suspend fun readCachedFound(
        e164: String,
        isStale: Boolean
    ): LookupResult.Found? {
        val lookup = readCachedLookup(e164) ?: return null
        if (lookup.type != LookupType.FOUND) return null

        val cached = runCatching { cacheStore.getFound(e164) }.getOrNull() ?: return null

        val allOrders = cached.orders

        return LookupResult.Found(
            customer = cached.customer,
            orders = sortOrders(allOrders.filterNot { it.isClosed }),
            fromCache = true,
            isStale = isStale,
            closedOrders = allOrders
                .filter { it.isClosed }
                .sortedByDescending { it.closedAt ?: it.createdAt.orEmpty() },
            closedOrdersTotal = cached.closedTotal
        )
    }

    private suspend fun loadStatusCatalog(): StatusCatalog {
        val now = System.currentTimeMillis()
        val cached = runCatching { cacheStore.getStatusCatalog() }.getOrNull()

        if (cached != null && cached.expiresAt > now) {
            return cached.catalog
        }

        val catalog = try {
            val response = tokenManager.withToken { token -> api.getStatuses(token) }
            StatusCatalog.from(response)
        } catch (e: LiveSkladException) {
            when (e) {
                is LiveSkladException.NotConfigured,
                is LiveSkladException.Unauthorized -> throw e

                else -> cached?.catalog ?: StatusCatalog.fallback()
            }
        }

        runCatching {
            cacheStore.putStatusCatalog(catalog, CacheTtl.STATUS_MS)
        }

        return catalog
    }

    private suspend fun loadActiveOrders(
        customerId: String,
        catalog: StatusCatalog
    ): List<Order> {
        val response = tokenManager.withToken { token ->
            api.getCompanyOrders(
                token = token,
                counteragentId = customerId,
                isVisible = true,
                page = 1,
                pageSize = 50,
                statusIds = catalog.activeIds,
                sort = "dateCreate DESC"
            )
        }

        return sortOrders(
            response.data
                .map { it.toDomain(catalog) }
                .filterNot { it.isClosed }
        )
    }

    /**
     * Закрытые заказы запрашиваются только когда активных нет.
     * Сбой этого запроса не должен ломать основную карточку.
     */
    private suspend fun loadClosedOrders(
        customerId: String,
        catalog: StatusCatalog
    ): ClosedOrdersResult {
        val closedIds = catalog.closedIds.toList()
        if (closedIds.isEmpty()) {
            Log.d(TAG, "event=closed_orders skipped=no_catalog")
            return ClosedOrdersResult(emptyList(), 0)
        }

        return runCatching {
            val response = tokenManager.withToken { token ->
                api.getCompanyOrders(
                    token = token,
                    counteragentId = customerId,
                    isVisible = true,
                    page = 1,
                    pageSize = 10,
                    statusIds = closedIds,
                    sort = "lastAction DESC"
                )
            }

            val closedOrders = response.data
                .map { it.toDomain(catalog) }
                .filter { it.isClosed }
            val total = maxOf(response.total ?: 0, closedOrders.size)
            val lastClosed = closedOrders.firstOrNull()
                ?: return@runCatching ClosedOrdersResult(emptyList(), total)

            val closedAt = lastClosed.closedAt ?: fetchClosedAt(lastClosed.id)
            Log.d(
                TAG,
                "event=closed_orders total=$total has_date_close=${closedAt != null}"
            )

            ClosedOrdersResult(
                orders = listOf(lastClosed.copy(closedAt = closedAt)),
                total = total
            )
        }.getOrElse { error ->
            Log.d(TAG, "event=closed_orders failed type=${error::class.simpleName}")
            ClosedOrdersResult(emptyList(), 0)
        }
    }

    private suspend fun fetchClosedAt(orderId: String): String? =
        runCatching {
            val body = tokenManager.withToken { token ->
                api.getOrderDetails(token, orderId)
            }
            val data = body["data"] as? JsonObject
            data?.stringOrNull("dateClose") ?: body.stringOrNull("dateClose")
        }.getOrNull()

    private fun JsonObject.stringOrNull(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private data class ClosedOrdersResult(
        val orders: List<Order>,
        val total: Int
    )

    private fun sortOrders(orders: List<Order>): List<Order> =
        orders.sortedWith(
            compareBy<Order> { statusPriority(it) }
                .thenByDescending { it.createdAt.orEmpty() }
        )

    private fun statusPriority(order: Order): Int = when {
        order.statusType == "finish" && order.statusName == "Готов" -> 0
        order.statusType == "inWork" || order.statusType == "wait" -> 1
        order.statusType == "new" -> 2
        else -> 3
    }

    private suspend fun <T> execute(block: suspend () -> Response<T>): Response<T> =
        try {
            block()
        } catch (e: SocketTimeoutException) {
            throw LiveSkladException.Timeout(e)
        } catch (e: IOException) {
            throw LiveSkladException.Network(e)
        } catch (e: SerializationException) {
            throw LiveSkladException.Malformed(e)
        }

    private companion object {
        const val TAG = "LiveSkladLookup"
    }
}
