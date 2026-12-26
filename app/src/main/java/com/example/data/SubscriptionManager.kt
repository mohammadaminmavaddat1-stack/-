package com.example.data

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val APP_OWNER_EMAIL = "mohammadaminmavaddat1@gmail.com"

enum class AiTier(val labelFa: String) {
    STANDARD("عادی"),
    PRO("تخصصی")
}

data class SubscriptionEntitlementData(
    val tier: AiTier,
    val active: Boolean,
    val source: String,
    val activatedEmail: String,
    val expiresAtMs: Long = 0L
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
        expiresAtMs > 0L && nowMs > expiresAtMs
}

data class ActivationRequestData(
    val uid: String,
    val email: String,
    val planDurationDays: Int,
    val status: String,
    val note: String,
    val updatedAtMs: Long = 0L
)

data class AppUpdateConfigData(
    val latestVersionCode: Int,
    val minVersionCode: Int,
    val latestVersionName: String,
    val message: String,
    val downloadUrl: String
)

data class SubscriptionState(
    val activeTier: AiTier = AiTier.STANDARD,
    val proPreviewEnabled: Boolean = false,
    val standardQueriesToday: Int = 0,
    val proQueriesToday: Int = 0,
    val isOwnerAccount: Boolean = false,
    val isDirectProActive: Boolean = false,
    val isExpired: Boolean = false,
    val expiresAtMs: Long = 0L,
    val accountEmail: String? = null,
    val accountUid: String? = null,
    val cloudChecked: Boolean = false
) {
    val freeDailyLimit: Int
        get() = SubscriptionManager.FREE_DAILY_AI_LIMIT

    val remainingFreeQueriesToday: Int
        get() = if (isDirectProActive) Int.MAX_VALUE
        else (SubscriptionManager.FREE_DAILY_AI_LIMIT - standardQueriesToday).coerceAtLeast(0)

    val isFreeQuotaExhausted: Boolean
        get() = !isDirectProActive && activeTier == AiTier.STANDARD && standardQueriesToday >= SubscriptionManager.FREE_DAILY_AI_LIMIT
}

class SubscriptionManager(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun isVerifiedOwner(email: String?, emailVerified: Boolean): Boolean =
        emailVerified && email?.equals(APP_OWNER_EMAIL, ignoreCase = true) == true

    fun loadState(
        email: String? = null,
        uid: String? = null,
        emailVerified: Boolean = false,
        cloudEntitlement: SubscriptionEntitlementData? = null,
        cloudChecked: Boolean = false
    ): SubscriptionState {
        val today = todayKey()
        val storedDate = prefs.getString(KEY_USAGE_DATE, "") ?: ""
        val standardCount = if (storedDate == today) prefs.getInt(KEY_STD_COUNT, 0) else 0
        val proCount = if (storedDate == today) prefs.getInt(KEY_PRO_COUNT, 0) else 0

        val isOwner = isVerifiedOwner(email, emailVerified)
        val cloudExpired = cloudEntitlement != null && cloudEntitlement.active && cloudEntitlement.isExpired()
        val cloudActive = cloudEntitlement?.active == true &&
            cloudEntitlement.tier == AiTier.PRO &&
            !cloudExpired
        val directActive = isOwner || cloudActive

        val userSelectedStandard = prefs.getBoolean(KEY_USER_FORCED_STD, false)
        val previewEnabled = prefs.getBoolean(KEY_PRO_PREVIEW, false)
        val effectiveTier = when {
            directActive && !userSelectedStandard -> AiTier.PRO
            directActive && userSelectedStandard -> AiTier.STANDARD
            previewEnabled -> AiTier.PRO
            else -> AiTier.STANDARD
        }

        return SubscriptionState(
            activeTier = effectiveTier,
            proPreviewEnabled = previewEnabled,
            standardQueriesToday = standardCount,
            proQueriesToday = proCount,
            isOwnerAccount = isOwner,
            isDirectProActive = directActive,
            isExpired = !isOwner && cloudExpired,
            expiresAtMs = cloudEntitlement?.expiresAtMs ?: 0L,
            accountEmail = email,
            accountUid = uid,
            cloudChecked = cloudChecked
        )
    }

    fun setTierPreference(tier: AiTier, hasDirectPro: Boolean) {
        prefs.edit().apply {
            if (hasDirectPro) {
                putBoolean(KEY_USER_FORCED_STD, tier == AiTier.STANDARD)
            } else {
                putBoolean(KEY_PRO_PREVIEW, tier == AiTier.PRO)
            }
        }.apply()
    }

    fun recordQuery(tier: AiTier) {
        val today = todayKey()
        val storedDate = prefs.getString(KEY_USAGE_DATE, "") ?: ""
        val currentStd = if (storedDate == today) prefs.getInt(KEY_STD_COUNT, 0) else 0
        val currentPro = if (storedDate == today) prefs.getInt(KEY_PRO_COUNT, 0) else 0

        val editor = prefs.edit().putString(KEY_USAGE_DATE, today)
        if (tier == AiTier.PRO) {
            editor.putInt(KEY_STD_COUNT, currentStd)
            editor.putInt(KEY_PRO_COUNT, currentPro + 1)
        } else {
            editor.putInt(KEY_STD_COUNT, currentStd + 1)
            editor.putInt(KEY_PRO_COUNT, currentPro)
        }
        editor.apply()
    }

    companion object {
        const val FREE_DAILY_AI_LIMIT = 20
        private const val PREFS_NAME = "capital_shield_subscription"
        private const val KEY_PRO_PREVIEW = "pro_preview_enabled"
        private const val KEY_USER_FORCED_STD = "user_forced_standard"
        private const val KEY_USAGE_DATE = "usage_date"
        private const val KEY_STD_COUNT = "std_queries_today"
        private const val KEY_PRO_COUNT = "pro_queries_today"
    }
}
