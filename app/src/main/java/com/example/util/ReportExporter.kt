package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.model.InventoryItem
import com.example.model.StockOpname
import com.example.model.StockRequest
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DepartmentCostRow(
    val department: String,
    val subCategory: String,
    val totalCost: Double,
    val txCount: Int
)

object ReportExporter {

    private fun reportsDir(context: Context): File {
        val dir = File(context.cacheDir, "reports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun csvEscape(value: String): String {
        val cleaned = value.replace("\"", "\"\"")
        return "\"$cleaned\""
    }

    fun exportCsvAndShare(
        context: Context,
        periodLabel: String,
        totalAssetValue: Double,
        totalUsageCost: Double,
        costRows: List<DepartmentCostRow>,
        opnames: List<StockOpname>,
        items: List<InventoryItem>
    ): Result<File> {
        return try {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val file = File(reportsDir(context), "Laporan_LogiHotel_$stamp.csv")
            val sb = StringBuilder()
            // UTF-8 BOM so Excel opens Indonesian characters cleanly
            sb.append('\uFEFF')
            sb.appendLine("LAPORAN KEUANGAN & LOGISTIK GUDANG HOTEL - LOGIHOTEL")
            sb.appendLine("Periode,${csvEscape(periodLabel)}")
            sb.appendLine("Total Nilai Aset Persediaan,${totalAssetValue.toLong()}")
            sb.appendLine("Total Biaya Pemakaian Periode,${totalUsageCost.toLong()}")
            sb.appendLine()
            sb.appendLine("PEMAKAIAN BIAYA PER DEPARTEMEN & SUB-KATEGORI")
            sb.appendLine("Departemen,Sub-Kategori,Jumlah Transaksi,Total Biaya (Rp)")
            costRows.forEach { row ->
                sb.appendLine(
                    "${csvEscape(row.department)},${csvEscape(row.subCategory)},${row.txCount},${row.totalCost.toLong()}"
                )
            }
            sb.appendLine()
            sb.appendLine("LAPORAN SELISIH STOK OPNAME (VARIANCE)")
            sb.appendLine("No. Sesi,Judul,Target,Status,Total Selisih Qty,Total Nilai Selisih (Rp)")
            opnames.forEach { opn ->
                sb.appendLine(
                    "${csvEscape(opn.sessionNumber)},${csvEscape(opn.title)},${csvEscape(opn.targetDepartment ?: opn.targetType)},${csvEscape(opn.status)},${opn.totalVarianceQty},${opn.totalVarianceValue.toLong()}"
                )
            }
            sb.appendLine()
            sb.appendLine("RINGKASAN MASTER STOK SAAT INI")
            sb.appendLine("Kode/Barcode,Nama Barang,Departemen,Sub-Kategori,Satuan,Stok Min,Stok Saat Ini,Harga Satuan (Rp),Total Nilai (Rp),Kadaluarsa Terdekat")
            items.forEach { item ->
                sb.appendLine(
                    "${csvEscape(item.code)},${csvEscape(item.name)},${csvEscape(item.department)},${csvEscape(item.subCategory)},${csvEscape(item.unit)},${item.minStock},${item.currentStock},${item.unitPrice.toLong()},${item.totalValue.toLong()},${csvEscape(item.nearestExpiry ?: "-")}"
                )
            }

            file.writeText(sb.toString(), Charsets.UTF_8)
            shareFile(context, file, "text/csv", "Bagikan Laporan CSV/Excel LogiHotel")
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportPdfAndShare(
        context: Context,
        periodLabel: String,
        totalAssetValue: Double,
        totalUsageCost: Double,
        pendingRequests: Int,
        lowStockCount: Int,
        costRows: List<DepartmentCostRow>,
        opnames: List<StockOpname>,
        recentRequests: List<StockRequest>
    ): Result<File> {
        return try {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val printDate = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")).format(Date())
            val file = File(reportsDir(context), "Laporan_Resmi_LogiHotel_$stamp.pdf")

            val pdf = PdfDocument()
            val pageWidth = 595 // A4 width pt
            val pageHeight = 842 // A4 height pt
            var pageNum = 1
            var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            var page = pdf.startPage(pageInfo)
            var canvas: Canvas = page.canvas

            val margin = 36f
            val contentWidth = pageWidth - margin * 2
            var y = 46f

            val titlePaint = Paint().apply {
                color = Color.parseColor("#0F3D4C")
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subPaint = Paint().apply {
                color = Color.parseColor("#536063")
                textSize = 9.5f
                isAntiAlias = true
            }
            val sectionPaint = Paint().apply {
                color = Color.parseColor("#0F3D4C")
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#162022")
                textSize = 8.8f
                isAntiAlias = true
            }
            val boldBodyPaint = Paint().apply {
                color = Color.parseColor("#162022")
                textSize = 8.8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val headerBgPaint = Paint().apply {
                color = Color.parseColor("#E6EFF1")
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#C7D1CE")
                strokeWidth = 0.8f
            }
            val accentPaint = Paint().apply {
                color = Color.parseColor("#B87F1E")
                strokeWidth = 2.2f
            }

            fun checkNewPage(neededHeight: Float) {
                if (y + neededHeight > pageHeight - 54f) {
                    pdf.finishPage(page)
                    pageNum++
                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                    page = pdf.startPage(pageInfo)
                    canvas = page.canvas
                    y = 44f
                }
            }

            // Header Banner
            canvas.drawText("LOGIHOTEL — LAPORAN KEUANGAN & LOGISTIK GUDANG", margin, y, titlePaint)
            y += 16f
            canvas.drawText("Periode: $periodLabel   |   Dicetak: $printDate", margin, y, subPaint)
            y += 10f
            canvas.drawLine(margin, y, margin + contentWidth, y, accentPaint)
            y += 18f

            // KPI Summary Boxes (2x2 grid)
            val boxW = (contentWidth - 12f) / 2f
            val boxH = 44f
            fun drawKpi(x: Float, top: Float, label: String, value: String) {
                canvas.drawRect(x, top, x + boxW, top + boxH, headerBgPaint)
                canvas.drawText(label, x + 10f, top + 16f, subPaint)
                canvas.drawText(value, x + 10f, top + 33f, sectionPaint)
            }
            drawKpi(margin, y, "Total Nilai Aset Persediaan", formatRupiah(totalAssetValue))
            drawKpi(margin + boxW + 12f, y, "Total Biaya Pemakaian", formatRupiah(totalUsageCost))
            y += boxH + 10f
            drawKpi(margin, y, "Permintaan Menunggu Approval", "$pendingRequests dokumen")
            drawKpi(margin + boxW + 12f, y, "Item Stok Menipis / Kosong", "$lowStockCount item")
            y += boxH + 22f

            // Section 1: Department Cost Breakdown
            canvas.drawText("1. Biaya Pemakaian per Departemen & Sub-Kategori", margin, y, sectionPaint)
            y += 10f
            canvas.drawRect(margin, y, margin + contentWidth, y + 18f, headerBgPaint)
            canvas.drawText("Departemen", margin + 6f, y + 12f, boldBodyPaint)
            canvas.drawText("Sub-Kategori", margin + 125f, y + 12f, boldBodyPaint)
            canvas.drawText("Transaksi", margin + 350f, y + 12f, boldBodyPaint)
            canvas.drawText("Total Biaya (Rp)", margin + 425f, y + 12f, boldBodyPaint)
            y += 18f

            if (costRows.isEmpty()) {
                canvas.drawText("Belum ada pemakaian barang pada periode ini.", margin + 6f, y + 14f, subPaint)
                y += 22f
            } else {
                costRows.take(30).forEach { row ->
                    checkNewPage(18f)
                    canvas.drawText(row.department.take(22), margin + 6f, y + 12f, bodyPaint)
                    canvas.drawText(row.subCategory.take(38), margin + 125f, y + 12f, bodyPaint)
                    canvas.drawText(row.txCount.toString(), margin + 365f, y + 12f, bodyPaint)
                    canvas.drawText(formatRupiah(row.totalCost), margin + 425f, y + 12f, bodyPaint)
                    y += 16f
                    canvas.drawLine(margin, y, margin + contentWidth, y, linePaint)
                }
            }
            y += 20f

            // Section 2: Opname Variance Summary
            checkNewPage(60f)
            canvas.drawText("2. Laporan Nilai Selisih Stok Opname (Variance)", margin, y, sectionPaint)
            y += 10f
            canvas.drawRect(margin, y, margin + contentWidth, y + 18f, headerBgPaint)
            canvas.drawText("No. Sesi", margin + 6f, y + 12f, boldBodyPaint)
            canvas.drawText("Target / Judul", margin + 125f, y + 12f, boldBodyPaint)
            canvas.drawText("Status", margin + 340f, y + 12f, boldBodyPaint)
            canvas.drawText("Variance (Rp)", margin + 425f, y + 12f, boldBodyPaint)
            y += 18f

            if (opnames.isEmpty()) {
                canvas.drawText("Belum ada data stok opname selesai.", margin + 6f, y + 14f, subPaint)
                y += 22f
            } else {
                opnames.take(15).forEach { opn ->
                    checkNewPage(18f)
                    canvas.drawText(opn.sessionNumber.take(18), margin + 6f, y + 12f, bodyPaint)
                    canvas.drawText(opn.title.take(34), margin + 125f, y + 12f, bodyPaint)
                    canvas.drawText(opn.status, margin + 340f, y + 12f, bodyPaint)
                    canvas.drawText(formatRupiah(opn.totalVarianceValue), margin + 425f, y + 12f, bodyPaint)
                    y += 16f
                    canvas.drawLine(margin, y, margin + contentWidth, y, linePaint)
                }
            }
            y += 20f

            // Section 3: Recent Completed Requests
            if (recentRequests.isNotEmpty()) {
                checkNewPage(60f)
                canvas.drawText("3. Ringkasan Permintaan Terbaru", margin, y, sectionPaint)
                y += 10f
                canvas.drawRect(margin, y, margin + contentWidth, y + 18f, headerBgPaint)
                canvas.drawText("No. REQ", margin + 6f, y + 12f, boldBodyPaint)
                canvas.drawText("Alur / Departemen", margin + 125f, y + 12f, boldBodyPaint)
                canvas.drawText("Status", margin + 325f, y + 12f, boldBodyPaint)
                canvas.drawText("Nilai (Rp)", margin + 435f, y + 12f, boldBodyPaint)
                y += 18f
                recentRequests.take(12).forEach { req ->
                    checkNewPage(18f)
                    canvas.drawText(req.requestNumber.take(18), margin + 6f, y + 12f, bodyPaint)
                    canvas.drawText(req.flowType.take(30), margin + 125f, y + 12f, bodyPaint)
                    canvas.drawText(req.status.take(18), margin + 325f, y + 12f, bodyPaint)
                    val amt = if (req.totalApprovedCost > 0) req.totalApprovedCost else req.totalEstimatedCost
                    canvas.drawText(formatRupiah(amt), margin + 435f, y + 12f, bodyPaint)
                    y += 16f
                    canvas.drawLine(margin, y, margin + contentWidth, y, linePaint)
                }
                y += 24f
            }

            // Signature Block (Kepala Gudang, Accounting, General Manager)
            checkNewPage(120f)
            y += 12f
            canvas.drawLine(margin, y, margin + contentWidth, y, linePaint)
            y += 16f
            canvas.drawText("Disetujui dan Disahkan Oleh:", margin, y, boldBodyPaint)
            y += 16f
            val colW = contentWidth / 3f
            val roles = listOf("Kepala Gudang", "Accounting / Finance", "General Manager")
            roles.forEachIndexed { idx, label ->
                val cx = margin + colW * idx + colW / 2f
                titlePaint.textAlign = Paint.Align.CENTER
                bodyPaint.textAlign = Paint.Align.CENTER
                boldBodyPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(label, cx, y + 10f, boldBodyPaint)
                canvas.drawText("( ______________________ )", cx, y + 66f, bodyPaint)
                canvas.drawText("Nama & Tanda Tangan", cx, y + 80f, subPaint)
            }
            boldBodyPaint.textAlign = Paint.Align.LEFT
            bodyPaint.textAlign = Paint.Align.LEFT
            titlePaint.textAlign = Paint.Align.LEFT

            pdf.finishPage(page)
            FileOutputStream(file).use { out -> pdf.writeTo(out) }
            pdf.close()

            shareFile(context, file, "application/pdf", "Cetak / Bagikan Laporan PDF LogiHotel")
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
