package com.example

import com.example.data.PrivateServerOrder
import com.example.data.PrivateServerSide
import com.example.data.StoreConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivateServerCommissionTest {

    @Test
    fun storeCompliantModeIsEnabledWithHalfPercentCommission() {
        assertTrue(StoreConfig.STORE_COMPLIANT_MODE)
        assertEquals(0.5, StoreConfig.SIMULATOR_COMMISSION_PERCENT, 0.0001)
    }

    @Test
    fun buyOrderDeductsHalfPercentCommissionOnNotional() {
        val order = PrivateServerOrder(
            orderId = "SRV-TEST-0001",
            symbol = "BTC",
            side = PrivateServerSide.BUY,
            quantity = 0.1,
            entryPrice = 10_000.0
        )
        // Notional = 1,000 USD; 0.5% commission = 5.00 USD
        assertEquals(1_000.0, order.notionalUsd(), 0.0001)
        assertEquals(5.0, order.commissionUsd(), 0.0001)
        // Price moves to 10,500 => gross profit = +50 USD; net profit = +45 USD
        assertEquals(50.0, order.grossPnlUsd(10_500.0), 0.0001)
        assertEquals(45.0, order.netPnlUsd(10_500.0), 0.0001)
    }

    @Test
    fun sellOrderDeductsHalfPercentCommissionOnNotional() {
        val order = PrivateServerOrder(
            orderId = "SRV-TEST-0002",
            symbol = "ETH",
            side = PrivateServerSide.SELL,
            quantity = 2.0,
            entryPrice = 3_000.0
        )
        // Notional = 6,000 USD; 0.5% commission = 30.00 USD
        assertEquals(6_000.0, order.notionalUsd(), 0.0001)
        assertEquals(30.0, order.commissionUsd(), 0.0001)
        // Flat exit => gross 0, net -30 USD
        assertEquals(0.0, order.grossPnlUsd(3_000.0), 0.0001)
        assertEquals(-30.0, order.netPnlUsd(3_000.0), 0.0001)
    }
}
