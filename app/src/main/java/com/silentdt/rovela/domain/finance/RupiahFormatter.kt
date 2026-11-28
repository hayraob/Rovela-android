package com.silentdt.rovela.domain.finance

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object RupiahFormatter {
    private val indonesianLocale = Locale("id", "ID")

    fun format(amountRupiah: Long): String {
        val isNegative = amountRupiah < 0L
        val absValue = if (amountRupiah == Long.MIN_VALUE) {
            "9223372036854775808"
        } else {
            abs(amountRupiah).toString()
        }
        val grouped = buildString {
            val len = absValue.length
            for (i in 0 until len) {
                if (i > 0 && (len - i) % 3 == 0) {
                    append('.')
                }
                append(absValue[i])
            }
        }
        return if (isNegative) "-Rp$grouped" else "Rp$grouped"
    }

    fun formatSigned(amountRupiah: Long): String = when {
        amountRupiah > 0L -> "+${format(amountRupiah)}"
        else -> format(amountRupiah)
    }

    fun parseRupiahInput(rawInput: String): Long? {
        val cleaned = rawInput
            .trim()
            .replace("Rp", "", ignoreCase = true)
            .replace(".", "")
            .replace(",", "")
            .replace(" ", "")
        if (cleaned.isEmpty()) return null
        if (!cleaned.all { it.isDigit() }) return null
        return cleaned.toLongOrNull()
    }

    fun formatDate(millis: Long): String {
        val formatter = SimpleDateFormat("dd MMM yyyy", indonesianLocale)
        return formatter.format(Date(millis))
    }

    fun formatDateInput(millis: Long): String {
        val formatter = SimpleDateFormat("dd/MM/yyyy", indonesianLocale)
        return formatter.format(Date(millis))
    }

    fun parseDateInput(rawDate: String): Long? {
        val trimmed = rawDate.trim()
        if (trimmed.isEmpty()) return null
        if (!Regex("^\\d{2}/\\d{2}/\\d{4}$").matches(trimmed)) return null
        return try {
            val formatter = SimpleDateFormat("dd/MM/yyyy", indonesianLocale).apply {
                isLenient = false
            }
            formatter.parse(trimmed)?.time
        } catch (_: Throwable) {
            null
        }
    }

    fun formatDateTime(millis: Long): String {
        val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", indonesianLocale)
        return formatter.format(Date(millis))
    }
}
