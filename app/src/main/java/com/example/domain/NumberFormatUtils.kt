package com.example.domain

import com.example.data.CurrencyUnit
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object NumberFormatUtils {

    private val symbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = ','
        decimalSeparator = '.'
    }

    private val intFormatter = DecimalFormat("#,##0", symbols)
    private val twoDecFormatter = DecimalFormat("#,##0.##", symbols)
    private val fourDecFormatter = DecimalFormat("#,##0.####", symbols)
    private val sixDecFormatter = DecimalFormat("#,##0.######", symbols)

    fun formatCurrency(value: Double, currency: CurrencyUnit): String {
        val formatted = when {
            currency == CurrencyUnit.TOMAN -> intFormatter.format(value)
            abs(value) >= 1000 -> intFormatter.format(value)
            else -> twoDecFormatter.format(value)
        }
        return when (currency) {
            CurrencyUnit.USD -> "$$formatted"
            CurrencyUnit.EUR -> "€$formatted"
            CurrencyUnit.TOMAN -> "$formatted تومان"
        }
    }

    fun formatSignedCurrency(value: Double, currency: CurrencyUnit): String {
        val prefix = when {
            value > 0 -> "+"
            value < 0 -> "-"
            else -> ""
        }
        return "$prefix${formatCurrency(abs(value), currency)}"
    }

    fun formatPrice(value: Double): String = when {
        value == 0.0 -> "0"
        abs(value) < 0.01 -> sixDecFormatter.format(value)
        abs(value) < 1.0 -> fourDecFormatter.format(value)
        else -> twoDecFormatter.format(value)
    }

    fun formatDecimal(value: Double, maxDecimals: Int = 2): String = when {
        maxDecimals >= 4 -> fourDecFormatter.format(value)
        else -> twoDecFormatter.format(value)
    }

    fun formatUnits(value: Double): String = when {
        value == 0.0 -> "0"
        abs(value) < 0.1 -> sixDecFormatter.format(value)
        abs(value) < 10 -> fourDecFormatter.format(value)
        else -> twoDecFormatter.format(value)
    }

    fun formatInputNumber(value: Double): String {
        if (value <= 0.0) return ""
        return if (value % 1.0 == 0.0) {
            value.toLong().toString()
        } else {
            DecimalFormat("0.######", symbols).format(value)
        }
    }

    fun parseDoubleOrZero(input: String): Double {
        val normalized = input
            .replace(",", "")
            .replace("٬", "")
            .replace("٫", ".")
            .replace('۰', '0').replace('۱', '1').replace('۲', '2')
            .replace('۳', '3').replace('۴', '4').replace('۵', '5')
            .replace('۶', '6').replace('۷', '7').replace('۸', '8')
            .replace('۹', '9')
            .trim()
        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
    }

    fun formatDate(timestampMs: Long): String =
        PersianDateUtils.formatDateTimeShamsi(timestampMs)

    fun formatShamsiDateOnly(timestampMs: Long): String =
        PersianDateUtils.formatDateOnlyShamsi(timestampMs)

    fun formatGregorianDate(timestampMs: Long): String {
        val sdf = SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.US)
        return sdf.format(Date(timestampMs))
    }

    fun formatTime(timestampMs: Long): String {
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.US)
        return sdf.format(Date(timestampMs))
    }

    fun formatCountdown(remainingMs: Long): String {
        val totalSeconds = (remainingMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }
}
