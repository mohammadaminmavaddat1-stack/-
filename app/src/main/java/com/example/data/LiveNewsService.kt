package com.example.data

import android.util.Xml
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.concurrent.TimeUnit

data class MarketNewsItem(
    val id: String,
    val title: String,
    val summary: String,
    val source: String,
    val url: String,
    val publishedLabel: String
)

data class MarketNewsAiAnalysis(
    val analyzedAtMs: Long,
    val textFa: String
)

object LiveNewsService {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val feeds = listOf(
        "CoinTelegraph" to "https://cointelegraph.com/rss",
        "CoinDesk" to "https://www.coindesk.com/arc/outboundfeeds/rss/"
    )

    suspend fun fetchLatestNews(maxItems: Int = 12): Result<List<MarketNewsItem>> =
        withContext(Dispatchers.IO) {
            val collected = mutableListOf<MarketNewsItem>()
            var lastError: Throwable? = null

            for ((sourceName, feedUrl) in feeds) {
                val res = runCatching {
                    val req = Request.Builder()
                        .url(feedUrl)
                        .header("Accept", "application/rss+xml, application/xml, text/xml")
                        .header("User-Agent", "RiscoAndroid/1.0")
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("$sourceName HTTP ${resp.code}")
                        val body = resp.body?.string().orEmpty()
                        if (body.isBlank() || body.length > 1_200_000) error("پاسخ خبری نامعتبر")
                        parseRss(body, sourceName, maxPerSource = 8)
                    }
                }
                res.onSuccess { collected.addAll(it) }
                res.onFailure { lastError = it }
                if (collected.size >= maxItems) break
            }

            val deduped = collected.distinctBy { it.title.lowercase().take(48) }.take(maxItems)
            if (deduped.isNotEmpty()) {
                Result.success(deduped)
            } else {
                Result.failure(lastError ?: IllegalStateException("دریافت اخبار بازار در این لحظه ممکن نشد."))
            }
        }

    private fun parseRss(xml: String, source: String, maxPerSource: Int): List<MarketNewsItem> {
        val items = mutableListOf<MarketNewsItem>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var insideItem = false
        var currentTag = ""
        var title = ""
        var desc = ""
        var link = ""
        var pubDate = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && items.size < maxPerSource) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name.orEmpty().lowercase()
                    if (currentTag == "item") {
                        insideItem = true
                        title = ""
                        desc = ""
                        link = ""
                        pubDate = ""
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideItem) {
                        val txt = parser.text.orEmpty().trim()
                        if (txt.isNotEmpty()) {
                            when (currentTag) {
                                "title" -> if (title.isEmpty()) title = txt
                                "description" -> if (desc.isEmpty()) desc = txt
                                "link" -> if (link.isEmpty()) link = txt
                                "pubdate" -> if (pubDate.isEmpty()) pubDate = txt
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("item", ignoreCase = true) && insideItem) {
                        val cleanTitle = stripHtml(title).take(160)
                        val cleanDesc = stripHtml(desc).take(260)
                        val safeLink = link.takeIf { it.startsWith("https://") || it.startsWith("http://") }.orEmpty()
                        if (cleanTitle.isNotBlank()) {
                            items.add(
                                MarketNewsItem(
                                    id = "${source}_${cleanTitle.hashCode()}",
                                    title = cleanTitle,
                                    summary = cleanDesc,
                                    source = source,
                                    url = safeLink,
                                    publishedLabel = pubDate.take(22)
                                )
                            )
                        }
                        insideItem = false
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return items
    }

    private fun stripHtml(raw: String): String =
        raw.replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /** Strong real-time AI news analysis using Firebase AI Logic (Gemini). */
    suspend fun analyzeNewsWithAi(news: List<MarketNewsItem>): Result<MarketNewsAiAnalysis> {
        if (news.isEmpty()) {
            return Result.failure(IllegalArgumentException("خبری برای تحلیل وجود ندارد."))
        }
        return runCatching {
            val headlines = news.take(8).mapIndexed { idx, item ->
                "${idx + 1}. [${item.source}] ${item.title}" +
                    if (item.summary.isNotBlank()) " — ${item.summary.take(160)}" else ""
            }.joinToString("\n")

            val prompt = """
                به عنوان تحلیلگر ارشد اقتصاد کلان و بازار رمزارز/طلا، این تیترهای واقعی و زنده امروز را عمیق تحلیل کن و به فارسی روان و ساختاریافته گزارش بده:
                ۱) **احساس کلی بازار (Sentiment):** صعودی / نزولی / محتاط-خنثی + امتیاز تأثیر کلان از ۱ تا ۱۰
                ۲) **تأثیر مستقیم روی دارایی‌ها:** بیت‌کوین (BTC)، اتریوم/BNB، انس طلا و دلار/تتر
                ۳) **خلاصه ۳ خبر مهم‌تر با دلیل اثرگذاری**
                ۴) **هشدار ریسک و پیشنهاد مدیریتی:** برای معامله‌گران محتاط چه ریسکی وجود دارد؟ (بدون تضمین سود)

                [تیترهای زنده دریافت‌شده]
                $headlines
            """.trimIndent()

            val model = Firebase.ai.generativeModel(
                modelName = "gemini-3.5-flash-lite",
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = ThinkingLevel.MEDIUM
                    }
                },
                systemInstruction = content {
                    text("تو تحلیلگر حرفه‌ای اخبار بازارهای مالی و کریپتو در اپلیکیشن ریسکو هستی. فقط بر اساس تیترهای واقعی داده‌شده تحلیل دقیق، موجز و فارسی ارائه بده و هرگز خبر یا عدد از خودت نساز.")
                }
            )
            val response = withTimeout(30_000L) {
                model.generateContent(prompt)
            }
            val text = response.text?.trim().orEmpty()
            if (text.isBlank()) error("تحلیل هوش مصنوعی خالی برگشت.")
            MarketNewsAiAnalysis(
                analyzedAtMs = System.currentTimeMillis(),
                textFa = text
            )
        }
    }
}
