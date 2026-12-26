package com.example.domain

import com.example.data.CapitalProfile
import com.example.data.EmotionState
import com.example.data.TradeDirection
import com.example.data.TradeEntry
import com.example.data.TradeStatus
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

enum class RiskSeverity {
    SAFE, CAUTION, DANGER
}

data class RiskWarning(
    val title: String,
    val detail: String,
    val severity: RiskSeverity
)

data class PositionCalculationResult(
    val isValid: Boolean = false,
    val validationError: String? = null,
    val units: Double = 0.0,
    val positionValue: Double = 0.0,
    val requiredMargin: Double = 0.0,
    val maxRiskAmount: Double = 0.0,
    val targetProfitAmount: Double = 0.0,
    val stopDistancePercent: Double = 0.0,
    val targetDistancePercent: Double = 0.0,
    val riskRewardRatio: Double = 0.0,
    val approxLiquidationPrice: Double? = null,
    val marginExceedsCapital: Boolean = false,
    val verdictLabel: String = "",
    val verdictSeverity: RiskSeverity = RiskSeverity.SAFE,
    val warnings: List<RiskWarning> = emptyList()
)

data class SafetyScoreBreakdown(
    val score: Int,
    val label: String,
    val severity: RiskSeverity,
    val emergencyScore: Int,
    val allocationScore: Int,
    val concentrationScore: Int,
    val disciplineScore: Int,
    val insights: List<RiskWarning>
)

data class SurvivalSimulationResult(
    val equityCurve: List<Double>,
    val initialBalance: Double,
    val finalBalance: Double,
    val netChangePercent: Double,
    val maxDrawdownPercent: Double,
    val maxLosingStreak: Int,
    val wins: Int,
    val losses: Int,
    val expectedRPerTrade: Double,
    val riskOfSevereLoss: Boolean
)

data class JournalStats(
    val totalTrades: Int,
    val openTrades: Int,
    val closedTrades: Int,
    val winningTrades: Int,
    val losingTrades: Int,
    val winRatePercent: Double,
    val netPnL: Double,
    val averageRMultiple: Double,
    val disciplinePercent: Double
)

data class ProJournalMetrics(
    val profitFactor: Double?,
    val grossProfit: Double,
    val grossLoss: Double,
    val expectancyPnL: Double,
    val expectancyR: Double,
    val largestWin: Double,
    val largestLoss: Double,
    val averageWin: Double,
    val averageLoss: Double,
    val maxRealDrawdown: Double,
    val maxRealDrawdownPercent: Double
)

data class DrawdownLimitStatus(
    val dailyPnL: Double,
    val dailyLossPercent: Double,
    val dailyLimitPercent: Double,
    val dailyBreached: Boolean,
    val weeklyPnL: Double,
    val weeklyLossPercent: Double,
    val weeklyLimitPercent: Double,
    val weeklyBreached: Boolean
)

data class EmotionPerformance(
    val emotion: EmotionState,
    val tradeCount: Int,
    val wins: Int,
    val losses: Int,
    val winRatePercent: Double,
    val netPnL: Double
)

object RiskCalculatorEngine {

    fun calculatePosition(
        capital: Double,
        riskPercent: Double,
        entryPrice: Double,
        stopLoss: Double,
        takeProfit: Double,
        direction: TradeDirection,
        leverage: Int,
        minPreferredRR: Double
    ): PositionCalculationResult {
        if (capital <= 0.0) {
            return PositionCalculationResult(validationError = "ابتدا مبلغ سرمایه قابل ریسک را وارد کنید.")
        }
        if (entryPrice <= 0.0 || stopLoss <= 0.0) {
            return PositionCalculationResult(validationError = "قیمت ورود و حد ضرر باید بزرگ‌تر از صفر باشند.")
        }
        val stopDiff = abs(entryPrice - stopLoss)
        if (stopDiff <= 0.0) {
            return PositionCalculationResult(validationError = "حد ضرر نباید برابر با قیمت ورود باشد.")
        }

        if (direction == TradeDirection.LONG && stopLoss >= entryPrice) {
            return PositionCalculationResult(
                validationError = "در معامله خرید (Long)، حد ضرر باید پایین‌تر از قیمت ورود باشد."
            )
        }
        if (direction == TradeDirection.SHORT && stopLoss <= entryPrice) {
            return PositionCalculationResult(
                validationError = "در معامله فروش (Short)، حد ضرر باید بالاتر از قیمت ورود باشد."
            )
        }
        if (takeProfit > 0.0) {
            if (direction == TradeDirection.LONG && takeProfit <= entryPrice) {
                return PositionCalculationResult(
                    validationError = "در معامله خرید (Long)، حد سود باید بالاتر از قیمت ورود باشد."
                )
            }
            if (direction == TradeDirection.SHORT && takeProfit >= entryPrice) {
                return PositionCalculationResult(
                    validationError = "در معامله فروش (Short)، حد سود باید پایین‌تر از قیمت ورود باشد."
                )
            }
        }

        val safeLeverage = leverage.coerceAtLeast(1)
        val clampedRisk = riskPercent.coerceIn(0.1, 100.0)
        val maxRiskAmount = capital * (clampedRisk / 100.0)
        val units = maxRiskAmount / stopDiff
        val positionValue = units * entryPrice
        val requiredMargin = positionValue / safeLeverage
        val stopDistancePct = (stopDiff / entryPrice) * 100.0

        val hasTakeProfit = takeProfit > 0.0
        val targetDiff = if (hasTakeProfit) abs(takeProfit - entryPrice) else 0.0
        val targetDistancePct = if (hasTakeProfit) (targetDiff / entryPrice) * 100.0 else 0.0
        val targetProfitAmount = if (hasTakeProfit) units * targetDiff else 0.0
        val rrRatio = if (hasTakeProfit) targetDiff / stopDiff else 0.0

        val approxLiq: Double? = if (safeLeverage > 1) {
            val factor = (1.0 / safeLeverage) * 0.90
            if (direction == TradeDirection.LONG) {
                (entryPrice * (1.0 - factor)).coerceAtLeast(0.0)
            } else {
                entryPrice * (1.0 + factor)
            }
        } else null

        val marginExceedsCapital = requiredMargin > capital
        val warnings = mutableListOf<RiskWarning>()

        if (clampedRisk > 2.0) {
            warnings.add(
                RiskWarning(
                    title = "درصد ریسک بالا (${NumberFormatUtils.formatDecimal(clampedRisk)}%)",
                    detail = if (clampedRisk >= 5.0)
                        "ریسک بالای ۵٪ در چند ضرر پیاپی بخش بزرگی از سرمایه را نابود می‌کند."
                    else
                        "سرمایه‌گذاران محتاط معمولاً در هر معامله حداکثر ۱ تا ۲ درصد ریسک می‌کنند.",
                    severity = if (clampedRisk >= 5.0) RiskSeverity.DANGER else RiskSeverity.CAUTION
                )
            )
        }

        if (safeLeverage >= 5) {
            warnings.add(
                RiskWarning(
                    title = "هشدار اهرم بالا (${safeLeverage}x)",
                    detail = "اهرم بالا فاصله تا لیکویید شدن را به‌شدت کوتاه می‌کند و نوسان لحظه‌ای می‌تواند کل مارجین را از بین ببرد.",
                    severity = RiskSeverity.DANGER
                )
            )
        } else if (safeLeverage >= 2) {
            warnings.add(
                RiskWarning(
                    title = "معامله دارای اهرم (${safeLeverage}x)",
                    detail = "مطمئن شوید قیمت حد ضرر با فاصله امن از قیمت تقریبی لیکویید شدن قرار دارد.",
                    severity = RiskSeverity.CAUTION
                )
            )
        }

        if (marginExceedsCapital) {
            warnings.add(
                RiskWarning(
                    title = "مارجین موردنیاز بیشتر از سرمایه شماست",
                    detail = "حد ضرر بسیار نزدیک به قیمت ورود است؛ بدون اهرم، برای این حجم سرمایه بیشتری لازم است. می‌توانید حجم یا ریسک را کمتر کنید.",
                    severity = RiskSeverity.CAUTION
                )
            )
        }

        if (hasTakeProfit && rrRatio < minPreferredRR) {
            warnings.add(
                RiskWarning(
                    title = "نسبت سود به ریسک پایین (${NumberFormatUtils.formatDecimal(rrRatio)})",
                    detail = "حداقل هدف تنظیم‌شده شما ${NumberFormatUtils.formatDecimal(minPreferredRR)} است؛ ارزش این ورود را دوباره بررسی کنید.",
                    severity = if (rrRatio < 1.0) RiskSeverity.DANGER else RiskSeverity.CAUTION
                )
            )
        }

        val (verdictLabel, verdictSeverity) = when {
            clampedRisk >= 5.0 || (hasTakeProfit && rrRatio < 1.0) || safeLeverage >= 10 ->
                "پُرریسک — توصیه نمی‌شود" to RiskSeverity.DANGER
            clampedRisk > 2.0 || (hasTakeProfit && rrRatio < minPreferredRR) || marginExceedsCapital || safeLeverage >= 5 ->
                "نیازمند احتیاط بیشتر" to RiskSeverity.CAUTION
            hasTakeProfit && rrRatio >= 2.0 ->
                "ساختار ریسک عالی (≥ 1:2)" to RiskSeverity.SAFE
            else ->
                "کنترل‌شده و قابل بررسی" to RiskSeverity.SAFE
        }

        return PositionCalculationResult(
            isValid = true,
            units = units,
            positionValue = positionValue,
            requiredMargin = requiredMargin,
            maxRiskAmount = maxRiskAmount,
            targetProfitAmount = targetProfitAmount,
            stopDistancePercent = stopDistancePct,
            targetDistancePercent = targetDistancePct,
            riskRewardRatio = rrRatio,
            approxLiquidationPrice = approxLiq,
            marginExceedsCapital = marginExceedsCapital,
            verdictLabel = verdictLabel,
            verdictSeverity = verdictSeverity,
            warnings = warnings
        )
    }

    fun calculateSafetyScore(profile: CapitalProfile, trades: List<TradeEntry>): SafetyScoreBreakdown {
        val insights = mutableListOf<RiskWarning>()
        if (profile.totalCapital <= 0.0) {
            return SafetyScoreBreakdown(
                score = 0,
                label = "در انتظار ثبت سبد سرمایه",
                severity = RiskSeverity.CAUTION,
                emergencyScore = 0,
                allocationScore = 0,
                concentrationScore = 0,
                disciplineScore = 0,
                insights = listOf(
                    RiskWarning(
                        title = "سبد سرمایه خود را تنظیم کنید",
                        detail = "با جدا کردن صندوق اضطراری، دارایی امن و سرمایه قابل ریسک، امتیاز واقعی سپر محافظتی شما محاسبه می‌شود.",
                        severity = RiskSeverity.CAUTION
                    )
                )
            )
        }

        // 1. Emergency Fund Score (0-35)
        val emergencyRatio = profile.emergencyCoverageRatio
        val emergencyScore = when {
            profile.emergencyTarget <= 0.0 && profile.monthlyExpense <= 0.0 -> {
                if (profile.emergencyFund > 0) 20 else 0
            }
            emergencyRatio >= 1.0 -> 35
            emergencyRatio >= 0.7 -> 26
            emergencyRatio >= 0.4 -> 16
            profile.emergencyFund > 0 -> 8
            else -> 0
        }
        if (emergencyScore < 26) {
            insights.add(
                RiskWarning(
                    title = "صندوق اضطراری هنوز تکمیل نیست",
                    detail = "تا زمانی که هزینه ۳ تا ۶ ماه زندگی جدا و امن نشده، ورود سرمایه اصلی به بازارهای پرریسک خطرناک است.",
                    severity = if (emergencyScore <= 8) RiskSeverity.DANGER else RiskSeverity.CAUTION
                )
            )
        }

        // 2. Safe vs Risk Allocation Score (0-30)
        val riskPct = profile.riskAllocationPercent
        val allocationScore = when {
            riskPct <= 15.0 -> 30
            riskPct <= 25.0 -> 24
            riskPct <= 35.0 -> 16
            riskPct <= 50.0 -> 8
            else -> 2
        }
        if (riskPct > 30.0) {
            insights.add(
                RiskWarning(
                    title = "سهم سرمایه پرریسک بالاست (${NumberFormatUtils.formatDecimal(riskPct)}%)",
                    detail = "قرار دادن بیش از ۳۰٪ کل دارایی در بازارهای پرنوسان می‌تواند آرامش مالی و سرمایه زندگی را تهدید کند.",
                    severity = if (riskPct > 50.0) RiskSeverity.DANGER else RiskSeverity.CAUTION
                )
            )
        }

        // 3. Single Asset Concentration (0-15)
        val concPct = profile.largestAssetPercent
        val concentrationScore = when {
            concPct <= 0.0 && profile.riskCapital <= 0.0 -> 15
            concPct <= 20.0 -> 15
            concPct <= 35.0 -> 10
            concPct <= 50.0 -> 5
            else -> 0
        }
        if (concPct > 25.0) {
            insights.add(
                RiskWarning(
                    title = "تمرکز زیاد روی یک دارایی (${NumberFormatUtils.formatDecimal(concPct)}%)",
                    detail = "بهتر است بخش قابل ریسک بین چند دارایی تقسیم شود تا افت یک ارز یا سهم کل سبد را آسیب نزند.",
                    severity = if (concPct > 45.0) RiskSeverity.DANGER else RiskSeverity.CAUTION
                )
            )
        }

        // 4. Trade Discipline Score (0-20)
        val disciplineScore = if (trades.isEmpty()) {
            15 // neutral starting goodwill
        } else {
            val disciplinedCount = trades.count {
                it.checklistScore >= 4 && it.riskPercent <= 2.5 && !it.emotion.isRisky
            }
            ((disciplinedCount.toDouble() / trades.size) * 20.0).toInt().coerceIn(0, 20)
        }
        if (trades.isNotEmpty() && disciplineScore < 12) {
            insights.add(
                RiskWarning(
                    title = "نیاز به پایبندی بیشتر به قوانین ورود",
                    detail = "برخی معاملات ثبت‌شده در ژورنال با ریسک بالا یا در حالت احساسی انجام شده‌اند.",
                    severity = RiskSeverity.CAUTION
                )
            )
        }

        val total = (emergencyScore + allocationScore + concentrationScore + disciplineScore).coerceIn(0, 100)
        val (label, severity) = when {
            total >= 80 -> "حفاظت عالی و متعادل" to RiskSeverity.SAFE
            total >= 55 -> "قابل قبول — نیازمند بهبود" to RiskSeverity.CAUTION
            else -> "در معرض ریسک بالا" to RiskSeverity.DANGER
        }

        return SafetyScoreBreakdown(
            score = total,
            label = label,
            severity = severity,
            emergencyScore = emergencyScore,
            allocationScore = allocationScore,
            concentrationScore = concentrationScore,
            disciplineScore = disciplineScore,
            insights = insights
        )
    }

    fun calculateJournalStats(trades: List<TradeEntry>): JournalStats {
        if (trades.isEmpty()) {
            return JournalStats(0, 0, 0, 0, 0, 0.0, 0.0, 0.0, 0.0)
        }
        val openTrades = trades.count { it.status == TradeStatus.OPEN }
        val closed = trades.filter { it.status != TradeStatus.OPEN }
        val wins = closed.count { it.status == TradeStatus.WIN }
        val losses = closed.count { it.status == TradeStatus.LOSS }
        val winRate = if (wins + losses > 0) (wins.toDouble() / (wins + losses)) * 100.0 else 0.0
        val netPnL = closed.sumOf { it.actualPnL ?: 0.0 }
        val rMultiples = closed.mapNotNull { it.actualRMultiple }
        val avgR = if (rMultiples.isNotEmpty()) rMultiples.average() else 0.0
        val disciplined = trades.count { it.checklistScore >= 4 && !it.emotion.isRisky && it.riskPercent <= 2.5 }
        val disciplinePct = (disciplined.toDouble() / trades.size) * 100.0

        return JournalStats(
            totalTrades = trades.size,
            openTrades = openTrades,
            closedTrades = closed.size,
            winningTrades = wins,
            losingTrades = losses,
            winRatePercent = winRate,
            netPnL = netPnL,
            averageRMultiple = avgR,
            disciplinePercent = disciplinePct
        )
    }

    fun computeTradeExitResult(
        trade: TradeEntry,
        exitPrice: Double
    ): Triple<TradeStatus, Double, Double> {
        val diff = if (trade.direction == TradeDirection.LONG) {
            exitPrice - trade.entryPrice
        } else {
            trade.entryPrice - exitPrice
        }
        val pnl = diff * trade.units
        val rMult = if (trade.riskAmount > 0.0) pnl / trade.riskAmount else 0.0
        val status = when {
            abs(rMult) < 0.05 -> TradeStatus.BREAKEVEN
            pnl > 0.0 -> TradeStatus.WIN
            else -> TradeStatus.LOSS
        }
        return Triple(status, pnl, rMult)
    }

    fun runSurvivalSimulation(
        initialBalance: Double,
        riskPercent: Double,
        winRatePercent: Double,
        riskRewardRatio: Double,
        tradesCount: Int = 30,
        seed: Int = 42
    ): SurvivalSimulationResult {
        val rng = Random(seed)
        val safeInit = initialBalance.coerceAtLeast(100.0)
        val riskFraction = (riskPercent / 100.0).coerceIn(0.002, 0.50)
        val winProb = (winRatePercent / 100.0).coerceIn(0.05, 0.95)
        val rr = riskRewardRatio.coerceIn(0.3, 10.0)

        val curve = mutableListOf(safeInit)
        var balance = safeInit
        var peak = safeInit
        var maxDrawdown = 0.0
        var wins = 0
        var losses = 0
        var currentStreak = 0
        var maxLosingStreak = 0

        repeat(tradesCount) {
            val isWin = rng.nextDouble() < winProb
            val riskAmount = balance * riskFraction
            if (isWin) {
                balance += riskAmount * rr
                wins++
                currentStreak = 0
            } else {
                balance = (balance - riskAmount).coerceAtLeast(0.0)
                losses++
                currentStreak++
                maxLosingStreak = max(maxLosingStreak, currentStreak)
            }
            if (balance > peak) peak = balance
            if (peak > 0.0) {
                val dd = ((peak - balance) / peak) * 100.0
                if (dd > maxDrawdown) maxDrawdown = dd
            }
            curve.add(balance)
        }

        val netPct = ((balance - safeInit) / safeInit) * 100.0
        val expectedR = (winProb * rr) - ((1.0 - winProb) * 1.0)
        val severe = maxDrawdown >= 35.0 || riskPercent >= 5.0

        return SurvivalSimulationResult(
            equityCurve = curve,
            initialBalance = safeInit,
            finalBalance = balance,
            netChangePercent = netPct,
            maxDrawdownPercent = maxDrawdown,
            maxLosingStreak = maxLosingStreak,
            wins = wins,
            losses = losses,
            expectedRPerTrade = expectedR,
            riskOfSevereLoss = severe
        )
    }

    fun calculateDrawdownStatus(
        profile: CapitalProfile,
        trades: List<TradeEntry>,
        nowMs: Long = System.currentTimeMillis()
    ): DrawdownLimitStatus {
        val dayMs = 24L * 60L * 60L * 1000L
        val weekMs = 7L * dayMs
        val closed = trades.filter { it.status != TradeStatus.OPEN && it.actualPnL != null }

        val dailyPnL = closed
            .filter { (it.closedAtMs ?: it.createdAtMs) >= nowMs - dayMs }
            .sumOf { it.actualPnL ?: 0.0 }
        val weeklyPnL = closed
            .filter { (it.closedAtMs ?: it.createdAtMs) >= nowMs - weekMs }
            .sumOf { it.actualPnL ?: 0.0 }

        val base = profile.riskCapital
        val dailyLossPct = if (base > 0.0 && dailyPnL < 0.0) (abs(dailyPnL) / base) * 100.0 else 0.0
        val weeklyLossPct = if (base > 0.0 && weeklyPnL < 0.0) (abs(weeklyPnL) / base) * 100.0 else 0.0

        return DrawdownLimitStatus(
            dailyPnL = dailyPnL,
            dailyLossPercent = dailyLossPct,
            dailyLimitPercent = profile.dailyLossLimitPercent,
            dailyBreached = dailyLossPct >= profile.dailyLossLimitPercent && profile.dailyLossLimitPercent > 0.0,
            weeklyPnL = weeklyPnL,
            weeklyLossPercent = weeklyLossPct,
            weeklyLimitPercent = profile.weeklyLossLimitPercent,
            weeklyBreached = weeklyLossPct >= profile.weeklyLossLimitPercent && profile.weeklyLossLimitPercent > 0.0
        )
    }

    fun calculateEmotionPerformance(trades: List<TradeEntry>): List<EmotionPerformance> {
        val closed = trades.filter { it.status != TradeStatus.OPEN }
        if (closed.isEmpty()) return emptyList()
        return closed
            .groupBy { it.emotion }
            .map { (emotion, list) ->
                val wins = list.count { it.status == TradeStatus.WIN }
                val losses = list.count { it.status == TradeStatus.LOSS }
                val winRate = if (wins + losses > 0) (wins.toDouble() / (wins + losses)) * 100.0 else 0.0
                val netPnL = list.sumOf { it.actualPnL ?: 0.0 }
                EmotionPerformance(
                    emotion = emotion,
                    tradeCount = list.size,
                    wins = wins,
                    losses = losses,
                    winRatePercent = winRate,
                    netPnL = netPnL
                )
            }
            .sortedBy { it.netPnL }
    }

    fun buildRealEquityCurve(trades: List<TradeEntry>, initialBalance: Double): List<Double> {
        val closed = trades
            .filter { it.status != TradeStatus.OPEN && it.actualPnL != null }
            .sortedBy { it.closedAtMs ?: it.createdAtMs }
        if (closed.isEmpty()) return emptyList()
        var current = initialBalance
        val points = mutableListOf(current)
        closed.forEach { t ->
            current += (t.actualPnL ?: 0.0)
            points.add(current)
        }
        return points
    }

    fun calculateRecoveryGainPercent(lossPercent: Double): Double {
        val clamped = lossPercent.coerceIn(0.0, 95.0)
        if (clamped <= 0.0) return 0.0
        return (clamped / (100.0 - clamped)) * 100.0
    }

    fun calculateProMetrics(trades: List<TradeEntry>, initialCapital: Double): ProJournalMetrics {
        val closed = trades
            .filter { it.status != TradeStatus.OPEN && it.actualPnL != null }
            .sortedBy { it.closedAtMs ?: it.createdAtMs }
        if (closed.isEmpty()) {
            return ProJournalMetrics(
                profitFactor = null,
                grossProfit = 0.0,
                grossLoss = 0.0,
                expectancyPnL = 0.0,
                expectancyR = 0.0,
                largestWin = 0.0,
                largestLoss = 0.0,
                averageWin = 0.0,
                averageLoss = 0.0,
                maxRealDrawdown = 0.0,
                maxRealDrawdownPercent = 0.0
            )
        }
        val pnls = closed.map { it.actualPnL ?: 0.0 }
        val wins = pnls.filter { it > 0.0 }
        val losses = pnls.filter { it < 0.0 }
        val grossProfit = wins.sum()
        val grossLoss = abs(losses.sum())
        val profitFactor = when {
            grossLoss > 0.0 -> grossProfit / grossLoss
            grossProfit > 0.0 -> Double.POSITIVE_INFINITY
            else -> null
        }
        val rValues = closed.mapNotNull { it.actualRMultiple }
        val expectancyPnL = pnls.average()
        val expectancyR = if (rValues.isNotEmpty()) rValues.average() else 0.0
        val largestWin = wins.maxOrNull() ?: 0.0
        val largestLoss = losses.minOrNull() ?: 0.0
        val averageWin = if (wins.isNotEmpty()) wins.average() else 0.0
        val averageLoss = if (losses.isNotEmpty()) losses.average() else 0.0

        val startBalance = initialCapital.coerceAtLeast(0.0)
        var equity = startBalance
        var peak = startBalance
        var maxDd = 0.0
        var maxDdPct = 0.0
        pnls.forEach { pnl ->
            equity += pnl
            if (equity > peak) peak = equity
            val dd = (peak - equity).coerceAtLeast(0.0)
            if (dd > maxDd) maxDd = dd
            if (peak > 0.0) {
                val pct = (dd / peak) * 100.0
                if (pct > maxDdPct) maxDdPct = pct
            }
        }

        return ProJournalMetrics(
            profitFactor = profitFactor,
            grossProfit = grossProfit,
            grossLoss = grossLoss,
            expectancyPnL = expectancyPnL,
            expectancyR = expectancyR,
            largestWin = largestWin,
            largestLoss = largestLoss,
            averageWin = averageWin,
            averageLoss = averageLoss,
            maxRealDrawdown = maxDd,
            maxRealDrawdownPercent = maxDdPct
        )
    }
}
