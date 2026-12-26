package com.example.domain

import android.content.Context

data class IranGoldEstimate(
    val goldOunceUsd: Double,
    val tetherUsd: Double,
    val gram24kToman: Double,
    val gram18kToman: Double,
    val emamiCoinIntrinsicToman: Double
)

object IranMarketHelper {
    private const val TROY_OUNCE_GRAMS = 31.1034768
    private const val EMAMI_COIN_GRAMS = 8.133
    private const val EMAMI_COIN_PURITY = 0.900
    private const val PREFS_NAME = "risco_market_prefs"
    private const val KEY_USDT_TOMAN = "usdt_to_toman_rate"

    /**
     * Computes real intrinsic gold & Emami coin values in Toman using live global
     * gold ounce USD price (PAXG) and user-supplied local Tether-to-Toman rate.
     */
    fun calculateGoldEstimate(
        goldOunceUsd: Double,
        tetherUsd: Double,
        usdtToTomanRate: Double
    ): IranGoldEstimate? {
        if (!goldOunceUsd.isFinite() || goldOunceUsd <= 0.0) return null
        if (!usdtToTomanRate.isFinite() || usdtToTomanRate <= 0.0) return null
        val safeTether = if (tetherUsd.isFinite() && tetherUsd > 0.0) tetherUsd else 1.0
        val usdToToman = usdtToTomanRate / safeTether
        val gram24kUsd = goldOunceUsd / TROY_OUNCE_GRAMS
        val gram24kToman = gram24kUsd * usdToToman
        val gram18kToman = gram24kToman * 0.75
        val emamiIntrinsic = gram24kToman * EMAMI_COIN_GRAMS * EMAMI_COIN_PURITY
        return IranGoldEstimate(
            goldOunceUsd = goldOunceUsd,
            tetherUsd = safeTether,
            gram24kToman = gram24kToman,
            gram18kToman = gram18kToman,
            emamiCoinIntrinsicToman = emamiIntrinsic
        )
    }

    fun loadSavedUsdtRate(context: Context): String =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_USDT_TOMAN, "")
            .orEmpty()

    fun saveUsdtRate(context: Context, rateText: String) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_USDT_TOMAN, rateText.trim().take(20))
            .apply()
    }
}
