package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.DispatchEntryEntity
import com.example.data.local.InventoryBatchEntity
import com.example.data.local.SlipLineWithDetails
import com.example.domain.UnitEngine
import com.example.ui.components.AddBatchDialog
import com.example.ui.components.BatchSelectionCard
import com.example.ui.components.FlexibleQuantityInput
import com.example.ui.components.StatusPill
import com.example.ui.theme.TabularNumberStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DispatchEntrySheet(
    lineDetails: SlipLineWithDetails,
    initialRound: Int,
    batches: List<InventoryBatchEntity>,
    isSlipClosed: Boolean,
    onDismiss: () -> Unit,
    onSaveDispatch: (
        slipLineId: Long,
        round: Int,
        batchId: Long,
        qtyMilli: Long,
        wasteReason: String,
        note: String,
        existingId: Long
    ) -> Unit,
    onDeleteDispatch: (Long) -> Unit,
    onQuickAddBatch: (
        productId: Long,
        batchNo: String,
        expiryRaw: String,
        initialQtyMilli: Long,
        notes: String,
        customContainerMilli: Long,
        onCreated: (Long) -> Unit
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val product = lineDetails.product

    var selectedRound by remember { mutableStateOf(initialRound.coerceIn(1, 3)) }
    var editingDispatchId by remember { mutableStateOf(0L) }
    var quantityMilli by remember { mutableStateOf<Long?>(0L) }
    var prefillMilli by remember { mutableStateOf(0L) }
    var selectedBatchId by remember {
        mutableStateOf(
            lineDetails.dispatches.lastOrNull()?.batchId
                ?: batches.firstOrNull { it.remainingQtyMilli > 0L }?.id
        )
    }
    var wasteReason by remember { mutableStateOf(DispatchEntryEntity.REASON_FIRE_BOZUK) }
    var note by remember { mutableStateOf("") }
    var showAddBatchDialog by remember { mutableStateOf(false) }
    var inputResetTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(batches) {
        if (selectedBatchId == null || batches.none { it.id == selectedBatchId }) {
            selectedBatchId = lineDetails.dispatches.lastOrNull()?.batchId
                ?.takeIf { id -> batches.any { it.id == id } }
                ?: batches.firstOrNull { it.remainingQtyMilli > 0L }?.id
                ?: batches.firstOrNull()?.id
        }
    }

    val totalIssued = lineDetails.dispatches.sumOf { it.quantityMilli }
    val remainingOrderMilli = (lineDetails.line.targetQtyMilli - totalIssued).coerceAtLeast(0L)
    val selectedBatch = batches.firstOrNull { it.id == selectedBatchId }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = UnitEngine.formatPalletHierarchy(product),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (lineDetails.line.targetQtyMilli > 0L) {
                    StatusPill(
                        text = "Emir: ${UnitEngine.formatBase(lineDetails.line.targetQtyMilli, product.baseUnit)}",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Toplam Çıkan", style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = UnitEngine.formatBase(totalIssued, product.baseUnit),
                            style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Emirden Kalan", style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = UnitEngine.formatBase(remainingOrderMilli, product.baseUnit),
                            style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold),
                            color = if (remainingOrderMilli > 0L) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (lineDetails.dispatches.isNotEmpty()) {
                Text(
                    text = "Kayıtlı Sevkiyatlar",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                lineDetails.dispatches.sortedBy { it.shipmentRound }.forEach { d ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatusPill(
                                        text = "${d.shipmentRound}. SEVK",
                                        containerColor = if (d.shipmentRound == 3) {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.primaryContainer
                                        },
                                        contentColor = if (d.shipmentRound == 3) {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        }
                                    )
                                    Text(
                                        text = UnitEngine.formatDetailedStock(d.quantityMilli, product),
                                        style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Parti: ${d.batchNoSnapshot}  •  SKT: ${d.expirySnapshot}",
                                    style = TabularNumberStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (d.shipmentRound == 3) {
                                    Text(
                                        text = "Neden: ${wasteReasonLabel(d.wasteReason)}${if (d.note.isNotBlank()) " — ${d.note}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                            if (!isSlipClosed) {
                                IconButton(onClick = {
                                    editingDispatchId = d.id
                                    selectedRound = d.shipmentRound
                                    selectedBatchId = d.batchId
                                    prefillMilli = d.quantityMilli
                                    quantityMilli = d.quantityMilli
                                    wasteReason = d.wasteReason
                                    note = d.note
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Sevkiyatı düzenle")
                                }
                                IconButton(onClick = { onDeleteDispatch(d.id) }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Sevkiyatı sil",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!isSlipClosed) {
                HorizontalDivider()
                Text(
                    text = if (editingDispatchId == 0L) "Yeni Sevkiyat Ekle" else "Sevkiyatı Düzenle",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        1 to "1. Sevk",
                        2 to "2. Sevk",
                        3 to "3. Sevk (Fire)"
                    ).forEach { (round, title) ->
                        FilterChip(
                            selected = selectedRound == round,
                            onClick = { selectedRound = round },
                            label = { Text(title, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("round_chip_$round"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (round == 3) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                }
                            )
                        )
                    }
                }

                if (selectedRound == 3) {
                    Text("3. Sevk Nedeni", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            DispatchEntryEntity.REASON_FIRE_BOZUK to "Fire / Bozuk",
                            DispatchEntryEntity.REASON_EKSIK to "Eksik",
                            DispatchEntryEntity.REASON_EK_TALEP to "Ek Talep"
                        ).forEach { (code, label) ->
                            FilterChip(
                                selected = wasteReason == code,
                                onClick = { wasteReason = code },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                if (remainingOrderMilli > 0L && editingDispatchId == 0L) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { prefillMilli = remainingOrderMilli },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Kalan (${UnitEngine.formatBase(remainingOrderMilli, product.baseUnit)})")
                        }
                        if (selectedRound == 1 && totalIssued == 0L && remainingOrderMilli >= 2_000L) {
                            OutlinedButton(
                                onClick = { prefillMilli = remainingOrderMilli / 2L },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Yarısı (${UnitEngine.formatBase(remainingOrderMilli / 2L, product.baseUnit)})")
                            }
                        }
                    }
                }

                FlexibleQuantityInput(
                    product = product,
                    initialMilli = prefillMilli,
                    resetTrigger = inputResetTrigger,
                    containerMilliOverride = selectedBatch?.customUnitsPerContainerMilli ?: 0L,
                    dispatchUnitsOnly = true,
                    label = "$selectedRound. Sevk Miktarı",
                    testTagPrefix = "dispatch_qty",
                    onMilliChanged = { quantityMilli = it }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Parti No & SKT Seçin *",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = { showAddBatchDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Parti Ekle")
                    }
                }

                if (batches.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Bu ürün için kayıtlı parti yok. '+ Parti Ekle' ile hızlıca parti girin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        batches.forEach { batch ->
                            BatchSelectionCard(
                                batch = batch,
                                product = product,
                                selected = selectedBatchId == batch.id,
                                requestedMilli = quantityMilli ?: 0L,
                                onSelect = { selectedBatchId = batch.id }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Açıklama (İsteğe bağlı)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val validQty = (quantityMilli ?: 0L) > 0L
                val canSave = validQty && selectedBatch != null

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (editingDispatchId != 0L) {
                        OutlinedButton(
                            onClick = {
                                editingDispatchId = 0L
                                prefillMilli = 0L
                                note = ""
                                inputResetTrigger++
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Vazgeç") }
                    } else {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        ) { Text("Kapat") }
                    }
                    Button(
                        enabled = canSave,
                        onClick = {
                            val b = selectedBatch ?: return@Button
                            val q = quantityMilli ?: return@Button
                            onSaveDispatch(
                                lineDetails.line.id,
                                selectedRound,
                                b.id,
                                q,
                                wasteReason,
                                note,
                                editingDispatchId
                            )
                            editingDispatchId = 0L
                            prefillMilli = 0L
                            note = ""
                            inputResetTrigger++
                        },
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("save_dispatch_btn")
                    ) {
                        Text(if (editingDispatchId == 0L) "Sevkiyatı Kaydet" else "Değişikliği Kaydet")
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Kapat (Fiş Kapatılmış)") }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showAddBatchDialog) {
        AddBatchDialog(
            products = listOf(product),
            initialProduct = product,
            onDismiss = { showAddBatchDialog = false },
            onSaveBatchList = { entries ->
                entries.firstOrNull()?.let { item ->
                    onQuickAddBatch(
                        item.productId,
                        item.batchNo,
                        item.expiryRaw,
                        item.initialQtyMilli,
                        item.notes,
                        item.customUnitsPerContainerMilli
                    ) { createdId ->
                        selectedBatchId = createdId
                    }
                }
                showAddBatchDialog = false
            }
        )
    }
}

fun wasteReasonLabel(code: String): String = when (code) {
    DispatchEntryEntity.REASON_FIRE_BOZUK -> "Fire / Bozuk"
    DispatchEntryEntity.REASON_EKSIK -> "Eksik Telafisi"
    DispatchEntryEntity.REASON_EK_TALEP -> "Ek Talep"
    else -> "Normal"
}
