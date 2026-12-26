package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class TradeDirection(val labelFa: String) {
    LONG("خرید (Long)"),
    SHORT("فروش (Short)")
}

enum class TradeStatus(val labelFa: String) {
    OPEN("باز"),
    WIN("سود"),
    LOSS("ضرر"),
    BREAKEVEN("سر‌به‌سر")
}

enum class TradeMode(val labelFa: String) {
    PAPER("تمرینی"),
    REAL("واقعی")
}

enum class EmotionState(val labelFa: String, val isRisky: Boolean) {
    CALM("آرام و منطقی", false),
    CAUTIOUS("محتاط", false),
    FOMO("عجله / جاماندگی", true),
    FEAR("ترس و استرس", true),
    GREED("طمع", true),
    REVENGE("جبران ضرر قبلی", true)
}

enum class CurrencyUnit(val code: String, val symbol: String, val labelFa: String) {
    USD("USD", "$", "دلار ($)"),
    TOMAN("TOMAN", "تومان", "تومان"),
    EUR("EUR", "€", "یورو (€)");

    companion object {
        fun fromCode(code: String): CurrencyUnit =
            entries.firstOrNull { it.code == code } ?: USD
    }
}

@Entity(tableName = "capital_profile")
data class CapitalProfile(
    @PrimaryKey val id: Int = 1,
    val emergencyFund: Double = 0.0,
    val emergencyTarget: Double = 0.0,
    val safeAssets: Double = 0.0,
    val riskCapital: Double = 0.0,
    val monthlyExpense: Double = 0.0,
    val defaultRiskPercent: Double = 1.0,
    val minRiskReward: Double = 1.5,
    val largestAssetPercent: Double = 0.0,
    val currencyCode: String = CurrencyUnit.USD.code,
    val themeModeName: String = "SYSTEM",
    val coolingOffUntilMs: Long = 0L,
    val dailyLossLimitPercent: Double = 3.0,
    val weeklyLossLimitPercent: Double = 6.0,
    val pinLockEnabled: Boolean = false,
    val pinSaltHex: String = "",
    val pinHashHex: String = "",
    val onboardingCompleted: Boolean = false,
    val strictModeEnabled: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val activePortfolio: String = "همه",
    val portfoliosCsv: String = "اصلی,کریپتو,طلا,تمرینی",
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    val portfolioList: List<String>
        get() = portfoliosCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "همه" }
            .distinct()
            .ifEmpty { listOf("اصلی", "کریپتو", "طلا", "تمرینی") }
    val totalCapital: Double
        get() = emergencyFund + safeAssets + riskCapital

    val riskAllocationPercent: Double
        get() = if (totalCapital > 0.0) (riskCapital / totalCapital) * 100.0 else 0.0

    val safeAllocationPercent: Double
        get() = if (totalCapital > 0.0) (safeAssets / totalCapital) * 100.0 else 0.0

    val emergencyAllocationPercent: Double
        get() = if (totalCapital > 0.0) (emergencyFund / totalCapital) * 100.0 else 0.0

    val emergencyCoverageRatio: Double
        get() = when {
            emergencyTarget > 0.0 -> (emergencyFund / emergencyTarget).coerceAtLeast(0.0)
            monthlyExpense > 0.0 -> (emergencyFund / (monthlyExpense * 6.0)).coerceAtLeast(0.0)
            else -> 0.0
        }

    val emergencyMonthsCovered: Double
        get() = if (monthlyExpense > 0.0) emergencyFund / monthlyExpense else 0.0
}

@Entity(tableName = "trade_entries")
data class TradeEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val symbol: String,
    val directionName: String = TradeDirection.LONG.name,
    val modeName: String = TradeMode.PAPER.name,
    val entryPrice: Double,
    val stopLoss: Double,
    val takeProfit: Double,
    val exitPrice: Double? = null,
    val positionValue: Double,
    val units: Double,
    val riskAmount: Double,
    val riskPercent: Double,
    val leverage: Int = 1,
    val plannedRR: Double,
    val actualPnL: Double? = null,
    val actualRMultiple: Double? = null,
    val emotionName: String = EmotionState.CALM.name,
    val checklistScore: Int = 5,
    val statusName: String = TradeStatus.OPEN.name,
    val notes: String = "",
    val portfolioName: String = "اصلی",
    val createdAtMs: Long = System.currentTimeMillis(),
    val closedAtMs: Long? = null
) {
    val direction: TradeDirection
        get() = TradeDirection.entries.firstOrNull { it.name == directionName } ?: TradeDirection.LONG

    val mode: TradeMode
        get() = TradeMode.entries.firstOrNull { it.name == modeName } ?: TradeMode.PAPER

    val emotion: EmotionState
        get() = EmotionState.entries.firstOrNull { it.name == emotionName } ?: EmotionState.CALM

    val status: TradeStatus
        get() = TradeStatus.entries.firstOrNull { it.name == statusName } ?: TradeStatus.OPEN
}
