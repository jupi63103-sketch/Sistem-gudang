package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.Category
import com.example.model.HotelConstants
import com.example.model.InventoryItem
import com.example.model.OpnameItem
import com.example.model.StockOpname
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SimpleDropdownField
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusSafeBg
import com.example.util.formatDateDisplay
import com.example.util.formatQty
import com.example.util.formatRupiah
import com.example.util.todayIsoDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpnameScreen(
    profile: UserProfile,
    opnames: List<StockOpname>,
    inventoryItems: List<InventoryItem>,
    categories: List<Category>,
    onCreateSession: (
        title: String,
        targetType: String,
        targetDepartment: String?,
        items: List<InventoryItem>,
        notes: String?,
        onCreated: (String) -> Unit
    ) -> Unit,
    onSaveDraft: (opnameId: String, lines: List<OpnameItem>, notes: String?) -> Unit,
    onCompleteOpname: (opname: StockOpname, lines: List<OpnameItem>, notes: String?, onDone: () -> Unit) -> Unit
) {
    val canEdit = profile.userRole == UserRole.KEPALA_GUDANG || profile.userRole == UserRole.STAF_GUDANG
    var showCreateSheet by remember { mutableStateOf(false) }
    var activeOpnameId by remember { mutableStateOf<String?>(null) }

    val activeOpname = opnames.firstOrNull { it.id == activeOpnameId }

    if (activeOpname != null) {
        BackHandler { activeOpnameId = null }
        OpnameCountingScreen(
            opname = activeOpname,
            canEdit = canEdit && activeOpname.status != "Selesai",
            onBack = { activeOpnameId = null },
            onSaveDraft = { lines, notes -> onSaveDraft(activeOpname.id, lines, notes) },
            onComplete = { lines, notes ->
                onCompleteOpname(activeOpname, lines, notes) { activeOpnameId = null }
            }
        )
        return
    }

    Scaffold(
        floatingActionButton = {
            if (canEdit) {
                FloatingActionButton(
                    onClick = { showCreateSheet = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("new_opname_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Buat Sesi Opname Baru")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            item {
                Text(
                    text = "Sesi Stok Opname (${opnames.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            if (opnames.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Belum Ada Sesi Opname",
                        message = if (canEdit) {
                            "Mulai hitung fisik rutin dengan membuat sesi baru untuk semua barang atau per departemen."
                        } else {
                            "Belum ada laporan stok opname."
                        }
                    )
                }
            } else {
                items(opnames, key = { it.id }) { opn ->
                    val isDone = opn.status == "Selesai"
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeOpnameId = opn.id }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(opn.sessionNumber, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono), color = MaterialTheme.colorScheme.primary)
                                    Text(opn.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${opn.targetDepartment ?: opn.targetType} • ${opn.items.size} item",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    label = opn.status,
                                    fgColor = if (isDone) StatusSafe else StatusInfo,
                                    bgColor = if (isDone) StatusSafeBg else StatusInfoBg
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(formatDateDisplay(opn.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "Selisih: ${formatRupiah(opn.totalVarianceValue)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (opn.totalVarianceValue < 0) StatusDanger else StatusSafe
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val depts = remember(categories) { categories.map { it.department }.distinct().sorted() }
        var title by remember { mutableStateOf("Stok Opname ${todayIsoDate()}") }
        var targetType by remember { mutableStateOf("Semua Barang") }
        var targetDept by remember { mutableStateOf(depts.firstOrNull().orEmpty()) }
        var notes by remember { mutableStateOf("") }

        ModalBottomSheet(onDismissRequest = { showCreateSheet = false }, sheetState = sheetState) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text("Buat Sesi Stok Opname", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Sesi *") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                SimpleDropdownField(
                    label = "Target Opname",
                    selectedValue = targetType,
                    options = listOf("Semua Barang", "Per Departemen"),
                    onSelected = { targetType = it },
                    modifier = Modifier.fillMaxWidth()
                )
                if (targetType == "Per Departemen") {
                    SimpleDropdownField(
                        label = "Pilih Departemen",
                        selectedValue = targetDept,
                        options = depts,
                        onSelected = { targetDept = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Sesi (opsional)") },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { showCreateSheet = false }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Batal") }
                    Button(
                        enabled = title.isNotBlank() && inventoryItems.isNotEmpty(),
                        onClick = {
                            onCreateSession(
                                title,
                                targetType,
                                if (targetType == "Per Departemen") targetDept else null,
                                inventoryItems,
                                notes.takeIf { it.isNotBlank() }
                            ) { newId ->
                                showCreateSheet = false
                                activeOpnameId = newId
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Mulai Hitung") }
                }
            }
        }
    }
}

@Composable
private fun OpnameCountingScreen(
    opname: StockOpname,
    canEdit: Boolean,
    onBack: () -> Unit,
    onSaveDraft: (List<OpnameItem>, String?) -> Unit,
    onComplete: (List<OpnameItem>, String?) -> Unit
) {
    val lines = remember(opname.id) { mutableStateListOf<OpnameItem>().apply { addAll(opname.items) } }
    var notes by remember(opname.id) { mutableStateOf(opname.notes.orEmpty()) }
    var confirmComplete by remember { mutableStateOf(false) }

    val totalVarValue = lines.sumOf { it.varianceValue }
    val totalVarQty = lines.sumOf { it.varianceQty }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(opname.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${opname.sessionNumber} • Selisih: ${formatQty(totalVarQty)} (${formatRupiah(totalVarValue)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (totalVarValue < 0) StatusDanger else StatusSafe
                    )
                }
                StatusPill(
                    label = opname.status,
                    fgColor = if (opname.status == "Selesai") StatusSafe else StatusInfo,
                    bgColor = if (opname.status == "Selesai") StatusSafeBg else StatusInfoBg
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, if (canEdit) 110.dp else 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(lines.size, key = { lines[it].itemId + it }) { index ->
                val line = lines[index]
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(line.itemCode, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono), color = MaterialTheme.colorScheme.primary)
                                Text(line.itemName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${line.department} • Harga: ${formatRupiah(line.unitPrice)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Stok Sistem", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${formatQty(line.systemQty)} ${line.unit}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            var actualText by remember(line.itemId, line.actualQty) { mutableStateOf(formatQty(line.actualQty)) }
                            OutlinedTextField(
                                value = actualText,
                                onValueChange = { raw ->
                                    actualText = raw
                                    val parsed = raw.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                    val vQty = parsed - line.systemQty
                                    val vVal = vQty * line.unitPrice
                                    lines[index] = line.copy(
                                        actualQty = parsed,
                                        varianceQty = vQty,
                                        varianceValue = vVal,
                                        reason = if (vQty == 0.0) "Sesuai" else if (line.reason == "Sesuai") "Salah Input" else line.reason
                                    )
                                },
                                enabled = canEdit,
                                readOnly = !canEdit,
                                label = { Text("Stok Fisik Aktual") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.weight(1f)
                            )
                            SimpleDropdownField(
                                label = "Alasan Selisih",
                                selectedValue = line.reason,
                                options = HotelConstants.VARIANCE_REASONS,
                                enabled = canEdit,
                                onSelected = { newReason ->
                                    lines[index] = line.copy(reason = newReason)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Selisih Qty: ${formatQty(line.varianceQty)} ${line.unit}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (line.varianceQty < 0) StatusDanger else if (line.varianceQty > 0) StatusInfo else StatusSafe
                            )
                            Text(
                                text = "Nilai: ${formatRupiah(line.varianceValue)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (line.varianceValue < 0) StatusDanger else if (line.varianceValue > 0) StatusInfo else StatusSafe
                            )
                        }
                    }
                }
            }
        }

        if (canEdit) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSaveDraft(lines.toList(), notes.takeIf { it.isNotBlank() }) },
                        modifier = Modifier.weight(0.9f).height(48.dp)
                    ) { Text("Simpan Draf") }
                    Button(
                        onClick = { confirmComplete = true },
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("complete_opname_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                        Text("Selesaikan & Sesuaikan")
                    }
                }
            }
        }
    }

    if (confirmComplete) {
        AlertDialog(
            onDismissRequest = { confirmComplete = false },
            title = { Text("Selesaikan Stok Opname?") },
            text = {
                Text(
                    "Stok sistem pada Master Barang akan disamakan dengan hasil hitung fisik aktual. Total nilai selisih: ${formatRupiah(totalVarValue)}."
                )
            },
            confirmButton = {
                Button(onClick = {
                    confirmComplete = false
                    onComplete(lines.toList(), notes.takeIf { it.isNotBlank() })
                }) { Text("Ya, Sesuaikan Stok") }
            },
            dismissButton = {
                TextButton(onClick = { confirmComplete = false }) { Text("Batal") }
            }
        )
    }
}
