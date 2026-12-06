package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ProductEntity
import com.example.domain.UnitEngine
import com.example.ui.components.StatusPill
import com.example.ui.viewmodel.InventoryViewModel

@Composable
fun ProductsScreen(viewModel: InventoryViewModel) {
    val products by viewModel.products.collectAsStateWithLifecycle()
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var deletingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var isCreating by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    isCreating = true
                    editingProduct = ProductEntity(
                        name = "",
                        baseUnit = "paket",
                        containerName = "Koli",
                        unitsPerContainerMilli = 0L,
                        subUnitName = "",
                        unitsPerSubUnitMilli = 0L,
                        containersPerPallet = 0,
                        displayOrder = (products.maxOfOrNull { it.displayOrder } ?: 0) + 1
                    )
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Yeni Ürün") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_add_product")
            )
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            item {
                Text(
                    text = "Ürünler ve Birim Ayarları",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Her ürünün hesap birimini (paket, kg, koli) ve koli içi miktarını düzenleyebilir veya ürün silebilirsiniz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
            }

            items(
                items = products,
                key = { it.id },
                contentType = { "product_card" }
            ) { product ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            isCreating = false
                            editingProduct = product
                        }
                        .testTag("product_card_${product.id}"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = product.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                StatusPill(
                                    text = product.baseUnit.uppercase(),
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                if (!product.isActive) {
                                    StatusPill(
                                        text = "PASİF",
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = UnitEngine.formatPalletHierarchy(product),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row {
                            IconButton(
                                onClick = {
                                    isCreating = false
                                    editingProduct = product
                                },
                                modifier = Modifier.testTag("edit_product_${product.id}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Ürünü düzenle")
                            }
                            IconButton(
                                onClick = { deletingProduct = product },
                                modifier = Modifier.testTag("delete_product_${product.id}")
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Ürünü sil",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingProduct?.let { prod ->
        ProductEditorDialog(
            product = prod,
            isNew = isCreating,
            onDismiss = { editingProduct = null },
            onSave = { updated ->
                viewModel.saveProduct(updated)
                editingProduct = null
            }
        )
    }

    deletingProduct?.let { prod ->
        AlertDialog(
            onDismissRequest = { deletingProduct = null },
            title = { Text("${prod.name} Silinsin mi?") },
            text = {
                Text("Bu ürünün geçmiş sevkiyatı yoksa kalıcı olarak silinir; geçmiş fişlerde kullanıldıysa günlük listeden gizlenir (pasife alınır).")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteProduct(prod)
                        deletingProduct = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_product_btn")
                ) { Text("Sil") }
            },
            dismissButton = {
                TextButton(onClick = { deletingProduct = null }) { Text("Vazgeç") }
            }
        )
    }
}

@Composable
private fun ProductEditorDialog(
    product: ProductEntity,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (ProductEntity) -> Unit
) {
    var name by remember { mutableStateOf(product.name) }
    var baseUnit by remember { mutableStateOf(product.baseUnit) }
    var containerName by remember { mutableStateOf(product.containerName.ifBlank { "Koli" }) }
    var unitsPerContainerText by remember {
        mutableStateOf(if (product.unitsPerContainerMilli > 0L) UnitEngine.formatNumber(product.unitsPerContainerMilli) else "")
    }
    var subUnitName by remember { mutableStateOf(product.subUnitName) }
    var unitsPerSubUnitText by remember {
        mutableStateOf(if (product.unitsPerSubUnitMilli > 0L) UnitEngine.formatNumber(product.unitsPerSubUnitMilli) else "")
    }
    var containersPerPalletText by remember {
        mutableStateOf(if (product.containersPerPallet > 0) product.containersPerPallet.toString() else "")
    }
    var isActive by remember { mutableStateOf(product.isActive) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Yeni Ürün Ekle" else "${product.name} — Düzenle") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Ürün / Hammadde Adı *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Hesaplama Birimi", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("paket", "kg", "koli", "adet").forEach { u ->
                        FilterChip(
                            selected = baseUnit == u,
                            onClick = { baseUnit = u },
                            label = { Text(u) }
                        )
                    }
                }

                if (!baseUnit.equals("koli", ignoreCase = true)) {
                    OutlinedTextField(
                        value = unitsPerContainerText,
                        onValueChange = { unitsPerContainerText = it },
                        label = { Text("1 Kolide Kaç $baseUnit Var?") },
                        placeholder = { Text("Örn: 24 veya 10") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = subUnitName,
                        onValueChange = { subUnitName = it },
                        label = { Text("Alt Parça Adı (İsteğe bağlı)") },
                        placeholder = { Text("Örn: Baton, Paket") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (subUnitName.isNotBlank()) {
                        OutlinedTextField(
                            value = unitsPerSubUnitText,
                            onValueChange = { unitsPerSubUnitText = it },
                            label = { Text("1 $subUnitName = Kaç $baseUnit?") },
                            placeholder = { Text("Örn: 2 veya 1") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                OutlinedTextField(
                    value = containersPerPalletText,
                    onValueChange = { containersPerPalletText = it },
                    label = { Text("1 Palet = Kaç Koli? (İsteğe bağlı)") },
                    placeholder = { Text("Örn: 50") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Günlük fişte aktif göster", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val isKoliBase = baseUnit.equals("koli", ignoreCase = true)
                    val containerMilli = if (isKoliBase) 0L else (UnitEngine.parseToMilli(unitsPerContainerText) ?: 0L)
                    val subMilli = if (isKoliBase || subUnitName.isBlank()) 0L else (UnitEngine.parseToMilli(unitsPerSubUnitText) ?: 0L)
                    val palletCount = containersPerPalletText.trim().toIntOrNull() ?: 0
                    onSave(
                        product.copy(
                            name = name.trim().uppercase(),
                            baseUnit = baseUnit,
                            containerName = if (isKoliBase) "" else containerName.trim().ifBlank { "Koli" },
                            unitsPerContainerMilli = containerMilli,
                            subUnitName = if (isKoliBase) "" else subUnitName.trim(),
                            unitsPerSubUnitMilli = subMilli,
                            containersPerPallet = palletCount,
                            isActive = isActive
                        )
                    )
                }
            ) { Text("Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}
