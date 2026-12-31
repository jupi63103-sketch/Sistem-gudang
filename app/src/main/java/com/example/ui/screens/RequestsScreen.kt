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
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShoppingCart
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
import androidx.compose.runtime.mutableStateMapOf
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
import com.example.model.Category
import com.example.model.HotelConstants
import com.example.model.InventoryItem
import com.example.model.StockRequest
import com.example.model.StockRequestItem
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.CascadingCategoryFilter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RequestStatusBadge
import com.example.ui.components.SimpleDropdownField
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusSafeBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.util.formatDateDisplay
import com.example.util.formatQty
import com.example.util.formatRupiah
import com.example.util.todayIsoDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestsScreen(
    profile: UserProfile,
    requests: List<StockRequest>,
    inventoryItems: List<InventoryItem>,
    categories: List<Category>,
    onCreateRequest: (
        flowType: String,
        targetBranch: String?,
        department: String,
        deliveryMethod: String,
        requesterNote: String?,
        items: List<StockRequestItem>,
        onDone: () -> Unit
    ) -> Unit,
    onProcessApproval: (
        request: StockRequest,
        newStatus: String,
        deliveryMethod: String,
        scheduleDateTime: String?,
        headNote: String?,
        updatedItems: List<StockRequestItem>,
        onDone: () -> Unit
    ) -> Unit,
    onQuickCreatePr: (
        itemId: String,
        itemCode: String,
        itemName: String,
        department: String,
        subCategory: String,
        unit: String,
        shortageQty: Double,
        unitPrice: Double,
        sourceRequestId: String
    ) -> Unit
) {
    val role = profile.userRole
    val canCreate = role == UserRole.KEPALA_GUDANG || role == UserRole.STAF_DEPARTEMEN
    val canApprove = role == UserRole.KEPALA_GUDANG

    var statusFilter by remember { mutableStateOf("SEMUA") }
    var showCreateSheet by remember { mutableStateOf(false) }
    var reviewingRequest by remember { mutableStateOf<StockRequest?>(null) }

    val filtered = remember(requests, statusFilter) {
        if (statusFilter == "SEMUA") requests
        else requests.filter { it.status == statusFilter }
    }

    Scaffold(
        floatingActionButton = {
            if (canCreate) {
                FloatingActionButton(
                    onClick = { showCreateSheet = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("new_request_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Buat Permintaan Barang")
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
                val statuses = listOf("SEMUA") + HotelConstants.REQUEST_STATUSES
                items(statuses) { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text(if (st == "SEMUA") "Semua (${requests.size})" else st) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                EmptyStateCard(
                    title = "Belum Ada Permintaan",
                    message = if (canCreate) {
                        "Tekan tombol + untuk mengajukan permintaan barang departemen atau transfer cabang."
                    } else {
                        "Belum ada dokumen permintaan yang sesuai filter."
                    },
                    modifier = Modifier.padding(top = 12.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 92.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.id }) { req ->
                        RequestCard(
                            request = req,
                            onClick = { reviewingRequest = req }
                        )
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        CreateRequestSheet(
            profile = profile,
            inventoryItems = inventoryItems,
            categories = categories,
            onDismiss = { showCreateSheet = false },
            onSubmit = { flow, branch, dept, method, note, lines ->
                onCreateRequest(flow, branch, dept, method, note, lines) {
                    showCreateSheet = false
                }
            }
        )
    }

    reviewingRequest?.let { req ->
        ReviewRequestSheet(
            request = req,
            inventoryItems = inventoryItems,
            canApprove = canApprove,
            onDismiss = { reviewingRequest = null },
            onQuickCreatePr = { line, shortage ->
                onQuickCreatePr(
                    line.itemId,
                    line.itemCode,
                    line.itemName,
                    line.department,
                    line.subCategory,
                    line.unit,
                    shortage,
                    line.unitPrice,
                    req.id
                )
            },
            onSaveApproval = { newStatus, method, schedule, headNote, updatedLines ->
                onProcessApproval(req, newStatus, method, schedule, headNote, updatedLines) {
                    reviewingRequest = null
                }
            }
        )
    }
}

@Composable
private fun RequestCard(
    request: StockRequest,
    onClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.requestNumber,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = request.flowType,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = buildString {
                            append("Pemohon: ${request.requesterName}")
                            if (!request.targetBranch.isNullOrBlank()) {
                                append(" • Tujuan: ${request.targetBranch}")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                RequestStatusBadge(request.status)
            }

            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.LocalShipping, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(request.deliveryMethod, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!request.scheduleDateTime.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = StatusInfo)
                        Text(request.scheduleDateTime, style = MaterialTheme.typography.labelSmall, color = StatusInfo)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${request.items.size} item • ${formatDateDisplay(request.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val shownAmount = if (request.totalApprovedCost > 0.0) request.totalApprovedCost else request.totalEstimatedCost
                Text(
                    text = formatRupiah(shownAmount),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateRequestSheet(
    profile: UserProfile,
    inventoryItems: List<InventoryItem>,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSubmit: (String, String?, String, String, String?, List<StockRequestItem>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var flowType by remember { mutableStateOf(HotelConstants.FLOW_TYPES.first()) }
    var targetBranch by remember { mutableStateOf("") }
    var deliveryMethod by remember { mutableStateOf("Ambil di Gudang") }
    var requesterNote by remember { mutableStateOf("") }
    var filterDept by remember { mutableStateOf("") }
    var filterSub by remember { mutableStateOf("") }

    val selectedMap = remember { mutableStateMapOf<String, Double>() }

    val pickerItems = remember(inventoryItems, filterDept, filterSub) {
        inventoryItems.filter { item ->
            (filterDept.isBlank() || item.department == filterDept) &&
                (filterSub.isBlank() || item.subCategory == filterSub)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text("Buat Permintaan Barang", style = MaterialTheme.typography.headlineSmall)
            SimpleDropdownField(
                label = "Jenis Alur",
                selectedValue = flowType,
                options = HotelConstants.FLOW_TYPES,
                onSelected = {
                    flowType = it
                    if (it == "Transfer Cabang Lain") deliveryMethod = "Kirim ke Cabang"
                },
                modifier = Modifier.fillMaxWidth()
            )
            if (flowType == "Transfer Cabang Lain") {
                OutlinedTextField(
                    value = targetBranch,
                    onValueChange = { targetBranch = it },
                    label = { Text("Tujuan Cabang *") },
                    placeholder = { Text("Contoh: Hotel Cabang Ubud") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            SimpleDropdownField(
                label = "Metode Pengambilan / Kirim",
                selectedValue = deliveryMethod,
                options = HotelConstants.DELIVERY_METHODS,
                onSelected = { deliveryMethod = it },
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider()
            Text("Pilih Barang (${selectedMap.size} dipilih)", style = MaterialTheme.typography.titleSmall)
            CascadingCategoryFilter(
                categories = categories,
                selectedDepartment = filterDept,
                selectedSubCategory = filterSub,
                onDepartmentChange = { filterDept = it },
                onSubCategoryChange = { filterSub = it },
                includeAll = true
            )

            if (pickerItems.isEmpty()) {
                Text("Tidak ada barang pada filter ini.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                pickerItems.take(25).forEach { item ->
                    val currentQty = selectedMap[item.id] ?: 0.0
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (currentQty > 0.0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "Stok: ${formatQty(item.currentStock)} ${item.unit} • ${formatRupiah(item.unitPrice)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.currentStock <= 0.0) StatusDanger else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (currentQty <= 0.0) {
                                TextButton(onClick = { selectedMap[item.id] = 1.0 }) {
                                    Text("+ Pilih")
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = {
                                        val next = currentQty - 1.0
                                        if (next <= 0.0) selectedMap.remove(item.id) else selectedMap[item.id] = next
                                    }) {
                                        Text("-", style = MaterialTheme.typography.titleLarge)
                                    }
                                    Text(formatQty(currentQty), style = MaterialTheme.typography.titleSmall)
                                    IconButton(onClick = { selectedMap[item.id] = currentQty + 1.0 }) {
                                        Text("+", style = MaterialTheme.typography.titleLarge)
                                    }
                                    IconButton(onClick = { selectedMap.remove(item.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = requesterNote,
                onValueChange = { requesterNote = it },
                label = { Text("Catatan Pemohon (opsional)") },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) { Text("Batal") }
                Button(
                    enabled = selectedMap.isNotEmpty() && (flowType != "Transfer Cabang Lain" || targetBranch.isNotBlank()),
                    onClick = {
                        val lines = selectedMap.mapNotNull { (itemId, qty) ->
                            val item = inventoryItems.firstOrNull { it.id == itemId } ?: return@mapNotNull null
                            StockRequestItem(
                                itemId = item.id,
                                itemCode = item.code,
                                itemName = item.name,
                                department = item.department,
                                subCategory = item.subCategory,
                                unit = item.unit,
                                unitPrice = item.unitPrice,
                                requestedQty = qty,
                                approvedQty = qty.coerceAtMost(item.currentStock.coerceAtLeast(0.0)),
                                stockAtRequest = item.currentStock
                            )
                        }
                        val dept = profile.department ?: when (flowType) {
                            "Permintaan Kitchen" -> "Kitchen"
                            "Permintaan Bar" -> "Bar"
                            "Amenities Harian Housekeeping" -> "Housekeeping"
                            else -> "Cabang Lain"
                        }
                        onSubmit(
                            flowType,
                            targetBranch.takeIf { flowType == "Transfer Cabang Lain" && it.isNotBlank() },
                            dept,
                            deliveryMethod,
                            requesterNote.takeIf { it.isNotBlank() },
                            lines
                        )
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Ajukan") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewRequestSheet(
    request: StockRequest,
    inventoryItems: List<InventoryItem>,
    canApprove: Boolean,
    onDismiss: () -> Unit,
    onQuickCreatePr: (StockRequestItem, Double) -> Unit,
    onSaveApproval: (String, String, String?, String?, List<StockRequestItem>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isFinal = request.status == "Selesai" || request.status == "Ditolak"

    var status by remember { mutableStateOf(request.status) }
    var method by remember { mutableStateOf(request.deliveryMethod) }
    var schedule by remember { mutableStateOf(request.scheduleDateTime ?: "${todayIsoDate()} 10:00") }
    var headNote by remember { mutableStateOf(request.headNote.orEmpty()) }
    val approvedQtyMap = remember(request.id) {
        mutableStateMapOf<String, String>().apply {
            request.items.forEach { line ->
                val defaultApproved = if (line.approvedQty > 0.0 || request.status != "Menunggu Approval") {
                    line.approvedQty
                } else {
                    line.requestedQty
                }
                put(line.itemId, formatQty(defaultApproved))
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(request.requestNumber, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono), color = MaterialTheme.colorScheme.primary)
                    Text(request.flowType, style = MaterialTheme.typography.headlineSmall)
                }
                RequestStatusBadge(request.status)
            }
            Text(
                text = "Pemohon: ${request.requesterName}" +
                    (if (!request.targetBranch.isNullOrBlank()) " • Tujuan: ${request.targetBranch}" else ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!request.requesterNote.isNullOrBlank()) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                    Text("Catatan Pemohon: ${request.requesterNote}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                }
            }

            HorizontalDivider()
            Text("Perbandingan Stok & Approval Item", style = MaterialTheme.typography.titleSmall)

            request.items.forEach { line ->
                val liveStock = inventoryItems.firstOrNull { it.id == line.itemId }?.currentStock ?: line.stockAtRequest
                val (availLabel, availFg, availBg) = when {
                    liveStock <= 0.0 -> Triple("Kosong", StatusDanger, StatusDangerBg)
                    liveStock < line.requestedQty -> Triple("Stok Terbatas", StatusWarning, StatusWarningBg)
                    else -> Triple("Tersedia", StatusSafe, StatusSafeBg)
                }
                val shortage = (line.requestedQty - liveStock).coerceAtLeast(0.0)

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(line.itemName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            StatusPill(availLabel, availFg, availBg)
                        }
                        Text(
                            text = "Diminta: ${formatQty(line.requestedQty)} ${line.unit}  •  Tersedia: ${formatQty(liveStock)} ${line.unit}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (canApprove && !isFinal) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = approvedQtyMap[line.itemId] ?: "0",
                                    onValueChange = { approvedQtyMap[line.itemId] = it },
                                    label = { Text("Disetujui (${line.unit})") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.weight(1f)
                                )
                                if (shortage > 0.0) {
                                    OutlinedButton(
                                        onClick = { onQuickCreatePr(line, shortage) },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Buat PR")
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "Disetujui: ${formatQty(line.approvedQty)} ${line.unit} (${formatRupiah(line.approvedQty * line.unitPrice)})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (canApprove && !isFinal) {
                HorizontalDivider()
                SimpleDropdownField(
                    label = "Status Approval",
                    selectedValue = status,
                    options = HotelConstants.REQUEST_STATUSES,
                    onSelected = { status = it },
                    modifier = Modifier.fillMaxWidth()
                )
                SimpleDropdownField(
                    label = "Metode",
                    selectedValue = method,
                    options = HotelConstants.DELIVERY_METHODS,
                    onSelected = { method = it },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = schedule,
                    onValueChange = { schedule = it },
                    label = { Text("Jadwal Ambil / Kirim (YYYY-MM-DD HH:mm)") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = headNote,
                    onValueChange = { headNote = it },
                    label = { Text("Catatan Kepala Gudang") },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                if (status == "Selesai") {
                    Surface(
                        color = StatusInfoBg,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Saat disimpan dengan status Selesai, stok Master Barang akan otomatis berkurang secara transaksional & tercatat di riwayat.",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusInfo,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) { Text("Tutup") }
                    Button(
                        onClick = {
                            val updatedLines = request.items.map { line ->
                                val approved = approvedQtyMap[line.itemId]?.replace(",", ".")?.toDoubleOrNull() ?: 0.0
                                line.copy(approvedQty = approved.coerceAtLeast(0.0))
                            }
                            onSaveApproval(
                                status,
                                method,
                                schedule.takeIf { it.isNotBlank() },
                                headNote.takeIf { it.isNotBlank() },
                                updatedLines
                            )
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(if (status == "Selesai") "Selesaikan" else "Simpan")
                    }
                }
            } else {
                if (!request.headNote.isNullOrBlank()) {
                    Surface(color = StatusInfoBg, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                        Text("Catatan Kepala Gudang: ${request.headNote}", style = MaterialTheme.typography.bodySmall, color = StatusInfo, modifier = Modifier.padding(10.dp))
                    }
                }
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Tutup") }
            }
        }
    }
}
