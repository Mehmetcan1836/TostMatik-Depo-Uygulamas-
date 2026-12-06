package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.BatchWithProduct
import com.example.data.local.MovementWithProduct
import com.example.data.local.ProductEntity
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

class InventoryViewModel(private val repository: WarehouseRepository) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedProductFilterId = MutableStateFlow<Long?>(null)
    val selectedProductFilterId: StateFlow<Long?> = _selectedProductFilterId.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    val products: StateFlow<List<ProductEntity>> = repository.observeAllProducts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeProducts: StateFlow<List<ProductEntity>> = repository.observeActiveProducts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val batchesWithProduct: StateFlow<List<BatchWithProduct>> = combine(
        repository.observeActiveBatchesWithProduct(),
        _searchQuery,
        _selectedProductFilterId
    ) { batches, query, filterId ->
        val q = query.trim().lowercase()
        batches.filter { item ->
            val matchesProduct = filterId == null || item.product.id == filterId
            val matchesQuery = q.isEmpty() ||
                item.product.name.lowercase().contains(q) ||
                item.batch.batchNo.lowercase().contains(q) ||
                item.batch.expiryDateText.lowercase().contains(q)
            matchesProduct && matchesQuery
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentMovements: StateFlow<List<MovementWithProduct>> = repository.observeRecentMovements()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setProductFilter(productId: Long?) {
        _selectedProductFilterId.value = productId
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun addBatch(
        productId: Long,
        batchNo: String,
        expiryRaw: String,
        initialQtyMilli: Long,
        notes: String,
        customContainerMilli: Long = 0L
    ) {
        viewModelScope.launch {
            repository.addBatch(productId, batchNo, expiryRaw, initialQtyMilli, notes, customContainerMilli)
            _feedbackMessage.value = "Parti ($batchNo) envantere eklendi."
        }
    }

    fun addBatches(entries: List<com.example.data.repository.PendingBatchInput>) {
        viewModelScope.launch {
            val count = repository.addBatches(entries)
            if (count > 0) {
                _feedbackMessage.value = if (count == 1) {
                    "Parti (${entries.first().batchNo}) envantere eklendi."
                } else {
                    "$count ürün partisi envantere eklendi."
                }
            }
        }
    }

    fun adjustBatchRemaining(batchId: Long, newRemainingMilli: Long, note: String) {
        viewModelScope.launch {
            repository.adjustBatchRemaining(batchId, newRemainingMilli, note)
            _feedbackMessage.value = "Stok miktarı güncellendi."
        }
    }

    fun archiveBatch(batchId: Long) {
        viewModelScope.launch {
            repository.archiveBatch(batchId, true)
            _feedbackMessage.value = "Parti arşivlendi."
        }
    }

    fun saveProduct(product: ProductEntity) {
        viewModelScope.launch {
            repository.saveProduct(product)
            _feedbackMessage.value = "${product.name} kaydedildi."
        }
    }

    fun deleteProduct(product: ProductEntity) {
        viewModelScope.launch {
            when (val res = repository.deleteProduct(product)) {
                is CloseSlipResult.Info -> _feedbackMessage.value = res.message
                is CloseSlipResult.Error -> _feedbackMessage.value = res.message
                CloseSlipResult.Success -> _feedbackMessage.value = "${product.name} silindi."
            }
        }
    }

    class Factory(private val repository: WarehouseRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            InventoryViewModel(repository) as T
    }
}
