package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.FullDailySlip
import com.example.data.local.SlipLineWithDetails
import com.example.data.repository.EndOfDayPreviewResult
import com.example.domain.DateUtils
import com.example.domain.UnitEngine
import com.example.export.ExportService
import com.example.ui.components.FlexibleQuantityInput
import com.example.ui.components.StatusPill
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.DailySlipViewModel
import com.example.ui.viewmodel.SlipLineUiModel
import com.example.ui.viewmodel.SlipViewMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailySlipScreen(
    viewModel: DailySlipViewModel,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val selectedDateIso by viewModel.selectedDateIso.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val batchesByProduct by viewModel.batchesByProduct.collectAsStateWithLifecycle()
    val viewMode by viewModel.viewMode.collectAsStateWithLifecycle()
    val endOfDayPreview by viewModel.endOfDayPreview.collectAsStateWithLifecycle()

    var activeDispatchContext by remember { mutableStateOf<Pair<SlipLineWithDetails, Int>?>(null) }
    var editingTargetLine by remember { mutableStateOf<SlipLineWithDetails?>(null) }
    var showBulkTargetsDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showReopenConfirm by remember { mutableStateOf(false) }

    var pendingExportBytes by remember { mutableStateOf<ByteArray?>(null) }
    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val bytes = pendingExportBytes
        if (uri != null && bytes != null) {
            runCatching {
                ExportService.writeToUri(context, uri, bytes)
            }.onSuccess {
                onShowMessage("FR-08-03 PDF dosyası cihaza kaydedildi.")
            }.onFailure {
                onShowMessage("PDF kaydedilemedi: ${it.localizedMessage ?: "Bilinmeyen hata"}")
            }
        }
        pendingExportBytes = null
    }
    val saveXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        val bytes = pendingExportBytes
        if (uri != null && bytes != null) {
            runCatching {
                ExportService.writeToUri(context, uri, bytes)
            }.onSuccess {
                onShowMessage("FR-08-03 Excel (.xlsx) dosyası cihaza kaydedildi.")
            }.onFailure {
                onShowMessage("Excel kaydedilemedi: ${it.localizedMessage ?: "Bilinmeyen hata"}")
            }
        }
        pendingExportBytes = null
    }

    val slip = uiState.fullSlip
    val isClosed = uiState.isClosed

    Column(modifier = Modifier.fillMaxSize()) {
        // Tostmatik Marka Ust Baslik Karti
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TOSTMATİK • GURME FR-08-03",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Günlük Depo Çıkış Fişi",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    StatusPill(
                        text = if (isClosed) "KAPATILDI" else "AÇIK FİŞ",
                        containerColor = if (isClosed) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        contentColor = if (isClosed) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                    )
                }

                // Tarih ve Hizli Butonlar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { viewModel.shiftDate(-1) },
                            modifier = Modifier.testTag("prev_date_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Önceki gün")
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .clickable { showDatePicker = true }
                                .testTag("date_picker_btn")
                        ) {
                            Text(
                                text = DateUtils.formatIsoToDisplay(selectedDateIso),
                                style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        IconButton(
                            onClick = { viewModel.shiftDate(1) },
                            modifier = Modifier.testTag("next_date_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Sonraki gün")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!isClosed && slip != null) {
                            FilledTonalButton(
                                onClick = { showBulkTargetsDialog = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("bulk_targets_btn")
                            ) {
                                Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Emir Gir", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        IconButton(
                            onClick = {
                                viewModel.setViewMode(
                                    if (viewMode == SlipViewMode.CARDS) SlipViewMode.TABLE else SlipViewMode.CARDS
                                )
                            },
                            modifier = Modifier.testTag("toggle_view_mode_btn")
                        ) {
                            Icon(
                                imageVector = if (viewMode == SlipViewMode.CARDS) Icons.Default.TableChart else Icons.Default.ViewAgenda,
                                contentDescription = "Tablo veya kart görünümü"
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showExportMenu = true },
                                modifier = Modifier.testTag("export_menu_btn")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Excel veya PDF dışa aktar")
                            }
                            DropdownMenu(
                                expanded = showExportMenu,
                                onDismissRequest = { showExportMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Excel (.xlsx) Paylaş") },
                                    leadingIcon = { Icon(Icons.Default.GridOn, contentDescription = null) },
                                    onClick = {
                                        showExportMenu = false
                                        val s = slip ?: return@DropdownMenuItem
                                        runCatching {
                                            val bytes = ExportService.generateFr0803Xlsx(s)
                                            val uri = ExportService.createExportFileUri(
                                                context,
                                                "Tostmatik_FR0803_${s.slip.productionDateIso}.xlsx",
                                                bytes
                                            )
                                            ExportService.shareFile(
                                                context,
                                                uri,
                                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                "FR-08-03 Excel Paylaş"
                                            )
                                        }.onFailure {
                                            onShowMessage("Excel paylaşılamadı: ${it.localizedMessage ?: "Uygun uygulama bulunamadı"}")
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Excel (.xlsx) Cihaza Kaydet") },
                                    leadingIcon = { Icon(Icons.Default.FileDownload, contentDescription = null) },
                                    onClick = {
                                        showExportMenu = false
                                        val s = slip ?: return@DropdownMenuItem
                                        pendingExportBytes = ExportService.generateFr0803Xlsx(s)
                                        saveXlsxLauncher.launch("Tostmatik_FR0803_${s.slip.productionDateIso}.xlsx")
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("PDF Paylaş (FR-08-03)") },
                                    leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                                    onClick = {
                                        showExportMenu = false
                                        val s = slip ?: return@DropdownMenuItem
                                        runCatching {
                                            val bytes = ExportService.generateFr0803Pdf(s)
                                            val uri = ExportService.createExportFileUri(
                                                context,
                                                "Tostmatik_FR0803_${s.slip.productionDateIso}.pdf",
                                                bytes
                                            )
                                            ExportService.shareFile(context, uri, "application/pdf", "FR-08-03 PDF Paylaş")
                                        }.onFailure {
                                            onShowMessage("PDF paylaşılamadı: ${it.localizedMessage ?: "Uygun uygulama bulunamadı"}")
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("PDF Cihaza Kaydet") },
                                    leadingIcon = { Icon(Icons.Default.FileDownload, contentDescription = null) },
                                    onClick = {
                                        showExportMenu = false
                                        val s = slip ?: return@DropdownMenuItem
                                        pendingExportBytes = ExportService.generateFr0803Pdf(s)
                                        savePdfLauncher.launch("Tostmatik_FR0803_${s.slip.productionDateIso}.pdf")
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (slip == null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Bu tarih için fiş silinmiş veya henüz oluşturulmamış.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { viewModel.recreateCurrentSlip() },
                        modifier = Modifier.testTag("recreate_slip_btn")
                    ) {
                        Text("Fiş Oluştur")
                    }
                }
            }
        } else {
            Box(modifier = Modifier.weight(1f)) {
                if (viewMode == SlipViewMode.CARDS) {
                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = uiState.lines,
                            key = { it.lineId },
                            contentType = { "slip_card" }
                        ) { lineModel ->
                            SlipProductCard(
                                model = lineModel,
                                isClosed = isClosed,
                                onEditTarget = { if (!isClosed) editingTargetLine = lineModel.raw },
                                onOpenRound = { round -> activeDispatchContext = lineModel.raw to round }
                            )
                        }
                        item { Spacer(Modifier.height(8.dp)) }
                    }
                } else {
                    Fr0803PaperTableView(
                        lines = uiState.lines,
                        isClosed = isClosed,
                        onEditTarget = { if (!isClosed) editingTargetLine = it.raw },
                        onOpenRound = { line, round -> activeDispatchContext = line.raw to round }
                    )
                }
            }

            // Alt sabit Gun Sonu Kapatma Cubugu
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${uiState.activeDispatchedCount} ürün sevk edildi",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isClosed) "Stoktan düşüldü" else "Gün sonu stoktan düşmeyi bekliyor",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!isClosed) {
                            Button(
                                onClick = { viewModel.openEndOfDayPreview(slip.slip.id) },
                                enabled = uiState.activeDispatchedCount > 0,
                                modifier = Modifier.testTag("close_day_btn")
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Günü Bitir & Düş")
                            }
                        } else {
                            OutlinedButton(
                                onClick = { showReopenConfirm = true },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("reopen_day_btn")
                            ) {
                                Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Düzeltmeye Aç")
                            }
                        }
                    }
                }
            }
        }
    }

    activeDispatchContext?.let { (line, round) ->
        val freshLine = slip?.lines?.firstOrNull { it.line.id == line.line.id } ?: line
        val productBatches = batchesByProduct[freshLine.product.id].orEmpty()
        DispatchEntrySheet(
            lineDetails = freshLine,
            initialRound = round,
            batches = productBatches,
            isSlipClosed = isClosed,
            onDismiss = { activeDispatchContext = null },
            onSaveDispatch = { lineId, r, batchId, qty, reason, note, existingId ->
                viewModel.saveDispatch(lineId, r, batchId, qty, reason, note, existingId)
            },
            onDeleteDispatch = { viewModel.deleteDispatch(it) },
            onQuickAddBatch = { prodId, batchNo, skt, qty, notes, customSize, onCreated ->
                viewModel.quickAddBatch(prodId, batchNo, skt, qty, notes, customSize, onCreated)
            }
        )
    }

    editingTargetLine?.let { lineDetails ->
        var targetMilli by remember(lineDetails.line.id) { mutableStateOf<Long?>(lineDetails.line.targetQtyMilli) }
        AlertDialog(
            onDismissRequest = { editingTargetLine = null },
            title = { Text("${lineDetails.product.name} — Günlük Emir") },
            text = {
                FlexibleQuantityInput(
                    product = lineDetails.product,
                    initialMilli = lineDetails.line.targetQtyMilli,
                    label = "Hedef Emir",
                    testTagPrefix = "single_target",
                    onMilliChanged = { targetMilli = it }
                )
            },
            confirmButton = {
                Button(
                    enabled = targetMilli != null,
                    onClick = {
                        viewModel.updateTargetQty(lineDetails.line.id, targetMilli ?: 0L)
                        editingTargetLine = null
                    }
                ) { Text("Kaydet") }
            },
            dismissButton = {
                TextButton(onClick = { editingTargetLine = null }) { Text("İptal") }
            }
        )
    }

    if (showBulkTargetsDialog && slip != null) {
        BulkTargetsDialog(
            slip = slip,
            onDismiss = { showBulkTargetsDialog = false },
            onSaveAll = { map ->
                viewModel.saveBatchTargets(map)
                showBulkTargetsDialog = false
            }
        )
    }

    endOfDayPreview?.let { preview ->
        if (slip != null) {
            EndOfDayPreviewDialog(
                preview = preview,
                onDismiss = { viewModel.dismissEndOfDayPreview() },
                onConfirm = { viewModel.confirmCloseSlip(slip.slip.id) }
            )
        }
    }

    if (showReopenConfirm && slip != null) {
        AlertDialog(
            onDismissRequest = { showReopenConfirm = false },
            title = { Text("Fiş Düzeltme İçin Yeniden Açılsın mı?") },
            text = {
                Text("Bu fiş kapatılırken düşülen tüm stoklar ilgili partilere geri iade edilecektir.")
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.reopenSlip(slip.slip.id)
                    showReopenConfirm = false
                }) { Text("Evet, İade Et ve Aç") }
            },
            dismissButton = {
                TextButton(onClick = { showReopenConfirm = false }) { Text("Vazgeç") }
            }
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                            timeZone = TimeZone.getTimeZone("UTC")
                        }
                        viewModel.selectDate(fmt.format(Date(millis)))
                    }
                    showDatePicker = false
                }) { Text("Seç") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("İptal") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun SlipProductCard(
    model: SlipLineUiModel,
    isClosed: Boolean,
    onEditTarget: () -> Unit,
    onOpenRound: (Int) -> Unit
) {
    val lineDetails = model.raw
    val product = lineDetails.product
    val unit = product.baseUnit
    val target = lineDetails.line.targetQtyMilli

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("slip_card_${product.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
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
                        text = model.hierarchyText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = if (target > 0L) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (target > 0L) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .clickable(enabled = !isClosed, onClick = onEditTarget)
                        .testTag("target_pill_${product.id}")
                ) {
                    Text(
                        text = if (target > 0L) {
                            "Emir: ${UnitEngine.formatBase(target, unit)}"
                        } else {
                            "+ Emir"
                        },
                        style = TabularNumberStyle.copy(
                            fontSize = MaterialTheme.typography.labelMedium.fontSize,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ShipmentRoundBox(
                    label = "1. SEVK",
                    amountText = if (model.round1Milli > 0L) UnitEngine.formatBase(model.round1Milli, unit) else "Giriş",
                    hasValue = model.round1Milli > 0L,
                    isWaste = false,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("round1_btn_${product.id}"),
                    onClick = { onOpenRound(1) }
                )
                ShipmentRoundBox(
                    label = "2. SEVK",
                    amountText = if (model.round2Milli > 0L) UnitEngine.formatBase(model.round2Milli, unit) else "Giriş",
                    hasValue = model.round2Milli > 0L,
                    isWaste = false,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("round2_btn_${product.id}"),
                    onClick = { onOpenRound(2) }
                )
                ShipmentRoundBox(
                    label = "3. SEVK (Fire)",
                    amountText = if (model.round3Milli > 0L) UnitEngine.formatBase(model.round3Milli, unit) else "Fire/Ek",
                    hasValue = model.round3Milli > 0L,
                    isWaste = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("round3_btn_${product.id}"),
                    onClick = { onOpenRound(3) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Toplam: ${UnitEngine.formatBase(model.totalMilli, unit)}",
                        style = TabularNumberStyle.copy(
                            fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (model.totalMilli > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (model.batchSummary.isNotEmpty()) {
                        Text(
                            text = "Parti/SKT: ${model.batchSummary}",
                            style = TabularNumberStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (target > 0L) {
                    val diff = model.totalMilli - target
                    when {
                        diff == 0L -> StatusPill(
                            text = "TAM",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        diff < 0L -> StatusPill(
                            text = "Kalan ${UnitEngine.formatBase(-diff, unit)}",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        else -> StatusPill(
                            text = "+${UnitEngine.formatBase(diff, unit)}",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShipmentRoundBox(
    label: String,
    amountText: String,
    hasValue: Boolean,
    isWaste: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val containerColor = when {
        hasValue && isWaste -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
        hasValue -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }
    val borderColor = when {
        hasValue && isWaste -> MaterialTheme.colorScheme.tertiary
        hasValue -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = amountText,
                style = TabularNumberStyle.copy(
                    fontSize = MaterialTheme.typography.labelLarge.fontSize,
                    fontWeight = if (hasValue) FontWeight.Bold else FontWeight.Normal
                ),
                color = if (hasValue) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun Fr0803PaperTableView(
    lines: List<SlipLineUiModel>,
    isClosed: Boolean,
    onEditTarget: (SlipLineUiModel) -> Unit,
    onOpenRound: (SlipLineUiModel, Int) -> Unit
) {
    val hScroll = rememberScrollState()
    val wProd = 152.dp
    val wTarget = 100.dp
    val wSevk = 86.dp
    val wTotal = 100.dp
    val wBatch = 114.dp
    val wSkt = 94.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .horizontalScroll(hScroll)
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        Row {
            TableHeaderCell("1. PLANLAMA / EMİR", wProd + wTarget, isGroup = true)
            TableHeaderCell("2. PARÇALI DEPO SEVKİYATLARI", wSevk * 3, isGroup = true)
            TableHeaderCell("3. İZLENEBİLİRLİK", wTotal + wBatch + wSkt, isGroup = true)
        }
        Row {
            TableHeaderCell("ÜRÜN / HAMMADDE ADI", wProd)
            TableHeaderCell("GÜNLÜK EMİR\n(HEDEF)", wTarget)
            TableHeaderCell("1. SEVK", wSevk)
            TableHeaderCell("2. SEVK", wSevk)
            TableHeaderCell("3. SEVK\n(FİRE/EK)", wSevk)
            TableHeaderCell("TOPLAM\nTESLİM", wTotal)
            TableHeaderCell("PARTİ NO", wBatch)
            TableHeaderCell("SKT", wSkt)
        }
        lines.forEach { model ->
            val item = model.raw
            val unit = item.product.baseUnit
            val target = item.line.targetQtyMilli
            val batches = item.dispatches.map { it.batchNoSnapshot }.filter { it.isNotBlank() }.distinct().joinToString("/")
            val skts = item.dispatches.map { it.expirySnapshot }.filter { it.isNotBlank() }.distinct().joinToString("/")

            Row {
                TableBodyCell(item.product.name, wProd, bold = true, alignStart = true)
                TableBodyCell(
                    text = if (target > 0L) UnitEngine.formatBase(target, unit) else "-",
                    width = wTarget,
                    onClick = if (!isClosed) ({ onEditTarget(model) }) else null
                )
                TableBodyCell(
                    text = if (model.round1Milli > 0L) UnitEngine.formatBase(model.round1Milli, unit) else "+",
                    width = wSevk,
                    onClick = { onOpenRound(model, 1) }
                )
                TableBodyCell(
                    text = if (model.round2Milli > 0L) UnitEngine.formatBase(model.round2Milli, unit) else "+",
                    width = wSevk,
                    onClick = { onOpenRound(model, 2) }
                )
                TableBodyCell(
                    text = if (model.round3Milli > 0L) UnitEngine.formatBase(model.round3Milli, unit) else "+",
                    width = wSevk,
                    highlightAmber = model.round3Milli > 0L,
                    onClick = { onOpenRound(model, 3) }
                )
                TableBodyCell(
                    text = if (model.totalMilli > 0L) UnitEngine.formatBase(model.totalMilli, unit) else "-",
                    width = wTotal,
                    bold = true
                )
                TableBodyCell(batches.ifBlank { "-" }, wBatch)
                TableBodyCell(skts.ifBlank { "-" }, wSkt)
            }
        }
    }
}

@Composable
private fun TableHeaderCell(text: String, width: Dp, isGroup: Boolean = false) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(width)
            .height(if (isGroup) 30.dp else 44.dp)
            .background(
                if (isGroup) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .border(0.7.dp, MaterialTheme.colorScheme.outline)
            .padding(horizontal = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = if (isGroup) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun TableBodyCell(
    text: String,
    width: Dp,
    bold: Boolean = false,
    alignStart: Boolean = false,
    highlightAmber: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    Box(
        contentAlignment = if (alignStart) Alignment.CenterStart else Alignment.Center,
        modifier = Modifier
            .width(width)
            .height(48.dp)
            .background(
                if (highlightAmber) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surface
            )
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
            .let { mod -> if (onClick != null) mod.clickable(onClick = onClick) else mod }
            .padding(horizontal = 6.dp)
    ) {
        Text(
            text = text,
            style = TabularNumberStyle.copy(
                fontSize = MaterialTheme.typography.bodySmall.fontSize,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (alignStart) TextAlign.Start else TextAlign.Center
        )
    }
}

@Composable
private fun BulkTargetsDialog(
    slip: FullDailySlip,
    onDismiss: () -> Unit,
    onSaveAll: (Map<Long, Long>) -> Unit
) {
    val sorted = remember(slip) {
        slip.lines
            .filter { it.product.isActive || it.line.targetQtyMilli > 0L }
            .sortedBy { it.line.sortOrder }
    }
    val inputs = remember(slip) {
        mutableStateMapOf<Long, String>().apply {
            sorted.forEach { l ->
                put(l.line.id, if (l.line.targetQtyMilli > 0L) UnitEngine.formatNumber(l.line.targetQtyMilli) else "")
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Günlük Emir Listesi") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sorted.forEach { item ->
                    val currentText = inputs[item.line.id] ?: ""
                    OutlinedTextField(
                        value = currentText,
                        onValueChange = { inputs[item.line.id] = it },
                        label = { Text("${item.product.name} (${item.product.baseUnit})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val parsed = mutableMapOf<Long, Long>()
                sorted.forEach { item ->
                    val txt = inputs[item.line.id].orEmpty()
                    val milli = if (txt.isBlank()) 0L else UnitEngine.parseToMilli(txt)
                    if (milli != null) parsed[item.line.id] = milli
                }
                onSaveAll(parsed)
            }) { Text("Emirleri Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}

@Composable
private fun EndOfDayPreviewDialog(
    preview: EndOfDayPreviewResult,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.CheckCircle, contentDescription = null) },
        title = { Text("Gün Sonu Stok Düşüm Özeti") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (preview.missingBatchCount > 0) {
                    Text(
                        text = "${preview.missingBatchCount} sevkiyat kaleminde Parti No seçilmemiş.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                preview.previews.forEach { item ->
                    Surface(
                        color = if (item.isInsufficient) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "${item.product.name} • Parti: ${item.batch.batchNo}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "SKT: ${item.batch.expiryDateText}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Mevcut: ${UnitEngine.formatDetailedStock(item.batch.remainingQtyMilli, item.product, item.batch.customUnitsPerContainerMilli)}",
                                style = TabularNumberStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize)
                            )
                            Text(
                                text = "Çıkış: -${UnitEngine.formatDetailedStock(item.totalDeductMilli, item.product, item.batch.customUnitsPerContainerMilli)}",
                                style = TabularNumberStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = if (item.isInsufficient) {
                                    "YETERSİZ STOK!"
                                } else {
                                    "Yeni Kalan: ${UnitEngine.formatDetailedStock(item.newRemainingMilli, item.product, item.batch.customUnitsPerContainerMilli)}"
                                },
                                style = TabularNumberStyle.copy(
                                    fontSize = MaterialTheme.typography.bodySmall.fontSize,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (item.isInsufficient) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = preview.canClose,
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_close_day_btn")
            ) { Text("Onayla ve Stoktan Düş") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}
