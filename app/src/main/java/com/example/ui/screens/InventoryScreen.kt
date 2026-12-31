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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.HotelSeedData
import com.example.model.Category
import com.example.model.HotelConstants
import com.example.model.InventoryItem
import com.example.model.StockHealth
import com.example.ui.components.AppSearchBarWithScan
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.CascadingCategoryFilter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SimpleDropdownField
import com.example.ui.components.StatusPill
import com.example.ui.components.StockHealthBadge
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.util.daysUntilDate
import com.example.util.formatQty
import com.example.util.formatRupiah

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(
    items: List<InventoryItem>,
    categories: List<Category>,
    canEditMaster: Boolean,
    initialLowFilter: Boolean = false,
    onSaveItem: (
        existingId: String?,
        code: String,
        name: String,
        department: String,
        subCategory: String,
        unit: String,
        minStock: Double,
        currentStock: Double,
        unitPrice: Double,
        nearestExpiry: String?,
        notes: String?,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteItem: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedDept by remember { mutableStateOf("") }
    var selectedSub by remember { mutableStateOf("") }
    var healthFilter by remember(initialLowFilter) {
        mutableStateOf(if (initialLowFilter) "LOW_ONLY" else "ALL")
    }
    var showScannerForSearch by remember { mutableStateOf(false) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<InventoryItem?>(null) }
    var pendingDelete by remember { mutableStateOf<InventoryItem?>(null) }

    val filtered = remember(items, searchQuery, selectedDept, selectedSub, healthFilter) {
        items.filter { item ->
            val q = searchQuery.trim().lowercase()
            val matchQ = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.code.lowercase().contains(q) ||
                item.subCategory.lowercase().contains(q)
            val matchDept = selectedDept.isBlank() || item.department == selectedDept
            val matchSub = selectedSub.isBlank() || item.subCategory == selectedSub
            val matchHealth = when (healthFilter) {
                "SAFE" -> item.stockHealth == StockHealth.SAFE
                "LOW" -> item.stockHealth == StockHealth.LOW
                "EMPTY" -> item.stockHealth == StockHealth.EMPTY
                "LOW_ONLY" -> item.stockHealth != StockHealth.SAFE
                else -> true
            }
            matchQ && matchDept && matchSub && matchHealth
        }
    }

    Scaffold(
        floatingActionButton = {
            if (canEditMaster) {
                FloatingActionButton(
                    onClick = {
                        editingItem = null
                        showEditorSheet = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_item_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Tambah Barang Baru")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(10.dp))
            AppSearchBarWithScan(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Cari nama barang atau kode barcode...",
                onScanClick = { showScannerForSearch = true }
            )
            Spacer(Modifier.height(10.dp))
            CascadingCategoryFilter(
                categories = categories,
                selectedDepartment = selectedDept,
                selectedSubCategory = selectedSub,
                onDepartmentChange = { selectedDept = it },
                onSubCategoryChange = { selectedSub = it },
                includeAll = true
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val chips = listOf(
                    "ALL" to "Semua (${items.size})",
                    "SAFE" to "Aman",
                    "LOW_ONLY" to "Menipis/Kosong",
                    "LOW" to "Menipis",
                    "EMPTY" to "Kosong"
                )
                items(chips) { (key, label) ->
                    FilterChip(
                        selected = healthFilter == key,
                        onClick = { healthFilter = key },
                        label = { Text(label) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                EmptyStateCard(
                    title = "Barang Tidak Ditemukan",
                    message = if (items.isEmpty()) {
                        "Belum ada master barang. Tambahkan barang baru atau isi data contoh dari menu Pengaturan."
                    } else {
                        "Coba ubah filter departemen, sub-kategori, atau kata kunci pencarian."
                    },
                    modifier = Modifier.padding(top = 12.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 92.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.id }) { item ->
                        InventoryItemCard(
                            item = item,
                            canEdit = canEditMaster,
                            onEdit = {
                                editingItem = item
                                showEditorSheet = true
                            },
                            onDelete = { pendingDelete = item }
                        )
                    }
                }
            }
        }
    }

    if (showScannerForSearch) {
        BarcodeScannerDialog(
            onBarcodeScanned = { code ->
                searchQuery = code
                showScannerForSearch = false
            },
            onDismiss = { showScannerForSearch = false }
        )
    }

    if (showEditorSheet) {
        ItemEditorBottomSheet(
            existing = editingItem,
            categories = categories,
            onDismiss = { showEditorSheet = false },
            onSave = { code, name, dept, sub, unit, minS, curS, price, expiry, notes ->
                onSaveItem(
                    editingItem?.id, code, name, dept, sub, unit, minS, curS, price, expiry, notes
                ) { showEditorSheet = false }
            }
        )
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Hapus Barang?") },
            text = { Text("Yakin ingin menghapus \"${item.name}\" (${item.code}) dari Master Stok?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteItem(item.id)
                        pendingDelete = null
                    }
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun InventoryItemCard(
    item: InventoryItem,
    canEdit: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val expDays = daysUntilDate(item.nearestExpiry)
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .let { if (canEdit) it.clickable(onClick = onEdit) else it }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.code,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.department} → ${item.subCategory}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                StockHealthBadge(item.stockHealth)
            }

            if (expDays != null && expDays <= 30) {
                Spacer(Modifier.height(8.dp))
                val label = if (expDays < 0) "Kedaluwarsa (${item.nearestExpiry})" else "Exp ${item.nearestExpiry} (${expDays} hr)"
                StatusPill(
                    label = label,
                    fgColor = if (expDays < 0) StatusDanger else StatusWarning,
                    bgColor = if (expDays < 0) StatusDangerBg else StatusWarningBg
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text("Stok / Min", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "${formatQty(item.currentStock)} / ${formatQty(item.minStock)} ${item.unit}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Harga Satuan", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = formatRupiah(item.unitPrice),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Total Nilai", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = formatRupiah(item.totalValue),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (canEdit) {
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit barang", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus barang",
                            tint = StatusDanger,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ItemEditorBottomSheet(
    existing: InventoryItem?,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Double, Double, Double, String?, String?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val effectiveCategories = remember(categories) {
        if (categories.isNotEmpty()) {
            categories
        } else {
            HotelSeedData.defaultCategories.mapIndexed { idx, seed ->
                Category(
                    id = "default_$idx",
                    department = seed.department,
                    subCategory = seed.subCategory,
                    description = seed.description,
                    sortOrder = seed.sortOrder
                )
            }
        }
    }
    var code by remember(existing?.id) { mutableStateOf(existing?.code.orEmpty()) }
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    val defaultDept = effectiveCategories.firstOrNull()?.department ?: "Kitchen"
    var dept by remember(existing?.id) { mutableStateOf(existing?.department?.ifBlank { defaultDept } ?: defaultDept) }
    val defaultSub = effectiveCategories.firstOrNull { it.department == dept }?.subCategory ?: "Dry Goods & Groceries"
    var subCat by remember(existing?.id) { mutableStateOf(existing?.subCategory?.ifBlank { defaultSub } ?: defaultSub) }
    var unit by remember(existing?.id) { mutableStateOf(existing?.unit ?: "Pcs") }
    var minStock by remember(existing?.id) { mutableStateOf(existing?.minStock?.let { formatQty(it) } ?: "5") }
    var curStock by remember(existing?.id) { mutableStateOf(existing?.currentStock?.let { formatQty(it) } ?: "0") }
    var unitPrice by remember(existing?.id) { mutableStateOf(existing?.unitPrice?.toLong()?.toString() ?: "0") }
    var expiry by remember(existing?.id) { mutableStateOf(existing?.nearestExpiry.orEmpty()) }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }
    var showScanner by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = if (existing == null) "Tambah Barang Baru" else "Edit Data Barang",
                style = MaterialTheme.typography.headlineSmall
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Kode / Barcode *") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showScanner = true }) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Scan barcode")
                }
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama Barang *") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            CascadingCategoryFilter(
                categories = effectiveCategories,
                selectedDepartment = dept,
                selectedSubCategory = subCat,
                onDepartmentChange = { dept = it },
                onSubCategoryChange = { subCat = it },
                includeAll = false
            )
            SimpleDropdownField(
                label = "Satuan",
                selectedValue = unit,
                options = HotelConstants.UNITS,
                onSelected = { unit = it },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = minStock,
                    onValueChange = { minStock = it },
                    label = { Text("Stok Min") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = curStock,
                    onValueChange = { curStock = it },
                    label = { Text("Stok Saat Ini") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = unitPrice,
                onValueChange = { unitPrice = it },
                label = { Text("Harga Satuan (Rp)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = expiry,
                onValueChange = { expiry = it },
                label = { Text("Tgl Kedaluwarsa (YYYY-MM-DD, opsional)") },
                placeholder = { Text("2027-06-30") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan (opsional)") },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Batal") }
                Button(
                    enabled = code.isNotBlank() && name.isNotBlank() && dept.isNotBlank() && subCat.isNotBlank(),
                    onClick = {
                        onSave(
                            code,
                            name,
                            dept,
                            subCat,
                            unit,
                            minStock.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            curStock.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            unitPrice.replace(",", "").replace(".", "").toDoubleOrNull() ?: 0.0,
                            expiry.takeIf { it.isNotBlank() },
                            notes.takeIf { it.isNotBlank() }
                        )
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Simpan") }
            }
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(
            onBarcodeScanned = { scanned ->
                code = scanned
                showScanner = false
            },
            onDismiss = { showScanner = false }
        )
    }
}
