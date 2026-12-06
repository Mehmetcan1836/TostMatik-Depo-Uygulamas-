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
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
                        items(summaries, key = { it.productId }) { s ->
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
                            items(traceResults) { rec ->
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
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(allSlips, key = { it.slip.id }) { slip ->
                        val isClosed = slip.slip.status == DailySlipEntity.STATUS_CLOSED
                        val activeProductsCount = slip.lines.count { it.dispatches.isNotEmpty() || it.line.targetQtyMilli > 0L }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSlipDate(slip.slip.productionDateIso) }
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
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val bytes = ExportService.generateFr0803Pdf(slip)
                                            val uri = ExportService.createExportFileUri(
                                                context,
                                                "Tostmatik_FR0803_${slip.slip.productionDateIso}.pdf",
                                                bytes
                                            )
                                            ExportService.shareFile(context, uri, "application/pdf", "FR-08-03 PDF Paylaş")
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("PDF")
                                    }
                                    OutlinedButton(
                                        onClick = {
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
