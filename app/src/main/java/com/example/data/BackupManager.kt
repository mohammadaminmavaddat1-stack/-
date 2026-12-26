package com.example.data

import com.example.domain.NumberFormatUtils
import org.json.JSONArray
import org.json.JSONObject

data class ParsedBackup(
    val profile: CapitalProfile,
    val trades: List<TradeEntry>
)

object BackupManager {

    private const val MAX_BACKUP_CHARS = 2_000_000
    private const val MAX_IMPORT_TRADES = 5_000

    fun exportToJson(profile: CapitalProfile, trades: List<TradeEntry>): String {
        val root = JSONObject()
        root.put("format", "risco_backup")
        root.put("version", 1)
        root.put("exportedAtMs", System.currentTimeMillis())

        val profObj = JSONObject().apply {
            put("emergencyFund", profile.emergencyFund)
            put("emergencyTarget", profile.emergencyTarget)
            put("safeAssets", profile.safeAssets)
            put("riskCapital", profile.riskCapital)
            put("monthlyExpense", profile.monthlyExpense)
            put("defaultRiskPercent", profile.defaultRiskPercent)
            put("minRiskReward", profile.minRiskReward)
            put("largestAssetPercent", profile.largestAssetPercent)
            put("currencyCode", profile.currencyCode)
            put("themeModeName", profile.themeModeName)
            put("dailyLossLimitPercent", profile.dailyLossLimitPercent)
            put("weeklyLossLimitPercent", profile.weeklyLossLimitPercent)
            put("strictModeEnabled", profile.strictModeEnabled)
            put("onboardingCompleted", profile.onboardingCompleted)
            put("activePortfolio", profile.activePortfolio)
            put("portfoliosCsv", profile.portfoliosCsv)
        }
        root.put("profile", profObj)

        val tradesArray = JSONArray()
        trades.forEach { t ->
            tradesArray.put(
                JSONObject().apply {
                    put("symbol", t.symbol)
                    put("directionName", t.directionName)
                    put("modeName", t.modeName)
                    put("entryPrice", t.entryPrice)
                    put("stopLoss", t.stopLoss)
                    put("takeProfit", t.takeProfit)
                    if (t.exitPrice != null) put("exitPrice", t.exitPrice)
                    put("positionValue", t.positionValue)
                    put("units", t.units)
                    put("riskAmount", t.riskAmount)
                    put("riskPercent", t.riskPercent)
                    put("leverage", t.leverage)
                    put("plannedRR", t.plannedRR)
                    if (t.actualPnL != null) put("actualPnL", t.actualPnL)
                    if (t.actualRMultiple != null) put("actualRMultiple", t.actualRMultiple)
                    put("emotionName", t.emotionName)
                    put("checklistScore", t.checklistScore)
                    put("statusName", t.statusName)
                    put("notes", t.notes)
                    put("portfolioName", t.portfolioName)
                    put("createdAtMs", t.createdAtMs)
                    if (t.closedAtMs != null) put("closedAtMs", t.closedAtMs)
                }
            )
        }
        root.put("trades", tradesArray)
        return root.toString(2)
    }

    fun parseBackupJson(rawJson: String, currentProfile: CapitalProfile): Result<ParsedBackup> = runCatching {
        if (rawJson.length > MAX_BACKUP_CHARS) {
            error("حجم فایل پشتیبان بیش از حد مجاز است.")
        }
        val root = JSONObject(rawJson)
        val fmt = root.optString("format")
        if (fmt != "risco_backup" && fmt != "capital_shield_backup") {
            error("این فایل متعلق به پشتیبان ریسکو نیست.")
        }
        val profObj = root.optJSONObject("profile") ?: error("بخش پروفایل در فایل یافت نشد.")

        val safeCurrency = CurrencyUnit.fromCode(profObj.optString("currencyCode", currentProfile.currencyCode)).code
        val profile = currentProfile.copy(
            emergencyFund = profObj.safeDouble("emergencyFund").coerceAtLeast(0.0),
            emergencyTarget = profObj.safeDouble("emergencyTarget").coerceAtLeast(0.0),
            safeAssets = profObj.safeDouble("safeAssets").coerceAtLeast(0.0),
            riskCapital = profObj.safeDouble("riskCapital").coerceAtLeast(0.0),
            monthlyExpense = profObj.safeDouble("monthlyExpense").coerceAtLeast(0.0),
            defaultRiskPercent = profObj.safeDouble("defaultRiskPercent", 1.0).coerceIn(0.25, 10.0),
            minRiskReward = profObj.safeDouble("minRiskReward", 1.5).coerceIn(1.0, 5.0),
            largestAssetPercent = profObj.safeDouble("largestAssetPercent").coerceIn(0.0, 100.0),
            currencyCode = safeCurrency,
            themeModeName = profObj.optString("themeModeName", currentProfile.themeModeName)
                .takeIf { it in setOf("SYSTEM", "LIGHT", "DARK") } ?: "SYSTEM",
            dailyLossLimitPercent = profObj.safeDouble("dailyLossLimitPercent", 3.0).coerceIn(0.5, 25.0),
            weeklyLossLimitPercent = profObj.safeDouble("weeklyLossLimitPercent", 6.0).coerceIn(1.0, 50.0),
            strictModeEnabled = profObj.optBoolean("strictModeEnabled", currentProfile.strictModeEnabled),
            onboardingCompleted = profObj.optBoolean("onboardingCompleted", currentProfile.onboardingCompleted),
            activePortfolio = profObj.optString("activePortfolio", currentProfile.activePortfolio).trim().take(24).ifEmpty { "همه" },
            portfoliosCsv = profObj.optString("portfoliosCsv", currentProfile.portfoliosCsv).trim().take(300).ifEmpty { "اصلی,کریپتو,طلا,تمرینی" }
        )

        val tradesArray = root.optJSONArray("trades") ?: JSONArray()
        val count = tradesArray.length().coerceAtMost(MAX_IMPORT_TRADES)
        val trades = mutableListOf<TradeEntry>()
        for (i in 0 until count) {
            val obj = tradesArray.optJSONObject(i) ?: continue
            val symbol = obj.optString("symbol").trim().take(32).ifEmpty { "ASSET" }
            val dir = TradeDirection.entries.firstOrNull { it.name == obj.optString("directionName") } ?: TradeDirection.LONG
            val mode = TradeMode.entries.firstOrNull { it.name == obj.optString("modeName") } ?: TradeMode.PAPER
            val emotion = EmotionState.entries.firstOrNull { it.name == obj.optString("emotionName") } ?: EmotionState.CALM
            val status = TradeStatus.entries.firstOrNull { it.name == obj.optString("statusName") } ?: TradeStatus.OPEN

            val entryPrice = obj.safeDouble("entryPrice").coerceAtLeast(0.0)
            val stopLoss = obj.safeDouble("stopLoss").coerceAtLeast(0.0)
            if (entryPrice <= 0.0 || stopLoss <= 0.0) continue

            trades.add(
                TradeEntry(
                    symbol = symbol,
                    directionName = dir.name,
                    modeName = mode.name,
                    entryPrice = entryPrice,
                    stopLoss = stopLoss,
                    takeProfit = obj.safeDouble("takeProfit").coerceAtLeast(0.0),
                    exitPrice = obj.nullableDouble("exitPrice"),
                    positionValue = obj.safeDouble("positionValue").coerceAtLeast(0.0),
                    units = obj.safeDouble("units").coerceAtLeast(0.0),
                    riskAmount = obj.safeDouble("riskAmount").coerceAtLeast(0.0),
                    riskPercent = obj.safeDouble("riskPercent", 1.0).coerceIn(0.0, 100.0),
                    leverage = obj.optInt("leverage", 1).coerceIn(1, 125),
                    plannedRR = obj.safeDouble("plannedRR").coerceAtLeast(0.0),
                    actualPnL = obj.nullableDouble("actualPnL"),
                    actualRMultiple = obj.nullableDouble("actualRMultiple"),
                    emotionName = emotion.name,
                    checklistScore = obj.optInt("checklistScore", 0).coerceIn(0, 5),
                    statusName = status.name,
                    notes = obj.optString("notes").take(1000),
                    portfolioName = obj.optString("portfolioName").trim().take(24).ifEmpty { "اصلی" },
                    createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()).coerceAtLeast(0L),
                    closedAtMs = if (obj.has("closedAtMs") && !obj.isNull("closedAtMs")) obj.optLong("closedAtMs") else null
                )
            )
        }
        ParsedBackup(profile = profile, trades = trades)
    }

    fun exportTradesToCsv(trades: List<TradeEntry>): String {
        val sb = StringBuilder()
        // UTF-8 BOM for proper Persian rendering in Excel
        sb.append('\uFEFF')
        sb.appendLine("Portfolio,Symbol,Direction,Mode,Status,Entry,StopLoss,TakeProfit,Exit,RiskAmount,RiskPercent,Leverage,PlannedRR,ActualPnL,ActualR,Emotion,ChecklistScore,CreatedAt,Notes")
        trades.forEach { t ->
            val cells = listOf(
                t.portfolioName,
                t.symbol,
                t.direction.name,
                t.mode.name,
                t.status.name,
                t.entryPrice.toString(),
                t.stopLoss.toString(),
                t.takeProfit.toString(),
                t.exitPrice?.toString().orEmpty(),
                t.riskAmount.toString(),
                t.riskPercent.toString(),
                t.leverage.toString(),
                t.plannedRR.toString(),
                t.actualPnL?.toString().orEmpty(),
                t.actualRMultiple?.toString().orEmpty(),
                t.emotion.labelFa,
                t.checklistScore.toString(),
                NumberFormatUtils.formatDate(t.createdAtMs),
                t.notes
            )
            sb.appendLine(cells.joinToString(",") { escapeCsvCell(it) })
        }
        return sb.toString()
    }

    private fun escapeCsvCell(value: String): String {
        val sanitized = if (value.isNotEmpty() && value[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$value"
        } else {
            value
        }
        val escaped = sanitized.replace("\"", "\"\"").replace("\n", " ")
        return "\"$escaped\""
    }

    private fun JSONObject.safeDouble(key: String, default: Double = 0.0): Double {
        val v = optDouble(key, default)
        return if (v.isFinite()) v else default
    }

    private fun JSONObject.nullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val v = optDouble(key, Double.NaN)
        return if (v.isFinite()) v else null
    }
}
