package com.example.data

import androidx.annotation.Keep

enum class WalletRequestType(val code: String, val labelFa: String) {
    DEPOSIT("DEPOSIT", "واریز"),
    WITHDRAW("WITHDRAW", "برداشت");

    companion object {
        fun fromCode(code: String?): WalletRequestType =
            entries.firstOrNull { it.code == code } ?: DEPOSIT
    }
}

enum class WalletCurrency(val code: String, val labelFa: String, val symbol: String) {
    TOMAN("TOMAN", "تومان", "تومان"),
    USD("USD", "دلار", "$");

    companion object {
        fun fromCode(code: String?): WalletCurrency =
            entries.firstOrNull { it.code == code } ?: TOMAN
    }
}

enum class WalletRequestStatus(val code: String, val labelFa: String) {
    PENDING("PENDING", "در انتظار تأیید"),
    APPROVED("APPROVED", "تأیید و اعمال شد"),
    REJECTED("REJECTED", "رد شد");

    companion object {
        fun fromCode(code: String?): WalletRequestStatus =
            entries.firstOrNull { it.code == code } ?: PENDING
    }
}

@Keep
data class RiscoWalletBalance(
    val balanceUsd: Double = 0.0,
    val balanceToman: Double = 0.0,
    val updatedAtMs: Long = 0L
)

@Keep
data class WalletTransactionRequest(
    val requestId: String = "",
    val uid: String = "",
    val email: String = "",
    val type: WalletRequestType = WalletRequestType.DEPOSIT,
    val currency: WalletCurrency = WalletCurrency.TOMAN,
    val amount: Double = 0.0,
    val trackingOrDestination: String = "",
    val note: String = "",
    val status: WalletRequestStatus = WalletRequestStatus.PENDING,
    val ownerNote: String = "",
    val createdAtMs: Long = 0L
) {
    val displayTrackingCode: String
        get() = when {
            requestId.startsWith("RSC-") -> requestId
            requestId.isNotBlank() -> "RSC-${requestId.takeLast(8).uppercase()}"
            else -> "RSC-0000"
        }
}
