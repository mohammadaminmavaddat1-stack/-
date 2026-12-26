package com.example

import com.example.data.TradeDirection
import com.example.data.TradeEntry
import com.example.data.TradeStatus
import com.example.data.TradingRules
import com.example.data.TradingRulesEngine
import com.example.domain.DcaStepInput
import com.example.domain.GlobalMarketAnalyzer
import com.example.domain.MarketCandle
import com.example.domain.MarketCategory
import com.example.domain.ProToolsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProToolsEngineTest {

    @Test
    fun calculateFeeImpact_longExactRoundTripAndBreakEvenInvariant() {
        val fee = ProToolsEngine.calculateFeeImpact(
            direction = TradeDirection.LONG,
            entryPrice = 100.0,
            stopLoss = 95.0,
            takeProfit = 110.0,
            units = 10.0,
            positionValue = 1_000.0,
            maxRiskAmount = 50.0,
            feeRatePercentPerSide = 0.1,
            slippagePercent = 0.05
        )
        // entryExec = 100.05 -> notional 1000.5, entryFee 1.0005, entrySlip 0.5
        // exitExec = 109.945 -> notional 1099.45, exitFee 1.09945, exitSlip 0.55
        // totalCost = 1.0005 + 1.09945 + 0.5 + 0.55 = 3.14995
        assertEquals(3.14995, fee.totalFeesAmount, 0.0001)
        assertEquals(2.09995, fee.exchangeFeesAmount, 0.0001)
        assertEquals(1.05, fee.slippageCostAmount, 0.0001)
        assertEquals(96.85005, fee.netProfitAmount, 0.0001)
        assertEquals(fee.grossProfitAmount - fee.totalFeesAmount, fee.netProfitAmount, 0.0001)

        // Verify exact break-even invariant: closing at trueBreakEvenPrice yields netProfit == 0
        val atBreakEven = ProToolsEngine.calculateFeeImpact(
            direction = TradeDirection.LONG,
            entryPrice = 100.0,
            stopLoss = 95.0,
            takeProfit = fee.trueBreakEvenPrice,
            units = 10.0,
            positionValue = 1_000.0,
            maxRiskAmount = 50.0,
            feeRatePercentPerSide = 0.1,
            slippagePercent = 0.05
        )
        assertEquals(0.0, atBreakEven.netProfitAmount, 0.0001)
    }

    @Test
    fun calculateFeeImpact_futuresFundingCostLongVsRebateShort() {
        val longFee = ProToolsEngine.calculateFeeImpact(
            direction = TradeDirection.LONG,
            entryPrice = 100.0,
            stopLoss = 95.0,
            takeProfit = 110.0,
            units = 10.0,
            positionValue = 1_000.0,
            maxRiskAmount = 50.0,
            feeRatePercentPerSide = 0.05,
            slippagePercent = 0.0,
            fundingRatePercentPer8h = 0.01,
            holdIntervals8h = 6
        )
        val shortFee = ProToolsEngine.calculateFeeImpact(
            direction = TradeDirection.SHORT,
            entryPrice = 100.0,
            stopLoss = 105.0,
            takeProfit = 90.0,
            units = 10.0,
            positionValue = 1_000.0,
            maxRiskAmount = 50.0,
            feeRatePercentPerSide = 0.05,
            slippagePercent = 0.0,
            fundingRatePercentPer8h = 0.01,
            holdIntervals8h = 6
        )
        // Positive funding: LONG pays 0.60, SHORT receives -0.60 cost (rebate)
        assertEquals(0.60, longFee.fundingCostAmount, 0.0001)
        assertEquals(-0.60, shortFee.fundingCostAmount, 0.0001)
        assertTrue(longFee.netProfitAmount < shortFee.netProfitAmount)
    }

    @Test
    fun buildPartialTakeProfitPlan_computesBlendedProfitAndR() {
        val plan = ProToolsEngine.buildPartialTakeProfitPlan(
            direction = TradeDirection.LONG,
            entryPrice = 100.0,
            stopLoss = 90.0,
            units = 10.0,
            maxRiskAmount = 100.0,
            tp1Price = 110.0,
            tp2Price = 120.0,
            tp3Price = 130.0
        )
        assertNotNull(plan)
        // 5*10 + 3*20 + 2*30 = 50 + 60 + 60 = 170
        assertEquals(170.0, plan!!.totalExpectedProfit, 0.001)
        assertEquals(1.7, plan.blendedRR, 0.001)
        assertEquals(100.0, plan.breakEvenAfterTp1Price, 0.001)

        val netPlan = ProToolsEngine.buildPartialTakeProfitPlan(
            direction = TradeDirection.LONG,
            entryPrice = 100.0,
            stopLoss = 90.0,
            units = 10.0,
            maxRiskAmount = 100.0,
            tp1Price = 110.0,
            tp2Price = 120.0,
            tp3Price = 130.0,
            feeRatePercentPerSide = 0.1,
            slippagePercent = 0.05
        )
        assertNotNull(netPlan)
        assertTrue(netPlan!!.totalExpectedProfit < plan.totalExpectedProfit)
        assertTrue(netPlan.breakEvenAfterTp1Price > 100.25)
    }

    @Test
    fun globalMarketAnalyzer_detectsUptrendAndComputesIndicators() {
        val candles = (0 until 60).map { i ->
            val close = 100.0 + i * 1.5
            MarketCandle(
                timeMs = 1_700_000_000_000L + i * 3_600_000L,
                open = close - 1.0,
                high = close + 1.2,
                low = close - 1.4,
                close = close,
                volume = 1_000.0
            )
        }
        val snapshot = GlobalMarketAnalyzer.analyze(
            symbol = "BTC/USDT",
            sourceName = "Binance (جهانی)",
            timeframeLabel = "1H",
            candles = candles
        )
        assertNotNull(snapshot)
        assertEquals("صعودی", snapshot!!.trendLabelFa)
        assertNotNull(snapshot.ema20)
        assertNotNull(snapshot.ema50)
        assertTrue(snapshot.ema20!! > snapshot.ema50!!)
        assertTrue((snapshot.rsi14 ?: 0.0) > 70.0)
        assertTrue((snapshot.atrPercent ?: 0.0) > 0.0)
        assertTrue(snapshot.resistanceLevel > snapshot.supportLevel)
    }

    @Test
    fun calculateOpenRiskExposure_flagsCorrelationAndHighRisk() {
        val trades = listOf(
            TradeEntry(
                symbol = "BTC/USDT", directionName = TradeDirection.LONG.name,
                entryPrice = 100.0, stopLoss = 95.0, takeProfit = 115.0,
                positionValue = 2_000.0, units = 20.0, riskAmount = 300.0, riskPercent = 3.0,
                plannedRR = 3.0, statusName = TradeStatus.OPEN.name
            ),
            TradeEntry(
                symbol = "ETH/USDT", directionName = TradeDirection.LONG.name,
                entryPrice = 100.0, stopLoss = 95.0, takeProfit = 115.0,
                positionValue = 2_000.0, units = 20.0, riskAmount = 250.0, riskPercent = 2.5,
                plannedRR = 3.0, statusName = TradeStatus.OPEN.name
            )
        )
        val exposure = ProToolsEngine.calculateOpenRiskExposure(trades, 10_000.0)
        assertEquals(2, exposure.openCount)
        assertEquals(5.5, exposure.totalOpenRiskPercent, 0.001)
        assertTrue(exposure.hasCorrelationWarning)
        assertNotNull(exposure.warningMessage)
    }

    @Test
    fun calculateDcaPlan_computesWeightedAverageEntry() {
        val plan = ProToolsEngine.calculateDcaPlan(
            steps = listOf(
                DcaStepInput(price = 100.0, amount = 100.0), // 1 unit
                DcaStepInput(price = 50.0, amount = 100.0)   // 2 units
            ),
            finalStopLoss = 40.0
        )
        assertTrue(plan.isValid)
        assertEquals(3.0, plan.totalUnits, 0.001)
        assertEquals(200.0, plan.totalInvested, 0.001)
        assertEquals(66.666, plan.averageEntryPrice, 0.01)
        assertEquals(80.0, plan.maxLossAtStop, 0.01)
    }

    @Test
    fun calculateAssetConcentration_classifiesMarketsAndFlagsOver35Percent() {
        val trades = listOf(
            TradeEntry(
                symbol = "BTC/USDT", entryPrice = 90000.0, stopLoss = 88000.0, takeProfit = 95000.0,
                positionValue = 2000.0, units = 0.02, riskAmount = 70.0, riskPercent = 1.4,
                plannedRR = 2.5, statusName = TradeStatus.OPEN.name
            ),
            TradeEntry(
                symbol = "XAU/USD", entryPrice = 2600.0, stopLoss = 2580.0, takeProfit = 2650.0,
                positionValue = 1000.0, units = 0.4, riskAmount = 30.0, riskPercent = 0.6,
                plannedRR = 2.5, statusName = TradeStatus.OPEN.name
            )
        )
        val report = ProToolsEngine.calculateAssetConcentration(trades)
        assertTrue(report.hasConcentrationWarning)
        assertEquals(MarketCategory.CRYPTO, report.byMarket.first().category)
        assertEquals(70.0, report.byMarket.first().sharePercent, 0.01)
        assertEquals(MarketCategory.GOLD, report.byMarket.last().category)
        assertEquals(30.0, report.byMarket.last().sharePercent, 0.01)
    }

    @Test
    fun tradingRulesEngine_flagsDailyCountLeverageRiskAndOutsideHours() {
        val rules = TradingRules(
            enabled = true,
            maxTradesPerDay = 2,
            maxLeverage = 3,
            maxRiskPercent = 1.5,
            tradingHoursEnabled = true,
            allowedStartHour = 9,
            allowedEndHour = 21
        )
        val violations = TradingRulesEngine.evaluate(
            rules = rules,
            todayTradesCount = 2,
            proposedLeverage = 5,
            proposedRiskPercent = 2.5,
            currentHour = 23
        )
        assertEquals(4, violations.size)
        assertTrue(TradingRulesEngine.isHourAllowed(14, 9, 21))
        assertTrue(TradingRulesEngine.isHourAllowed(23, 22, 6))
    }

    @Test
    fun exchangeTradeClient_normalizesSymbolsAndSignsHmacSha256() {
        assertEquals("BTCUSDT", com.example.data.ExchangeTradeClient.normalizeBinanceSymbol("BTC/USDT"))
        assertEquals("PAXGUSDT", com.example.data.ExchangeTradeClient.normalizeBinanceSymbol("XAU/USDT"))
        assertEquals("ETHUSDT", com.example.data.ExchangeTradeClient.normalizeBinanceSymbol("eth"))

        val (src1, dst1) = com.example.data.ExchangeTradeClient.parseNobitexCurrencies("BTC/USDT", "IRT")
        assertEquals("btc", src1)
        assertEquals("rls", dst1)

        val (src2, dst2) = com.example.data.ExchangeTradeClient.parseNobitexCurrencies("ETH/USDT", "USDT")
        assertEquals("eth", src2)
        assertEquals("usdt", dst2)

        // Official RFC 4231 / Binance docs style test vector
        val sig = com.example.data.ExchangeTradeClient.hmacSha256Hex(
            "NhqPtmdSJYdKjVHjA7PZj4Mge3R5YNiP1e3UZjInClVN65XAbvqqM6A7H5fATj0j",
            "symbol=LTCBTC&side=BUY&type=LIMIT&timeInForce=GTC&quantity=1&price=0.1&recvWindow=5000&timestamp=1499827319559"
        )
        assertEquals("c8db56825ae71d6d79447849e617115f4a920fa2acdcab2b053c4b2838bd6b71", sig)
    }
}
