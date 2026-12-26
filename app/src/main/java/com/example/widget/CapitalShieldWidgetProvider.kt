package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.LivePriceQuote
import com.example.data.LivePriceService
import com.example.data.LiveUsdtTomanQuote
import com.example.data.PriceAlertAsset
import com.example.domain.NumberFormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CapitalShieldWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_WIDGET_PRICES) {
            val pending = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val prices = LivePriceService.fetchLivePricesUsd().getOrNull().orEmpty()
                    val tmn = LivePriceService.fetchLiveUsdtTomanRate().getOrNull()
                    ShieldWidgetUpdater.cacheAndRefreshLivePrices(context, prices, tmn)
                } finally {
                    pending.finish()
                }
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val views = ShieldWidgetUpdater.buildViews(context)
        appWidgetIds.forEach { widgetId ->
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET_PRICES = "com.example.widget.ACTION_REFRESH_PRICES"
    }
}

object ShieldWidgetUpdater {
    const val PREFS_NAME = "capital_shield_widget_prefs"
    const val KEY_SCORE = "safety_score"
    const val KEY_DAILY_LOSS_PCT = "daily_loss_pct"
    const val KEY_DAILY_LIMIT_PCT = "daily_limit_pct"
    const val KEY_OPEN_COUNT = "open_count"
    const val KEY_BREACHED = "daily_breached"
    const val KEY_SELECTED_ASSETS = "widget_selected_assets"
    const val KEY_PRICE_PREFIX = "widget_price_"
    const val KEY_UPDATED_LABEL = "widget_updated_label"

    fun getSelectedAssets(context: Context): Set<PriceAlertAsset> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getStringSet(KEY_SELECTED_ASSETS, null)
        if (raw.isNullOrEmpty()) {
            return setOf(PriceAlertAsset.USD, PriceAlertAsset.GOLD, PriceAlertAsset.BTC)
        }
        return raw.mapNotNull { name -> PriceAlertAsset.entries.firstOrNull { it.name == name } }
            .toSet()
            .ifEmpty { setOf(PriceAlertAsset.USD, PriceAlertAsset.GOLD, PriceAlertAsset.BTC) }
    }

    fun setSelectedAssets(context: Context, assets: Set<PriceAlertAsset>) {
        val clean = assets.take(3).ifEmpty { listOf(PriceAlertAsset.USD, PriceAlertAsset.GOLD, PriceAlertAsset.BTC) }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putStringSet(KEY_SELECTED_ASSETS, clean.map { it.name }.toSet()).apply()
        refreshAllWidgets(context)
    }

    fun requestPinWidget(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val provider = ComponentName(context, CapitalShieldWidgetProvider::class.java)
        return manager.requestPinAppWidget(provider, null, null)
    }

    fun updateFromState(
        context: Context,
        score: Int,
        dailyLossPercent: Double,
        dailyLimitPercent: Double,
        openTradesCount: Int,
        dailyBreached: Boolean
    ) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putInt(KEY_SCORE, score.coerceIn(0, 100))
            .putFloat(KEY_DAILY_LOSS_PCT, dailyLossPercent.coerceAtLeast(0.0).toFloat())
            .putFloat(KEY_DAILY_LIMIT_PCT, dailyLimitPercent.coerceAtLeast(0.5).toFloat())
            .putInt(KEY_OPEN_COUNT, openTradesCount.coerceAtLeast(0))
            .putBoolean(KEY_BREACHED, dailyBreached)
            .apply()
        refreshAllWidgets(appContext)
    }

    fun cacheAndRefreshLivePrices(
        context: Context,
        prices: List<LivePriceQuote>,
        tomanQuote: LiveUsdtTomanQuote?
    ) {
        if (prices.isEmpty() && tomanQuote == null) return
        val appContext = context.applicationContext
        val editor = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        tomanQuote?.let {
            editor.putString("${KEY_PRICE_PREFIX}USD", "${NumberFormatUtils.formatDecimal(it.priceToman, 0)} ت")
        }
        prices.forEach { q ->
            when (q.symbol) {
                "XAU/USDT" -> editor.putString("${KEY_PRICE_PREFIX}GOLD", "$${NumberFormatUtils.formatPrice(q.priceUsd)}")
                "BTC/USDT" -> editor.putString("${KEY_PRICE_PREFIX}BTC", "$${NumberFormatUtils.formatPrice(q.priceUsd)}")
                "ETH/USDT" -> editor.putString("${KEY_PRICE_PREFIX}ETH", "$${NumberFormatUtils.formatPrice(q.priceUsd)}")
                "BNB/USDT" -> editor.putString("${KEY_PRICE_PREFIX}BNB", "$${NumberFormatUtils.formatPrice(q.priceUsd)}")
                "SOL/USDT" -> editor.putString("${KEY_PRICE_PREFIX}SOL", "$${NumberFormatUtils.formatPrice(q.priceUsd)}")
            }
        }
        editor.putString(KEY_UPDATED_LABEL, NumberFormatUtils.formatTime(System.currentTimeMillis()))
        editor.apply()
        refreshAllWidgets(appContext)
    }

    private fun refreshAllWidgets(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, CapitalShieldWidgetProvider::class.java)
        val ids = manager.getAppWidgetIds(component)
        if (ids.isEmpty()) return
        val views = buildViews(context)
        ids.forEach { id -> manager.updateAppWidget(id, views) }
    }

    internal fun buildViews(context: Context): RemoteViews {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val views = RemoteViews(context.packageName, R.layout.widget_capital_shield)
        val selected = getSelectedAssets(context).toList().take(3)
        val fallbackAssets = listOf(PriceAlertAsset.USD, PriceAlertAsset.GOLD, PriceAlertAsset.BTC)
        val slots = (selected + fallbackAssets).distinct().take(3)

        val valueIds = listOf(R.id.widget_score_value, R.id.widget_daily_loss_value, R.id.widget_open_trades_value)
        val labelIds = listOf(R.id.widget_label_1, R.id.widget_label_2, R.id.widget_label_3)

        slots.forEachIndexed { idx, asset ->
            val shortLabel = when (asset) {
                PriceAlertAsset.USD -> "تتر / دلار"
                PriceAlertAsset.GOLD -> "انس طلا"
                PriceAlertAsset.BTC -> "بیت‌کوین"
                PriceAlertAsset.ETH -> "اتریوم"
                PriceAlertAsset.BNB -> "BNB"
                PriceAlertAsset.SOL -> "سولانا"
            }
            val priceValue = prefs.getString("${KEY_PRICE_PREFIX}${asset.name}", "—") ?: "—"
            views.setTextViewText(labelIds[idx], shortLabel)
            views.setTextViewText(valueIds[idx], priceValue)
            views.setTextColor(valueIds[idx], if (idx == 0) Color.parseColor("#10D98E") else Color.parseColor("#F0F4F7"))
        }

        val updated = prefs.getString(KEY_UPDATED_LABEL, "")
        views.setTextViewText(
            R.id.widget_status_badge,
            if (!updated.isNullOrBlank()) "زنده • $updated" else "بروزرسانی ↻"
        )
        views.setTextColor(R.id.widget_status_badge, Color.parseColor("#10D98E"))

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val launchPi = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, launchPi)

        val refreshIntent = Intent(context, CapitalShieldWidgetProvider::class.java).apply {
            action = CapitalShieldWidgetProvider.ACTION_REFRESH_WIDGET_PRICES
        }
        val refreshPi = PendingIntent.getBroadcast(
            context,
            7,
            refreshIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_status_badge, refreshPi)
        return views
    }
}
