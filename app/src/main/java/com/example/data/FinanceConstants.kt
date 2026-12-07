package com.example.data

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

enum class AppTab(val index: Int) {
    EXPENSES(0),
    INCOME(1),
    NET_WORTH(2),
    MORE(3)
}

enum class SpendingRange {
    TODAY,
    WEEK,
    MONTH,
    ALL
}

data class BankDefinition(
    val name: String,
    val owners: List<String>
)

object FinanceConstants {
    val EXPENSE_CATEGORIES = listOf(
        "🍔 Food",
        "🚌 Transport",
        "🛒 Groceries",
        "🏠 Bills",
        "🎬 Fun",
        "🛍️ Shopping",
        "💊 Health",
        "📦 Other"
    )

    val OWNERS = listOf("Prasun", "Bratati")

    val ASSET_CATEGORIES = listOf(
        "FD",
        "Mutual fund",
        "Cash in hand",
        "EPFO",
        "Savings bank account"
    )

    val BANK_ASSET_CATEGORIES = setOf("FD", "Savings bank account")

    val BANKS = listOf(
        BankDefinition("State Bank of India", listOf("Prasun", "Bratati")),
        BankDefinition("HDFC Bank", listOf("Prasun", "Bratati")),
        BankDefinition("Utkarsh Small Finance Bank", listOf("Prasun", "Bratati")),
        BankDefinition("Indian Bank", listOf("Prasun")),
        BankDefinition("Bandhan Bank", listOf("Bratati"))
    )

    val BANK_MAP = mapOf(
        "SBI" to "State Bank of India",
        "HDFC" to "HDFC Bank",
        "Utkarsh" to "Utkarsh Small Finance Bank"
    )

    val DONUT_COLOR_HEX = listOf(
        0xFF4F7A68L,
        0xFF8FB3A2L,
        0xFFB9A99AL,
        0xFF2F4A40L,
        0xFFD3C7BBL,
        0xFF7F8F8AL,
        0xFFA9C4B8L,
        0xFFC9C9C4L
    )

    const val WEEK_MS = 7L * 86_400_000L
    const val DAY_MS = 86_400_000L
    const val PIN_LOCKOUT_MS = 30_000L
    const val BACKGROUND_RELOCK_MS = 30_000L

    fun banksForOwner(owner: String): List<String> =
        BANKS.filter { owner in it.owners }.map { it.name }

    fun normalizeBank(bank: String?): String {
        if (bank.isNullOrBlank()) return ""
        return BANK_MAP[bank.trim()] ?: bank.trim()
    }
}

object FinanceFormatters {
    private val inLocale = Locale("en", "IN")

    fun formatInr(amount: Double): String {
        val negative = amount < 0
        val absolute = abs(amount)
        val formatted = formatIndianNumber(absolute, withDecimals = true)
        return if (negative) "-₹$formatted" else "₹$formatted"
    }

    fun formatInrWhole(amount: Double): String {
        val negative = amount < 0
        val rounded = abs(amount).roundToLong()
        val formatted = formatIndianInteger(rounded)
        return if (negative) "-₹$formatted" else "₹$formatted"
    }

    private fun formatIndianNumber(value: Double, withDecimals: Boolean): String {
        val roundedCents = (value * 100.0).roundToLong()
        val whole = roundedCents / 100L
        val decimals = (roundedCents % 100L).toInt()
        val wholeStr = formatIndianInteger(whole)
        return if (withDecimals) {
            "$wholeStr.${decimals.toString().padStart(2, '0')}"
        } else {
            wholeStr
        }
    }

    private fun formatIndianInteger(value: Long): String {
        val digits = value.toString()
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val remaining = digits.dropLast(3)
        val grouped = remaining.reversed().chunked(2).joinToString(",").reversed()
        return "$grouped,$lastThree"
    }

    fun formatEditableAmount(amount: Double): String {
        val df = DecimalFormat("0.##", DecimalFormatSymbols(Locale.US))
        return df.format(amount)
    }

    fun todayYmd(): String {
        val cal = Calendar.getInstance()
        return formatYmd(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    fun currentMonthYm(): String = todayYmd().substring(0, 7)

    fun maxDateYmd(): String {
        val cal = Calendar.getInstance()
        val lastDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return formatYmd(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, lastDay)
    }

    fun daysAgoYmd(daysAgo: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return formatYmd(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    fun defaultDateForMonth(ym: String): String {
        return if (ym == currentMonthYm()) todayYmd() else "$ym-01"
    }

    fun clampMonth(ym: String): String {
        val maxM = currentMonthYm()
        return if (ym.isBlank() || ym > maxM) maxM else ym
    }

    fun formatYmd(year: Int, month1Based: Int, day: Int): String {
        return String.format(Locale.US, "%04d-%02d-%02d", year, month1Based, day)
    }

    fun formatYm(year: Int, month1Based: Int): String {
        return String.format(Locale.US, "%04d-%02d", year, month1Based)
    }

    fun parseYm(ym: String): Pair<Int, Int> {
        val parts = ym.split("-")
        val now = Calendar.getInstance()
        val y = parts.getOrNull(0)?.toIntOrNull() ?: now.get(Calendar.YEAR)
        val m = parts.getOrNull(1)?.toIntOrNull() ?: (now.get(Calendar.MONTH) + 1)
        return y to m.coerceIn(1, 12)
    }

    fun parseYmd(ymd: String): Triple<Int, Int, Int> {
        val parts = ymd.split("-")
        val now = Calendar.getInstance()
        val y = parts.getOrNull(0)?.toIntOrNull() ?: now.get(Calendar.YEAR)
        val m = parts.getOrNull(1)?.toIntOrNull() ?: (now.get(Calendar.MONTH) + 1)
        val d = parts.getOrNull(2)?.toIntOrNull() ?: now.get(Calendar.DAY_OF_MONTH)
        return Triple(y, m.coerceIn(1, 12), d.coerceIn(1, 31))
    }

    fun longMonthLabel(ym: String): String {
        val (y, m) = parseYm(ym)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, m - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", inLocale).format(cal.time)
    }

    fun shortMonthLabel(ym: String): String {
        val (y, m) = parseYm(ym)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, m - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMM yyyy", inLocale).format(cal.time)
    }

    fun formatTimestamp(epochMs: Long): String {
        return SimpleDateFormat("d MMM yyyy, h:mm a", inLocale).format(Date(epochMs))
    }

    fun isoUtcNow(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }
}
