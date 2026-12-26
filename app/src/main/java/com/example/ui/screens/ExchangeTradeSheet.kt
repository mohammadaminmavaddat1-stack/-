package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ExchangeBalanceItem
import com.example.data.ExchangeOpenOrder
import com.example.data.ExchangeOrderRequest
import com.example.data.ExchangeOrderSide
import com.example.data.ExchangeOrderType
import com.example.data.ExchangeProvider
import com.example.data.TradeDirection
import com.example.domain.NumberFormatUtils
import com.example.ui.components.LtrMonoText
import com.example.ui.theme.LocalShieldColors
import com.example.ui.theme.RiscoIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExchangeTradeSheet(
    activeProvider: ExchangeProvider,
    connectedProviders: Set<ExchangeProvider>,
    balances: List<ExchangeBalanceItem>,
    openOrders: List<ExchangeOpenOrder>,
    isBusy: Boolean,
    errorMessage: String?,
    statusMessage: String?,
    prefillSymbol: String,
    prefillDirection: TradeDirection,
    prefillPrice: Double,
    prefillQuantity: Double,
    prefillStopLoss: Double = 0.0,
    prefillTakeProfit: Double = 0.0,
    prefillRiskPercent: Double = 0.0,
    prefillPlannedRR: Double = 0.0,
    defaultRiskPercent: Double = 1.0,
    realTradeLocked: Boolean,
    coolingOffRemainingMs: Long,
    onSelectProvider: (ExchangeProvider) -> Unit,
    onSaveCredentials: (ExchangeProvider, String, String) -> Unit,
    onClearCredentials: (ExchangeProvider) -> Unit,
    onRefreshAccount: () -> Unit,
    onFetchLivePrice: (symbol: String, isNobitexToman: Boolean, onPrice: (Double) -> Unit) -> Unit = { _, _, _ -> },
    onPlaceOrder: (ExchangeOrderRequest) -> Unit,
    onCancelOrder: (ExchangeOpenOrder) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val semantic = LocalShieldColors.current
    val isConnected = activeProvider in connectedProviders
    val isLiveMode = !activeProvider.isTestnet
    val guardBlocked = isLiveMode && (realTradeLocked || coolingOffRemainingMs > 0L)

    var apiKeyInput by remember(activeProvider) { mutableStateOf("") }
    var apiSecretInput by remember(activeProvider) { mutableStateOf("") }

    var symbolText by remember(prefillSymbol) { mutableStateOf(prefillSymbol.ifBlank { "BTC/USDT" }) }
    var quoteCurrency by remember(activeProvider) {
        mutableStateOf(if (activeProvider == ExchangeProvider.NOBITEX_LIVE) "IRT" else "USDT")
    }
    var side by remember(prefillDirection) {
        mutableStateOf(if (prefillDirection == TradeDirection.SHORT) ExchangeOrderSide.SELL else ExchangeOrderSide.BUY)
    }
    var orderType by remember { mutableStateOf(ExchangeOrderType.LIMIT) }
    var quantityText by remember(prefillQuantity) {
        mutableStateOf(if (prefillQuantity > 0.0) NumberFormatUtils.formatInputNumber(prefillQuantity) else "")
    }
    var priceText by remember(prefillPrice) {
        mutableStateOf(if (prefillPrice > 0.0) NumberFormatUtils.formatInputNumber(prefillPrice) else "")
    }
    var pendingConfirmOrder by remember { mutableStateOf<ExchangeOrderRequest?>(null) }

    LaunchedEffect(activeProvider, isConnected) {
        if (isConnected) onRefreshAccount()
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "اتصال صرافی و معامله واقعی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = activeProvider.shortBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeProvider.isTestnet) semantic.profit else semantic.caution
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("exchange_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "بازگشت")
                    }
                },
                actions = {
                    if (isConnected) {
                        IconButton(
                            onClick = onRefreshAccount,
                            enabled = !isBusy,
                            modifier = Modifier.testTag("exchange_refresh_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(Icons.Outlined.Refresh, contentDescription = "بروزرسانی موجودی و سفارش‌ها")
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Provider selector
                item(key = "provider_selector") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExchangeProvider.entries.forEach { provider ->
                            val selected = provider == activeProvider
                            val connected = provider in connectedProviders
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectProvider(provider) },
                                label = {
                                    Text(
                                        if (connected) "${provider.labelFa} ✓" else provider.labelFa,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("exchange_chip_${provider.name}")
                            )
                        }
                    }
                }

                // Clear security notice
                item(key = "security_notice") {
                    Surface(
                        color = if (activeProvider.isTestnet) semantic.profitContainer else semantic.cautionContainer,
                        border = BorderStroke(
                            1.dp,
                            if (activeProvider.isTestnet) semantic.profit.copy(alpha = 0.4f)
                            else semantic.caution.copy(alpha = 0.45f)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = RiscoIcons.Security,
                                contentDescription = null,
                                tint = if (activeProvider.isTestnet) semantic.profit else semantic.caution,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (activeProvider.isTestnet) {
                                    "محیط تست‌نت رسمی بایننس: سفارش‌های واقعی API بدون ریسک پول واقعی اجرا می‌شوند. برای شروع، کلید تست‌نت را از testnet.binance.vision بسازید."
                                } else {
                                    "اتصال مستقیم به حساب شخصی شما در ${activeProvider.labelFa}. ریسکو هیچ دسترسی برداشت وجه (Withdraw) ندارد و کلیدها فقط به‌صورت رمزنگاری‌شده (Android Keystore) روی دستگاه شما ذخیره می‌شوند."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Risk guard lock banner for live trading
                if (guardBlocked) {
                    item(key = "guard_lock") {
                        Surface(
                            color = semantic.riskContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (coolingOffRemainingMs > 0L) {
                                    "سپر محافظتی فعال است: در زمان استراحت اجباری (${NumberFormatUtils.formatCountdown(coolingOffRemainingMs)}) امکان ارسال سفارش واقعی قفل است."
                                } else {
                                    "قفل سخت‌گیرانه ضرر روزانه فعال است: ثبت معامله واقعی تا پایان بازه مسدود شده است."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.risk,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // Feedback banners
                if (!errorMessage.isNullOrBlank()) {
                    item(key = "err") {
                        Surface(
                            color = semantic.riskContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.risk,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
                if (!statusMessage.isNullOrBlank()) {
                    item(key = "status") {
                        Surface(
                            color = semantic.profitContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.profit,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // Credentials Card
                item(key = "credentials_card") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isConnected) "کلید API متصل و رمزنگاری‌شده است" else "اتصال کلید API صرافی",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (isConnected) {
                                    TextButton(
                                        onClick = { onClearCredentials(activeProvider) },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("قطع اتصال", color = semantic.risk)
                                    }
                                }
                            }
                            if (!isConnected) {
                                OutlinedTextField(
                                    value = apiKeyInput,
                                    onValueChange = { apiKeyInput = it },
                                    label = {
                                        Text(
                                            if (activeProvider == ExchangeProvider.NOBITEX_LIVE) "توکن API نوبیتکس"
                                            else "کلید API (API Key)"
                                        )
                                    },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("exchange_api_key_input")
                                )
                                if (activeProvider.requiresSecret) {
                                    OutlinedTextField(
                                        value = apiSecretInput,
                                        onValueChange = { apiSecretInput = it },
                                        label = { Text("کلید محرمانه (API Secret)") },
                                        singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("exchange_api_secret_input")
                                    )
                                }
                                Button(
                                    onClick = {
                                        onSaveCredentials(activeProvider, apiKeyInput, apiSecretInput)
                                        apiKeyInput = ""
                                        apiSecretInput = ""
                                    },
                                    enabled = !isBusy && apiKeyInput.isNotBlank() &&
                                        (!activeProvider.requiresSecret || apiSecretInput.isNotBlank()),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("exchange_save_keys_button")
                                ) {
                                    Text("ذخیره امن و بررسی موجودی")
                                }
                            } else {
                                Text(
                                    text = "برای امنیت بیشتر، متن کلید نمایش داده نمی‌شود. با زدن بروزرسانی، موجودی واقعی و سفارش‌های باز مستقیماً از صرافی خوانده می‌شوند.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Real Wallet Balances
                if (isConnected) {
                    item(key = "balances_card") {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "موجودی واقعی حساب صرافی",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (balances.isEmpty()) {
                                    Text(
                                        text = if (isBusy) "در حال دریافت موجودی..." else "موجودی غیرصفری یافت نشد یا هنوز بروزرسانی نشده است.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    balances.take(10).forEach { bal ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(bal.asset, fontWeight = FontWeight.SemiBold)
                                            Column(horizontalAlignment = Alignment.End) {
                                                LtrMonoText(
                                                    text = NumberFormatUtils.formatUnits(bal.free),
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                if (bal.locked > 0.0) {
                                                    Text(
                                                        text = "درگیر در سفارش: ${NumberFormatUtils.formatUnits(bal.locked)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Spot Order Form
                    item(key = "order_form_card") {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (activeProvider.isTestnet) "ثبت سفارش تست‌نت (Spot)" else "ثبت سفارش واقعی (Spot)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = side == ExchangeOrderSide.BUY,
                                        onClick = { side = ExchangeOrderSide.BUY },
                                        label = { Text("خرید (BUY)") },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    )
                                    FilterChip(
                                        selected = side == ExchangeOrderSide.SELL,
                                        onClick = { side = ExchangeOrderSide.SELL },
                                        label = { Text("فروش (SELL)") },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = orderType == ExchangeOrderType.LIMIT,
                                        onClick = { orderType = ExchangeOrderType.LIMIT },
                                        label = { Text("محدود (Limit)") },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    )
                                    FilterChip(
                                        selected = orderType == ExchangeOrderType.MARKET,
                                        onClick = { orderType = ExchangeOrderType.MARKET },
                                        label = { Text("بازار (Market)") },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    )
                                }
                                if (activeProvider == ExchangeProvider.NOBITEX_LIVE) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = quoteCurrency == "IRT",
                                            onClick = { quoteCurrency = "IRT" },
                                            label = { Text("بازار تومانی") },
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        )
                                        FilterChip(
                                            selected = quoteCurrency == "USDT",
                                            onClick = { quoteCurrency = "USDT" },
                                            label = { Text("بازار تتری (USDT)") },
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = symbolText,
                                    onValueChange = { symbolText = it.uppercase() },
                                    label = { Text("نماد (مثلاً BTC/USDT یا ETH/USDT)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = quantityText,
                                        onValueChange = { quantityText = it },
                                        label = { Text("مقدار (واحد)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (orderType == ExchangeOrderType.LIMIT) {
                                        OutlinedTextField(
                                            value = priceText,
                                            onValueChange = { priceText = it },
                                            label = {
                                                Text(
                                                    if (activeProvider == ExchangeProvider.NOBITEX_LIVE && quoteCurrency == "IRT")
                                                        "قیمت (تومان)" else "قیمت ($/USDT)"
                                                )
                                            },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        val isNobitexToman = activeProvider == ExchangeProvider.NOBITEX_LIVE && quoteCurrency == "IRT"
                                        onFetchLivePrice(symbolText, isNobitexToman) { live ->
                                            priceText = NumberFormatUtils.formatInputNumber(live)
                                        }
                                    },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("exchange_fetch_live_price_button")
                                ) {
                                    Icon(
                                        imageVector = RiscoIcons.TrendingUp,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("دریافت قیمت لحظه‌ای بازار")
                                }
                                if (prefillStopLoss > 0.0 || prefillTakeProfit > 0.0) {
                                    val weakRR = prefillPlannedRR in 0.01..1.49
                                    val highRisk = prefillRiskPercent > defaultRiskPercent * 1.5
                                    Surface(
                                        color = if (weakRR || highRisk) semantic.caution.copy(alpha = 0.14f)
                                        else semantic.profitContainer.copy(alpha = 0.35f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (weakRR || highRisk) semantic.caution.copy(alpha = 0.45f)
                                            else semantic.profit.copy(alpha = 0.35f)
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = "سپر سود و ضرر محاسبه‌شده",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "حد ضرر: ${NumberFormatUtils.formatPrice(prefillStopLoss)}  •  حد سود: ${NumberFormatUtils.formatPrice(prefillTakeProfit)}  •  R:R = ${NumberFormatUtils.formatDecimal(prefillPlannedRR, 2)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (weakRR || highRisk) {
                                                Text(
                                                    text = buildString {
                                                        if (weakRR) append("هشدار: نسبت سود به ضرر کمتر از ۱.۵ است. ")
                                                        if (highRisk) append("ریسک معامله بیشتر از سقف پیش‌فرض (${NumberFormatUtils.formatDecimal(defaultRiskPercent, 1)}٪) است.")
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = semantic.risk
                                                )
                                            }
                                        }
                                    }
                                }
                                Button(
                                    onClick = {
                                        val qty = NumberFormatUtils.parseDoubleOrZero(quantityText)
                                        val price = NumberFormatUtils.parseDoubleOrZero(priceText)
                                        pendingConfirmOrder = ExchangeOrderRequest(
                                            symbol = symbolText,
                                            side = side,
                                            type = orderType,
                                            quantity = qty,
                                            limitPrice = if (orderType == ExchangeOrderType.LIMIT) price else null,
                                            quoteCurrency = quoteCurrency
                                        )
                                    },
                                    enabled = !isBusy && !guardBlocked && NumberFormatUtils.parseDoubleOrZero(quantityText) > 0.0 &&
                                        (orderType == ExchangeOrderType.MARKET || NumberFormatUtils.parseDoubleOrZero(priceText) > 0.0),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (side == ExchangeOrderSide.BUY) semantic.profit else semantic.risk
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("exchange_submit_order_button")
                                ) {
                                    Text(
                                        if (activeProvider.isTestnet) "بررسی و ثبت سفارش تست‌نت"
                                        else "بررسی و ارسال سفارش واقعی (${side.labelFa})"
                                    )
                                }
                            }
                        }
                    }

                    // Open Orders List
                    if (openOrders.isNotEmpty()) {
                        item(key = "open_orders_header") {
                            Text(
                                text = "سفارش‌های باز واقعی (${openOrders.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(openOrders, key = { it.orderId }) { ord ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${ord.symbol} • ${ord.side.labelFa} (${ord.type})",
                                            fontWeight = FontWeight.Bold,
                                            color = if (ord.side == ExchangeOrderSide.BUY) semantic.profit else semantic.risk
                                        )
                                        Text(
                                            text = "مقدار: ${NumberFormatUtils.formatUnits(ord.quantity)} | قیمت: ${NumberFormatUtils.formatPrice(ord.price)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onCancelOrder(ord) },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("لغو", color = semantic.risk)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingConfirmOrder?.let { ord ->
        AlertDialog(
            onDismissRequest = { pendingConfirmOrder = null },
            title = {
                Text(
                    if (activeProvider.isTestnet) "تأیید سفارش تست‌نت" else "تأیید نهایی سفارش واقعی",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("صرافی: ${activeProvider.labelFa}")
                    Text("نماد: ${ord.symbol} (${if (activeProvider == ExchangeProvider.NOBITEX_LIVE) quoteCurrency else "USDT"})")
                    Text("سمت: ${ord.side.labelFa} | نوع: ${ord.type.labelFa}")
                    Text("مقدار: ${NumberFormatUtils.formatUnits(ord.quantity)}")
                    ord.limitPrice?.let {
                        Text("قیمت سفارش: ${NumberFormatUtils.formatPrice(it)}")
                    }
                    if (prefillStopLoss > 0.0 || prefillTakeProfit > 0.0) {
                        Text(
                            text = "حد ضرر برنامه‌ریزی‌شده: ${NumberFormatUtils.formatPrice(prefillStopLoss)} | حد سود: ${NumberFormatUtils.formatPrice(prefillTakeProfit)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    HorizontalDivider()
                    Text(
                        text = if (activeProvider.isTestnet) {
                            "این سفارش روی محیط تست‌نت ارسال می‌شود و پس از اجرا خودکار در ژورنال ریسکو ثبت می‌گردد."
                        } else {
                            "هشدار: این سفارش مستقیماً روی حساب واقعی شما اجرا و در ژورنال ریسکو ثبت می‌شود. بلافاصله پس از ورود، سفارش حد ضرر/سود را در صرافی فعال کنید."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (activeProvider.isTestnet) semantic.profit else semantic.risk
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingConfirmOrder = null
                        onPlaceOrder(ord)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (ord.side == ExchangeOrderSide.BUY) semantic.profit else semantic.risk
                    )
                ) {
                    Text(if (activeProvider.isTestnet) "ارسال به تست‌نت" else "تأیید و ارسال واقعی")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmOrder = null }) {
                    Text("انصراف")
                }
            }
        )
    }
}
