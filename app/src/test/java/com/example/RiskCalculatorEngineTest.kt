package com.example

import com.example.data.CapitalProfile
import com.example.data.TradeDirection
import com.example.data.TradeEntry
import com.example.data.TradeStatus
import com.example.domain.NumberFormatUtils
import com.example.domain.RiskCalculatorEngine
import com.example.domain.RiskSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RiskCalculatorEngineTest {

    @Test
    fun calculatePosition_longSpot_exactSizingAndRR() {
        val result = RiskCalculatorEngine.calculatePosition(
            capital = 10_000.0,
            riskPercent = 1.0,
            entryPrice = 100.0,
            stopLoss = 95.0,
            takeProfit = 115.0,
            direction = TradeDirection.LONG,
            leverage = 1,
            minPreferredRR = 1.5
        )
        assertTrue(result.isValid)
        assertEquals(100.0, result.maxRiskAmount, 0.001)
        assertEquals(20.0, result.units, 0.001)
        assertEquals(2_000.0, result.positionValue, 0.001)
        assertEquals(300.0, result.targetProfitAmount, 0.001)
        assertEquals(3.0, result.riskRewardRatio, 0.001)
        assertEquals(RiskSeverity.SAFE, result.verdictSeverity)
    }

    @Test
    fun calculatePosition_invalidLongStopAboveEntry_returnsError() {
        val result = RiskCalculatorEngine.calculatePosition(
            capital = 5_000.0,
            riskPercent = 1.0,
            entryPrice = 100.0,
            stopLoss = 105.0,
            takeProfit = 120.0,
            direction = TradeDirection.LONG,
            leverage = 1,
            minPreferredRR = 1.5
        )
        assertFalse(result.isValid)
        assertNotNull(result.validationError)
    }

    @Test
    fun calculatePosition_highRiskAndLeverage_flagsDanger() {
        val result = RiskCalculatorEngine.calculatePosition(
            capital = 10_000.0,
            riskPercent = 6.0,
            entryPrice = 50_000.0,
            stopLoss = 48_000.0,
            takeProfit = 51_000.0,
            direction = TradeDirection.LONG,
            leverage = 10,
            minPreferredRR = 1.5
        )
        assertTrue(result.isValid)
        assertEquals(RiskSeverity.DANGER, result.verdictSeverity)
        assertNotNull(result.approxLiquidationPrice)
        assertTrue(result.warnings.isNotEmpty())
    }

    @Test
    fun calculateSafetyScore_balancedPortfolio_scoresHigh() {
        val profile = CapitalProfile(
            emergencyFund = 12_000.0,
            monthlyExpense = 2_000.0,
            safeAssets = 28_000.0,
            riskCapital = 5_000.0,
            largestAssetPercent = 15.0
        )
        val breakdown = RiskCalculatorEngine.calculateSafetyScore(profile, emptyList())
        assertTrue(breakdown.score >= 85)
        assertEquals(RiskSeverity.SAFE, breakdown.severity)
    }

    @Test
    fun computeTradeExitResult_shortWin_computesCorrectPnLAndR() {
        val trade = TradeEntry(
            symbol = "ETH/USDT",
            directionName = TradeDirection.SHORT.name,
            entryPrice = 3_000.0,
            stopLoss = 3_100.0,
            takeProfit = 2_800.0,
            positionValue = 3_000.0,
            units = 1.0,
            riskAmount = 100.0,
            riskPercent = 1.0,
            plannedRR = 2.0
        )
        val (status, pnl, rMultiple) = RiskCalculatorEngine.computeTradeExitResult(trade, 2_800.0)
        assertEquals(TradeStatus.WIN, status)
        assertEquals(200.0, pnl, 0.001)
        assertEquals(2.0, rMultiple, 0.001)
    }

    @Test
    fun survivalSimulation_returnsDeterministicCurve() {
        val sim = RiskCalculatorEngine.runSurvivalSimulation(
            initialBalance = 10_000.0,
            riskPercent = 2.0,
            winRatePercent = 50.0,
            riskRewardRatio = 2.0,
            tradesCount = 30,
            seed = 42
        )
        assertEquals(31, sim.equityCurve.size)
        assertEquals(30, sim.wins + sim.losses)
        assertTrue(sim.maxDrawdownPercent in 0.0..100.0)
    }

    @Test
    fun parseDoubleOrZero_handlesPersianDigitsAndSeparators() {
        assertEquals(12500.5, NumberFormatUtils.parseDoubleOrZero("۱۲٬۵۰۰٫۵"), 0.001)
        assertEquals(4200.0, NumberFormatUtils.parseDoubleOrZero("4,200"), 0.001)
    }

    @Test
    fun recoveryGainPercent_exactAsymmetry() {
        assertEquals(100.0, RiskCalculatorEngine.calculateRecoveryGainPercent(50.0), 0.001)
        assertEquals(42.857, RiskCalculatorEngine.calculateRecoveryGainPercent(30.0), 0.01)
        assertEquals(25.0, RiskCalculatorEngine.calculateRecoveryGainPercent(20.0), 0.001)
    }

    @Test
    fun drawdownStatus_detectsDailyAndWeeklyBreach() {
        val now = 1_700_000_000_000L
        val profile = CapitalProfile(
            riskCapital = 10_000.0,
            dailyLossLimitPercent = 3.0,
            weeklyLossLimitPercent = 6.0
        )
        val trades = listOf(
            TradeEntry(
                symbol = "BTC/USDT",
                entryPrice = 100.0, stopLoss = 95.0, takeProfit = 110.0,
                positionValue = 1_000.0, units = 10.0, riskAmount = 350.0, riskPercent = 3.5,
                plannedRR = 2.0, actualPnL = -350.0, statusName = TradeStatus.LOSS.name,
                closedAtMs = now - 3_600_000L
            ),
            TradeEntry(
                symbol = "ETH/USDT",
                entryPrice = 100.0, stopLoss = 95.0, takeProfit = 110.0,
                positionValue = 1_000.0, units = 10.0, riskAmount = 300.0, riskPercent = 3.0,
                plannedRR = 2.0, actualPnL = -300.0, statusName = TradeStatus.LOSS.name,
                closedAtMs = now - 3L * 24L * 3_600_000L
            )
        )
        val status = RiskCalculatorEngine.calculateDrawdownStatus(profile, trades, now)
        assertTrue(status.dailyBreached)
        assertTrue(status.weeklyBreached)
        assertEquals(3.5, status.dailyLossPercent, 0.001)
        assertEquals(6.5, status.weeklyLossPercent, 0.001)
    }

    @Test
    fun pinSecurityHelper_hashesAndVerifiesCorrectly() {
        val salt = com.example.domain.PinSecurityHelper.generateSaltHex()
        val hash = com.example.domain.PinSecurityHelper.hashPin("4829", salt)
        assertTrue(com.example.domain.PinSecurityHelper.verifyPin("4829", salt, hash))
        assertFalse(com.example.domain.PinSecurityHelper.verifyPin("0000", salt, hash))
    }

    @Test
    fun realEquityCurve_accumulatesChronologically() {
        val trades = listOf(
            TradeEntry(
                symbol = "A", entryPrice = 10.0, stopLoss = 9.0, takeProfit = 12.0,
                positionValue = 100.0, units = 10.0, riskAmount = 10.0, riskPercent = 1.0,
                plannedRR = 2.0, actualPnL = 200.0, statusName = TradeStatus.WIN.name,
                closedAtMs = 2_000L
            ),
            TradeEntry(
                symbol = "B", entryPrice = 10.0, stopLoss = 9.0, takeProfit = 12.0,
                positionValue = 100.0, units = 10.0, riskAmount = 10.0, riskPercent = 1.0,
                plannedRR = 2.0, actualPnL = -50.0, statusName = TradeStatus.LOSS.name,
                closedAtMs = 1_000L
            )
        )
        val curve = RiskCalculatorEngine.buildRealEquityCurve(trades, 1_000.0)
        assertEquals(listOf(1_000.0, 950.0, 1_150.0), curve)
    }

    @Test
    fun calculateProMetrics_computesProfitFactorExpectancyAndMaxDrawdown() {
        val trades = listOf(
            TradeEntry(
                symbol = "BTC", entryPrice = 100.0, stopLoss = 90.0, takeProfit = 120.0,
                positionValue = 1_000.0, units = 10.0, riskAmount = 100.0, riskPercent = 1.0,
                plannedRR = 2.0, actualPnL = 400.0, actualRMultiple = 4.0,
                statusName = TradeStatus.WIN.name, closedAtMs = 1_000L
            ),
            TradeEntry(
                symbol = "ETH", entryPrice = 100.0, stopLoss = 90.0, takeProfit = 120.0,
                positionValue = 1_000.0, units = 10.0, riskAmount = 100.0, riskPercent = 1.0,
                plannedRR = 2.0, actualPnL = -200.0, actualRMultiple = -2.0,
                statusName = TradeStatus.LOSS.name, closedAtMs = 2_000L
            ),
            TradeEntry(
                symbol = "SOL", entryPrice = 100.0, stopLoss = 90.0, takeProfit = 120.0,
                positionValue = 1_000.0, units = 10.0, riskAmount = 100.0, riskPercent = 1.0,
                plannedRR = 2.0, actualPnL = -100.0, actualRMultiple = -1.0,
                statusName = TradeStatus.LOSS.name, closedAtMs = 3_000L
            ),
            TradeEntry(
                symbol = "XAU", entryPrice = 100.0, stopLoss = 90.0, takeProfit = 120.0,
                positionValue = 1_000.0, units = 10.0, riskAmount = 100.0, riskPercent = 1.0,
                plannedRR = 2.0, actualPnL = 200.0, actualRMultiple = 2.0,
                statusName = TradeStatus.WIN.name, closedAtMs = 4_000L
            )
        )
        val m = RiskCalculatorEngine.calculateProMetrics(trades, initialCapital = 1_000.0)
        // grossProfit = 600, grossLoss = 300 -> PF = 2.0
        assertEquals(2.0, m.profitFactor ?: 0.0, 0.001)
        // expectancy = (400 - 200 - 100 + 200) / 4 = 75.0
        assertEquals(75.0, m.expectancyPnL, 0.001)
        assertEquals(0.75, m.expectancyR, 0.001)
        assertEquals(400.0, m.largestWin, 0.001)
        assertEquals(-200.0, m.largestLoss, 0.001)
        assertEquals(300.0, m.averageWin, 0.001)
        assertEquals(-150.0, m.averageLoss, 0.001)
        // Equity: 1000 -> 1400 (peak) -> 1200 -> 1100 (dd=300, 300/1400=21.428%) -> 1300
        assertEquals(300.0, m.maxRealDrawdown, 0.001)
        assertEquals(21.428, m.maxRealDrawdownPercent, 0.01)
    }

    @Test
    fun calculateProMetrics_onlyWins_returnsInfiniteProfitFactor() {
        val trades = listOf(
            TradeEntry(
                symbol = "BTC", entryPrice = 100.0, stopLoss = 95.0, takeProfit = 110.0,
                positionValue = 1_000.0, units = 10.0, riskAmount = 50.0, riskPercent = 0.5,
                plannedRR = 2.0, actualPnL = 100.0, actualRMultiple = 2.0,
                statusName = TradeStatus.WIN.name, closedAtMs = 1_000L
            )
        )
        val m = RiskCalculatorEngine.calculateProMetrics(trades, initialCapital = 1_000.0)
        assertTrue(m.profitFactor?.isInfinite() == true)
    }
}
