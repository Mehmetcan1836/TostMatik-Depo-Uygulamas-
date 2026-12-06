package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.FullDailySlip
import com.example.data.repository.CloseSlipResult
import com.example.data.repository.WarehouseRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProductConsumptionSummary(
    val productId: Long,
    val productName: String,
    val baseUnit: String,
    val totalTargetMilli: Long,
    val round1Milli: Long,
    val round2Milli: Long,
    val round3WasteMilli: Long,
    val totalDeliveredMilli: Long
)

data class BatchUsageRecord(
    val dispatchId: Long,
    val dateIso: String,
    val slipStatus: String,
    val productName: String,
    val baseUnit: String,
    val batchNo: String,
    val expiryText: String,
    val shipmentRound: Int,
    val quantityMilli: Long,
    val wasteReason: String
)

enum class ReportRange(val label: String, val days: Int?) {
    DAYS_7("Son 7 Gün", 7),
    DAYS_30("Son 30 Gün", 30),
    ALL("Tüm Kayıtlar", null)
}

class ReportsViewModel(private val repository: WarehouseRepository) : ViewModel() {

    private val _selectedRange = MutableStateFlow(ReportRange.DAYS_30)
    val selectedRange: StateFlow<ReportRange> = _selectedRange.asStateFlow()

    private val _batchSearchQuery = MutableStateFlow("")
    val batchSearchQuery: StateFlow<String> = _batchSearchQuery.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    val allSlips: StateFlow<List<FullDailySlip>> = repository.observeAllSlips()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredSlips: StateFlow<List<FullDailySlip>> = combine(
        allSlips,
        _selectedRange
    ) { slips, range ->
        val days = range.days
        if (days == null) slips else slips.take(days)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val consumptionSummaries: StateFlow<List<ProductConsumptionSummary>> = combine(
        filteredSlips,
        repository.observeActiveProducts()
    ) { slips, products ->
        val map = linkedMapOf<Long, ProductConsumptionSummary>()
        products.forEach { p ->
            map[p.id] = ProductConsumptionSummary(
                productId = p.id,
                productName = p.name,
                baseUnit = p.baseUnit,
                totalTargetMilli = 0L,
                round1Milli = 0L,
                round2Milli = 0L,
                round3WasteMilli = 0L,
                totalDeliveredMilli = 0L
            )
        }
        slips.forEach { slip ->
            slip.lines.forEach { line ->
                val cur = map[line.product.id] ?: ProductConsumptionSummary(
                    productId = line.product.id,
                    productName = line.product.name,
                    baseUnit = line.product.baseUnit,
                    totalTargetMilli = 0L,
                    round1Milli = 0L,
                    round2Milli = 0L,
                    round3WasteMilli = 0L,
                    totalDeliveredMilli = 0L
                )
                val r1 = line.dispatches.filter { it.shipmentRound == 1 }.sumOf { it.quantityMilli }
                val r2 = line.dispatches.filter { it.shipmentRound == 2 }.sumOf { it.quantityMilli }
                val r3 = line.dispatches.filter { it.shipmentRound == 3 }.sumOf { it.quantityMilli }
                map[line.product.id] = cur.copy(
                    totalTargetMilli = cur.totalTargetMilli + line.line.targetQtyMilli,
                    round1Milli = cur.round1Milli + r1,
                    round2Milli = cur.round2Milli + r2,
                    round3WasteMilli = cur.round3WasteMilli + r3,
                    totalDeliveredMilli = cur.totalDeliveredMilli + r1 + r2 + r3
                )
            }
        }
        map.values.filter { it.totalTargetMilli > 0L || it.totalDeliveredMilli > 0L }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val batchTraceResults: StateFlow<List<BatchUsageRecord>> = combine(
        allSlips,
        _batchSearchQuery
    ) { slips, query ->
        val q = query.trim().lowercase()
        val records = mutableListOf<BatchUsageRecord>()
        slips.forEach { full ->
            full.lines.forEach { line ->
                line.dispatches.forEach { d ->
                    if (q.isEmpty() ||
                        d.batchNoSnapshot.lowercase().contains(q) ||
                        line.product.name.lowercase().contains(q)
                    ) {
                        records += BatchUsageRecord(
                            dispatchId = d.id,
                            dateIso = full.slip.productionDateIso,
                            slipStatus = full.slip.status,
                            productName = line.product.name,
                            baseUnit = line.product.baseUnit,
                            batchNo = d.batchNoSnapshot,
                            expiryText = d.expirySnapshot,
                            shipmentRound = d.shipmentRound,
                            quantityMilli = d.quantityMilli,
                            wasteReason = d.wasteReason
                        )
                    }
                }
            }
        }
        records
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setRange(range: ReportRange) {
        _selectedRange.value = range
    }

    fun setBatchSearchQuery(query: String) {
        _batchSearchQuery.value = query
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showMessage(message: String) {
        _feedbackMessage.value = message
    }

    fun deleteSlips(slipIds: List<Long>, restoreStockForClosed: Boolean) {
        viewModelScope.launch {
            when (val res = repository.deleteSlips(slipIds, restoreStockForClosed)) {
                is CloseSlipResult.Info -> _feedbackMessage.value = res.message
                is CloseSlipResult.Error -> _feedbackMessage.value = res.message
                CloseSlipResult.Success -> _feedbackMessage.value = "Seçilen fişler silindi."
            }
        }
    }

    class Factory(private val repository: WarehouseRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ReportsViewModel(repository) as T
    }
}
