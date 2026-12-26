package com.example.domain

import java.util.Calendar
import java.util.Locale

data class JalaliDate(
    val year: Int,
    val month: Int,
    val day: Int
)

object PersianDateUtils {

    private val persianMonths = arrayOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    /**
     * Converts a Gregorian calendar date (year, 1-based month, 1-based day)
     * to the Solar Hijri (Jalali / Shamsi) calendar using the standard
     * Borkowski / jalaali-js arithmetic algorithm.
     */
    fun gregorianToJalali(gYear: Int, gMonth: Int, gDay: Int): JalaliDate {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gMonth > 2) gYear + 1 else gYear
        var days = 355666 + (365 * gYear) +
            ((gy2 + 3) / 4) -
            ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) +
            gDay + gdm[gMonth - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return JalaliDate(year = jy, month = jm, day = jd)
    }

    fun fromTimestamp(timestampMs: Long): JalaliDate {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestampMs
        return gregorianToJalali(
            gYear = cal.get(Calendar.YEAR),
            gMonth = cal.get(Calendar.MONTH) + 1,
            gDay = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun formatDateTimeShamsi(timestampMs: Long): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestampMs
        val j = fromTimestamp(timestampMs)
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        return String.format(
            Locale.US,
            "%04d/%02d/%02d  %02d:%02d",
            j.year, j.month, j.day, hour, minute
        )
    }

    fun formatDateOnlyShamsi(timestampMs: Long): String {
        val j = fromTimestamp(timestampMs)
        val monthName = persianMonths.getOrElse(j.month - 1) { "" }
        return "${j.day} $monthName ${j.year}"
    }

    fun formatDateCompactShamsi(timestampMs: Long): String {
        val j = fromTimestamp(timestampMs)
        return String.format(Locale.US, "%04d/%02d/%02d", j.year, j.month, j.day)
    }
}
