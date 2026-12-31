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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.example.model.HotelConstants
import com.example.model.InventoryItem
import com.example.model.PurchaseRequest
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PrStatusBadge
import com.example.ui.components.SimpleDropdownField
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusNeutral
import com.example.ui.theme.StatusNeutralBg
import com.example.util.formatQty
import com.example.util.formatRupiah
import com.example.util.todayIsoDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseRequestScreen(
    profile: UserProfile,
    purchaseRequests: List<PurchaseRequest>,
    inventoryItems: List<InventoryItem>,
    onCreatePr: (
        itemId: String?,
        itemCode: String,
        itemName: String,
        department: String,
        subCategory: String,
        unit: String,
        orderQty: Double,
        estimatedUnitPrice: Double,
        urgency: String,
        estimatedArrival: String,
        notes: String?,
        onDone: () -> Unit
    ) -> Unit,
    onUpdateStatus: (prId: String, newStatus: String) -> Unit
) {
    val canManage = profile.userRole == UserRole.KEPALA_GUDANG
    var statusFilter by remember { mutableStateOf("SEMUA") }
    var showCreateSheet by remember { mutableStateOf(false) }

    val filtered = remember(purchaseRequests, statusFilter) {
        if (statusFilter == "SEMUA") purchaseRequests
        else purchaseRequests.filter { it.status == statusFilter }
    }

    Scaffold(
        floatingActionButton = {
            if (canManage) {
                FloatingActionButton(
                    onClick = { showCreateSheet = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_pr_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Buat Purchase Request")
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
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val statuses = listOf("SEMUA") + HotelConstants.PR_STATUSES
                items(statuses) { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text(if (st == "SEMUA") "Semua (${purchaseRequests.size})" else st) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                EmptyStateCard(
                    title = "Belum Ada Purchase Request",
                    message = "Pengajuan penambahan stok ke Purchasing dapat dibuat manual (+) atau satu klik dari permintaan barang yang kurang.",
                    modifier = Modifier.padding(top = 12.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 92.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.id }) { pr ->
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(pr.prNumber, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono), color = MaterialTheme.colorScheme.primary)
                                            if (pr.urgency == "Urgent") {
                                                StatusPill("Urgent", StatusDanger, StatusDangerBg)
                                            } else {
                                                StatusPill("Reguler", StatusNeutral, StatusNeutralBg)
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(pr.itemName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${pr.department} • Estimasi tiba: ${pr.estimatedArrival}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    PrStatusBadge(pr.status)
                                }
                                Spacer(Modifier.height(8.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column {
                                        Text("Qty Order", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("${formatQty(pr.orderQty)} ${pr.unit}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Estimasi Nilai", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(formatRupiah(pr.estimatedTotal), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                if (canManage && pr.status != "Sudah Diterima") {
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                        if (pr.status == "Diajukan") {
                                            TextButton(onClick = { onUpdateStatus(pr.id, "PO Terbit") }) {
                                                Text("Tandai PO Terbit")
                                            }
                                        }
                                        TextButton(onClick = { onUpdateStatus(pr.id, "Sudah Diterima") }) {
                                            Text("Tandai Diterima")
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

    if (showCreateSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var selectedItem by remember { mutableStateOf(inventoryItems.firstOrNull()) }
        var orderQty by remember { mutableStateOf("10") }
        var urgency by remember { mutableStateOf("Reguler") }
        var eta by remember { mutableStateOf(todayIsoDate()) }
        var notes by remember { mutableStateOf("") }
        val labels = remember(inventoryItems) { inventoryItems.map { "${it.code} — ${it.name}" } }

        ModalBottomSheet(onDismissRequest = { showCreateSheet = false }, sheetState = sheetState) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text("Ajukan Purchase Request", style = MaterialTheme.typography.headlineSmall)
                SimpleDropdownField(
                    label = "Pilih Barang *",
                    selectedValue = selectedItem?.let { "${it.code} — ${it.name}" }.orEmpty(),
                    options = labels,
                    onSelected = { label ->
                        selectedItem = inventoryItems.firstOrNull { "${it.code} — ${it.name}" == label }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = orderQty,
                        onValueChange = { orderQty = it },
                        label = { Text("Qty Order (${selectedItem?.unit ?: "unit"})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(1f)
                    )
                    SimpleDropdownField(
                        label = "Urgensi",
                        selectedValue = urgency,
                        options = HotelConstants.PR_URGENCIES,
                        onSelected = { urgency = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = eta,
                    onValueChange = { eta = it },
                    label = { Text("Estimasi Barang Tiba (YYYY-MM-DD)") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan untuk Purchasing (opsional)") },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { showCreateSheet = false }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Batal") }
                    Button(
                        enabled = selectedItem != null && (orderQty.replace(",", ".").toDoubleOrNull() ?: 0.0) > 0.0,
                        onClick = {
                            val item = selectedItem ?: return@Button
                            onCreatePr(
                                item.id,
                                item.code,
                                item.name,
                                item.department,
                                item.subCategory,
                                item.unit,
                                orderQty.replace(",", ".").toDoubleOrNull() ?: 1.0,
                                item.unitPrice,
                                urgency,
                                eta,
                                notes.takeIf { it.isNotBlank() }
                            ) { showCreateSheet = false }
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Ajukan PR") }
                }
            }
        }
    }
}
