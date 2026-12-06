package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.DailySlipEntity
import com.example.data.local.DispatchEntryEntity
import com.example.data.local.ProductEntity
import com.example.data.repository.CloseSlipResult
import com.example.data.repository.PendingBatchInput
import com.example.data.repository.WarehouseRepository
import com.example.domain.UnitEngine
import com.example.export.ExportService
import com.example.ui.components.buildUnitOptions
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WarehouseLedgerTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: WarehouseRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = WarehouseRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `unit engine formats partial koli, baton, and brand overrides without rounding error`() {
        val kavurma = ProductEntity(
            id = 1,
            name = "KAVURMA",
            baseUnit = "kg",
            containerName = "Koli",
            unitsPerContainerMilli = 4_000L,
            subUnitName = "Baton",
            unitsPerSubUnitMilli = 2_000L,
            containersPerPallet = 50
        )
        val jambon = ProductEntity(
            id = 2,
            name = "DANA JAMBON",
            baseUnit = "paket",
            containerName = "Koli",
            unitsPerContainerMilli = 24_000L
        )

        assertEquals(26_500L, UnitEngine.parseToMilli("26,5"))
        assertEquals(24_000L, UnitEngine.convertUnitCountToMilli("6", 4_000L))
        assertEquals(2_000L, UnitEngine.convertUnitCountToMilli("1", 2_000L))
        assertEquals("43 Koli • 1 Baton (174 kg)", UnitEngine.formatDetailedStock(174_000L, kavurma))
        // Marka degisikliginde 1 koli = 10 paket ozel gosterimi
        assertEquals("3 Koli (30 paket)", UnitEngine.formatDetailedStock(30_000L, jambon, containerMilliOverride = 10_000L))
    }

    @Test
    fun `seed catalog fixes all 10 product units and supports product deletion`() = runTest {
        repo.ensureSeedCatalog()
        val products = repo.observeActiveProducts().first()
        assertEquals(10, products.size)

        val unitMap = products.associate { it.name to it.baseUnit }
        assertEquals("kg", unitMap["KAVURMA"])
        assertEquals("paket", unitMap["DANA JAMBON"])
        assertEquals("paket", unitMap["DANA PİŞMİŞ DÖNER"])
        assertEquals("paket", unitMap["DANA DİLİMLİ SUCUK"])
        assertEquals("paket", unitMap["BURGER PEYNİRİ"])
        assertEquals("kg", unitMap["TULUM PEYNİRİ"])
        assertEquals("paket", unitMap["KAŞAR PEYNİRİ"])
        assertEquals("kg", unitMap["TEREYAĞI"])
        assertEquals("koli", unitMap["YAĞLI KAĞIT"])
        assertEquals("koli", unitMap["KESE KAĞIDI"])

        // Yeni urun ekleyip sorunsuz silme
        val newId = repo.saveProduct(
            ProductEntity(name = "TEST SOS", baseUnit = "paket", displayOrder = 99)
        )
        val created = repo.observeActiveProducts().first().first { it.id == newId }
        val delRes = repo.deleteProduct(created)
        assertTrue(delRes is CloseSlipResult.Info)
        assertFalse(repo.observeAllProducts().first().any { it.id == newId })
    }

    @Test
    fun `end of day deduction, reopen rollback, and xlsx empty signature grid work accurately`() = runTest {
        repo.ensureSeedCatalog()
        val products = repo.observeActiveProducts().first()
        val kavurma = products.first { it.name == "KAVURMA" }

        val batchId = repo.addBatch(
            productId = kavurma.id,
            batchNo = "2646436",
            expiryRaw = "16.03.27",
            initialQtyMilli = 200_000L,
            notes = "1 Palet"
        )

        val dateIso = "2026-12-06"
        repo.ensureOrGetSlipForDate(dateIso)
        var slip = repo.observeSlipByDate(dateIso).first()!!
        val kavurmaLine = slip.lines.first { it.product.id == kavurma.id }

        repo.updateTargetQty(kavurmaLine.line.id, 38_000L)
        repo.saveDispatchEntry(kavurmaLine.line.id, 1, batchId, 24_000L, DispatchEntryEntity.REASON_NORMAL, "")
        repo.saveDispatchEntry(kavurmaLine.line.id, 2, batchId, 10_000L, DispatchEntryEntity.REASON_NORMAL, "")
        repo.saveDispatchEntry(kavurmaLine.line.id, 3, batchId, 2_000L, DispatchEntryEntity.REASON_FIRE_BOZUK, "1 baton fire")

        val closeResult = repo.closeSlipAndDeductStock(slip.slip.id)
        assertTrue(closeResult is CloseSlipResult.Success)

        val batchAfterClose = db.inventoryDao().getBatchById(batchId)!!
        assertEquals(164_000L, batchAfterClose.remainingQtyMilli)

        slip = repo.observeSlipByDate(dateIso).first()!!
        assertEquals(DailySlipEntity.STATUS_CLOSED, slip.slip.status)

        val xlsxBytes = ExportService.generateFr0803Xlsx(slip)
        assertTrue(xlsxBytes.size > 500)
        assertEquals('P', xlsxBytes[0].toInt().toChar())
        assertEquals('K', xlsxBytes[1].toInt().toChar())

        val sheetContent = java.util.zip.ZipInputStream(xlsxBytes.inputStream()).use { zip ->
            var xml = ""
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == "xl/worksheets/sheet1.xml") {
                    xml = zip.readBytes().toString(Charsets.UTF_8)
                    break
                }
                entry = zip.nextEntry
            }
            xml
        }
        assertTrue(sheetContent.contains("TOSTMATİK"))
        assertTrue(sheetContent.contains("KAVURMA"))
        assertTrue(sheetContent.contains("2646436"))
        assertTrue(sheetContent.contains("Teslim Eden (Depo Sor.) İmza:"))
        assertTrue(sheetContent.contains("Teslim Alan İmza:"))

        val reopenResult = repo.reopenSlipAndRestoreStock(slip.slip.id)
        assertTrue(reopenResult is CloseSlipResult.Success)
        val batchAfterReopen = db.inventoryDao().getBatchById(batchId)!!
        assertEquals(200_000L, batchAfterReopen.remainingQtyMilli)
    }

    @Test
    fun `dispatch unit options exclude koli and palet when dispatchUnitsOnly is true`() {
        val jambon = ProductEntity(
            id = 2,
            name = "DANA JAMBON",
            baseUnit = "paket",
            containerName = "Koli",
            unitsPerContainerMilli = 24_000L,
            containersPerPallet = 40
        )
        val kavurma = ProductEntity(
            id = 1,
            name = "KAVURMA",
            baseUnit = "kg",
            containerName = "Koli",
            unitsPerContainerMilli = 4_000L,
            subUnitName = "Baton",
            unitsPerSubUnitMilli = 2_000L,
            containersPerPallet = 50
        )
        val tereyagi = ProductEntity(
            id = 8,
            name = "TEREYAĞI",
            baseUnit = "kg",
            containerName = "Koli",
            unitsPerContainerMilli = 12_000L,
            subUnitName = "Paket",
            unitsPerSubUnitMilli = 1_000L
        )

        val jambonUnits = buildUnitOptions(jambon, dispatchUnitsOnly = true).map { it.label }
        assertEquals(listOf("paket"), jambonUnits)

        val kavurmaUnits = buildUnitOptions(kavurma, dispatchUnitsOnly = true).map { it.label }
        assertEquals(listOf("kg"), kavurmaUnits)

        val tereyagiUnits = buildUnitOptions(tereyagi, dispatchUnitsOnly = true).map { it.label }
        assertEquals(listOf("kg", "paket (1 kg)"), tereyagiUnits)
    }

    @Test
    fun `batch addBatches saves multiple products and deleteSlips restores stock for closed slips`() = runTest {
        repo.ensureSeedCatalog()
        val products = repo.observeActiveProducts().first()
        val kavurma = products.first { it.name == "KAVURMA" }
        val jambon = products.first { it.name == "DANA JAMBON" }

        val savedCount = repo.addBatches(
            listOf(
                PendingBatchInput(
                    productId = kavurma.id,
                    batchNo = "P-KAV-1",
                    expiryRaw = "10.05.27",
                    initialQtyMilli = 40_000L,
                    notes = "Marka A"
                ),
                PendingBatchInput(
                    productId = jambon.id,
                    batchNo = "P-JAM-1",
                    expiryRaw = "12.05.27",
                    initialQtyMilli = 50_000L,
                    notes = "Marka B",
                    customUnitsPerContainerMilli = 10_000L
                )
            )
        )
        assertEquals(2, savedCount)

        val kavBatch = repo.observeBatchesForProduct(kavurma.id).first().first { it.batchNo == "P-KAV-1" }
        val jamBatch = repo.observeBatchesForProduct(jambon.id).first().first { it.batchNo == "P-JAM-1" }
        assertEquals(10_000L, jamBatch.customUnitsPerContainerMilli)

        val dateIso = "2026-12-07"
        repo.ensureOrGetSlipForDate(dateIso)
        val slip = repo.observeSlipByDate(dateIso).first()!!
        val kavLine = slip.lines.first { it.product.id == kavurma.id }
        repo.saveDispatchEntry(kavLine.line.id, 1, kavBatch.id, 12_000L, DispatchEntryEntity.REASON_NORMAL, "")
        assertTrue(repo.closeSlipAndDeductStock(slip.slip.id) is CloseSlipResult.Success)
        assertEquals(28_000L, db.inventoryDao().getBatchById(kavBatch.id)!!.remainingQtyMilli)

        val delRes = repo.deleteSlips(listOf(slip.slip.id), restoreStockForClosed = true)
        assertTrue(delRes is CloseSlipResult.Info)
        assertEquals(40_000L, db.inventoryDao().getBatchById(kavBatch.id)!!.remainingQtyMilli)
        assertFalse(repo.observeAllSlips().first().any { it.slip.id == slip.slip.id })
    }
}
