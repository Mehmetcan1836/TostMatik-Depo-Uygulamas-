package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.BatchWithProduct
import com.example.data.local.MovementWithProduct
import com.example.data.local.StockMovementEntity
import com.example.domain.DateUtils
import com.example.domain.UnitEngine
import com.example.ui.components.AddBatchDialog
import com.example.ui.components.FlexibleQuantityInput
import com.example.ui.components.StatusPill
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.InventoryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(viewModel: InventoryViewModel) {
    val activeProducts by viewModel.activeProducts.collectAsStateWithLifecycle()
    val batches by viewModel.batchesWithProduct.collectAsStateWithLifecycle()
    val movements by viewModel.recentMovements.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilterId by viewModel.selectedProductFilterId.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(0) }
    var showAddBatch by remember { mutableStateOf(false) }
    var adjustingBatch by remember { mutableStateOf<BatchWithProduct?>(null) }

    Scaffold(
        floatingActionButton = {
            if (selectedTab == 0) {
                ExtendedFloatingActionButton(
                    onClick = { showAddBatch = true },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Parti Ekle") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("fab_add_batch")
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Aktif Partiler (${batches.size})") },
                    icon = { Icon(Icons.Default.Inventory2, contentDescription = null) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Stok Hareketleri") },
                    icon = { Icon(Icons.Default.History, contentDescription = null) }
                )
            }

            if (selectedTab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = viewModel::setSearchQuery,
                        placeholder = { Text("Ürün, Parti No veya SKT ara...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inventory_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedFilterId == null,
                            onClick = { viewModel.setProductFilter(null) },
                            label = { Text("Tümü") }
                        )
                        activeProducts.forEach { p ->
                            FilterChip(
                                selected = selectedFilterId == p.id,
                                onClick = {
                                    viewModel.setProductFilter(if (selectedFilterId == p.id) null else p.id)
                                },
                                label = { Text(p.name, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                if (batches.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Default.Inventory2,
                                contentDescription = null,
                                modifier = Modifier.size(56.dp),
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                            )
                            Text(
                                text = "Henüz aktif parti kaydı yok",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Sağ alttan 'Parti Ekle' butonuna basıp ürün, Parti No, SKT ve koli sayısını girin.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = { showAddBatch = true }) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("İlk Partiyi Ekle")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(
                            items = batches,
                            key = { it.batch.id },
                            contentType = { "batch_card" }
                        ) { item ->
                            InventoryBatchCard(
                                item = item,
                                onAdjust = { adjustingBatch = item },
                                onArchive = { viewModel.archiveBatch(item.batch.id) }
                            )
                        }
                    }
                }
            } else {
                if (movements.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Henüz stok hareketi kaydedilmedi.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = movements,
                            key = { it.movement.id },
                            contentType = { "movement_card" }
                        ) { mv ->
                            MovementLogCard(mv)
                        }
                    }
                }
            }
        }
    }

    if (showAddBatch) {
        val preselected = activeProducts.firstOrNull { it.id == selectedFilterId }
        AddBatchDialog(
            products = activeProducts,
            initialProduct = preselected,
            onDismiss = { showAddBatch = false },
            onSave = { prodId, batchNo, skt, qty, notes, customSize ->
                viewModel.addBatch(prodId, batchNo, skt, qty, notes, customSize)
                showAddBatch = false
            }
        )
    }

    adjustingBatch?.let { target ->
        var newQtyMilli by remember(target.batch.id) { mutableStateOf<Long?>(target.batch.remainingQtyMilli) }
        var reasonNote by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adjustingBatch = null },
            title = { Text("${target.product.name} — Stok Düzelt") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Parti: ${target.batch.batchNo} • SKT: ${target.batch.expiryDateText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlexibleQuantityInput(
                        product = target.product,
                        initialMilli = target.batch.remainingQtyMilli,
                        containerMilliOverride = target.batch.customUnitsPerContainerMilli,
                        label = "Yeni Kalan Stok",
                        testTagPrefix = "adjust_stock",
                        onMilliChanged = { newQtyMilli = it }
                    )
                    OutlinedTextField(
                        value = reasonNote,
                        onValueChange = { reasonNote = it },
                        label = { Text("Düzeltme Nedeni") },
                        placeholder = { Text("Örn: Sayım farkı") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = (newQtyMilli ?: -1L) >= 0L,
                    onClick = {
                        viewModel.adjustBatchRemaining(
                            target.batch.id,
                            newQtyMilli ?: target.batch.remainingQtyMilli,
                            reasonNote
                        )
                        adjustingBatch = null
                    }
                ) { Text("Güncelle") }
            },
            dismissButton = {
                TextButton(onClick = { adjustingBatch = null }) { Text("İptal") }
            }
        )
    }
}

@Composable
private fun InventoryBatchCard(
    item: BatchWithProduct,
    onAdjust: () -> Unit,
    onArchive: () -> Unit
) {
    val batch = item.batch
    val product = item.product
    val daysLeft = DateUtils.daysUntilEpochDay(batch.expiryEpochDay)
    val ratio = if (batch.initialQtyMilli > 0L) {
        (batch.remainingQtyMilli.toFloat() / batch.initialQtyMilli.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inventory_card_${batch.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Parti: ${batch.batchNo}  •  SKT: ${batch.expiryDateText}",
                        style = TabularNumberStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                when {
                    batch.remainingQtyMilli <= 0L -> StatusPill(
                        text = "TÜKENDİ",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                    daysLeft != null && daysLeft < 0 -> StatusPill(
                        text = "SKT GEÇMİŞ",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                    daysLeft != null && daysLeft <= 14 -> StatusPill(
                        text = "${daysLeft}g SKT",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    else -> StatusPill(
                        text = "AKTİF",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "Kalan: ${UnitEngine.formatDetailedStock(batch.remainingQtyMilli, product, batch.customUnitsPerContainerMilli)}",
                        style = TabularNumberStyle.copy(
                            fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Başlangıç: ${UnitEngine.formatDetailedStock(batch.initialQtyMilli, product, batch.customUnitsPerContainerMilli)}",
                        style = TabularNumberStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (batch.notes.isNotBlank()) {
                Text(
                    text = "Not: ${batch.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onAdjust,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Stok Düzelt")
                }
                OutlinedButton(
                    onClick = onArchive,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Arşivle")
                }
            }
        }
    }
}

@Composable
private fun MovementLogCard(item: MovementWithProduct) {
    val mv = item.movement
    val isPositive = mv.deltaMilli >= 0L
    val reasonLabel = when (mv.reason) {
        StockMovementEntity.MOVE_PALET_GIRIS -> "Palet / Parti Girişi"
        StockMovementEntity.MOVE_GUN_SONU_DUSUM -> "Gün Sonu Fiş Düşümü"
        StockMovementEntity.MOVE_FIS_IADE -> "Fiş Yeniden Açma İadesi"
        else -> "Manuel Stok Düzeltme"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${item.product.name} • Parti: ${mv.batchNoSnapshot}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$reasonLabel • ${DateUtils.formatMillisToDateTime(mv.timestampMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (mv.note.isNotBlank()) {
                    Text(
                        text = mv.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = (if (isPositive) "+" else "") + UnitEngine.formatBase(mv.deltaMilli, item.product.baseUnit),
                style = TabularNumberStyle.copy(
                    fontSize = MaterialTheme.typography.titleSmall.fontSize,
                    fontWeight = FontWeight.Bold
                ),
                color = if (isPositive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
        }
    }
}
