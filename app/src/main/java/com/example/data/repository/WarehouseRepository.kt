package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.BatchWithProduct
import com.example.data.local.DailySlipEntity
import com.example.data.local.DailySlipLineEntity
import com.example.data.local.DispatchEntryEntity
import com.example.data.local.FullDailySlip
import com.example.data.local.InventoryBatchEntity
import com.example.data.local.MovementWithProduct
import com.example.data.local.ProductEntity
import com.example.data.local.StockMovementEntity
import com.example.domain.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class PendingBatchInput(
    val productId: Long,
    val batchNo: String,
    val expiryRaw: String,
    val initialQtyMilli: Long,
    val notes: String,
    val customUnitsPerContainerMilli: Long = 0L
)

data class BatchDeductionPreview(
    val batch: InventoryBatchEntity,
    val product: ProductEntity,
    val totalDeductMilli: Long,
    val newRemainingMilli: Long,
    val isInsufficient: Boolean
)

data class EndOfDayPreviewResult(
    val previews: List<BatchDeductionPreview>,
    val missingBatchCount: Int,
    val totalDispatchedLines: Int
) {
    val canClose: Boolean
        get() = missingBatchCount == 0 && previews.none { it.isInsufficient } && totalDispatchedLines > 0
}

sealed class CloseSlipResult {
    data object Success : CloseSlipResult()
    data class Info(val message: String) : CloseSlipResult()
    data class Error(val message: String) : CloseSlipResult()
}

class WarehouseRepository(private val db: AppDatabase) {
    private val productDao = db.productDao()
    private val inventoryDao = db.inventoryDao()
    private val slipDao = db.dailySlipDao()
    private val seedMutex = Mutex()
    @Volatile
    private var seeded = false

    fun observeActiveProducts(): Flow<List<ProductEntity>> = productDao.observeActiveProducts()
    fun observeAllProducts(): Flow<List<ProductEntity>> = productDao.observeAllProducts()
    fun observeActiveBatchesWithProduct(): Flow<List<BatchWithProduct>> =
        inventoryDao.observeActiveBatchesWithProduct()

    fun observeBatchesForProduct(productId: Long): Flow<List<InventoryBatchEntity>> =
        inventoryDao.observeBatchesForProduct(productId)

    fun observeSlipByDate(dateIso: String): Flow<FullDailySlip?> =
        slipDao.observeSlipByDate(dateIso)

    fun observeAllSlips(): Flow<List<FullDailySlip>> =
        slipDao.observeAllSlips()

    fun observeRecentMovements(): Flow<List<MovementWithProduct>> =
        inventoryDao.observeRecentMovements()

    suspend fun ensureSeedCatalog() {
        if (seeded) return
        seedMutex.withLock {
            if (seeded) return
            if (productDao.countProducts() > 0) {
                seeded = true
                return
            }
            val defaults = listOf(
                ProductEntity(
                    name = "KAVURMA",
                    baseUnit = "kg",
                    containerName = "Koli",
                    unitsPerContainerMilli = 4_000L,
                    subUnitName = "Baton",
                    unitsPerSubUnitMilli = 2_000L,
                    containersPerPallet = 50,
                    minStockAlertMilli = 40_000L,
                    displayOrder = 1
                ),
                ProductEntity(
                    name = "DANA JAMBON",
                    baseUnit = "paket",
                    containerName = "Koli",
                    unitsPerContainerMilli = 24_000L,
                    subUnitName = "",
                    unitsPerSubUnitMilli = 0L,
                    containersPerPallet = 40,
                    minStockAlertMilli = 60_000L,
                    displayOrder = 2
                ),
                ProductEntity(
                    name = "DANA PİŞMİŞ DÖNER",
                    baseUnit = "paket",
                    containerName = "Koli",
                    unitsPerContainerMilli = 10_000L,
                    subUnitName = "",
                    unitsPerSubUnitMilli = 0L,
                    containersPerPallet = 40,
                    minStockAlertMilli = 80_000L,
                    displayOrder = 3
                ),
                ProductEntity(
                    name = "DANA DİLİMLİ SUCUK",
                    baseUnit = "paket",
                    containerName = "Koli",
                    unitsPerContainerMilli = 12_000L,
                    subUnitName = "",
                    unitsPerSubUnitMilli = 0L,
                    containersPerPallet = 40,
                    minStockAlertMilli = 60_000L,
                    displayOrder = 4
                ),
                ProductEntity(
                    name = "BURGER PEYNİRİ",
                    baseUnit = "paket",
                    containerName = "Koli",
                    unitsPerContainerMilli = 12_000L,
                    subUnitName = "",
                    unitsPerSubUnitMilli = 0L,
                    containersPerPallet = 40,
                    minStockAlertMilli = 36_000L,
                    displayOrder = 5
                ),
                ProductEntity(
                    name = "TULUM PEYNİRİ",
                    baseUnit = "kg",
                    containerName = "Koli",
                    unitsPerContainerMilli = 5_000L,
                    subUnitName = "",
                    unitsPerSubUnitMilli = 0L,
                    containersPerPallet = 30,
                    minStockAlertMilli = 15_000L,
                    displayOrder = 6
                ),
                ProductEntity(
                    name = "KAŞAR PEYNİRİ",
                    baseUnit = "paket",
                    containerName = "Koli",
                    unitsPerContainerMilli = 10_000L,
                    subUnitName = "",
                    unitsPerSubUnitMilli = 0L,
                    containersPerPallet = 40,
                    minStockAlertMilli = 100_000L,
                    displayOrder = 7
                ),
                ProductEntity(
                    name = "TEREYAĞI",
                    baseUnit = "kg",
                    containerName = "Koli",
                    unitsPerContainerMilli = 12_000L,
                    subUnitName = "Paket",
                    unitsPerSubUnitMilli = 1_000L,
                    containersPerPallet = 40,
                    minStockAlertMilli = 30_000L,
                    displayOrder = 8
                ),
                ProductEntity(
                    name = "YAĞLI KAĞIT",
                    baseUnit = "koli",
                    containerName = "",
                    unitsPerContainerMilli = 0L,
                    subUnitName = "",
                    unitsPerSubUnitMilli = 0L,
                    containersPerPallet = 30,
                    minStockAlertMilli = 5_000L,
                    displayOrder = 9
                ),
                ProductEntity(
                    name = "KESE KAĞIDI",
                    baseUnit = "koli",
                    containerName = "",
                    unitsPerContainerMilli = 0L,
                    subUnitName = "",
                    unitsPerSubUnitMilli = 0L,
                    containersPerPallet = 30,
                    minStockAlertMilli = 5_000L,
                    displayOrder = 10
                )
            )
            productDao.insertAll(defaults)
            seeded = true
        }
    }

    suspend fun ensureOrGetSlipForDate(dateIso: String) {
        ensureSeedCatalog()
        db.withTransaction {
            val existing = slipDao.getSlipHeaderByDate(dateIso)
            val products = productDao.getActiveProductsSync()
            if (existing == null) {
                val slipId = slipDao.insertSlip(DailySlipEntity(productionDateIso = dateIso))
                if (slipId > 0L) {
                    val lines = products.mapIndexed { idx, p ->
                        DailySlipLineEntity(
                            slipId = slipId,
                            productId = p.id,
                            targetQtyMilli = 0L,
                            sortOrder = p.displayOrder.takeIf { it > 0 } ?: (idx + 1)
                        )
                    }
                    slipDao.insertLines(lines)
                }
            } else if (existing.status == DailySlipEntity.STATUS_OPEN) {
                products.forEachIndexed { idx, p ->
                    val found = slipDao.findLine(existing.id, p.id)
                    if (found == null) {
                        slipDao.insertLine(
                            DailySlipLineEntity(
                                slipId = existing.id,
                                productId = p.id,
                                targetQtyMilli = 0L,
                                sortOrder = p.displayOrder.takeIf { it > 0 } ?: (idx + 1)
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun saveProduct(product: ProductEntity): Long {
        return if (product.id == 0L) {
            productDao.insert(product)
        } else {
            productDao.update(product)
            product.id
        }
    }

    suspend fun deleteProduct(product: ProductEntity): CloseSlipResult {
        return db.withTransaction {
            val dispatchCount = productDao.countDispatchesForProduct(product.id)
            if (dispatchCount > 0) {
                productDao.update(product.copy(isActive = false))
                CloseSlipResult.Info("${product.name} geçmiş sevkiyatlarda kullanıldığı için pasife alındı.")
            } else {
                productDao.deleteAllLinesForProduct(product.id)
                productDao.deleteBatchesForProduct(product.id)
                productDao.deleteProductById(product.id)
                CloseSlipResult.Info("${product.name} silindi.")
            }
        }
    }

    suspend fun addBatch(
        productId: Long,
        batchNo: String,
        expiryRaw: String,
        initialQtyMilli: Long,
        notes: String,
        customUnitsPerContainerMilli: Long = 0L
    ): Long {
        val normalizedSkt = DateUtils.normalizeSktText(expiryRaw)
        val epochDay = DateUtils.parseSktToEpochDay(normalizedSkt)
        return db.withTransaction {
            val batchId = inventoryDao.insertBatch(
                InventoryBatchEntity(
                    productId = productId,
                    batchNo = batchNo.trim(),
                    expiryDateText = normalizedSkt,
                    expiryEpochDay = epochDay,
                    initialQtyMilli = initialQtyMilli,
                    remainingQtyMilli = initialQtyMilli,
                    customUnitsPerContainerMilli = customUnitsPerContainerMilli,
                    notes = notes.trim()
                )
            )
            inventoryDao.insertMovement(
                StockMovementEntity(
                    batchId = batchId,
                    productId = productId,
                    slipId = null,
                    batchNoSnapshot = batchNo.trim(),
                    deltaMilli = initialQtyMilli,
                    reason = StockMovementEntity.MOVE_PALET_GIRIS,
                    note = notes.trim()
                )
            )
            batchId
        }
    }

    suspend fun addBatches(entries: List<PendingBatchInput>): Int {
        if (entries.isEmpty()) return 0
        return db.withTransaction {
            entries.forEach { item ->
                val normalizedSkt = DateUtils.normalizeSktText(item.expiryRaw)
                val epochDay = DateUtils.parseSktToEpochDay(normalizedSkt)
                val batchId = inventoryDao.insertBatch(
                    InventoryBatchEntity(
                        productId = item.productId,
                        batchNo = item.batchNo.trim(),
                        expiryDateText = normalizedSkt,
                        expiryEpochDay = epochDay,
                        initialQtyMilli = item.initialQtyMilli,
                        remainingQtyMilli = item.initialQtyMilli,
                        customUnitsPerContainerMilli = item.customUnitsPerContainerMilli,
                        notes = item.notes.trim()
                    )
                )
                inventoryDao.insertMovement(
                    StockMovementEntity(
                        batchId = batchId,
                        productId = item.productId,
                        slipId = null,
                        batchNoSnapshot = item.batchNo.trim(),
                        deltaMilli = item.initialQtyMilli,
                        reason = StockMovementEntity.MOVE_PALET_GIRIS,
                        note = item.notes.trim()
                    )
                )
            }
            entries.size
        }
    }

    suspend fun adjustBatchRemaining(batchId: Long, newRemainingMilli: Long, note: String) {
        if (newRemainingMilli < 0L) return
        db.withTransaction {
            val batch = inventoryDao.getBatchById(batchId) ?: return@withTransaction
            val delta = newRemainingMilli - batch.remainingQtyMilli
            if (delta == 0L) return@withTransaction
            inventoryDao.updateBatch(batch.copy(remainingQtyMilli = newRemainingMilli))
            inventoryDao.insertMovement(
                StockMovementEntity(
                    batchId = batch.id,
                    productId = batch.productId,
                    slipId = null,
                    batchNoSnapshot = batch.batchNo,
                    deltaMilli = delta,
                    reason = StockMovementEntity.MOVE_MANUEL_DUZELTME,
                    note = note.ifBlank { "Manuel stok düzeltmesi" }
                )
            )
        }
    }

    suspend fun archiveBatch(batchId: Long, archived: Boolean) {
        val batch = inventoryDao.getBatchById(batchId) ?: return
        inventoryDao.updateBatch(batch.copy(isArchived = archived))
    }

    suspend fun updateTargetQty(lineId: Long, targetQtyMilli: Long) {
        slipDao.updateTargetQty(lineId, targetQtyMilli.coerceAtLeast(0L))
    }

    suspend fun updateSlipMetadata(
        slipId: Long,
        plannerName: String,
        warehouseOfficerName: String,
        productionChefName: String
    ) {
        val full = slipDao.getFullSlipById(slipId) ?: return
        slipDao.updateSlip(
            full.slip.copy(
                plannerName = plannerName.trim(),
                warehouseOfficerName = warehouseOfficerName.trim(),
                productionChefName = productionChefName.trim()
            )
        )
    }

    suspend fun saveDispatchEntry(
        slipLineId: Long,
        shipmentRound: Int,
        batchId: Long,
        quantityMilli: Long,
        wasteReason: String,
        note: String,
        existingId: Long = 0L
    ): CloseSlipResult {
        if (quantityMilli <= 0L) return CloseSlipResult.Error("Miktar 0'dan büyük olmalıdır.")
        val batch = inventoryDao.getBatchById(batchId)
            ?: return CloseSlipResult.Error("Seçilen parti bulunamadı.")
        val entry = DispatchEntryEntity(
            id = existingId,
            slipLineId = slipLineId,
            shipmentRound = shipmentRound,
            batchId = batch.id,
            batchNoSnapshot = batch.batchNo,
            expirySnapshot = batch.expiryDateText,
            quantityMilli = quantityMilli,
            wasteReason = if (shipmentRound == 3) wasteReason else DispatchEntryEntity.REASON_NORMAL,
            note = note.trim()
        )
        if (existingId == 0L) {
            slipDao.insertDispatch(entry)
        } else {
            slipDao.updateDispatch(entry)
        }
        return CloseSlipResult.Success
    }

    suspend fun deleteDispatchEntry(dispatchId: Long) {
        slipDao.deleteDispatchById(dispatchId)
    }

    suspend fun previewEndOfDay(slipId: Long): EndOfDayPreviewResult {
        val fullSlip = slipDao.getFullSlipById(slipId)
            ?: return EndOfDayPreviewResult(emptyList(), 0, 0)
        val allDispatches = fullSlip.lines.flatMap { line ->
            line.dispatches.map { it to line.product }
        }
        if (allDispatches.isEmpty()) {
            return EndOfDayPreviewResult(emptyList(), 0, 0)
        }
        val missingCount = allDispatches.count { (d, _) -> d.batchId == null }
        val groupedByBatch = allDispatches
            .filter { (d, _) -> d.batchId != null }
            .groupBy { (d, _) -> d.batchId!! }

        val previews = mutableListOf<BatchDeductionPreview>()
        for ((batchId, pairs) in groupedByBatch) {
            val batch = inventoryDao.getBatchById(batchId) ?: continue
            val product = pairs.first().second
            val totalDeduct = pairs.sumOf { (d, _) -> d.quantityMilli }
            val newRem = batch.remainingQtyMilli - totalDeduct
            previews += BatchDeductionPreview(
                batch = batch,
                product = product,
                totalDeductMilli = totalDeduct,
                newRemainingMilli = newRem,
                isInsufficient = newRem < 0L
            )
        }
        return EndOfDayPreviewResult(
            previews = previews.sortedBy { it.product.displayOrder },
            missingBatchCount = missingCount,
            totalDispatchedLines = fullSlip.lines.count { it.dispatches.isNotEmpty() }
        )
    }

    suspend fun closeSlipAndDeductStock(slipId: Long): CloseSlipResult {
        return db.withTransaction {
            val fullSlip = slipDao.getFullSlipById(slipId)
                ?: return@withTransaction CloseSlipResult.Error("Fiş bulunamadı.")
            if (fullSlip.slip.status == DailySlipEntity.STATUS_CLOSED) {
                return@withTransaction CloseSlipResult.Error("Bu fiş zaten kapatılmış.")
            }
            val allDispatches = fullSlip.lines.flatMap { it.dispatches }
            if (allDispatches.isEmpty()) {
                return@withTransaction CloseSlipResult.Error("Stoktan düşülecek sevkiyat girişi yok.")
            }
            if (allDispatches.any { it.batchId == null }) {
                return@withTransaction CloseSlipResult.Error("Parti No seçilmemiş sevkiyat kalemleri var.")
            }
            val grouped = allDispatches.groupBy { it.batchId!! }
            for ((batchId, entries) in grouped) {
                val batch = inventoryDao.getBatchById(batchId)
                    ?: return@withTransaction CloseSlipResult.Error("Parti kaydı bulunamadı (ID: $batchId).")
                val totalDeduct = entries.sumOf { it.quantityMilli }
                val newRemaining = batch.remainingQtyMilli - totalDeduct
                if (newRemaining < 0L) {
                    return@withTransaction CloseSlipResult.Error(
                        "Parti ${batch.batchNo} stoğu yetersiz! Kalan: ${batch.remainingQtyMilli / 1000.0}, İstenen: ${totalDeduct / 1000.0}"
                    )
                }
                inventoryDao.updateBatch(batch.copy(remainingQtyMilli = newRemaining))
                inventoryDao.insertMovement(
                    StockMovementEntity(
                        batchId = batch.id,
                        productId = batch.productId,
                        slipId = slipId,
                        batchNoSnapshot = batch.batchNo,
                        deltaMilli = -totalDeduct,
                        reason = StockMovementEntity.MOVE_GUN_SONU_DUSUM,
                        note = "Üretim Tarihi: ${DateUtils.formatIsoToDisplay(fullSlip.slip.productionDateIso)}"
                    )
                )
            }
            slipDao.updateSlip(
                fullSlip.slip.copy(
                    status = DailySlipEntity.STATUS_CLOSED,
                    closedAtMillis = System.currentTimeMillis()
                )
            )
            CloseSlipResult.Success
        }
    }

    suspend fun reopenSlipAndRestoreStock(slipId: Long): CloseSlipResult {
        return db.withTransaction {
            val fullSlip = slipDao.getFullSlipById(slipId)
                ?: return@withTransaction CloseSlipResult.Error("Fiş bulunamadı.")
            if (fullSlip.slip.status != DailySlipEntity.STATUS_CLOSED) {
                return@withTransaction CloseSlipResult.Error("Fiş zaten açık.")
            }
            val allDispatches = fullSlip.lines.flatMap { it.dispatches }.filter { it.batchId != null }
            val grouped = allDispatches.groupBy { it.batchId!! }
            for ((batchId, entries) in grouped) {
                val batch = inventoryDao.getBatchById(batchId) ?: continue
                val totalRestore = entries.sumOf { it.quantityMilli }
                inventoryDao.updateBatch(
                    batch.copy(remainingQtyMilli = batch.remainingQtyMilli + totalRestore)
                )
                inventoryDao.insertMovement(
                    StockMovementEntity(
                        batchId = batch.id,
                        productId = batch.productId,
                        slipId = slipId,
                        batchNoSnapshot = batch.batchNo,
                        deltaMilli = totalRestore,
                        reason = StockMovementEntity.MOVE_FIS_IADE,
                        note = "Fiş düzeltme için yeniden açıldı (${DateUtils.formatIsoToDisplay(fullSlip.slip.productionDateIso)})"
                    )
                )
            }
            slipDao.updateSlip(
                fullSlip.slip.copy(
                    status = DailySlipEntity.STATUS_OPEN,
                    closedAtMillis = null
                )
            )
            CloseSlipResult.Success
        }
    }

    suspend fun deleteSlips(
        slipIds: List<Long>,
        restoreStockForClosed: Boolean
    ): CloseSlipResult {
        if (slipIds.isEmpty()) return CloseSlipResult.Error("Silinecek fiş seçilmedi.")
        return db.withTransaction {
            var restoredCount = 0
            for (slipId in slipIds) {
                val full = slipDao.getFullSlipById(slipId) ?: continue
                if (restoreStockForClosed && full.slip.status == DailySlipEntity.STATUS_CLOSED) {
                    val grouped = full.lines
                        .flatMap { it.dispatches }
                        .filter { it.batchId != null }
                        .groupBy { it.batchId!! }
                    for ((batchId, entries) in grouped) {
                        val batch = inventoryDao.getBatchById(batchId) ?: continue
                        val totalRestore = entries.sumOf { it.quantityMilli }
                        inventoryDao.updateBatch(
                            batch.copy(remainingQtyMilli = batch.remainingQtyMilli + totalRestore)
                        )
                        inventoryDao.insertMovement(
                            StockMovementEntity(
                                batchId = batch.id,
                                productId = batch.productId,
                                slipId = null,
                                batchNoSnapshot = batch.batchNo,
                                deltaMilli = totalRestore,
                                reason = StockMovementEntity.MOVE_FIS_IADE,
                                note = "Geçmiş fiş silindi (${DateUtils.formatIsoToDisplay(full.slip.productionDateIso)})"
                            )
                        )
                    }
                    restoredCount++
                }
            }
            slipDao.deleteSlipsByIds(slipIds)
            val msg = if (restoredCount > 0) {
                "${slipIds.size} fiş silindi ve $restoredCount kapatılmış fişin stoğu partilere iade edildi."
            } else {
                "${slipIds.size} fiş silindi."
            }
            CloseSlipResult.Info(msg)
        }
    }
}
