package com.livesklad.callerid.data.local.room

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val rating: Int?,
    val updatedAt: Long
)

@Entity(
    tableName = "customer_phones",
    primaryKeys = ["customerId", "displayPhone"],
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("customerId")]
)
data class CustomerPhoneEntity(
    val customerId: String,
    val displayPhone: String
)

@Entity(
    tableName = "orders",
    primaryKeys = ["id"],
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("customerId")]
)
data class OrderEntity(
    val id: String,
    val customerId: String,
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
    val isClosed: Boolean,
    val shopName: String?,
    val managerName: String? = null,
    val isUrgent: Boolean = false,
    val updatedAt: Long,
    val closedAt: String? = null
)

@Entity(tableName = "lookup_cache")
data class LookupCacheEntity(
    @PrimaryKey val normalizedPhone: String,
    val resultType: String,
    val customerId: String?,
    val createdAt: Long,
    val expiresAt: Long,
    val closedTotal: Int = 0
)

@Entity(tableName = "status_catalog")
data class StatusCatalogEntity(
    @PrimaryKey val id: Int = 1,
    val closedIdsJson: String,
    val closedNamesJson: String,
    val activeIdsJson: String,
    val updatedAt: Long,
    val expiresAt: Long
)
