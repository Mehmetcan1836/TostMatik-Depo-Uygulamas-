package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.DailySlipEntity
import com.example.domain.DateUtils
import com.example.domain.UnitEngine
import com.example.export.ExportService
import com.example.ui.components.StatusPill
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.ReportRange
import com.example.ui.viewmodel.ReportsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel,
    onOpenSlipDate: (String) -> Unit
) {
    val context = LocalContext.current
    val selectedRange by viewModel.selectedRange.collectAsStateWithLifecycle()
    val summaries by viewModel.consumptionSummaries.collectAsStateWithLifecycle()
    val traceResults by viewModel.batchTraceResults.collectAsStateWithLifecycle()
    val batchQuery by viewModel.batchSearchQuery.collectAsStateWithLifecycle()
    val allSlips by viewModel.allSlips.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(0) }
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedSlipIds by remember { mutableStateOf(setOf<Long>()) }
    var deleteConfirmIds by remember { mutableStateOf<List<Long>?>(null) }
    var restoreStockOnDelete by remember { mutableStateOf(true) }

    LaunchedEffect(allSlips) {
        val validIds = allSlips.map { it.slip.id }.toSet()
        selectedSlipIds = selectedSlipIds.intersect(validIds)
        if (allSlips.isEmpty()) {
            isSelectionMode = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Tüketim & Fire") },
                icon = { Icon(Icons.Default.Analytics, contentDescription = null) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Parti İzleme") },
                icon = { Icon(Icons.Default.QrCode2, contentDescription = null) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Geçmiş Fişler") },
                icon = { Icon(Icons.Default.Description, contentDescription = null) }
            )
        }

        when (selectedTab) {
            0 -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportRange.entries.forEach { r ->
                        FilterChip(
                            selected = selectedRange == r,
                            onClick = { viewModel.setRange(r) },
                            label = { Text(r.label) }
                        )
                    }
                }

                if (summaries.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Seçilen dönemde sevkiyat kaydı bulunamadı.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = summaries,
                            key = { it.productId },
                            contentType = { "summary_card" }
                        ) { s ->
                            val wasteRatio = if (s.totalDeliveredMilli > 0L) {
                                s.round3WasteMilli.toFloat() / s.totalDeliveredMilli.toFloat()
                            } else 0f
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = s.productName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Toplam: ${UnitEngine.formatBase(s.totalDeliveredMilli, s.baseUnit)}",
                                            style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "1. Sevk: ${UnitEngine.formatBase(s.round1Milli, s.baseUnit)}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            text = "2. Sevk: ${UnitEngine.formatBase(s.round2Milli, s.baseUnit)}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            text = "3. Sevk (Fire/Ek): ${UnitEngine.formatBase(s.round3WasteMilli, s.baseUnit)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (s.round3WasteMilli > 0L) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (s.round3WasteMilli > 0L) {
                                        LinearProgressIndicator(
                                            progress = { wasteRatio.coerceIn(0f, 1f) },
                                            color = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.fillMaxWidth().height(5.dp)
                                        )
                                        Text(
                                            text = "3. Sevk (Fire/Ek) Oranı: %${String.format("%.1f", wasteRatio * 100f)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    OutlinedTextField(
                        value = batchQuery,
                        onValueChange = viewModel::setBatchSearchQuery,
                        placeholder = { Text("Parti No veya Ürün Adı ile izle...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .testTag("trace_search_input")
                    )

                    if (traceResults.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Eşleşen parti kullanım kaydı yok.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                items = traceResults,
                                key = { it.dispatchId },
                                contentType = { "trace_card" }
                            ) { rec ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenSlipDate(rec.dateIso) }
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
                                                text = "${rec.productName} • Parti: ${rec.batchNo}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Üretim: ${DateUtils.formatIsoToDisplay(rec.dateIso)}  •  SKT: ${rec.expiryText}",
                                                style = TabularNumberStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (rec.shipmentRound == 3) {
                                                Text(
                                                    text = "3. Sevk (${wasteReasonLabel(rec.wasteReason)})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.tertiary
                                                )
                                            }
                                        }
                                        Text(
                                            text = UnitEngine.formatBase(rec.quantityMilli, rec.baseUnit),
                                            style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (allSlips.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isSelectionMode) {
                                Text(
                                    text = "${allSlips.size} kayıtlı fiş",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = {
                                        isSelectionMode = true
                                        selectedSlipIds = emptySet()
                                    },
                                    modifier = Modifier.testTag("select_slips_mode_btn")
                                ) {
                                    Icon(Icons.Default.CheckBox, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Seç & Sil")
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${selectedSlipIds.size} seçili",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val allSelected = selectedSlipIds.size == allSlips.size
                                    TextButton(
                                        onClick = {
                                            selectedSlipIds = if (allSelected) {
                                                emptySet()
                                            } else {
                                                allSlips.map { it.slip.id }.toSet()
                                            }
                                        },
                                        modifier = Modifier.testTag("select_all_slips_btn")
                                    ) {
                                        Text(if (allSelected) "Temizle" else "Tümünü Seç")
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(
                                        onClick = {
                                            isSelectionMode = false
                                            selectedSlipIds = emptySet()
                                        }
                                    ) {
                                        Text("İptal")
                                    }
                                    Button(
                                        enabled = selectedSlipIds.isNotEmpty(),
                                        onClick = {
                                            restoreStockOnDelete = true
                                            deleteConfirmIds = selectedSlipIds.toList()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError
                                        ),
                                        modifier = Modifier.testTag("delete_selected_slips_btn")
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Sil (${selectedSlipIds.size})")
                                    }
                                }
                            }
                        }
                    }

                    if (allSlips.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Henüz kayıtlı geçmiş fiş bulunmuyor.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(
                                items = allSlips,
                                key = { it.slip.id },
                                contentType = { "past_slip_card" }
                            ) { slip ->
                                val isClosed = slip.slip.status == DailySlipEntity.STATUS_CLOSED
                                val activeProductsCount = slip.lines.count { it.dispatches.isNotEmpty() || it.line.targetQtyMilli > 0L }
                                val isChecked = selectedSlipIds.contains(slip.slip.id)

                                fun toggleSelection() {
                                    selectedSlipIds = if (isChecked) {
                                        selectedSlipIds - slip.slip.id
                                    } else {
                                        selectedSlipIds + slip.slip.id
                                    }
                                }

                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelectionMode && isChecked) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        }
                                    ),
                                    border = BorderStroke(
                                        width = if (isSelectionMode && isChecked) 1.5.dp else 1.dp,
                                        color = if (isSelectionMode && isChecked) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("past_slip_card_${slip.slip.id}")
                                        .clickable {
                                            if (isSelectionMode) {
                                                toggleSelection()
                                            } else {
                                                onOpenSlipDate(slip.slip.productionDateIso)
                                            }
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (isSelectionMode) {
                                                    Checkbox(
                                                        checked = isChecked,
                                                        onCheckedChange = { toggleSelection() },
                                                        modifier = Modifier.testTag("slip_checkbox_${slip.slip.id}")
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                }
                                                Column {
                                                    Text(
                                                        text = DateUtils.formatIsoToDayLabel(slip.slip.productionDateIso),
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = "${slip.slip.docNo} • $activeProductsCount aktif satır",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                StatusPill(
                                                    text = if (isClosed) "KAPATILDI" else "AÇIK",
                                                    containerColor = if (isClosed) {
                                                        MaterialTheme.colorScheme.primaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.tertiaryContainer
                                                    },
                                                    contentColor = if (isClosed) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onTertiaryContainer
                                                    }
                                                )
                                                if (!isSelectionMode) {
                                                    IconButton(
                                                        onClick = {
                                                            restoreStockOnDelete = true
                                                            deleteConfirmIds = listOf(slip.slip.id)
                                                        },
                                                        modifier = Modifier.testTag("delete_single_slip_${slip.slip.id}")
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Delete,
                                                            contentDescription = "Fişi sil",
                                                            tint = MaterialTheme.colorScheme.error
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        if (!isSelectionMode) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = {
                                                        runCatching {
                                                            val bytes = ExportService.generateFr0803Pdf(slip)
                                                            val uri = ExportService.createExportFileUri(
                                                                context,
                                                                "Tostmatik_FR0803_${slip.slip.productionDateIso}.pdf",
                                                                bytes
                                                            )
                                                            ExportService.shareFile(context, uri, "application/pdf", "FR-08-03 PDF Paylaş")
                                                        }.onFailure {
                                                            viewModel.showMessage("PDF paylaşılamadı: ${it.localizedMessage ?: "Uygun uygulama bulunamadı"}")
                                                        }
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("PDF")
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        runCatching {
                                                            val bytes = ExportService.generateFr0803Xlsx(slip)
                                                            val uri = ExportService.createExportFileUri(
                                                                context,
                                                                "Tostmatik_FR0803_${slip.slip.productionDateIso}.xlsx",
                                                                bytes
                                                            )
                                                            ExportService.shareFile(
                                                                context,
                                                                uri,
                                                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                                "FR-08-03 Excel Paylaş"
                                                            )
                                                        }.onFailure {
                                                            viewModel.showMessage("Excel paylaşılamadı: ${it.localizedMessage ?: "Uygun uygulama bulunamadı"}")
                                                        }
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Excel")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteConfirmIds?.let { ids ->
        val hasClosedSlip = allSlips.any { it.slip.id in ids && it.slip.status == DailySlipEntity.STATUS_CLOSED }
        AlertDialog(
            onDismissRequest = { deleteConfirmIds = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Fiş Silme Onayı") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (ids.size == 1) {
                            "Seçilen geçmiş fiş ve bağlı sevkiyat kayıtları silinecek."
                        } else {
                            "Seçilen ${ids.size} geçmiş fiş ve bağlı sevkiyat kayıtları silinecek."
                        }
                    )
                    if (hasClosedSlip) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { restoreStockOnDelete = !restoreStockOnDelete }
                        ) {
                            Checkbox(
                                checked = restoreStockOnDelete,
                                onCheckedChange = { restoreStockOnDelete = it }
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Kapatılmış fişlerin stok düşümünü partilere iade et",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSlips(ids, restoreStockOnDelete)
                        deleteConfirmIds = null
                        selectedSlipIds = emptySet()
                        isSelectionMode = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_slips_btn")
                ) {
                    Text("Evet, Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmIds = null }) {
                    Text("Vazgeç")
                }
            }
        )
    }
}

