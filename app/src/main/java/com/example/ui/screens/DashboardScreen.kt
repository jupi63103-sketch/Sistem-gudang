package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.InventoryItem
import com.example.model.StockHealth
import com.example.model.StockMovement
import com.example.model.StockOpname
import com.example.model.StockRequest
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrassAccent
import com.example.ui.theme.BrassAccentLight
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusSafeBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TealPrimaryDark
import com.example.util.DepartmentCostRow
import com.example.util.ReportExporter
import com.example.util.daysUntilDate
import com.example.util.formatQty
import com.example.util.formatRupiah
import com.example.util.formatRupiahCompact
import com.example.util.startOfMonthMillis

private enum class ReportRange(val label: String, val daysBack: Int?) {
    THIS_MONTH("Bulan Ini", null),
    LAST_7("7 Hari", 7),
    LAST_30("30 Hari", 30),
    ALL("Semua", -1)
}

@Composable
fun DashboardScreen(
    profile: UserProfile,
    items: List<InventoryItem>,
    requests: List<StockRequest>,
    opnames: List<StockOpname>,
    movements: List<StockMovement>,
    onNavigateInventoryLow: () -> Unit,
    onNavigateRequests: () -> Unit,
    onSeedClick: (() -> Unit)?,
    onShowMessage: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    var selectedRange by remember { mutableStateOf(ReportRange.THIS_MONTH) }
    val role = profile.userRole
    val canExport = role == UserRole.KEPALA_GUDANG || role == UserRole.FINANCE

    val totalAssetValue = remember(items) { items.sumOf { it.totalValue } }
    val lowOrEmptyItems = remember(items) { items.filter { it.stockHealth != StockHealth.SAFE } }
    val pendingRequestCount = remember(requests) { requests.count { it.status == "Menunggu Approval" } }
    val expiringSoonCount = remember(items) {
        items.count { item ->
            val d = daysUntilDate(item.nearestExpiry)
            d != null && d in -365..30
        }
    }

    val rangeStartMillis = remember(selectedRange) {
        when (selectedRange) {
            ReportRange.THIS_MONTH -> startOfMonthMillis()
            ReportRange.LAST_7 -> System.currentTimeMillis() - 7L * 86_400_000L
            ReportRange.LAST_30 -> System.currentTimeMillis() - 30L * 86_400_000L
            ReportRange.ALL -> 0L
        }
    }

    // Usage costs strictly from completed request outbound movements (or completed requests fallback)
    val filteredMovements = remember(movements, rangeStartMillis) {
        movements.filter { mov ->
            mov.movementType == "KELUAR_PERMINTAAN" &&
                (mov.createdAt?.toDate()?.time ?: System.currentTimeMillis()) >= rangeStartMillis
        }
    }

    val costRows: List<DepartmentCostRow> = remember(filteredMovements, requests, rangeStartMillis) {
        if (filteredMovements.isNotEmpty()) {
            filteredMovements.groupBy { it.department to it.subCategory }
                .map { (key, list) ->
                    DepartmentCostRow(
                        department = key.first,
                        subCategory = key.second,
                        totalCost = list.sumOf { it.totalValue },
                        txCount = list.size
                    )
                }
                .sortedByDescending { it.totalCost }
        } else {
            requests.filter { req ->
                req.status == "Selesai" &&
                    (req.completedAt?.toDate()?.time ?: req.updatedAt?.toDate()?.time ?: 0L) >= rangeStartMillis
            }.flatMap { req ->
                req.items.map { line ->
                    Triple(req.flowType, line.subCategory, line.approvedQty * line.unitPrice)
                }
            }.groupBy { it.first to it.second }
                .map { (key, list) ->
                    DepartmentCostRow(
                        department = key.first,
                        subCategory = key.second,
                        totalCost = list.sumOf { it.third },
                        txCount = list.size
                    )
                }
                .sortedByDescending { it.totalCost }
        }
    }

    val deptTotals = remember(costRows) {
        costRows.groupBy { it.department }
            .mapValues { (_, rows) -> rows.sumOf { it.totalCost } }
            .toList()
            .sortedByDescending { it.second }
    }

    val totalUsageCost = remember(costRows) { costRows.sumOf { it.totalCost } }
    val completedOpnames = remember(opnames) { opnames.filter { it.status == "Selesai" } }
    val totalVarianceValue = remember(completedOpnames) { completedOpnames.sumOf { it.totalVarianceValue } }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Executive Greeting Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(
                        Brush.horizontalGradient(
                            listOf(MaterialTheme.colorScheme.primary, TealPrimaryDark)
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Ringkasan Operasional",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Surface(
                            color = BrassAccentLight.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = role.labelId,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = BrassAccentLight,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = "Selamat bertugas, ${profile.displayName.ifBlank { "Staf Hotel" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // Empty Database Seed Prompt (Kepala Gudang)
        if (items.isEmpty() && role == UserRole.KEPALA_GUDANG && onSeedClick != null) {
            item {
                EmptyStateCard(
                    title = "Gudang Masih Kosong",
                    message = "Muat struktur kategori departemen hotel dan contoh barang awal dalam satu klik agar siap dipakai.",
                    action = {
                        Button(
                            onClick = onSeedClick,
                            modifier = Modifier.testTag("seed_data_dashboard_button")
                        ) {
                            Text("Isi Data Contoh Awal Hotel")
                        }
                    }
                )
            }
        }

        // 2x2 KPI Summary Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    KpiMetricCard(
                        title = "Total Nilai Aset Gudang",
                        value = formatRupiahCompact(totalAssetValue),
                        subtitle = "${items.size} jenis barang",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        accentColor = StatusSafe,
                        accentBg = StatusSafeBg,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "Biaya Pemakaian",
                        value = formatRupiahCompact(totalUsageCost),
                        subtitle = selectedRange.label,
                        icon = Icons.Rounded.TrendingDown,
                        accentColor = StatusInfo,
                        accentBg = StatusInfoBg,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    KpiMetricCard(
                        title = "Menunggu Approval",
                        value = "$pendingRequestCount",
                        subtitle = "Permintaan aktif",
                        icon = Icons.Rounded.HourglassEmpty,
                        accentColor = StatusWarning,
                        accentBg = StatusWarningBg,
                        onClick = onNavigateRequests,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "Stok Menipis / Kosong",
                        value = "${lowOrEmptyItems.size}",
                        subtitle = "Perlu restock segera",
                        icon = Icons.Rounded.WarningAmber,
                        accentColor = StatusDanger,
                        accentBg = StatusDangerBg,
                        onClick = onNavigateInventoryLow,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Expiry Alert Banner
        if (expiringSoonCount > 0) {
            item {
                Surface(
                    color = StatusWarningBg,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = StatusWarning,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Perhatian: $expiringSoonCount barang mendekati atau melewati tanggal kedaluwarsa (≤ 30 hari).",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = StatusWarning
                        )
                    }
                }
            }
        }

        // Financial Report Controls (Visible for Kepala Gudang & Finance)
        if (role == UserRole.KEPALA_GUDANG || role == UserRole.FINANCE) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Laporan Keuangan & Biaya",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ReportRange.entries) { range ->
                            FilterChip(
                                selected = selectedRange == range,
                                onClick = { selectedRange = range },
                                label = { Text(range.label) }
                            )
                        }
                    }
                    if (canExport) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val res = ReportExporter.exportCsvAndShare(
                                        context = context,
                                        periodLabel = selectedRange.label,
                                        totalAssetValue = totalAssetValue,
                                        totalUsageCost = totalUsageCost,
                                        costRows = costRows,
                                        opnames = completedOpnames,
                                        items = items
                                    )
                                    res.onSuccess {
                                        onShowMessage("File CSV/Excel siap dibagikan.", true)
                                    }.onFailure {
                                        onShowMessage("Gagal mengekspor CSV: ${it.localizedMessage}", false)
                                    }
                                },
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_csv_button")
                            ) {
                                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Ekspor CSV", maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    val res = ReportExporter.exportPdfAndShare(
                                        context = context,
                                        periodLabel = selectedRange.label,
                                        totalAssetValue = totalAssetValue,
                                        totalUsageCost = totalUsageCost,
                                        pendingRequests = pendingRequestCount,
                                        lowStockCount = lowOrEmptyItems.size,
                                        costRows = costRows,
                                        opnames = completedOpnames,
                                        recentRequests = requests
                                    )
                                    res.onSuccess {
                                        onShowMessage("Laporan PDF resmi siap dicetak/dibagikan.", true)
                                    }.onFailure {
                                        onShowMessage("Gagal membuat PDF: ${it.localizedMessage}", false)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_pdf_button")
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Cetak PDF", maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Department Cost Bar Chart Card
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Assessment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Pemakaian Biaya per Departemen",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        if (deptTotals.isEmpty()) {
                            Text(
                                text = "Belum ada permintaan selesai pada periode ${selectedRange.label}. Setelah Kepala Gudang mengubah status permintaan ke Selesai, biaya akan otomatis tercatat di sini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val maxVal = deptTotals.maxOf { it.second }.coerceAtLeast(1.0)
                            val primaryColor = MaterialTheme.colorScheme.primary
                            val barTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            deptTotals.forEachIndexed { idx, (dept, amount) ->
                                val ratio = (amount / maxVal).toFloat().coerceIn(0.03f, 1f)
                                val barColor = when (idx % 3) {
                                    0 -> primaryColor
                                    1 -> BrassAccent
                                    else -> StatusSafe
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = dept,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = formatRupiah(amount),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(10.dp)
                                    ) {
                                        drawRoundRect(
                                            color = barTrackColor,
                                            size = Size(size.width, size.height),
                                            cornerRadius = CornerRadius(6.dp.toPx())
                                        )
                                        drawRoundRect(
                                            color = barColor,
                                            size = Size(size.width * ratio, size.height),
                                            cornerRadius = CornerRadius(6.dp.toPx())
                                        )
                                    }
                                }
                            }
                        }
                        if (costRows.isNotEmpty()) {
                            HorizontalDivider()
                            Text(
                                text = "Rincian Sub-Kategori",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            costRows.take(8).forEach { row ->
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(row.subCategory, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium))
                                        Text("${row.department} • ${row.txCount} transaksi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(formatRupiah(row.totalCost), style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                                }
                            }
                        }
                    }
                }
            }

            // Opname Variance Card
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Selisih Stok Opname (Variance)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            val fg = if (totalVarianceValue < 0) StatusDanger else StatusSafe
                            val bg = if (totalVarianceValue < 0) StatusDangerBg else StatusSafeBg
                            StatusPill(formatRupiah(totalVarianceValue), fg, bg)
                        }
                        if (completedOpnames.isEmpty()) {
                            Text(
                                text = "Belum ada sesi stok opname yang selesai.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            completedOpnames.take(5).forEach { opn ->
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(opn.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                                        Text(
                                            "${opn.sessionNumber} • Selisih qty: ${formatQty(opn.totalVarianceQty)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = formatRupiah(opn.totalVarianceValue),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (opn.totalVarianceValue < 0) StatusDanger else StatusSafe
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }

        // Low stock quick preview
        if (lowOrEmptyItems.isNotEmpty()) {
            item {
                Text(
                    text = "Prioritas Restock (${lowOrEmptyItems.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(lowOrEmptyItems.take(5), key = { it.id }) { item ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${item.department} • ${item.subCategory}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            val col = if (item.currentStock <= 0.0) StatusDanger else StatusWarning
                            Text(
                                text = "${formatQty(item.currentStock)} / ${formatQty(item.minStock)} ${item.unit}",
                                style = MaterialTheme.typography.labelLarge,
                                color = col
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
