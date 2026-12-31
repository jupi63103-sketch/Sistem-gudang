package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.example.model.GoodsReceiving
import com.example.model.InventoryItem
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SimpleDropdownField
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusSafeBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.util.daysUntilDate
import com.example.util.formatQty
import com.example.util.formatRupiah
import com.example.util.todayIsoDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceivingScreen(
    profile: UserProfile,
    receivings: List<GoodsReceiving>,
    inventoryItems: List<InventoryItem>,
    onRecordReceiving: (
        receiveDate: String,
        supplierName: String,
        deliveryNoteNo: String,
        item: InventoryItem,
        qtyIn: Double,
        purchaseUnitPrice: Double,
        canEditPrice: Boolean,
        expiryDate: String?,
        notes: String?,
        onDone: () -> Unit
    ) -> Unit
) {
    val role = profile.userRole
    val canRecord = role == UserRole.KEPALA_GUDANG || role == UserRole.STAF_GUDANG
    val canEditPrice = role == UserRole.KEPALA_GUDANG

    var showForm by remember { mutableStateOf(false) }

    val expiringItems = remember(inventoryItems) {
        inventoryItems.filter { item ->
            val days = daysUntilDate(item.nearestExpiry)
            days != null && days <= 30
        }.sortedBy { daysUntilDate(it.nearestExpiry) ?: Long.MAX_VALUE }
    }

    Scaffold(
        floatingActionButton = {
            if (canRecord) {
                FloatingActionButton(
                    onClick = { showForm = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_receiving_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Catat Barang Masuk")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (expiringItems.isNotEmpty()) {
                item {
                    Surface(
                        color = StatusWarningBg,
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(20.dp))
                                Text(
                                    text = "Peringatan Tanggal Kedaluwarsa (${expiringItems.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = StatusWarning
                                )
                            }
                            expiringItems.take(5).forEach { item ->
                                val d = daysUntilDate(item.nearestExpiry) ?: 0L
                                val txt = if (d < 0) "LEWAT ${-d} hari" else "$d hari lagi"
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(item.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text("${item.nearestExpiry} ($txt)", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (d < 0) StatusDanger else StatusWarning)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Riwayat Barang Masuk (${receivings.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (receivings.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Belum Ada Barang Masuk",
                        message = if (canRecord) {
                            "Catat kedatangan barang dari supplier dengan menekan tombol +."
                        } else {
                            "Belum ada transaksi penerimaan barang dari supplier."
                        }
                    )
                }
            } else {
                items(receivings, key = { it.id }) { rec ->
                    val expDays = daysUntilDate(rec.expiryDate)
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "SJ: ${rec.deliveryNoteNo}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(rec.itemName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${rec.supplierName} • ${rec.receiveDate}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                StatusPill("+${formatQty(rec.qtyIn)} ${rec.unit}", StatusSafe, StatusSafeBg)
                            }
                            if (!rec.expiryDate.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                val fg = if (expDays != null && expDays <= 30) {
                                    if (expDays < 0) StatusDanger else StatusWarning
                                } else MaterialTheme.colorScheme.onSurfaceVariant
                                val bg = if (expDays != null && expDays <= 30) {
                                    if (expDays < 0) StatusDangerBg else StatusWarningBg
                                } else MaterialTheme.colorScheme.surfaceVariant
                                StatusPill("Exp: ${rec.expiryDate}", fg, bg)
                            }
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Oleh: ${rec.receivedByName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatRupiah(rec.totalValue),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        ReceivingFormSheet(
            inventoryItems = inventoryItems,
            canEditPrice = canEditPrice,
            onDismiss = { showForm = false },
            onSave = { date, supplier, sjNo, item, qty, price, exp, notes ->
                onRecordReceiving(date, supplier, sjNo, item, qty, price, canEditPrice, exp, notes) {
                    showForm = false
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReceivingFormSheet(
    inventoryItems: List<InventoryItem>,
    canEditPrice: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, InventoryItem, Double, Double, String?, String?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var receiveDate by remember { mutableStateOf(todayIsoDate()) }
    var supplier by remember { mutableStateOf("") }
    var sjNo by remember { mutableStateOf("") }
    var selectedItem by remember { mutableStateOf(inventoryItems.firstOrNull()) }
    var qtyIn by remember { mutableStateOf("1") }
    var price by remember { mutableStateOf(selectedItem?.unitPrice?.toLong()?.toString() ?: "0") }
    var expiry by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }

    val itemLabels = remember(inventoryItems) { inventoryItems.map { "${it.code} — ${it.name}" } }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text("Catat Barang Masuk", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = receiveDate,
                onValueChange = { receiveDate = it },
                label = { Text("Tanggal Terima (YYYY-MM-DD)") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = supplier,
                onValueChange = { supplier = it },
                label = { Text("Nama Supplier *") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = sjNo,
                onValueChange = { sjNo = it },
                label = { Text("No. Surat Jalan *") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SimpleDropdownField(
                    label = "Pilih Barang *",
                    selectedValue = selectedItem?.let { "${it.code} — ${it.name}" }.orEmpty(),
                    options = itemLabels,
                    onSelected = { label ->
                        val found = inventoryItems.firstOrNull { "${it.code} — ${it.name}" == label }
                        selectedItem = found
                        price = found?.unitPrice?.toLong()?.toString() ?: "0"
                    },
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showScanner = true }) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Scan barcode barang")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = qtyIn,
                    onValueChange = { qtyIn = it },
                    label = { Text("Qty Masuk (${selectedItem?.unit ?: "unit"})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = price,
                    onValueChange = { if (canEditPrice) price = it },
                    readOnly = !canEditPrice,
                    enabled = canEditPrice,
                    label = { Text(if (canEditPrice) "Harga Beli (Rp)" else "Harga Master (Terkunci)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = expiry,
                onValueChange = { expiry = it },
                label = { Text("Tgl Kedaluwarsa (YYYY-MM-DD, opsional)") },
                placeholder = { Text("2027-08-30") },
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
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) { Text("Batal") }
                Button(
                    enabled = selectedItem != null && supplier.isNotBlank() && sjNo.isNotBlank() &&
                        (qtyIn.replace(",", ".").toDoubleOrNull() ?: 0.0) > 0.0,
                    onClick = {
                        val item = selectedItem ?: return@Button
                        onSave(
                            receiveDate,
                            supplier,
                            sjNo,
                            item,
                            qtyIn.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            price.replace(",", "").replace(".", "").toDoubleOrNull() ?: item.unitPrice,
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
                val matched = inventoryItems.firstOrNull { it.code.equals(scanned, ignoreCase = true) }
                if (matched != null) {
                    selectedItem = matched
                    price = matched.unitPrice.toLong().toString()
                }
                showScanner = false
            },
            onDismiss = { showScanner = false }
        )
    }
}
