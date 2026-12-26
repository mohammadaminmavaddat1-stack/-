package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.BuildConfig

enum class IranianStore(
    val code: String,
    val labelFa: String,
    val packageName: String,
    val billingBindAction: String
) {
    CAFE_BAZAAR(
        code = "BAZAAR",
        labelFa = "کافه‌بازار",
        packageName = "com.farsitel.bazaar",
        billingBindAction = "ir.cafebazaar.pardakht.InAppBillingService.BIND"
    ),
    MYKET(
        code = "MYKET",
        labelFa = "مایکت",
        packageName = "ir.mservices.market",
        billingBindAction = "ir.mservices.market.InAppBillingService.BIND"
    )
}

data class StoreProductSku(
    val sku: String,
    val durationDays: Int,
    val titleFa: String,
    val billingType: String
)

data class StoreBillingReadiness(
    val bazaarInstalled: Boolean,
    val myketInstalled: Boolean,
    val bazaarKeyConfigured: Boolean,
    val myketKeyConfigured: Boolean
) {
    val anyStoreInstalled: Boolean get() = bazaarInstalled || myketInstalled
    val anyKeyConfigured: Boolean get() = bazaarKeyConfigured || myketKeyConfigured
}

object StoreBillingManager {
    const val BAZAAR_PLACEHOLDER_KEY = "BAZAAR_RSA_PUBLIC_KEY_PLACEHOLDER"
    const val MYKET_PLACEHOLDER_KEY = "MYKET_RSA_PUBLIC_KEY_PLACEHOLDER"

    const val PRO_MONTHLY_PRICE_TOMAN: Long = 4_950_000L
    const val PRO_MONTHLY_PRICE_LABEL_FA: String = "۴,۹۵۰,۰۰۰ تومان"
    const val PRO_MONTHLY_RAW_AMOUNT: String = "4950000"

    val PRO_SKUS: List<StoreProductSku> = listOf(
        StoreProductSku("risco_pro_monthly", 30, "اشتراک تخصصی ماهانه (۴,۹۵۰,۰۰۰ تومان)", "SUBSCRIPTION")
    )

    fun isConfiguredKey(rawKey: String?, placeholder: String): Boolean {
        val trimmed = rawKey?.trim().orEmpty()
        return trimmed.isNotEmpty() && trimmed != placeholder && trimmed.length >= 64
    }

    fun skuForDuration(durationDays: Int): StoreProductSku {
        return PRO_SKUS.firstOrNull { it.durationDays == durationDays } ?: PRO_SKUS.first()
    }

    fun isStoreInstalled(context: Context, store: IranianStore): Boolean {
        val pm = context.packageManager
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(store.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(store.packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun checkReadiness(context: Context): StoreBillingReadiness {
        return StoreBillingReadiness(
            bazaarInstalled = isStoreInstalled(context, IranianStore.CAFE_BAZAAR),
            myketInstalled = isStoreInstalled(context, IranianStore.MYKET),
            bazaarKeyConfigured = isConfiguredKey(BuildConfig.BAZAAR_RSA_PUBLIC_KEY, BAZAAR_PLACEHOLDER_KEY),
            myketKeyConfigured = isConfiguredKey(BuildConfig.MYKET_RSA_PUBLIC_KEY, MYKET_PLACEHOLDER_KEY)
        )
    }

    fun openStoreListing(context: Context, store: IranianStore): Boolean {
        val appId = context.packageName
        val uri = when (store) {
            IranianStore.CAFE_BAZAAR -> Uri.parse("bazaar://details?id=$appId")
            IranianStore.MYKET -> Uri.parse("myket://details?id=$appId")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage(store.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
