package com.example.data

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.EmotionPerformance
import com.example.domain.JournalStats
import com.example.domain.NumberFormatUtils
import com.example.domain.OpenRiskExposure
import com.example.domain.ProJournalMetrics
import com.example.domain.SafetyScoreBreakdown
import java.io.OutputStream

object PdfReportGenerator {

    fun writeReport(
        context: Context,
        outputStream: OutputStream,
        profile: CapitalProfile,
        safetyScore: SafetyScoreBreakdown,
        stats: JournalStats,
        proMetrics: ProJournalMetrics,
        openRisk: OpenRiskExposure,
        emotionPerformance: List<EmotionPerformance>,
        trades: List<TradeEntry>,
        portfolioLabel: String = profile.activePortfolio
    ) {
        val currency = CurrencyUnit.fromCode(profile.currencyCode)
        val vazirTypeface: Typeface = ResourcesCompat.getFont(context, R.font.vazirmatn)
            ?: Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        val vazirBold: Typeface = Typeface.create(vazirTypeface, Typeface.BOLD)

        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val contentWidth = pageWidth - 88
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        // Matte slate-gray page background
        val bgPaint = Paint().apply { color = Color.parseColor("#EEF1F3") }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bgPaint)

        // Header banner
        val headerPaint = Paint().apply { color = Color.parseColor("#1E2D38") }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 112f, headerPaint)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = vazirBold
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B8CAD6")
            textSize = 10.5f
            typeface = vazirTypeface
        }
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F7F9FA") }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C8D1D8")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E2D38")
            textSize = 12.5f
            typeface = vazirBold
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#232E36")
            textSize = 10f
            typeface = vazirTypeface
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5A6772")
            textSize = 9f
            typeface = vazirTypeface
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4A6F8A")
        }

        drawRtlBlock(canvas, "ریسکو — گزارش ریسک و عملکرد", titlePaint, 44f, 24f, contentWidth)
        drawRtlBlock(
            canvas,
            "تاریخ گزارش: ${NumberFormatUtils.formatDate(System.currentTimeMillis())}   |   سبد فعال: $portfolioLabel   |   ذخیره‌سازی کاملاً محلی",
            subtitlePaint,
            44f,
            58f,
            contentWidth
        )
        drawRtlBlock(
            canvas,
            "ابزار آموزشی و مدیریت ریسک شخصی — هیچ تضمینی برای سود وجود ندارد.",
            subtitlePaint,
            44f,
            78f,
            contentWidth
        )

        // Section 1: Capital Allocation & Safety Score
        var y = 128f
        val box1H = 126f
        drawCard(canvas, 28f, y, pageWidth - 28f, y + box1H, cardPaint, strokePaint)
        canvas.drawRoundRect(RectF(pageWidth - 36f, y + 14f, pageWidth - 32f, y + 32f), 2f, 2f, accentPaint)
        drawRtlBlock(canvas, "۱. تخصیص سرمایه و امتیاز ایمنی", sectionPaint, 44f, y + 12f, contentWidth)
        val colWidth = (contentWidth - 16) / 2
        val rightColX = 44f + colWidth + 16f
        val sec1Right = buildString {
            appendLine("سرمایه کل: ${NumberFormatUtils.formatCurrency(profile.totalCapital, currency)}")
            appendLine("صندوق اضطراری: ${NumberFormatUtils.formatCurrency(profile.emergencyFund, currency)} (${NumberFormatUtils.formatDecimal(profile.emergencyAllocationPercent, 1)}%)")
            appendLine("دارایی امن: ${NumberFormatUtils.formatCurrency(profile.safeAssets, currency)} (${NumberFormatUtils.formatDecimal(profile.safeAllocationPercent, 1)}%)")
            append("سرمایه قابل ریسک: ${NumberFormatUtils.formatCurrency(profile.riskCapital, currency)} (${NumberFormatUtils.formatDecimal(profile.riskAllocationPercent, 1)}%)")
        }
        val sec1Left = buildString {
            appendLine("امتیاز سپر ایمنی: ${safetyScore.score} از ۱۰۰ (${safetyScore.label})")
            appendLine("ریسک باز فعلی: ${openRisk.openCount} معامله (${NumberFormatUtils.formatDecimal(openRisk.totalOpenRiskPercent, 1)}%)")
            appendLine("سقف ضرر روزانه / هفتگی: ${NumberFormatUtils.formatDecimal(profile.dailyLossLimitPercent, 1)}% / ${NumberFormatUtils.formatDecimal(profile.weeklyLossLimitPercent, 1)}%")
            append("حالت سخت‌گیرانه: ${if (profile.strictModeEnabled) "فعال" else "غیرفعال"}")
        }
        drawRtlBlock(canvas, sec1Right, bodyPaint, rightColX, y + 38f, colWidth)
        drawRtlBlock(canvas, sec1Left, bodyPaint, 44f, y + 38f, colWidth)

        // Section 2: Pro Journal Metrics
        y += box1H + 14f
        val box2H = 114f
        drawCard(canvas, 28f, y, pageWidth - 28f, y + box2H, cardPaint, strokePaint)
        canvas.drawRoundRect(RectF(pageWidth - 36f, y + 14f, pageWidth - 32f, y + 32f), 2f, 2f, accentPaint)
        drawRtlBlock(canvas, "۲. آمار و شاخص‌های حرفه‌ای ژورنال", sectionPaint, 44f, y + 12f, contentWidth)
        val pfText = when {
            proMetrics.profitFactor == null -> "—"
            proMetrics.profitFactor.isInfinite() -> "∞"
            else -> NumberFormatUtils.formatDecimal(proMetrics.profitFactor, 2)
        }
        val sec2Right = buildString {
            appendLine("کل معاملات: ${stats.totalTrades} (باز: ${stats.openTrades} | بسته‌شده: ${stats.closedTrades})")
            appendLine("نرخ برد: ${NumberFormatUtils.formatDecimal(stats.winRatePercent, 1)}%   |   انضباط: ${NumberFormatUtils.formatDecimal(stats.disciplinePercent, 1)}%")
            appendLine("سود/زیان خالص بسته‌شده: ${NumberFormatUtils.formatSignedCurrency(stats.netPnL, currency)}")
            append("بیشترین افت واقعی (Max DD): ${NumberFormatUtils.formatDecimal(proMetrics.maxRealDrawdownPercent, 1)}%")
        }
        val sec2Left = buildString {
            appendLine("ضریب سود (Profit Factor): $pfText")
            appendLine("امید ریاضی هر معامله: ${NumberFormatUtils.formatSignedCurrency(proMetrics.expectancyPnL, currency)}")
            appendLine("میانگین سود / ضرر: ${NumberFormatUtils.formatCurrency(proMetrics.averageWin, currency)} / ${NumberFormatUtils.formatCurrency(kotlin.math.abs(proMetrics.averageLoss), currency)}")
            append("بزرگ‌ترین سود / ضرر: ${NumberFormatUtils.formatSignedCurrency(proMetrics.largestWin, currency)} / ${NumberFormatUtils.formatSignedCurrency(proMetrics.largestLoss, currency)}")
        }
        drawRtlBlock(canvas, sec2Right, bodyPaint, rightColX, y + 38f, colWidth)
        drawRtlBlock(canvas, sec2Left, bodyPaint, 44f, y + 38f, colWidth)

        // Section 3: Emotion Impact
        y += box2H + 14f
        val emoCount = emotionPerformance.take(6).size
        val emoBodyH = if (emoCount == 0) 28f else emoCount * 18f + 10f
        val box3H = 44f + emoBodyH
        drawCard(canvas, 28f, y, pageWidth - 28f, y + box3H, cardPaint, strokePaint)
        canvas.drawRoundRect(RectF(pageWidth - 36f, y + 14f, pageWidth - 32f, y + 32f), 2f, 2f, accentPaint)
        drawRtlBlock(canvas, "۳. تحلیل تاثیر احساسات بر نتیجه معاملات", sectionPaint, 44f, y + 12f, contentWidth)
        if (emoCount == 0) {
            drawRtlBlock(canvas, "هنوز معامله بسته‌شده‌ای برای تحلیل احساسات ثبت نشده است.", mutedPaint, 44f, y + 40f, contentWidth)
        } else {
            var ey = y + 38f
            emotionPerformance.take(6).forEach { emo ->
                val line = "${emo.emotion.labelFa}   |   تعداد: ${emo.tradeCount}   |   نرخ برد: ${NumberFormatUtils.formatDecimal(emo.winRatePercent, 0)}%   |   خالص: ${NumberFormatUtils.formatSignedCurrency(emo.netPnL, currency)}"
                drawRtlBlock(canvas, line, bodyPaint, 44f, ey, contentWidth)
                ey += 18f
            }
        }

        // Section 4: Recent Trades
        y += box3H + 14f
        val recent = trades.take(12)
        val remainingH = (pageHeight - y - 34f).coerceAtLeast(100f)
        val desiredH = 62f + recent.size * 22f
        val box4H = desiredH.coerceAtMost(remainingH)
        drawCard(canvas, 28f, y, pageWidth - 28f, y + box4H, cardPaint, strokePaint)
        canvas.drawRoundRect(RectF(pageWidth - 36f, y + 14f, pageWidth - 32f, y + 32f), 2f, 2f, accentPaint)
        drawRtlBlock(canvas, "۴. آخرین معاملات ژورنال (حداکثر ۱۲ معامله)", sectionPaint, 44f, y + 12f, contentWidth)

        if (recent.isEmpty()) {
            drawRtlBlock(canvas, "معامله‌ای در این سبد ثبت نشده است.", mutedPaint, 44f, y + 42f, contentWidth)
        } else {
            var ty = y + 38f
            val rowH = 21f
            recent.forEach { t ->
                if (ty + rowH > y + box4H - 8f) return@forEach
                val pnlStr = t.actualPnL?.let { NumberFormatUtils.formatSignedCurrency(it, currency) } ?: "باز"
                val line = "${t.symbol.take(14)} (${t.portfolioName})  •  ${t.direction.labelFa}  •  ${t.mode.labelFa}  •  ${t.status.labelFa}  •  ریسک ${NumberFormatUtils.formatDecimal(t.riskPercent, 1)}%  •  نتیجه: $pnlStr"
                drawRtlBlock(canvas, line, bodyPaint, 44f, ty, contentWidth)
                ty += rowH
            }
        }

        // Footer
        drawRtlBlock(
            canvas,
            "تولیدشده توسط اپلیکیشن ریسکو — تمام داده‌ها تنها روی دستگاه شما نگهداری می‌شوند.",
            mutedPaint,
            44f,
            pageHeight - 24f,
            contentWidth
        )

        document.finishPage(page)
        document.writeTo(outputStream)
        document.close()
    }

    private fun drawCard(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        fill: Paint,
        stroke: Paint
    ) {
        val rect = RectF(left, top, right, bottom)
        canvas.drawRoundRect(rect, 12f, 12f, fill)
        canvas.drawRoundRect(rect, 12f, 12f, stroke)
    }

    private fun drawRtlBlock(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int
    ): Int {
        val safeWidth = width.coerceAtLeast(24)
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, safeWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(2f, 1.15f)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height
    }
}
