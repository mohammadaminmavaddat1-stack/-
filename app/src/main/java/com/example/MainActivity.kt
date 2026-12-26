package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Settings
import com.example.ui.theme.RiscoIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppDiagnosticsLogger
import com.example.data.AuthSessionPrefs
import com.example.data.PdfReportGenerator
import com.example.data.ShieldNotifier
import com.example.data.TradeEntry
import com.example.data.configureAppCheck
import com.example.data.signOutGoogle
import com.example.ui.ShieldTab
import com.example.ui.ShieldViewModel
import com.example.ui.components.FloatingRiscoBottomBar
import com.example.ui.components.RiscoFloatingNavItems
import com.example.ui.components.SupportHeadsetFab
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.AddManualTradeSheet
import com.example.ui.screens.AiCoachScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CalculatorScreen
import com.example.ui.screens.CloseTradeSheet
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EasyBuyScreen
import com.example.ui.screens.EditBucketsSheet
import com.example.ui.screens.EditTradeSheet
import com.example.ui.screens.ExchangeTradeSheet
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.MarketsSheet
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PreTradeGuardSaveSheet
import com.example.ui.screens.RiskGuardScreen
import com.example.ui.screens.SettingsSheet
import com.example.ui.screens.PaymentSheet
import com.example.ui.screens.PrivateServerSheet
import com.example.ui.screens.SubscriptionSheet
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.VaultLockScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.screens.WalletSheet
import com.example.ui.theme.CapitalShieldTheme
import com.example.ui.theme.LocalShieldColors
import com.example.ui.theme.ThemeMode
import androidx.credentials.CredentialManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : FragmentActivity() {

    private fun canUseBiometrics(): Boolean {
        val manager = BiometricManager.from(this)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        return manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun showBiometricPrompt(
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        onError("احراز هویت بیومتریک ناموفق بود؛ از پین‌کد استفاده کنید.")
                    }
                }
            }
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("باز کردن ریسکو")
            .setSubtitle("برای دسترسی به سبد و ژورنال معاملات تأیید هویت کنید")
            .setNegativeButtonText("استفاده از پین‌کد")
            .build()
        prompt.authenticate(promptInfo)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppDiagnosticsLogger.install(this)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            val authScope = rememberCoroutineScope()
            val credentialManager = remember { CredentialManager.create(this) }

            LaunchedEffect(currentUser?.uid, currentUser?.email) {
                val user = currentUser
                if (user != null) {
                    AuthSessionPrefs.saveVerifiedAccount(this@MainActivity, user.uid, user.email)
                }
            }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    val user = auth.currentUser
                    if (user != null) {
                        AuthSessionPrefs.saveVerifiedAccount(this@MainActivity, user.uid, user.email)
                    }
                    currentUser = user
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose {
                    Firebase.auth.removeAuthStateListener(listener)
                }
            }

            if (currentUser == null) {
                CapitalShieldTheme(themeMode = ThemeMode.SYSTEM) {
                    AuthScreen(
                        onAuthSuccess = { user ->
                            AuthSessionPrefs.saveVerifiedAccount(this@MainActivity, user.uid, user.email)
                            currentUser = user
                        }
                    )
                }
            } else {
                val uid = currentUser!!.uid
                val userEmail = currentUser?.email
                key(uid) {
                    val viewModel: ShieldViewModel = viewModel(key = uid)
                    val profile by viewModel.profile.collectAsStateWithLifecycle()
                    val profileLoaded by viewModel.profileLoaded.collectAsStateWithLifecycle()
                    val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()
                    val pinError by viewModel.pinError.collectAsStateWithLifecycle()
                    val themeMode = ThemeMode.entries.firstOrNull { it.name == profile.themeModeName }
                        ?: ThemeMode.SYSTEM
                    val biometricAvailable = remember { canUseBiometrics() }
                    var autoBiometricPrompted by remember { mutableStateOf(false) }

                    LaunchedEffect(isLocked, profile.biometricLockEnabled, biometricAvailable) {
                        if (isLocked && profile.biometricLockEnabled && biometricAvailable && !autoBiometricPrompted) {
                            autoBiometricPrompted = true
                            showBiometricPrompt(
                                onSuccess = viewModel::unlockWithBiometric,
                                onError = viewModel::showMessage
                            )
                        }
                    }

                    CapitalShieldTheme(themeMode = themeMode) {
                        when {
                            !profileLoaded -> {
                                Box(modifier = Modifier.fillMaxSize())
                            }
                            isLocked -> {
                                VaultLockScreen(
                                    errorMessage = pinError,
                                    biometricAvailable = biometricAvailable && profile.biometricLockEnabled,
                                    onBiometricClick = {
                                        showBiometricPrompt(
                                            onSuccess = viewModel::unlockWithBiometric,
                                            onError = viewModel::showMessage
                                        )
                                    },
                                    onPinEntered = viewModel::unlockWithPin,
                                    onClearError = viewModel::clearPinError
                                )
                            }
                            !profile.onboardingCompleted -> {
                                OnboardingScreen(
                                    onComplete = { openBuckets ->
                                        viewModel.completeOnboarding()
                                        if (openBuckets) {
                                            viewModel.selectTab(ShieldTab.DASHBOARD)
                                        }
                                    }
                                )
                            }
                            else -> {
                                CapitalShieldApp(
                                    viewModel = viewModel,
                                    biometricAvailable = biometricAvailable,
                                    userEmail = userEmail,
                                    onSignOut = {
                                        signOutGoogle(
                                            context = this@MainActivity,
                                            credentialManager = credentialManager,
                                            scope = authScope,
                                            onSignOutComplete = { currentUser = null }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class NavDestination(
    val tab: ShieldTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val Destinations = listOf(
    NavDestination(
        tab = ShieldTab.DASHBOARD,
        labelRes = R.string.nav_dashboard,
        selectedIcon = RiscoIcons.ShieldFilled,
        unselectedIcon = RiscoIcons.ShieldOutlined,
        testTag = "nav_dashboard"
    ),
    NavDestination(
        tab = ShieldTab.CALCULATOR,
        labelRes = R.string.nav_calculator,
        selectedIcon = RiscoIcons.CalculateFilled,
        unselectedIcon = RiscoIcons.CalculateOutlined,
        testTag = "nav_calculator"
    ),
    NavDestination(
        tab = ShieldTab.TOOLS,
        labelRes = R.string.nav_tools,
        selectedIcon = RiscoIcons.ConstructionFilled,
        unselectedIcon = RiscoIcons.ConstructionOutlined,
        testTag = "nav_tools"
    ),
    NavDestination(
        tab = ShieldTab.GUARD,
        labelRes = R.string.nav_guard,
        selectedIcon = RiscoIcons.HealthAndSafetyFilled,
        unselectedIcon = RiscoIcons.HealthAndSafetyOutlined,
        testTag = "nav_guard"
    ),
    NavDestination(
        tab = ShieldTab.JOURNAL,
        labelRes = R.string.nav_journal,
        selectedIcon = RiscoIcons.BookFilled,
        unselectedIcon = RiscoIcons.BookOutlined,
        testTag = "nav_journal"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CapitalShieldApp(
    viewModel: ShieldViewModel,
    biometricAvailable: Boolean,
    userEmail: String? = null,
    onSignOut: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val filteredPortfolioTrades by viewModel.portfolioFilteredTrades.collectAsStateWithLifecycle()
    val safetyScore by viewModel.safetyScore.collectAsStateWithLifecycle()
    val drawdownStatus by viewModel.drawdownStatus.collectAsStateWithLifecycle()
    val openRiskExposure by viewModel.openRiskExposure.collectAsStateWithLifecycle()
    val journalStats by viewModel.journalStats.collectAsStateWithLifecycle()
    val proMetrics by viewModel.proJournalMetrics.collectAsStateWithLifecycle()
    val realEquityCurve by viewModel.realEquityCurve.collectAsStateWithLifecycle()
    val emotionPerformance by viewModel.emotionPerformance.collectAsStateWithLifecycle()
    val assetConcentration by viewModel.assetConcentration.collectAsStateWithLifecycle()
    val tradingRules by viewModel.tradingRules.collectAsStateWithLifecycle()
    val todayTradesCount by viewModel.todayTradesCount.collectAsStateWithLifecycle()
    val calcRuleViolations by viewModel.calculatorRuleViolations.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val lastSyncedAtMs by viewModel.lastSyncedAtMs.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val calcInputs by viewModel.calculatorInputs.collectAsStateWithLifecycle()
    val calcResult by viewModel.calculationResult.collectAsStateWithLifecycle()
    val feeImpact by viewModel.feeImpact.collectAsStateWithLifecycle()
    val partialTpPlan by viewModel.partialTpPlan.collectAsStateWithLifecycle()
    val livePrices by viewModel.livePrices.collectAsStateWithLifecycle()
    val livePricesLoading by viewModel.livePricesLoading.collectAsStateWithLifecycle()
    val livePricesError by viewModel.livePricesError.collectAsStateWithLifecycle()
    val livePricesUpdatedAtMs by viewModel.livePricesUpdatedAtMs.collectAsStateWithLifecycle()
    val marketTechnicals by viewModel.marketTechnicals.collectAsStateWithLifecycle()
    val marketTechnicalsLoading by viewModel.marketTechnicalsLoading.collectAsStateWithLifecycle()
    val marketTechnicalsError by viewModel.marketTechnicalsError.collectAsStateWithLifecycle()
    val liveFxQuote by viewModel.liveFxQuote.collectAsStateWithLifecycle()
    val liveFxLoading by viewModel.liveFxLoading.collectAsStateWithLifecycle()
    val liveFxError by viewModel.liveFxError.collectAsStateWithLifecycle()
    val liveUsdtTomanQuote by viewModel.liveUsdtTomanQuote.collectAsStateWithLifecycle()
    val liveUsdtTomanLoading by viewModel.liveUsdtTomanLoading.collectAsStateWithLifecycle()
    val liveUsdtTomanError by viewModel.liveUsdtTomanError.collectAsStateWithLifecycle()
    val activeExchangeProvider by viewModel.activeExchangeProvider.collectAsStateWithLifecycle()
    val connectedExchanges by viewModel.connectedExchanges.collectAsStateWithLifecycle()
    val exchangeBalances by viewModel.exchangeBalances.collectAsStateWithLifecycle()
    val exchangeOpenOrders by viewModel.exchangeOpenOrders.collectAsStateWithLifecycle()
    val exchangeBusy by viewModel.exchangeBusy.collectAsStateWithLifecycle()
    val exchangeError by viewModel.exchangeError.collectAsStateWithLifecycle()
    val exchangeStatus by viewModel.exchangeStatus.collectAsStateWithLifecycle()
    val realTradeLocked = profile.strictModeEnabled && drawdownStatus.dailyBreached
    val checklist by viewModel.checklist.collectAsStateWithLifecycle()
    val simInputs by viewModel.simulatorInputs.collectAsStateWithLifecycle()
    val simResult by viewModel.simulationResult.collectAsStateWithLifecycle()
    val simCompareResult by viewModel.simCompareResult.collectAsStateWithLifecycle()
    val coolingOffRemainingMs by viewModel.coolingOffRemainingMs.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val aiBusy by viewModel.aiBusy.collectAsStateWithLifecycle()
    val aiAttachContext by viewModel.aiAttachContext.collectAsStateWithLifecycle()
    val subscriptionState by viewModel.subscriptionState.collectAsStateWithLifecycle()
    val activationRequests by viewModel.activationRequests.collectAsStateWithLifecycle()
    val activationRequestsLoading by viewModel.activationRequestsLoading.collectAsStateWithLifecycle()
    val appUpdateConfig by viewModel.appUpdateConfig.collectAsStateWithLifecycle()
    val walletBalance by viewModel.walletBalance.collectAsStateWithLifecycle()
    val myWalletRequests by viewModel.myWalletRequests.collectAsStateWithLifecycle()
    val ownerWalletRequests by viewModel.ownerWalletRequests.collectAsStateWithLifecycle()
    val cryptoWalletConfig by viewModel.cryptoWalletConfig.collectAsStateWithLifecycle()
    val walletBusy by viewModel.walletBusy.collectAsStateWithLifecycle()
    val privateMarkets by viewModel.privateMarkets.collectAsStateWithLifecycle()
    val myPrivateOrders by viewModel.myPrivateOrders.collectAsStateWithLifecycle()
    val ownerPrivateOrders by viewModel.ownerPrivateOrders.collectAsStateWithLifecycle()
    val privateServerBusy by viewModel.privateServerBusy.collectAsStateWithLifecycle()
    val newsItems by viewModel.newsItems.collectAsStateWithLifecycle()
    val newsLoading by viewModel.newsLoading.collectAsStateWithLifecycle()
    val newsError by viewModel.newsError.collectAsStateWithLifecycle()
    val newsAiAnalysis by viewModel.newsAiAnalysis.collectAsStateWithLifecycle()
    val newsAiAnalyzing by viewModel.newsAiAnalyzing.collectAsStateWithLifecycle()
    val myKycRequest by viewModel.myKycRequest.collectAsStateWithLifecycle()
    val ownerKycRequests by viewModel.ownerKycRequests.collectAsStateWithLifecycle()
    val myBankAccount by viewModel.myBankAccount.collectAsStateWithLifecycle()
    val ownerBankAccounts by viewModel.ownerBankAccounts.collectAsStateWithLifecycle()
    val accountBusy by viewModel.accountBusy.collectAsStateWithLifecycle()
    val easyBuyPreselectedSymbol by viewModel.easyBuyPreselectedSymbol.collectAsStateWithLifecycle()
    val spotHoldings by viewModel.spotHoldings.collectAsStateWithLifecycle()
    val pnlSummary by viewModel.pnlSummary.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    // Runtime notification permission launcher (Android 13+)
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            ShieldNotifier.scheduleWeeklyReviewReminder(context)
            ShieldNotifier.showNotification(
                context = context,
                id = 9001,
                title = "یادآور هفتگی ریسکو فعال شد",
                body = "هر ۷ روز یک‌بار برای مرور معاملات باز و انضباط سبد به شما یادآوری می‌شود."
            )
            viewModel.showMessage("یادآور هفتگی فعال شد.")
        } else {
            viewModel.showMessage("مجوز اعلان داده نشد؛ می‌توانید از تنظیمات گوشی آن را فعال کنید.")
        }
    }

    // Zero-permission SAF Backup / Restore / CSV / PDF launchers
    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val json = viewModel.exportBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("دسترسی به فایل ممکن نشد.")
                }
            }
            viewModel.showMessage(
                if (result.isSuccess) "نسخه پشتیبان JSON با موفقیت ذخیره شد."
                else "خطا در ذخیره فایل پشتیبان."
            )
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val csv = viewModel.exportTradesCsv()
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("دسترسی به فایل ممکن نشد.")
                }
            }
            viewModel.showMessage(
                if (result.isSuccess) "خروجی اکسل (CSV) با موفقیت ذخیره شد."
                else "خطا در ذخیره خروجی CSV."
            )
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        PdfReportGenerator.writeReport(
                            context = context,
                            outputStream = stream,
                            profile = profile,
                            safetyScore = safetyScore,
                            stats = journalStats,
                            proMetrics = proMetrics,
                            openRisk = openRiskExposure,
                            emotionPerformance = emotionPerformance,
                            trades = filteredPortfolioTrades
                        )
                    } ?: error("دسترسی به فایل ممکن نشد.")
                }
            }
            viewModel.showMessage(
                if (result.isSuccess) "گزارش PDF با موفقیت ذخیره شد."
                else "خطا در تولید گزارش PDF."
            )
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val readResult = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bytes = ByteArray(2_000_001)
                        var offset = 0
                        while (offset < bytes.size) {
                            val read = stream.read(bytes, offset, bytes.size - offset)
                            if (read <= 0) break
                            offset += read
                        }
                        if (offset >= bytes.size) error("حجم فایل بیش از ۲ مگابایت است.")
                        String(bytes, 0, offset, Charsets.UTF_8)
                    } ?: error("خواندن فایل ممکن نشد.")
                }
            }
            readResult
                .onSuccess { viewModel.importBackupJson(it) }
                .onFailure { viewModel.showMessage(it.message ?: "خطا در خواندن فایل پشتیبان.") }
        }
    }

    BackHandler(enabled = selectedTab != ShieldTab.DASHBOARD) {
        viewModel.selectTab(ShieldTab.DASHBOARD)
    }

    var showEditBuckets by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showAccountScreen by remember { mutableStateOf(false) }
    var showAiCoach by remember { mutableStateOf(false) }
    var showMarketsSheet by remember { mutableStateOf(false) }
    var showExchangeSheet by remember { mutableStateOf(false) }
    var showPrivateServerSheet by remember { mutableStateOf(false) }
    var showWalletSheet by remember { mutableStateOf(false) }
    var showSubscriptionSheet by remember { mutableStateOf(false) }
    var showPaymentSheet by remember { mutableStateOf(false) }
    var showGuardSaveSheet by remember { mutableStateOf(false) }
    var showAddManualTrade by remember { mutableStateOf(false) }
    var tradeToClose by remember { mutableStateOf<TradeEntry?>(null) }
    var tradeToEdit by remember { mutableStateOf<TradeEntry?>(null) }
    var supportFallbackEmail by remember { mutableStateOf<String?>(null) }
    var marketsSubTab by remember { mutableStateOf(0) } // 0=Live Prices, 1=Risk Calculator, 2=Tools

    val semantic = LocalShieldColors.current

    if (showAccountScreen && !showAiCoach) {
        AccountScreen(
            userEmail = userEmail,
            isOwnerAccount = subscriptionState.isOwnerAccount,
            myKyc = myKycRequest,
            ownerKycList = ownerKycRequests,
            myBankAccount = myBankAccount,
            ownerBankList = ownerBankAccounts,
            isBusy = accountBusy,
            connectedExchanges = connectedExchanges,
            pinLockEnabled = profile.pinLockEnabled,
            biometricEnabled = profile.biometricLockEnabled,
            biometricAvailable = biometricAvailable,
            onSubmitKyc = viewModel::submitKycRequest,
            onSubmitBankAccount = viewModel::submitBankAccount,
            onRefreshOwnerReviews = viewModel::loadOwnerAccountReviews,
            onReviewKyc = viewModel::reviewKycRequest,
            onReviewBank = viewModel::reviewBankAccount,
            onOpenExchangeApi = {
                showAccountScreen = false
                showExchangeSheet = true
            },
            onOpenSettings = {
                showAccountScreen = false
                showSettings = true
            },
            onSignOut = {
                showAccountScreen = false
                onSignOut()
            },
            onNotify = viewModel::showMessage,
            onBack = { showAccountScreen = false }
        )
        return
    }

    if (showPrivateServerSheet && !showAiCoach) {
        PrivateServerSheet(
            walletBalance = walletBalance,
            markets = privateMarkets,
            myOrders = myPrivateOrders,
            ownerOrders = ownerPrivateOrders,
            isOwnerAccount = subscriptionState.isOwnerAccount,
            isBusy = privateServerBusy,
            onOpenOrder = viewModel::openPrivateServerOrder,
            onCloseOrder = viewModel::closePrivateServerOrder,
            onSettleOrder = viewModel::settlePrivateServerOrder,
            onCancelOrder = viewModel::cancelPrivateServerOrder,
            onUpsertMarket = { sym, nameFa, price ->
                viewModel.upsertPrivateMarketPrice(sym, nameFa, price, true)
            },
            onRefreshOwnerOrders = viewModel::loadOwnerPrivateOrders,
            onOpenWallet = {
                showPrivateServerSheet = false
                showWalletSheet = true
            },
            onNotify = viewModel::showMessage,
            onBack = { showPrivateServerSheet = false }
        )
        return
    }

    if (showExchangeSheet && !showAiCoach) {
        ExchangeTradeSheet(
            activeProvider = activeExchangeProvider,
            connectedProviders = connectedExchanges,
            balances = exchangeBalances,
            openOrders = exchangeOpenOrders,
            isBusy = exchangeBusy,
            errorMessage = exchangeError,
            statusMessage = exchangeStatus,
            prefillSymbol = calcInputs.symbol,
            prefillDirection = calcInputs.direction,
            prefillPrice = com.example.domain.NumberFormatUtils.parseDoubleOrZero(calcInputs.entryPriceText),
            prefillQuantity = calcResult.units,
            prefillStopLoss = com.example.domain.NumberFormatUtils.parseDoubleOrZero(calcInputs.stopLossText),
            prefillTakeProfit = com.example.domain.NumberFormatUtils.parseDoubleOrZero(calcInputs.takeProfitText),
            prefillRiskPercent = calcInputs.riskPercent,
            prefillPlannedRR = calcResult.riskRewardRatio,
            defaultRiskPercent = profile.defaultRiskPercent,
            realTradeLocked = realTradeLocked,
            coolingOffRemainingMs = coolingOffRemainingMs,
            onSelectProvider = viewModel::selectExchangeProvider,
            onSaveCredentials = viewModel::saveExchangeCredentials,
            onClearCredentials = viewModel::clearExchangeCredentials,
            onRefreshAccount = viewModel::refreshExchangeAccount,
            onFetchLivePrice = viewModel::fetchLivePriceForExchange,
            onPlaceOrder = viewModel::placeExchangeOrder,
            onCancelOrder = viewModel::cancelExchangeOrder,
            onBack = { showExchangeSheet = false }
        )
        return
    }

    if (showMarketsSheet && !showAiCoach) {
        MarketsSheet(
            livePrices = livePrices,
            livePricesLoading = livePricesLoading,
            livePricesError = livePricesError,
            livePricesUpdatedAtMs = livePricesUpdatedAtMs,
            liveFxQuote = liveFxQuote,
            liveFxLoading = liveFxLoading,
            liveUsdtTomanQuote = liveUsdtTomanQuote,
            liveUsdtTomanLoading = liveUsdtTomanLoading,
            liveUsdtTomanError = liveUsdtTomanError,
            onRefreshAll = viewModel::refreshAllMarkets,
            onSelectForCalculator = { quote ->
                viewModel.applyLivePriceQuote(quote)
                showMarketsSheet = false
                viewModel.selectTab(ShieldTab.CALCULATOR)
            },
            onAskAiAboutMarket = { symbol, nameFa ->
                showMarketsSheet = false
                showAiCoach = true
                viewModel.sendAiMessage(
                    "اگر همین الان $nameFa ($symbol) بخرم، بر اساس تحلیل چندتایم‌فریمی (۱۵ دقیقه‌ای و ۱ ساعته)، RSI، MACD، حجم و ATR بگو در ۱ ساعت آینده احتمالاً سود است یا ضرر؟ بازه قیمتی محتمل، تأثیر کارمزد، حد ضرر منطقی و جمع‌بندی صریح (ورود کنترل‌شده یا صبر) را بنویس."
                )
            },
            onEasyBuyCoin = { quote ->
                viewModel.selectEasyBuySymbol(quote.symbol)
                showMarketsSheet = false
                viewModel.selectTab(ShieldTab.EASY_BUY)
            },
            onTradeCoin = { _ ->
                showMarketsSheet = false
                viewModel.selectTab(ShieldTab.TRADE)
            },
            onBack = { showMarketsSheet = false }
        )
        return
    }

    if (showAiCoach) {
        AiCoachScreen(
            status = viewModel.aiCoachStatus,
            subscriptionState = subscriptionState,
            messages = aiMessages,
            isBusy = aiBusy,
            attachContext = aiAttachContext,
            profile = profile,
            safetyScore = safetyScore,
            drawdownStatus = drawdownStatus,
            journalStats = journalStats,
            proMetrics = proMetrics,
            openRiskExposure = openRiskExposure,
            onSelectTier = viewModel::setAiTier,
            onOpenSubscription = { showSubscriptionSheet = true },
            onToggleAttachContext = viewModel::toggleAiAttachContext,
            onSendMessage = { prompt, bmp -> viewModel.sendAiMessage(prompt, bmp) },
            onNotify = viewModel::showMessage,
            onClearChat = viewModel::clearAiChat,
            onBack = { showAiCoach = false }
        )
        if (showSubscriptionSheet) {
            SubscriptionSheet(
                state = subscriptionState,
                activationRequests = activationRequests,
                activationRequestsLoading = activationRequestsLoading,
                onSelectTier = viewModel::setAiTier,
                onActivateAccountDirect = viewModel::activateAccountDirect,
                onSubmitActivationRequest = viewModel::submitActivationRequest,
                onRefreshRequests = viewModel::loadActivationRequests,
                onApproveRequest = viewModel::approveActivationRequest,
                onRejectRequest = viewModel::rejectActivationRequest,
                onRefreshEntitlement = { viewModel.refreshSubscriptionEntitlement(showToast = true) },
                onOpenPayment = { showPaymentSheet = true },
                onPublishUpdateNotice = viewModel::publishAppUpdateNotice,
                onNotify = viewModel::showMessage,
                onDismiss = { showSubscriptionSheet = false }
            )
        }
        if (showPaymentSheet) {
            PaymentSheet(
                state = subscriptionState,
                onSubmitActivationRequest = viewModel::submitActivationRequest,
                onNotify = viewModel::showMessage,
                onDismiss = { showPaymentSheet = false }
            )
        }
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = if (!useRail) 96.dp else 0.dp)
                    )
                },
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = RiscoIcons.ShieldFilled,
                                    contentDescription = null,
                                    tint = semantic.gold,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showAccountScreen = true },
                                modifier = Modifier.testTag("open_account_button")
                            ) {
                                Icon(
                                    imageVector = RiscoIcons.PersonCircle,
                                    contentDescription = "حساب کاربری و احراز هویت",
                                    tint = semantic.profit
                                )
                            }
                            IconButton(
                                onClick = { showPaymentSheet = true },
                                modifier = Modifier.testTag("open_payment_button")
                            ) {
                                Icon(
                                    imageVector = RiscoIcons.WorkspacePremium,
                                    contentDescription = "اشتراک تخصصی ریسکو",
                                    tint = semantic.gold
                                )
                            }
                            IconButton(
                                onClick = { showAiCoach = true },
                                modifier = Modifier.testTag("open_ai_coach_button")
                            ) {
                                Icon(
                                    imageVector = RiscoIcons.AutoAwesome,
                                    contentDescription = stringResource(R.string.cd_open_ai_coach),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = { showSettings = true },
                                modifier = Modifier.testTag("settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = stringResource(R.string.cd_settings)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                },
                floatingActionButton = {
                    if (selectedTab == ShieldTab.JOURNAL) {
                        FloatingActionButton(
                            onClick = { showAddManualTrade = true },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .padding(bottom = if (!useRail) 88.dp else 0.dp)
                                .testTag("journal_add_fab")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = stringResource(R.string.cd_add_trade)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            RiscoFloatingNavItems.forEach { dest ->
                                val selected = selectedTab == dest.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        Crossfade(
                            targetState = selectedTab,
                            animationSpec = tween(220),
                            label = "tab_crossfade"
                        ) { tab ->
                            when (tab) {
                                ShieldTab.DASHBOARD -> DashboardScreen(
                                    profile = profile,
                                    safetyScore = safetyScore,
                                    drawdownStatus = drawdownStatus,
                                    openRiskExposure = openRiskExposure,
                                    onEditBuckets = { showEditBuckets = true },
                                    onOpenCalculator = {
                                        marketsSubTab = 1
                                        viewModel.selectTab(ShieldTab.MARKETS)
                                    },
                                    onOpenGuard = { viewModel.selectTab(ShieldTab.GUARD) },
                                    onOpenAiCoach = { showAiCoach = true },
                                    appUpdateConfig = appUpdateConfig,
                                    livePrices = livePrices,
                                    liveUsdtTomanQuote = liveUsdtTomanQuote,
                                    onRefreshMarketsIfStale = { viewModel.refreshMarketsIfStale() },
                                    onOpenMarkets = {
                                        marketsSubTab = 0
                                        viewModel.selectTab(ShieldTab.MARKETS)
                                    },
                                    onOpenWallet = { viewModel.selectTab(ShieldTab.TRADE) },
                                    onOpenJournal = { viewModel.selectTab(ShieldTab.JOURNAL) },
                                    newsItems = newsItems,
                                    newsLoading = newsLoading,
                                    newsError = newsError,
                                    newsAiAnalysis = newsAiAnalysis,
                                    newsAiAnalyzing = newsAiAnalyzing,
                                    onRefreshNews = viewModel::refreshMarketNews,
                                    onAnalyzeNewsWithAi = viewModel::analyzeMarketNewsWithAi
                                )
                                ShieldTab.MARKETS -> Column(modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 6.dp),
                                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(
                                            0 to "قیمت‌های زنده",
                                            1 to "محاسبه‌گر ریسک",
                                            2 to "ابزارها"
                                        ).forEach { (idx, label) ->
                                            FilterChip(
                                                selected = marketsSubTab == idx,
                                                onClick = { marketsSubTab = idx },
                                                label = { Text(label, maxLines = 1) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("markets_subtab_$idx")
                                            )
                                        }
                                    }
                                    when (marketsSubTab) {
                                        0 -> MarketsSheet(
                                            livePrices = livePrices,
                                            livePricesLoading = livePricesLoading,
                                            livePricesError = livePricesError,
                                            livePricesUpdatedAtMs = livePricesUpdatedAtMs,
                                            liveFxQuote = liveFxQuote,
                                            liveFxLoading = liveFxLoading,
                                            liveUsdtTomanQuote = liveUsdtTomanQuote,
                                            liveUsdtTomanLoading = liveUsdtTomanLoading,
                                            liveUsdtTomanError = liveUsdtTomanError,
                                            onRefreshAll = viewModel::refreshAllMarkets,
                                            onSelectForCalculator = { quote ->
                                                viewModel.applyLivePriceQuote(quote)
                                                marketsSubTab = 1
                                            },
                                            onAskAiAboutMarket = { symbol, nameFa ->
                                                showAiCoach = true
                                                viewModel.sendAiMessage(
                                                    "اگر همین الان $nameFa ($symbol) بخرم، بر اساس تحلیل چندتایم‌فریمی (۱۵ دقیقه‌ای و ۱ ساعته)، RSI، MACD، حجم و ATR بگو در ۱ ساعت آینده احتمالاً سود است یا ضرر؟ بازه قیمتی محتمل، تأثیر کارمزد، حد ضرر منطقی و جمع‌بندی صریح (ورود کنترل‌شده یا صبر) را بنویس."
                                                )
                                            },
                                            onEasyBuyCoin = { quote ->
                                                viewModel.selectEasyBuySymbol(quote.symbol)
                                                viewModel.selectTab(ShieldTab.EASY_BUY)
                                            },
                                            onTradeCoin = { _ ->
                                                viewModel.selectTab(ShieldTab.TRADE)
                                            },
                                            onBack = { viewModel.selectTab(ShieldTab.DASHBOARD) },
                                            embedded = true
                                        )
                                        1 -> CalculatorScreen(
                                            profile = profile,
                                            inputs = calcInputs,
                                            result = calcResult,
                                            feeImpact = feeImpact,
                                            partialTpPlan = partialTpPlan,
                                            drawdownStatus = drawdownStatus,
                                            ruleViolations = calcRuleViolations,
                                            coolingOffRemainingMs = coolingOffRemainingMs,
                                            livePrices = livePrices,
                                            livePricesLoading = livePricesLoading,
                                            livePricesError = livePricesError,
                                            livePricesUpdatedAtMs = livePricesUpdatedAtMs,
                                            marketTechnicals = marketTechnicals,
                                            marketTechnicalsLoading = marketTechnicalsLoading,
                                            marketTechnicalsError = marketTechnicalsError,
                                            onFetchLivePrices = {
                                                viewModel.fetchLivePrices()
                                                viewModel.fetchMarketTechnicals()
                                            },
                                            onFetchLivePricesIfStale = {
                                                viewModel.fetchLivePricesIfStale()
                                                if (marketTechnicals == null) viewModel.fetchMarketTechnicals()
                                            },
                                            onFetchMarketTechnicals = { viewModel.fetchMarketTechnicals() },
                                            onOpenMarkets = { marketsSubTab = 0 },
                                            onApplyLivePrice = viewModel::applyLivePriceQuote,
                                            onUpdateInputs = viewModel::updateCalculatorInputs,
                                            onOpenGuardAndSave = { showGuardSaveSheet = true },
                                            onOpenEditBuckets = { showEditBuckets = true },
                                            onOpenExchange = { showExchangeSheet = true }
                                        )
                                        else -> ToolsScreen(
                                            profile = profile,
                                            liveFxQuote = liveFxQuote,
                                            liveFxLoading = liveFxLoading,
                                            liveFxError = liveFxError,
                                            onFetchLiveFx = viewModel::fetchLiveFxRate,
                                            livePrices = livePrices,
                                            livePricesLoading = livePricesLoading,
                                            onFetchLivePrices = viewModel::fetchLivePrices,
                                            liveUsdtTomanQuote = liveUsdtTomanQuote,
                                            liveUsdtTomanLoading = liveUsdtTomanLoading,
                                            liveUsdtTomanError = liveUsdtTomanError,
                                            onFetchLiveUsdtToman = viewModel::fetchLiveUsdtTomanRate,
                                            onOpenMarkets = { marketsSubTab = 0 }
                                        )
                                    }
                                }
                                ShieldTab.TRADE -> PrivateServerSheet(
                                    walletBalance = walletBalance,
                                    markets = privateMarkets,
                                    myOrders = myPrivateOrders,
                                    ownerOrders = ownerPrivateOrders,
                                    isOwnerAccount = subscriptionState.isOwnerAccount,
                                    isBusy = privateServerBusy,
                                    onOpenOrder = viewModel::openPrivateServerOrder,
                                    onCloseOrder = viewModel::closePrivateServerOrder,
                                    onSettleOrder = viewModel::settlePrivateServerOrder,
                                    onCancelOrder = viewModel::cancelPrivateServerOrder,
                                    onUpsertMarket = { sym, nameFa, price ->
                                        viewModel.upsertPrivateMarketPrice(sym, nameFa, price, true)
                                    },
                                    onRefreshOwnerOrders = viewModel::loadOwnerPrivateOrders,
                                    onOpenWallet = { viewModel.selectTab(ShieldTab.WALLET) },
                                    onNotify = viewModel::showMessage,
                                    onBack = { viewModel.selectTab(ShieldTab.DASHBOARD) },
                                    embedded = true
                                )
                                ShieldTab.EASY_BUY -> EasyBuyScreen(
                                    livePrices = livePrices,
                                    livePricesLoading = livePricesLoading,
                                    liveUsdtTomanQuote = liveUsdtTomanQuote,
                                    walletBalance = walletBalance,
                                    isBusy = privateServerBusy,
                                    preselectedSymbol = easyBuyPreselectedSymbol,
                                    onRefreshPrices = viewModel::refreshAllMarkets,
                                    onSubmitOrder = { market, side, qty, onSuccess ->
                                        viewModel.openPrivateServerOrder(
                                            market = market,
                                            side = side,
                                            quantity = qty,
                                            stopLoss = 0.0,
                                            takeProfit = 0.0,
                                            onSuccess = onSuccess
                                        )
                                    },
                                    onOpenWallet = { showWalletSheet = true }
                                )
                                ShieldTab.WALLET -> WalletScreen(
                                    walletBalance = walletBalance,
                                    spotHoldings = spotHoldings,
                                    pnlSummary = pnlSummary,
                                    usdtToTomanRate = liveUsdtTomanQuote?.priceToman ?: 0.0,
                                    pendingRequestsCount = myWalletRequests.count {
                                        it.status == com.example.data.WalletRequestStatus.PENDING
                                    },
                                    onOpenDepositWithdrawSheet = { showWalletSheet = true },
                                    onJumpToEasyBuy = { sym ->
                                        viewModel.selectEasyBuySymbol(sym)
                                        viewModel.selectTab(ShieldTab.EASY_BUY)
                                    },
                                    onOpenJournal = { viewModel.selectTab(ShieldTab.JOURNAL) }
                                )
                                ShieldTab.CALCULATOR -> CalculatorScreen(
                                    profile = profile,
                                    inputs = calcInputs,
                                    result = calcResult,
                                    feeImpact = feeImpact,
                                    partialTpPlan = partialTpPlan,
                                    drawdownStatus = drawdownStatus,
                                    ruleViolations = calcRuleViolations,
                                    coolingOffRemainingMs = coolingOffRemainingMs,
                                    livePrices = livePrices,
                                    livePricesLoading = livePricesLoading,
                                    livePricesError = livePricesError,
                                    livePricesUpdatedAtMs = livePricesUpdatedAtMs,
                                    marketTechnicals = marketTechnicals,
                                    marketTechnicalsLoading = marketTechnicalsLoading,
                                    marketTechnicalsError = marketTechnicalsError,
                                    onFetchLivePrices = {
                                        viewModel.fetchLivePrices()
                                        viewModel.fetchMarketTechnicals()
                                    },
                                    onFetchLivePricesIfStale = {
                                        viewModel.fetchLivePricesIfStale()
                                        if (marketTechnicals == null) viewModel.fetchMarketTechnicals()
                                    },
                                    onFetchMarketTechnicals = { viewModel.fetchMarketTechnicals() },
                                    onOpenMarkets = {
                                        marketsSubTab = 0
                                        viewModel.selectTab(ShieldTab.MARKETS)
                                    },
                                    onApplyLivePrice = viewModel::applyLivePriceQuote,
                                    onUpdateInputs = viewModel::updateCalculatorInputs,
                                    onOpenGuardAndSave = { showGuardSaveSheet = true },
                                    onOpenEditBuckets = { showEditBuckets = true },
                                    onOpenExchange = { showExchangeSheet = true }
                                )
                                ShieldTab.TOOLS -> ToolsScreen(
                                    profile = profile,
                                    liveFxQuote = liveFxQuote,
                                    liveFxLoading = liveFxLoading,
                                    liveFxError = liveFxError,
                                    onFetchLiveFx = viewModel::fetchLiveFxRate,
                                    livePrices = livePrices,
                                    livePricesLoading = livePricesLoading,
                                    onFetchLivePrices = viewModel::fetchLivePrices,
                                    liveUsdtTomanQuote = liveUsdtTomanQuote,
                                    liveUsdtTomanLoading = liveUsdtTomanLoading,
                                    liveUsdtTomanError = liveUsdtTomanError,
                                    onFetchLiveUsdtToman = viewModel::fetchLiveUsdtTomanRate,
                                    onOpenMarkets = {
                                        marketsSubTab = 0
                                        viewModel.selectTab(ShieldTab.MARKETS)
                                    }
                                )
                                ShieldTab.GUARD -> RiskGuardScreen(
                                    profile = profile,
                                    checklist = checklist,
                                    coolingOffRemainingMs = coolingOffRemainingMs,
                                    tradingRules = tradingRules,
                                    todayTradesCount = todayTradesCount,
                                    simInputs = simInputs,
                                    simResult = simResult,
                                    simCompareResult = simCompareResult,
                                    onToggleCheck = viewModel::toggleChecklistItem,
                                    onResetChecklist = viewModel::resetChecklist,
                                    onStartCoolingOff = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            !ShieldNotifier.hasNotificationPermission(context)
                                        ) {
                                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                        viewModel.startCoolingOff24h()
                                    },
                                    onCancelCoolingOff = viewModel::cancelCoolingOff,
                                    onSaveTradingRules = viewModel::saveTradingRules,
                                    onUpdateSimInputs = viewModel::updateSimulatorInputs,
                                    onRerunSimulation = viewModel::rerunSimulation
                                )
                                ShieldTab.JOURNAL -> JournalScreen(
                                    profile = profile,
                                    trades = filteredPortfolioTrades,
                                    stats = journalStats,
                                    proMetrics = proMetrics,
                                    realEquityCurve = realEquityCurve,
                                    emotionPerformance = emotionPerformance,
                                    concentrationReport = assetConcentration,
                                    livePrices = livePrices,
                                    livePricesLoading = livePricesLoading,
                                    livePricesUpdatedAtMs = livePricesUpdatedAtMs,
                                    onFetchLivePrices = viewModel::fetchLivePrices,
                                    onFetchLivePricesIfStale = { viewModel.fetchLivePricesIfStale() },
                                    onSelectPortfolio = viewModel::selectPortfolio,
                                    onAddPortfolio = viewModel::addPortfolio,
                                    onAddTrade = { showAddManualTrade = true },
                                    onEditTrade = { tradeToEdit = it },
                                    onCloseTrade = { tradeToClose = it },
                                    onDeleteTrade = viewModel::deleteTrade,
                                    onOpenAiCoach = { showAiCoach = true },
                                    onRequestWeeklyAiReport = {
                                        showAiCoach = true
                                        viewModel.requestWeeklyAiReport()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (!useRail) {
                // Green circular headset support FAB on the LEFT side (End in RTL) above the floating pill bar
                SupportHeadsetFab(
                    userEmail = userEmail,
                    onNoEmailAppFallback = { email -> supportFallbackEmail = email },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 18.dp, bottom = 92.dp)
                )

                FloatingRiscoBottomBar(
                    selectedTab = selectedTab,
                    onSelectTab = { viewModel.selectTab(it) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }

    if (showEditBuckets) {
        EditBucketsSheet(
            profile = profile,
            onDismiss = { showEditBuckets = false },
            onSave = viewModel::updateCapitalBuckets
        )
    }

    if (showSettings) {
        var dailyReminderEnabled by remember {
            mutableStateOf(ShieldNotifier.isDailyJournalReminderEnabled(context))
        }
        SettingsSheet(
            profile = profile,
            biometricAvailable = biometricAvailable,
            onDismiss = { showSettings = false },
            onSave = viewModel::updateSettings,
            onExportJson = { exportJsonLauncher.launch("risco_backup.json") },
            onImportJson = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
            onExportCsv = { exportCsvLauncher.launch("risco_trades.csv") },
            onExportPdf = { exportPdfLauncher.launch("risco_report.pdf") },
            onScheduleWeeklyReminder = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !ShieldNotifier.hasNotificationPermission(context)
                ) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    ShieldNotifier.scheduleWeeklyReviewReminder(context)
                    ShieldNotifier.showNotification(
                        context = context,
                        id = 9001,
                        title = "یادآور هفتگی ریسکو فعال شد",
                        body = "هر ۷ روز یک‌بار برای مرور معاملات باز و انضباط سبد به شما یادآوری می‌شود."
                    )
                    viewModel.showMessage("یادآور هفتگی فعال شد.")
                }
            },
            dailyJournalReminderEnabled = dailyReminderEnabled,
            onToggleDailyJournalReminder = { enabled ->
                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !ShieldNotifier.hasNotificationPermission(context)
                ) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                dailyReminderEnabled = enabled
                ShieldNotifier.setDailyJournalReminder(context, enabled)
                viewModel.showMessage(
                    if (enabled) "یادآور روزانه ژورنال (ساعت ۲۱:۰۰) فعال شد."
                    else "یادآور روزانه ژورنال غیرفعال شد."
                )
            },
            onEnablePin = viewModel::enablePinLock,
            onDisablePin = viewModel::disablePinLock,
            userEmail = userEmail,
            syncStatus = syncStatus,
            lastSyncedAtMs = lastSyncedAtMs,
            onSyncNow = viewModel::syncNow,
            onOpenPayment = {
                showSettings = false
                showPaymentSheet = true
            },
            onOpenExchange = {
                showSettings = false
                showExchangeSheet = true
            },
            onOpenAccountSecurity = {
                showSettings = false
                showAccountScreen = true
            },
            onSignOut = onSignOut,
            onClearAll = viewModel::clearAllData
        )
    }

    val fallbackEmail = supportFallbackEmail
    if (fallbackEmail != null) {
        AlertDialog(
            onDismissRequest = { supportFallbackEmail = null },
            title = { Text("پشتیبانی ایمیلی ریسکو", fontWeight = FontWeight.Bold) },
            text = {
                Text("برنامه ایمیل روی گوشی پیدا نشد. می‌توانید پیام خود را به ایمیل زیر ارسال کنید:\n\n$fallbackEmail")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(fallbackEmail))
                        viewModel.showMessage("ایمیل پشتیبانی کپی شد.")
                        supportFallbackEmail = null
                    }
                ) {
                    Text("کپی ایمیل")
                }
            },
            dismissButton = {
                TextButton(onClick = { supportFallbackEmail = null }) {
                    Text("بستن")
                }
            }
        )
    }

    if (showWalletSheet) {
        WalletSheet(
            walletBalance = walletBalance,
            myRequests = myWalletRequests,
            ownerRequests = ownerWalletRequests,
            cryptoWalletConfig = cryptoWalletConfig,
            isOwnerAccount = subscriptionState.isOwnerAccount,
            isBusy = walletBusy,
            onSubmitRequest = { type, currency, amount, trackingOrDest, onSuccess ->
                viewModel.submitWalletRequest(
                    type = type,
                    currency = currency,
                    amount = amount,
                    trackingOrDestination = trackingOrDest,
                    onSuccess = onSuccess
                )
            },
            onSaveCryptoWalletConfig = viewModel::saveCryptoWalletConfig,
            onRefreshOwnerRequests = viewModel::loadOwnerWalletRequests,
            onApproveRequest = viewModel::approveWalletRequest,
            onRejectRequest = viewModel::rejectWalletRequest,
            onOpenExchange = { showPrivateServerSheet = true },
            onNotify = viewModel::showMessage,
            onDismiss = { showWalletSheet = false }
        )
    }

    if (showPaymentSheet) {
        PaymentSheet(
            state = subscriptionState,
            onSubmitActivationRequest = viewModel::submitActivationRequest,
            onNotify = viewModel::showMessage,
            onDismiss = { showPaymentSheet = false }
        )
    }

    if (showGuardSaveSheet) {
        PreTradeGuardSaveSheet(
            symbol = calcInputs.symbol,
            checklistScore = checklist.count { it },
            realTradeLocked = realTradeLocked,
            ruleViolations = calcRuleViolations,
            onNotify = viewModel::showMessage,
            onDismiss = { showGuardSaveSheet = false },
            onSave = { symbol, mode, emotion, notes ->
                viewModel.saveCalculatedTradeToJournal(
                    symbol = symbol,
                    mode = mode,
                    emotion = emotion,
                    checklistScore = checklist.count { it },
                    notes = notes
                )
            }
        )
    }

    if (showAddManualTrade) {
        AddManualTradeSheet(
            profile = profile,
            checklistScore = checklist.count { it },
            realTradeLocked = realTradeLocked,
            tradingRules = tradingRules,
            todayTradesCount = todayTradesCount,
            onNotify = viewModel::showMessage,
            onDismiss = { showAddManualTrade = false },
            onSave = viewModel::addManualTrade
        )
    }

    val currentCloseTarget = tradeToClose
    if (currentCloseTarget != null) {
        CloseTradeSheet(
            trade = currentCloseTarget,
            onNotify = viewModel::showMessage,
            onDismiss = { tradeToClose = null },
            onConfirmClose = { exitPrice, notes ->
                viewModel.closeTrade(currentCloseTarget, exitPrice, notes)
            }
        )
    }

    val currentEditTarget = tradeToEdit
    if (currentEditTarget != null) {
        EditTradeSheet(
            trade = currentEditTarget,
            profile = profile,
            onNotify = viewModel::showMessage,
            onDismiss = { tradeToEdit = null },
            onConfirmEdit = { symbol, dir, mode, portfolio, entry, stop, tp, riskAmt, emotion, notes ->
                viewModel.editTrade(
                    original = currentEditTarget,
                    symbol = symbol,
                    direction = dir,
                    mode = mode,
                    portfolioName = portfolio,
                    entryPrice = entry,
                    stopLoss = stop,
                    takeProfit = tp,
                    riskAmount = riskAmt,
                    emotion = emotion,
                    notes = notes
                )
            }
        )
    }
}
