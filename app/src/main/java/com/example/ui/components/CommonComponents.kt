package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.InventoryBatchEntity
import com.example.data.local.ProductEntity
import com.example.data.repository.PendingBatchInput
import com.example.domain.DateUtils
import com.example.domain.UnitEngine
import com.example.ui.theme.TabularNumberStyle

data class UnitOption(
    val label: String,
    val sizeMilli: Long
)

fun buildUnitOptions(
    product: ProductEntity,
    containerMilliOverride: Long = 0L,
    dispatchUnitsOnly: Boolean = false
): List<UnitOption> {
    if (dispatchUnitsOnly) {
        val list = mutableListOf(UnitOption(product.baseUnit, UnitEngine.SCALE))
        // Ornegin Tereyagi (kg + Paket=1kg) icin hem kg hem paket sun, koli/palet/baton gosterme
        if (product.subUnitName.equals("Paket", ignoreCase = true) &&
            !product.baseUnit.equals("paket", ignoreCase = true) &&
            product.unitsPerSubUnitMilli > 0L
        ) {
            list += UnitOption(
                "paket (${UnitEngine.formatBase(product.unitsPerSubUnitMilli, product.baseUnit)})",
                product.unitsPerSubUnitMilli
            )
        }
        return list
    }

    val list = mutableListOf(UnitOption(product.baseUnit, UnitEngine.SCALE))
    if (product.subUnitName.isNotBlank() && product.unitsPerSubUnitMilli > 0L) {
        list += UnitOption(
            "${product.subUnitName} (${UnitEngine.formatBase(product.unitsPerSubUnitMilli, product.baseUnit)})",
            product.unitsPerSubUnitMilli
        )
    }
    val containerSize = UnitEngine.effectiveContainerMilli(product, containerMilliOverride)
    if (!product.baseUnit.equals("koli", ignoreCase = true) &&
        product.containerName.isNotBlank() &&
        containerSize > 0L
    ) {
        list += UnitOption(
            "${product.containerName} (${UnitEngine.formatBase(containerSize, product.baseUnit)})",
            containerSize
        )
    }
    val palletSize = if (product.containersPerPallet > 0 && containerSize > 0L) {
        product.containersPerPallet.toLong() * containerSize
    } else {
        UnitEngine.palletSizeMilli(product)
    }
    if (palletSize > 0L) {
        list += UnitOption(
            "Palet (${product.containersPerPallet} ${product.containerName.ifBlank { "Koli" }})",
            palletSize
        )
    }
    return list
}

@Composable
fun FlexibleQuantityInput(
    product: ProductEntity,
    initialMilli: Long = 0L,
    resetTrigger: Int = 0,
    containerMilliOverride: Long = 0L,
    dispatchUnitsOnly: Boolean = false,
    label: String = "Miktar",
    testTagPrefix: String = "qty",
    onMilliChanged: (Long?) -> Unit
) {
    val unitOptions = remember(
        product.id,
        product.baseUnit,
        product.unitsPerContainerMilli,
        product.unitsPerSubUnitMilli,
        product.containersPerPallet,
        containerMilliOverride,
        dispatchUnitsOnly
    ) {
        buildUnitOptions(product, containerMilliOverride, dispatchUnitsOnly)
    }
    var selectedUnitIndex by remember(product.id) { mutableStateOf(0) }
    var textValue by remember(product.id) {
        mutableStateOf(if (initialMilli > 0L) UnitEngine.formatNumber(initialMilli) else "")
    }

    LaunchedEffect(initialMilli, resetTrigger) {
        if (initialMilli > 0L) {
            selectedUnitIndex = 0
            textValue = UnitEngine.formatNumber(initialMilli)
            onMilliChanged(initialMilli)
        } else if (resetTrigger > 0) {
            selectedUnitIndex = 0
            textValue = ""
            onMilliChanged(0L)
        }
    }

    val currentUnit = unitOptions.getOrElse(selectedUnitIndex) { unitOptions.first() }
    val computedMilli = remember(textValue, currentUnit) {
        if (textValue.isBlank()) 0L
        else UnitEngine.convertUnitCountToMilli(textValue, currentUnit.sizeMilli)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (unitOptions.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                unitOptions.forEachIndexed { idx, opt ->
                    FilterChip(
                        selected = idx == selectedUnitIndex,
                        onClick = {
                            selectedUnitIndex = idx
                            val recalc = if (textValue.isBlank()) 0L
                            else UnitEngine.convertUnitCountToMilli(textValue, opt.sizeMilli)
                            onMilliChanged(recalc)
                        },
                        label = { Text(opt.label, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.testTag("${testTagPrefix}_unit_chip_$idx"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        OutlinedTextField(
            value = textValue,
            onValueChange = { raw ->
                textValue = raw
                val parsed = if (raw.isBlank()) 0L else UnitEngine.convertUnitCountToMilli(raw, currentUnit.sizeMilli)
                onMilliChanged(parsed)
            },
            label = { Text("$label (${currentUnit.label})") },
            placeholder = { Text("Örn: 6 veya 26,5") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            isError = textValue.isNotBlank() && computedMilli == null,
            supportingText = {
                if (textValue.isNotBlank() && computedMilli == null) {
                    Text("Geçerli bir sayı girin (örn: 6 veya 26,5)")
                } else if (computedMilli != null && computedMilli > 0L) {
                    val previewText = if (dispatchUnitsOnly) {
                        UnitEngine.formatBase(computedMilli, product.baseUnit)
                    } else {
                        UnitEngine.formatDetailedStock(computedMilli, product, containerMilliOverride)
                    }
                    Text(
                        text = "Toplam: $previewText",
                        style = TabularNumberStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${testTagPrefix}_input")
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun BatchSelectionCard(
    batch: InventoryBatchEntity,
    product: ProductEntity,
    selected: Boolean,
    requestedMilli: Long = 0L,
    onSelect: () -> Unit
) {
    val daysLeft = DateUtils.daysUntilEpochDay(batch.expiryEpochDay)
    val isExpired = daysLeft != null && daysLeft < 0
    val isSoon = daysLeft != null && daysLeft in 0..14
    val insufficient = requestedMilli > 0L && requestedMilli > batch.remainingQtyMilli

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("batch_card_${batch.id}"),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = when {
                insufficient && selected -> MaterialTheme.colorScheme.error
                selected -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = selected, onClick = onSelect)
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Parti: ${batch.batchNo}",
                        style = TabularNumberStyle.copy(
                            fontSize = MaterialTheme.typography.titleSmall.fontSize,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (isExpired) {
                        StatusPill(
                            text = "SKT GEÇMİŞ",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    } else if (isSoon) {
                        StatusPill(
                            text = "${daysLeft}g kaldı",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
                Text(
                    text = "SKT: ${batch.expiryDateText.ifBlank { "Belirtilmedi" }}",
                    style = TabularNumberStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Kalan: ${UnitEngine.formatDetailedStock(batch.remainingQtyMilli, product, batch.customUnitsPerContainerMilli)}",
                    style = TabularNumberStyle.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize),
                    color = if (insufficient) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
                if (insufficient) {
                    Text(
                        text = "Uyarı: Girilen miktar kalan parti stoğunu aşıyor!",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

private data class BatchDraft(
    val productId: Long,
    val batchNo: String = "",
    val expiryText: String = "",
    val notes: String = "",
    val useKoliMode: Boolean,
    val koliSizeText: String,
    val amountText: String = ""
)

private fun defaultDraftFor(p: ProductEntity): BatchDraft {
    val hasKoli = !p.baseUnit.equals("koli", true) && p.unitsPerContainerMilli > 0L
    return BatchDraft(
        productId = p.id,
        useKoliMode = hasKoli,
        koliSizeText = if (p.unitsPerContainerMilli > 0L) UnitEngine.formatNumber(p.unitsPerContainerMilli) else ""
    )
}

private fun computeDraftQtyMilli(prod: ProductEntity, draft: BatchDraft): Long? {
    if (draft.amountText.isBlank()) return null
    val koliSizeMilli = UnitEngine.parseToMilli(draft.koliSizeText) ?: 0L
    return if (draft.useKoliMode) {
        if (koliSizeMilli <= 0L) null else UnitEngine.convertUnitCountToMilli(draft.amountText, koliSizeMilli)
    } else {
        UnitEngine.parseToMilli(draft.amountText)
    }
}

private fun draftToPendingInput(prod: ProductEntity, draft: BatchDraft): PendingBatchInput? {
    if (draft.batchNo.isBlank() || draft.expiryText.isBlank()) return null
    val qtyMilli = computeDraftQtyMilli(prod, draft) ?: return null
    if (qtyMilli <= 0L) return null
    val koliSizeMilli = UnitEngine.parseToMilli(draft.koliSizeText) ?: 0L
    val customOverride = if (draft.useKoliMode && koliSizeMilli > 0L && koliSizeMilli != prod.unitsPerContainerMilli) {
        koliSizeMilli
    } else 0L
    return PendingBatchInput(
        productId = prod.id,
        batchNo = draft.batchNo,
        expiryRaw = draft.expiryText,
        initialQtyMilli = qtyMilli,
        notes = draft.notes,
        customUnitsPerContainerMilli = customOverride
    )
}

/**
 * Her urun icin bagimsiz taslak tutan ve tek seferde birden fazla urunu kaydedebilen hizli Parti Ekleme dialogu.
 */
@Composable
fun AddBatchDialog(
    products: List<ProductEntity>,
    initialProduct: ProductEntity?,
    onDismiss: () -> Unit,
    onSaveBatchList: (List<PendingBatchInput>) -> Unit
) {
    var selectedProduct by remember { mutableStateOf(initialProduct ?: products.firstOrNull()) }
    val drafts = remember(products) { mutableStateMapOf<Long, BatchDraft>() }

    fun getDraft(p: ProductEntity): BatchDraft = drafts[p.id] ?: defaultDraftFor(p)
    fun updateDraft(p: ProductEntity, transform: (BatchDraft) -> BatchDraft) {
        drafts[p.id] = transform(getDraft(p))
    }

    val prod = selectedProduct
    val currentDraft = prod?.let { getDraft(it) }
    val computedMilli = if (prod != null && currentDraft != null) computeDraftQtyMilli(prod, currentDraft) else null
    val readyEntries = products.mapNotNull { p ->
        drafts[p.id]?.let { d -> draftToPendingInput(p, d) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Inventory2, contentDescription = null) },
        title = { Text("Hızlı Parti / Stok Ekle") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initialProduct == null && products.isNotEmpty()) {
                    Text(
                        text = "Ürün seçip bilgilerini girin; sıradaki ürüne geçip hepsini tek seferde kaydedebilirsiniz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        products.forEach { p ->
                            val isReady = drafts[p.id]?.let { draftToPendingInput(p, it) != null } == true
                            FilterChip(
                                selected = selectedProduct?.id == p.id,
                                onClick = { selectedProduct = p },
                                leadingIcon = if (isReady) {
                                    {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = "Hazır",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                label = { Text("${p.name} (${p.baseUnit})", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("batch_product_chip_${p.id}")
                            )
                        }
                    }
                } else if (prod != null) {
                    Text(
                        text = "${prod.name} (${prod.baseUnit})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (prod != null && currentDraft != null) {
                    OutlinedTextField(
                        value = currentDraft.batchNo,
                        onValueChange = { v -> updateDraft(prod) { it.copy(batchNo = v) } },
                        label = { Text("Parti No *") },
                        placeholder = { Text("Örn: 2646436") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_batch_no_input")
                    )

                    OutlinedTextField(
                        value = currentDraft.expiryText,
                        onValueChange = { v -> updateDraft(prod) { it.copy(expiryText = v) } },
                        label = { Text("SKT *") },
                        placeholder = { Text("Örn: 16.03.27") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_batch_skt_input")
                    )

                    if (!prod.baseUnit.equals("koli", true)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = currentDraft.useKoliMode,
                                onClick = { updateDraft(prod) { it.copy(useKoliMode = true) } },
                                label = { Text("Koli ile Gir") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = !currentDraft.useKoliMode,
                                onClick = { updateDraft(prod) { it.copy(useKoliMode = false) } },
                                label = { Text("Doğrudan ${prod.baseUnit}") },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (currentDraft.useKoliMode) {
                            OutlinedTextField(
                                value = currentDraft.koliSizeText,
                                onValueChange = { v -> updateDraft(prod) { it.copy(koliSizeText = v) } },
                                label = { Text("1 Kolide Kaç ${prod.baseUnit} Var? (Marka ayarı)") },
                                placeholder = { Text("Örn: 24 veya 10") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    val unitLabel = if (currentDraft.useKoliMode) "Koli Sayısı" else "Miktar (${prod.baseUnit})"
                    OutlinedTextField(
                        value = currentDraft.amountText,
                        onValueChange = { v -> updateDraft(prod) { it.copy(amountText = v) } },
                        label = { Text("$unitLabel *") },
                        placeholder = { Text(if (currentDraft.useKoliMode) "Örn: 50" else "Örn: 200") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        supportingText = {
                            if (computedMilli != null && computedMilli > 0L) {
                                val koliSizeMilli = UnitEngine.parseToMilli(currentDraft.koliSizeText) ?: 0L
                                val customSize = if (currentDraft.useKoliMode) koliSizeMilli else 0L
                                Text(
                                    text = "Toplam Stok: ${UnitEngine.formatDetailedStock(computedMilli, prod, customSize)}",
                                    style = TabularNumberStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_batch_qty_input")
                    )

                    OutlinedTextField(
                        value = currentDraft.notes,
                        onValueChange = { v -> updateDraft(prod) { it.copy(notes = v) } },
                        label = { Text("Not / Marka (İsteğe bağlı)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = readyEntries.isNotEmpty(),
                onClick = { onSaveBatchList(readyEntries) },
                modifier = Modifier.testTag("confirm_add_batch_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    if (readyEntries.size > 1) "Hepsini Kaydet (${readyEntries.size} Ürün)"
                    else "Kaydet"
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}
