package com.example

import com.example.domain.IranMarketHelper
import com.example.domain.PersianDateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PersianLocalizationTest {

    @Test
    fun gregorianToJalali_knownDatesMatch() {
        // Nowruz 1403: 2024-03-20
        val nowruz1403 = PersianDateUtils.gregorianToJalali(2024, 3, 20)
        assertEquals(1403, nowruz1403.year)
        assertEquals(1, nowruz1403.month)
        assertEquals(1, nowruz1403.day)

        // Nowruz 1404 (after 1403 leap year): 2025-03-21
        val nowruz1404 = PersianDateUtils.gregorianToJalali(2025, 3, 21)
        assertEquals(1404, nowruz1404.year)
        assertEquals(1, nowruz1404.month)
        assertEquals(1, nowruz1404.day)

        // 2026-12-23 -> 1405/10/02
        val sample = PersianDateUtils.gregorianToJalali(2026, 12, 23)
        assertEquals(1405, sample.year)
        assertEquals(10, sample.month)
        assertEquals(2, sample.day)
    }

    @Test
    fun goldEstimate_calculatesAccurateIntrinsicValues() {
        val res = IranMarketHelper.calculateGoldEstimate(
            goldOunceUsd = 3110.34768,
            tetherUsd = 1.0,
            usdtToTomanRate = 100_000.0
        )
        assertNotNull(res)
        // 1 gram 24k = $100 -> 10,000,000 Toman
        assertEquals(10_000_000.0, res!!.gram24kToman, 1.0)
        // 1 gram 18k = 7,500,000 Toman
        assertEquals(7_500_000.0, res.gram18kToman, 1.0)
        // Emami intrinsic = 8.133 * 0.900 * 10,000,000 = 73,197,000 Toman
        assertEquals(73_197_000.0, res.emamiCoinIntrinsicToman, 1.0)

        assertNull(IranMarketHelper.calculateGoldEstimate(0.0, 1.0, 100_000.0))
        assertNull(IranMarketHelper.calculateGoldEstimate(3000.0, 1.0, 0.0))
    }
}
