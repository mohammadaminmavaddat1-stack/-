package com.example.data

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.R
import com.example.domain.NumberFormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

enum class PriceAlertAsset(
    val code: String,
    val labelFa: String,
    val shortFa: String
) {
    GOLD("GOLD", "طلا (انس جهانی)", "طلا"),
    USD("USD", "دلار / تتر (تومان)", "دلار"),
    BTC("BTC", "بیت‌کوین", "بیت‌کوین"),
    ETH("ETH", "اتریوم", "اتریوم"),
    BNB("BNB", "بایننس کوین (BNB)", "BNB"),
    SOL("SOL", "سولانا", "سولانا");

    companion object {
        fun fromCode(code: String): PriceAlertAsset? =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }
}

data class PriceAlertSettings(
    val enabled: Boolean = false,
    val selectedAssets: Set<PriceAlertAsset> = setOf(
        PriceAlertAsset.GOLD,
        PriceAlertAsset.USD,
        PriceAlertAsset.BTC
    ),
    val intervalHours: Int = 3
)

object PriceAlertNotifier {
    const val CHANNEL_ID = "risco_price_alerts"
    private const val PREFS_NAME = "risco_price_alert_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_ASSETS = "assets_csv"
    private const val KEY_INTERVAL_HOURS = "interval_hours"
    private const val ALARM_REQ_CODE = 4401
    private const val NOTIFICATION_ID = 9601
    val INTERVAL_OPTIONS = listOf(1, 3, 6, 12)

    fun loadSettings(context: Context): PriceAlertSettings {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_ENABLED, false)
        val csv = prefs.getString(KEY_ASSETS, null)
        val assets = if (csv.isNullOrBlank()) {
            setOf(PriceAlertAsset.GOLD, PriceAlertAsset.USD, PriceAlertAsset.BTC)
        } else {
            csv.split(",")
                .mapNotNull { PriceAlertAsset.fromCode(it.trim()) }
                .toSet()
                .ifEmpty { setOf(PriceAlertAsset.GOLD, PriceAlertAsset.USD, PriceAlertAsset.BTC) }
        }
        val interval = prefs.getInt(KEY_INTERVAL_HOURS, 3).let {
            if (it in INTERVAL_OPTIONS) it else 3
        }
        return PriceAlertSettings(enabled = enabled, selectedAssets = assets, intervalHours = interval)
    }

    fun saveSettings(context: Context, settings: PriceAlertSettings) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val safeAssets = settings.selectedAssets.ifEmpty { setOf(PriceAlertAsset.BTC) }
        val safeInterval = if (settings.intervalHours in INTERVAL_OPTIONS) settings.intervalHours else 3
        prefs.edit()
            .putBoolean(KEY_ENABLED, settings.enabled)
            .putString(KEY_ASSETS, safeAssets.joinToString(",") { it.code })
            .putInt(KEY_INTERVAL_HOURS, safeInterval)
            .apply()
        if (settings.enabled) {
            scheduleAlerts(context, safeInterval)
        } else {
            cancelAlerts(context)
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "اعلان لحظه‌ای قیمت‌ها (ریسکو)",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "اعلام دوره‌ای قیمت طلا، دلار و رمزارزهای انتخابی شما"
            }
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    fun scheduleAlerts(context: Context, intervalHours: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, PriceAlertReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            ALARM_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val intervalMs = intervalHours.coerceIn(1, 24) * 60L * 60L * 1000L
        val firstTriggerMs = System.currentTimeMillis() + intervalMs
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            firstTriggerMs,
            intervalMs,
            pi
        )
    }

    fun cancelAlerts(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, PriceAlertReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            ALARM_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }

    suspend fun fetchAndShowNow(context: Context): Result<String> {
        ensureChannel(context)
        if (!ShieldNotifier.hasNotificationPermission(context)) {
            return Result.failure(IllegalStateException("مجوز ارسال اعلان فعال نیست."))
        }
        val settings = loadSettings(context)
        val selected = settings.selectedAssets.ifEmpty { setOf(PriceAlertAsset.BTC) }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val needCrypto = selected.any { it != PriceAlertAsset.USD }
        val needUsdt = selected.contains(PriceAlertAsset.USD)

        val cryptoDeferred = if (needCrypto) scope.async { LivePriceService.fetchLivePricesUsd().getOrNull().orEmpty() } else null
        val usdtDeferred = if (needUsdt) scope.async { LivePriceService.fetchLiveUsdtTomanRate().getOrNull() } else null

        val quotes = cryptoDeferred?.await().orEmpty()
        val usdtQuote = usdtDeferred?.await()

        val lines = mutableListOf<String>()
        selected.forEach { asset ->
            when (asset) {
                PriceAlertAsset.USD -> {
                    val tmn = usdtQuote?.priceToman
                    if (tmn != null && tmn > 0.0) {
                        lines.add("دلار/تتر: ${NumberFormatUtils.formatDecimal(tmn, 0)} تومان")
                    }
                }
                PriceAlertAsset.GOLD -> {
                    val q = quotes.firstOrNull { it.symbol.startsWith("XAU", ignoreCase = true) || it.id == "pax-gold" }
                    if (q != null) {
                        lines.add("طلا (انس): ${NumberFormatUtils.formatCurrency(q.priceUsd, CurrencyUnit.USD)}")
                    }
                }
                PriceAlertAsset.BTC -> {
                    val q = quotes.firstOrNull { it.symbol.startsWith("BTC", ignoreCase = true) }
                    if (q != null) {
                        lines.add("بیت‌کوین: ${NumberFormatUtils.formatCurrency(q.priceUsd, CurrencyUnit.USD)}")
                    }
                }
                PriceAlertAsset.ETH -> {
                    val q = quotes.firstOrNull { it.symbol.startsWith("ETH", ignoreCase = true) }
                    if (q != null) {
                        lines.add("اتریوم: ${NumberFormatUtils.formatCurrency(q.priceUsd, CurrencyUnit.USD)}")
                    }
                }
                PriceAlertAsset.BNB -> {
                    val q = quotes.firstOrNull { it.symbol.startsWith("BNB", ignoreCase = true) }
                    if (q != null) {
                        lines.add("BNB: ${NumberFormatUtils.formatCurrency(q.priceUsd, CurrencyUnit.USD)}")
                    }
                }
                PriceAlertAsset.SOL -> {
                    val q = quotes.firstOrNull { it.symbol.startsWith("SOL", ignoreCase = true) }
                    if (q != null) {
                        lines.add("سولانا: ${NumberFormatUtils.formatCurrency(q.priceUsd, CurrencyUnit.USD)}")
                    }
                }
            }
        }

        if (lines.isEmpty()) {
            return Result.failure(IllegalStateException("دریافت قیمت زنده انجام نشد؛ اتصال اینترنت را بررسی کنید."))
        }

        val body = lines.joinToString("\n")
        val title = "گزارش زنده قیمت‌های ریسکو"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(lines.joinToString(" • "))
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        return Result.success(body)
    }
}

class PriceAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (PriceAlertNotifier.loadSettings(appCtx).enabled) {
                    PriceAlertNotifier.fetchAndShowNow(appCtx)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
