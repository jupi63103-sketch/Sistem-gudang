package com.example.util

import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private val localeId = Locale.forLanguageTag("id-ID")

fun formatRupiah(amount: Double): String {
    val format = NumberFormat.getCurrencyInstance(localeId)
    format.maximumFractionDigits = 0
    return format.format(amount).replace("Rp", "Rp ").replace("  ", " ").trim()
}

fun formatRupiahCompact(amount: Double): String {
    val abs = kotlin.math.abs(amount)
    val sign = if (amount < 0) "-" else ""
    return when {
        abs >= 1_000_000_000.0 -> "${sign}Rp ${String.format(localeId, "%.1f", abs / 1_000_000_000.0)} M"
        abs >= 1_000_000.0 -> "${sign}Rp ${String.format(localeId, "%.1f", abs / 1_000_000.0)} Jt"
        else -> formatRupiah(amount)
    }
}

fun formatQty(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.toLong().toString()
    } else {
        String.format(localeId, "%.2f", value).trimEnd('0').trimEnd(',')
    }
}

fun formatDateDisplay(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return "-"
    return SimpleDateFormat("dd MMM yyyy, HH:mm", localeId).format(date)
}

fun formatDateShort(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return "-"
    return SimpleDateFormat("dd MMM yyyy", localeId).format(date)
}

fun todayIsoDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun daysAgoIsoDate(days: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, -days)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

fun parseIsoDateMillis(iso: String?): Long? {
    if (iso.isNullOrBlank()) return null
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.isLenient = false
        sdf.parse(iso.trim())?.time
    } catch (_: Exception) {
        null
    }
}

fun daysUntilDate(iso: String?): Long? {
    val target = parseIsoDateMillis(iso) ?: return null
    val now = parseIsoDateMillis(todayIsoDate()) ?: return null
    return TimeUnit.MILLISECONDS.toDays(target - now)
}

fun generateDocNumber(prefix: String): String {
    val datePart = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
    val timePart = SimpleDateFormat("HHmmss", Locale.US).format(Date())
    val rnd = (10..99).random()
    return "$prefix-$datePart-$timePart$rnd"
}

fun startOfMonthMillis(): Long {
    val cal = Calendar.getInstance()
    cal.set(Calendar.DAY_OF_MONTH, 1)
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}
