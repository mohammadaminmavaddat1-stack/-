package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiChatMessage
import com.example.data.AiChatRole
import com.example.data.AiCoachRepository
import com.example.data.AiCoachResult
import com.example.data.AiCoachStatus
import com.example.data.AiTier
import com.example.data.AppDatabase
import com.example.data.BackupManager
import com.example.data.CapitalProfile
import com.example.data.CloudSyncStatus
import com.example.data.CurrencyUnit
import com.example.data.EmotionState
import com.example.data.ExchangeBalanceItem
import com.example.data.ExchangeCredentials
import com.example.data.ExchangeOpenOrder
import com.example.data.ExchangeOrderRequest
import com.example.data.ExchangeOrderSide
import com.example.data.ExchangeProvider
import com.example.data.ExchangeTradeClient
import com.example.data.ExchangeVault
import com.example.data.FirebaseAiCoachRepository
import com.example.data.FirestoreSyncRepository
import com.example.data.LiveFxQuote
import com.example.data.LivePriceQuote
import com.example.data.LivePriceService
import com.example.data.LiveUsdtTomanQuote
import com.example.data.ActivationRequestData
import com.example.data.AppUpdateConfigData
import com.example.data.GlobalMarketContextBuilder
import com.example.data.RiskContextBuilder
import com.example.data.ShieldNotifier
import com.example.data.ShieldRepository
import com.example.data.SubscriptionEntitlementData
import com.example.data.SubscriptionManager
import com.example.data.SubscriptionState
import com.example.domain.PersianDateUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration
import com.example.data.TradeDirection
import com.example.data.TradeEntry
import com.example.data.TradeMode
import com.example.data.TradeStatus
import com.example.data.TradingRules
import com.example.data.TradingRulesEngine
import com.example.data.TradingRulesPrefs
import com.example.data.BankAccountData
import com.example.data.CryptoWalletConfig
import com.example.data.KycRequestData
import com.example.data.LiveNewsService
import com.example.data.MarketNewsAiAnalysis
import com.example.data.MarketNewsItem
import com.example.data.RiscoWalletBalance
import com.example.data.WalletCurrency
import com.example.data.WalletRequestStatus
import com.example.data.WalletRequestType
import com.example.data.WalletTransactionRequest
import com.example.data.DEFAULT_PRIVATE_MARKETS
import com.example.data.PrivateServerMarket
import com.example.data.PrivateServerOrder
import com.example.data.PrivateServerSide
import com.example.domain.DrawdownLimitStatus
import com.example.domain.EmotionPerformance
import com.example.domain.FeeImpactResult
import com.example.domain.GlobalMarketTechnicalSnapshot
import com.example.domain.PnlAccountingEngine
import com.example.domain.SpotHolding
import com.example.domain.UserPnlSummary
import com.example.domain.JournalStats
import com.example.domain.NumberFormatUtils
import com.example.domain.OpenRiskExposure
import com.example.domain.PartialTakeProfitPlan
import com.example.domain.PinSecurityHelper
import com.example.domain.PortfolioConcentrationReport
import com.example.domain.PositionCalculationResult
import com.example.domain.ProJournalMetrics
import com.example.domain.ProToolsEngine
import com.example.domain.RiskCalculatorEngine
import com.example.domain.RiskWarning
import com.example.domain.SafetyScoreBreakdown
import com.example.domain.SurvivalSimulationResult
import com.example.ui.theme.ThemeMode
import com.example.widget.ShieldWidgetUpdater
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ShieldTab(val route: String) {
    DASHBOARD("dashboard"),
    MARKETS("markets"),
    TRADE("trade"),
    EASY_BUY("easy_buy"),
    WALLET("wallet"),
    CALCULATOR("calculator"),
    TOOLS("tools"),
    GUARD("guard"),
    JOURNAL("journal")
}

data class CalculatorInputs(
    val symbol: String = "BTC/USDT",
    val useProfileCapital: Boolean = true,
    val customCapitalText: String = "",
    val riskPercent: Double = 1.0,
    val entryPriceText: String = "",
    val stopLossText: String = "",
    val takeProfitText: String = "",
    val direction: TradeDirection = TradeDirection.LONG,
    val leverage: Int = 1,
    val feeRatePercentPerSide: Double = 0.1,
    val slippagePercent: Double = 0.05,
    val fundingRatePercentPer8h: Double = 0.0,
    val holdIntervals8h: Int = 0,
    val tp1Text: String = "",
    val tp2Text: String = "",
    val tp3Text: String = "",
    val mode: TradeMode = TradeMode.PAPER,
    val emotion: EmotionState = EmotionState.CALM,
    val portfolioName: String = "اصلی",
    val notes: String = ""
)

data class SimulatorInputs(
    val winRatePercent: Double = 45.0,
    val riskPercent: Double = 1.5,
    val compareRiskPercent: Double = 5.0,
    val riskRewardRatio: Double = 2.0,
    val tradesCount: Int = 30,
    val seed: Int = 101
)

class ShieldViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: ShieldRepository = ShieldRepository(
        AppDatabase.getInstance(application).capitalDao(),
        AppDatabase.getInstance(application).tradeDao()
    ),
    private val aiCoachRepository: AiCoachRepository = FirebaseAiCoachRepository(),
    private val subscriptionManager: SubscriptionManager = SubscriptionManager(application),
    private val tradingRulesPrefs: TradingRulesPrefs = TradingRulesPrefs(application),
    private val cloudSyncRepository: FirestoreSyncRepository = FirestoreSyncRepository(application)
) : AndroidViewModel(application) {

    val profile: StateFlow<CapitalProfile> = repository.profileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CapitalProfile())

    val trades: StateFlow<List<TradeEntry>> = repository.tradesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val safetyScore: StateFlow<SafetyScoreBreakdown> = combine(profile, trades) { prof, list ->
        RiskCalculatorEngine.calculateSafetyScore(prof, list)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        RiskCalculatorEngine.calculateSafetyScore(CapitalProfile(), emptyList())
    )

    val portfolioFilteredTrades: StateFlow<List<TradeEntry>> = combine(trades, profile) { list, prof ->
        val active = prof.activePortfolio
        if (active.isBlank() || active == "همه") list
        else list.filter { it.portfolioName == active }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val journalStats: StateFlow<JournalStats> = combine(portfolioFilteredTrades, profile) { list, _ ->
        RiskCalculatorEngine.calculateJournalStats(list)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        RiskCalculatorEngine.calculateJournalStats(emptyList())
    )

    val proJournalMetrics: StateFlow<ProJournalMetrics> = combine(portfolioFilteredTrades, profile) { list, prof ->
        RiskCalculatorEngine.calculateProMetrics(list, prof.riskCapital)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        RiskCalculatorEngine.calculateProMetrics(emptyList(), 0.0)
    )

    val emotionPerformance: StateFlow<List<EmotionPerformance>> = combine(portfolioFilteredTrades, profile) { list, _ ->
        RiskCalculatorEngine.calculateEmotionPerformance(list)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val realEquityCurve: StateFlow<List<Double>> = combine(portfolioFilteredTrades, profile) { list, prof ->
        val base = if (prof.riskCapital > 0.0) prof.riskCapital else 0.0
        RiskCalculatorEngine.buildRealEquityCurve(list, base)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val openRiskExposure: StateFlow<OpenRiskExposure> = combine(trades, profile) { list, prof ->
        ProToolsEngine.calculateOpenRiskExposure(list, prof.riskCapital)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        OpenRiskExposure(0, 0, 0, 0.0, 0.0, false, null)
    )

    val assetConcentration: StateFlow<PortfolioConcentrationReport> = combine(portfolioFilteredTrades, profile) { list, _ ->
        ProToolsEngine.calculateAssetConcentration(list)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        PortfolioConcentrationReport(emptyList(), emptyList(), 0.0, false, null)
    )

    private val _tradingRules = MutableStateFlow(tradingRulesPrefs.load())
    val tradingRules: StateFlow<TradingRules> = _tradingRules.asStateFlow()

    private val _syncStatus = MutableStateFlow(CloudSyncStatus.IDLE)
    val syncStatus: StateFlow<CloudSyncStatus> = _syncStatus.asStateFlow()

    private val _lastSyncedAtMs = MutableStateFlow<Long?>(null)
    val lastSyncedAtMs: StateFlow<Long?> = _lastSyncedAtMs.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val _nowMs = MutableStateFlow(System.currentTimeMillis())

    val drawdownStatus: StateFlow<DrawdownLimitStatus> = combine(profile, trades, _nowMs) { prof, list, now ->
        RiskCalculatorEngine.calculateDrawdownStatus(prof, list, now)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DrawdownLimitStatus(0.0, 0.0, 3.0, false, 0.0, 0.0, 6.0, false)
    )

    val coolingOffRemainingMs: StateFlow<Long> = combine(profile, _nowMs) { prof, now ->
        (prof.coolingOffUntilMs - now).coerceAtLeast(0L)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    private val _selectedTab = MutableStateFlow(ShieldTab.DASHBOARD)
    val selectedTab: StateFlow<ShieldTab> = _selectedTab.asStateFlow()

    private val _calculatorInputs = MutableStateFlow(CalculatorInputs())
    val calculatorInputs: StateFlow<CalculatorInputs> = _calculatorInputs.asStateFlow()

    val calculationResult: StateFlow<PositionCalculationResult> =
        combine(_calculatorInputs, profile) { inputs, prof ->
            val capital = if (inputs.useProfileCapital) {
                prof.riskCapital
            } else {
                NumberFormatUtils.parseDoubleOrZero(inputs.customCapitalText)
            }
            RiskCalculatorEngine.calculatePosition(
                capital = capital,
                riskPercent = inputs.riskPercent,
                entryPrice = NumberFormatUtils.parseDoubleOrZero(inputs.entryPriceText),
                stopLoss = NumberFormatUtils.parseDoubleOrZero(inputs.stopLossText),
                takeProfit = NumberFormatUtils.parseDoubleOrZero(inputs.takeProfitText),
                direction = inputs.direction,
                leverage = inputs.leverage,
                minPreferredRR = prof.minRiskReward
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            PositionCalculationResult(validationError = "ابتدا اطلاعات معامله را وارد کنید.")
        )

    val todayTradesCount: StateFlow<Int> = combine(trades, _nowMs) { list, now ->
        TradingRulesEngine.countTradesToday(list, now)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val calculatorRuleViolations: StateFlow<List<RiskWarning>> =
        combine(_tradingRules, _calculatorInputs, todayTradesCount, _nowMs) { rules, inputs, todayCount, now ->
            TradingRulesEngine.evaluate(
                rules = rules,
                todayTradesCount = todayCount,
                proposedLeverage = inputs.leverage,
                proposedRiskPercent = inputs.riskPercent,
                currentHour = TradingRulesEngine.currentHourOfDay(now)
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _checklist = MutableStateFlow(List(5) { false })
    val checklist: StateFlow<List<Boolean>> = _checklist.asStateFlow()

    private val _simulatorInputs = MutableStateFlow(SimulatorInputs())
    val simulatorInputs: StateFlow<SimulatorInputs> = _simulatorInputs.asStateFlow()

    val simulationResult: StateFlow<SurvivalSimulationResult> =
        combine(_simulatorInputs, profile) { sim, prof ->
            val base = if (prof.riskCapital > 0.0) prof.riskCapital else 10000.0
            RiskCalculatorEngine.runSurvivalSimulation(
                initialBalance = base,
                riskPercent = sim.riskPercent,
                winRatePercent = sim.winRatePercent,
                riskRewardRatio = sim.riskRewardRatio,
                tradesCount = sim.tradesCount,
                seed = sim.seed
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            RiskCalculatorEngine.runSurvivalSimulation(10000.0, 1.5, 45.0, 2.0, 30, 101)
        )

    val simCompareResult: StateFlow<SurvivalSimulationResult> =
        combine(_simulatorInputs, profile) { sim, prof ->
            val base = if (prof.riskCapital > 0.0) prof.riskCapital else 10000.0
            RiskCalculatorEngine.runSurvivalSimulation(
                initialBalance = base,
                riskPercent = sim.compareRiskPercent,
                winRatePercent = sim.winRatePercent,
                riskRewardRatio = sim.riskRewardRatio,
                tradesCount = sim.tradesCount,
                seed = sim.seed
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            RiskCalculatorEngine.runSurvivalSimulation(10000.0, 5.0, 45.0, 2.0, 30, 101)
        )

    val feeImpact: StateFlow<FeeImpactResult> =
        combine(_calculatorInputs, calculationResult) { inputs, calc ->
            val effectiveIntervals = if (inputs.leverage > 1) inputs.holdIntervals8h else 0
            ProToolsEngine.calculateFeeImpact(
                direction = inputs.direction,
                entryPrice = NumberFormatUtils.parseDoubleOrZero(inputs.entryPriceText),
                stopLoss = NumberFormatUtils.parseDoubleOrZero(inputs.stopLossText),
                takeProfit = NumberFormatUtils.parseDoubleOrZero(inputs.takeProfitText),
                units = calc.units,
                positionValue = calc.positionValue,
                maxRiskAmount = calc.maxRiskAmount,
                feeRatePercentPerSide = inputs.feeRatePercentPerSide,
                slippagePercent = inputs.slippagePercent,
                fundingRatePercentPer8h = inputs.fundingRatePercentPer8h,
                holdIntervals8h = effectiveIntervals
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            FeeImpactResult(0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
        )

    val partialTpPlan: StateFlow<PartialTakeProfitPlan?> =
        combine(_calculatorInputs, calculationResult) { inputs, calc ->
            if (!calc.isValid) return@combine null
            val effectiveIntervals = if (inputs.leverage > 1) inputs.holdIntervals8h else 0
            ProToolsEngine.buildPartialTakeProfitPlan(
                direction = inputs.direction,
                entryPrice = NumberFormatUtils.parseDoubleOrZero(inputs.entryPriceText),
                stopLoss = NumberFormatUtils.parseDoubleOrZero(inputs.stopLossText),
                units = calc.units,
                maxRiskAmount = calc.maxRiskAmount,
                tp1Price = NumberFormatUtils.parseDoubleOrZero(inputs.tp1Text),
                tp2Price = NumberFormatUtils.parseDoubleOrZero(inputs.tp2Text),
                tp3Price = NumberFormatUtils.parseDoubleOrZero(inputs.tp3Text),
                feeRatePercentPerSide = inputs.feeRatePercentPerSide,
                slippagePercent = inputs.slippagePercent,
                fundingRatePercentPer8h = inputs.fundingRatePercentPer8h,
                holdIntervals8h = effectiveIntervals
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Live global technical indicator snapshot (Binance public klines / CoinGecko OHLC)
    private val _marketTechnicals = MutableStateFlow<GlobalMarketTechnicalSnapshot?>(null)
    val marketTechnicals: StateFlow<GlobalMarketTechnicalSnapshot?> = _marketTechnicals.asStateFlow()

    private val _marketTechnicalsLoading = MutableStateFlow(false)
    val marketTechnicalsLoading: StateFlow<Boolean> = _marketTechnicalsLoading.asStateFlow()

    private val _marketTechnicalsError = MutableStateFlow<String?>(null)
    val marketTechnicalsError: StateFlow<String?> = _marketTechnicalsError.asStateFlow()

    // Live market quotes state (CoinGecko)
    private val _livePrices = MutableStateFlow<List<LivePriceQuote>>(emptyList())
    val livePrices: StateFlow<List<LivePriceQuote>> = _livePrices.asStateFlow()

    private val _livePricesLoading = MutableStateFlow(false)
    val livePricesLoading: StateFlow<Boolean> = _livePricesLoading.asStateFlow()

    private val _livePricesError = MutableStateFlow<String?>(null)
    val livePricesError: StateFlow<String?> = _livePricesError.asStateFlow()

    private val _livePricesUpdatedAtMs = MutableStateFlow<Long?>(null)
    val livePricesUpdatedAtMs: StateFlow<Long?> = _livePricesUpdatedAtMs.asStateFlow()

    // Live FX rate state (Frankfurter / ECB EUR -> USD)
    private val _liveFxQuote = MutableStateFlow<LiveFxQuote?>(null)
    val liveFxQuote: StateFlow<LiveFxQuote?> = _liveFxQuote.asStateFlow()

    private val _liveFxLoading = MutableStateFlow(false)
    val liveFxLoading: StateFlow<Boolean> = _liveFxLoading.asStateFlow()

    private val _liveFxError = MutableStateFlow<String?>(null)
    val liveFxError: StateFlow<String?> = _liveFxError.asStateFlow()

    private val _liveUsdtTomanQuote = MutableStateFlow<LiveUsdtTomanQuote?>(null)
    val liveUsdtTomanQuote: StateFlow<LiveUsdtTomanQuote?> = _liveUsdtTomanQuote.asStateFlow()

    private val _liveUsdtTomanLoading = MutableStateFlow(false)
    val liveUsdtTomanLoading: StateFlow<Boolean> = _liveUsdtTomanLoading.asStateFlow()

    private val _liveUsdtTomanError = MutableStateFlow<String?>(null)
    val liveUsdtTomanError: StateFlow<String?> = _liveUsdtTomanError.asStateFlow()

    // Direct Exchange API Vault & Spot Execution state
    private val exchangeVault = ExchangeVault(application)
    private val _activeExchangeProvider = MutableStateFlow(exchangeVault.getActiveProvider())
    val activeExchangeProvider: StateFlow<ExchangeProvider> = _activeExchangeProvider.asStateFlow()

    private val _connectedExchanges = MutableStateFlow(
        ExchangeProvider.entries.filter { exchangeVault.isConnected(it) }.toSet()
    )
    val connectedExchanges: StateFlow<Set<ExchangeProvider>> = _connectedExchanges.asStateFlow()

    private val _exchangeBalances = MutableStateFlow<List<ExchangeBalanceItem>>(emptyList())
    val exchangeBalances: StateFlow<List<ExchangeBalanceItem>> = _exchangeBalances.asStateFlow()

    private val _exchangeOpenOrders = MutableStateFlow<List<ExchangeOpenOrder>>(emptyList())
    val exchangeOpenOrders: StateFlow<List<ExchangeOpenOrder>> = _exchangeOpenOrders.asStateFlow()

    private val _exchangeBusy = MutableStateFlow(false)
    val exchangeBusy: StateFlow<Boolean> = _exchangeBusy.asStateFlow()

    private val _exchangeError = MutableStateFlow<String?>(null)
    val exchangeError: StateFlow<String?> = _exchangeError.asStateFlow()

    private val _exchangeStatus = MutableStateFlow<String?>(null)
    val exchangeStatus: StateFlow<String?> = _exchangeStatus.asStateFlow()

    // App PIN Lock state
    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _pinError = MutableStateFlow<String?>(null)
    val pinError: StateFlow<String?> = _pinError.asStateFlow()

    private var failedPinAttempts = 0
    private var pinCooldownUntilMs = 0L

    private val _profileLoaded = MutableStateFlow(false)
    val profileLoaded: StateFlow<Boolean> = _profileLoaded.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    // AI Risk Coach state
    val aiCoachStatus: AiCoachStatus get() = aiCoachRepository.status

    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _aiBusy = MutableStateFlow(false)
    val aiBusy: StateFlow<Boolean> = _aiBusy.asStateFlow()

    private val _aiAttachContext = MutableStateFlow(true)
    val aiAttachContext: StateFlow<Boolean> = _aiAttachContext.asStateFlow()

    private var cachedCloudEntitlement: SubscriptionEntitlementData? = null
    private var entitlementChecked = false
    private var subscriptionListener: ListenerRegistration? = null

    private fun buildSubscriptionState(): SubscriptionState {
        val user = FirebaseAuth.getInstance().currentUser
        return subscriptionManager.loadState(
            email = user?.email,
            uid = user?.uid,
            emailVerified = user?.isEmailVerified == true,
            cloudEntitlement = cachedCloudEntitlement,
            cloudChecked = entitlementChecked
        )
    }

    private val _subscriptionState = MutableStateFlow(buildSubscriptionState())
    val subscriptionState: StateFlow<SubscriptionState> = _subscriptionState.asStateFlow()

    private val _activationRequests = MutableStateFlow<List<ActivationRequestData>>(emptyList())
    val activationRequests: StateFlow<List<ActivationRequestData>> = _activationRequests.asStateFlow()

    private val _activationRequestsLoading = MutableStateFlow(false)
    val activationRequestsLoading: StateFlow<Boolean> = _activationRequestsLoading.asStateFlow()

    private val _appUpdateConfig = MutableStateFlow<AppUpdateConfigData?>(null)
    val appUpdateConfig: StateFlow<AppUpdateConfigData?> = _appUpdateConfig.asStateFlow()

    private var walletBalanceListener: ListenerRegistration? = null
    private var myWalletRequestsListener: ListenerRegistration? = null
    private var ownerWalletRequestsListener: ListenerRegistration? = null
    private var cryptoWalletConfigListener: ListenerRegistration? = null
    private var myWalletStatusesInitialized = false
    private val seenMyWalletStatuses = mutableMapOf<String, WalletRequestStatus>()
    private var ownerWalletIdsInitialized = false
    private val seenOwnerWalletIds = mutableSetOf<String>()

    private val _cryptoWalletConfig = MutableStateFlow(CryptoWalletConfig())
    val cryptoWalletConfig: StateFlow<CryptoWalletConfig> = _cryptoWalletConfig.asStateFlow()

    private val _walletBalance = MutableStateFlow(RiscoWalletBalance())
    val walletBalance: StateFlow<RiscoWalletBalance> = _walletBalance.asStateFlow()

    private val _myWalletRequests = MutableStateFlow<List<WalletTransactionRequest>>(emptyList())
    val myWalletRequests: StateFlow<List<WalletTransactionRequest>> = _myWalletRequests.asStateFlow()

    private val _ownerWalletRequests = MutableStateFlow<List<WalletTransactionRequest>>(emptyList())
    val ownerWalletRequests: StateFlow<List<WalletTransactionRequest>> = _ownerWalletRequests.asStateFlow()

    private val _walletBusy = MutableStateFlow(false)
    val walletBusy: StateFlow<Boolean> = _walletBusy.asStateFlow()

    private var privateMarketsListener: ListenerRegistration? = null
    private var myPrivateOrdersListener: ListenerRegistration? = null

    private val _privateMarkets = MutableStateFlow<List<PrivateServerMarket>>(DEFAULT_PRIVATE_MARKETS)
    val privateMarkets: StateFlow<List<PrivateServerMarket>> = _privateMarkets.asStateFlow()

    private val _myPrivateOrders = MutableStateFlow<List<PrivateServerOrder>>(emptyList())
    val myPrivateOrders: StateFlow<List<PrivateServerOrder>> = _myPrivateOrders.asStateFlow()

    private val _ownerPrivateOrders = MutableStateFlow<List<PrivateServerOrder>>(emptyList())
    val ownerPrivateOrders: StateFlow<List<PrivateServerOrder>> = _ownerPrivateOrders.asStateFlow()

    private val _privateServerBusy = MutableStateFlow(false)
    val privateServerBusy: StateFlow<Boolean> = _privateServerBusy.asStateFlow()

    // Live News & Strong AI News Analysis
    private val _newsItems = MutableStateFlow<List<MarketNewsItem>>(emptyList())
    val newsItems: StateFlow<List<MarketNewsItem>> = _newsItems.asStateFlow()

    private val _newsLoading = MutableStateFlow(false)
    val newsLoading: StateFlow<Boolean> = _newsLoading.asStateFlow()

    private val _newsError = MutableStateFlow<String?>(null)
    val newsError: StateFlow<String?> = _newsError.asStateFlow()

    private val _newsAiAnalysis = MutableStateFlow<MarketNewsAiAnalysis?>(null)
    val newsAiAnalysis: StateFlow<MarketNewsAiAnalysis?> = _newsAiAnalysis.asStateFlow()

    private val _newsAiAnalyzing = MutableStateFlow(false)
    val newsAiAnalyzing: StateFlow<Boolean> = _newsAiAnalyzing.asStateFlow()

    // Account KYC & Bank Verification
    private var myKycListener: ListenerRegistration? = null
    private var myBankListener: ListenerRegistration? = null

    private val _myKycRequest = MutableStateFlow<KycRequestData?>(null)
    val myKycRequest: StateFlow<KycRequestData?> = _myKycRequest.asStateFlow()

    private val _ownerKycRequests = MutableStateFlow<List<KycRequestData>>(emptyList())
    val ownerKycRequests: StateFlow<List<KycRequestData>> = _ownerKycRequests.asStateFlow()

    private val _myBankAccount = MutableStateFlow<BankAccountData?>(null)
    val myBankAccount: StateFlow<BankAccountData?> = _myBankAccount.asStateFlow()

    private val _ownerBankAccounts = MutableStateFlow<List<BankAccountData>>(emptyList())
    val ownerBankAccounts: StateFlow<List<BankAccountData>> = _ownerBankAccounts.asStateFlow()

    private val _accountBusy = MutableStateFlow(false)
    val accountBusy: StateFlow<Boolean> = _accountBusy.asStateFlow()

    private val _easyBuyPreselectedSymbol = MutableStateFlow<String?>(null)
    val easyBuyPreselectedSymbol: StateFlow<String?> = _easyBuyPreselectedSymbol.asStateFlow()

    private var nextAiMessageId = 1L

    init {
        viewModelScope.launch {
            val initialProfile = repository.profileFlow.first()
            if (initialProfile.pinLockEnabled && initialProfile.pinHashHex.isNotBlank()) {
                _isLocked.value = true
            }
            if (initialProfile.activePortfolio != "همه") {
                _calculatorInputs.update { it.copy(portfolioName = initialProfile.activePortfolio) }
            }
            _profileLoaded.value = true
            refreshSubscriptionEntitlement(showToast = false)
            startSubscriptionListener()
            startWalletListeners()
            startPrivateServerListeners()
            fetchAppUpdateConfigSilent()
            if (_subscriptionState.value.isOwnerAccount) {
                loadActivationRequests()
                loadOwnerWalletRequests()
                loadOwnerPrivateOrders()
                loadOwnerAccountReviews()
            }
            // Perform initial gentle cloud pull if local device is empty.
            val localTrades = repository.tradesFlow.first()
            if (localTrades.isEmpty() && initialProfile.totalCapital == 0.0) {
                pullCloudIfAvailableSilent(initialProfile)
            }
        }
        viewModelScope.launch {
            combine(safetyScore, drawdownStatus, openRiskExposure) { score, dd, open ->
                Triple(score, dd, open)
            }.collect { (score, dd, open) ->
                ShieldWidgetUpdater.updateFromState(
                    context = getApplication(),
                    score = score.score,
                    dailyLossPercent = dd.dailyLossPercent,
                    dailyLimitPercent = dd.dailyLimitPercent,
                    openTradesCount = open.openCount,
                    dailyBreached = dd.dailyBreached
                )
                ShieldNotifier.maybeNotifyDrawdownAlert(
                    context = getApplication(),
                    dailyLossPercent = dd.dailyLossPercent,
                    dailyLimitPercent = dd.dailyLimitPercent,
                    dailyBreached = dd.dailyBreached
                )
            }
        }
        viewModelScope.launch {
            profile
                .map { it.coolingOffUntilMs }
                .distinctUntilChanged()
                .collectLatest { untilMs ->
                    while (true) {
                        val now = System.currentTimeMillis()
                        _nowMs.value = now
                        delay(if (untilMs > now) 1000L else 60_000L)
                    }
                }
        }
    }

    override fun onCleared() {
        subscriptionListener?.remove()
        subscriptionListener = null
        walletBalanceListener?.remove()
        walletBalanceListener = null
        myWalletRequestsListener?.remove()
        myWalletRequestsListener = null
        ownerWalletRequestsListener?.remove()
        ownerWalletRequestsListener = null
        cryptoWalletConfigListener?.remove()
        cryptoWalletConfigListener = null
        privateMarketsListener?.remove()
        privateMarketsListener = null
        myPrivateOrdersListener?.remove()
        myPrivateOrdersListener = null
        myKycListener?.remove()
        myKycListener = null
        myBankListener?.remove()
        myBankListener = null
        super.onCleared()
    }

    private fun startPrivateServerListeners() {
        privateMarketsListener?.remove()
        privateMarketsListener = cloudSyncRepository.observePrivateMarkets { list ->
            _privateMarkets.value = if (list.isNotEmpty()) list else DEFAULT_PRIVATE_MARKETS
        }
        myPrivateOrdersListener?.remove()
        myPrivateOrdersListener = cloudSyncRepository.observeMyPrivateOrders { list ->
            _myPrivateOrders.value = list
        }
        myKycListener?.remove()
        myKycListener = cloudSyncRepository.observeMyKycRequest { kyc ->
            _myKycRequest.value = kyc
        }
        myBankListener?.remove()
        myBankListener = cloudSyncRepository.observeMyBankAccount { bank ->
            _myBankAccount.value = bank
        }
    }

    private fun formatWalletAmountLabel(amount: Double, currency: WalletCurrency): String {
        return if (currency == WalletCurrency.USD) {
            NumberFormatUtils.formatCurrency(amount, CurrencyUnit.USD)
        } else {
            "${NumberFormatUtils.formatDecimal(amount, 0)} تومان"
        }
    }

    private fun startWalletListeners() {
        walletBalanceListener?.remove()
        walletBalanceListener = cloudSyncRepository.observeWalletBalance { bal ->
            _walletBalance.value = bal
        }
        myWalletRequestsListener?.remove()
        myWalletStatusesInitialized = false
        seenMyWalletStatuses.clear()
        myWalletRequestsListener = cloudSyncRepository.observeMyWalletRequests { list ->
            if (!myWalletStatusesInitialized) {
                list.forEach { seenMyWalletStatuses[it.requestId] = it.status }
                myWalletStatusesInitialized = true
            } else {
                list.forEach { req ->
                    val prev = seenMyWalletStatuses[req.requestId]
                    if (prev == WalletRequestStatus.PENDING &&
                        (req.status == WalletRequestStatus.APPROVED || req.status == WalletRequestStatus.REJECTED)
                    ) {
                        val approved = req.status == WalletRequestStatus.APPROVED
                        val amountLabel = formatWalletAmountLabel(req.amount, req.currency)
                        ShieldNotifier.notifyWalletStatusChanged(
                            context = getApplication(),
                            trackingCode = req.displayTrackingCode,
                            typeLabelFa = req.type.labelFa,
                            amountLabel = amountLabel,
                            approved = approved
                        )
                        _snackbarMessage.value = if (approved) {
                            "${req.type.labelFa} $amountLabel تأیید شد • کد رهگیری: ${req.displayTrackingCode}"
                        } else {
                            "درخواست ${req.type.labelFa} رد شد • کد رهگیری: ${req.displayTrackingCode}"
                        }
                    }
                    seenMyWalletStatuses[req.requestId] = req.status
                }
            }
            _myWalletRequests.value = list
        }
        cryptoWalletConfigListener?.remove()
        cryptoWalletConfigListener = cloudSyncRepository.observeCryptoWalletConfig { cfg ->
            _cryptoWalletConfig.value = cfg
        }
        startOwnerWalletListenerIfAuthorized()
    }

    private fun startOwnerWalletListenerIfAuthorized() {
        if (!_subscriptionState.value.isOwnerAccount) return
        if (ownerWalletRequestsListener != null) return
        ownerWalletIdsInitialized = false
        seenOwnerWalletIds.clear()
        ownerWalletRequestsListener = cloudSyncRepository.observeAllWalletRequestsForOwner { list ->
            if (!ownerWalletIdsInitialized) {
                list.forEach { seenOwnerWalletIds.add(it.requestId) }
                ownerWalletIdsInitialized = true
            } else {
                val myUid = FirebaseAuth.getInstance().currentUser?.uid
                list.forEach { req ->
                    if (seenOwnerWalletIds.add(req.requestId) &&
                        req.status == WalletRequestStatus.PENDING &&
                        req.uid != myUid
                    ) {
                        val amountLabel = formatWalletAmountLabel(req.amount, req.currency)
                        val userLabel = req.email.ifBlank { req.uid.take(10) }
                        ShieldNotifier.notifyOwnerNewWalletRequest(
                            context = getApplication(),
                            trackingCode = req.displayTrackingCode,
                            typeLabelFa = req.type.labelFa,
                            amountLabel = amountLabel,
                            userLabel = userLabel
                        )
                        _snackbarMessage.value = "درخواست جدید ${req.type.labelFa}: $amountLabel (${req.displayTrackingCode})"
                    }
                }
            }
            _ownerWalletRequests.value = list
        }
    }

    private fun startSubscriptionListener() {
        subscriptionListener?.remove()
        subscriptionListener = cloudSyncRepository.observeSubscription { ent ->
            val wasDirectPro = _subscriptionState.value.isDirectProActive
            cachedCloudEntitlement = ent
            entitlementChecked = true
            val updatedState = buildSubscriptionState()
            _subscriptionState.value = updatedState
            if (!wasDirectPro && updatedState.isDirectProActive && !updatedState.isOwnerAccount) {
                val expiryText = if (updatedState.expiresAtMs > 0L) {
                    PersianDateUtils.formatDateOnlyShamsi(updatedState.expiresAtMs)
                } else null
                ShieldNotifier.notifyProActivated(getApplication(), expiryText)
                _snackbarMessage.value = "اشتراک تخصصی (Pro) روی حساب شما فعال شد!"
            }
        }
    }

    fun selectTab(tab: ShieldTab) {
        _selectedTab.value = tab
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun unlockWithPin(enteredPin: String) {
        val now = System.currentTimeMillis()
        if (now < pinCooldownUntilMs) {
            val secs = ((pinCooldownUntilMs - now) / 1000L).coerceAtLeast(1L)
            _pinError.value = "لطفاً $secs ثانیه صبر کنید و دوباره تلاش کنید."
            return
        }
        val prof = profile.value
        val valid = PinSecurityHelper.verifyPin(enteredPin, prof.pinSaltHex, prof.pinHashHex)
        if (valid) {
            failedPinAttempts = 0
            _pinError.value = null
            _isLocked.value = false
        } else {
            failedPinAttempts++
            if (failedPinAttempts >= 5) {
                pinCooldownUntilMs = now + 30_000L
                failedPinAttempts = 0
                _pinError.value = "تعداد تلاش ناموفق زیاد بود. ۳۰ ثانیه صبر کنید."
            } else {
                _pinError.value = "پین‌کد اشتباه است. ($failedPinAttempts از ۵)"
            }
        }
    }

    fun clearPinError() {
        _pinError.value = null
    }

    fun enablePinLock(pin: String) {
        if (pin.length != 4 || !pin.all { it.isDigit() }) {
            _snackbarMessage.value = "پین‌کد باید دقیقاً ۴ رقم عددی باشد."
            return
        }
        viewModelScope.launch {
            val salt = PinSecurityHelper.generateSaltHex()
            val hash = PinSecurityHelper.hashPin(pin, salt)
            repository.saveProfile(
                profile.value.copy(
                    pinLockEnabled = true,
                    pinSaltHex = salt,
                    pinHashHex = hash
                )
            )
            _snackbarMessage.value = "قفل پین‌کد ۴ رقمی فعال شد."
        }
    }

    fun unlockWithBiometric() {
        failedPinAttempts = 0
        _pinError.value = null
        _isLocked.value = false
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val prof = profile.value
            if (enabled && !prof.pinLockEnabled) {
                _snackbarMessage.value = "ابتدا قفل پین‌کد ۴ رقمی را فعال کنید."
                return@launch
            }
            repository.saveProfile(prof.copy(biometricLockEnabled = enabled))
            _snackbarMessage.value = if (enabled) "ورود با اثر انگشت / چهره فعال شد." else "ورود بیومتریک غیرفعال شد."
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            val updated = profile.value.copy(onboardingCompleted = true)
            repository.saveProfile(updated)
            pushProfileSilent(updated)
        }
    }

    fun selectPortfolio(name: String) {
        val clean = name.trim().ifEmpty { "همه" }
        viewModelScope.launch {
            val updated = profile.value.copy(activePortfolio = clean)
            repository.saveProfile(updated)
            pushProfileSilent(updated)
            if (clean != "همه") {
                _calculatorInputs.update { it.copy(portfolioName = clean) }
            }
        }
    }

    fun addPortfolio(name: String) {
        val clean = name.trim().replace(",", " ").take(20)
        if (clean.isEmpty() || clean == "همه") {
            _snackbarMessage.value = "نام سبد معتبر نیست."
            return
        }
        val currentList = profile.value.portfolioList
        if (currentList.any { it.equals(clean, ignoreCase = true) }) {
            _snackbarMessage.value = "این سبد قبلاً ساخته شده است."
            return
        }
        val updatedCsv = (currentList + clean).joinToString(",")
        viewModelScope.launch {
            val updated = profile.value.copy(
                portfoliosCsv = updatedCsv,
                activePortfolio = clean
            )
            repository.saveProfile(updated)
            pushProfileSilent(updated)
            _calculatorInputs.update { it.copy(portfolioName = clean) }
            _snackbarMessage.value = "سبد «$clean» اضافه و فعال شد."
        }
    }

    fun setStrictModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val updated = profile.value.copy(strictModeEnabled = enabled)
            repository.saveProfile(updated)
            pushProfileSilent(updated)
            _snackbarMessage.value = if (enabled) {
                "حالت سخت‌گیرانه فعال شد: پس از رسیدن به سقف ضرر روزانه، ثبت معامله واقعی قفل می‌شود."
            } else {
                "حالت سخت‌گیرانه غیرفعال شد."
            }
        }
    }

    fun saveTradingRules(rules: TradingRules) {
        val sanitized = tradingRulesPrefs.save(rules)
        _tradingRules.value = sanitized
        viewModelScope.launch {
            cloudSyncRepository.pushRules(sanitized)
                .onSuccess {
                    _lastSyncedAtMs.value = System.currentTimeMillis()
                    _syncStatus.value = CloudSyncStatus.SYNCED
                    _syncError.value = null
                }
        }
        _snackbarMessage.value = "قوانین شخصی معاملاتی ذخیره شد."
    }

    private fun pushProfileSilent(updated: CapitalProfile) {
        viewModelScope.launch {
            cloudSyncRepository.pushProfile(updated)
                .onSuccess {
                    _lastSyncedAtMs.value = System.currentTimeMillis()
                    _syncStatus.value = CloudSyncStatus.SYNCED
                    _syncError.value = null
                }
                .onFailure {
                    _syncStatus.value = CloudSyncStatus.ERROR
                }
        }
    }

    private fun pullCloudIfAvailableSilent(fallback: CapitalProfile) {
        viewModelScope.launch {
            _syncStatus.value = CloudSyncStatus.SYNCING
            cloudSyncRepository.pullAllForUser(fallback)
                .onSuccess { cloud ->
                    val hasCloudData = cloud.profile != null || cloud.trades.isNotEmpty() || cloud.rules != null
                    if (hasCloudData) {
                        cloud.profile?.let { repository.saveProfile(it) }
                        if (cloud.trades.isNotEmpty()) {
                            val restoredProfile = cloud.profile ?: fallback
                            repository.restoreBackup(restoredProfile, cloud.trades)
                        }
                        cloud.rules?.let {
                            _tradingRules.value = tradingRulesPrefs.save(it)
                        }
                        _lastSyncedAtMs.value = System.currentTimeMillis()
                        _syncStatus.value = CloudSyncStatus.SYNCED
                        _syncError.value = null
                    } else {
                        _syncStatus.value = CloudSyncStatus.IDLE
                    }
                }
                .onFailure { err ->
                    _syncStatus.value = CloudSyncStatus.ERROR
                    _syncError.value = err.localizedMessage
                }
        }
    }

    fun syncNow() {
        if (_syncStatus.value == CloudSyncStatus.SYNCING) return
        viewModelScope.launch {
            _syncStatus.value = CloudSyncStatus.SYNCING
            _syncError.value = null
            val localProfile = repository.profileFlow.first()
            val localTrades = repository.tradesFlow.first()
            val localRules = _tradingRules.value

            val pullResult = cloudSyncRepository.pullAllForUser(localProfile)
            if (pullResult.isSuccess) {
                val cloud = pullResult.getOrThrow()
                val localIsEmpty = localTrades.isEmpty() && localProfile.totalCapital == 0.0
                val cloudHasData = cloud.profile != null || cloud.trades.isNotEmpty() || cloud.rules != null
                if (localIsEmpty && cloudHasData) {
                    val targetProfile = cloud.profile ?: localProfile
                    repository.restoreBackup(targetProfile, cloud.trades)
                    cloud.rules?.let { _tradingRules.value = tradingRulesPrefs.save(it) }
                    _lastSyncedAtMs.value = System.currentTimeMillis()
                    _syncStatus.value = CloudSyncStatus.SYNCED
                    _snackbarMessage.value = "اطلاعات از ابر بازیابی شد (${cloud.trades.size} معامله)."
                    return@launch
                }
            }

            cloudSyncRepository.pushAll(localProfile, localTrades, localRules)
                .onSuccess {
                    _lastSyncedAtMs.value = System.currentTimeMillis()
                    _syncStatus.value = CloudSyncStatus.SYNCED
                    _syncError.value = null
                    _snackbarMessage.value = "همگام‌سازی ابری با موفقیت انجام شد."
                }
                .onFailure { err ->
                    _syncStatus.value = CloudSyncStatus.ERROR
                    _syncError.value = err.localizedMessage ?: "خطا در ارتباط با فضای ابری."
                    _snackbarMessage.value = "همگام‌سازی انجام نشد؛ اتصال اینترنت را بررسی کنید."
                }
        }
    }

    fun disablePinLock() {
        viewModelScope.launch {
            repository.saveProfile(
                profile.value.copy(
                    pinLockEnabled = false,
                    biometricLockEnabled = false,
                    pinSaltHex = "",
                    pinHashHex = ""
                )
            )
            _isLocked.value = false
            _snackbarMessage.value = "قفل پین‌کد غیرفعال شد."
        }
    }

    fun fetchLivePrices() {
        if (_livePricesLoading.value) return
        viewModelScope.launch {
            _livePricesLoading.value = true
            _livePricesError.value = null
            LivePriceService.fetchLivePricesUsd()
                .onSuccess { quotes ->
                    _livePrices.value = quotes
                    _livePricesUpdatedAtMs.value = quotes.firstOrNull()?.fetchedAtMs ?: System.currentTimeMillis()
                    ShieldWidgetUpdater.cacheAndRefreshLivePrices(
                        context = getApplication(),
                        prices = quotes,
                        tomanQuote = _liveUsdtTomanQuote.value
                    )
                }
                .onFailure { err ->
                    _livePricesError.value = err.message ?: "اتصال به سرویس قیمت برقرار نشد."
                }
            _livePricesLoading.value = false
        }
    }

    fun fetchLivePricesIfStale(maxAgeMs: Long = 60_000L) {
        val last = _livePricesUpdatedAtMs.value
        if (last == null || System.currentTimeMillis() - last > maxAgeMs) {
            fetchLivePrices()
        }
    }

    fun fetchLiveFxRate() {
        if (_liveFxLoading.value) return
        viewModelScope.launch {
            _liveFxLoading.value = true
            _liveFxError.value = null
            LivePriceService.fetchLiveEurToUsdRate()
                .onSuccess { quote ->
                    _liveFxQuote.value = quote
                }
                .onFailure { err ->
                    _liveFxError.value = err.message ?: "اتصال به سرویس نرخ ارز برقرار نشد."
                }
            _liveFxLoading.value = false
        }
    }

    fun fetchLiveUsdtTomanRate() {
        if (_liveUsdtTomanLoading.value) return
        viewModelScope.launch {
            _liveUsdtTomanLoading.value = true
            _liveUsdtTomanError.value = null
            LivePriceService.fetchLiveUsdtTomanRate()
                .onSuccess { quote ->
                    _liveUsdtTomanQuote.value = quote
                    ShieldWidgetUpdater.cacheAndRefreshLivePrices(
                        context = getApplication(),
                        prices = _livePrices.value,
                        tomanQuote = quote
                    )
                }
                .onFailure { err ->
                    _liveUsdtTomanError.value = err.message ?: "اتصال به سرویس نرخ تتر برقرار نشد."
                }
            _liveUsdtTomanLoading.value = false
        }
    }

    fun refreshAllMarkets() {
        fetchLivePrices()
        fetchLiveUsdtTomanRate()
        val fx = _liveFxQuote.value
        if (fx == null || System.currentTimeMillis() - fx.fetchedAtMs > 15 * 60_000L) {
            fetchLiveFxRate()
        }
    }

    fun refreshMarketsIfStale(maxAgeMs: Long = 30_000L) {
        val now = System.currentTimeMillis()
        val lastUsd = _livePricesUpdatedAtMs.value
        if (lastUsd == null || now - lastUsd > maxAgeMs) fetchLivePrices()
        val lastTmn = _liveUsdtTomanQuote.value?.fetchedAtMs
        if (lastTmn == null || now - lastTmn > maxAgeMs) fetchLiveUsdtTomanRate()
        val lastFx = _liveFxQuote.value?.fetchedAtMs
        if (lastFx == null || now - lastFx > 15 * 60_000L) fetchLiveFxRate()
    }

    fun fetchMarketTechnicals(symbol: String = _calculatorInputs.value.symbol) {
        if (_marketTechnicalsLoading.value) return
        viewModelScope.launch {
            _marketTechnicalsLoading.value = true
            _marketTechnicalsError.value = null
            LivePriceService.fetchGlobalMarketSnapshot(symbol)
                .onSuccess { snapshot ->
                    _marketTechnicals.value = snapshot
                }
                .onFailure { err ->
                    _marketTechnicalsError.value = err.message ?: "دریافت داده کندل جهانی ناموفق بود."
                }
            _marketTechnicalsLoading.value = false
        }
    }

    fun applyLivePriceQuote(quote: LivePriceQuote) {
        _calculatorInputs.update {
            it.copy(
                symbol = quote.symbol,
                entryPriceText = NumberFormatUtils.formatInputNumber(quote.priceUsd)
            )
        }
        fetchMarketTechnicals(quote.symbol)
        _snackbarMessage.value = "قیمت زنده ${quote.symbol} جایگذاری شد."
    }

    fun updateCapitalBuckets(
        emergencyFund: Double,
        emergencyTarget: Double,
        safeAssets: Double,
        riskCapital: Double,
        monthlyExpense: Double,
        largestAssetPercent: Double
    ) {
        viewModelScope.launch {
            val updated = profile.value.copy(
                emergencyFund = emergencyFund.coerceAtLeast(0.0),
                emergencyTarget = emergencyTarget.coerceAtLeast(0.0),
                safeAssets = safeAssets.coerceAtLeast(0.0),
                riskCapital = riskCapital.coerceAtLeast(0.0),
                monthlyExpense = monthlyExpense.coerceAtLeast(0.0),
                largestAssetPercent = largestAssetPercent.coerceIn(0.0, 100.0)
            )
            repository.saveProfile(updated)
            pushProfileSilent(updated)
            _snackbarMessage.value = "سبد سرمایه با موفقیت ذخیره شد."
        }
    }

    fun adjustRiskCapital(amount: Double, isDeposit: Boolean) {
        if (!amount.isFinite() || amount <= 0.0) return
        viewModelScope.launch {
            val current = profile.value
            val newRisk = if (isDeposit) {
                current.riskCapital + amount
            } else {
                (current.riskCapital - amount).coerceAtLeast(0.0)
            }
            val updated = current.copy(riskCapital = newRisk)
            repository.saveProfile(updated)
            pushProfileSilent(updated)
            val currency = CurrencyUnit.fromCode(current.currencyCode)
            val verb = if (isDeposit) "واریز" else "برداشت"
            _snackbarMessage.value = "$verb ${NumberFormatUtils.formatCurrency(amount, currency)} در دفتر سرمایه ثبت شد."
        }
    }

    fun updateSettings(
        currency: CurrencyUnit,
        defaultRiskPercent: Double,
        minRiskReward: Double,
        dailyLossLimitPercent: Double,
        weeklyLossLimitPercent: Double,
        strictModeEnabled: Boolean,
        biometricLockEnabled: Boolean,
        themeMode: ThemeMode
    ) {
        viewModelScope.launch {
            val current = profile.value
            val updated = current.copy(
                currencyCode = currency.code,
                defaultRiskPercent = defaultRiskPercent.coerceIn(0.25, 10.0),
                minRiskReward = minRiskReward.coerceIn(1.0, 5.0),
                dailyLossLimitPercent = dailyLossLimitPercent.coerceIn(0.5, 25.0),
                weeklyLossLimitPercent = weeklyLossLimitPercent.coerceIn(1.0, 50.0),
                strictModeEnabled = strictModeEnabled,
                biometricLockEnabled = biometricLockEnabled && current.pinLockEnabled,
                themeModeName = themeMode.name
            )
            repository.saveProfile(updated)
            pushProfileSilent(updated)
            _calculatorInputs.update { it.copy(riskPercent = updated.defaultRiskPercent) }
            _snackbarMessage.value = "تنظیمات با موفقیت ذخیره شد."
        }
    }

    fun exportBackupJson(): String = BackupManager.exportToJson(profile.value, trades.value)

    fun exportTradesCsv(): String = BackupManager.exportTradesToCsv(portfolioFilteredTrades.value)

    fun importBackupJson(rawJson: String) {
        BackupManager.parseBackupJson(rawJson, profile.value)
            .onSuccess { parsed ->
                viewModelScope.launch {
                    repository.restoreBackup(parsed.profile, parsed.trades)
                    _snackbarMessage.value = "پشتیبان با ${parsed.trades.size} معامله بازیابی شد."
                }
            }
            .onFailure { err ->
                _snackbarMessage.value = err.message ?: "فایل پشتیبان معتبر نیست."
            }
    }

    fun updateCalculatorInputs(transform: (CalculatorInputs) -> CalculatorInputs) {
        _calculatorInputs.update(transform)
    }

    fun toggleChecklistItem(index: Int) {
        _checklist.update { current ->
            current.toMutableList().also {
                if (index in it.indices) it[index] = !it[index]
            }
        }
    }

    fun resetChecklist() {
        _checklist.value = List(5) { false }
    }

    fun startCoolingOff24h() {
        viewModelScope.launch {
            val until = System.currentTimeMillis() + 24L * 60L * 60L * 1000L
            repository.saveProfile(profile.value.copy(coolingOffUntilMs = until))
            ShieldNotifier.scheduleCoolingOffReminder(getApplication(), until)
            _snackbarMessage.value = "قرنطینه ۲۴ ساعته تصمیم فعال شد."
        }
    }

    fun cancelCoolingOff() {
        viewModelScope.launch {
            repository.saveProfile(profile.value.copy(coolingOffUntilMs = 0L))
            ShieldNotifier.cancelCoolingOffReminder(getApplication())
            _snackbarMessage.value = "قرنطینه متوقف شد."
        }
    }

    fun updateSimulatorInputs(transform: (SimulatorInputs) -> SimulatorInputs) {
        _simulatorInputs.update(transform)
    }

    fun rerunSimulation() {
        _simulatorInputs.update { it.copy(seed = it.seed + 37) }
    }

    fun saveCalculatedTradeToJournal(
        symbol: String,
        mode: TradeMode,
        emotion: EmotionState,
        checklistScore: Int,
        notes: String
    ) {
        val calc = calculationResult.value
        val inputs = _calculatorInputs.value
        if (!calc.isValid) {
            _snackbarMessage.value = calc.validationError ?: "اطلاعات محاسبه کامل نیست."
            return
        }
        val prof = profile.value
        if (prof.strictModeEnabled && drawdownStatus.value.dailyBreached && mode == TradeMode.REAL) {
            _snackbarMessage.value = "حالت سخت‌گیرانه فعال است: سقف ضرر روزانه پر شده و ثبت معامله واقعی امروز قفل است. (حالت تمرینی مجاز است)"
            return
        }
        val cleanSymbol = symbol.trim().ifEmpty { "دارایی" }.uppercase()
        val entry = NumberFormatUtils.parseDoubleOrZero(inputs.entryPriceText)
        val stop = NumberFormatUtils.parseDoubleOrZero(inputs.stopLossText)
        val tp = NumberFormatUtils.parseDoubleOrZero(inputs.takeProfitText)
        val portfolio = inputs.portfolioName.trim().ifEmpty { "اصلی" }

        viewModelScope.launch {
            val trade = TradeEntry(
                symbol = cleanSymbol,
                directionName = inputs.direction.name,
                modeName = mode.name,
                entryPrice = entry,
                stopLoss = stop,
                takeProfit = tp,
                positionValue = calc.positionValue,
                units = calc.units,
                riskAmount = calc.maxRiskAmount,
                riskPercent = inputs.riskPercent,
                leverage = inputs.leverage,
                plannedRR = calc.riskRewardRatio,
                emotionName = emotion.name,
                checklistScore = checklistScore.coerceIn(0, 5),
                statusName = TradeStatus.OPEN.name,
                notes = notes.trim(),
                portfolioName = portfolio
            )
            val newId = repository.addTrade(trade)
            cloudSyncRepository.pushTrade(trade.copy(id = newId))
            _snackbarMessage.value = "معامله $cleanSymbol در سبد «$portfolio» ثبت شد."
            _selectedTab.value = ShieldTab.JOURNAL
        }
    }

    fun addManualTrade(
        symbol: String,
        direction: TradeDirection,
        mode: TradeMode,
        portfolioName: String,
        entryPrice: Double,
        stopLoss: Double,
        takeProfit: Double,
        riskAmount: Double,
        riskPercent: Double,
        leverage: Int,
        emotion: EmotionState,
        checklistScore: Int,
        notes: String
    ) {
        val prof = profile.value
        if (prof.strictModeEnabled && drawdownStatus.value.dailyBreached && mode == TradeMode.REAL) {
            _snackbarMessage.value = "حالت سخت‌گیرانه فعال است: ثبت معامله واقعی تا پایان بازه ۲۴ ساعته قفل است."
            return
        }
        val stopDiff = kotlin.math.abs(entryPrice - stopLoss)
        val units = if (stopDiff > 0.0) riskAmount / stopDiff else 0.0
        val positionValue = units * entryPrice
        val rr = if (stopDiff > 0.0 && takeProfit > 0.0) {
            kotlin.math.abs(takeProfit - entryPrice) / stopDiff
        } else 0.0
        val cleanPortfolio = portfolioName.trim().ifEmpty { "اصلی" }

        viewModelScope.launch {
            val trade = TradeEntry(
                symbol = symbol.trim().ifEmpty { "BTC/USDT" }.uppercase(),
                directionName = direction.name,
                modeName = mode.name,
                entryPrice = entryPrice,
                stopLoss = stopLoss,
                takeProfit = takeProfit,
                positionValue = positionValue,
                units = units,
                riskAmount = riskAmount,
                riskPercent = riskPercent,
                leverage = leverage.coerceAtLeast(1),
                plannedRR = rr,
                emotionName = emotion.name,
                checklistScore = checklistScore.coerceIn(0, 5),
                statusName = TradeStatus.OPEN.name,
                notes = notes.trim(),
                portfolioName = cleanPortfolio
            )
            val newId = repository.addTrade(trade)
            cloudSyncRepository.pushTrade(trade.copy(id = newId))
            _snackbarMessage.value = "معامله جدید در سبد «$cleanPortfolio» ثبت شد."
        }
    }

    fun editTrade(
        original: TradeEntry,
        symbol: String,
        direction: TradeDirection,
        mode: TradeMode,
        portfolioName: String,
        entryPrice: Double,
        stopLoss: Double,
        takeProfit: Double,
        riskAmount: Double,
        emotion: EmotionState,
        notes: String
    ) {
        val stopDiff = kotlin.math.abs(entryPrice - stopLoss)
        val safeRisk = riskAmount.coerceAtLeast(0.0)
        val units = if (stopDiff > 0.0) safeRisk / stopDiff else original.units
        val positionValue = units * entryPrice
        val riskPct = if (profile.value.riskCapital > 0.0) {
            (safeRisk / profile.value.riskCapital) * 100.0
        } else original.riskPercent
        val rr = if (stopDiff > 0.0 && takeProfit > 0.0) {
            kotlin.math.abs(takeProfit - entryPrice) / stopDiff
        } else 0.0

        val baseUpdated = original.copy(
            symbol = symbol.trim().ifEmpty { original.symbol }.uppercase(),
            directionName = direction.name,
            modeName = mode.name,
            portfolioName = portfolioName.trim().ifEmpty { "اصلی" },
            entryPrice = entryPrice,
            stopLoss = stopLoss,
            takeProfit = takeProfit,
            positionValue = positionValue,
            units = units,
            riskAmount = safeRisk,
            riskPercent = riskPct,
            plannedRR = rr,
            emotionName = emotion.name,
            notes = notes.trim()
        )
        val finalUpdated = if (original.status != TradeStatus.OPEN && original.exitPrice != null) {
            val (status, pnl, rMult) = RiskCalculatorEngine.computeTradeExitResult(baseUpdated, original.exitPrice)
            baseUpdated.copy(statusName = status.name, actualPnL = pnl, actualRMultiple = rMult)
        } else {
            baseUpdated
        }

        viewModelScope.launch {
            repository.updateTrade(finalUpdated)
            cloudSyncRepository.pushTrade(finalUpdated)
            _snackbarMessage.value = "تغییرات معامله ${finalUpdated.symbol} ذخیره شد."
        }
    }

    fun closeTrade(trade: TradeEntry, exitPrice: Double, notes: String) {
        if (exitPrice <= 0.0) return
        val (status, pnl, rMultiple) = RiskCalculatorEngine.computeTradeExitResult(trade, exitPrice)
        val updated = trade.copy(
            exitPrice = exitPrice,
            actualPnL = pnl,
            actualRMultiple = rMultiple,
            statusName = status.name,
            notes = notes.trim(),
            closedAtMs = System.currentTimeMillis()
        )
        viewModelScope.launch {
            repository.updateTrade(updated)
            cloudSyncRepository.pushTrade(updated)
            _snackbarMessage.value = "نتیجه معامله ${trade.symbol} ثبت شد."
        }
    }

    fun deleteTrade(id: Long) {
        viewModelScope.launch {
            repository.deleteTrade(id)
            cloudSyncRepository.deleteTrade(id)
            _snackbarMessage.value = "معامله حذف شد."
        }
    }

    fun refreshSubscriptionEntitlement(showToast: Boolean = false) {
        viewModelScope.launch {
            cloudSyncRepository.fetchSubscription()
                .onSuccess { ent ->
                    cachedCloudEntitlement = ent
                    entitlementChecked = true
                    _subscriptionState.value = buildSubscriptionState()
                    if (showToast) {
                        val activePro = _subscriptionState.value.isDirectProActive
                        _snackbarMessage.value = if (activePro) {
                            "وضعیت اشتراک: نسخه تخصصی (Pro) روی حساب شما فعال است."
                        } else {
                            "وضعیت اشتراک بررسی شد: نسخه عادی فعال است."
                        }
                    }
                }
                .onFailure {
                    entitlementChecked = true
                    _subscriptionState.value = buildSubscriptionState()
                    if (showToast) {
                        _snackbarMessage.value = "بررسی وضعیت اشتراک انجام نشد؛ اتصال اینترنت را چک کنید."
                    }
                }
        }
    }

    fun activateAccountDirect(
        targetUid: String,
        targetEmail: String,
        active: Boolean,
        durationDays: Int = 0
    ) {
        val cleanUid = targetUid.trim()
        if (cleanUid.isEmpty()) {
            _snackbarMessage.value = "لطفاً شناسه حساب (UID) را وارد کنید."
            return
        }
        val currentUid = FirebaseAuth.getInstance().currentUser?.uid
        val source = if (cleanUid == currentUid) "OWNER_DIRECT" else "DIRECT_ACCOUNT"
        viewModelScope.launch {
            cloudSyncRepository.setSubscriptionForAccount(
                targetUid = cleanUid,
                targetEmail = targetEmail,
                tier = if (active) AiTier.PRO else AiTier.STANDARD,
                active = active,
                durationDays = durationDays,
                source = source
            )
                .onSuccess {
                    if (cleanUid == currentUid) {
                        refreshSubscriptionEntitlement(showToast = false)
                    }
                    val durationLabel = when {
                        !active -> ""
                        durationDays <= 0 -> " (دائمی)"
                        else -> " ($durationDays روزه)"
                    }
                    _snackbarMessage.value = if (active) {
                        "نسخه تخصصی (Pro)$durationLabel به‌صورت مستقیم روی حساب فعال شد."
                    } else {
                        "دسترسی تخصصی حساب غیرفعال شد."
                    }
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "تغییر وضعیت اشتراک انجام نشد (فقط مالک تأییدشده مجاز است)."
                }
        }
    }

    fun submitActivationRequest(planDurationDays: Int, note: String) {
        viewModelScope.launch {
            cloudSyncRepository.submitActivationRequest(planDurationDays, note)
                .onSuccess {
                    _snackbarMessage.value = "درخواست فعال‌سازی مستقیم ارسال شد؛ پس از تأیید، اشتراک خودکار فعال می‌شود."
                }
                .onFailure {
                    _snackbarMessage.value = "ارسال درخواست انجام نشد؛ اتصال اینترنت را بررسی کنید."
                }
        }
    }

    fun loadActivationRequests() {
        if (!_subscriptionState.value.isOwnerAccount) return
        viewModelScope.launch {
            _activationRequestsLoading.value = true
            cloudSyncRepository.fetchActivationRequests()
                .onSuccess { list ->
                    _activationRequests.value = list
                }
                .onFailure {
                    _snackbarMessage.value = "دریافت لیست درخواست‌ها انجام نشد."
                }
            _activationRequestsLoading.value = false
        }
    }

    fun approveActivationRequest(req: ActivationRequestData, durationDays: Int) {
        viewModelScope.launch {
            val subRes = cloudSyncRepository.setSubscriptionForAccount(
                targetUid = req.uid,
                targetEmail = req.email,
                tier = AiTier.PRO,
                active = true,
                durationDays = durationDays,
                source = "DIRECT_ACCOUNT"
            )
            if (subRes.isSuccess) {
                cloudSyncRepository.updateActivationRequestStatus(req, "APPROVED")
                _snackbarMessage.value = "حساب ${req.email.ifBlank { req.uid.take(8) }} فعال شد."
                loadActivationRequests()
            } else {
                _snackbarMessage.value = "فعال‌سازی انجام نشد؛ سطح دسترسی را بررسی کنید."
            }
        }
    }

    fun rejectActivationRequest(req: ActivationRequestData) {
        viewModelScope.launch {
            cloudSyncRepository.updateActivationRequestStatus(req, "REJECTED")
                .onSuccess {
                    _snackbarMessage.value = "درخواست رد شد."
                    loadActivationRequests()
                }
                .onFailure {
                    _snackbarMessage.value = "ثبت وضعیت رد انجام نشد."
                }
        }
    }

    fun submitWalletRequest(
        type: WalletRequestType,
        currency: WalletCurrency,
        amount: Double,
        trackingOrDestination: String,
        note: String = "",
        onSuccess: (trackingCode: String) -> Unit = {}
    ) {
        if (type == WalletRequestType.WITHDRAW) {
            val avail = when (currency) {
                WalletCurrency.USD -> _walletBalance.value.balanceUsd
                WalletCurrency.TOMAN -> _walletBalance.value.balanceToman
            }
            if (amount > avail + 1e-6) {
                _snackbarMessage.value = "مبلغ برداشت بیشتر از موجودی کیف پول ریسکو است."
                return
            }
        }
        viewModelScope.launch {
            _walletBusy.value = true
            cloudSyncRepository.submitWalletRequest(type, currency, amount, trackingOrDestination, note)
                .onSuccess { trackingCode ->
                    _snackbarMessage.value = if (type == WalletRequestType.DEPOSIT) {
                        "درخواست واریز ثبت شد • کد رهگیری: $trackingCode"
                    } else {
                        "درخواست برداشت ثبت شد • کد رهگیری: $trackingCode"
                    }
                    if (_subscriptionState.value.isOwnerAccount) {
                        loadOwnerWalletRequests()
                    }
                    onSuccess(trackingCode)
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "ثبت درخواست در سرور ریسکو انجام نشد."
                }
            _walletBusy.value = false
        }
    }

    fun loadOwnerWalletRequests() {
        if (!_subscriptionState.value.isOwnerAccount) return
        startOwnerWalletListenerIfAuthorized()
        viewModelScope.launch {
            _walletBusy.value = true
            cloudSyncRepository.fetchAllWalletRequestsForOwner()
                .onSuccess { list ->
                    _ownerWalletRequests.value = list
                }
                .onFailure {
                    _snackbarMessage.value = "دریافت درخواست‌های کیف پول انجام نشد."
                }
            _walletBusy.value = false
        }
    }

    fun approveWalletRequest(req: WalletTransactionRequest) {
        if (!_subscriptionState.value.isOwnerAccount) return
        viewModelScope.launch {
            _walletBusy.value = true
            cloudSyncRepository.approveWalletRequest(req)
                .onSuccess {
                    _snackbarMessage.value = if (req.type == WalletRequestType.DEPOSIT) {
                        "واریز تأیید شد و به کیف پول کاربر اضافه گردید."
                    } else {
                        "برداشت تأیید و از کیف پول کاربر کسر شد."
                    }
                    loadOwnerWalletRequests()
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "تأیید درخواست انجام نشد."
                }
            _walletBusy.value = false
        }
    }

    fun rejectWalletRequest(req: WalletTransactionRequest) {
        if (!_subscriptionState.value.isOwnerAccount) return
        viewModelScope.launch {
            _walletBusy.value = true
            cloudSyncRepository.rejectWalletRequest(req)
                .onSuccess {
                    _snackbarMessage.value = "درخواست رد شد."
                    loadOwnerWalletRequests()
                }
                .onFailure {
                    _snackbarMessage.value = "ثبت وضعیت رد انجام نشد."
                }
            _walletBusy.value = false
        }
    }

    fun loadOwnerPrivateOrders() {
        if (!_subscriptionState.value.isOwnerAccount) return
        viewModelScope.launch {
            _privateServerBusy.value = true
            cloudSyncRepository.fetchAllPrivateOrdersForOwner()
                .onSuccess { list -> _ownerPrivateOrders.value = list }
                .onFailure { _snackbarMessage.value = "دریافت سفارش‌های سرور اختصاصی انجام نشد." }
            _privateServerBusy.value = false
        }
    }

    fun upsertPrivateMarketPrice(symbol: String, nameFa: String, priceUsd: Double, active: Boolean = true) {
        if (!_subscriptionState.value.isOwnerAccount) return
        viewModelScope.launch {
            _privateServerBusy.value = true
            cloudSyncRepository.upsertPrivateMarket(
                PrivateServerMarket(symbol = symbol, nameFa = nameFa, priceUsd = priceUsd, active = active)
            )
                .onSuccess {
                    _snackbarMessage.value = "قیمت $symbol در سرور اختصاصی به‌روزرسانی شد."
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "به‌روزرسانی قیمت انجام نشد."
                }
            _privateServerBusy.value = false
        }
    }

    fun openPrivateServerOrder(
        market: PrivateServerMarket,
        side: PrivateServerSide,
        quantity: Double,
        stopLoss: Double,
        takeProfit: Double,
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _privateServerBusy.value = true
            cloudSyncRepository.openPrivateServerOrder(
                symbol = market.symbol,
                side = side,
                quantity = quantity,
                entryPrice = market.priceUsd,
                stopLoss = stopLoss,
                takeProfit = takeProfit
            )
                .onSuccess { orderId ->
                    _snackbarMessage.value = "معامله در سرور اختصاصی ثبت شد • کد: $orderId"
                    if (_subscriptionState.value.isOwnerAccount) loadOwnerPrivateOrders()
                    onSuccess(orderId)
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "ثبت معامله در سرور اختصاصی انجام نشد."
                }
            _privateServerBusy.value = false
        }
    }

    fun closePrivateServerOrder(order: PrivateServerOrder) {
        val currentPrice = _privateMarkets.value
            .firstOrNull { it.symbol.equals(order.symbol, ignoreCase = true) }
            ?.priceUsd ?: order.entryPrice
        viewModelScope.launch {
            _privateServerBusy.value = true
            cloudSyncRepository.closePrivateServerOrder(order, currentPrice)
                .onSuccess {
                    _snackbarMessage.value = "درخواست بستن و تسویه معامله ${order.orderId} ثبت شد."
                    if (_subscriptionState.value.isOwnerAccount) loadOwnerPrivateOrders()
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "بستن معامله انجام نشد."
                }
            _privateServerBusy.value = false
        }
    }

    fun settlePrivateServerOrder(order: PrivateServerOrder) {
        if (!_subscriptionState.value.isOwnerAccount) return
        viewModelScope.launch {
            _privateServerBusy.value = true
            cloudSyncRepository.settlePrivateServerOrder(order)
                .onSuccess {
                    _snackbarMessage.value = "معامله ${order.orderId} تسویه شد و سود/زیان روی کیف پول کاربر اعمال گردید."
                    loadOwnerPrivateOrders()
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "تسویه معامله انجام نشد."
                }
            _privateServerBusy.value = false
        }
    }

    fun cancelPrivateServerOrder(order: PrivateServerOrder) {
        if (!_subscriptionState.value.isOwnerAccount) return
        viewModelScope.launch {
            _privateServerBusy.value = true
            cloudSyncRepository.cancelPrivateServerOrder(order)
                .onSuccess {
                    _snackbarMessage.value = "سفارش ${order.orderId} لغو شد."
                    loadOwnerPrivateOrders()
                }
                .onFailure {
                    _snackbarMessage.value = "لغو سفارش انجام نشد."
                }
            _privateServerBusy.value = false
        }
    }

    fun saveCryptoWalletConfig(config: CryptoWalletConfig) {
        if (!_subscriptionState.value.isOwnerAccount) return
        viewModelScope.launch {
            _walletBusy.value = true
            cloudSyncRepository.saveCryptoWalletConfig(config)
                .onSuccess {
                    _cryptoWalletConfig.value = config
                    _snackbarMessage.value = "آدرس ولت‌های رمز ارز (BNB / USDT / BTC) ذخیره شد."
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "ذخیره آدرس ولت انجام نشد."
                }
            _walletBusy.value = false
        }
    }

    fun setAiTier(tier: AiTier) {
        val hasDirectPro = _subscriptionState.value.isDirectProActive
        subscriptionManager.setTierPreference(tier, hasDirectPro)
        _subscriptionState.value = buildSubscriptionState()
        _snackbarMessage.value = when {
            tier == AiTier.PRO && hasDirectPro -> "حالت تخصصی (Pro) روی حساب شما فعال است."
            tier == AiTier.PRO -> "حالت پیش‌نمایش تخصصی (Pro) فعال شد."
            else -> "حالت عادی فعال شد."
        }
    }

    fun toggleAiAttachContext(enabled: Boolean) {
        _aiAttachContext.value = enabled
    }

    fun clearAiChat() {
        _aiMessages.value = emptyList()
    }

    fun requestWeeklyAiReport() {
        val prompt = RiskContextBuilder.buildWeeklyReportPrompt(
            profile = profile.value,
            trades = portfolioFilteredTrades.value,
            concentration = assetConcentration.value
        )
        sendAiMessage(prompt, imageBitmap = null)
    }

    fun sendAiMessage(rawPrompt: String, imageBitmap: Bitmap? = null) {
        val prompt = rawPrompt.trim().ifEmpty {
            if (imageBitmap != null) {
                "این تصویر چارت را از نظر ساختار ریسک، محدوده‌های احتمالی حد ضرر، نسبت ریسک به ریوارد و خطاهای رایج معامله‌گران بررسی کن (تحلیل آموزشی، بدون سیگنال قطعی)."
            } else {
                ""
            }
        }
        if (prompt.isEmpty() || _aiBusy.value) return

        val subState = _subscriptionState.value
        if (subState.isFreeQuotaExhausted) {
            _snackbarMessage.value = "سهمیه روزانه رایگان شما (۲۰ پیام) تمام شده است. برای پیام نامحدود اشتراک Pro ماهانه را فعال کنید."
            _aiMessages.update { current ->
                current + AiChatMessage(
                    id = nextAiMessageId++,
                    role = AiChatRole.SYSTEM_NOTICE,
                    text = "سهمیه ۲۰ پیام رایگان روزانه شما به پایان رسید. فردا دوباره ۲۰ پیام رایگان فعال می‌شود یا می‌توانید اشتراک تخصصی (Pro) ماهانه را به مبلغ ۴,۹۵۰,۰۰۰ تومان فعال کنید.",
                    tier = AiTier.STANDARD
                )
            }
            return
        }

        val activeTier = subState.activeTier
        val historySnapshot = _aiMessages.value
        val userMsg = AiChatMessage(
            id = nextAiMessageId++,
            role = AiChatRole.USER,
            text = prompt,
            tier = activeTier,
            hasImageAttachment = imageBitmap != null
        )
        _aiMessages.value = historySnapshot + userMsg
        _aiBusy.value = true

        val streamingMsgId = nextAiMessageId++
        val attachContext = _aiAttachContext.value
        val activeSymbol = LivePriceService.detectSymbolFromText(prompt)
            ?: _calculatorInputs.value.symbol.ifBlank { "BTC/USDT" }

        viewModelScope.launch {
            val contextSummary = if (attachContext) {
                val now = System.currentTimeMillis()
                val staleMarketMs = 90_000L
                val staleFxMs = 30 * 60_000L

                val pricesJob = if (_livePrices.value.isEmpty() ||
                    (_livePricesUpdatedAtMs.value ?: 0L) < now - staleMarketMs
                ) {
                    async {
                        withTimeoutOrNull(4_500L) {
                            LivePriceService.fetchLivePricesUsd().getOrNull()?.also { quotes ->
                                _livePrices.value = quotes
                                _livePricesUpdatedAtMs.value = quotes.firstOrNull()?.fetchedAtMs ?: System.currentTimeMillis()
                            }
                        }
                    }
                } else null

                val fxJob = if (_liveFxQuote.value == null ||
                    (_liveFxQuote.value?.fetchedAtMs ?: 0L) < now - staleFxMs
                ) {
                    async {
                        withTimeoutOrNull(4_000L) {
                            LivePriceService.fetchLiveEurToUsdRate().getOrNull()?.also { fx ->
                                _liveFxQuote.value = fx
                            }
                        }
                    }
                } else null

                val tmnJob = if (_liveUsdtTomanQuote.value == null ||
                    (_liveUsdtTomanQuote.value?.fetchedAtMs ?: 0L) < now - staleMarketMs
                ) {
                    async {
                        withTimeoutOrNull(4_000L) {
                            LivePriceService.fetchLiveUsdtTomanRate().getOrNull()?.also { tmn ->
                                _liveUsdtTomanQuote.value = tmn
                            }
                        }
                    }
                } else null

                val shortTermJob = async {
                    withTimeoutOrNull(4_500L) {
                        LivePriceService.fetchShortTermGlobalSnapshot(activeSymbol).getOrNull()
                    }
                }

                val cachedTech = _marketTechnicals.value
                val techSnapshot = if (cachedTech != null &&
                    cachedTech.symbol.equals(activeSymbol, ignoreCase = true) &&
                    now - cachedTech.fetchedAtMs < staleMarketMs
                ) {
                    cachedTech
                } else {
                    withTimeoutOrNull(4_500L) {
                        LivePriceService.fetchGlobalMarketSnapshot(activeSymbol).getOrNull()?.also { snap ->
                            _marketTechnicals.value = snap
                        }
                    } ?: cachedTech?.takeIf { it.symbol.equals(activeSymbol, ignoreCase = true) }
                }

                pricesJob?.await()
                fxJob?.await()
                tmnJob?.await()
                val shortTermSnapshot = shortTermJob.await()

                val marketSummary = GlobalMarketContextBuilder.buildMarketSummary(
                    livePrices = _livePrices.value,
                    livePricesUpdatedAtMs = _livePricesUpdatedAtMs.value,
                    fxQuote = _liveFxQuote.value,
                    usdtTomanQuote = _liveUsdtTomanQuote.value,
                    technicalSnapshot = techSnapshot,
                    activeSymbol = activeSymbol,
                    shortTermSnapshot = shortTermSnapshot
                )

                if (activeTier == AiTier.PRO) {
                    RiskContextBuilder.buildProSummary(
                        profile = profile.value,
                        safetyScore = safetyScore.value,
                        drawdown = drawdownStatus.value,
                        stats = journalStats.value,
                        proMetrics = proJournalMetrics.value,
                        openRisk = openRiskExposure.value,
                        emotions = emotionPerformance.value,
                        trades = portfolioFilteredTrades.value,
                        globalMarketSummary = marketSummary
                    )
                } else {
                    RiskContextBuilder.buildSummary(
                        profile = profile.value,
                        safetyScore = safetyScore.value,
                        drawdown = drawdownStatus.value,
                        stats = journalStats.value,
                        proMetrics = proJournalMetrics.value,
                        openRisk = openRiskExposure.value,
                        globalMarketSummary = marketSummary
                    )
                }
            } else null

            val result = aiCoachRepository.sendMessage(
                history = historySnapshot,
                userPrompt = prompt,
                contextSummary = contextSummary,
                tier = activeTier,
                imageBitmap = imageBitmap,
                onPartialUpdate = { partial ->
                    _aiMessages.update { current ->
                        val existingIdx = current.indexOfFirst { it.id == streamingMsgId }
                        val streamingMsg = AiChatMessage(
                            id = streamingMsgId,
                            role = AiChatRole.ASSISTANT,
                            text = partial,
                            tier = activeTier
                        )
                        if (existingIdx >= 0) {
                            current.toMutableList().also { it[existingIdx] = streamingMsg }
                        } else {
                            current + streamingMsg
                        }
                    }
                }
            )
            when (result) {
                is AiCoachResult.Success -> {
                    subscriptionManager.recordQuery(result.tier)
                    _subscriptionState.value = buildSubscriptionState()
                    _aiMessages.update { current ->
                        val existingIdx = current.indexOfFirst { it.id == streamingMsgId }
                        val finalMsg = AiChatMessage(
                            id = streamingMsgId,
                            role = AiChatRole.ASSISTANT,
                            text = result.reply,
                            tier = result.tier
                        )
                        if (existingIdx >= 0) {
                            current.toMutableList().also { it[existingIdx] = finalMsg }
                        } else {
                            current + finalMsg
                        }
                    }
                }
                is AiCoachResult.Unavailable -> {
                    _aiMessages.update { current ->
                        current.filterNot { it.id == streamingMsgId } + AiChatMessage(
                            id = nextAiMessageId++,
                            role = AiChatRole.SYSTEM_NOTICE,
                            text = result.reasonFa,
                            tier = activeTier
                        )
                    }
                }
                is AiCoachResult.Error -> {
                    _aiMessages.update { current ->
                        current.filterNot { it.id == streamingMsgId } + AiChatMessage(
                            id = nextAiMessageId++,
                            role = AiChatRole.SYSTEM_NOTICE,
                            text = result.messageFa,
                            tier = activeTier
                        )
                    }
                }
            }
            _aiBusy.value = false
        }
    }

    private fun fetchAppUpdateConfigSilent() {
        viewModelScope.launch {
            cloudSyncRepository.fetchAppUpdateConfig()
                .onSuccess { cfg -> _appUpdateConfig.value = cfg }
        }
    }

    fun publishAppUpdateNotice(
        latestVersionCode: Int,
        latestVersionName: String,
        message: String,
        downloadUrl: String,
        mandatory: Boolean
    ) {
        if (!_subscriptionState.value.isOwnerAccount) {
            _snackbarMessage.value = "فقط مالک برنامه مجاز به انتشار اعلان آپدیت است."
            return
        }
        viewModelScope.launch {
            cloudSyncRepository.publishAppUpdateConfig(
                latestVersionCode = latestVersionCode,
                latestVersionName = latestVersionName,
                message = message,
                downloadUrl = downloadUrl,
                mandatory = mandatory
            ).onSuccess {
                _appUpdateConfig.value = AppUpdateConfigData(
                    latestVersionCode = latestVersionCode,
                    minVersionCode = if (mandatory) latestVersionCode else 1,
                    latestVersionName = latestVersionName,
                    message = message,
                    downloadUrl = downloadUrl.trim()
                )
                _snackbarMessage.value = "اعلان نسخه جدید منتشر شد."
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "انتشار اعلان نسخه جدید ناموفق بود."
            }
        }
    }

    fun selectExchangeProvider(provider: ExchangeProvider) {
        exchangeVault.setActiveProvider(provider)
        _activeExchangeProvider.value = provider
        _exchangeBalances.value = emptyList()
        _exchangeOpenOrders.value = emptyList()
        _exchangeError.value = null
        _exchangeStatus.value = null
    }

    fun saveExchangeCredentials(provider: ExchangeProvider, apiKey: String, apiSecret: String) {
        runCatching {
            exchangeVault.saveCredentials(ExchangeCredentials(provider, apiKey, apiSecret))
        }.onSuccess {
            _connectedExchanges.value = ExchangeProvider.entries.filter { exchangeVault.isConnected(it) }.toSet()
            _activeExchangeProvider.value = provider
            _exchangeError.value = null
            _exchangeStatus.value = "کلید ${provider.shortBadge} به‌صورت رمزنگاری‌شده روی دستگاه ذخیره شد."
            refreshExchangeAccount()
        }.onFailure { err ->
            _exchangeError.value = err.message ?: "ذخیره کلید API ناموفق بود."
        }
    }

    fun clearExchangeCredentials(provider: ExchangeProvider) {
        exchangeVault.clearCredentials(provider)
        _connectedExchanges.value = ExchangeProvider.entries.filter { exchangeVault.isConnected(it) }.toSet()
        _exchangeBalances.value = emptyList()
        _exchangeOpenOrders.value = emptyList()
        _exchangeError.value = null
        _exchangeStatus.value = "اتصال ${provider.shortBadge} قطع و کلید از دستگاه پاک شد."
    }

    fun refreshExchangeAccount() {
        val provider = _activeExchangeProvider.value
        val creds = exchangeVault.loadCredentials(provider) ?: return
        if (_exchangeBusy.value) return
        viewModelScope.launch {
            _exchangeBusy.value = true
            _exchangeError.value = null
            val balRes = ExchangeTradeClient.fetchBalances(creds)
            balRes.onSuccess { list ->
                _exchangeBalances.value = list
            }.onFailure { err ->
                _exchangeError.value = err.message ?: "دریافت موجودی ناموفق بود."
            }
            if (balRes.isSuccess) {
                ExchangeTradeClient.fetchOpenOrders(creds)
                    .onSuccess { orders -> _exchangeOpenOrders.value = orders }
            }
            _exchangeBusy.value = false
        }
    }

    fun fetchLivePriceForExchange(
        symbol: String,
        isNobitexToman: Boolean,
        onPrice: (Double) -> Unit
    ) {
        viewModelScope.launch {
            _exchangeBusy.value = true
            _exchangeError.value = null
            val cleaned = symbol.trim().uppercase()
            val baseTicker = cleaned.substringBefore("/").substringBefore("-").replace("USDT", "").ifBlank { "BTC" }
            if (isNobitexToman && (baseTicker == "USDT" || baseTicker == "TETHER")) {
                LivePriceService.fetchLiveUsdtTomanRate()
                    .onSuccess { quote ->
                        onPrice(quote.priceToman)
                        _exchangeStatus.value = "قیمت لحظه‌ای تتر از نوبیتکس دریافت شد."
                    }
                    .onFailure {
                        _exchangeError.value = "دریافت قیمت لحظه‌ای تتر ناموفق بود."
                    }
            } else {
                val usdRes = LivePriceService.fetchLivePricesUsd()
                val quote = usdRes.getOrNull()?.firstOrNull {
                    it.symbol.equals(baseTicker, ignoreCase = true) ||
                        cleaned.contains(it.symbol, ignoreCase = true)
                }
                if (quote != null && quote.priceUsd > 0.0) {
                    if (isNobitexToman) {
                        val usdtToman = LivePriceService.fetchLiveUsdtTomanRate().getOrNull()?.priceToman ?: 0.0
                        if (usdtToman > 0.0) {
                            onPrice(quote.priceUsd * usdtToman)
                            _exchangeStatus.value = "قیمت لحظه‌ای ${quote.symbol} به تومان دریافت شد."
                        } else {
                            _exchangeError.value = "نرخ تبدیل تتر به تومان دریافت نشد."
                        }
                    } else {
                        onPrice(quote.priceUsd)
                        _exchangeStatus.value = "قیمت لحظه‌ای ${quote.symbol}/USDT دریافت شد."
                    }
                } else {
                    _exchangeError.value = "قیمت لحظه‌ای برای نماد «$cleaned» پیدا نشد."
                }
            }
            _exchangeBusy.value = false
        }
    }

    fun placeExchangeOrder(order: ExchangeOrderRequest) {
        val provider = _activeExchangeProvider.value
        val creds = exchangeVault.loadCredentials(provider)
        if (creds == null) {
            _exchangeError.value = "ابتدا کلید API صرافی را متصل کنید."
            return
        }
        if (!provider.isTestnet && (coolingOffRemainingMs.value > 0L || (profile.value.strictModeEnabled && drawdownStatus.value.dailyBreached))) {
            _exchangeError.value = "سپر محافظتی فعال است و ارسال سفارش واقعی قفل شده است."
            return
        }
        if (_exchangeBusy.value) return
        viewModelScope.launch {
            _exchangeBusy.value = true
            _exchangeError.value = null
            _exchangeStatus.value = null
            ExchangeTradeClient.placeOrder(creds, order)
                .onSuccess { res ->
                    // Automatically log the executed order into Risco's Journal so Risk-Guard & drawdown track it
                    val inputs = _calculatorInputs.value
                    val calc = calculationResult.value
                    val sameSymbol = inputs.symbol.trim().equals(order.symbol.trim(), ignoreCase = true)
                    val entryPrice = res.averagePrice?.takeIf { it > 0.0 }
                        ?: order.limitPrice?.takeIf { it > 0.0 }
                        ?: if (sameSymbol) NumberFormatUtils.parseDoubleOrZero(inputs.entryPriceText) else 0.0
                    val stopLoss = if (sameSymbol) NumberFormatUtils.parseDoubleOrZero(inputs.stopLossText) else 0.0
                    val takeProfit = if (sameSymbol) NumberFormatUtils.parseDoubleOrZero(inputs.takeProfitText) else 0.0
                    val qty = res.executedQuantity.takeIf { it > 0.0 } ?: order.quantity
                    val posValue = if (entryPrice > 0.0) entryPrice * qty else 0.0
                    val riskAmt = if (sameSymbol && stopLoss > 0.0 && entryPrice > 0.0) {
                        kotlin.math.abs(entryPrice - stopLoss) * qty
                    } else 0.0
                    val cap = profile.value.riskCapital.coerceAtLeast(1.0)
                    val riskPct = if (riskAmt > 0.0) (riskAmt / cap * 100.0).coerceIn(0.0, 100.0) else 0.0
                    val trade = TradeEntry(
                        symbol = order.symbol.trim().uppercase().ifEmpty { "ASSET" },
                        directionName = if (order.side == ExchangeOrderSide.BUY) TradeDirection.LONG.name else TradeDirection.SHORT.name,
                        modeName = if (provider.isTestnet) TradeMode.PAPER.name else TradeMode.REAL.name,
                        entryPrice = entryPrice.coerceAtLeast(0.0),
                        stopLoss = stopLoss.coerceAtLeast(0.0),
                        takeProfit = takeProfit.coerceAtLeast(0.0),
                        positionValue = posValue.coerceAtLeast(0.0),
                        units = qty.coerceAtLeast(0.0),
                        riskAmount = riskAmt.coerceAtLeast(0.0),
                        riskPercent = riskPct,
                        leverage = 1,
                        plannedRR = if (sameSymbol) calc.riskRewardRatio.coerceAtLeast(0.0) else 0.0,
                        emotionName = EmotionState.CALM.name,
                        checklistScore = if (stopLoss > 0.0 && takeProfit > 0.0) 5 else 3,
                        statusName = TradeStatus.OPEN.name,
                        notes = "ثبت خودکار از ${provider.shortBadge} • شناسه سفارش: ${res.orderId}".take(300),
                        portfolioName = inputs.portfolioName.ifBlank { "اصلی" }
                    )
                    val newId = repository.addTrade(trade)
                    cloudSyncRepository.pushTrade(trade.copy(id = newId))

                    val combinedMsg = "${res.messageFa} (در ژورنال هم ثبت شد)"
                    _exchangeStatus.value = combinedMsg
                    _snackbarMessage.value = combinedMsg
                    ExchangeTradeClient.fetchBalances(creds).onSuccess { _exchangeBalances.value = it }
                    ExchangeTradeClient.fetchOpenOrders(creds).onSuccess { _exchangeOpenOrders.value = it }
                }
                .onFailure { err ->
                    _exchangeError.value = err.message ?: "ارسال سفارش به صرافی ناموفق بود."
                }
            _exchangeBusy.value = false
        }
    }

    fun cancelExchangeOrder(order: ExchangeOpenOrder) {
        val provider = _activeExchangeProvider.value
        val creds = exchangeVault.loadCredentials(provider) ?: return
        if (_exchangeBusy.value) return
        viewModelScope.launch {
            _exchangeBusy.value = true
            _exchangeError.value = null
            ExchangeTradeClient.cancelOrder(creds, order)
                .onSuccess { msg ->
                    _exchangeStatus.value = msg
                    _snackbarMessage.value = msg
                    ExchangeTradeClient.fetchBalances(creds).onSuccess { _exchangeBalances.value = it }
                    ExchangeTradeClient.fetchOpenOrders(creds).onSuccess { _exchangeOpenOrders.value = it }
                }
                .onFailure { err ->
                    _exchangeError.value = err.message ?: "لغو سفارش ناموفق بود."
                }
            _exchangeBusy.value = false
        }
    }

    val spotHoldings: StateFlow<List<SpotHolding>> = combine(_myPrivateOrders, _livePrices) { orders, prices ->
        PnlAccountingEngine.computeSpotHoldings(orders, prices)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pnlSummary: StateFlow<UserPnlSummary> = combine(
        combine(_walletBalance, _myPrivateOrders, spotHoldings) { wallet, orders, holdings ->
            Triple(wallet, orders, holdings)
        },
        combine(journalStats, proJournalMetrics, _liveUsdtTomanQuote) { stats, pro, tmn ->
            Triple(stats, pro, tmn?.priceToman ?: 0.0)
        }
    ) { (wallet, orders, holdings), (stats, pro, tmnRate) ->
        PnlAccountingEngine.computeUserPnlSummary(
            walletBalance = wallet,
            serverOrders = orders,
            spotHoldings = holdings,
            journalStats = stats,
            journalProMetrics = pro,
            usdtToTomanRate = tmnRate
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        UserPnlSummary(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0, 0, null)
    )

    fun selectEasyBuySymbol(symbol: String?) {
        _easyBuyPreselectedSymbol.value = symbol?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
    }

    fun refreshMarketNews() {
        if (_newsLoading.value) return
        viewModelScope.launch {
            _newsLoading.value = true
            _newsError.value = null
            LiveNewsService.fetchLatestNews(maxItems = 10)
                .onSuccess { items ->
                    _newsItems.value = items
                }
                .onFailure { err ->
                    _newsError.value = err.message ?: "دریافت اخبار بازار انجام نشد."
                }
            _newsLoading.value = false
        }
    }

    fun analyzeMarketNewsWithAi() {
        if (_newsAiAnalyzing.value) return
        val currentNews = _newsItems.value
        if (currentNews.isEmpty()) {
            _snackbarMessage.value = "ابتدا اخبار بازار را به‌روزرسانی کنید."
            return
        }
        val state = _subscriptionState.value
        if (state.isFreeQuotaExhausted) {
            _snackbarMessage.value = "سهمیه روزانه رایگان شما (${SubscriptionManager.FREE_DAILY_AI_LIMIT} پیام) تمام شده است. برای تحلیل نامحدود، اشتراک Pro را فعال کنید."
            return
        }
        viewModelScope.launch {
            _newsAiAnalyzing.value = true
            LiveNewsService.analyzeNewsWithAi(news = currentNews)
                .onSuccess { analysis ->
                    _newsAiAnalysis.value = analysis
                    if (!state.isDirectProActive && !state.isOwnerAccount) {
                        subscriptionManager.recordQuery(AiTier.STANDARD)
                        _subscriptionState.value = buildSubscriptionState()
                    }
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.message ?: "تحلیل هوشمند اخبار در این لحظه انجام نشد."
                }
            _newsAiAnalyzing.value = false
        }
    }

    fun submitKycRequest(
        fullName: String,
        nationalCode: String,
        idCardBase64: String,
        selfieBase64: String
    ) {
        viewModelScope.launch {
            _accountBusy.value = true
            cloudSyncRepository.submitKycRequest(fullName, nationalCode, idCardBase64, selfieBase64)
                .onSuccess {
                    _snackbarMessage.value = "مدارک احراز هویت با موفقیت ارسال شد و در انتظار تأیید مدیر است."
                    if (_subscriptionState.value.isOwnerAccount) loadOwnerAccountReviews()
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "ارسال مدارک احراز هویت ناموفق بود."
                }
            _accountBusy.value = false
        }
    }

    fun submitBankAccount(
        bankName: String,
        cardHolderName: String,
        cardNumber: String,
        shebaNumber: String
    ) {
        viewModelScope.launch {
            _accountBusy.value = true
            cloudSyncRepository.submitBankAccount(bankName, cardHolderName, cardNumber, shebaNumber)
                .onSuccess {
                    _snackbarMessage.value = "اطلاعات بانکی ثبت شد و در انتظار تأیید مدیر است."
                    if (_subscriptionState.value.isOwnerAccount) loadOwnerAccountReviews()
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "ثبت اطلاعات بانکی ناموفق بود."
                }
            _accountBusy.value = false
        }
    }

    fun loadOwnerAccountReviews() {
        if (!_subscriptionState.value.isOwnerAccount) return
        viewModelScope.launch {
            _accountBusy.value = true
            cloudSyncRepository.fetchAllKycRequestsForOwner()
                .onSuccess { _ownerKycRequests.value = it }
            cloudSyncRepository.fetchAllBankAccountsForOwner()
                .onSuccess { _ownerBankAccounts.value = it }
            _accountBusy.value = false
        }
    }

    fun reviewKycRequest(uid: String, approve: Boolean, note: String = "") {
        if (!_subscriptionState.value.isOwnerAccount) return
        viewModelScope.launch {
            _accountBusy.value = true
            cloudSyncRepository.reviewKycRequest(uid, approve, note)
                .onSuccess {
                    _snackbarMessage.value = if (approve) "احراز هویت کاربر تأیید شد." else "درخواست احراز هویت رد شد."
                    loadOwnerAccountReviews()
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "ثبت نتیجه بررسی انجام نشد."
                }
            _accountBusy.value = false
        }
    }

    fun reviewBankAccount(uid: String, approve: Boolean, note: String = "") {
        if (!_subscriptionState.value.isOwnerAccount) return
        viewModelScope.launch {
            _accountBusy.value = true
            cloudSyncRepository.reviewBankAccount(uid, approve, note)
                .onSuccess {
                    _snackbarMessage.value = if (approve) "حساب بانکی کاربر تأیید شد." else "حساب بانکی رد شد."
                    loadOwnerAccountReviews()
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "ثبت نتیجه بررسی حساب بانکی انجام نشد."
                }
            _accountBusy.value = false
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            resetChecklist()
            _aiMessages.value = emptyList()
            _isLocked.value = false
            _snackbarMessage.value = "تمام داده‌های محلی پاک‌سازی شد."
        }
    }
}
