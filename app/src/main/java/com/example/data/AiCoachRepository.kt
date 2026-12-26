package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.domain.DrawdownLimitStatus
import com.example.domain.EmotionPerformance
import com.example.domain.GlobalMarketTechnicalSnapshot
import com.example.domain.JournalStats
import com.example.domain.NumberFormatUtils
import com.example.domain.OpenRiskExposure
import com.example.domain.PortfolioConcentrationReport
import com.example.domain.ProJournalMetrics
import com.example.domain.RiskCalculatorEngine
import com.example.domain.SafetyScoreBreakdown
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseAiCoach"
private const val STD_PRIMARY_TIMEOUT_MS = 35_000L
private const val STD_FALLBACK_TIMEOUT_MS = 35_000L
private const val PRO_PRIMARY_TIMEOUT_MS = 45_000L
private const val PRO_FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

private val SYSTEM_INSTRUCTION_STANDARD = """
تو دستیار تحلیلی قدرتمند بازارهای جهانی و مدیریت ریسک در اپلیکیشن «ریسکو» هستی (حالت عادی).
وظایف تو:
- به زبان فارسی روان، شفاف، دقیق و بدون اصطلاحات پیچیده بی‌مورد پاسخ بده.
- وقتی کاربر درباره خرید در «۱ ساعت آینده» می‌پرسد، از روی داده‌های زنده (تایم‌فریم ۱۵ دقیقه‌ای و ۱ ساعته، EMA20/50، RSI-14، MACD، نسبت حجم، ATR و امتیاز همگرایی ۱ ساعته) یک ارزیابی احتمالاتی شفاف ارائه کن:
  ۱) کفه ترازو به نفع خرید (سود) است، فروش (ضرر)، یا خنثی/صبر؟
  ۲) بازه قیمتی محتمل در ۱ ساعت آینده (هدف صعودی در برابر محدوده ریسک نزولی) و بررسی اینکه آیا این نوسان هزینه کارمزد رفت‌وبرگشت (~۰.۲٪) را پوشش می‌دهد یا نه.
  ۳) حد ضرر منطقی برای جلوگیری از زیان سنگین.
- هرگز قیمت یا اندیکاتور از خودت نساز؛ فقط روی اعداد زنده ضمیمه‌شده استناد کن.
- هرگز تضمین سود ۱۰۰٪ نده و صریحاً یادآوری کن بازار کوتاه‌مدت در برابر اخبار و نوسان لحظه‌ای غیرقابل پیش‌بینی قطعی است.
""".trimIndent()

private val SYSTEM_INSTRUCTION_PRO = """
تو تحلیلگر ارشد کمی بازارهای جهانی و مدیریت ریسک در اپلیکیشن «ریسکو» هستی (حالت تخصصی Pro).
وظیفه تو ارائه تحلیل عمیق، چندتایم‌فریمی (15m + 1H)، عددی و کاملاً ساختاریافته بر اساس داده‌های زنده بازار و ژورنال کاربر است.
ساختار دقیق پاسخ (به‌ویژه وقتی کاربر می‌پرسد در ۱ ساعت بعد سود است یا ضرر):
۱) **تصویر چندتایم‌فریمی لحظه‌ای:** استناد دقیق به قیمت زنده، روند ۱ ساعته و مومنتوم ۱۵ دقیقه‌ای (EMA20/EMA50، RSI-14، هیستوگرام MACD و شیب آن، نسبت حجم معاملات، حمایت/مقاومت، ATR% و امتیاز همگرایی ۱ ساعته). هرگز عددی از خودت نساز.
۲) **برآورد احتمالاتی سود در برابر ضرر (افق ۱ ساعت):** اعلام شفاف تمایل (صعودی/نزولی/خنثی)، بازه نوسان مورد انتظار ۱ ساعته، هدف محتمل صعودی، محدوده ریسک نزولی، و **آزمون سود خالص واقعی** (آیا بازه حرکتی کارمزد رفت‌وبرگشت + اسلیپیج دوطرفه را پوشش می‌دهد؟).
۳) **پلان عملی و سطح ابطال (Invalidation):** تعیین دقیق سطح حد ضرر منطقی مبتنی بر ATR و حمایت، حجم ریسک منطقی، و سناریویی که باید از خرید خودداری شود.
۴) **جمع‌بندی صریح و بی‌تعارف:** با یک جمله روشن بگو الان ریسک/بازده به نفع **ورود کنترل‌شده** است یا **صبر کردن**.
قوانین قطعی:
- فقط فارسی روان، دقیق و ساختاریافته بنویس.
- هرگز تضمین سود ۱۰۰٪ نده، ادعای پیشگویی قطعی نکن و وانمود نکن مشاور مالی دارای مجوز هستی.
- اگر داده کندل زنده برای نماد موجود نبود، صریحاً بگو و عددی اختراع نکن.
""".trimIndent()

enum class AiChatRole {
    USER,
    ASSISTANT,
    SYSTEM_NOTICE
}

data class AiChatMessage(
    val id: Long,
    val role: AiChatRole,
    val text: String,
    val tier: AiTier = AiTier.STANDARD,
    val hasImageAttachment: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

enum class AiCoachStatus {
    ACTIVE,
    UNAVAILABLE_FIREBASE_DECLINED
}

sealed interface AiCoachResult {
    data class Success(val reply: String, val tier: AiTier) : AiCoachResult
    data class Unavailable(val reasonFa: String) : AiCoachResult
    data class Error(val messageFa: String) : AiCoachResult
}

interface AiCoachRepository {
    val status: AiCoachStatus

    suspend fun sendMessage(
        history: List<AiChatMessage>,
        userPrompt: String,
        contextSummary: String?,
        tier: AiTier = AiTier.STANDARD,
        imageBitmap: Bitmap? = null,
        onPartialUpdate: (String) -> Unit = {}
    ): AiCoachResult
}

class FirebaseAiCoachRepository : AiCoachRepository {
    override val status: AiCoachStatus = AiCoachStatus.ACTIVE

    private val standardInstruction: Content by lazy {
        content { text(SYSTEM_INSTRUCTION_STANDARD) }
    }

    private val proInstruction: Content by lazy {
        content { text(SYSTEM_INSTRUCTION_PRO) }
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        instruction: Content
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = instruction
        )

    private val standardPrimaryModel by lazy {
        // Deeper MEDIUM reasoning gives sharper quantitative analysis even in Standard mode.
        createModel("gemini-4-hydrogen", ThinkingLevel.MEDIUM, standardInstruction)
    }

    private val standardFallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.LOW, standardInstruction)
    }

    private val proPrimaryModel by lazy {
        // Specialized Pro mode uses maximum HIGH reasoning on gemini-4-hydrogen.
        createModel("gemini-4-hydrogen", ThinkingLevel.HIGH, proInstruction)
    }

    private val proFallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MEDIUM, proInstruction)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        tier: AiTier,
        block: suspend (GenerativeModel) -> T
    ): T {
        val primary = if (tier == AiTier.PRO) proPrimaryModel else standardPrimaryModel
        val fallback = if (tier == AiTier.PRO) proFallbackModel else standardFallbackModel
        val primaryTimeout = if (tier == AiTier.PRO) PRO_PRIMARY_TIMEOUT_MS else STD_PRIMARY_TIMEOUT_MS
        val fallbackTimeout = if (tier == AiTier.PRO) PRO_FALLBACK_TIMEOUT_MS else STD_FALLBACK_TIMEOUT_MS

        try {
            return withTimeout(primaryTimeout) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model (${tier.name}) timed out after ${primaryTimeout}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model (${tier.name}) hit transient error; falling back", e)
        }
        return withTimeout(fallbackTimeout) { block(fallback) }
    }

    override suspend fun sendMessage(
        history: List<AiChatMessage>,
        userPrompt: String,
        contextSummary: String?,
        tier: AiTier,
        imageBitmap: Bitmap?,
        onPartialUpdate: (String) -> Unit
    ): AiCoachResult {
        val maxHistory = if (tier == AiTier.PRO) 20 else 12
        val chatHistory = history
            .filter { (it.role == AiChatRole.USER || it.role == AiChatRole.ASSISTANT) && it.text.isNotBlank() }
            .takeLast(maxHistory)
            .map { msg ->
                val role = if (msg.role == AiChatRole.USER) "user" else "model"
                content(role) { text(msg.text) }
            }

        val fullPrompt = if (!contextSummary.isNullOrBlank()) {
            """
            [خلاصه داده‌های واقعی سبد، محاسبه‌گر و بازارهای جهانی از داخل اپلیکیشن]
            $contextSummary

            [سؤال کاربر]
            $userPrompt
            """.trimIndent()
        } else {
            userPrompt
        }

        return try {
            val replyText = runWithFallback(tier) { model ->
                val chat = model.startChat(history = chatHistory)
                val accumulated = StringBuilder()
                val stream = if (imageBitmap != null) {
                    val userContent = content {
                        image(imageBitmap)
                        text(fullPrompt)
                    }
                    chat.sendMessageStream(userContent)
                } else {
                    chat.sendMessageStream(fullPrompt)
                }
                stream.collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onPartialUpdate(accumulated.toString())
                    }
                }
                accumulated.toString().trim()
            }
            if (replyText.isNotBlank()) {
                AiCoachResult.Success(replyText, tier)
            } else {
                AiCoachResult.Error("پاسخی از هوش مصنوعی دریافت نشد. لطفاً دوباره تلاش کنید.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Chat streaming (${tier.name}) timed out after fallback", e)
            AiCoachResult.Error("زمان پاسخ‌گویی به پایان رسید. اتصال اینترنت را بررسی کنید و دوباره تلاش کنید.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI chat (${tier.name}) failed", e)
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "خطا در ارتباط با سرویس هوش مصنوعی."
            AiCoachResult.Error("دریافت پاسخ انجام نشد: $detail")
        }
    }
}

class UnavailableAiCoachRepository : AiCoachRepository {
    override val status: AiCoachStatus = AiCoachStatus.UNAVAILABLE_FIREBASE_DECLINED

    override suspend fun sendMessage(
        history: List<AiChatMessage>,
        userPrompt: String,
        contextSummary: String?,
        tier: AiTier,
        imageBitmap: Bitmap?,
        onPartialUpdate: (String) -> Unit
    ): AiCoachResult {
        return AiCoachResult.Unavailable(
            reasonFa = "سرویس چت هوش مصنوعی ابری (Gemini) غیرفعال است."
        )
    }
}

object GlobalMarketContextBuilder {
    fun buildMarketSummary(
        livePrices: List<LivePriceQuote>,
        livePricesUpdatedAtMs: Long?,
        fxQuote: LiveFxQuote?,
        usdtTomanQuote: LiveUsdtTomanQuote?,
        technicalSnapshot: GlobalMarketTechnicalSnapshot?,
        activeSymbol: String? = null,
        shortTermSnapshot: GlobalMarketTechnicalSnapshot? = null
    ): String? {
        if (livePrices.isEmpty() && fxQuote == null && usdtTomanQuote == null &&
            technicalSnapshot == null && shortTermSnapshot == null
        ) {
            return null
        }
        return buildString {
            append("[داده‌های زنده بازارهای جهانی و ایران]")
            livePricesUpdatedAtMs?.let { ts ->
                append("\nزمان آخرین دریافت قیمت جهانی: ${NumberFormatUtils.formatTime(ts)}")
            }
            if (livePrices.isNotEmpty()) {
                val featured = listOf(
                    "BTC/USDT", "ETH/USDT", "USDT/USD", "XAU/USDT", "SOL/USDT",
                    "BNB/USDT", "XRP/USDT", "TON/USDT", "TRX/USDT", "ADA/USDT",
                    "DOGE/USDT", "AVAX/USDT", "LINK/USDT"
                )
                val quotes = featured.mapNotNull { sym -> livePrices.firstOrNull { it.symbol == sym } }
                    .ifEmpty { livePrices.take(10) }
                append("\nقیمت‌های لحظه‌ای جهانی (${quotes.first().sourceName}):")
                quotes.forEach { q ->
                    val chg = q.change24hPercent?.let {
                        val sign = if (it >= 0) "+" else ""
                        " ($sign${NumberFormatUtils.formatDecimal(it, 2)}% ۲۴س)"
                    }.orEmpty()
                    val tmnSuffix = usdtTomanQuote?.let { tmn ->
                        val wallexKey = LivePriceService.wallexSymbolForPair(q.symbol)
                        val exactTmn = wallexKey?.let { tmn.marketPricesToman[it] } ?: (q.priceUsd * tmn.priceToman)
                        if (q.symbol != "USDT/USD") " | ≈ ${NumberFormatUtils.formatDecimal(exactTmn, 0)} تومان" else ""
                    }.orEmpty()
                    append("\n- ${q.nameFa} (${q.symbol}): $${NumberFormatUtils.formatPrice(q.priceUsd)}$chg$tmnSuffix")
                }
            }
            fxQuote?.let { fx ->
                append("\nنرخ‌های رسمی ارز جهانی (ECB/Frankfurter ${fx.date}): EUR/USD=${NumberFormatUtils.formatDecimal(fx.eurToUsd, 4)}")
                fx.ratesPerUsd["GBP"]?.let { append(" | GBP/USD=${NumberFormatUtils.formatDecimal(1.0 / it, 4)}") }
                fx.ratesPerUsd["JPY"]?.let { append(" | USD/JPY=${NumberFormatUtils.formatDecimal(it, 2)}") }
                fx.ratesPerUsd["CHF"]?.let { append(" | USD/CHF=${NumberFormatUtils.formatDecimal(it, 4)}") }
            }
            usdtTomanQuote?.let { tmn ->
                append("\nنرخ زنده تتر (${tmn.sourceName}): ${NumberFormatUtils.formatDecimal(tmn.priceToman, 0)} تومان")
            }

            fun appendTechBlock(label: String, snap: GlobalMarketTechnicalSnapshot) {
                append("\n\n[$label نماد ${snap.symbol} | منبع: ${snap.sourceName} | تایم‌فریم: ${snap.timeframeLabel}]")
                append("\nقیمت آخرین کندل: $${NumberFormatUtils.formatPrice(snap.lastPrice)}")
                append(" | تغییر دوره اخیر: ${if (snap.periodChangePercent >= 0) "+" else ""}${NumberFormatUtils.formatDecimal(snap.periodChangePercent, 2)}%")
                append("\nروند ساختار میانگین‌ها: ${snap.trendLabelFa}")
                snap.ema20?.let { append("\nEMA(20): $${NumberFormatUtils.formatPrice(it)}") }
                snap.ema50?.let { append(" | EMA(50): $${NumberFormatUtils.formatPrice(it)}") }
                snap.rsi14?.let { append("\nRSI(14): ${NumberFormatUtils.formatDecimal(it, 1)} (${snap.rsiSignalFa})") }
                snap.macd?.let { m ->
                    val slope = when {
                        m.prevHistogram == null -> ""
                        m.histogram > m.prevHistogram -> " (رو به تقویت)"
                        else -> " (رو به تضعیف)"
                    }
                    append("\nMACD(12,26,9): خط ${NumberFormatUtils.formatDecimal(m.macdLine, 4)} | سیگنال ${NumberFormatUtils.formatDecimal(m.signalLine, 4)} | هیستوگرام ${NumberFormatUtils.formatDecimal(m.histogram, 4)}$slope")
                }
                snap.volumeRatio?.let { vr ->
                    append("\nنسبت حجم ۳ کندل اخیر به میانگین ۲۰ کندل: ${NumberFormatUtils.formatDecimal(vr, 2)}x")
                }
                if (snap.atr14 != null && snap.atrPercent != null) {
                    append("\nATR(14) نوسان: $${NumberFormatUtils.formatPrice(snap.atr14)} (${NumberFormatUtils.formatDecimal(snap.atrPercent, 2)}%)")
                }
                append("\nحمایت ۲۴ کندل اخیر: $${NumberFormatUtils.formatPrice(snap.supportLevel)} | مقاومت ۲۴ کندل اخیر: $${NumberFormatUtils.formatPrice(snap.resistanceLevel)}")
                snap.oneHourOutlook?.let { oh ->
                    append("\n[برآورد احتمالاتی ۱ ساعته محاسبه‌شده از اندیکاتورها]")
                    append("\nامتیاز صعودی: ${oh.bullishScore} از ۱۰۰ (${oh.biasLabelFa})")
                    append("\nبازه نوسان مورد انتظار ۱ ساعته: ±${NumberFormatUtils.formatDecimal(oh.expectedMoveRangePercent, 2)}%")
                    append(" | هدف صعودی محتمل: $${NumberFormatUtils.formatPrice(oh.bullishTarget1h)} | محدوده ریسک نزولی: $${NumberFormatUtils.formatPrice(oh.bearishRisk1h)}")
                    if (oh.reasonsFa.isNotEmpty()) {
                        append("\nدلایل فنی: ${oh.reasonsFa.joinToString(" • ")}")
                    }
                }
                append("\nتعداد کندل بررسی‌شده: ${snap.candleCount} | ساعت دریافت: ${NumberFormatUtils.formatTime(snap.fetchedAtMs)}")
            }

            technicalSnapshot?.let { appendTechBlock("تحلیل روند میان‌مدت", it) }
            shortTermSnapshot?.let { appendTechBlock("مومنتوم کوتاه‌مدت (۱ ساعته)", it) }
            if (technicalSnapshot == null && shortTermSnapshot == null && !activeSymbol.isNullOrBlank()) {
                append("\n(داده کندل لحظه‌ای برای نماد $activeSymbol در این لحظه در دسترس نبود.)")
            }
        }
    }
}

object RiskContextBuilder {
    fun buildSummary(
        profile: CapitalProfile,
        safetyScore: SafetyScoreBreakdown,
        drawdown: DrawdownLimitStatus,
        stats: JournalStats,
        proMetrics: ProJournalMetrics,
        openRisk: OpenRiskExposure,
        globalMarketSummary: String? = null
    ): String {
        val currency = CurrencyUnit.fromCode(profile.currencyCode)
        val riskBudget = if (profile.riskCapital > 0.0) {
            profile.riskCapital * (profile.defaultRiskPercent / 100.0)
        } else {
            0.0
        }
        val pfText = when {
            proMetrics.profitFactor == null -> "نامشخص"
            proMetrics.profitFactor.isInfinite() -> "بدون ضرر ثبت‌شده"
            else -> NumberFormatUtils.formatDecimal(proMetrics.profitFactor, 2)
        }
        val recoveryNeeded = if (proMetrics.maxRealDrawdownPercent > 0.0) {
            NumberFormatUtils.formatDecimal(
                RiskCalculatorEngine.calculateRecoveryGainPercent(proMetrics.maxRealDrawdownPercent),
                1
            )
        } else {
            "0.0"
        }

        return buildString {
            append("کل سرمایه: ")
            append(NumberFormatUtils.formatCurrency(profile.totalCapital, currency))
            append(" | سرمایه قابل ریسک: ")
            append(NumberFormatUtils.formatCurrency(profile.riskCapital, currency))
            append("\nریسک مجاز پیش‌فرض هر معامله (")
            append(NumberFormatUtils.formatDecimal(profile.defaultRiskPercent, 1))
            append("%): ")
            append(NumberFormatUtils.formatCurrency(riskBudget, currency))
            append("\nامتیاز ایمنی: ")
            append(safetyScore.score)
            append("/100 (")
            append(safetyScore.label)
            append(")")
            append("\nضرر ۲۴ ساعت: ")
            append(NumberFormatUtils.formatDecimal(drawdown.dailyLossPercent, 1))
            append("% از سقف ")
            append(NumberFormatUtils.formatDecimal(drawdown.dailyLimitPercent, 1))
            append("%")
            append(" | ضرر ۷ روز: ")
            append(NumberFormatUtils.formatDecimal(drawdown.weeklyLossPercent, 1))
            append("% از سقف ")
            append(NumberFormatUtils.formatDecimal(drawdown.weeklyLimitPercent, 1))
            append("%")
            append("\nژورنال: ")
            append(stats.closedTrades)
            append(" معامله بسته، نرخ برد ")
            append(NumberFormatUtils.formatDecimal(stats.winRatePercent, 0))
            append("%، ضریب سود ")
            append(pfText)
            append("، افت واقعی بیشینه ")
            append(NumberFormatUtils.formatDecimal(proMetrics.maxRealDrawdownPercent, 1))
            append("% (رشد لازم برای جبران: ")
            append(recoveryNeeded)
            append("%)")
            if (openRisk.openCount > 0) {
                append("\nمعاملات باز: ")
                append(openRisk.openCount)
                append(" (مجموع ریسک باز: ")
                append(NumberFormatUtils.formatDecimal(openRisk.totalOpenRiskPercent, 1))
                append("%)")
            }
            if (!globalMarketSummary.isNullOrBlank()) {
                append("\n\n")
                append(globalMarketSummary)
            }
        }
    }

    fun buildProSummary(
        profile: CapitalProfile,
        safetyScore: SafetyScoreBreakdown,
        drawdown: DrawdownLimitStatus,
        stats: JournalStats,
        proMetrics: ProJournalMetrics,
        openRisk: OpenRiskExposure,
        emotions: List<EmotionPerformance>,
        trades: List<TradeEntry>,
        globalMarketSummary: String? = null
    ): String {
        val currency = CurrencyUnit.fromCode(profile.currencyCode)
        return buildString {
            append(buildSummary(profile, safetyScore, drawdown, stats, proMetrics, openRisk, globalMarketSummary))
            append("\n\n[شاخص‌های کمی تخصصی]")
            append("\nصندوق اضطراری: ")
            append(NumberFormatUtils.formatCurrency(profile.emergencyFund, currency))
            append(" (پوشش: ")
            append(NumberFormatUtils.formatDecimal(profile.emergencyMonthsCovered, 1))
            append(" ماه) | دارایی کم‌ریسک: ")
            append(NumberFormatUtils.formatCurrency(profile.safeAssets, currency))
            append("\nحالت سخت‌گیرانه: ")
            append(if (profile.strictModeEnabled) "فعال" else "غیرفعال")
            append(" | بیشترین تمرکز روی یک دارایی: ")
            append(NumberFormatUtils.formatDecimal(profile.largestAssetPercent, 0))
            append("%")
            append("\nسود خالص بسته: ")
            append(NumberFormatUtils.formatSignedCurrency(stats.netPnL, currency))
            append(" | امید ریاضی هر معامله: ")
            append(NumberFormatUtils.formatSignedCurrency(proMetrics.expectancyPnL, currency))
            append(" (")
            append(NumberFormatUtils.formatDecimal(proMetrics.expectancyR, 2))
            append("R)")
            append("\nمیانگین برد: ")
            append(NumberFormatUtils.formatCurrency(proMetrics.averageWin, currency))
            append(" | میانگین باخت: ")
            append(NumberFormatUtils.formatCurrency(proMetrics.averageLoss, currency))
            append("\nبزرگ‌ترین سود: ")
            append(NumberFormatUtils.formatSignedCurrency(proMetrics.largestWin, currency))
            append(" | بزرگ‌ترین ضرر: ")
            append(NumberFormatUtils.formatSignedCurrency(proMetrics.largestLoss, currency))
            append(" | انضباط چک‌لیست: ")
            append(NumberFormatUtils.formatDecimal(stats.disciplinePercent, 0))
            append("%")

            if (emotions.isNotEmpty()) {
                append("\n\n[عملکرد بر اساس احساسات ژورنال]")
                emotions.forEach { ep ->
                    append("\n- ")
                    append(ep.emotion.labelFa)
                    append(": ")
                    append(ep.tradeCount)
                    append(" معامله، نرخ برد ")
                    append(NumberFormatUtils.formatDecimal(ep.winRatePercent, 0))
                    append("%، سود/زیان ")
                    append(NumberFormatUtils.formatSignedCurrency(ep.netPnL, currency))
                }
            }

            val recentClosed = trades
                .filter { it.status != TradeStatus.OPEN }
                .sortedByDescending { it.closedAtMs ?: it.createdAtMs }
                .take(8)
            if (recentClosed.isNotEmpty()) {
                append("\n\n[آخرین معاملات بسته]")
                recentClosed.forEach { t ->
                    append("\n- ")
                    append(t.symbol)
                    append(" ")
                    append(t.direction.labelFa)
                    append(" (")
                    append(t.mode.labelFa)
                    append("، احساس: ")
                    append(t.emotion.labelFa)
                    append("، اهرم ")
                    append(t.leverage)
                    append("x، ریسک ")
                    append(NumberFormatUtils.formatDecimal(t.riskPercent, 1))
                    append("%، نتیجه ")
                    append(NumberFormatUtils.formatSignedCurrency(t.actualPnL ?: 0.0, currency))
                    t.actualRMultiple?.let { r ->
                        append(" / ")
                        append(NumberFormatUtils.formatDecimal(r, 2))
                        append("R")
                    }
                    append(")")
                }
            }

            val openTrades = trades.filter { it.status == TradeStatus.OPEN }.take(6)
            if (openTrades.isNotEmpty()) {
                append("\n\n[معاملات باز فعلی]")
                openTrades.forEach { t ->
                    append("\n- ")
                    append(t.symbol)
                    append(" ")
                    append(t.direction.labelFa)
                    append(" (ورود ")
                    append(NumberFormatUtils.formatPrice(t.entryPrice))
                    append("، حد ضرر ")
                    append(NumberFormatUtils.formatPrice(t.stopLoss))
                    append("، ریسک ")
                    append(NumberFormatUtils.formatDecimal(t.riskPercent, 1))
                    append("%، اهرم ")
                    append(t.leverage)
                    append("x)")
                }
            }
        }
    }

    fun buildWeeklyReportPrompt(
        profile: CapitalProfile,
        trades: List<TradeEntry>,
        concentration: PortfolioConcentrationReport,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val currency = CurrencyUnit.fromCode(profile.currencyCode)
        val weekAgoMs = nowMs - 7L * 24L * 60L * 60L * 1000L
        val weekTrades = trades.filter { (it.closedAtMs ?: it.createdAtMs) >= weekAgoMs }
        val closedWeek = weekTrades.filter { it.status != TradeStatus.OPEN }
        val wins = closedWeek.count { it.status == TradeStatus.WIN }
        val losses = closedWeek.count { it.status == TradeStatus.LOSS }
        val netPnL = closedWeek.sumOf { it.actualPnL ?: 0.0 }
        val riskyCount = weekTrades.count { it.emotion.isRisky }
        val avgChecklist = if (weekTrades.isNotEmpty()) weekTrades.map { it.checklistScore }.average() else 0.0

        return buildString {
            append("یک گزارش هفتگی دقیق، آموزشی و کاربردی از ژورنال ۷ روز گذشته من بنویس و ۳ اقدام مشخص برای هفته آینده پیشنهاد بده تا ضررها را کمتر کنم و انضباطم بهتر شود.\n\n")
            append("[آمار واقعی ۷ روز اخیر]\n")
            append("تعداد کل معاملات هفته: ${weekTrades.size} (بسته‌شده: ${closedWeek.size} | برد: $wins | باخت: $losses)\n")
            append("سود/زیان خالص هفته: ${NumberFormatUtils.formatSignedCurrency(netPnL, currency)}\n")
            append("معامله با احساس پرریسک (عجله/ترس/طمع/انتقامی): $riskyCount\n")
            append("میانگین امتیاز چک‌لیست: ${NumberFormatUtils.formatDecimal(avgChecklist, 1)} از 5\n")
            if (concentration.byMarket.isNotEmpty()) {
                append("توزیع ریسک بازارها: ")
                append(
                    concentration.byMarket.joinToString("، ") {
                        "${it.label} ${NumberFormatUtils.formatDecimal(it.sharePercent, 0)}%"
                    }
                )
                append("\n")
            }
            if (concentration.hasConcentrationWarning && concentration.warningMessage != null) {
                append(concentration.warningMessage)
                append("\n")
            }
            if (weekTrades.isNotEmpty()) {
                append("\n[جزئیات معاملات ۷ روز اخیر]\n")
                weekTrades.take(10).forEach { t ->
                    append("- ${t.symbol} ${t.direction.labelFa} (${t.status.labelFa}، احساس: ${t.emotion.labelFa}، ریسک ${NumberFormatUtils.formatDecimal(t.riskPercent, 1)}%")
                    t.actualPnL?.let { pnl ->
                        append("، نتیجه ${NumberFormatUtils.formatSignedCurrency(pnl, currency)}")
                    }
                    if (t.notes.isNotBlank()) {
                        append("، یادداشت: ${t.notes.take(80)}")
                    }
                    append(")\n")
                }
            } else {
                append("\nدر ۷ روز اخیر معامله‌ای ثبت نشده است؛ روی برنامه آماده شدن، قوانین مدیریت ریسک و تمرین بدون ضرر تمرکز کن.")
            }
        }
    }
}
