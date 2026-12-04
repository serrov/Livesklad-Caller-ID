package com.livesklad.callerid.data.local.room

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CustomerEntity::class,
        CustomerPhoneEntity::class,
        OrderEntity::class,
        LookupCacheEntity::class,
        StatusCatalogEntity::class,
        CallHistoryEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cacheDao(): CacheDao
    abstract fun historyDao(): CallHistoryDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `call_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `callId` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `normalizedNumber` TEXT,
                        `hidden` INTEGER NOT NULL,
                        `resultType` TEXT NOT NULL,
                        `customerName` TEXT,
                        `ordersCount` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS " +
                        "`index_call_history_callId` ON `call_history` (`callId`)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `orders` ADD COLUMN `managerName` TEXT")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `orders` ADD COLUMN `isUrgent` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `orders` ADD COLUMN `closedAt` TEXT")
                db.execSQL(
                    "ALTER TABLE `lookup_cache` " +
                        "ADD COLUMN `closedTotal` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `call_history` ADD COLUMN `detailsJson` TEXT")
                db.execSQL(
                    "ALTER TABLE `call_history` " +
                        "ADD COLUMN `detailsVersion` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }
    }
}
