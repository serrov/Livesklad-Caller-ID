package com.livesklad.callerid.data.local.room

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.livesklad.callerid.data.livesklad.mapper.StatusCatalog
import com.livesklad.callerid.data.local.CacheTtl
import com.livesklad.callerid.data.local.LookupType
import com.livesklad.callerid.domain.model.Customer
import com.livesklad.callerid.domain.model.Order
import com.livesklad.callerid.domain.model.PaymentKind
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomLookupCacheStoreTest {

    private lateinit var database: AppDatabase
    private lateinit var store: RoomLookupCacheStore

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        store = RoomLookupCacheStore(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun foundLookupRoundTripAndClear() = runBlocking {
        val customer = Customer(
            id = "c1",
            name = "Test Client",
            phones = listOf("+7 (999) 123-45-67"),
            rating = 0
        )
        val order = Order(
            id = "o1",
            number = "A1",
            statusName = "Готов",
            statusType = "finish",
            statusColor = "#00B86A",
            device = "Samsung S9",
            typeDevice = "Телефон",
            serialNumber = null,
            problem = "Не заряжается",
            createdAt = "2026-11-30T10:00:00Z",
            soldPrice = 1000.0,
            paidAmount = 0.0,
            paymentText = "К оплате: 1 000 ₽",
            paymentKind = PaymentKind.REMAINING,
            isClosed = false,
            shopName = "Shop"
        )

        store.putFound(
            normalizedPhone = "+79991234567",
            customer = customer,
            orders = listOf(order),
            ttlMillis = CacheTtl.POSITIVE_MS
        )

        val lookup = store.getLookup("+79991234567")
        assertNotNull(lookup)
        assertEquals(LookupType.FOUND, lookup?.type)
        assertEquals("c1", lookup?.customerId)

        val found = store.getFound("+79991234567")
        assertNotNull(found)
        assertEquals("Test Client", found?.customer?.name)
        assertEquals(1, found?.orders?.size)
        assertEquals("A1", found?.orders?.first()?.number)

        store.clear()
        assertNull(store.getLookup("+79991234567"))
        assertNull(store.getFound("+79991234567"))
    }

    @Test
    fun notFoundLookupRoundTrip() = runBlocking {
        store.putNotFound(
            normalizedPhone = "+79990000000",
            ttlMillis = CacheTtl.NEGATIVE_MS
        )

        val lookup = store.getLookup("+79990000000")
        assertNotNull(lookup)
        assertEquals(LookupType.NOT_FOUND, lookup?.type)
        assertNull(store.getFound("+79990000000"))

        store.clear()
        assertNull(store.getLookup("+79990000000"))
    }

    @Test
    fun statusCatalogRoundTrip() = runBlocking {
        val catalog = StatusCatalog(
            closedIds = setOf("s1", "s2", "s4"),
            closedNames = setOf("Выдан", "Отказ клиента от заказа", "Утилизирован"),
            activeIds = listOf("s3", "s5")
        )

        store.putStatusCatalog(catalog, CacheTtl.STATUS_MS)

        val cached = store.getStatusCatalog()
        assertNotNull(cached)
        assertEquals(catalog.closedIds, cached?.catalog?.closedIds)
        assertEquals(catalog.closedNames, cached?.catalog?.closedNames)
        assertEquals(catalog.activeIds, cached?.catalog?.activeIds)

        store.clear()
        assertNull(store.getStatusCatalog())
    }
}
