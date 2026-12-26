package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

enum class ExchangeOrderSide(val labelFa: String) {
    BUY("خرید"),
    SELL("فروش")
}

enum class ExchangeOrderType(val labelFa: String) {
    LIMIT("محدود (Limit)"),
    MARKET("بازار (Market)")
}

data class ExchangeBalanceItem(
    val asset: String,
    val free: Double,
    val locked: Double,
    val displayUnitNote: String = ""
)

data class ExchangeOpenOrder(
    val orderId: String,
    val symbol: String,
    val side: ExchangeOrderSide,
    val type: String,
    val price: Double,
    val quantity: Double,
    val executedQuantity: Double,
    val status: String
)

data class ExchangeOrderRequest(
    val symbol: String,
    val side: ExchangeOrderSide,
    val type: ExchangeOrderType,
    val quantity: Double,
    val limitPrice: Double? = null,
    val quoteCurrency: String = "USDT"
)

data class ExchangeOrderResult(
    val orderId: String,
    val symbol: String,
    val status: String,
    val executedQuantity: Double,
    val averagePrice: Double?,
    val messageFa: String
)

/**
 * Direct REST trading client for user-owned exchange accounts.
 * NEVER calls withdrawal or transfer endpoints — strictly balances & Spot orders only.
 */
object ExchangeTradeClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val emptyFormBody = "".toRequestBody("application/x-www-form-urlencoded".toMediaType())

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    internal fun hmacSha256Hex(secret: String, data: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(data.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    internal fun formatOrderNumber(value: Double): String {
        if (!value.isFinite() || value <= 0.0) return "0"
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    }

    internal fun normalizeBinanceSymbol(raw: String): String {
        val cleaned = raw.trim().uppercase().replace("/", "").replace("-", "").replace(" ", "")
        return when {
            cleaned == "XAUUSDT" || cleaned == "XAUUSD" || cleaned == "GOLD" -> "PAXGUSDT"
            cleaned.endsWith("USDT") || cleaned.endsWith("USDC") || cleaned.endsWith("BTC") -> cleaned
            cleaned.isNotEmpty() -> "${cleaned}USDT"
            else -> "BTCUSDT"
        }
    }

    internal fun parseNobitexCurrencies(symbol: String, quotePreference: String): Pair<String, String> {
        val base = symbol.trim().lowercase()
            .substringBefore("/")
            .substringBefore("-")
            .replace("usdt", "")
            .replace("irt", "")
            .replace("tmn", "")
            .replace("rls", "")
            .ifEmpty {
                symbol.trim().lowercase().substringBefore("/")
            }
        val normalizedSrc = when (base) {
            "xau", "gold" -> "paxg"
            "" -> "usdt"
            else -> base
        }
        val dst = if (quotePreference.equals("IRT", ignoreCase = true) ||
            quotePreference.equals("TOMAN", ignoreCase = true) ||
            quotePreference.equals("RLS", ignoreCase = true) ||
            normalizedSrc == "usdt"
        ) "rls" else "usdt"
        return normalizedSrc to dst
    }

    suspend fun fetchBalances(creds: ExchangeCredentials): Result<List<ExchangeBalanceItem>> =
        withContext(Dispatchers.IO) {
            when (creds.provider) {
                ExchangeProvider.BINANCE_TESTNET, ExchangeProvider.BINANCE_LIVE ->
                    fetchBinanceBalances(creds)
                ExchangeProvider.NOBITEX_LIVE ->
                    fetchNobitexBalances(creds)
            }
        }

    suspend fun fetchOpenOrders(creds: ExchangeCredentials, symbolFilter: String? = null): Result<List<ExchangeOpenOrder>> =
        withContext(Dispatchers.IO) {
            when (creds.provider) {
                ExchangeProvider.BINANCE_TESTNET, ExchangeProvider.BINANCE_LIVE ->
                    fetchBinanceOpenOrders(creds, symbolFilter)
                ExchangeProvider.NOBITEX_LIVE ->
                    fetchNobitexOpenOrders(creds)
            }
        }

    suspend fun placeOrder(creds: ExchangeCredentials, order: ExchangeOrderRequest): Result<ExchangeOrderResult> =
        withContext(Dispatchers.IO) {
            if (!order.quantity.isFinite() || order.quantity <= 0.0) {
                return@withContext Result.failure(IllegalArgumentException("مقدار معامله باید بزرگ‌تر از صفر باشد."))
            }
            if (order.type == ExchangeOrderType.LIMIT && (order.limitPrice == null || !order.limitPrice.isFinite() || order.limitPrice <= 0.0)) {
                return@withContext Result.failure(IllegalArgumentException("برای سفارش محدود (Limit)، قیمت معتبر وارد کنید."))
            }
            when (creds.provider) {
                ExchangeProvider.BINANCE_TESTNET, ExchangeProvider.BINANCE_LIVE ->
                    placeBinanceOrder(creds, order)
                ExchangeProvider.NOBITEX_LIVE ->
                    placeNobitexOrder(creds, order)
            }
        }

    suspend fun cancelOrder(creds: ExchangeCredentials, order: ExchangeOpenOrder): Result<String> =
        withContext(Dispatchers.IO) {
            when (creds.provider) {
                ExchangeProvider.BINANCE_TESTNET, ExchangeProvider.BINANCE_LIVE ->
                    cancelBinanceOrder(creds, order)
                ExchangeProvider.NOBITEX_LIVE ->
                    cancelNobitexOrder(creds, order)
            }
        }

    private fun fetchBinanceServerTime(baseUrl: String): Long {
        return runCatching {
            val req = Request.Builder().url("$baseUrl/api/v3/time").build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return System.currentTimeMillis()
                JSONObject(res.body?.string().orEmpty()).optLong("serverTime", System.currentTimeMillis())
            }
        }.getOrDefault(System.currentTimeMillis())
    }

    private fun parseBinanceError(body: String, code: Int): String {
        val msg = runCatching { JSONObject(body).optString("msg") }.getOrNull().orEmpty()
        return when {
            "-2015" in body -> "کلید API یا دسترسی Spot نامعتبر است (یا محدودیت IP وجود دارد)."
            "-2010" in body -> "موجودی کافی نیست یا مقدار سفارش خارج از محدوده مجاز صرافی است."
            "-1021" in body -> "اختلاف ساعت دستگاه با سرور بایننس رخ داد؛ دوباره تلاش کنید."
            "-1013" in body -> "مقدار یا قیمت سفارش با حداقل مجاز جفت‌ارز در بایننس سازگار نیست."
            msg.isNotBlank() -> "خطای بایننس ($code): $msg"
            else -> "درخواست به بایننس ناموفق بود (کد $code)."
        }
    }

    private fun fetchBinanceBalances(creds: ExchangeCredentials): Result<List<ExchangeBalanceItem>> = runCatching {
        val ts = fetchBinanceServerTime(creds.provider.baseUrl)
        val query = "recvWindow=10000&timestamp=$ts"
        val sig = hmacSha256Hex(creds.apiSecret, query)
        val req = Request.Builder()
            .url("${creds.provider.baseUrl}/api/v3/account?$query&signature=$sig")
            .header("X-MBX-APIKEY", creds.apiKey)
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) error(parseBinanceError(body, res.code))
            val balances = JSONObject(body).optJSONArray("balances") ?: JSONArray()
            val list = ArrayList<ExchangeBalanceItem>()
            for (i in 0 until balances.length()) {
                val obj = balances.optJSONObject(i) ?: continue
                val free = obj.optString("free").toDoubleOrNull() ?: 0.0
                val locked = obj.optString("locked").toDoubleOrNull() ?: 0.0
                if (free > 0.0 || locked > 0.0) {
                    list.add(ExchangeBalanceItem(obj.optString("asset"), free, locked))
                }
            }
            list.sortedByDescending { it.asset == "USDT" || it.asset == "BTC" }
        }
    }

    private fun fetchBinanceOpenOrders(creds: ExchangeCredentials, symbolFilter: String?): Result<List<ExchangeOpenOrder>> = runCatching {
        val ts = fetchBinanceServerTime(creds.provider.baseUrl)
        val baseParams = StringBuilder()
        if (!symbolFilter.isNullOrBlank()) {
            baseParams.append("symbol=").append(URLEncoder.encode(normalizeBinanceSymbol(symbolFilter), "UTF-8")).append("&")
        }
        baseParams.append("recvWindow=10000&timestamp=$ts")
        val query = baseParams.toString()
        val sig = hmacSha256Hex(creds.apiSecret, query)
        val req = Request.Builder()
            .url("${creds.provider.baseUrl}/api/v3/openOrders?$query&signature=$sig")
            .header("X-MBX-APIKEY", creds.apiKey)
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) error(parseBinanceError(body, res.code))
            val arr = JSONArray(body)
            val list = ArrayList<ExchangeOpenOrder>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(
                    ExchangeOpenOrder(
                        orderId = o.optLong("orderId").toString(),
                        symbol = o.optString("symbol"),
                        side = if (o.optString("side") == "SELL") ExchangeOrderSide.SELL else ExchangeOrderSide.BUY,
                        type = o.optString("type"),
                        price = o.optString("price").toDoubleOrNull() ?: 0.0,
                        quantity = o.optString("origQty").toDoubleOrNull() ?: 0.0,
                        executedQuantity = o.optString("executedQty").toDoubleOrNull() ?: 0.0,
                        status = o.optString("status")
                    )
                )
            }
            list
        }
    }

    private fun placeBinanceOrder(creds: ExchangeCredentials, order: ExchangeOrderRequest): Result<ExchangeOrderResult> = runCatching {
        val ts = fetchBinanceServerTime(creds.provider.baseUrl)
        val symbol = normalizeBinanceSymbol(order.symbol)
        val sideStr = if (order.side == ExchangeOrderSide.SELL) "SELL" else "BUY"
        val qtyStr = formatOrderNumber(order.quantity)

        val sb = StringBuilder()
        sb.append("symbol=").append(symbol)
        sb.append("&side=").append(sideStr)
        sb.append("&type=").append(order.type.name)
        if (order.type == ExchangeOrderType.LIMIT) {
            sb.append("&timeInForce=GTC")
            sb.append("&price=").append(formatOrderNumber(order.limitPrice ?: 0.0))
        }
        sb.append("&quantity=").append(qtyStr)
        sb.append("&recvWindow=10000&timestamp=").append(ts)

        val query = sb.toString()
        val sig = hmacSha256Hex(creds.apiSecret, query)
        val req = Request.Builder()
            .url("${creds.provider.baseUrl}/api/v3/order?$query&signature=$sig")
            .header("X-MBX-APIKEY", creds.apiKey)
            .post(emptyFormBody)
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) error(parseBinanceError(body, res.code))
            val json = JSONObject(body)
            val orderId = json.optLong("orderId").toString()
            val status = json.optString("status")
            val execQty = json.optString("executedQty").toDoubleOrNull() ?: 0.0
            val cumQuote = json.optString("cummulativeQuoteQty").toDoubleOrNull() ?: 0.0
            val avgPrice = if (execQty > 0.0 && cumQuote > 0.0) cumQuote / execQty else order.limitPrice
            ExchangeOrderResult(
                orderId = orderId,
                symbol = symbol,
                status = status,
                executedQuantity = execQty,
                averagePrice = avgPrice,
                messageFa = "سفارش #$orderId روی ${creds.provider.shortBadge} با وضعیت $status ثبت شد."
            )
        }
    }

    private fun cancelBinanceOrder(creds: ExchangeCredentials, order: ExchangeOpenOrder): Result<String> = runCatching {
        val ts = fetchBinanceServerTime(creds.provider.baseUrl)
        val query = "symbol=${order.symbol}&orderId=${order.orderId}&recvWindow=10000&timestamp=$ts"
        val sig = hmacSha256Hex(creds.apiSecret, query)
        val req = Request.Builder()
            .url("${creds.provider.baseUrl}/api/v3/order?$query&signature=$sig")
            .header("X-MBX-APIKEY", creds.apiKey)
            .delete()
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) error(parseBinanceError(body, res.code))
            "سفارش #${order.orderId} لغو شد."
        }
    }

    private fun fetchNobitexBalances(creds: ExchangeCredentials): Result<List<ExchangeBalanceItem>> = runCatching {
        val req = Request.Builder()
            .url("${creds.provider.baseUrl}/users/wallets/list")
            .header("Authorization", "Token ${creds.apiKey}")
            .header("Accept", "application/json")
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) error("خطای نوبیتکس (کد ${res.code}): توکن API را بررسی کنید.")
            val json = JSONObject(body)
            if (json.optString("status") != "ok") {
                error(json.optString("message").ifBlank { "توکن نوبیتکس معتبر نیست." })
            }
            val wallets = json.optJSONArray("wallets") ?: JSONArray()
            val list = ArrayList<ExchangeBalanceItem>()
            for (i in 0 until wallets.length()) {
                val w = wallets.optJSONObject(i) ?: continue
                val code = w.optString("currency").uppercase()
                val rawBalance = w.optString("balance").toDoubleOrNull() ?: 0.0
                val rawBlocked = w.optString("blockedBalance").toDoubleOrNull() ?: 0.0
                if (rawBalance > 0.0 || rawBlocked > 0.0) {
                    val isRial = code == "RLS"
                    list.add(
                        ExchangeBalanceItem(
                            asset = if (isRial) "تومان" else code,
                            free = if (isRial) rawBalance / 10.0 else rawBalance,
                            locked = if (isRial) rawBlocked / 10.0 else rawBlocked,
                            displayUnitNote = if (isRial) "تبدیل‌شده از ریال" else ""
                        )
                    )
                }
            }
            list.sortedByDescending { it.asset == "تومان" || it.asset == "USDT" || it.asset == "BTC" }
        }
    }

    private fun fetchNobitexOpenOrders(creds: ExchangeCredentials): Result<List<ExchangeOpenOrder>> = runCatching {
        val req = Request.Builder()
            .url("${creds.provider.baseUrl}/market/orders/list?details=2")
            .header("Authorization", "Token ${creds.apiKey}")
            .header("Accept", "application/json")
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) error("دریافت سفارش‌های نوبیتکس ناموفق بود (کد ${res.code}).")
            val json = JSONObject(body)
            if (json.optString("status") != "ok") error(json.optString("message").ifBlank { "خطای دریافت سفارش‌ها" })
            val arr = json.optJSONArray("orders") ?: JSONArray()
            val list = ArrayList<ExchangeOpenOrder>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val status = o.optString("status")
                if (status.equals("Active", ignoreCase = true) || status.equals("New", ignoreCase = true)) {
                    val dst = o.optString("dstCurrency").uppercase()
                    val priceRaw = o.optString("price").toDoubleOrNull() ?: 0.0
                    val src = o.optString("srcCurrency").uppercase()
                    list.add(
                        ExchangeOpenOrder(
                            orderId = o.optLong("id").toString(),
                            symbol = "$src/${if (dst == "RLS") "TMN" else dst}",
                            side = if (o.optString("type").equals("sell", ignoreCase = true)) ExchangeOrderSide.SELL else ExchangeOrderSide.BUY,
                            type = o.optString("execution").uppercase().ifBlank { "LIMIT" },
                            price = if (dst == "RLS") priceRaw / 10.0 else priceRaw,
                            quantity = o.optString("amount").toDoubleOrNull() ?: 0.0,
                            executedQuantity = o.optString("matchedAmount").toDoubleOrNull() ?: 0.0,
                            status = status
                        )
                    )
                }
            }
            list
        }
    }

    private fun placeNobitexOrder(creds: ExchangeCredentials, order: ExchangeOrderRequest): Result<ExchangeOrderResult> = runCatching {
        val (src, dst) = parseNobitexCurrencies(order.symbol, order.quoteCurrency)
        val payload = JSONObject().apply {
            put("type", if (order.side == ExchangeOrderSide.SELL) "sell" else "buy")
            put("execution", if (order.type == ExchangeOrderType.MARKET) "market" else "limit")
            put("srcCurrency", src)
            put("dstCurrency", dst)
            put("amount", formatOrderNumber(order.quantity))
            if (order.type == ExchangeOrderType.LIMIT) {
                val rawPrice = order.limitPrice ?: 0.0
                // Nobitex expects RLS (Rial = Toman * 10) for IRR markets!
                val apiPrice = if (dst == "rls") rawPrice * 10.0 else rawPrice
                put("price", formatOrderNumber(apiPrice))
            }
        }
        val req = Request.Builder()
            .url("${creds.provider.baseUrl}/market/orders/add")
            .header("Authorization", "Token ${creds.apiKey}")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            val json = runCatching { JSONObject(body) }.getOrNull()
            if (!res.isSuccessful || json?.optString("status") != "ok") {
                val msg = json?.optString("message").orEmpty()
                error(msg.ifBlank { "ثبت سفارش در نوبیتکس ناموفق بود (کد ${res.code})." })
            }
            val ordObj = json.optJSONObject("order")
            val id = ordObj?.optLong("id")?.toString() ?: "نامشخص"
            val status = ordObj?.optString("status").orEmpty().ifBlank { "ثبت شد" }
            val matched = ordObj?.optString("matchedAmount")?.toDoubleOrNull() ?: 0.0
            ExchangeOrderResult(
                orderId = id,
                symbol = "${src.uppercase()}/${if (dst == "rls") "TMN" else dst.uppercase()}",
                status = status,
                executedQuantity = matched,
                averagePrice = order.limitPrice,
                messageFa = "سفارش #$id در نوبیتکس با وضعیت $status ثبت شد."
            )
        }
    }

    private fun cancelNobitexOrder(creds: ExchangeCredentials, order: ExchangeOpenOrder): Result<String> = runCatching {
        val payload = JSONObject().apply {
            put("order", order.orderId.toLongOrNull() ?: error("شناسه سفارش نامعتبر است"))
            put("status", "canceled")
        }
        val req = Request.Builder()
            .url("${creds.provider.baseUrl}/market/orders/update-status")
            .header("Authorization", "Token ${creds.apiKey}")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            val json = runCatching { JSONObject(body) }.getOrNull()
            if (!res.isSuccessful || json?.optString("status") != "ok") {
                error(json?.optString("message").orEmpty().ifBlank { "لغو سفارش ناموفق بود." })
            }
            "سفارش #${order.orderId} در نوبیتکس لغو شد."
        }
    }
}
