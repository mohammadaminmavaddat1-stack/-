package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

data class CloudSnapshotData(
    val profile: CapitalProfile?,
    val trades: List<TradeEntry>,
    val rules: TradingRules?
)

enum class CloudSyncStatus(val labelFa: String) {
    IDLE("آماده همگام‌سازی"),
    SYNCING("در حال همگام‌سازی با ابر..."),
    SYNCED("همگام‌سازی‌شده"),
    ERROR("خطا در همگام‌سازی")
}

class FirestoreSyncRepository(
    context: Context,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    ),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "برای همگام‌سازی ابری ابتدا با حساب گوگل وارد شوید." }
        return uid
    }

    private fun currentUserIdOrNull(): String? =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }

    private fun profileToMap(profile: CapitalProfile): Map<String, Any> = mapOf(
        "emergencyFund" to profile.emergencyFund.coerceAtLeast(0.0),
        "emergencyTarget" to profile.emergencyTarget.coerceAtLeast(0.0),
        "safeAssets" to profile.safeAssets.coerceAtLeast(0.0),
        "riskCapital" to profile.riskCapital.coerceAtLeast(0.0),
        "monthlyExpense" to profile.monthlyExpense.coerceAtLeast(0.0),
        "defaultRiskPercent" to profile.defaultRiskPercent.coerceIn(0.1, 25.0),
        "minRiskReward" to profile.minRiskReward.coerceIn(0.5, 20.0),
        "largestAssetPercent" to profile.largestAssetPercent.coerceIn(0.0, 100.0),
        "currencyCode" to profile.currencyCode.ifBlank { CurrencyUnit.USD.code }.take(10),
        "themeModeName" to profile.themeModeName.ifBlank { "SYSTEM" }.take(20),
        "dailyLossLimitPercent" to profile.dailyLossLimitPercent.coerceIn(0.5, 50.0),
        "weeklyLossLimitPercent" to profile.weeklyLossLimitPercent.coerceIn(0.5, 100.0),
        "strictModeEnabled" to profile.strictModeEnabled,
        "activePortfolio" to profile.activePortfolio.take(40),
        "portfoliosCsv" to profile.portfoliosCsv.take(400),
        "onboardingCompleted" to profile.onboardingCompleted,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun tradeToMap(trade: TradeEntry): Map<String, Any> {
        val safeDirection = if (trade.directionName in listOf("LONG", "SHORT")) {
            trade.directionName
        } else {
            TradeDirection.LONG.name
        }
        val safeMode = if (trade.modeName in listOf("PAPER", "REAL")) {
            trade.modeName
        } else {
            TradeMode.PAPER.name
        }
        val safeStatus = if (trade.statusName in listOf("OPEN", "WIN", "LOSS", "BREAKEVEN")) {
            trade.statusName
        } else {
            TradeStatus.OPEN.name
        }
        val safeSymbol = trade.symbol.trim().ifEmpty { "ASSET" }.take(40)
        val rawMap = mapOf<String, Any?>(
            "localId" to trade.id.coerceAtLeast(0L),
            "symbol" to safeSymbol,
            "directionName" to safeDirection,
            "modeName" to safeMode,
            "entryPrice" to trade.entryPrice.coerceAtLeast(0.0),
            "stopLoss" to trade.stopLoss.coerceAtLeast(0.0),
            "takeProfit" to trade.takeProfit.coerceAtLeast(0.0),
            "exitPrice" to trade.exitPrice?.takeIf { it >= 0.0 },
            "positionValue" to trade.positionValue.coerceAtLeast(0.0),
            "units" to trade.units.coerceAtLeast(0.0),
            "riskAmount" to trade.riskAmount.coerceAtLeast(0.0),
            "riskPercent" to trade.riskPercent.coerceIn(0.0, 100.0),
            "leverage" to trade.leverage.coerceIn(1, 200),
            "plannedRR" to trade.plannedRR.coerceAtLeast(0.0),
            "actualPnL" to trade.actualPnL,
            "actualRMultiple" to trade.actualRMultiple,
            "emotionName" to trade.emotionName.ifBlank { EmotionState.CALM.name }.take(30),
            "checklistScore" to trade.checklistScore.coerceIn(0, 5),
            "statusName" to safeStatus,
            "notes" to trade.notes.take(1000),
            "portfolioName" to trade.portfolioName.take(40),
            "createdAtMs" to trade.createdAtMs.coerceAtLeast(0L),
            "closedAtMs" to trade.closedAtMs?.takeIf { it >= 0L },
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return rawMap.filterValues { it != null } as Map<String, Any>
    }

    private fun rulesToMap(rules: TradingRules): Map<String, Any> = mapOf(
        "enabled" to rules.enabled,
        "maxTradesPerDay" to rules.maxTradesPerDay.coerceIn(1, 100),
        "maxLeverage" to rules.maxLeverage.coerceIn(1, 125),
        "maxRiskPercent" to rules.maxRiskPercent.coerceIn(0.25, 25.0),
        "tradingHoursEnabled" to rules.tradingHoursEnabled,
        "allowedStartHour" to rules.allowedStartHour.coerceIn(0, 23),
        "allowedEndHour" to rules.allowedEndHour.coerceIn(0, 23),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun docToProfile(doc: DocumentSnapshot, fallback: CapitalProfile): CapitalProfile? {
        if (!doc.exists()) return null
        val data = doc.data ?: return null
        // Preserve local-only PIN/biometric secrets untouched when pulling from cloud.
        return fallback.copy(
            id = 1,
            emergencyFund = (data["emergencyFund"] as? Number)?.toDouble() ?: fallback.emergencyFund,
            emergencyTarget = (data["emergencyTarget"] as? Number)?.toDouble() ?: fallback.emergencyTarget,
            safeAssets = (data["safeAssets"] as? Number)?.toDouble() ?: fallback.safeAssets,
            riskCapital = (data["riskCapital"] as? Number)?.toDouble() ?: fallback.riskCapital,
            monthlyExpense = (data["monthlyExpense"] as? Number)?.toDouble() ?: fallback.monthlyExpense,
            defaultRiskPercent = (data["defaultRiskPercent"] as? Number)?.toDouble() ?: fallback.defaultRiskPercent,
            minRiskReward = (data["minRiskReward"] as? Number)?.toDouble() ?: fallback.minRiskReward,
            largestAssetPercent = (data["largestAssetPercent"] as? Number)?.toDouble() ?: fallback.largestAssetPercent,
            currencyCode = (data["currencyCode"] as? String)?.takeIf { it.isNotBlank() } ?: fallback.currencyCode,
            themeModeName = (data["themeModeName"] as? String)?.takeIf { it.isNotBlank() } ?: fallback.themeModeName,
            dailyLossLimitPercent = (data["dailyLossLimitPercent"] as? Number)?.toDouble() ?: fallback.dailyLossLimitPercent,
            weeklyLossLimitPercent = (data["weeklyLossLimitPercent"] as? Number)?.toDouble() ?: fallback.weeklyLossLimitPercent,
            strictModeEnabled = data["strictModeEnabled"] as? Boolean ?: fallback.strictModeEnabled,
            activePortfolio = (data["activePortfolio"] as? String)?.takeIf { it.isNotBlank() } ?: fallback.activePortfolio,
            portfoliosCsv = (data["portfoliosCsv"] as? String)?.takeIf { it.isNotBlank() } ?: fallback.portfoliosCsv,
            onboardingCompleted = data["onboardingCompleted"] as? Boolean ?: fallback.onboardingCompleted
        )
    }

    private fun docToTrade(doc: DocumentSnapshot): TradeEntry? {
        val data = doc.data ?: return null
        val symbol = (data["symbol"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val localId = (data["localId"] as? Number)?.toLong() ?: 0L
        return TradeEntry(
            id = localId,
            symbol = symbol,
            directionName = (data["directionName"] as? String) ?: TradeDirection.LONG.name,
            modeName = (data["modeName"] as? String) ?: TradeMode.PAPER.name,
            entryPrice = (data["entryPrice"] as? Number)?.toDouble() ?: 0.0,
            stopLoss = (data["stopLoss"] as? Number)?.toDouble() ?: 0.0,
            takeProfit = (data["takeProfit"] as? Number)?.toDouble() ?: 0.0,
            exitPrice = (data["exitPrice"] as? Number)?.toDouble(),
            positionValue = (data["positionValue"] as? Number)?.toDouble() ?: 0.0,
            units = (data["units"] as? Number)?.toDouble() ?: 0.0,
            riskAmount = (data["riskAmount"] as? Number)?.toDouble() ?: 0.0,
            riskPercent = (data["riskPercent"] as? Number)?.toDouble() ?: 0.0,
            leverage = (data["leverage"] as? Number)?.toInt() ?: 1,
            plannedRR = (data["plannedRR"] as? Number)?.toDouble() ?: 0.0,
            actualPnL = (data["actualPnL"] as? Number)?.toDouble(),
            actualRMultiple = (data["actualRMultiple"] as? Number)?.toDouble(),
            emotionName = (data["emotionName"] as? String) ?: EmotionState.CALM.name,
            checklistScore = (data["checklistScore"] as? Number)?.toInt() ?: 5,
            statusName = (data["statusName"] as? String) ?: TradeStatus.OPEN.name,
            notes = (data["notes"] as? String) ?: "",
            portfolioName = (data["portfolioName"] as? String)?.takeIf { it.isNotBlank() } ?: "اصلی",
            createdAtMs = (data["createdAtMs"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            closedAtMs = (data["closedAtMs"] as? Number)?.toLong()
        )
    }

    private fun docToRules(doc: DocumentSnapshot): TradingRules? {
        if (!doc.exists()) return null
        val data = doc.data ?: return null
        return TradingRules(
            enabled = data["enabled"] as? Boolean ?: true,
            maxTradesPerDay = (data["maxTradesPerDay"] as? Number)?.toInt()?.coerceIn(1, 100) ?: 3,
            maxLeverage = (data["maxLeverage"] as? Number)?.toInt()?.coerceIn(1, 125) ?: 5,
            maxRiskPercent = (data["maxRiskPercent"] as? Number)?.toDouble()?.coerceIn(0.25, 25.0) ?: 2.0,
            tradingHoursEnabled = data["tradingHoursEnabled"] as? Boolean ?: false,
            allowedStartHour = (data["allowedStartHour"] as? Number)?.toInt()?.coerceIn(0, 23) ?: 8,
            allowedEndHour = (data["allowedEndHour"] as? Number)?.toInt()?.coerceIn(0, 23) ?: 22
        )
    }

    suspend fun pushProfile(profile: CapitalProfile): Result<Unit> {
        val uid = currentUserIdOrNull() ?: return Result.failure(IllegalStateException("کاربر وارد نشده است."))
        val path = "users/$uid/profile/main"
        return try {
            db.document(path).set(profileToMap(profile)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushTrade(trade: TradeEntry): Result<Unit> {
        val uid = currentUserIdOrNull() ?: return Result.failure(IllegalStateException("کاربر وارد نشده است."))
        val docId = "trade_${trade.id}"
        val path = "users/$uid/trades/$docId"
        return try {
            db.document(path).set(tradeToMap(trade)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTrade(localId: Long): Result<Unit> {
        val uid = currentUserIdOrNull() ?: return Result.failure(IllegalStateException("کاربر وارد نشده است."))
        val docId = "trade_$localId"
        val path = "users/$uid/trades/$docId"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun pushRules(rules: TradingRules): Result<Unit> {
        val uid = currentUserIdOrNull() ?: return Result.failure(IllegalStateException("کاربر وارد نشده است."))
        val path = "users/$uid/rules/main"
        return try {
            db.document(path).set(rulesToMap(rules)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushAll(
        profile: CapitalProfile,
        trades: List<TradeEntry>,
        rules: TradingRules
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val profilePath = "users/$uid/profile/main"
        return try {
            val batch = db.batch()
            batch.set(db.document(profilePath), profileToMap(profile))
            batch.set(db.document("users/$uid/rules/main"), rulesToMap(rules))
            trades.forEach { trade ->
                if (trade.id > 0L) {
                    batch.set(db.document("users/$uid/trades/trade_${trade.id}"), tradeToMap(trade))
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profilePath)
            Result.failure(e)
        }
    }

    suspend fun pullAllForUser(fallbackProfile: CapitalProfile): Result<CloudSnapshotData> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val profilePath = "users/$uid/profile/main"
        val tradesPath = "users/$uid/trades"
        val rulesPath = "users/$uid/rules/main"
        return try {
            val profileDoc = db.document(profilePath).get().await()
            val rulesDoc = db.document(rulesPath).get().await()
            val tradesSnap = db.collection(tradesPath).get().await()

            val cloudProfile = docToProfile(profileDoc, fallbackProfile)
            val cloudRules = docToRules(rulesDoc)
            val cloudTrades = tradesSnap.documents.mapNotNull { docToTrade(it) }
                .sortedByDescending { it.createdAtMs }

            Result.success(
                CloudSnapshotData(
                    profile = cloudProfile,
                    trades = cloudTrades,
                    rules = cloudRules
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, tradesPath)
            Result.failure(e)
        }
    }

    private fun docToSubscription(doc: DocumentSnapshot): SubscriptionEntitlementData? {
        if (!doc.exists()) return null
        val data = doc.data ?: return null
        val tierName = (data["tierName"] as? String) ?: AiTier.STANDARD.name
        val tier = AiTier.entries.firstOrNull { it.name == tierName } ?: AiTier.STANDARD
        val active = data["active"] as? Boolean ?: false
        val source = (data["source"] as? String) ?: "DIRECT_ACCOUNT"
        val activatedEmail = (data["activatedEmail"] as? String) ?: ""
        val expiresAtMs = (data["expiresAtMs"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
        return SubscriptionEntitlementData(
            tier = tier,
            active = active,
            source = source,
            activatedEmail = activatedEmail,
            expiresAtMs = expiresAtMs
        )
    }

    suspend fun fetchSubscription(): Result<SubscriptionEntitlementData?> {
        val uid = currentUserIdOrNull() ?: return Result.success(null)
        val path = "users/$uid/subscription/main"
        return try {
            val doc = db.document(path).get().await()
            Result.success(docToSubscription(doc))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeSubscription(onUpdate: (SubscriptionEntitlementData?) -> Unit): ListenerRegistration? {
        val uid = currentUserIdOrNull() ?: return null
        val path = "users/$uid/subscription/main"
        return db.document(path).addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w("FirestoreSub", "Subscription listener error: ${error.message}")
                return@addSnapshotListener
            }
            onUpdate(snapshot?.let { docToSubscription(it) })
        }
    }

    suspend fun setSubscriptionForAccount(
        targetUid: String,
        targetEmail: String,
        tier: AiTier,
        active: Boolean,
        durationDays: Int = 0,
        source: String = "DIRECT_ACCOUNT"
    ): Result<Unit> {
        val cleanUid = targetUid.trim()
        if (cleanUid.isEmpty() || !cleanUid.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
            return Result.failure(IllegalArgumentException("شناسه حساب (UID) معتبر نیست."))
        }
        val safeSource = if (source == "OWNER_DIRECT") "OWNER_DIRECT" else "DIRECT_ACCOUNT"
        val expiresAtMs = if (active && durationDays > 0) {
            System.currentTimeMillis() + durationDays.toLong() * 24L * 60L * 60L * 1000L
        } else {
            0L
        }
        val path = "users/$cleanUid/subscription/main"
        val payload = mapOf(
            "tierName" to tier.name,
            "active" to active,
            "source" to safeSource,
            "activatedEmail" to targetEmail.trim().take(120),
            "expiresAtMs" to expiresAtMs,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitActivationRequest(
        planDurationDays: Int,
        note: String = ""
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("کاربر وارد نشده است."))
        val safeDays = if (planDurationDays in listOf(0, 30, 90, 365)) planDurationDays else 30
        val path = "activation_requests/${user.uid}"
        val payload = mapOf(
            "uid" to user.uid,
            "email" to user.email.orEmpty().trim().take(120),
            "planDurationDays" to safeDays,
            "status" to "PENDING",
            "note" to note.trim().take(300),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchActivationRequests(): Result<List<ActivationRequestData>> {
        val path = "activation_requests"
        return try {
            val snap = db.collection(path).get().await()
            val list = snap.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                val uid = (data["uid"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val updatedAt = (data["updatedAt"] as? Timestamp)?.toDate()?.time ?: 0L
                ActivationRequestData(
                    uid = uid,
                    email = (data["email"] as? String).orEmpty(),
                    planDurationDays = (data["planDurationDays"] as? Number)?.toInt() ?: 30,
                    status = (data["status"] as? String) ?: "PENDING",
                    note = (data["note"] as? String).orEmpty(),
                    updatedAtMs = updatedAt
                )
            }.sortedByDescending { it.updatedAtMs }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun updateActivationRequestStatus(
        req: ActivationRequestData,
        newStatus: String
    ): Result<Unit> {
        val safeStatus = if (newStatus in listOf("PENDING", "APPROVED", "REJECTED")) newStatus else "PENDING"
        val path = "activation_requests/${req.uid}"
        val payload = mapOf(
            "uid" to req.uid,
            "email" to req.email.trim().take(120),
            "planDurationDays" to (if (req.planDurationDays in listOf(0, 30, 90, 365)) req.planDurationDays else 30),
            "status" to safeStatus,
            "note" to req.note.trim().take(300),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchAppUpdateConfig(): Result<AppUpdateConfigData?> {
        if (auth.currentUser == null) return Result.success(null)
        val path = "app_config/latest"
        return try {
            val snap = db.document(path).get().await()
            val data = snap.data ?: return Result.success(null)
            val latestCode = (data["latestVersionCode"] as? Number)?.toInt() ?: return Result.success(null)
            val minCode = (data["minVersionCode"] as? Number)?.toInt() ?: 1
            val versionName = (data["latestVersionName"] as? String).orEmpty().take(24)
            val message = (data["message"] as? String).orEmpty().take(300)
            val url = (data["downloadUrl"] as? String).orEmpty().trim().take(300)
            val safeUrl = if (url.startsWith("https://")) url else ""
            Result.success(
                AppUpdateConfigData(
                    latestVersionCode = latestCode,
                    minVersionCode = minCode,
                    latestVersionName = versionName.ifBlank { latestCode.toString() },
                    message = message,
                    downloadUrl = safeUrl
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun publishAppUpdateConfig(
        latestVersionCode: Int,
        latestVersionName: String,
        message: String,
        downloadUrl: String,
        mandatory: Boolean
    ): Result<Unit> {
        val cleanUrl = downloadUrl.trim().take(300)
        if (cleanUrl.isNotEmpty() && !cleanUrl.matches(Regex("^https://\\S+$"))) {
            return Result.failure(IllegalArgumentException("لینک دانلود باید با https:// شروع شود."))
        }
        val safeLatestCode = latestVersionCode.coerceIn(1, 100_000)
        val safeMinCode = if (mandatory) safeLatestCode else 1
        val safeName = latestVersionName.trim().take(24).ifEmpty { safeLatestCode.toString() }
        val path = "app_config/latest"
        val payload = mapOf(
            "latestVersionCode" to safeLatestCode,
            "minVersionCode" to safeMinCode,
            "latestVersionName" to safeName,
            "message" to message.trim().take(300),
            "downloadUrl" to cleanUrl,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun docToWalletBalance(doc: DocumentSnapshot): RiscoWalletBalance {
        if (!doc.exists()) return RiscoWalletBalance()
        val data = doc.data ?: return RiscoWalletBalance()
        return RiscoWalletBalance(
            balanceUsd = (data["balanceUsd"] as? Number)?.toDouble()?.coerceAtLeast(0.0) ?: 0.0,
            balanceToman = (data["balanceToman"] as? Number)?.toDouble()?.coerceAtLeast(0.0) ?: 0.0,
            updatedAtMs = (data["updatedAt"] as? Timestamp)?.toDate()?.time ?: 0L
        )
    }

    private fun docToWalletRequest(doc: DocumentSnapshot): WalletTransactionRequest? {
        val data = doc.data ?: return null
        val requestId = (data["requestId"] as? String)?.takeIf { it.isNotBlank() } ?: doc.id
        val uid = (data["uid"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val amount = (data["amount"] as? Number)?.toDouble()?.takeIf { it > 0.0 } ?: return null
        return WalletTransactionRequest(
            requestId = requestId,
            uid = uid,
            email = (data["email"] as? String).orEmpty(),
            type = WalletRequestType.fromCode(data["type"] as? String),
            currency = WalletCurrency.fromCode(data["currency"] as? String),
            amount = amount,
            trackingOrDestination = (data["trackingOrDestination"] as? String).orEmpty(),
            note = (data["note"] as? String).orEmpty(),
            status = WalletRequestStatus.fromCode(data["status"] as? String),
            ownerNote = (data["ownerNote"] as? String).orEmpty(),
            createdAtMs = (data["createdAtMs"] as? Number)?.toLong() ?: 0L
        )
    }

    fun observeWalletBalance(onUpdate: (RiscoWalletBalance) -> Unit): ListenerRegistration? {
        val uid = currentUserIdOrNull() ?: return null
        val path = "users/$uid/wallet/main"
        return db.document(path).addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w("FirestoreWallet", "Wallet balance listener error: ${error.message}")
                return@addSnapshotListener
            }
            onUpdate(snapshot?.let { docToWalletBalance(it) } ?: RiscoWalletBalance())
        }
    }

    fun observeMyWalletRequests(onUpdate: (List<WalletTransactionRequest>) -> Unit): ListenerRegistration? {
        val uid = currentUserIdOrNull() ?: return null
        return db.collection("wallet_requests")
            .whereEqualTo("uid", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("FirestoreWallet", "Wallet requests listener error: ${error.message}")
                    return@addSnapshotListener
                }
                val list = snapshot?.documents
                    ?.mapNotNull { docToWalletRequest(it) }
                    ?.sortedByDescending { it.createdAtMs }
                    .orEmpty()
                onUpdate(list)
            }
    }

    fun observeAllWalletRequestsForOwner(onUpdate: (List<WalletTransactionRequest>) -> Unit): ListenerRegistration? {
        if (auth.currentUser == null) return null
        return db.collection("wallet_requests")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("FirestoreWallet", "Owner wallet requests listener error: ${error.message}")
                    return@addSnapshotListener
                }
                val list = snapshot?.documents
                    ?.mapNotNull { docToWalletRequest(it) }
                    ?.sortedByDescending { it.createdAtMs }
                    .orEmpty()
                onUpdate(list)
            }
    }

    suspend fun fetchAllWalletRequestsForOwner(): Result<List<WalletTransactionRequest>> {
        val path = "wallet_requests"
        return try {
            val snap = db.collection(path).get().await()
            val list = snap.documents
                .mapNotNull { docToWalletRequest(it) }
                .sortedByDescending { it.createdAtMs }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun submitWalletRequest(
        type: WalletRequestType,
        currency: WalletCurrency,
        amount: Double,
        trackingOrDestination: String,
        note: String = ""
    ): Result<String> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("برای ثبت درخواست ابتدا با حساب گوگل وارد شوید."))
        if (!amount.isFinite() || amount <= 0.0 || amount > 1_000_000_000_000.0) {
            return Result.failure(IllegalArgumentException("مبلغ واردشده معتبر نیست."))
        }
        val cleanTracking = trackingOrDestination.trim().take(160)
        if (cleanTracking.isEmpty()) {
            val msg = if (type == WalletRequestType.DEPOSIT) {
                "لطفاً کد پیگیری واریز را وارد کنید."
            } else {
                "لطفاً شماره کارت، شبا یا آدرس مقصد برداشت را وارد کنید."
            }
            return Result.failure(IllegalArgumentException(msg))
        }
        val now = System.currentTimeMillis()
        val tail = now.toString().takeLast(6)
        val randSuffix = (1000..9999).random()
        val requestId = "RSC-$tail-$randSuffix"
        val path = "wallet_requests/$requestId"
        val payload = mapOf(
            "requestId" to requestId,
            "uid" to user.uid,
            "email" to user.email.orEmpty().trim().take(120),
            "type" to type.code,
            "currency" to currency.code,
            "amount" to amount,
            "trackingOrDestination" to cleanTracking,
            "note" to note.trim().take(300),
            "status" to WalletRequestStatus.PENDING.code,
            "ownerNote" to "",
            "createdAtMs" to now,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.document(path).set(payload).await()
            Result.success(requestId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun approveWalletRequest(
        req: WalletTransactionRequest,
        ownerNote: String = "تأیید و اعمال در کیف پول ریسکو"
    ): Result<Unit> {
        val reqPath = "wallet_requests/${req.requestId}"
        val walletPath = "users/${req.uid}/wallet/main"
        return try {
            db.runTransaction { tx ->
                val reqRef = db.document(reqPath)
                val walletRef = db.document(walletPath)
                val reqSnap = tx.get(reqRef)
                val currentStatus = reqSnap.getString("status") ?: WalletRequestStatus.PENDING.code
                check(currentStatus == WalletRequestStatus.PENDING.code) {
                    "این درخواست قبلاً بررسی شده است."
                }
                val walletSnap = tx.get(walletRef)
                val currentUsd = (walletSnap.get("balanceUsd") as? Number)?.toDouble()?.coerceAtLeast(0.0) ?: 0.0
                val currentToman = (walletSnap.get("balanceToman") as? Number)?.toDouble()?.coerceAtLeast(0.0) ?: 0.0
                val (newUsd, newToman) = when (req.type to req.currency) {
                    WalletRequestType.DEPOSIT to WalletCurrency.USD ->
                        (currentUsd + req.amount) to currentToman
                    WalletRequestType.DEPOSIT to WalletCurrency.TOMAN ->
                        currentUsd to (currentToman + req.amount)
                    WalletRequestType.WITHDRAW to WalletCurrency.USD -> {
                        check(currentUsd + 1e-6 >= req.amount) { "موجودی دلار کاربر برای برداشت کافی نیست." }
                        (currentUsd - req.amount).coerceAtLeast(0.0) to currentToman
                    }
                    WalletRequestType.WITHDRAW to WalletCurrency.TOMAN -> {
                        check(currentToman + 1e-6 >= req.amount) { "موجودی تومان کاربر برای برداشت کافی نیست." }
                        currentUsd to (currentToman - req.amount).coerceAtLeast(0.0)
                    }
                    else -> error("نوع درخواست نامعتبر است.")
                }
                tx.set(
                    walletRef,
                    mapOf(
                        "balanceUsd" to newUsd.coerceIn(0.0, 100_000_000.0),
                        "balanceToman" to newToman.coerceIn(0.0, 1_000_000_000_000.0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    reqRef,
                    mapOf(
                        "status" to WalletRequestStatus.APPROVED.code,
                        "ownerNote" to ownerNote.trim().take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, reqPath)
            Result.failure(e)
        }
    }

    suspend fun rejectWalletRequest(
        req: WalletTransactionRequest,
        ownerNote: String = "رد شده توسط مدیر"
    ): Result<Unit> {
        val reqPath = "wallet_requests/${req.requestId}"
        return try {
            db.document(reqPath).update(
                mapOf(
                    "status" to WalletRequestStatus.REJECTED.code,
                    "ownerNote" to ownerNote.trim().take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqPath)
            Result.failure(e)
        }
    }

    private fun docToPrivateMarket(doc: DocumentSnapshot): PrivateServerMarket? {
        val data = doc.data ?: return null
        val symbol = (data["symbol"] as? String)?.takeIf { it.isNotBlank() } ?: doc.id
        val price = (data["priceUsd"] as? Number)?.toDouble()?.takeIf { it > 0.0 } ?: return null
        return PrivateServerMarket(
            symbol = symbol,
            nameFa = (data["nameFa"] as? String)?.takeIf { it.isNotBlank() } ?: symbol,
            priceUsd = price,
            active = data["active"] as? Boolean ?: true,
            updatedAtMs = (data["updatedAt"] as? Timestamp)?.toDate()?.time ?: 0L
        )
    }

    private fun docToPrivateOrder(doc: DocumentSnapshot): PrivateServerOrder? {
        val data = doc.data ?: return null
        val orderId = (data["orderId"] as? String)?.takeIf { it.isNotBlank() } ?: doc.id
        val uid = (data["uid"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val qty = (data["quantity"] as? Number)?.toDouble()?.takeIf { it > 0.0 } ?: return null
        val entry = (data["entryPrice"] as? Number)?.toDouble()?.takeIf { it > 0.0 } ?: return null
        return PrivateServerOrder(
            orderId = orderId,
            uid = uid,
            email = (data["email"] as? String).orEmpty(),
            symbol = (data["symbol"] as? String).orEmpty(),
            side = PrivateServerSide.fromCode(data["side"] as? String),
            quantity = qty,
            entryPrice = entry,
            exitPrice = (data["exitPrice"] as? Number)?.toDouble()?.coerceAtLeast(0.0) ?: 0.0,
            stopLoss = (data["stopLoss"] as? Number)?.toDouble()?.coerceAtLeast(0.0) ?: 0.0,
            takeProfit = (data["takeProfit"] as? Number)?.toDouble()?.coerceAtLeast(0.0) ?: 0.0,
            pnlUsd = (data["pnlUsd"] as? Number)?.toDouble() ?: 0.0,
            status = PrivateServerOrderStatus.fromCode(data["status"] as? String),
            createdAtMs = (data["createdAtMs"] as? Number)?.toLong() ?: 0L,
            closedAtMs = (data["closedAtMs"] as? Number)?.toLong() ?: 0L
        )
    }

    fun observePrivateMarkets(onUpdate: (List<PrivateServerMarket>) -> Unit): ListenerRegistration? {
        if (auth.currentUser == null) return null
        return db.collection("server_markets").addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w("FirestorePrivate", "Private markets listener error: ${error.message}")
                return@addSnapshotListener
            }
            val list = snapshot?.documents
                ?.mapNotNull { docToPrivateMarket(it) }
                ?.sortedBy { it.symbol }
                .orEmpty()
            onUpdate(list)
        }
    }

    fun observeMyPrivateOrders(onUpdate: (List<PrivateServerOrder>) -> Unit): ListenerRegistration? {
        val uid = currentUserIdOrNull() ?: return null
        return db.collection("server_orders")
            .whereEqualTo("uid", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("FirestorePrivate", "Private orders listener error: ${error.message}")
                    return@addSnapshotListener
                }
                val list = snapshot?.documents
                    ?.mapNotNull { docToPrivateOrder(it) }
                    ?.sortedByDescending { it.createdAtMs }
                    .orEmpty()
                onUpdate(list)
            }
    }

    suspend fun fetchAllPrivateOrdersForOwner(): Result<List<PrivateServerOrder>> {
        val path = "server_orders"
        return try {
            val snap = db.collection(path).get().await()
            val list = snap.documents
                .mapNotNull { docToPrivateOrder(it) }
                .sortedByDescending { it.createdAtMs }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun upsertPrivateMarket(market: PrivateServerMarket): Result<Unit> {
        val cleanSymbol = market.symbol.trim().uppercase().replace(Regex("[^A-Z0-9_\\-]"), "").take(24)
        if (cleanSymbol.isEmpty()) {
            return Result.failure(IllegalArgumentException("نماد معتبر نیست."))
        }
        if (!market.priceUsd.isFinite() || market.priceUsd <= 0.0) {
            return Result.failure(IllegalArgumentException("قیمت باید بزرگ‌تر از صفر باشد."))
        }
        val path = "server_markets/$cleanSymbol"
        val payload = mapOf(
            "symbol" to cleanSymbol,
            "nameFa" to market.nameFa.trim().ifEmpty { cleanSymbol }.take(40),
            "priceUsd" to market.priceUsd.coerceIn(0.0001, 100_000_000.0),
            "active" to market.active,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun openPrivateServerOrder(
        symbol: String,
        side: PrivateServerSide,
        quantity: Double,
        entryPrice: Double,
        stopLoss: Double,
        takeProfit: Double
    ): Result<String> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("ابتدا با حساب گوگل وارد شوید."))
        val cleanSymbol = symbol.trim().uppercase().replace(Regex("[^A-Z0-9_\\-]"), "").take(24)
        if (cleanSymbol.isEmpty() || quantity <= 0.0 || entryPrice <= 0.0) {
            return Result.failure(IllegalArgumentException("اطلاعات سفارش کامل نیست."))
        }
        val now = System.currentTimeMillis()
        val tail = now.toString().takeLast(6)
        val suffix = (1000..9999).random()
        val orderId = "SRV-$tail-$suffix"
        val path = "server_orders/$orderId"
        val payload = mapOf(
            "orderId" to orderId,
            "uid" to user.uid,
            "email" to user.email.orEmpty().trim().take(120),
            "symbol" to cleanSymbol,
            "side" to side.code,
            "quantity" to quantity.coerceIn(0.000001, 100_000_000.0),
            "entryPrice" to entryPrice.coerceIn(0.0001, 100_000_000.0),
            "exitPrice" to 0.0,
            "stopLoss" to stopLoss.coerceIn(0.0, 100_000_000.0),
            "takeProfit" to takeProfit.coerceIn(0.0, 100_000_000.0),
            "pnlUsd" to 0.0,
            "status" to PrivateServerOrderStatus.OPEN.code,
            "createdAtMs" to now,
            "closedAtMs" to 0L,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.document(path).set(payload).await()
            Result.success(orderId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun closePrivateServerOrder(
        order: PrivateServerOrder,
        exitPrice: Double
    ): Result<Unit> {
        if (exitPrice <= 0.0) {
            return Result.failure(IllegalArgumentException("قیمت خروج معتبر نیست."))
        }
        val netPnl = order.netPnlUsd(exitPrice, StoreConfig.SIMULATOR_COMMISSION_PERCENT)
            .coerceIn(-100_000_000.0, 100_000_000.0)
        val path = "server_orders/${order.orderId}"
        val now = System.currentTimeMillis()
        return try {
            db.document(path).update(
                mapOf(
                    "status" to PrivateServerOrderStatus.PENDING_SETTLEMENT.code,
                    "exitPrice" to exitPrice.coerceIn(0.0001, 100_000_000.0),
                    "pnlUsd" to netPnl,
                    "closedAtMs" to now,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun settlePrivateServerOrder(order: PrivateServerOrder): Result<Unit> {
        val orderPath = "server_orders/${order.orderId}"
        val walletPath = "users/${order.uid}/wallet/main"
        return try {
            db.runTransaction { tx ->
                val orderRef = db.document(orderPath)
                val walletRef = db.document(walletPath)
                val orderSnap = tx.get(orderRef)
                val currentStatus = orderSnap.getString("status") ?: ""
                check(currentStatus == PrivateServerOrderStatus.PENDING_SETTLEMENT.code) {
                    "این معامله در وضعیت انتظار تسویه نیست."
                }
                val pnl = (orderSnap.get("pnlUsd") as? Number)?.toDouble() ?: order.pnlUsd
                val walletSnap = tx.get(walletRef)
                val currentUsd = (walletSnap.get("balanceUsd") as? Number)?.toDouble()?.coerceAtLeast(0.0) ?: 0.0
                val currentToman = (walletSnap.get("balanceToman") as? Number)?.toDouble()?.coerceAtLeast(0.0) ?: 0.0
                val newUsd = (currentUsd + pnl).coerceIn(0.0, 100_000_000.0)

                tx.set(
                    walletRef,
                    mapOf(
                        "balanceUsd" to newUsd,
                        "balanceToman" to currentToman,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    orderRef,
                    mapOf(
                        "status" to PrivateServerOrderStatus.SETTLED.code,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, orderPath)
            Result.failure(e)
        }
    }

    suspend fun cancelPrivateServerOrder(order: PrivateServerOrder): Result<Unit> {
        val orderPath = "server_orders/${order.orderId}"
        return try {
            db.document(orderPath).update(
                mapOf(
                    "status" to PrivateServerOrderStatus.CANCELLED.code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, orderPath)
            Result.failure(e)
        }
    }

    fun observeCryptoWalletConfig(onUpdate: (CryptoWalletConfig) -> Unit): ListenerRegistration? {
        if (auth.currentUser == null) return null
        return db.document("wallet_config/crypto").addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w("FirestoreWallet", "Crypto wallet config listener error: ${error.message}")
                return@addSnapshotListener
            }
            val data = snapshot?.data ?: return@addSnapshotListener
            onUpdate(
                CryptoWalletConfig(
                    bnbBep20Address = (data["bnbBep20Address"] as? String).orEmpty().trim(),
                    usdtBep20Address = (data["usdtBep20Address"] as? String).orEmpty().trim(),
                    usdtTrc20Address = (data["usdtTrc20Address"] as? String).orEmpty().trim(),
                    btcAddress = (data["btcAddress"] as? String).orEmpty().trim(),
                    updatedAtMs = (data["updatedAt"] as? com.google.firebase.Timestamp)?.toDate()?.time ?: 0L
                )
            )
        }
    }

    suspend fun saveCryptoWalletConfig(config: CryptoWalletConfig): Result<Unit> {
        val path = "wallet_config/crypto"
        val payload = mapOf(
            "bnbBep20Address" to config.bnbBep20Address.trim().take(128),
            "usdtBep20Address" to config.usdtBep20Address.trim().take(128),
            "usdtTrc20Address" to config.usdtTrc20Address.trim().take(128),
            "btcAddress" to config.btcAddress.trim().take(128),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun docToKyc(doc: DocumentSnapshot): KycRequestData? {
        if (!doc.exists()) return null
        val data = doc.data ?: return null
        return KycRequestData(
            uid = (data["uid"] as? String).orEmpty(),
            email = (data["email"] as? String).orEmpty(),
            fullName = (data["fullName"] as? String).orEmpty(),
            nationalCode = (data["nationalCode"] as? String).orEmpty(),
            idCardImageBase64 = (data["idCardImageBase64"] as? String).orEmpty(),
            selfieImageBase64 = (data["selfieImageBase64"] as? String).orEmpty(),
            status = VerificationStatus.fromName(data["status"] as? String),
            ownerNote = (data["ownerNote"] as? String).orEmpty(),
            submittedAtMs = (data["submittedAtMs"] as? Number)?.toLong() ?: 0L,
            updatedAtMs = (data["updatedAt"] as? Timestamp)?.toDate()?.time ?: 0L
        )
    }

    fun observeMyKycRequest(onUpdate: (KycRequestData?) -> Unit): ListenerRegistration? {
        val uid = currentUserIdOrNull() ?: return null
        return db.document("kyc_requests/$uid").addSnapshotListener { snap, error ->
            if (error != null) {
                Log.w("FirestoreKyc", "KYC listener error: ${error.message}")
                return@addSnapshotListener
            }
            onUpdate(snap?.let { docToKyc(it) })
        }
    }

    suspend fun submitKycRequest(
        fullName: String,
        nationalCode: String,
        idCardBase64: String,
        selfieBase64: String
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("ابتدا وارد حساب کاربری شوید."))
        val path = "kyc_requests/${user.uid}"
        val cleanCode = AccountValidators.normalizeDigits(nationalCode).filter { it.isDigit() }
        val payload = mapOf(
            "uid" to user.uid,
            "email" to user.email.orEmpty().take(120),
            "fullName" to fullName.trim().take(80),
            "nationalCode" to cleanCode,
            "idCardImageBase64" to idCardBase64,
            "selfieImageBase64" to selfieBase64,
            "status" to VerificationStatus.PENDING.name,
            "ownerNote" to "",
            "submittedAtMs" to System.currentTimeMillis(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchAllKycRequestsForOwner(): Result<List<KycRequestData>> {
        val path = "kyc_requests"
        return try {
            val snap = db.collection(path).get().await()
            val list = snap.documents.mapNotNull { docToKyc(it) }
                .sortedByDescending { it.submittedAtMs }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun reviewKycRequest(
        targetUid: String,
        approve: Boolean,
        ownerNote: String = ""
    ): Result<Unit> {
        val path = "kyc_requests/$targetUid"
        val status = if (approve) VerificationStatus.APPROVED.name else VerificationStatus.REJECTED.name
        return try {
            db.document(path).update(
                mapOf(
                    "status" to status,
                    "ownerNote" to ownerNote.trim().take(240),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun docToBankAccount(doc: DocumentSnapshot): BankAccountData? {
        if (!doc.exists()) return null
        val data = doc.data ?: return null
        return BankAccountData(
            uid = (data["uid"] as? String).orEmpty(),
            email = (data["email"] as? String).orEmpty(),
            bankName = (data["bankName"] as? String).orEmpty(),
            cardHolderName = (data["cardHolderName"] as? String).orEmpty(),
            cardNumber = (data["cardNumber"] as? String).orEmpty(),
            shebaNumber = (data["shebaNumber"] as? String).orEmpty(),
            status = VerificationStatus.fromName(data["status"] as? String),
            ownerNote = (data["ownerNote"] as? String).orEmpty(),
            submittedAtMs = (data["submittedAtMs"] as? Number)?.toLong() ?: 0L,
            updatedAtMs = (data["updatedAt"] as? Timestamp)?.toDate()?.time ?: 0L
        )
    }

    fun observeMyBankAccount(onUpdate: (BankAccountData?) -> Unit): ListenerRegistration? {
        val uid = currentUserIdOrNull() ?: return null
        return db.document("bank_accounts/$uid").addSnapshotListener { snap, error ->
            if (error != null) {
                Log.w("FirestoreBank", "Bank account listener error: ${error.message}")
                return@addSnapshotListener
            }
            onUpdate(snap?.let { docToBankAccount(it) })
        }
    }

    suspend fun submitBankAccount(
        bankName: String,
        cardHolderName: String,
        cardNumber: String,
        shebaNumber: String
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("ابتدا وارد حساب کاربری شوید."))
        val path = "bank_accounts/${user.uid}"
        val cleanCard = AccountValidators.normalizeDigits(cardNumber).filter { it.isDigit() }
        val cleanSheba = AccountValidators.normalizeSheba(shebaNumber)
        val payload = mapOf(
            "uid" to user.uid,
            "email" to user.email.orEmpty().take(120),
            "bankName" to bankName.trim().take(50),
            "cardHolderName" to cardHolderName.trim().take(80),
            "cardNumber" to cleanCard,
            "shebaNumber" to cleanSheba,
            "status" to VerificationStatus.PENDING.name,
            "ownerNote" to "",
            "submittedAtMs" to System.currentTimeMillis(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchAllBankAccountsForOwner(): Result<List<BankAccountData>> {
        val path = "bank_accounts"
        return try {
            val snap = db.collection(path).get().await()
            val list = snap.documents.mapNotNull { docToBankAccount(it) }
                .sortedByDescending { it.submittedAtMs }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun reviewBankAccount(
        targetUid: String,
        approve: Boolean,
        ownerNote: String = ""
    ): Result<Unit> {
        val path = "bank_accounts/$targetUid"
        val status = if (approve) VerificationStatus.APPROVED.name else VerificationStatus.REJECTED.name
        return try {
            db.document(path).update(
                mapOf(
                    "status" to status,
                    "ownerNote" to ownerNote.trim().take(240),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
