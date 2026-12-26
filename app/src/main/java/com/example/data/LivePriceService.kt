package com.example.data

import com.example.domain.GlobalMarketAnalyzer
import com.example.domain.GlobalMarketTechnicalSnapshot
import com.example.domain.MarketCandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class LiveMarketCategory(val labelFa: String) {
    CRYPTO("رمزارز"),
    STABLE("تتر و استیبل‌کوین"),
    GOLD("طلا و سکه"),
    FX("ارز و فارکس")
}

data class LivePriceQuote(
    val id: String,
    val symbol: String,
    val priceUsd: Double,
    val change24hPercent: Double?,
    val fetchedAtMs: Long,
    val nameFa: String = symbol.substringBefore("/"),
    val category: LiveMarketCategory = LiveMarketCategory.CRYPTO,
    val high24hUsd: Double? = null,
    val low24hUsd: Double? = null,
    val volume24hUsd: Double? = null,
    val priceToman: Double? = null,
    val sourceName: String = "CoinGecko"
)

data class LiveFxQuote(
    val eurToUsd: Double,
    val usdToEur: Double,
    val date: String,
    val fetchedAtMs: Long,
    val ratesPerUsd: Map<String, Double> = emptyMap()
)

data class LiveUsdtTomanQuote(
    val priceToman: Double,
    val sourceName: String,
    val fetchedAtMs: Long,
    val change24hPercent: Double? = null,
    val high24hToman: Double? = null,
    val low24hToman: Double? = null,
    val marketPricesToman: Map<String, Double> = emptyMap()
)

object LivePriceService {

    private data class CoinSpec(
        val id: String,
        val pairSymbol: String,
        val nameFa: String,
        val binancePair: String?,
        val wallexTmnSymbol: String?,
        val category: LiveMarketCategory,
        val aliases: Set<String>
    )

    private val supportedCoins = listOf(
        CoinSpec("bitcoin", "BTC/USDT", "بیت‌کوین", "BTCUSDT", "BTCTMN", LiveMarketCategory.CRYPTO, setOf("BTC", "BITCOIN", "BTCUSD", "BTCUSDT", "بیت‌کوین", "بیتکوین", "بیت کوین")),
        CoinSpec("ethereum", "ETH/USDT", "اتریوم", "ETHUSDT", "ETHTMN", LiveMarketCategory.CRYPTO, setOf("ETH", "ETHEREUM", "ETHUSD", "ETHUSDT", "اتریوم")),
        CoinSpec("tether", "USDT/USD", "تتر (دلار دیجیتال)", null, "USDTTMN", LiveMarketCategory.STABLE, setOf("USDT", "TETHER", "تتر")),
        CoinSpec("pax-gold", "XAU/USDT", "انس جهانی طلا", "PAXGUSDT", "PAXGTMN", LiveMarketCategory.GOLD, setOf("XAU", "GOLD", "PAXG", "XAUUSD", "XAUUSDT", "PAXGUSDT", "طلا", "انس طلا", "انس", "سکه")),
        CoinSpec("solana", "SOL/USDT", "سولانا", "SOLUSDT", "SOLTMN", LiveMarketCategory.CRYPTO, setOf("SOL", "SOLANA", "SOLUSD", "SOLUSDT", "سولانا")),
        CoinSpec("binancecoin", "BNB/USDT", "بایننس کوین", "BNBUSDT", "BNBTMN", LiveMarketCategory.CRYPTO, setOf("BNB", "BINANCE", "BNBUSD", "BNBUSDT", "بایننس کوین", "بایننس‌کوین", "بایننس")),
        CoinSpec("ripple", "XRP/USDT", "ریپل", "XRPUSDT", "XRPTMN", LiveMarketCategory.CRYPTO, setOf("XRP", "RIPPLE", "XRPUSD", "XRPUSDT", "ریپل")),
        CoinSpec("the-open-network", "TON/USDT", "تون‌کوین", "TONUSDT", "TONTMN", LiveMarketCategory.CRYPTO, setOf("TON", "TONUSD", "TONUSDT", "تون", "تون‌کوین", "تون کوین")),
        CoinSpec("tron", "TRX/USDT", "ترون", "TRXUSDT", "TRXTMN", LiveMarketCategory.CRYPTO, setOf("TRX", "TRON", "TRXUSD", "TRXUSDT", "ترون")),
        CoinSpec("cardano", "ADA/USDT", "کاردانو", "ADAUSDT", "ADATMN", LiveMarketCategory.CRYPTO, setOf("ADA", "CARDANO", "ADAUSD", "ADAUSDT", "کاردانو")),
        CoinSpec("dogecoin", "DOGE/USDT", "دوج‌کوین", "DOGEUSDT", "DOGETMN", LiveMarketCategory.CRYPTO, setOf("DOGE", "DOGECOIN", "DOGEUSDT", "دوج", "دوج‌کوین", "دوج کوین")),
        CoinSpec("avalanche-2", "AVAX/USDT", "آوالانچ", "AVAXUSDT", "AVAXTMN", LiveMarketCategory.CRYPTO, setOf("AVAX", "AVALANCHE", "AVAXUSDT", "آوالانچ", "اوالانچ")),
        CoinSpec("chainlink", "LINK/USDT", "چین‌لینک", "LINKUSDT", "LINKTMN", LiveMarketCategory.CRYPTO, setOf("LINK", "CHAINLINK", "LINKUSDT", "چین‌لینک", "چین لینک")),
        CoinSpec("polkadot", "DOT/USDT", "پولکادات", "DOTUSDT", "DOTTMN", LiveMarketCategory.CRYPTO, setOf("DOT", "POLKADOT", "DOTUSDT", "پولکادات", "پولکا")),
        CoinSpec("litecoin", "LTC/USDT", "لایت‌کوین", "LTCUSDT", "LTCTMN", LiveMarketCategory.CRYPTO, setOf("LTC", "LITECOIN", "LTCUSDT", "لایت‌کوین", "لایت کوین")),
        CoinSpec("sui", "SUI/USDT", "سویی", "SUIUSDT", "SUITMN", LiveMarketCategory.CRYPTO, setOf("SUI", "SUIUSDT", "سویی")),
        CoinSpec("near", "NEAR/USDT", "نیر پروتکل", "NEARUSDT", "NEARTMN", LiveMarketCategory.CRYPTO, setOf("NEAR", "NEARUSDT", "نیر")),
        CoinSpec("bitcoin-cash", "BCH/USDT", "بیت‌کوین کش", "BCHUSDT", "BCHTMN", LiveMarketCategory.CRYPTO, setOf("BCH", "BCHUSDT", "بیت‌کوین کش", "بیتکوین کش")),
        CoinSpec("uniswap", "UNI/USDT", "یونی‌سواپ", "UNIUSDT", "UNITMN", LiveMarketCategory.CRYPTO, setOf("UNI", "UNISWAP", "UNIUSDT", "یونی‌سواپ", "یونی")),
        CoinSpec("cosmos", "ATOM/USDT", "کازماس", "ATOMUSDT", "ATOMTMN", LiveMarketCategory.CRYPTO, setOf("ATOM", "COSMOS", "ATOMUSDT", "کازماس", "اتم")),
        CoinSpec("arbitrum", "ARB/USDT", "آربیتروم", "ARBUSDT", "ARBTMN", LiveMarketCategory.CRYPTO, setOf("ARB", "ARBITRUM", "ARBUSDT", "آربیتروم")),
        CoinSpec("optimism", "OP/USDT", "آپتیمیزم", "OPUSDT", "OPTMN", LiveMarketCategory.CRYPTO, setOf("OP", "OPTIMISM", "OPUSDT", "آپتیمیزم")),
        CoinSpec("shiba-inu", "SHIB/USDT", "شیبا اینو", "SHIBUSDT", "SHIBTMN", LiveMarketCategory.CRYPTO, setOf("SHIB", "SHIBA", "SHIBUSDT", "شیبا")),
        CoinSpec("usd-coin", "USDC/USDT", "یواس‌دی کوین", "USDCUSDT", "USDCTMN", LiveMarketCategory.STABLE, setOf("USDC", "USDCUSDT"))
    )

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .build()

    private fun resolveCoinSpec(symbol: String): CoinSpec? {
        val raw = symbol.trim()
        if (raw.isEmpty()) return null
        val cleaned = raw.uppercase()
            .replace("/", "")
            .replace("-", "")
            .replace(" ", "")
        val base = raw.uppercase().substringBefore("/").substringBefore("-").trim()
        return supportedCoins.firstOrNull { spec ->
            cleaned in spec.aliases ||
                base in spec.aliases ||
                raw in spec.aliases ||
                spec.pairSymbol.equals(raw, ignoreCase = true)
        }
    }

    fun detectSymbolFromText(text: String): String? {
        val normalized = text.trim()
        if (normalized.isEmpty()) return null
        val upper = normalized.uppercase()
        return supportedCoins
            .filter { it.category != LiveMarketCategory.STABLE }
            .firstOrNull { spec ->
                spec.aliases.any { alias ->
                    if (alias.any { it.code > 127 }) {
                        alias in normalized
                    } else {
                        Regex("\\b${Regex.escape(alias)}\\b").containsMatchIn(upper)
                    }
                }
            }?.pairSymbol
    }

    fun matchQuote(symbol: String, quotes: List<LivePriceQuote>): LivePriceQuote? {
        if (quotes.isEmpty()) return null
        val matchedSpec = resolveCoinSpec(symbol) ?: return null
        return quotes.firstOrNull { it.id == matchedSpec.id }
    }

    fun wallexSymbolForPair(pairSymbol: String): String? =
        resolveCoinSpec(pairSymbol)?.wallexTmnSymbol

    /**
     * Fetches ultra-accurate real-time global prices:
     * 1) Primary: Binance public 24h ticker batch endpoint (live lastPrice, high, low, volume, 24h%)
     * 2) Fallback / fill missing: CoinGecko simple/price (covers USDT/USD and geo-restricted regions)
     */
    suspend fun fetchLivePricesUsd(): Result<List<LivePriceQuote>> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val resultsById = LinkedHashMap<String, LivePriceQuote>()

        // 1) Binance batch real-time ticker (updated every second, no API key required)
        runCatching {
            val binanceCoins = supportedCoins.filter { it.binancePair != null }
            val symbolsJson = JSONArray(binanceCoins.map { it.binancePair }).toString()
            val encoded = java.net.URLEncoder.encode(symbolsJson, "UTF-8")
            val request = Request.Builder()
                .url("https://api.binance.com/api/v3/ticker/24hr?symbols=$encoded")
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Binance HTTP ${response.code}")
                val body = response.body?.string().orEmpty()
                if (body.isBlank() || body.length > 500_000) error("Invalid Binance response")
                val arr = JSONArray(body)
                val byBinance = binanceCoins.associateBy { it.binancePair }
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val sym = obj.optString("symbol")
                    val spec = byBinance[sym] ?: continue
                    val price = obj.optString("lastPrice").toDoubleOrNull() ?: continue
                    if (!price.isFinite() || price <= 0.0) continue
                    val change = obj.optString("priceChangePercent").toDoubleOrNull()?.takeIf { it.isFinite() }
                    val high = obj.optString("highPrice").toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
                    val low = obj.optString("lowPrice").toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
                    val volume = obj.optString("quoteVolume").toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
                    resultsById[spec.id] = LivePriceQuote(
                        id = spec.id,
                        symbol = spec.pairSymbol,
                        priceUsd = price,
                        change24hPercent = change,
                        fetchedAtMs = now,
                        nameFa = spec.nameFa,
                        category = spec.category,
                        high24hUsd = high,
                        low24hUsd = low,
                        volume24hUsd = volume,
                        sourceName = "Binance (لحظه‌ای)"
                    )
                }
            }
        }

        // 2) CoinGecko fallback or missing coins (especially USDT/USD)
        val missingCoins = supportedCoins.filter { it.id !in resultsById }
        if (missingCoins.isNotEmpty()) {
            val cgResult = runCatching {
                val idsParam = missingCoins.joinToString(",") { it.id }
                val url = "https://api.coingecko.com/api/v3/simple/price?ids=$idsParam&vs_currencies=usd&include_24hr_change=true&include_24hr_vol=true"
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) error("CoinGecko HTTP ${response.code}")
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank() || body.length > 200_000) error("Invalid CoinGecko response")
                    val json = JSONObject(body)
                    missingCoins.forEach { coin ->
                        val coinObj = json.optJSONObject(coin.id) ?: return@forEach
                        val price = coinObj.optDouble("usd", Double.NaN)
                        if (!price.isFinite() || price <= 0.0) return@forEach
                        val change = coinObj.optDouble("usd_24h_change", Double.NaN).takeIf { it.isFinite() }
                        val volume = coinObj.optDouble("usd_24h_vol", Double.NaN).takeIf { it.isFinite() && it >= 0.0 }
                        resultsById[coin.id] = LivePriceQuote(
                            id = coin.id,
                            symbol = coin.pairSymbol,
                            priceUsd = price,
                            change24hPercent = change,
                            fetchedAtMs = now,
                            nameFa = coin.nameFa,
                            category = coin.category,
                            volume24hUsd = volume,
                            sourceName = "CoinGecko"
                        )
                    }
                }
            }
            if (resultsById.isEmpty() && cgResult.isFailure) {
                return@withContext Result.failure(
                    cgResult.exceptionOrNull() ?: IllegalStateException("اتصال به سرویس قیمت جهانی برقرار نشد.")
                )
            }
        }

        val ordered = supportedCoins.mapNotNull { resultsById[it.id] }
        if (ordered.isEmpty()) {
            Result.failure(IllegalStateException("هیچ قیمت معتبری دریافت نشد."))
        } else {
            Result.success(ordered)
        }
    }

    /**
     * Fetches live major FX rates from the European Central Bank (via Frankfurter API):
     * EUR/USD, GBP/USD, USD/JPY, USD/CHF, USD/CAD, USD/AUD in a single request.
     */
    suspend fun fetchLiveEurToUsdRate(): Result<LiveFxQuote> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://api.frankfurter.app/latest?from=USD&to=EUR,GBP,JPY,CHF,CAD,AUD")
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("دریافت نرخ ارز ناموفق بود (کد ${response.code})")
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank() || body.length > 30_000) {
                    error("پاسخ نامعتبر از سرویس نرخ ارز دریافت شد.")
                }
                val json = JSONObject(body)
                val rates = json.optJSONObject("rates") ?: error("ساختار پاسخ نرخ ارز نامعتبر است.")
                val usdToEur = rates.optDouble("EUR", Double.NaN)
                if (!usdToEur.isFinite() || usdToEur <= 0.0) {
                    error("نرخ یورو به دلار معتبر نیست.")
                }
                val ratesMap = LinkedHashMap<String, Double>()
                listOf("EUR", "GBP", "JPY", "CHF", "CAD", "AUD").forEach { code ->
                    val r = rates.optDouble(code, Double.NaN)
                    if (r.isFinite() && r > 0.0) {
                        ratesMap[code] = r
                    }
                }
                LiveFxQuote(
                    eurToUsd = 1.0 / usdToEur,
                    usdToEur = usdToEur,
                    date = json.optString("date").take(20),
                    fetchedAtMs = System.currentTimeMillis(),
                    ratesPerUsd = ratesMap
                )
            }
        }
    }

    /**
     * Fetches live USDT/Toman + full Iranian exchange Toman market board (no API key required):
     * - Wallex v1 markets gives ALL TMN prices + 24h stats in one request
     * - Nobitex v3 orderbook USDTIRT provides real-time exact USDT/Toman confirmation/primary fallback
     */
    suspend fun fetchLiveUsdtTomanRate(): Result<LiveUsdtTomanQuote> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        var wallexUsdt: LiveUsdtTomanQuote? = null
        val tmnMarkets = LinkedHashMap<String, Double>()

        runCatching {
            val request = Request.Builder()
                .url("https://api.wallex.ir/v1/markets")
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Wallex HTTP ${response.code}")
                val body = response.body?.string().orEmpty()
                if (body.isBlank() || body.length > 3_500_000) error("پاسخ نامعتبر والکس")
                val json = JSONObject(body)
                val symbols = json.optJSONObject("result")?.optJSONObject("symbols")
                    ?: error("ساختار پاسخ والکس نامعتبر است")

                val targetWallexSymbols = supportedCoins.mapNotNull { it.wallexTmnSymbol }.toSet()
                targetWallexSymbols.forEach { wSym ->
                    val stats = symbols.optJSONObject(wSym)?.optJSONObject("stats") ?: return@forEach
                    val lastToman = stats.optString("lastPrice").toDoubleOrNull()
                    if (lastToman != null && lastToman.isFinite() && lastToman > 0.0) {
                        tmnMarkets[wSym] = lastToman
                    }
                }
                val usdtStats = symbols.optJSONObject("USDTTMN")?.optJSONObject("stats")
                val usdtPrice = usdtStats?.optString("lastPrice")?.toDoubleOrNull()
                if (usdtPrice != null && usdtPrice.isFinite() && usdtPrice > 1_000.0) {
                    wallexUsdt = LiveUsdtTomanQuote(
                        priceToman = usdtPrice,
                        sourceName = "والکس",
                        fetchedAtMs = now,
                        change24hPercent = usdtStats.optString("24h_ch").toDoubleOrNull()?.takeIf { it.isFinite() },
                        high24hToman = usdtStats.optString("24h_highPrice").toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 },
                        low24hToman = usdtStats.optString("24h_lowPrice").toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 },
                        marketPricesToman = tmnMarkets
                    )
                }
            }
        }

        val nobitexResult = runCatching {
            val request = Request.Builder()
                .url("https://apiv2.nobitex.ir/v3/orderbook/USDTIRT")
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Nobitex HTTP ${response.code}")
                val body = response.body?.string().orEmpty()
                if (body.isBlank() || body.length > 500_000) error("پاسخ نامعتبر نوبیتکس")
                val json = JSONObject(body)
                if (json.optString("status") != "ok") error("وضعیت نامعتبر نوبیتکس")
                val lastRial = json.optString("lastTradePrice").toDoubleOrNull()
                    ?: error("قیمت تتر در پاسخ یافت نشد")
                val toman = lastRial / 10.0
                if (!toman.isFinite() || toman <= 1_000.0) error("نرخ تتر نامعتبر است")
                tmnMarkets["USDTTMN"] = toman
                LiveUsdtTomanQuote(
                    priceToman = toman,
                    sourceName = "نوبیتکس",
                    fetchedAtMs = System.currentTimeMillis(),
                    change24hPercent = wallexUsdt?.change24hPercent,
                    high24hToman = wallexUsdt?.high24hToman,
                    low24hToman = wallexUsdt?.low24hToman,
                    marketPricesToman = tmnMarkets
                )
            }
        }

        if (nobitexResult.isSuccess) return@withContext nobitexResult
        wallexUsdt?.let { return@withContext Result.success(it) }
        Result.failure(nobitexResult.exceptionOrNull() ?: IllegalStateException("دریافت نرخ تتر ناموفق بود."))
    }

    /**
     * Fetches real global OHLC candles and computes technical indicators (EMA20/50, RSI14, ATR14,
     * support/resistance, trend).
     * 1) Primary: Binance public REST 1h klines (limit 80, no API key required; PAXGUSDT tracks gold XAU)
     * 2) Fallback: CoinGecko 7-day OHLC (no API key required; covers geo-restricted regions)
     */
    suspend fun fetchGlobalMarketSnapshot(symbol: String): Result<GlobalMarketTechnicalSnapshot> =
        withContext(Dispatchers.IO) {
            val spec = resolveCoinSpec(symbol)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("نماد $symbol در فهرست بازار جهانی پشتیبانی نمی‌شود.")
                )
            if (spec.category == LiveMarketCategory.STABLE) {
                return@withContext Result.failure(
                    IllegalArgumentException("تحلیل تکنیکال برای استیبل‌کوین ${spec.nameFa} کاربرد ندارد.")
                )
            }

            spec.binancePair?.let { pair ->
                val binanceResult = runCatching {
                    val url = "https://api.binance.com/api/v3/klines?symbol=$pair&interval=1h&limit=80"
                    val request = Request.Builder()
                        .url(url)
                        .header("Accept", "application/json")
                        .build()
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) error("Binance HTTP ${response.code}")
                        val body = response.body?.string().orEmpty()
                        if (body.isBlank() || body.length > 500_000) error("پاسخ نامعتبر بایننس")
                        val array = JSONArray(body)
                        val candles = ArrayList<MarketCandle>(array.length())
                        for (i in 0 until array.length()) {
                            val row = array.optJSONArray(i) ?: continue
                            val timeMs = row.optLong(0, -1L)
                            val open = row.optString(1).toDoubleOrNull() ?: continue
                            val high = row.optString(2).toDoubleOrNull() ?: continue
                            val low = row.optString(3).toDoubleOrNull() ?: continue
                            val close = row.optString(4).toDoubleOrNull() ?: continue
                            val volume = row.optString(5).toDoubleOrNull() ?: 0.0
                            if (timeMs > 0L) {
                                candles.add(MarketCandle(timeMs, open, high, low, close, volume))
                            }
                        }
                        GlobalMarketAnalyzer.analyze(
                            symbol = spec.pairSymbol,
                            sourceName = "Binance (جهانی)",
                            timeframeLabel = "1H",
                            candles = candles
                        ) ?: error("داده کندل بایننس کافی نبود.")
                    }
                }
                if (binanceResult.isSuccess) return@withContext binanceResult
            }

            runCatching {
                val url = "https://api.coingecko.com/api/v3/coins/${spec.id}/ohlc?vs_currency=usd&days=7"
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) error("دریافت داده کندل جهانی ناموفق بود (کد ${response.code})")
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank() || body.length > 500_000) error("پاسخ نامعتبر کندل جهانی")
                    val array = JSONArray(body)
                    val candles = ArrayList<MarketCandle>(array.length())
                    for (i in 0 until array.length()) {
                        val row = array.optJSONArray(i) ?: continue
                        val timeMs = row.optLong(0, -1L)
                        val open = row.optDouble(1, Double.NaN)
                        val high = row.optDouble(2, Double.NaN)
                        val low = row.optDouble(3, Double.NaN)
                        val close = row.optDouble(4, Double.NaN)
                        if (timeMs > 0L && open.isFinite() && high.isFinite() && low.isFinite() && close.isFinite()) {
                            candles.add(MarketCandle(timeMs, open, high, low, close, 0.0))
                        }
                    }
                    GlobalMarketAnalyzer.analyze(
                        symbol = spec.pairSymbol,
                        sourceName = "CoinGecko (جهانی)",
                        timeframeLabel = "4H",
                        candles = candles
                    ) ?: error("داده کندل کافی برای تحلیل تکنیکال دریافت نشد.")
                }
            }
        }

    /**
     * Fetches short-term 15-minute candles (Binance public REST, limit 80) for crisp
     * 1-hour momentum confluence alongside the 1H trend snapshot.
     */
    suspend fun fetchShortTermGlobalSnapshot(symbol: String): Result<GlobalMarketTechnicalSnapshot> =
        withContext(Dispatchers.IO) {
            val spec = resolveCoinSpec(symbol)
                ?: return@withContext Result.failure(IllegalArgumentException("نماد پشتیبانی نمی‌شود."))
            val pair = spec.binancePair
                ?: return@withContext Result.failure(IllegalArgumentException("داده ۱۵ دقیقه‌ای برای این نماد موجود نیست."))
            if (spec.category == LiveMarketCategory.STABLE) {
                return@withContext Result.failure(IllegalArgumentException("تحلیل تکنیکال برای استیبل‌کوین کاربرد ندارد."))
            }
            runCatching {
                val url = "https://api.binance.com/api/v3/klines?symbol=$pair&interval=15m&limit=80"
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) error("Binance 15m HTTP ${response.code}")
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank() || body.length > 500_000) error("پاسخ نامعتبر بایننس")
                    val array = JSONArray(body)
                    val candles = ArrayList<MarketCandle>(array.length())
                    for (i in 0 until array.length()) {
                        val row = array.optJSONArray(i) ?: continue
                        val timeMs = row.optLong(0, -1L)
                        val open = row.optString(1).toDoubleOrNull() ?: continue
                        val high = row.optString(2).toDoubleOrNull() ?: continue
                        val low = row.optString(3).toDoubleOrNull() ?: continue
                        val close = row.optString(4).toDoubleOrNull() ?: continue
                        val volume = row.optString(5).toDoubleOrNull() ?: 0.0
                        if (timeMs > 0L) {
                            candles.add(MarketCandle(timeMs, open, high, low, close, volume))
                        }
                    }
                    GlobalMarketAnalyzer.analyze(
                        symbol = spec.pairSymbol,
                        sourceName = "Binance (جهانی)",
                        timeframeLabel = "15m",
                        candles = candles
                    ) ?: error("داده کندل ۱۵ دقیقه‌ای کافی نبود.")
                }
            }
        }
}
