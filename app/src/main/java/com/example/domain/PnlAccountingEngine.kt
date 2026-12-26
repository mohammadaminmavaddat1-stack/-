package com.example.domain

import com.example.data.LivePriceQuote
import com.example.data.PrivateServerOrder
import com.example.data.PrivateServerOrderStatus
import com.example.data.PrivateServerSide
import com.example.data.RiscoWalletBalance
import com.example.data.StoreConfig
import kotlin.math.abs

data class SpotHolding(
    val symbol: String,
    val quantity: Double,
    val avgEntryPriceUsd: Double,
    val livePriceUsd: Double,
    val marketValueUsd: Double,
    val unrealizedPnlUsd: Double,
    val unrealizedPnlPercent: Double
)

data class UserPnlSummary(
    val totalWalletUsd: Double,
    val totalWalletToman: Double,
    val spotValueUsd: Double,
    val totalEquityUsd: Double,
    val realizedServerPnlUsd: Double,
    val unrealizedSpotPnlUsd: Double,
    val totalCommissionPaidUsd: Double,
    val journalClosedPnL: Double,
    val journalWinCount: Int,
    val journalLossCount: Int,
    val journalProfitFactor: Double?
) {
    val netServerPnlUsd: Double
        get() = realizedServerPnlUsd + unrealizedSpotPnlUsd
}

object PnlAccountingEngine {

    /**
     * Computes exact spot holdings & unrealized PnL from user's server orders
     * using live prices (falls back to order entry price if live quote unavailable).
     */
    fun computeSpotHoldings(
        orders: List<PrivateServerOrder>,
        livePrices: List<LivePriceQuote>
    ): List<SpotHolding> {
        val activeOrders = orders.filter {
            it.status == PrivateServerOrderStatus.OPEN || it.status == PrivateServerOrderStatus.PENDING_SETTLEMENT
        }
        val grouped = activeOrders.groupBy { it.symbol.uppercase().substringBefore("/") }

        return grouped.mapNotNull { (baseSymbol, list) ->
            var signedQty = 0.0
            var totalCostUsd = 0.0
            list.forEach { order ->
                if (order.side == PrivateServerSide.BUY) {
                    signedQty += order.quantity
                    totalCostUsd += order.quantity * order.entryPrice
                } else {
                    signedQty -= order.quantity
                    totalCostUsd -= order.quantity * order.entryPrice
                }
            }
            if (abs(signedQty) < 1e-8) return@mapNotNull null

            val avgEntry = if (abs(signedQty) > 0.0) {
                abs(totalCostUsd / signedQty)
            } else {
                list.last().entryPrice
            }
            val liveQuote = livePrices.firstOrNull {
                it.symbol.substringBefore("/").equals(baseSymbol, ignoreCase = true) ||
                    (baseSymbol == "XAU" && it.symbol.startsWith("XAU"))
            }
            val livePrice = liveQuote?.priceUsd ?: list.last().entryPrice
            val marketValueUsd = abs(signedQty) * livePrice
            val unrealizedPnlUsd = signedQty * (livePrice - avgEntry)
            val costBasis = abs(signedQty) * avgEntry
            val pnlPct = if (costBasis > 0.0) (unrealizedPnlUsd / costBasis) * 100.0 else 0.0

            SpotHolding(
                symbol = baseSymbol,
                quantity = signedQty,
                avgEntryPriceUsd = avgEntry,
                livePriceUsd = livePrice,
                marketValueUsd = marketValueUsd,
                unrealizedPnlUsd = unrealizedPnlUsd,
                unrealizedPnlPercent = pnlPct
            )
        }.sortedByDescending { it.marketValueUsd }
    }

    fun computeUserPnlSummary(
        walletBalance: RiscoWalletBalance,
        serverOrders: List<PrivateServerOrder>,
        spotHoldings: List<SpotHolding>,
        journalStats: JournalStats,
        journalProMetrics: ProJournalMetrics,
        usdtToTomanRate: Double
    ): UserPnlSummary {
        val settled = serverOrders.filter { it.status == PrivateServerOrderStatus.SETTLED }
        val realizedServerPnl = settled.sumOf { it.pnlUsd }
        val totalCommissionUsd = serverOrders
            .filter { it.status != PrivateServerOrderStatus.CANCELLED }
            .sumOf { it.quantity * it.entryPrice * (StoreConfig.SIMULATOR_COMMISSION_PERCENT / 100.0) }
        val spotValueUsd = spotHoldings.sumOf { it.marketValueUsd }
        val unrealizedSpotPnl = spotHoldings.sumOf { it.unrealizedPnlUsd }
        val tomanInUsd = if (usdtToTomanRate > 0.0) walletBalance.balanceToman / usdtToTomanRate else 0.0
        val totalEquityUsd = walletBalance.balanceUsd + tomanInUsd + spotValueUsd

        return UserPnlSummary(
            totalWalletUsd = walletBalance.balanceUsd,
            totalWalletToman = walletBalance.balanceToman,
            spotValueUsd = spotValueUsd,
            totalEquityUsd = totalEquityUsd,
            realizedServerPnlUsd = realizedServerPnl,
            unrealizedSpotPnlUsd = unrealizedSpotPnl,
            totalCommissionPaidUsd = totalCommissionUsd,
            journalClosedPnL = journalStats.netPnL,
            journalWinCount = journalStats.winningTrades,
            journalLossCount = journalStats.losingTrades,
            journalProfitFactor = journalProMetrics.profitFactor
        )
    }
}
