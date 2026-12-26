package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ShieldRepository(
    private val capitalDao: CapitalDao,
    private val tradeDao: TradeDao
) {
    val profileFlow: Flow<CapitalProfile> = capitalDao.observeProfile()
        .map { it ?: CapitalProfile() }

    val tradesFlow: Flow<List<TradeEntry>> = tradeDao.observeAllTrades()

    suspend fun saveProfile(profile: CapitalProfile) {
        capitalDao.upsertProfile(profile.copy(id = 1, updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun addTrade(trade: TradeEntry): Long = tradeDao.insertTrade(trade)

    suspend fun updateTrade(trade: TradeEntry) = tradeDao.updateTrade(trade)

    suspend fun deleteTrade(id: Long) = tradeDao.deleteTradeById(id)

    suspend fun restoreBackup(profile: CapitalProfile, trades: List<TradeEntry>) {
        // Keep current PIN lock untouched if backup doesn't include one
        capitalDao.upsertProfile(profile.copy(id = 1, updatedAtMs = System.currentTimeMillis()))
        tradeDao.clearAllTrades()
        if (trades.isNotEmpty()) {
            tradeDao.insertTrades(trades.map { it.copy(id = 0L) })
        }
    }

    suspend fun clearAllData() {
        tradeDao.clearAllTrades()
        capitalDao.upsertProfile(CapitalProfile())
    }
}
