package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val baseUnit: String, // "kg", "paket", "adet"
    val containerName: String = "Koli",
    val unitsPerContainerMilli: Long = 0L, // or. Kavurma: 4000L (4 kg)
    val subUnitName: String = "", // or. "Baton"
    val unitsPerSubUnitMilli: Long = 0L, // or. Kavurma: 2000L (2 kg)
    val containersPerPallet: Int = 0, // or. 50
    val minStockAlertMilli: Long = 0L,
    val displayOrder: Int = 0,
    val isActive: Boolean = true
)

@Entity(
    tableName = "inventory_batches",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("productId"), Index("batchNo")]
)
data class InventoryBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val batchNo: String,
    val expiryDateText: String,
    val expiryEpochDay: Long = Long.MAX_VALUE,
    val initialQtyMilli: Long,
    val remainingQtyMilli: Long,
    val customUnitsPerContainerMilli: Long = 0L, // marka degisikliginde partiye ozel 1 koli ici miktar (or. 24 veya 10 paket)
    val receivedAtMillis: Long = System.currentTimeMillis(),
    val notes: String = "",
    val isArchived: Boolean = false
)

@Entity(
    tableName = "daily_slips",
    indices = [Index(value = ["productionDateIso"], unique = true)]
)
data class DailySlipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productionDateIso: String,
    val docNo: String = "FR-08-03",
    val publishDate: String = "15.07.2026",
    val revDate: String = "1.11.2026",
    val revNo: String = "01",
    val plannerName: String = "",
    val warehouseOfficerName: String = "",
    val productionChefName: String = "",
    val status: String = STATUS_OPEN,
    val closedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val STATUS_OPEN = "OPEN"
        const val STATUS_CLOSED = "CLOSED"
    }
}

@Entity(
    tableName = "daily_slip_lines",
    foreignKeys = [
        ForeignKey(
            entity = DailySlipEntity::class,
            parentColumns = ["id"],
            childColumns = ["slipId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("slipId"), Index("productId")]
)
data class DailySlipLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val slipId: Long,
    val productId: Long,
    val targetQtyMilli: Long = 0L,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "dispatch_entries",
    foreignKeys = [
        ForeignKey(
            entity = DailySlipLineEntity::class,
            parentColumns = ["id"],
            childColumns = ["slipLineId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = InventoryBatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["batchId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("slipLineId"), Index("batchId")]
)
data class DispatchEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val slipLineId: Long,
    val shipmentRound: Int, // 1, 2, 3
    val batchId: Long?,
    val batchNoSnapshot: String,
    val expirySnapshot: String,
    val quantityMilli: Long,
    val wasteReason: String = REASON_NORMAL,
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val REASON_NORMAL = "NORMAL"
        const val REASON_FIRE_BOZUK = "FIRE_BOZUK"
        const val REASON_EKSIK = "EKSIK"
        const val REASON_EK_TALEP = "EK_TALEP"
    }
}

@Entity(
    tableName = "stock_movements",
    indices = [Index("batchId"), Index("productId"), Index("slipId")]
)
data class StockMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val batchId: Long,
    val productId: Long,
    val slipId: Long? = null,
    val batchNoSnapshot: String,
    val deltaMilli: Long,
    val reason: String,
    val note: String = "",
    val timestampMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val MOVE_PALET_GIRIS = "PALET_GIRIS"
        const val MOVE_GUN_SONU_DUSUM = "GUN_SONU_DUSUM"
        const val MOVE_FIS_IADE = "FIS_IADE"
        const val MOVE_MANUEL_DUZELTME = "MANUEL_DUZELTME"
    }
}
