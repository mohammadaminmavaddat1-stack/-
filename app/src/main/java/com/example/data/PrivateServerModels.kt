package com.example.data

import androidx.annotation.Keep

enum class PrivateServerSide(val code: String, val labelFa: String) {
    BUY("BUY", "خرید (Long)"),
    SELL("SELL", "فروش (Short)");

    companion object {
        fun fromCode(code: String?): PrivateServerSide =
            entries.firstOrNull { it.code == code } ?: BUY
    }
}

enum class PrivateServerOrderStatus(val code: String, val labelFa: String) {
    OPEN("OPEN", "باز"),
    PENDING_SETTLEMENT("PENDING_SETTLEMENT", "در انتظار تسویه"),
    SETTLED("SETTLED", "تسویه‌شده"),
    CANCELLED("CANCELLED", "لغو‌شده");

    companion object {
        fun fromCode(code: String?): PrivateServerOrderStatus =
            entries.firstOrNull { it.code == code } ?: OPEN
    }
}

@Keep
data class PrivateServerMarket(
    val symbol: String = "",
    val nameFa: String = "",
    val priceUsd: Double = 0.0,
    val active: Boolean = true,
    val updatedAtMs: Long = 0L
)

@Keep
data class PrivateServerOrder(
    val orderId: String = "",
    val uid: String = "",
    val email: String = "",
    val symbol: String = "",
    val side: PrivateServerSide = PrivateServerSide.BUY,
    val quantity: Double = 0.0,
    val entryPrice: Double = 0.0,
    val exitPrice: Double = 0.0,
    val stopLoss: Double = 0.0,
    val takeProfit: Double = 0.0,
    val pnlUsd: Double = 0.0,
    val status: PrivateServerOrderStatus = PrivateServerOrderStatus.OPEN,
    val createdAtMs: Long = 0L,
    val closedAtMs: Long = 0L
) {
    fun notionalUsd(): Double {
        if (entryPrice <= 0.0 || quantity <= 0.0) return 0.0
        return entryPrice * quantity
    }

    fun commissionUsd(commissionPercent: Double = StoreConfig.SIMULATOR_COMMISSION_PERCENT): Double {
        if (commissionPercent <= 0.0) return 0.0
        return notionalUsd() * (commissionPercent / 100.0)
    }

    fun grossPnlUsd(currentMarketPrice: Double): Double {
        if (currentMarketPrice <= 0.0 || entryPrice <= 0.0 || quantity <= 0.0) return 0.0
        val diff = currentMarketPrice - entryPrice
        return if (side == PrivateServerSide.BUY) diff * quantity else -diff * quantity
    }

    fun netPnlUsd(
        currentMarketPrice: Double,
        commissionPercent: Double = StoreConfig.SIMULATOR_COMMISSION_PERCENT
    ): Double = grossPnlUsd(currentMarketPrice) - commissionUsd(commissionPercent)

    fun unrealizedPnlUsd(currentMarketPrice: Double): Double {
        return netPnlUsd(currentMarketPrice, StoreConfig.SIMULATOR_COMMISSION_PERCENT)
    }
}

val DEFAULT_PRIVATE_MARKETS = listOf(
    PrivateServerMarket(symbol = "BTC", nameFa = "بیت‌کوین", priceUsd = 92000.0, active = true),
    PrivateServerMarket(symbol = "ETH", nameFa = "اتریوم", priceUsd = 3100.0, active = true),
    PrivateServerMarket(symbol = "BNB", nameFa = "بایننس کوین (BNB)", priceUsd = 640.0, active = true),
    PrivateServerMarket(symbol = "GOLD", nameFa = "طلا", priceUsd = 2650.0, active = true),
    PrivateServerMarket(symbol = "USDT", nameFa = "تتر", priceUsd = 1.0, active = true)
)
