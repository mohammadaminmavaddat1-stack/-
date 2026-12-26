package com.example.data

import androidx.annotation.Keep

enum class CryptoDepositNetwork(
    val code: String,
    val labelFa: String,
    val shortLabel: String,
    val uriScheme: String
) {
    BNB_BEP20("BNB_BEP20", "BNB (شبکه BEP-20)", "BNB BEP20", "bnb"),
    USDT_BEP20("USDT_BEP20", "تتر USDT (شبکه BEP-20)", "USDT BEP20", "ethereum"),
    USDT_TRC20("USDT_TRC20", "تتر USDT (شبکه TRC-20)", "USDT TRC20", "tron"),
    BTC("BTC", "بیت‌کوین (BTC)", "BTC", "bitcoin");

    fun addressFrom(config: CryptoWalletConfig): String = when (this) {
        BNB_BEP20 -> config.bnbBep20Address
        USDT_BEP20 -> config.usdtBep20Address
        USDT_TRC20 -> config.usdtTrc20Address
        BTC -> config.btcAddress
    }.trim()
}

@Keep
data class CryptoWalletConfig(
    val bnbBep20Address: String = "",
    val usdtBep20Address: String = "",
    val usdtTrc20Address: String = "",
    val btcAddress: String = "",
    val updatedAtMs: Long = 0L
)
