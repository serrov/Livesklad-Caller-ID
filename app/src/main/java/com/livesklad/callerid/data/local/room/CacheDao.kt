package com.livesklad.callerid.data.local.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface CacheDao {

    @Query("SELECT * FROM lookup_cache WHERE normalizedPhone = :phone LIMIT 1")
    suspend fun getLookup(phone: String): LookupCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLookup(entity: LookupCacheEntity)

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getCustomer(id: String): CustomerEntity?

    @Query("SELECT * FROM customer_phones WHERE customerId = :id")
    suspend fun getPhones(id: String): List<CustomerPhoneEntity>

    @Query("SELECT * FROM orders WHERE customerId = :id ORDER BY createdAt DESC")
    suspend fun getOrders(id: String): List<OrderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomer(entity: CustomerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPhones(entities: List<CustomerPhoneEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOrders(entities: List<OrderEntity>)

    @Query("DELETE FROM orders WHERE customerId = :customerId")
    suspend fun deleteOrders(customerId: String)

    @Query("DELETE FROM customer_phones WHERE customerId = :customerId")
    suspend fun deletePhones(customerId: String)

    @Query("SELECT * FROM status_catalog WHERE id = 1 LIMIT 1")
    suspend fun getStatusCatalog(): StatusCatalogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStatusCatalog(entity: StatusCatalogEntity)

    @Query("DELETE FROM lookup_cache")
    suspend fun clearLookups()

    @Query("DELETE FROM orders")
    suspend fun clearOrders()

    @Query("DELETE FROM customer_phones")
    suspend fun clearPhones()

    @Query("DELETE FROM customers")
    suspend fun clearCustomers()

    @Query("DELETE FROM status_catalog")
    suspend fun clearStatusCatalog()
}
