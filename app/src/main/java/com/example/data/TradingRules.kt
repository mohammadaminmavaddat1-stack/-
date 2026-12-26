package com.example.data

import android.content.Context
import com.example.domain.NumberFormatUtils
import com.example.domain.RiskSeverity
import com.example.domain.RiskWarning
import java.util.Calendar

data class TradingRules(
    val enabled: Boolean = true,
    val maxTradesPerDay: Int = 3,
    val maxLeverage: Int = 5,
    val maxRiskPercent: Double = 2.0,
    val tradingHoursEnabled: Boolean = false,
    val allowedStartHour: Int = 8,
    val allowedEndHour: Int = 22
)

class TradingRulesPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "risco_trading_rules",
        Context.MODE_PRIVATE
    )

    fun load(): TradingRules = TradingRules(
        enabled = prefs.getBoolean(KEY_ENABLED, true),
        maxTradesPerDay = prefs.getInt(KEY_MAX_TRADES, 3).coerceIn(1, 100),
        maxLeverage = prefs.getInt(KEY_MAX_LEVERAGE, 5).coerceIn(1, 125),
        maxRiskPercent = prefs.getFloat(KEY_MAX_RISK, 2.0f).toDouble().coerceIn(0.25, 25.0),
        tradingHoursEnabled = prefs.getBoolean(KEY_HOURS_ENABLED, false),
        allowedStartHour = prefs.getInt(KEY_START_HOUR, 8).coerceIn(0, 23),
        allowedEndHour = prefs.getInt(KEY_END_HOUR, 22).coerceIn(0, 23)
    )

    fun save(rules: TradingRules): TradingRules {
        val sanitized = rules.copy(
            maxTradesPerDay = rules.maxTradesPerDay.coerceIn(1, 100),
            maxLeverage = rules.maxLeverage.coerceIn(1, 125),
            maxRiskPercent = rules.maxRiskPercent.coerceIn(0.25, 25.0),
            allowedStartHour = rules.allowedStartHour.coerceIn(0, 23),
            allowedEndHour = rules.allowedEndHour.coerceIn(0, 23)
        )
        prefs.edit()
            .putBoolean(KEY_ENABLED, sanitized.enabled)
            .putInt(KEY_MAX_TRADES, sanitized.maxTradesPerDay)
            .putInt(KEY_MAX_LEVERAGE, sanitized.maxLeverage)
            .putFloat(KEY_MAX_RISK, sanitized.maxRiskPercent.toFloat())
            .putBoolean(KEY_HOURS_ENABLED, sanitized.tradingHoursEnabled)
            .putInt(KEY_START_HOUR, sanitized.allowedStartHour)
            .putInt(KEY_END_HOUR, sanitized.allowedEndHour)
            .apply()
        return sanitized
    }

    private companion object {
        const val KEY_ENABLED = "rules_enabled"
        const val KEY_MAX_TRADES = "max_trades_per_day"
        const val KEY_MAX_LEVERAGE = "max_leverage"
        const val KEY_MAX_RISK = "max_risk_percent"
        const val KEY_HOURS_ENABLED = "trading_hours_enabled"
        const val KEY_START_HOUR = "allowed_start_hour"
        const val KEY_END_HOUR = "allowed_end_hour"
    }
}

object TradingRulesEngine {

    fun countTradesToday(trades: List<TradeEntry>, nowMs: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDayMs = cal.timeInMillis
        return trades.count { it.createdAtMs >= startOfDayMs }
    }

    fun currentHourOfDay(nowMs: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    fun isHourAllowed(currentHour: Int, startHour: Int, endHour: Int): Boolean {
        val h = currentHour.coerceIn(0, 23)
        val s = startHour.coerceIn(0, 23)
        val e = endHour.coerceIn(0, 23)
        return when {
            s == e -> true
            s < e -> h in s until e
            else -> h >= s || h < e
        }
    }

    fun evaluate(
        rules: TradingRules,
        todayTradesCount: Int,
        proposedLeverage: Int,
        proposedRiskPercent: Double,
        currentHour: Int = currentHourOfDay()
    ): List<RiskWarning> {
        if (!rules.enabled) return emptyList()
        val warnings = mutableListOf<RiskWarning>()

        if (todayTradesCount >= rules.maxTradesPerDay) {
            warnings += RiskWarning(
                title = "عبور از سقف تعداد معامله روزانه",
                detail = "امروز $todayTradesCount معامله ثبت کرده‌اید (سقف شخصی شما: ${rules.maxTradesPerDay}). معامله بیشتر ریسک تصمیم هیجانی را بالا می‌برد.",
                severity = RiskSeverity.DANGER
            )
        }

        if (proposedLeverage > rules.maxLeverage) {
            warnings += RiskWarning(
                title = "اهرم بالاتر از قانون شخصی شما",
                detail = "اهرم انتخابی (${proposedLeverage}x) از حداکثر مجاز شخصی (${rules.maxLeverage}x) بیشتر است.",
                severity = RiskSeverity.DANGER
            )
        }

        if (proposedRiskPercent > rules.maxRiskPercent + 0.001) {
            warnings += RiskWarning(
                title = "ریسک بیشتر از سقف شخصی هر معامله",
                detail = "ریسک فعلی (${NumberFormatUtils.formatDecimal(proposedRiskPercent, 2)}%) از سقف شخصی (${NumberFormatUtils.formatDecimal(rules.maxRiskPercent, 2)}%) فراتر رفته است.",
                severity = RiskSeverity.CAUTION
            )
        }

        if (rules.tradingHoursEnabled && !isHourAllowed(currentHour, rules.allowedStartHour, rules.allowedEndHour)) {
            val s = rules.allowedStartHour.toString().padStart(2, '0')
            val e = rules.allowedEndHour.toString().padStart(2, '0')
            warnings += RiskWarning(
                title = "خارج از بازه ساعت مجاز معامله",
                detail = "ساعت فعلی خارج از بازه مجاز شما ($s:00 تا $e:00) است؛ برای حفظ تمرکز صبر کنید.",
                severity = RiskSeverity.CAUTION
            )
        }

        return warnings
    }
}
