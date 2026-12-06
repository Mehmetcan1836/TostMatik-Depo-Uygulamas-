package com.example.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.DailySlipEntity
import com.example.data.local.FullDailySlip
import com.example.data.local.InventoryBatchEntity
import com.example.data.local.SlipLineWithDetails
import com.example.data.repository.CloseSlipResult
import com.example.data.repository.EndOfDayPreviewResult
import com.example.data.repository.WarehouseRepository
import com.example.domain.DateUtils
import com.example.domain.UnitEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SlipViewMode {
    CARDS,
    TABLE
}

@Immutable
data class SlipLineUiModel(
    val lineId: Long,
    val raw: SlipLineWithDetails,
    val round1Milli: Long,
    val round2Milli: Long,
    val round3Milli: Long,
    val totalMilli: Long,
    val batchSummary: String,
    val hierarchyText: String
)

@Immutable
data class DailySlipUiState(
    val fullSlip: FullDailySlip? = null,
    val isClosed: Boolean = false,
    val lines: List<SlipLineUiModel> = emptyList(),
    val activeDispatchedCount: Int = 0
)

@OptIn(ExperimentalCoroutinesApi::class)
class DailySlipViewModel(private val repository: WarehouseRepository) : ViewModel() {

    private val _selectedDateIso = MutableStateFlow(DateUtils.todayIso())
    val selectedDateIso: StateFlow<String> = _selectedDateIso.asStateFlow()

    private val _viewMode = MutableStateFlow(SlipViewMode.CARDS)
    val viewMode: StateFlow<SlipViewMode> = _viewMode.asStateFlow()

    private val _endOfDayPreview = MutableStateFlow<EndOfDayPreviewResult?>(null)
    val endOfDayPreview: StateFlow<EndOfDayPreviewResult?> = _endOfDayPreview.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    val uiState: StateFlow<DailySlipUiState> = _selectedDateIso
        .onEach { date ->
            repository.ensureOrGetSlipForDate(date)
        }
        .flatMapLatest { date -> repository.observeSlipByDate(date) }
        .map { slip ->
            if (slip == null) {
                DailySlipUiState()
            } else {
                val sorted = slip.lines
                    .filter { it.product.isActive || it.dispatches.isNotEmpty() || it.line.targetQtyMilli > 0L }
                    .sortedBy { it.line.sortOrder }
                val uiLines = sorted.map { item ->
                    var r1 = 0L
                    var r2 = 0L
                    var r3 = 0L
                    val batchLabels = LinkedHashSet<String>()
                    for (d in item.dispatches) {
                        when (d.shipmentRound) {
                            1 -> r1 += d.quantityMilli
                            2 -> r2 += d.quantityMilli
                            3 -> r3 += d.quantityMilli
                        }
                        if (d.batchNoSnapshot.isNotBlank()) {
                            batchLabels.add("${d.batchNoSnapshot} (${d.expirySnapshot})")
                        }
                    }
                    SlipLineUiModel(
                        lineId = item.line.id,
                        raw = item,
                        round1Milli = r1,
                        round2Milli = r2,
                        round3Milli = r3,
                        totalMilli = r1 + r2 + r3,
                        batchSummary = batchLabels.joinToString(" • "),
                        hierarchyText = UnitEngine.formatPalletHierarchy(item.product)
                    )
                }
                DailySlipUiState(
                    fullSlip = slip,
                    isClosed = slip.slip.status == DailySlipEntity.STATUS_CLOSED,
                    lines = uiLines,
                    activeDispatchedCount = uiLines.count { it.totalMilli > 0L }
                )
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DailySlipUiState()
        )

    val batchesByProduct: StateFlow<Map<Long, List<InventoryBatchEntity>>> =
        repository.observeActiveBatchesWithProduct()
            .map { list -> list.groupBy({ it.product.id }, { it.batch }) }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyMap()
            )

    fun selectDate(dateIso: String) {
        _selectedDateIso.value = dateIso
    }

    fun recreateCurrentSlip() {
        viewModelScope.launch {
            repository.ensureOrGetSlipForDate(_selectedDateIso.value)
        }
    }

    fun shiftDate(deltaDays: Int) {
        _selectedDateIso.value = DateUtils.shiftIsoDate(_selectedDateIso.value, deltaDays)
    }

    fun setViewMode(mode: SlipViewMode) {
        _viewMode.value = mode
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun updateTargetQty(lineId: Long, targetMilli: Long) {
        viewModelScope.launch {
            repository.updateTargetQty(lineId, targetMilli)
        }
    }

    fun saveBatchTargets(targets: Map<Long, Long>) {
        viewModelScope.launch {
            targets.forEach { (lineId, qtyMilli) ->
                repository.updateTargetQty(lineId, qtyMilli)
            }
            _feedbackMessage.value = "Günlük emir listesi güncellendi."
        }
    }

    fun updateSlipOfficers(
        slipId: Long,
        plannerName: String,
        warehouseOfficerName: String,
        productionChefName: String
    ) {
        viewModelScope.launch {
            repository.updateSlipMetadata(slipId, plannerName, warehouseOfficerName, productionChefName)
            _feedbackMessage.value = "Sorumlu bilgileri kaydedildi."
        }
    }

    fun saveDispatch(
        slipLineId: Long,
        shipmentRound: Int,
        batchId: Long,
        quantityMilli: Long,
        wasteReason: String,
        note: String,
        existingId: Long = 0L
    ) {
        viewModelScope.launch {
            when (val res = repository.saveDispatchEntry(
                slipLineId = slipLineId,
                shipmentRound = shipmentRound,
                batchId = batchId,
                quantityMilli = quantityMilli,
                wasteReason = wasteReason,
                note = note,
                existingId = existingId
            )) {
                is CloseSlipResult.Success -> _feedbackMessage.value = "$shipmentRound. Sevk kaydedildi."
                is CloseSlipResult.Info -> _feedbackMessage.value = res.message
                is CloseSlipResult.Error -> _feedbackMessage.value = res.message
            }
        }
    }

    fun deleteDispatch(dispatchId: Long) {
        viewModelScope.launch {
            repository.deleteDispatchEntry(dispatchId)
            _feedbackMessage.value = "Sevkiyat kalemi silindi."
        }
    }

    fun quickAddBatch(
        productId: Long,
        batchNo: String,
        expiryRaw: String,
        initialQtyMilli: Long,
        notes: String,
        customContainerMilli: Long = 0L,
        onCreated: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val id = repository.addBatch(
                productId = productId,
                batchNo = batchNo,
                expiryRaw = expiryRaw,
                initialQtyMilli = initialQtyMilli,
                notes = notes,
                customUnitsPerContainerMilli = customContainerMilli
            )
            _feedbackMessage.value = "Yeni parti ($batchNo) stoğa eklendi."
            onCreated(id)
        }
    }

    fun openEndOfDayPreview(slipId: Long) {
        viewModelScope.launch {
            _endOfDayPreview.value = repository.previewEndOfDay(slipId)
        }
    }

    fun dismissEndOfDayPreview() {
        _endOfDayPreview.value = null
    }

    fun confirmCloseSlip(slipId: Long) {
        viewModelScope.launch {
            when (val res = repository.closeSlipAndDeductStock(slipId)) {
                is CloseSlipResult.Success -> {
                    _endOfDayPreview.value = null
                    _feedbackMessage.value = "Gün sonu kapatıldı ve seçilen partilerden stok düşüldü."
                }
                is CloseSlipResult.Info -> _feedbackMessage.value = res.message
                is CloseSlipResult.Error -> _feedbackMessage.value = res.message
            }
        }
    }

    fun reopenSlip(slipId: Long) {
        viewModelScope.launch {
            when (val res = repository.reopenSlipAndRestoreStock(slipId)) {
                is CloseSlipResult.Success -> {
                    _feedbackMessage.value = "Fiş yeniden açıldı ve düşülen stoklar partilere iade edildi."
                }
                is CloseSlipResult.Info -> _feedbackMessage.value = res.message
                is CloseSlipResult.Error -> _feedbackMessage.value = res.message
            }
        }
    }

    class Factory(private val repository: WarehouseRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DailySlipViewModel(repository) as T
    }
}
