package com.example.domain

import com.example.data.TradeDirection
import com.example.data.TradeEntry
import com.example.data.TradeStatus
import kotlin.math.abs

data class FeeImpactResult(
    val totalFeesAmount: Double,
    val grossProfitAmount: Double,
    val netProfitAmount: Double,
    val feeDragPercentOfRisk: Double,
    val trueBreakEvenPrice: Double,
    val netRiskRewardRatio: Double,
    val exchangeFeesAmount: Double = totalFeesAmount,
    val slippageCostAmount: Double = 0.0,
    val fundingCostAmount: Double = 0.0,
    val effectiveStopLossAmount: Double = 0.0
)

data class TakeProfitLevel(
    val label: String,
    val targetPrice: Double,
    val allocationPercent: Double,
    val unitsToClose: Double,
    val expectedProfit: Double,
    val rMultiple: Double
)

data class PartialTakeProfitPlan(
    val levels: List<TakeProfitLevel>,
    val totalExpectedProfit: Double,
    val blendedRR: Double,
    val breakEvenAfterTp1Price: Double
)

data class OpenRiskExposure(
    val openCount: Int,
    val longCount: Int,
    val shortCount: Int,
    val totalOpenRiskAmount: Double,
    val totalOpenRiskPercent: Double,
    val hasCorrelationWarning: Boolean,
    val warningMessage: String?
)

data class DcaStepInput(
    val price: Double,
    val amount: Double
)

data class DcaPlanResult(
    val isValid: Boolean,
    val validationError: String? = null,
    val totalInvested: Double = 0.0,
    val totalUnits: Double = 0.0,
    val averageEntryPrice: Double = 0.0,
    val maxLossAtStop: Double = 0.0,
    val lossPercentFromTotal: Double = 0.0,
    val priceDropPercentToFinalStep: Double = 0.0
)

data class MicroLesson(
    val id: Int,
    val title: String,
    val summary: String,
    val keyRule: String,
    val tag: String
)

enum class MarketCategory(val labelFa: String) {
    CRYPTO("رمزارز"),
    GOLD("طلا"),
    FX("ارز و فارکس"),
    OTHER("سایر دارایی‌ها")
}

data class AssetAllocationItem(
    val key: String,
    val label: String,
    val category: MarketCategory,
    val tradeCount: Int,
    val openCount: Int,
    val totalRiskAmount: Double,
    val sharePercent: Double,
    val isConcentrated: Boolean
)

data class PortfolioConcentrationReport(
    val byMarket: List<AssetAllocationItem>,
    val bySymbol: List<AssetAllocationItem>,
    val totalRiskTracked: Double,
    val hasConcentrationWarning: Boolean,
    val warningMessage: String?
)

object ProToolsEngine {

    /**
     * Exact net-of-cost trade profitability calculator:
     * - Entry & exit exchange fees on actual executed notional
     * - Both-side entry & exit slippage
     * - Optional perpetual futures funding cost/rebate (positive rate => LONG pays SHORT)
     * - Exact multiplicative Break-Even exit price solving Net PnL == 0
     */
    fun calculateFeeImpact(
        direction: TradeDirection,
        entryPrice: Double,
        stopLoss: Double,
        takeProfit: Double,
        units: Double,
        positionValue: Double,
        maxRiskAmount: Double,
        feeRatePercentPerSide: Double,
        slippagePercent: Double,
        fundingRatePercentPer8h: Double = 0.0,
        holdIntervals8h: Int = 0
    ): FeeImpactResult {
        if (entryPrice <= 0.0 || units <= 0.0 || positionValue <= 0.0) {
            return FeeImpactResult(0.0, 0.0, 0.0, 0.0, entryPrice, 0.0)
        }
        val f = (feeRatePercentPerSide / 100.0).coerceIn(0.0, 0.05)
        val s = (slippagePercent / 100.0).coerceIn(0.0, 0.05)
        val fundingRate = (fundingRatePercentPer8h / 100.0).coerceIn(-0.02, 0.02)
        val intervals = holdIntervals8h.coerceIn(0, 1000)

        // Positive funding rate means LONG pays and SHORT receives a rebate.
        val fundingCost = if (direction == TradeDirection.LONG) {
            positionValue * fundingRate * intervals
        } else {
            -positionValue * fundingRate * intervals
        }

        val entryExec = if (direction == TradeDirection.LONG) entryPrice * (1.0 + s) else entryPrice * (1.0 - s)
        val entryNotional = entryExec * units
        val entryFee = entryNotional * f
        val entrySlipCost = abs(entryExec - entryPrice) * units

        val hasTp = takeProfit > 0.0
        val tpExitExec = if (hasTp) {
            if (direction == TradeDirection.LONG) takeProfit * (1.0 - s) else takeProfit * (1.0 + s)
        } else {
            entryPrice
        }
        val exitNotional = if (hasTp) tpExitExec * units else entryPrice * units
        val exitFee = exitNotional * f
        val exitSlipCost = if (hasTp) abs(takeProfit - tpExitExec) * units else abs(entryPrice * s) * units

        val exchangeFees = entryFee + exitFee
        val slippageCost = entrySlipCost + exitSlipCost
        val totalFriction = exchangeFees + slippageCost + fundingCost

        val grossProfit = if (hasTp) {
            if (direction == TradeDirection.LONG) (takeProfit - entryPrice) * units
            else (entryPrice - takeProfit) * units
        } else 0.0

        val netProfit = if (hasTp) {
            if (direction == TradeDirection.LONG) {
                (exitNotional - exitFee) - (entryNotional + entryFee) - fundingCost
            } else {
                (entryNotional - entryFee) - (exitNotional + exitFee) - fundingCost
            }
        } else 0.0

        val effectiveStopLoss = if (stopLoss > 0.0) {
            val slExec = if (direction == TradeDirection.LONG) stopLoss * (1.0 - s) else stopLoss * (1.0 + s)
            val slNotional = slExec * units
            val slFee = slNotional * f
            val rawLoss = if (direction == TradeDirection.LONG) {
                (entryNotional + entryFee) - (slNotional - slFee) + fundingCost
            } else {
                (slNotional + slFee) - (entryNotional - entryFee) + fundingCost
            }
            rawLoss.coerceAtLeast(0.0)
        } else {
            (maxRiskAmount + totalFriction).coerceAtLeast(0.0)
        }

        val feeDragPct = if (maxRiskAmount > 0.0) (totalFriction / maxRiskAmount) * 100.0 else 0.0
        val netRR = if (effectiveStopLoss > 0.0 && hasTp) netProfit / effectiveStopLoss else 0.0

        val trueBreakEven = if (direction == TradeDirection.LONG) {
            val denom = ((1.0 - s) * (1.0 - f)).coerceAtLeast(1e-6)
            ((entryPrice * (1.0 + s) * (1.0 + f)) + (fundingCost / units)) / denom
        } else {
            val denom = ((1.0 + s) * (1.0 + f)).coerceAtLeast(1e-6)
            (((entryPrice * (1.0 - s) * (1.0 - f)) - (fundingCost / units)) / denom).coerceAtLeast(0.0)
        }

        return FeeImpactResult(
            totalFeesAmount = totalFriction,
            grossProfitAmount = grossProfit,
            netProfitAmount = netProfit,
            feeDragPercentOfRisk = feeDragPct,
            trueBreakEvenPrice = trueBreakEven,
            netRiskRewardRatio = netRR,
            exchangeFeesAmount = exchangeFees,
            slippageCostAmount = slippageCost,
            fundingCostAmount = fundingCost,
            effectiveStopLossAmount = effectiveStopLoss
        )
    }

    fun buildPartialTakeProfitPlan(
        direction: TradeDirection,
        entryPrice: Double,
        stopLoss: Double,
        units: Double,
        maxRiskAmount: Double,
        tp1Price: Double,
        tp2Price: Double,
        tp3Price: Double,
        alloc1Pct: Double = 50.0,
        alloc2Pct: Double = 30.0,
        alloc3Pct: Double = 20.0,
        feeRatePercentPerSide: Double = 0.0,
        slippagePercent: Double = 0.0,
        fundingRatePercentPer8h: Double = 0.0,
        holdIntervals8h: Int = 0
    ): PartialTakeProfitPlan? {
        if (entryPrice <= 0.0 || units <= 0.0 || stopLoss <= 0.0) return null
        val stopDiff = abs(entryPrice - stopLoss)
        if (stopDiff <= 0.0) return null

        val specs = listOf(
            Triple("پله اول (TP1)", tp1Price, alloc1Pct),
            Triple("پله دوم (TP2)", tp2Price, alloc2Pct),
            Triple("پله سوم (TP3)", tp3Price, alloc3Pct)
        ).filter { it.second > 0.0 && it.third > 0.0 }

        if (specs.isEmpty()) return null
        val allocSum = specs.sumOf { it.third }.coerceAtLeast(1.0)
        val hasCosts = feeRatePercentPerSide != 0.0 || slippagePercent != 0.0 ||
            (fundingRatePercentPer8h != 0.0 && holdIntervals8h > 0)

        val levels = specs.map { (label, target, alloc) ->
            val normalizedAlloc = (alloc / allocSum) * 100.0
            val closeUnits = units * (normalizedAlloc / 100.0)
            val trancheNotional = entryPrice * closeUnits
            val trancheRisk = maxRiskAmount * (normalizedAlloc / 100.0)
            val signedDiff = if (direction == TradeDirection.LONG) {
                target - entryPrice
            } else {
                entryPrice - target
            }
            val profit = if (hasCosts) {
                calculateFeeImpact(
                    direction = direction,
                    entryPrice = entryPrice,
                    stopLoss = stopLoss,
                    takeProfit = target,
                    units = closeUnits,
                    positionValue = trancheNotional,
                    maxRiskAmount = trancheRisk,
                    feeRatePercentPerSide = feeRatePercentPerSide,
                    slippagePercent = slippagePercent,
                    fundingRatePercentPer8h = fundingRatePercentPer8h,
                    holdIntervals8h = holdIntervals8h
                ).netProfitAmount
            } else {
                signedDiff * closeUnits
            }
            val r = if (maxRiskAmount > 0.0 && hasCosts) {
                profit / trancheRisk.coerceAtLeast(1e-9)
            } else {
                signedDiff / stopDiff
            }
            TakeProfitLevel(
                label = label,
                targetPrice = target,
                allocationPercent = normalizedAlloc,
                unitsToClose = closeUnits,
                expectedProfit = profit,
                rMultiple = r
            )
        }

        val totalProfit = levels.sumOf { it.expectedProfit }
        val blendedRR = if (maxRiskAmount > 0.0) totalProfit / maxRiskAmount else 0.0
        val breakEvenPrice = if (hasCosts) {
            calculateFeeImpact(
                direction = direction,
                entryPrice = entryPrice,
                stopLoss = stopLoss,
                takeProfit = 0.0,
                units = units,
                positionValue = entryPrice * units,
                maxRiskAmount = maxRiskAmount,
                feeRatePercentPerSide = feeRatePercentPerSide,
                slippagePercent = slippagePercent,
                fundingRatePercentPer8h = fundingRatePercentPer8h,
                holdIntervals8h = holdIntervals8h
            ).trueBreakEvenPrice
        } else {
            entryPrice
        }
        return PartialTakeProfitPlan(
            levels = levels,
            totalExpectedProfit = totalProfit,
            blendedRR = blendedRR,
            breakEvenAfterTp1Price = breakEvenPrice
        )
    }

    fun calculateOpenRiskExposure(trades: List<TradeEntry>, riskCapital: Double): OpenRiskExposure {
        val openTrades = trades.filter { it.status == TradeStatus.OPEN }
        if (openTrades.isEmpty()) {
            return OpenRiskExposure(0, 0, 0, 0.0, 0.0, false, null)
        }
        val longCount = openTrades.count { it.direction == TradeDirection.LONG }
        val shortCount = openTrades.count { it.direction == TradeDirection.SHORT }
        val totalRisk = openTrades.sumOf { it.riskAmount }
        val totalRiskPct = if (riskCapital > 0.0) {
            (totalRisk / riskCapital) * 100.0
        } else {
            openTrades.sumOf { it.riskPercent }
        }

        val sameDirection = (longCount >= 2 || shortCount >= 2)
        val highExposure = totalRiskPct >= 5.0
        val warning = when {
            sameDirection && highExposure ->
                "هشدار همبستگی و ریسک بالا: ${openTrades.size} معامله هم‌جهت با مجموع ریسک ${NumberFormatUtils.formatDecimal(totalRiskPct, 1)}% هم‌زمان باز است."
            sameDirection ->
                "توجه به همبستگی: چند معامله در یک جهت باز دارید؛ اگر بازار برگردد، همه با هم ضرر می‌کنند."
            highExposure ->
                "مجموع ریسک معاملات باز شما (${NumberFormatUtils.formatDecimal(totalRiskPct, 1)}%) بالاست؛ پیش از ورود جدید یکی را مدیریت یا ببندید."
            else -> null
        }

        return OpenRiskExposure(
            openCount = openTrades.size,
            longCount = longCount,
            shortCount = shortCount,
            totalOpenRiskAmount = totalRisk,
            totalOpenRiskPercent = totalRiskPct,
            hasCorrelationWarning = warning != null,
            warningMessage = warning
        )
    }

    fun calculateDcaPlan(
        steps: List<DcaStepInput>,
        finalStopLoss: Double
    ): DcaPlanResult {
        val validSteps = steps.filter { it.price > 0.0 && it.amount > 0.0 }
        if (validSteps.isEmpty()) {
            return DcaPlanResult(
                isValid = false,
                validationError = "حداقل قیمت و مبلغ یک پله خرید را وارد کنید."
            )
        }
        val totalInvested = validSteps.sumOf { it.amount }
        val totalUnits = validSteps.sumOf { it.amount / it.price }
        if (totalUnits <= 0.0) {
            return DcaPlanResult(isValid = false, validationError = "مقادیر پله‌ها معتبر نیست.")
        }
        val avgPrice = totalInvested / totalUnits
        val maxLoss = if (finalStopLoss in 0.000001..<avgPrice) {
            (avgPrice - finalStopLoss) * totalUnits
        } else 0.0
        val lossPct = if (totalInvested > 0.0) (maxLoss / totalInvested) * 100.0 else 0.0
        val firstPrice = validSteps.first().price
        val lastPrice = validSteps.last().price
        val dropPct = if (firstPrice > 0.0 && lastPrice < firstPrice) {
            ((firstPrice - lastPrice) / firstPrice) * 100.0
        } else 0.0

        return DcaPlanResult(
            isValid = true,
            totalInvested = totalInvested,
            totalUnits = totalUnits,
            averageEntryPrice = avgPrice,
            maxLossAtStop = maxLoss,
            lossPercentFromTotal = lossPct,
            priceDropPercentToFinalStep = dropPct
        )
    }

    fun classifyMarket(symbol: String): MarketCategory {
        val norm = symbol.uppercase().trim()
        val goldKeywords = listOf("XAU", "GOLD", "PAXG", "PAX-GOLD", "طلا", "سکه", "انس")
        if (goldKeywords.any { it in norm }) return MarketCategory.GOLD

        val cryptoKeywords = listOf(
            "BTC", "ETH", "SOL", "BNB", "XRP", "TON", "ADA", "TRX", "DOGE",
            "DOT", "MATIC", "AVAX", "LINK", "LTC", "USDT", "USDC", "ARB", "OP", "SUI"
        )
        if (cryptoKeywords.any { it in norm }) return MarketCategory.CRYPTO

        val fxKeywords = listOf("EUR/USD", "GBP/USD", "USD/JPY", "USD/CHF", "AUD/USD", "EUR", "GBP", "JPY", "CHF", "FX", "دلار", "یورو", "ارز")
        if (fxKeywords.any { it in norm }) return MarketCategory.FX

        return MarketCategory.OTHER
    }

    fun calculateAssetConcentration(trades: List<TradeEntry>): PortfolioConcentrationReport {
        if (trades.isEmpty()) {
            return PortfolioConcentrationReport(
                byMarket = emptyList(),
                bySymbol = emptyList(),
                totalRiskTracked = 0.0,
                hasConcentrationWarning = false,
                warningMessage = null
            )
        }
        val activePool = trades.filter { it.status == TradeStatus.OPEN }.ifEmpty { trades }
        val totalRisk = activePool.sumOf { it.riskAmount.coerceAtLeast(0.0) }
        val useCountFallback = totalRisk <= 0.0
        val denom = if (useCountFallback) activePool.size.toDouble() else totalRisk

        val byMarket = activePool
            .groupBy { classifyMarket(it.symbol) }
            .map { (cat, list) ->
                val weight = if (useCountFallback) list.size.toDouble() else list.sumOf { it.riskAmount.coerceAtLeast(0.0) }
                val share = if (denom > 0.0) (weight / denom) * 100.0 else 0.0
                AssetAllocationItem(
                    key = cat.name,
                    label = cat.labelFa,
                    category = cat,
                    tradeCount = list.size,
                    openCount = list.count { it.status == TradeStatus.OPEN },
                    totalRiskAmount = list.sumOf { it.riskAmount.coerceAtLeast(0.0) },
                    sharePercent = share,
                    isConcentrated = activePool.size >= 2 && share > 35.0
                )
            }
            .sortedByDescending { it.sharePercent }

        val bySymbol = activePool
            .groupBy { it.symbol.trim().uppercase().ifEmpty { "OTHER" } }
            .map { (sym, list) ->
                val weight = if (useCountFallback) list.size.toDouble() else list.sumOf { it.riskAmount.coerceAtLeast(0.0) }
                val share = if (denom > 0.0) (weight / denom) * 100.0 else 0.0
                AssetAllocationItem(
                    key = sym,
                    label = sym,
                    category = classifyMarket(sym),
                    tradeCount = list.size,
                    openCount = list.count { it.status == TradeStatus.OPEN },
                    totalRiskAmount = list.sumOf { it.riskAmount.coerceAtLeast(0.0) },
                    sharePercent = share,
                    isConcentrated = activePool.size >= 2 && share > 35.0
                )
            }
            .sortedByDescending { it.sharePercent }

        val topSymbol = bySymbol.firstOrNull()
        val concentrated = topSymbol != null && activePool.size >= 2 && topSymbol.sharePercent > 35.0
        val warning = if (concentrated && topSymbol != null) {
            "هشدار تمرکز ریسک: ${NumberFormatUtils.formatDecimal(topSymbol.sharePercent, 0)}% از ریسک شما روی ${topSymbol.label} متمرکز است (توصیه: حداکثر ۳۵٪)."
        } else {
            null
        }

        return PortfolioConcentrationReport(
            byMarket = byMarket,
            bySymbol = bySymbol,
            totalRiskTracked = totalRisk,
            hasConcentrationWarning = concentrated,
            warningMessage = warning
        )
    }

    val microLessons: List<MicroLesson> = listOf(
        MicroLesson(
            id = 1,
            title = "قانون طلایی ۱ تا ۲ درصد",
            summary = "حتی بهترین تحلیلگران هم چندین ضرر پیاپی تجربه می‌کنند. با ریسک ۱٪ در هر معامله، بعد از ۵ باخت پشت سر هم هنوز ۹۵٪ سرمایه شما سالم است.",
            keyRule = "هرگز بیش از ۲٪ سرمایه قابل ریسک را روی یک ایده قفل نکنید.",
            tag = "بقا"
        ),
        MicroLesson(
            id = 2,
            title = "تله بزرگ اهرم (Leverage)",
            summary = "اهرم بالا فقط سود را بزرگ نمی‌کند؛ نوسان معمولی بازار را به لیکویید شدن کامل تبدیل می‌کند. اهرم ۱۰x یعنی فقط ~۹٪ حرکت خلاف جهت کافی است تا همه چیز بسوزد.",
            keyRule = "تا وقتی در حالت بدون اهرم سودآور نیستید، سراغ اهرم نروید.",
            tag = "هشدار"
        ),
        MicroLesson(
            id = 3,
            title = "تفاوت نرخ برد با امید ریاضی",
            summary = "لازم نیست همیشه درست بگویید. با نرخ برد ۴۰٪ و نسبت سود به ریسک ۱:۲.۵، برآیند ریاضی معامله‌ها مثبت است.",
            keyRule = "سودها را مدیریت کنید و ضررها را سریع و کوچک ببندید.",
            tag = "ریاضی"
        ),
        MicroLesson(
            id = 4,
            title = "ریسک پنهان همبستگی",
            summary = "باز کردن هم‌زمان بیت‌کوین، اتریوم و سولانا با ریسک ۲٪، در عمل یعنی ۶٪ ریسک روی یک موج واحد بازار!",
            keyRule = "مجموع ریسک همه معاملات باز را کنترل کنید، نه فقط هر معامله را جدا.",
            tag = "سبد"
        ),
        MicroLesson(
            id = 5,
            title = "قفل ضد معامله انتقامی",
            summary = "خطرناک‌ترین لحظه بعد از یک ضرر سنگین است. مغز می‌خواهد سریع جبران کند، اما تصمیم عجولانه معمولاً ضرر را دو برابر می‌کند.",
            keyRule = "با رسیدن به سقف ضرر روزانه، برنامه را ببندید و استراحت کنید.",
            tag = "روانشناسی"
        ),
        MicroLesson(
            id = 6,
            title = "مرز مقدس سرمایه زندگی",
            summary = "هزینه ۶ ماه زندگی، قسط، درمان یا سرمایه ضروری نباید هیچ‌وقت وارد بازارهای پرنوسان شود.",
            keyRule = "فقط با پولی ریسک کنید که از دست رفتنش زندگی شما را مختل نمی‌کند.",
            tag = "اصول"
        )
    )
}
