package com.example.domain

import kotlin.math.abs

data class MarketCandle(
    val timeMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double = 0.0
)

data class MacdResult(
    val macdLine: Double,
    val signalLine: Double,
    val histogram: Double,
    val prevHistogram: Double?
)

data class OneHourOutlook(
    val bullishScore: Int,
    val biasLabelFa: String,
    val expectedMoveRangePercent: Double,
    val bullishTarget1h: Double,
    val bearishRisk1h: Double,
    val reasonsFa: List<String>
)

data class GlobalMarketTechnicalSnapshot(
    val symbol: String,
    val sourceName: String,
    val timeframeLabel: String,
    val lastPrice: Double,
    val periodChangePercent: Double,
    val ema20: Double?,
    val ema50: Double?,
    val rsi14: Double?,
    val atr14: Double?,
    val atrPercent: Double?,
    val supportLevel: Double,
    val resistanceLevel: Double,
    val trendLabelFa: String,
    val rsiSignalFa: String,
    val candleCount: Int,
    val fetchedAtMs: Long,
    val macd: MacdResult? = null,
    val volumeRatio: Double? = null,
    val oneHourOutlook: OneHourOutlook? = null
)

/**
 * Pure-Kotlin technical indicator engine computed from real OHLCV candles
 * fetched from global market APIs (Binance / CoinGecko). Zero extra libraries.
 */
object GlobalMarketAnalyzer {

    fun analyze(
        symbol: String,
        sourceName: String,
        timeframeLabel: String,
        candles: List<MarketCandle>,
        fetchedAtMs: Long = System.currentTimeMillis()
    ): GlobalMarketTechnicalSnapshot? {
        val valid = candles
            .filter {
                it.open.isFinite() && it.high.isFinite() && it.low.isFinite() && it.close.isFinite() &&
                    it.high >= it.low && it.close > 0.0 && it.high > 0.0 && it.low > 0.0
            }
            .sortedBy { it.timeMs }

        if (valid.size < 15) return null

        val closes = valid.map { it.close }
        val lastPrice = closes.last()
        val refIndex = (closes.size - 25).coerceAtLeast(0)
        val refPrice = closes[refIndex]
        val periodChangePct = if (refPrice > 0.0) ((lastPrice - refPrice) / refPrice) * 100.0 else 0.0

        val ema20 = computeEma(closes, 20)
        val ema50 = computeEma(closes, 50)
        val rsi14 = computeRsiWilder(closes, 14)
        val atr14 = computeAtrWilder(valid, 14)
        val atrPct = if (atr14 != null && lastPrice > 0.0) (atr14 / lastPrice) * 100.0 else null
        val macd = computeMacd(closes)
        val volumeRatio = computeVolumeRatio(valid)

        val window = valid.takeLast(minOf(24, valid.size))
        val support = window.minOf { it.low }
        val resistance = window.maxOf { it.high }

        val trendLabel = classifyTrend(lastPrice, ema20, ema50)
        val rsiSignal = classifyRsi(rsi14)

        val outlook = computeOneHourOutlook(
            lastPrice = lastPrice,
            ema20 = ema20,
            ema50 = ema50,
            rsi14 = rsi14,
            atr14 = atr14,
            atrPercent = atrPct,
            macd = macd,
            volumeRatio = volumeRatio,
            support = support,
            resistance = resistance,
            timeframeLabel = timeframeLabel
        )

        return GlobalMarketTechnicalSnapshot(
            symbol = symbol,
            sourceName = sourceName,
            timeframeLabel = timeframeLabel,
            lastPrice = lastPrice,
            periodChangePercent = periodChangePct,
            ema20 = ema20,
            ema50 = ema50,
            rsi14 = rsi14,
            atr14 = atr14,
            atrPercent = atrPct,
            supportLevel = support,
            resistanceLevel = resistance,
            trendLabelFa = trendLabel,
            rsiSignalFa = rsiSignal,
            candleCount = valid.size,
            fetchedAtMs = fetchedAtMs,
            macd = macd,
            volumeRatio = volumeRatio,
            oneHourOutlook = outlook
        )
    }

    internal fun computeEma(values: List<Double>, period: Int): Double? {
        return computeEmaSeries(values, period).lastOrNull()?.takeIf { it.isFinite() }
    }

    private fun computeEmaSeries(values: List<Double>, period: Int): List<Double> {
        if (period <= 0 || values.size < period) return emptyList()
        val multiplier = 2.0 / (period + 1.0)
        val out = ArrayList<Double>(values.size - period + 1)
        var ema = values.take(period).average()
        out.add(ema)
        for (i in period until values.size) {
            ema = (values[i] - ema) * multiplier + ema
            out.add(ema)
        }
        return out
    }

    internal fun computeMacd(closes: List<Double>): MacdResult? {
        if (closes.size < 35) return null
        val ema12 = computeEmaSeries(closes, 12)
        val ema26 = computeEmaSeries(closes, 26)
        if (ema26.isEmpty()) return null
        val offset = 26 - 12
        val macdLineSeries = ArrayList<Double>(ema26.size)
        for (i in ema26.indices) {
            macdLineSeries.add(ema12[i + offset] - ema26[i])
        }
        val signalSeries = computeEmaSeries(macdLineSeries, 9)
        if (signalSeries.isEmpty()) return null
        val macdNow = macdLineSeries.last()
        val signalNow = signalSeries.last()
        val histNow = macdNow - signalNow
        val prevHist = if (signalSeries.size >= 2 && macdLineSeries.size >= 2) {
            macdLineSeries[macdLineSeries.size - 2] - signalSeries[signalSeries.size - 2]
        } else null
        return MacdResult(
            macdLine = macdNow,
            signalLine = signalNow,
            histogram = histNow,
            prevHistogram = prevHist
        )
    }

    internal fun computeVolumeRatio(candles: List<MarketCandle>): Double? {
        val vols = candles.map { it.volume }.filter { it.isFinite() && it >= 0.0 }
        if (vols.size < 20 || vols.all { it == 0.0 }) return null
        val recent = vols.takeLast(3).average()
        val baseline = vols.takeLast(20).average()
        if (baseline <= 0.0) return null
        return (recent / baseline).takeIf { it.isFinite() }
    }

    internal fun computeRsiWilder(closes: List<Double>, period: Int = 14): Double? {
        if (period <= 0 || closes.size <= period) return null
        var gainSum = 0.0
        var lossSum = 0.0
        for (i in 1..period) {
            val diff = closes[i] - closes[i - 1]
            if (diff > 0.0) gainSum += diff else lossSum += -diff
        }
        var avgGain = gainSum / period
        var avgLoss = lossSum / period

        for (i in (period + 1) until closes.size) {
            val diff = closes[i] - closes[i - 1]
            val gain = if (diff > 0.0) diff else 0.0
            val loss = if (diff < 0.0) -diff else 0.0
            avgGain = ((avgGain * (period - 1)) + gain) / period
            avgLoss = ((avgLoss * (period - 1)) + loss) / period
        }

        if (avgLoss == 0.0) {
            return if (avgGain == 0.0) 50.0 else 100.0
        }
        val rs = avgGain / avgLoss
        val rsi = 100.0 - (100.0 / (1.0 + rs))
        return rsi.coerceIn(0.0, 100.0).takeIf { it.isFinite() }
    }

    internal fun computeAtrWilder(candles: List<MarketCandle>, period: Int = 14): Double? {
        if (period <= 0 || candles.size <= period) return null
        val trs = ArrayList<Double>(candles.size - 1)
        for (i in 1 until candles.size) {
            val curr = candles[i]
            val prevClose = candles[i - 1].close
            val tr = maxOf(
                curr.high - curr.low,
                abs(curr.high - prevClose),
                abs(curr.low - prevClose)
            )
            trs.add(tr)
        }
        if (trs.size < period) return null
        var atr = trs.take(period).average()
        for (i in period until trs.size) {
            atr = ((atr * (period - 1)) + trs[i]) / period
        }
        return atr.takeIf { it.isFinite() && it >= 0.0 }
    }

    private fun computeOneHourOutlook(
        lastPrice: Double,
        ema20: Double?,
        ema50: Double?,
        rsi14: Double?,
        atr14: Double?,
        atrPercent: Double?,
        macd: MacdResult?,
        volumeRatio: Double?,
        support: Double,
        resistance: Double,
        timeframeLabel: String
    ): OneHourOutlook {
        var score = 50.0
        val reasons = mutableListOf<String>()

        if (ema20 != null) {
            if (lastPrice > ema20 * 1.001) {
                score += 10.0
                reasons.add("قیمت بالای EMA20 قرار دارد (برتری کوتاه‌مدت خریداران).")
            } else if (lastPrice < ema20 * 0.999) {
                score -= 10.0
                reasons.add("قیمت پایین EMA20 است (فشار فروش کوتاه‌مدت).")
            }
        }
        if (ema20 != null && ema50 != null) {
            if (ema20 > ema50) {
                score += 8.0
            } else if (ema20 < ema50) {
                score -= 8.0
            }
        }

        if (rsi14 != null) {
            when {
                rsi14 >= 72.0 -> {
                    score -= 10.0
                    reasons.add("RSI در محدوده اشباع خرید (${rsi14.toInt()}) است؛ ریسک اصلاح ۱ ساعته بالا می‌رود.")
                }
                rsi14 <= 28.0 -> {
                    score += 8.0
                    reasons.add("RSI در محدوده اشباع فروش (${rsi14.toInt()}) است؛ احتمال برگشت کوتاه‌مدت وجود دارد اما پرریسک است.")
                }
                rsi14 in 52.0..66.0 -> {
                    score += 7.0
                    reasons.add("مومنتوم RSI متعادل رو به بالا (${rsi14.toInt()}) است.")
                }
                rsi14 in 34.0..48.0 -> {
                    score -= 7.0
                    reasons.add("مومنتوم RSI متمایل به ضعف (${rsi14.toInt()}) است.")
                }
            }
        }

        if (macd != null) {
            val rising = macd.prevHistogram != null && macd.histogram > macd.prevHistogram
            when {
                macd.histogram > 0 && rising -> {
                    score += 9.0
                    reasons.add("هیستوگرام MACD مثبت و در حال تقویت است.")
                }
                macd.histogram < 0 && !rising -> {
                    score -= 9.0
                    reasons.add("هیستوگرام MACD منفی و در حال تشدید فشار فروش است.")
                }
                macd.histogram > 0 -> score += 3.0
                else -> score -= 3.0
            }
        }

        if (volumeRatio != null) {
            when {
                volumeRatio >= 1.35 -> {
                    val dirSign = if (score >= 50.0) 1.0 else -1.0
                    score += dirSign * 6.0
                    reasons.add("حجم معاملات اخیر بالاتر از میانگین است (تأیید نسبی حرکت).")
                }
                volumeRatio <= 0.65 -> {
                    score = 50.0 + (score - 50.0) * 0.75
                    reasons.add("حجم معاملات پایین است؛ احتمال حرکت خنثی یا شکست فیک بیشتر می‌شود.")
                }
            }
        }

        val span = (resistance - support).takeIf { it > 0.0 }
        if (span != null) {
            val pos = (lastPrice - support) / span
            if (pos > 0.88) {
                score -= 7.0
                reasons.add("قیمت بسیار نزدیک مقاومت اخیر است؛ ریسک رد شدن قیمت در ۱ ساعت آینده وجود دارد.")
            } else if (pos < 0.15) {
                score += 5.0
                reasons.add("قیمت نزدیک محدوده حمایت اخیر است.")
            }
        }

        // Clamp honestly to 15..85 — never claim 0% or 100% certainty on short-term moves.
        val finalScore = score.toInt().coerceIn(15, 85)
        val bias = when {
            finalScore >= 65 -> "تمایل صعودی نسبتاً قوی (احتمال بالاتر سود)"
            finalScore >= 56 -> "تمایل ملایم صعودی (با حد ضرر دقیق)"
            finalScore <= 35 -> "تمایل نزولی نسبتاً قوی (ریسک بالای ضرر در خرید)"
            finalScore <= 44 -> "تمایل ملایم نزولی (ترجیحاً صبر)"
            else -> "خنثی / بدون برتری روشن (صبر منطقی‌تر است)"
        }

        val hourlyFactor = when {
            timeframeLabel.equals("15m", ignoreCase = true) -> 2.0
            timeframeLabel.equals("4H", ignoreCase = true) -> 0.5
            else -> 1.0
        }
        val moveAbs = ((atr14 ?: (lastPrice * 0.006)) * hourlyFactor).coerceAtLeast(lastPrice * 0.001)
        val movePct = ((atrPercent ?: 0.6) * hourlyFactor).coerceIn(0.1, 15.0)

        return OneHourOutlook(
            bullishScore = finalScore,
            biasLabelFa = bias,
            expectedMoveRangePercent = movePct,
            bullishTarget1h = lastPrice + moveAbs,
            bearishRisk1h = (lastPrice - moveAbs).coerceAtLeast(0.0),
            reasonsFa = reasons.take(4)
        )
    }

    private fun classifyTrend(lastPrice: Double, ema20: Double?, ema50: Double?): String {
        if (ema20 == null) return "نامشخص"
        if (ema50 == null) {
            return when {
                lastPrice > ema20 * 1.003 -> "متمایل به صعود"
                lastPrice < ema20 * 0.997 -> "متمایل به نزول"
                else -> "رنج / خنثی"
            }
        }
        val spreadPct = ((ema20 - ema50) / ema50) * 100.0
        return when {
            lastPrice > ema20 && ema20 > ema50 && spreadPct > 0.2 -> "صعودی"
            lastPrice < ema20 && ema20 < ema50 && spreadPct < -0.2 -> "نزولی"
            lastPrice > ema50 && ema20 >= ema50 -> "متمایل به صعود"
            lastPrice < ema50 && ema20 <= ema50 -> "متمایل به نزول"
            else -> "رنج / خنثی"
        }
    }

    private fun classifyRsi(rsi: Double?): String {
        if (rsi == null) return "نامشخص"
        return when {
            rsi >= 70.0 -> "اشباع خرید (ریسک اصلاح)"
            rsi <= 30.0 -> "اشباع فروش (نوسان‌پذیر)"
            rsi >= 55.0 -> "مومنتوم صعودی"
            rsi <= 45.0 -> "مومنتوم نزولی"
            else -> "خنثی / متعادل"
        }
    }
}
