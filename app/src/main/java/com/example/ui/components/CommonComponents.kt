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
import com.example.domain.DateUtils
import com.example.domain.UnitEngine
import com.example.ui.theme.TabularNumberStyle

data class UnitOption(
    val label: String,
    val sizeMilli: Long
)

fun buildUnitOptions(product: ProductEntity, containerMilliOverride: Long = 0L): List<UnitOption> {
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
    containerMilliOverride: Long = 0L,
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
        containerMilliOverride
    ) {
        buildUnitOptions(product, containerMilliOverride)
    }
    var selectedUnitIndex by remember { mutableStateOf(0) }
    var textValue by remember(product.id) {
        mutableStateOf(if (initialMilli > 0L) UnitEngine.formatNumber(initialMilli) else "")
    }

    LaunchedEffect(initialMilli) {
        if (initialMilli > 0L) {
            selectedUnitIndex = 0
            textValue = UnitEngine.formatNumber(initialMilli)
            onMilliChanged(initialMilli)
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
                    Text(
                        text = "Toplam: ${UnitEngine.formatDetailedStock(computedMilli, product, containerMilliOverride)}",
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

/**
 * Sade, kafa karistirmayan Parti / Stok Ekleme dialogu.
 * Koli icindeki adet markaya gore degisiyorsa (orn. Jambon 24 veya 10 paket) aninda duzenlenebilir.
 */
@Composable
fun AddBatchDialog(
    products: List<ProductEntity>,
    initialProduct: ProductEntity?,
    onDismiss: () -> Unit,
    onSave: (
        productId: Long,
        batchNo: String,
        expiryRaw: String,
        qtyMilli: Long,
        notes: String,
        customContainerMilli: Long
    ) -> Unit
) {
    var selectedProduct by remember { mutableStateOf(initialProduct ?: products.firstOrNull()) }
    var batchNo by remember { mutableStateOf("") }
    var expiryText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    // Koli giris modu (true = Koli sayisi × 1 Koli ici, false = dogrudan temel birim)
    var useKoliMode by remember(selectedProduct?.id) {
        val p = selectedProduct
        mutableStateOf(p != null && !p.baseUnit.equals("koli", true) && p.unitsPerContainerMilli > 0L)
    }
    var koliSizeText by remember(selectedProduct?.id) {
        val p = selectedProduct
        mutableStateOf(
            if (p != null && p.unitsPerContainerMilli > 0L) UnitEngine.formatNumber(p.unitsPerContainerMilli) else ""
        )
    }
    var amountText by remember(selectedProduct?.id) { mutableStateOf("") }

    val prod = selectedProduct
    val koliSizeMilli = UnitEngine.parseToMilli(koliSizeText) ?: 0L
    val computedMilli = remember(prod, useKoliMode, koliSizeMilli, amountText) {
        if (prod == null || amountText.isBlank()) null
        else if (useKoliMode && koliSizeMilli > 0L) {
            UnitEngine.convertUnitCountToMilli(amountText, koliSizeMilli)
        } else {
            UnitEngine.parseToMilli(amountText)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Inventory2, contentDescription = null) },
        title = { Text("Kolay Parti / Stok Ekle") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initialProduct == null && products.isNotEmpty()) {
                    Text("Ürün", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        products.forEach { p ->
                            FilterChip(
                                selected = selectedProduct?.id == p.id,
                                onClick = { selectedProduct = p },
                                label = { Text("${p.name} (${p.baseUnit})", style = MaterialTheme.typography.labelSmall) }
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

                OutlinedTextField(
                    value = batchNo,
                    onValueChange = { batchNo = it },
                    label = { Text("Parti No *") },
                    placeholder = { Text("Örn: 2646436") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_batch_no_input")
                )

                OutlinedTextField(
                    value = expiryText,
                    onValueChange = { expiryText = it },
                    label = { Text("SKT *") },
                    placeholder = { Text("Örn: 16.03.27") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_batch_skt_input")
                )

                if (prod != null && !prod.baseUnit.equals("koli", true)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = useKoliMode,
                            onClick = { useKoliMode = true },
                            label = { Text("Koli ile Gir") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = !useKoliMode,
                            onClick = { useKoliMode = false },
                            label = { Text("Doğrudan ${prod.baseUnit}") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (useKoliMode) {
                        OutlinedTextField(
                            value = koliSizeText,
                            onValueChange = { koliSizeText = it },
                            label = { Text("1 Kolide Kaç ${prod.baseUnit} Var? (Marka ayarı)") },
                            placeholder = { Text("Örn: 24 veya 10") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (prod != null) {
                    val unitLabel = if (useKoliMode) "Koli Sayısı" else "Miktar (${prod.baseUnit})"
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("$unitLabel *") },
                        placeholder = { Text(if (useKoliMode) "Örn: 50" else "Örn: 200") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        supportingText = {
                            if (computedMilli != null && computedMilli > 0L) {
                                val customSize = if (useKoliMode) koliSizeMilli else 0L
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
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Not / Marka (İsteğe bağlı)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val valid = prod != null &&
                batchNo.isNotBlank() &&
                expiryText.isNotBlank() &&
                (computedMilli ?: 0L) > 0L &&
                (!useKoliMode || koliSizeMilli > 0L)
            Button(
                enabled = valid,
                onClick = {
                    val p = prod ?: return@Button
                    val q = computedMilli ?: return@Button
                    val customOverride = if (useKoliMode && koliSizeMilli != p.unitsPerContainerMilli) {
                        koliSizeMilli
                    } else 0L
                    onSave(p.id, batchNo, expiryText, q, notes, customOverride)
                },
                modifier = Modifier.testTag("confirm_add_batch_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}
