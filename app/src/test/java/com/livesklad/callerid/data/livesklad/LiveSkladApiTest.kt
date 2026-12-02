package com.livesklad.callerid.data.livesklad

import com.livesklad.callerid.data.livesklad.api.LiveSkladApi
import com.livesklad.callerid.data.livesklad.api.LiveSkladApiFactory
import com.livesklad.callerid.data.livesklad.api.LiveSkladException
import com.livesklad.callerid.data.livesklad.api.TokenManager
import com.livesklad.callerid.data.local.CacheTtl
import com.livesklad.callerid.data.local.CacheTtlProvider
import com.livesklad.callerid.data.local.InMemoryLookupCacheStore
import com.livesklad.callerid.domain.model.Customer
import com.livesklad.callerid.domain.model.LookupResult
import com.livesklad.callerid.domain.model.Order
import com.livesklad.callerid.domain.model.PaymentKind
import com.livesklad.callerid.settings.ApiCredentialsStore
import com.livesklad.callerid.settings.CredentialsProvider
import com.livesklad.callerid.util.PhoneNumberNormalizer
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class LiveSkladApiTest {

    private lateinit var server: MockWebServer
    private lateinit var api: LiveSkladApi
    private lateinit var tokenManager: TokenManager
    private lateinit var cacheStore: InMemoryLookupCacheStore

    private val credentials = ApiCredentialsStore.Credentials(
        login = "login",
        password = "password"
    )

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = LiveSkladApiFactory.create(baseUrl = server.url("/").toString())
        tokenManager = TokenManager(
            api = api,
            credentialsProvider = FakeCredentialsProvider(credentials)
        )
        cacheStore = InMemoryLookupCacheStore()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun authenticatesAndSearchesCounteragents() = runTest {
        server.enqueue(jsonResponse(AUTH_JSON))
        server.enqueue(jsonResponse(COUNTERAGENTS_JSON))

        val result = tokenManager.withToken { token ->
            api.searchCounteragents(token, "+79991234567")
        }

        assertEquals("c1", result.data.first().id)

        val authRequest = server.takeRequest()
        assertEquals("/auth", authRequest.path)

        val searchRequest = server.takeRequest()
        assertEquals("token1", searchRequest.getHeader("Authorization"))
        assertTrue(searchRequest.path.orEmpty().startsWith("/counteragents"))
    }

    @Test
    fun refreshesTokenAfter401AndRetriesOnce() = runTest {
        server.enqueue(jsonResponse(AUTH_JSON))
        server.enqueue(jsonResponse(UNAUTHORIZED_JSON, code = 401))
        server.enqueue(jsonResponse(AUTH_JSON.replace("token1", "token2")))
        server.enqueue(jsonResponse(COUNTERAGENTS_JSON))

        val result = tokenManager.withToken { token ->
            api.searchCounteragents(token, "+79991234567")
        }

        assertEquals("c1", result.data.first().id)

        server.takeRequest() // auth token1
        server.takeRequest() // 401
        val secondAuth = server.takeRequest()
        assertEquals("/auth", secondAuth.path)
        val retry = server.takeRequest()
        assertEquals("token2", retry.getHeader("Authorization"))
    }

    @Test
    fun maps429ToRateLimited() = runTest {
        server.enqueue(jsonResponse(AUTH_JSON))
        server.enqueue(
            jsonResponse(
                """{"error":{"statusCode":429,"message":"Too Many Requests","expireDate":"2026-12-01T00:00:00Z"}}""",
                code = 429
            )
        )

        try {
            tokenManager.withToken { token -> api.getShops(token) }
            fail("Expected RateLimited")
        } catch (e: LiveSkladException.RateLimited) {
            assertEquals("2026-12-01T00:00:00Z", e.expireDate)
        }
    }

    @Test
    fun maps403ToForbidden() = runTest {
        server.enqueue(jsonResponse(AUTH_JSON))
        server.enqueue(
            jsonResponse(
                """{"error":{"statusCode":403,"message":"Forbidden","expireDate":"2026-12-01T00:00:00Z"}}""",
                code = 403
            )
        )

        try {
            tokenManager.withToken { token -> api.getShops(token) }
            fail("Expected Forbidden")
        } catch (e: LiveSkladException.Forbidden) {
            assertEquals("2026-12-01T00:00:00Z", e.expireDate)
        }
    }

    @Test
    fun lookupReturnsCustomerAndActiveOrders() = runTest {
        val repository = LiveSkladRepository(
            api = api,
            tokenManager = tokenManager,
            credentialsProvider = FakeCredentialsProvider(credentials),
            normalizer = PhoneNumberNormalizer(),
            cacheStore = cacheStore
        )

        server.enqueue(jsonResponse(AUTH_JSON))
        server.enqueue(jsonResponse(COUNTERAGENTS_JSON))
        server.enqueue(jsonResponse(STATUSES_JSON))
        server.enqueue(jsonResponse(ORDERS_JSON))

        val result = repository.lookup("8 999 123-45-67")

        assertTrue(result is LookupResult.Found)
        val found = result as LookupResult.Found
        assertEquals("Client", found.customer.name)
        assertEquals(1, found.orders.size)
        assertEquals("A1", found.orders.first().number)
        assertEquals("Готов", found.orders.first().statusName)
        assertEquals(PaymentKind.REMAINING, found.orders.first().paymentKind)
        assertEquals("Не заряжается", found.orders.first().problem)
        assertEquals("Master", found.orders.first().masterName)
        assertEquals("Shop", found.orders.first().shopName)
        assertEquals("SN1", found.orders.first().serialNumber)
        assertTrue(found.orders.first().isUrgent)

        server.takeRequest() // auth
        val search = server.takeRequest()
        assertTrue(search.path.orEmpty().contains("/counteragents"))
        assertTrue(search.path.orEmpty().contains("phone="))

        server.takeRequest() // statuses
        val orders = server.takeRequest()
        assertTrue(orders.path.orEmpty().contains("/company/orders"))
        assertTrue(orders.path.orEmpty().contains("counteragentId=c1"))
        assertTrue(orders.path.orEmpty().contains("statusIds"))
        assertEquals(4, server.requestCount)
    }

    @Test
    fun lookupFetchesClosedOrderWhenNoActiveOrders() = runTest {
        val repository = repository()

        server.enqueue(jsonResponse(AUTH_JSON))
        server.enqueue(jsonResponse(COUNTERAGENTS_JSON))
        server.enqueue(jsonResponse(STATUSES_JSON))
        server.enqueue(jsonResponse(EMPTY_ORDERS_JSON))
        server.enqueue(jsonResponse(CLOSED_ORDERS_JSON))
        server.enqueue(jsonResponse(ORDER_DETAILS_JSON))

        val result = repository.lookup("8 999 123-45-67")

        assertTrue(result is LookupResult.Found)
        val found = result as LookupResult.Found
        assertTrue(found.orders.isEmpty())
        assertEquals(12, found.closedOrdersTotal)
        assertEquals(1, found.closedOrders.size)
        val closed = found.closedOrders.first()
        assertEquals("A2", closed.number)
        assertEquals("Выдан", closed.statusName)
        assertEquals("2026-11-12T10:00:00Z", closed.closedAt)
        assertEquals("2026-10-01T10:00:00Z", closed.createdAt)

        server.takeRequest() // auth
        server.takeRequest() // counteragents
        server.takeRequest() // statuses
        val activeRequest = server.takeRequest()
        assertTrue(activeRequest.path.orEmpty().contains("statusIds"))
        val closedRequest = server.takeRequest()
        assertTrue(closedRequest.path.orEmpty().contains("/company/orders"))
        assertTrue(closedRequest.path.orEmpty().contains("statusIds"))
        assertTrue(closedRequest.path.orEmpty().contains("s1"))
        assertTrue(closedRequest.path.orEmpty().contains("sort=lastAction"))
        val detailsRequest = server.takeRequest()
        assertEquals("/orders/o2", detailsRequest.path)
    }

    @Test
    fun closedOrderFallsBackWhenDetailsFail() = runTest {
        val repository = repository()

        server.enqueue(jsonResponse(AUTH_JSON))
        server.enqueue(jsonResponse(COUNTERAGENTS_JSON))
        server.enqueue(jsonResponse(STATUSES_JSON))
        server.enqueue(jsonResponse(EMPTY_ORDERS_JSON))
        server.enqueue(jsonResponse(CLOSED_ORDERS_JSON))
        server.enqueue(jsonResponse(SERVER_ERROR_JSON, code = 500))

        val found = repository.lookup("8 999 123-45-67") as LookupResult.Found
        val closed = found.closedOrders.first()
        assertNull(closed.closedAt)
        assertEquals("2026-10-01T10:00:00Z", closed.createdAt)
    }

    @Test
    fun closedOrderReadsTopLevelDateClose() = runTest {
        val repository = repository()

        server.enqueue(jsonResponse(AUTH_JSON))
        server.enqueue(jsonResponse(COUNTERAGENTS_JSON))
        server.enqueue(jsonResponse(STATUSES_JSON))
        server.enqueue(jsonResponse(EMPTY_ORDERS_JSON))
        server.enqueue(jsonResponse(CLOSED_ORDERS_JSON))
        server.enqueue(jsonResponse(ORDER_DETAILS_TOP_LEVEL_JSON))

        val found = repository.lookup("8 999 123-45-67") as LookupResult.Found
        assertEquals("2026-11-12T10:00:00Z", found.closedOrders.first().closedAt)
    }

    @Test
    fun lookupUsesCachedClosedOrder() = runTest {
        val repository = repository()
        cacheStore.putFound(
            normalizedPhone = "+79991234567",
            customer = cachedCustomer(),
            orders = listOf(cachedClosedOrder()),
            ttlMillis = CacheTtl.POSITIVE_MS,
            closedTotal = 12
        )

        val result = repository.lookup("8 999 123-45-67") as LookupResult.Found

        assertTrue(result.fromCache)
        assertEquals(12, result.closedOrdersTotal)
        assertEquals(1, result.closedOrders.size)
        assertEquals("o-closed", result.closedOrders.first().id)
        assertEquals("2026-11-12T10:00:00Z", result.closedOrders.first().closedAt)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun lookupReturnsNotFoundForUnknownNumber() = runTest {
        val repository = LiveSkladRepository(
            api = api,
            tokenManager = tokenManager,
            credentialsProvider = FakeCredentialsProvider(credentials),
            normalizer = PhoneNumberNormalizer(),
            cacheStore = cacheStore
        )

        server.enqueue(jsonResponse(AUTH_JSON))
        server.enqueue(jsonResponse("""{"data":[],"total":0,"remainRequest":98}"""))

        val result = repository.lookup("+79990000000")

        assertTrue(result is LookupResult.NotFound)
    }

    @Test
    fun lookupUsesFreshCacheWithoutNetwork() = runTest {
        val repository = repository()
        cacheStore.putFound(
            normalizedPhone = "+79991234567",
            customer = cachedCustomer(),
            orders = listOf(cachedOrder()),
            ttlMillis = CacheTtl.POSITIVE_MS
        )

        val result = repository.lookup("8 999 123-45-67")

        assertTrue(result is LookupResult.Found)
        val found = result as LookupResult.Found
        assertTrue(found.fromCache)
        assertTrue(!found.isStale)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun lookupUsesNegativeCacheWithoutNetwork() = runTest {
        val repository = repository()
        cacheStore.putNotFound(
            normalizedPhone = "+79990000000",
            ttlMillis = CacheTtl.NEGATIVE_MS
        )

        val result = repository.lookup("+79990000000")

        assertTrue(result is LookupResult.NotFound)
        assertTrue((result as LookupResult.NotFound).fromCache)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun staleCacheReturnedWhenApiFails() = runTest {
        val repository = repository()
        cacheStore.putFound(
            normalizedPhone = "+79991234567",
            customer = cachedCustomer(),
            orders = listOf(cachedOrder()),
            ttlMillis = -1
        )

        server.enqueue(jsonResponse(AUTH_JSON))
        server.enqueue(
            jsonResponse(
                """{"error":{"statusCode":500,"message":"Server error"}}""",
                code = 500
            )
        )

        val result = repository.lookup("8 999 123-45-67")

        assertTrue(result is LookupResult.Found)
        val found = result as LookupResult.Found
        assertTrue(found.fromCache)
        assertTrue(found.isStale)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun repositoryUsesConfiguredPositiveTtl() = runTest {
        val repository = LiveSkladRepository(
            api = api,
            tokenManager = tokenManager,
            credentialsProvider = FakeCredentialsProvider(credentials),
            normalizer = PhoneNumberNormalizer(),
            cacheStore = cacheStore,
            ttlProvider = fixedTtl(positive = 1_234L, negative = 5_678L)
        )

        server.enqueue(jsonResponse(AUTH_JSON))
        server.enqueue(jsonResponse(COUNTERAGENTS_JSON))
        server.enqueue(jsonResponse(STATUSES_JSON))
        server.enqueue(jsonResponse(ORDERS_JSON))

        val before = System.currentTimeMillis()
        repository.lookup("8 999 123-45-67")

        val cached = cacheStore.getLookup("+79991234567")
        val ttl = cached!!.expiresAt - before
        assertTrue("ttl=$ttl", ttl in 1_234L..3_000L)
    }

    @Test
    fun repositoryUsesConfiguredNegativeTtl() = runTest {
        val repository = LiveSkladRepository(
            api = api,
            tokenManager = tokenManager,
            credentialsProvider = FakeCredentialsProvider(credentials),
            normalizer = PhoneNumberNormalizer(),
            cacheStore = cacheStore,
            ttlProvider = fixedTtl(positive = 1_234L, negative = 5_678L)
        )

        server.enqueue(jsonResponse(AUTH_JSON))
        server.enqueue(jsonResponse("""{"data":[],"total":0,"remainRequest":98}"""))

        val before = System.currentTimeMillis()
        repository.lookup("+79990000000")

        val cached = cacheStore.getLookup("+79990000000")
        val ttl = cached!!.expiresAt - before
        assertTrue("ttl=$ttl", ttl in 5_678L..8_000L)
    }

    private fun fixedTtl(positive: Long, negative: Long): CacheTtlProvider =
        object : CacheTtlProvider {
            override fun positiveTtlMillis(): Long = positive
            override fun negativeTtlMillis(): Long = negative
        }

    private fun repository(): LiveSkladRepository = LiveSkladRepository(
        api = api,
        tokenManager = tokenManager,
        credentialsProvider = FakeCredentialsProvider(credentials),
        normalizer = PhoneNumberNormalizer(),
        cacheStore = cacheStore
    )

    private fun cachedCustomer(): Customer = Customer(
        id = "c-cache",
        name = "Cached Client",
        phones = listOf("8 (999) 123-45-67"),
        rating = 0
    )

    private fun cachedOrder(): Order = Order(
        id = "o-cache",
        number = "A-CACHE",
        statusName = "Готов",
        statusType = "finish",
        statusColor = "#00B86A",
        device = "Cached device",
        typeDevice = "Телефон",
        serialNumber = null,
        problem = null,
        createdAt = "2026-11-30T10:00:00Z",
        soldPrice = 1000.0,
        paidAmount = 0.0,
        paymentText = "К оплате: 1 000 ₽",
        paymentKind = PaymentKind.REMAINING,
        isClosed = false,
        shopName = "Shop"
    )

    private fun cachedClosedOrder(): Order = cachedOrder().copy(
        id = "o-closed",
        number = "A-CLOSED",
        statusName = "Выдан",
        statusType = "closed",
        isClosed = true,
        closedAt = "2026-11-12T10:00:00Z"
    )

    private fun jsonResponse(body: String, code: Int = 200): MockResponse =
        MockResponse()
            .setResponseCode(code)
            .setHeader("Content-Type", "application/json")
            .setBody(body)

    private class FakeCredentialsProvider(
        private val credentials: ApiCredentialsStore.Credentials?
    ) : CredentialsProvider {
        override fun load(): ApiCredentialsStore.Credentials? = credentials
    }

    private companion object {
        const val AUTH_JSON = """{"token":"token1","ttl":900,"remainRequest":99}"""

        const val UNAUTHORIZED_JSON =
            """{"error":{"statusCode":401,"name":"Error","message":"Access denied"}}"""

        const val COUNTERAGENTS_JSON = """
            {
              "data": [
                {
                  "id": "c1",
                  "name": "Client",
                  "phones": ["+7 (999) 123-45-67"],
                  "rating": 0
                },
                {
                  "id": "c2",
                  "name": "Other",
                  "phones": ["+7 (999) 000-00-00"],
                  "rating": 0
                }
              ],
              "total": 2,
              "remainRequest": 97
            }
        """

        const val STATUSES_JSON = """
            {
              "data": {
                "finish": {
                  "description": "Готовые",
                  "elements": [
                    {"id": "s3", "name": "Готов", "color": "#00B86A"},
                    {"id": "s2", "name": "Отказ клиента от заказа", "color": "#C1C1C1"},
                    {"id": "s4", "name": "Утилизирован", "color": "#F90A0D"}
                  ]
                },
                "closed": {
                  "description": "Выданные",
                  "elements": [
                    {"id": "s1", "name": "Выдан", "color": "#8C9597"}
                  ]
                },
                "inWork": {
                  "description": "В работе",
                  "elements": [
                    {"id": "s5", "name": "В работе", "color": "#8950FC"}
                  ]
                }
              },
              "remainRequest": 96
            }
        """

        const val ORDERS_JSON = """
            {
              "data": [
                {
                  "id": "o1",
                  "number": "A1",
                  "device": "Samsung S9",
                  "problem": ["Не заряжается"],
                  "sn": "SN1",
                  "isUrgent": true,
                  "status": {"id": "s3", "name": "Готов", "type": "finish", "color": "#00B86A"},
                  "summ": {"price": 1000, "soldPrice": 1000},
                  "cash": {"summ": 0},
                  "manager": {"id": "m1", "name": "Master"},
                  "shop": {"id": "sh1", "name": "Shop"},
                  "counteragent": {
                    "id": "c1",
                    "name": "Client",
                    "phones": ["+7 (999) 123-45-67"]
                  }
                },
                {
                  "id": "o2",
                  "number": "A2",
                  "device": "Old phone",
                  "status": {"id": "s1", "name": "Выдан", "type": "closed", "color": "#8C9597"},
                  "summ": {"price": 500, "soldPrice": 500},
                  "cash": {"summ": 500},
                  "counteragent": {
                    "id": "c1",
                    "name": "Client",
                    "phones": ["+7 (999) 123-45-67"]
                  }
                }
              ],
              "total": 2,
              "remainRequest": 95
            }
        """

        const val EMPTY_ORDERS_JSON =
            """{"data":[],"total":0,"remainRequest":94}"""

        const val CLOSED_ORDERS_JSON = """
            {
              "data": [
                {
                  "id": "o2",
                  "number": "A2",
                  "dateCreate": "2026-10-01T10:00:00Z",
                  "device": "Old phone",
                  "problem": ["Не включается"],
                  "sn": "SN2",
                  "status": {"id": "s1", "name": "Выдан", "type": "closed", "color": "#8C9597"},
                  "summ": {"price": 500, "soldPrice": 500},
                  "cash": {"summ": 500},
                  "manager": {"id": "m2", "name": "Master Two"},
                  "shop": {"id": "sh1", "name": "Shop"}
                }
              ],
              "total": 12,
              "remainRequest": 93
            }
        """

        const val ORDER_DETAILS_JSON =
            """{"data":{"id":"o2","dateClose":"2026-11-12T10:00:00Z"}}"""

        const val ORDER_DETAILS_TOP_LEVEL_JSON =
            """{"id":"o2","dateClose":"2026-11-12T10:00:00Z"}"""

        const val SERVER_ERROR_JSON =
            """{"error":{"statusCode":500,"message":"Server error"}}"""
    }
}
