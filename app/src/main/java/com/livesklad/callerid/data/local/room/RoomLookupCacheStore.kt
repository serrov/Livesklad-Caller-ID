package com.livesklad.callerid.data.local.room

import androidx.room.withTransaction
import com.livesklad.callerid.data.livesklad.api.LiveSkladApiFactory
import com.livesklad.callerid.data.livesklad.mapper.StatusCatalog
import com.livesklad.callerid.data.local.CachedFound
import com.livesklad.callerid.data.local.CachedLookup
import com.livesklad.callerid.data.local.CachedStatusCatalog
import com.livesklad.callerid.data.local.LookupCacheStore
import com.livesklad.callerid.data.local.LookupType
import com.livesklad.callerid.domain.model.Customer
import com.livesklad.callerid.domain.model.Order
import com.livesklad.callerid.domain.model.OrderPayment
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

class RoomLookupCacheStore(
    private val database: AppDatabase
) : LookupCacheStore {

    private val dao = database.cacheDao()
    private val json = LiveSkladApiFactory.json
    private val stringListSerializer = ListSerializer(String.serializer())

    override suspend fun getLookup(normalizedPhone: String): CachedLookup? {
        val entity = dao.getLookup(normalizedPhone) ?: return null
        val type = try {
            LookupType.valueOf(entity.resultType)
        } catch (_: IllegalArgumentException) {
            return null
        }
        return CachedLookup(
            type = type,
            customerId = entity.customerId,
            expiresAt = entity.expiresAt
        )
    }

    override suspend fun getFound(normalizedPhone: String): CachedFound? {
        val lookup = dao.getLookup(normalizedPhone) ?: return null
        val customerId = lookup.customerId ?: return null
        val customer = dao.getCustomer(customerId) ?: return null
        val phones = dao.getPhones(customerId).map { it.displayPhone }
        val orders = dao.getOrders(customerId).map { it.toDomain() }

        return CachedFound(
            customer = Customer(
                id = customer.id,
                name = customer.name,
                phones = phones,
                rating = customer.rating
            ),
            orders = orders,
            closedTotal = lookup.closedTotal
        )
    }

    override suspend fun putFound(
        normalizedPhone: String,
        customer: Customer,
        orders: List<Order>,
        ttlMillis: Long,
        closedTotal: Int
    ) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            dao.upsertCustomer(
                CustomerEntity(
                    id = customer.id,
                    name = customer.name,
                    rating = customer.rating,
                    updatedAt = now
                )
            )
            dao.deletePhones(customer.id)
            dao.deleteOrders(customer.id)

            val phoneEntities = customer.phones
                .distinct()
                .map { CustomerPhoneEntity(customerId = customer.id, displayPhone = it) }
            if (phoneEntities.isNotEmpty()) {
                dao.upsertPhones(phoneEntities)
            }

            val orderEntities = orders.map { it.toEntity(customer.id, now) }
            if (orderEntities.isNotEmpty()) {
                dao.upsertOrders(orderEntities)
            }

            dao.upsertLookup(
                LookupCacheEntity(
                    normalizedPhone = normalizedPhone,
                    resultType = LookupType.FOUND.name,
                    customerId = customer.id,
                    createdAt = now,
                    expiresAt = now + ttlMillis,
                    closedTotal = closedTotal
                )
            )
        }
    }

    override suspend fun putNotFound(normalizedPhone: String, ttlMillis: Long) {
        val now = System.currentTimeMillis()
        dao.upsertLookup(
            LookupCacheEntity(
                normalizedPhone = normalizedPhone,
                resultType = LookupType.NOT_FOUND.name,
                customerId = null,
                createdAt = now,
                expiresAt = now + ttlMillis
            )
        )
    }

    override suspend fun getStatusCatalog(): CachedStatusCatalog? {
        val entity = dao.getStatusCatalog() ?: return null
        return try {
            CachedStatusCatalog(
                catalog = StatusCatalog(
                    closedIds = json.decodeFromString(
                        stringListSerializer,
                        entity.closedIdsJson
                    ).toSet(),
                    closedNames = json.decodeFromString(
                        stringListSerializer,
                        entity.closedNamesJson
                    ).toSet(),
                    activeIds = json.decodeFromString(
                        stringListSerializer,
                        entity.activeIdsJson
                    )
                ),
                expiresAt = entity.expiresAt
            )
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun putStatusCatalog(catalog: StatusCatalog, ttlMillis: Long) {
        val now = System.currentTimeMillis()
        dao.upsertStatusCatalog(
            StatusCatalogEntity(
                id = 1,
                closedIdsJson = json.encodeToString(
                    stringListSerializer,
                    catalog.closedIds.toList()
                ),
                closedNamesJson = json.encodeToString(
                    stringListSerializer,
                    catalog.closedNames.toList()
                ),
                activeIdsJson = json.encodeToString(
                    stringListSerializer,
                    catalog.activeIds
                ),
                updatedAt = now,
                expiresAt = now + ttlMillis
            )
        )
    }

    override suspend fun clear() {
        database.withTransaction {
            dao.clearLookups()
            dao.clearOrders()
            dao.clearPhones()
            dao.clearCustomers()
            dao.clearStatusCatalog()
        }
    }

    private fun Order.toEntity(customerId: String, now: Long): OrderEntity = OrderEntity(
        id = id,
        customerId = customerId,
        number = number,
        statusName = statusName,
        statusType = statusType,
        statusColor = statusColor,
        device = device,
        typeDevice = typeDevice,
        serialNumber = serialNumber,
        problem = problem,
        createdAt = createdAt,
        soldPrice = soldPrice,
        paidAmount = paidAmount,
        isClosed = isClosed,
        shopName = shopName,
        managerName = masterName,
        isUrgent = isUrgent,
        updatedAt = now,
        closedAt = closedAt
    )

    private fun OrderEntity.toDomain(): Order {
        val payment = OrderPayment.calculate(soldPrice, paidAmount, statusName)
        return Order(
            id = id,
            number = number,
            statusName = statusName,
            statusType = statusType,
            statusColor = statusColor,
            device = device,
            typeDevice = typeDevice,
            serialNumber = serialNumber,
            problem = problem,
            createdAt = createdAt,
            soldPrice = soldPrice,
            paidAmount = paidAmount,
            paymentText = payment.text,
            paymentKind = payment.kind,
            isClosed = isClosed,
            shopName = shopName,
            masterName = managerName,
            isUrgent = isUrgent,
            closedAt = closedAt
        )
    }
}
