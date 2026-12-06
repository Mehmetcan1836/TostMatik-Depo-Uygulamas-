package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProductEntity::class,
        InventoryBatchEntity::class,
        DailySlipEntity::class,
        DailySlipLineEntity::class,
        DispatchEntryEntity::class,
        StockMovementEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun inventoryDao(): InventoryDao
    abstract fun dailySlipDao(): DailySlipDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE inventory_batches ADD COLUMN customUnitsPerContainerMilli INTEGER NOT NULL DEFAULT 0"
                )
                // Mevcut urun birimlerini kullanici geri bildirimine gore duzelt
                db.execSQL("UPDATE products SET unitsPerContainerMilli = 24000 WHERE name = 'DANA JAMBON'")
                db.execSQL("UPDATE products SET name = 'TEREYAĞI', baseUnit = 'kg', subUnitName = 'Paket', unitsPerSubUnitMilli = 1000, unitsPerContainerMilli = 12000 WHERE name = 'TEREYAĞ'")
                db.execSQL("UPDATE products SET baseUnit = 'koli', containerName = '', unitsPerContainerMilli = 0 WHERE name = 'YAĞLI KAĞIT'")
                db.execSQL("UPDATE products SET name = 'KESE KAĞIDI', baseUnit = 'koli', containerName = '', unitsPerContainerMilli = 0 WHERE name = 'PİDE KAĞIDI'")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "gurme_depo_v1.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
