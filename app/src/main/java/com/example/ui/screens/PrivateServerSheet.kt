package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CurrencyUnit
import com.example.data.PrivateServerMarket
import com.example.data.PrivateServerOrder
import com.example.data.PrivateServerOrderStatus
import com.example.data.PrivateServerSide
import com.example.data.RiscoWalletBalance
import com.example.data.StoreConfig
import com.example.domain.NumberFormatUtils
import com.example.domain.RiskSeverity
import com.example.ui.components.CryptoCoinIcon
import com.example.ui.components.LtrMonoText
import com.example.ui.components.RiskStatusPill
import com.example.ui.theme.LocalShieldColors
import com.example.ui.theme.RiscoIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateServerSheet(
    walletBalance: RiscoWalletBalance,
    markets: List<PrivateServerMarket>,
    myOrders: List<PrivateServerOrder>,
    ownerOrders: List<PrivateServerOrder>,
    isOwnerAccount: Boolean,
    isBusy: Boolean,
    onOpenOrder: (
        market: PrivateServerMarket,
        side: PrivateServerSide,
        quantity: Double,
        stopLoss: Double,
        takeProfit: Double,
        onSuccess: (String) -> Unit
    ) -> Unit,
    onCloseOrder: (PrivateServerOrder) -> Unit,
    onSettleOrder: (PrivateServerOrder) -> Unit,
    onCancelOrder: (PrivateServerOrder) -> Unit,
    onUpsertMarket: (symbol: String, nameFa: String, priceUsd: Double) -> Unit,
    onRefreshOwnerOrders: () -> Unit,
    onOpenWallet: () -> Unit = {},
    onNotify: (String) -> Unit,
    onBack: () -> Unit,
    embedded: Boolean = false
) {
    if (!embedded) BackHandler(onBack = onBack)
    val semantic = LocalShieldColors.current
    val clipboard = LocalClipboardManager.current

    val activeMarkets = remember(markets) { markets.filter { it.active }.ifEmpty { markets } }
    var selectedSymbol by remember(activeMarkets) { mutableStateOf(activeMarkets.firstOrNull()?.symbol ?: "BTC") }
    val selectedMarket = activeMarkets.firstOrNull { it.symbol == selectedSymbol } ?: activeMarkets.first()

    var side by remember { mutableStateOf(PrivateServerSide.BUY) }
    var qtyText by remember { mutableStateOf("") }
    var slText by remember { mutableStateOf("") }
    var tpText by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }
    var lastOrderCode by remember { mutableStateOf<String?>(null) }

    // Owner market price editor
    var editSymbol by remember { mutableStateOf("BTC") }
    var editNameFa by remember { mutableStateOf("بیت‌کوین (اختصاصی)") }
    var editPriceText by remember { mutableStateOf("92000") }

    LaunchedEffect(isOwnerAccount) {
        if (isOwnerAccount) onRefreshOwnerOrders()
    }

    Scaffold(
        contentWindowInsets = if (embedded) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (!embedded) {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "معاملات ریسکو",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "شارژ مستقیم با تأیید مدیر • کارمزد شفاف ${StoreConfig.SIMULATOR_COMMISSION_PERCENT}٪",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.profit
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("private_server_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "بازگشت")
                    }
                },
                actions = {
                    if (isOwnerAccount) {
                        IconButton(
                            onClick = onRefreshOwnerOrders,
                            enabled = !isBusy
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "به‌روزرسانی")
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 10.dp,
                bottom = if (embedded) 128.dp else 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Balance summary card
            item(key = "balance_card") {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "موجودی حساب معاملات ریسکو",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LtrMonoText(
                                    text = NumberFormatUtils.formatCurrency(walletBalance.balanceUsd, CurrencyUnit.USD),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            RiskStatusPill(
                                label = "کارمزد ${StoreConfig.SIMULATOR_COMMISSION_PERCENT}٪",
                                severity = RiskSeverity.SAFE
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenWallet,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("risco_trading_open_wallet_button")
                        ) {
                            Text("شارژ حساب / برداشت و ولت رمزارز (BNB و QR)")
                        }
                    }
                }
            }

            // Instrument selector + order form
            item(key = "order_form") {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "انتخاب نماد معاملات ریسکو",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            activeMarkets.forEach { m ->
                                FilterChip(
                                    selected = selectedSymbol == m.symbol,
                                    onClick = {
                                        selectedSymbol = m.symbol
                                        formError = null
                                    },
                                    leadingIcon = {
                                        CryptoCoinIcon(symbol = m.symbol, size = 22.dp)
                                    },
                                    label = {
                                        Text("${m.symbol} (${NumberFormatUtils.formatPrice(m.priceUsd)})")
                                    },
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val buySelected = side == PrivateServerSide.BUY
                            Button(
                                onClick = { side = PrivateServerSide.BUY },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (buySelected) semantic.profit else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (buySelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("private_server_side_buy")
                            ) { Text("خرید", fontWeight = FontWeight.Bold) }

                            val sellSelected = side == PrivateServerSide.SELL
                            Button(
                                onClick = { side = PrivateServerSide.SELL },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (sellSelected) semantic.risk else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (sellSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("private_server_side_sell")
                            ) { Text("فروش", fontWeight = FontWeight.Bold) }
                        }

                        OutlinedTextField(
                            value = qtyText,
                            onValueChange = { qtyText = it; formError = null },
                            label = { Text("مقدار (${selectedMarket.symbol})") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("private_server_qty_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = slText,
                                onValueChange = { slText = it },
                                label = { Text("حد ضرر (اختیاری)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = tpText,
                                onValueChange = { tpText = it },
                                label = { Text("حد سود (اختیاری)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        val previewQty = NumberFormatUtils.parseDoubleOrZero(qtyText)
                        val previewNotional = if (previewQty > 0.0) previewQty * selectedMarket.priceUsd else 0.0
                        val previewCommission = previewNotional * (StoreConfig.SIMULATOR_COMMISSION_PERCENT / 100.0)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("simulator_commission_preview")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "ارزش معامله (حجم)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    LtrMonoText(
                                        text = NumberFormatUtils.formatCurrency(previewNotional, CurrencyUnit.USD),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "کمیسیون شفاف (${StoreConfig.SIMULATOR_COMMISSION_PERCENT}٪)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.gold
                                    )
                                    LtrMonoText(
                                        text = NumberFormatUtils.formatCurrency(previewCommission, CurrencyUnit.USD),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.gold
                                    )
                                }
                                Text(
                                    text = "نیازی به درگاه نیست؛ پس از تأیید شارژ توسط مدیر، حساب شما مستقیماً شارژ و معاملات تسویه می‌شوند.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        formError?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = semantic.risk)
                        }
                        Button(
                            enabled = !isBusy,
                            onClick = {
                                val qty = NumberFormatUtils.parseDoubleOrZero(qtyText)
                                if (qty <= 0.0) {
                                    formError = "لطفاً مقدار معتبر وارد کنید."
                                    return@Button
                                }
                                val sl = NumberFormatUtils.parseDoubleOrZero(slText)
                                val tp = NumberFormatUtils.parseDoubleOrZero(tpText)
                                onOpenOrder(selectedMarket, side, qty, sl, tp) { code ->
                                    lastOrderCode = code
                                    qtyText = ""
                                    slText = ""
                                    tpText = ""
                                    formError = null
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("private_server_submit_order_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text("ثبت معامله در ریسکو")
                        }
                        lastOrderCode?.let { code ->
                            Surface(
                                color = semantic.profitContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("کد معامله: $code", fontWeight = FontWeight.Bold)
                                    TextButton(onClick = {
                                        clipboard.setText(AnnotatedString(code))
                                        onNotify("کد معامله $code کپی شد.")
                                    }) {
                                        Icon(RiscoIcons.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("کپی")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // My orders
            if (myOrders.isNotEmpty()) {
                item(key = "my_orders_header") {
                    Text(
                        text = "معاملات من (${myOrders.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(myOrders.take(20), key = { "my_${it.orderId}" }) { order ->
                    val livePrice = markets.firstOrNull { it.symbol.equals(order.symbol, ignoreCase = true) }?.priceUsd ?: order.entryPrice
                    val refPrice = if (order.status == PrivateServerOrderStatus.OPEN) livePrice else order.exitPrice.takeIf { it > 0.0 } ?: livePrice
                    val grossPnl = order.grossPnlUsd(refPrice)
                    val commission = order.commissionUsd(StoreConfig.SIMULATOR_COMMISSION_PERCENT)
                    val displayNetPnl = if (order.status == PrivateServerOrderStatus.OPEN) {
                        order.netPnlUsd(livePrice, StoreConfig.SIMULATOR_COMMISSION_PERCENT)
                    } else order.pnlUsd
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CryptoCoinIcon(symbol = order.symbol, size = 28.dp)
                                    Text(
                                        text = "${order.symbol} • ${order.side.labelFa}",
                                        fontWeight = FontWeight.Bold,
                                        color = if (order.side == PrivateServerSide.BUY) semantic.profit else semantic.risk
                                    )
                                }
                                RiskStatusPill(
                                    label = order.status.labelFa,
                                    severity = when (order.status) {
                                        PrivateServerOrderStatus.SETTLED -> RiskSeverity.SAFE
                                        PrivateServerOrderStatus.CANCELLED -> RiskSeverity.DANGER
                                        else -> RiskSeverity.CAUTION
                                    }
                                )
                            }
                            Text(
                                text = "کد: ${order.orderId}  •  مقدار: ${NumberFormatUtils.formatUnits(order.quantity)}  •  ورود: ${NumberFormatUtils.formatPrice(order.entryPrice)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "ناخالص: ${if (grossPnl >= 0) "+" else ""}${NumberFormatUtils.formatCurrency(grossPnl, CurrencyUnit.USD)}  •  کمیسیون (${StoreConfig.SIMULATOR_COMMISSION_PERCENT}٪): -${NumberFormatUtils.formatCurrency(commission, CurrencyUnit.USD)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "خالص نهایی: ${if (displayNetPnl >= 0) "+" else ""}${NumberFormatUtils.formatCurrency(displayNetPnl, CurrencyUnit.USD)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (displayNetPnl >= 0) semantic.profit else semantic.risk
                            )
                            if (order.status == PrivateServerOrderStatus.OPEN) {
                                OutlinedButton(
                                    enabled = !isBusy,
                                    onClick = { onCloseOrder(order) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text("بستن معامله و ارسال برای تسویه")
                                }
                            }
                        }
                    }
                }
            }

            // Owner-only private server management panel
            if (isOwnerAccount) {
                item(key = "owner_panel") {
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "مدیریت معاملات ریسکو (ویژه مالک)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val totalSettledCommission = remember(ownerOrders) {
                        ownerOrders
                            .filter { it.status == PrivateServerOrderStatus.SETTLED }
                            .sumOf { it.commissionUsd(StoreConfig.SIMULATOR_COMMISSION_PERCENT) }
                    }
                    val totalPendingCommission = remember(ownerOrders) {
                        ownerOrders
                            .filter { it.status == PrivateServerOrderStatus.PENDING_SETTLEMENT }
                            .sumOf { it.commissionUsd(StoreConfig.SIMULATOR_COMMISSION_PERCENT) }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = semantic.gold.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("owner_commission_summary_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "مجموع کمیسیون ${StoreConfig.SIMULATOR_COMMISSION_PERCENT}٪ (تسویه‌شده)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LtrMonoText(
                                    text = NumberFormatUtils.formatCurrency(totalSettledCommission, CurrencyUnit.USD),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.gold
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "در انتظار تسویه",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LtrMonoText(
                                    text = NumberFormatUtils.formatCurrency(totalPendingCommission, CurrencyUnit.USD),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("تنظیم قیمت دلخواه نماد", fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = editSymbol,
                                    onValueChange = { editSymbol = it.uppercase() },
                                    label = { Text("نماد") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = editPriceText,
                                    onValueChange = { editPriceText = it },
                                    label = { Text("قیمت ($)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1.3f)
                                )
                            }
                            OutlinedTextField(
                                value = editNameFa,
                                onValueChange = { editNameFa = it },
                                label = { Text("نام فارسی نمایشی") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                enabled = !isBusy,
                                onClick = {
                                    val p = NumberFormatUtils.parseDoubleOrZero(editPriceText)
                                    if (p > 0.0 && editSymbol.isNotBlank()) {
                                        onUpsertMarket(editSymbol, editNameFa, p)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("ذخیره قیمت در سرور اختصاصی")
                            }
                        }
                    }
                }

                if (ownerOrders.isNotEmpty()) {
                    item(key = "owner_orders_header") {
                        Text(
                            text = "سفارش‌های کاربران برای تسویه (${ownerOrders.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(ownerOrders.take(25), key = { "owner_${it.orderId}" }) { ord ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CryptoCoinIcon(symbol = ord.symbol, size = 26.dp)
                                        Text("${ord.symbol} • ${ord.side.labelFa}", fontWeight = FontWeight.Bold)
                                    }
                                    RiskStatusPill(
                                        label = ord.status.labelFa,
                                        severity = when (ord.status) {
                                            PrivateServerOrderStatus.SETTLED -> RiskSeverity.SAFE
                                            PrivateServerOrderStatus.CANCELLED -> RiskSeverity.DANGER
                                            else -> RiskSeverity.CAUTION
                                        }
                                    )
                                }
                                Text(
                                    text = "${ord.orderId} • ${ord.email.ifBlank { ord.uid.take(10) }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val ordCommission = ord.commissionUsd(StoreConfig.SIMULATOR_COMMISSION_PERCENT)
                                Text(
                                    text = "ورود: ${NumberFormatUtils.formatPrice(ord.entryPrice)} | خروج: ${NumberFormatUtils.formatPrice(ord.exitPrice)} | کمیسیون (${StoreConfig.SIMULATOR_COMMISSION_PERCENT}٪): ${NumberFormatUtils.formatCurrency(ordCommission, CurrencyUnit.USD)} | خالص: ${NumberFormatUtils.formatCurrency(ord.pnlUsd, CurrencyUnit.USD)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                if (ord.status == PrivateServerOrderStatus.PENDING_SETTLEMENT) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            enabled = !isBusy,
                                            onClick = { onSettleOrder(ord) },
                                            colors = ButtonDefaults.buttonColors(containerColor = semantic.profit),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                        ) { Text("تسویه روی کیف پول") }
                                        OutlinedButton(
                                            enabled = !isBusy,
                                            onClick = { onCancelOrder(ord) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                        ) { Text("لغو") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
