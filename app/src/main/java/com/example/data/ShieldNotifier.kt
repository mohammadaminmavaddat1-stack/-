package com.example.data

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R

object ShieldNotifier {
    const val CHANNEL_ID = "capital_shield_reminders"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    private const val COOLING_OFF_REQ_CODE = 4201
    private const val WEEKLY_REVIEW_REQ_CODE = 4202
    private const val DAILY_JOURNAL_REQ_CODE = 4203
    private const val ALERTS_PREFS_NAME = "risco_alerts_prefs"
    private const val KEY_DAILY_JOURNAL_ENABLED = "daily_journal_reminder_enabled"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "یادآورهای ریسکو",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "یادآور پایان قرنطینه تصمیم و بررسی هفتگی ژورنال معاملات"
            }
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showNotification(context: Context, id: Int, title: String, body: String) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    fun scheduleCoolingOffReminder(context: Context, triggerAtMs: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ShieldReminderReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, "پایان قرنطینه ۲۴ ساعته تصمیم")
            putExtra(EXTRA_BODY, "الان با آرامش بیشتر می‌توانید دوباره چک‌لیست و نسبت سود به ریسک را بررسی کنید.")
        }
        val pi = PendingIntent.getBroadcast(
            context,
            COOLING_OFF_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
    }

    fun cancelCoolingOffReminder(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ShieldReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            COOLING_OFF_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }

    fun scheduleWeeklyReviewReminder(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ShieldReminderReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, "مرور هفتگی ژورنال ریسکو")
            putExtra(EXTRA_BODY, "معاملات باز و تحلیل احساسات هفته گذشته را بررسی کنید تا انضباط شما حفظ شود.")
        }
        val pi = PendingIntent.getBroadcast(
            context,
            WEEKLY_REVIEW_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val nextWeek = System.currentTimeMillis() + 7L * 24L * 60L * 60L * 1000L
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextWeek, pi)
    }

    fun isDailyJournalReminderEnabled(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(ALERTS_PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_DAILY_JOURNAL_ENABLED, false)
    }

    fun setDailyJournalReminder(context: Context, enabled: Boolean, hourOfDay: Int = 21) {
        val prefs = context.applicationContext.getSharedPreferences(ALERTS_PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_DAILY_JOURNAL_ENABLED, enabled).apply()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ShieldReminderReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, "یادآور شبانه ژورنال ریسکو")
            putExtra(EXTRA_BODY, "معاملات امروز و وضعیت احساسی خود را ثبت کنید تا تحلیل‌ها دقیق بمانند.")
        }
        val pi = PendingIntent.getBroadcast(
            context,
            DAILY_JOURNAL_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (!enabled) {
            alarmManager.cancel(pi)
            return
        }
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, hourOfDay.coerceIn(8, 23))
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(java.util.Calendar.DAY_OF_YEAR, 1)
            }
        }
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pi
        )
    }

    fun maybeNotifyDrawdownAlert(
        context: Context,
        dailyLossPercent: Double,
        dailyLimitPercent: Double,
        dailyBreached: Boolean
    ) {
        if (dailyLimitPercent <= 0.0) return
        val prefs = context.applicationContext.getSharedPreferences(ALERTS_PREFS_NAME, Context.MODE_PRIVATE)
        val today = com.example.domain.PersianDateUtils.formatDateCompactShamsi(System.currentTimeMillis())
        when {
            dailyBreached -> {
                val key = "breach_$today"
                if (!prefs.getBoolean(key, false)) {
                    prefs.edit().putBoolean(key, true).apply()
                    showNotification(
                        context = context,
                        id = 9102,
                        title = "هشدار جدی: سقف ضرر روزانه پر شد",
                        body = "ضرر امروز به سقف مجاز رسیده است. برای حفظ سرمایه، امروز از معامله جدید خودداری کنید."
                    )
                }
            }
            dailyLossPercent >= dailyLimitPercent * 0.8 -> {
                val key = "near_$today"
                if (!prefs.getBoolean(key, false)) {
                    prefs.edit().putBoolean(key, true).apply()
                    showNotification(
                        context = context,
                        id = 9101,
                        title = "هشدار هوشمند ریسکو: نزدیک به سقف ضرر",
                        body = "بیش از ۸۰٪ از سقف ضرر روزانه مصرف شده است؛ حجم معامله بعدی را کاهش دهید یا متوقف شوید."
                    )
                }
            }
        }
    }

    fun notifyProActivated(context: Context, expiryLabel: String?) {
        val body = if (!expiryLabel.isNullOrBlank()) {
            "نسخه تخصصی (Pro) روی حساب شما فعال شد. اعتبار تا: $expiryLabel"
        } else {
            "نسخه تخصصی (Pro) به‌صورت مستقیم روی حساب شما فعال شد."
        }
        showNotification(
            context = context,
            id = 9201,
            title = "اشتراک تخصصی ریسکو فعال شد",
            body = body
        )
    }

    fun notifyWalletStatusChanged(
        context: Context,
        trackingCode: String,
        typeLabelFa: String,
        amountLabel: String,
        approved: Boolean
    ) {
        val title = if (approved) {
            "$typeLabelFa کیف پول ریسکو تأیید شد"
        } else {
            "درخواست $typeLabelFa کیف پول رد شد"
        }
        val body = if (approved) {
            "مبلغ $amountLabel (کد رهگیری: $trackingCode) تأیید و روی موجودی کیف پول شما اعمال شد."
        } else {
            "درخواست $typeLabelFa به مبلغ $amountLabel (کد رهگیری: $trackingCode) رد شد. برای پیگیری از کد رهگیری استفاده کنید."
        }
        showNotification(
            context = context,
            id = 9300 + (trackingCode.hashCode() and 0x7FF),
            title = title,
            body = body
        )
    }

    fun notifyOwnerNewWalletRequest(
        context: Context,
        trackingCode: String,
        typeLabelFa: String,
        amountLabel: String,
        userLabel: String
    ) {
        showNotification(
            context = context,
            id = 9500 + (trackingCode.hashCode() and 0x3FF),
            title = "درخواست جدید $typeLabelFa در کیف پول",
            body = "مبلغ $amountLabel از $userLabel • کد رهگیری: $trackingCode"
        )
    }
}

class ShieldReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(ShieldNotifier.EXTRA_TITLE) ?: "یادآور ریسکو"
        val body = intent.getStringExtra(ShieldNotifier.EXTRA_BODY) ?: "وضعیت مدیریت ریسک و معاملات باز خود را بررسی کنید."
        ShieldNotifier.showNotification(context, (System.currentTimeMillis() % 10000).toInt(), title, body)
    }
}
