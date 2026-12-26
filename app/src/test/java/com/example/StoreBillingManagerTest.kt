package com.example

import com.example.data.StoreBillingManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreBillingManagerTest {

    @Test
    fun proSkuCatalogIsMonthlyOnlyWithConfiguredPrice() {
        assertEquals(1, StoreBillingManager.PRO_SKUS.size)
        assertEquals("risco_pro_monthly", StoreBillingManager.skuForDuration(30).sku)
        assertEquals(4_950_000L, StoreBillingManager.PRO_MONTHLY_PRICE_TOMAN)
        assertEquals("۴,۹۵۰,۰۰۰ تومان", StoreBillingManager.PRO_MONTHLY_PRICE_LABEL_FA)
    }

    @Test
    fun placeholderKeysAreRejectedAsUnconfigured() {
        assertFalse(
            StoreBillingManager.isConfiguredKey(
                StoreBillingManager.BAZAAR_PLACEHOLDER_KEY,
                StoreBillingManager.BAZAAR_PLACEHOLDER_KEY
            )
        )
        assertFalse(StoreBillingManager.isConfiguredKey("", StoreBillingManager.MYKET_PLACEHOLDER_KEY))
        assertFalse(StoreBillingManager.isConfiguredKey("short_key", StoreBillingManager.MYKET_PLACEHOLDER_KEY))
        assertTrue(
            StoreBillingManager.isConfiguredKey(
                "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA0123456789ABCDEF0123456789ABCDEF",
                StoreBillingManager.BAZAAR_PLACEHOLDER_KEY
            )
        )
    }
}
