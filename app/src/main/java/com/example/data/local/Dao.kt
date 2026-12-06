package com.example.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class SlipLineWithDetails(
    @Embedded val line: DailySlipLineEntity,
    @Relation(
        parentColumn = "productId",
        entityColumn = "id"
    )
    val product: ProductEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "slipLineId"
    )
    val dispatches: List<DispatchEntryEntity>
)

data class FullDailySlip(
    @Embedded val slip: DailySlipEntity,
    @Relation(
        entity = DailySlipLineEntity::class,
        parentColumn = "id",
        entityColumn = "slipId"
    )
    val lines: List<SlipLineWithDetails>
)

data class BatchWithProduct(
    @Embedded val batch: InventoryBatchEntity,
    @Relation(
        parentColumn = "productId",
        entityColumn = "id"
    )
    val product: ProductEntity
)

data class MovementWithProduct(
    @Embedded val movement: StockMovementEntity,
    @Relation(
        parentColumn = "productId",
        entityColumn = "id"
    )
    val product: ProductEntity
)

@Dao
interface ProductDao {
    @Query("SELECT * FROM products WHERE isActive = 1 ORDER BY displayOrder ASC, id ASC")
    fun observeActiveProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products ORDER BY displayOrder ASC, id ASC")
    fun observeAllProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE isActive = 1 ORDER BY displayOrder ASC, id ASC")
    suspend fun getActiveProductsSync(): List<ProductEntity>

    @Query("SELECT COUNT(*) FROM products")
    suspend fun countProducts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(products: List<ProductEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(product: ProductEntity): Long

    @Update
    suspend fun update(product: ProductEntity)

    @Query("DELETE FROM products WHERE id = :productId")
    suspend fun deleteProductById(productId: Long)

    @Query("""
        SELECT COUNT(*) FROM dispatch_entries d
        INNER JOIN daily_slip_lines l ON d.slipLineId = l.id
        WHERE l.productId = :productId
    """)
    suspend fun countDispatchesForProduct(productId: Long): Int

    @Query("DELETE FROM daily_slip_lines WHERE productId = :productId")
    suspend fun deleteAllLinesForProduct(productId: Long)

    @Query("DELETE FROM inventory_batches WHERE productId = :productId")
    suspend fun deleteBatchesForProduct(productId: Long)
}

@Dao
interface InventoryDao {
    @Transaction
    @Query("SELECT * FROM inventory_batches WHERE isArchived = 0 ORDER BY expiryEpochDay ASC, receivedAtMillis DESC")
    fun observeActiveBatchesWithProduct(): Flow<List<BatchWithProduct>>

    @Query("SELECT * FROM inventory_batches WHERE productId = :productId AND isArchived = 0 ORDER BY expiryEpochDay ASC, receivedAtMillis ASC")
    fun observeBatchesForProduct(productId: Long): Flow<List<InventoryBatchEntity>>

    @Query("SELECT * FROM inventory_batches WHERE id = :batchId")
    suspend fun getBatchById(batchId: Long): InventoryBatchEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatch(batch: InventoryBatchEntity): Long

    @Update
    suspend fun updateBatch(batch: InventoryBatchEntity)

    @Insert
    suspend fun insertMovement(movement: StockMovementEntity): Long

    @Transaction
    @Query("SELECT * FROM stock_movements ORDER BY timestampMillis DESC LIMIT 200")
    fun observeRecentMovements(): Flow<List<MovementWithProduct>>

    @Query("SELECT * FROM stock_movements WHERE batchId = :batchId ORDER BY timestampMillis DESC")
    fun observeMovementsForBatch(batchId: Long): Flow<List<StockMovementEntity>>
}

@Dao
interface DailySlipDao {
    @Transaction
    @Query("SELECT * FROM daily_slips WHERE productionDateIso = :dateIso LIMIT 1")
    fun observeSlipByDate(dateIso: String): Flow<FullDailySlip?>

    @Transaction
    @Query("SELECT * FROM daily_slips ORDER BY productionDateIso DESC")
    fun observeAllSlips(): Flow<List<FullDailySlip>>

    @Query("SELECT * FROM daily_slips WHERE productionDateIso = :dateIso LIMIT 1")
    suspend fun getSlipHeaderByDate(dateIso: String): DailySlipEntity?

    @Transaction
    @Query("SELECT * FROM daily_slips WHERE id = :slipId LIMIT 1")
    suspend fun getFullSlipById(slipId: Long): FullDailySlip?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSlip(slip: DailySlipEntity): Long

    @Update
    suspend fun updateSlip(slip: DailySlipEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLines(lines: List<DailySlipLineEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLine(line: DailySlipLineEntity): Long

    @Update
    suspend fun updateLine(line: DailySlipLineEntity)

    @Query("UPDATE daily_slip_lines SET targetQtyMilli = :targetQtyMilli WHERE id = :lineId")
    suspend fun updateTargetQty(lineId: Long, targetQtyMilli: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDispatch(entry: DispatchEntryEntity): Long

    @Update
    suspend fun updateDispatch(entry: DispatchEntryEntity)

    @Query("DELETE FROM dispatch_entries WHERE id = :dispatchId")
    suspend fun deleteDispatchById(dispatchId: Long)

    @Query("SELECT * FROM daily_slip_lines WHERE slipId = :slipId AND productId = :productId LIMIT 1")
    suspend fun findLine(slipId: Long, productId: Long): DailySlipLineEntity?

    @Query("DELETE FROM daily_slips WHERE id IN (:slipIds)")
    suspend fun deleteSlipsByIds(slipIds: List<Long>)
}
