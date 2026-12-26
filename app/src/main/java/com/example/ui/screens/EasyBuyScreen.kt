package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AccountValidators
import com.example.data.CurrencyUnit
import com.example.data.LiveMarketCategory
import com.example.data.LivePriceQuote
import com.example.data.LiveUsdtTomanQuote
import com.example.data.PrivateServerMarket
import com.example.data.PrivateServerSide
import com.example.data.RiscoWalletBalance
import com.example.data.StoreConfig
import com.example.domain.NumberFormatUtils
import com.example.domain.RiskSeverity
import com.example.ui.components.CryptoCoinIcon
import com.example.ui.components.LtrMonoText
import com.example.ui.components.RiscoMintAccent
import com.example.ui.components.RiscoMintDarkInk
import com.example.ui.components.RiskStatusPill
import com.example.ui.theme.LocalShieldColors
import com.example.ui.theme.RiscoIcons

@Composable
fun EasyBuyScreen(
    livePrices: List<LivePriceQuote>,
    livePricesLoading: Boolean,
    liveUsdtTomanQuote: LiveUsdtTomanQuote?,
    walletBalance: RiscoWalletBalance,
    isBusy: Boolean,
    preselectedSymbol: String? = null,
    onRefreshPrices: () -> Unit,
    onSubmitOrder: (
        market: PrivateServerMarket,
        side: PrivateServerSide,
        quantity: Double,
        onSuccess: (String) -> Unit
    ) -> Unit,
    onOpenWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        if (livePrices.isEmpty()) onRefreshPrices()
    }

    val semantic = LocalShieldColors.current
    val tradableCoins = remember(livePrices) {
        livePrices.filter { it.category != LiveMarketCategory.STABLE }
            .ifEmpty {
                listOf(
                    LivePriceQuote("bitcoin", "BTC/USDT", 92000.0, null, System.currentTimeMillis(), "بیت‌کوین", LiveMarketCategory.CRYPTO),
                    LivePriceQuote("ethereum", "ETH/USDT", 3200.0, null, System.currentTimeMillis(), "اتریوم", LiveMarketCategory.CRYPTO),
                    LivePriceQuote("binancecoin", "BNB/USDT", 620.0, null, System.currentTimeMillis(), "بایننس کوین", LiveMarketCategory.CRYPTO),
                    LivePriceQuote("solana", "SOL/USDT", 180.0, null, System.currentTimeMillis(), "سولانا", LiveMarketCategory.CRYPTO)
                )
            }
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedSymbol by remember(preselectedSymbol) {
        mutableStateOf(preselectedSymbol?.ifBlank { null } ?: tradableCoins.first().symbol)
    }
    var side by remember { mutableStateOf(PrivateServerSide.BUY) }
    var inputInToman by remember { mutableStateOf(false) }
    var amountText by remember { mutableStateOf("") }
    var lastOrderCode by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val selectedQuote = remember(tradableCoins, selectedSymbol) {
        tradableCoins.firstOrNull { it.symbol.equals(selectedSymbol, ignoreCase = true) }
            ?: tradableCoins.first()
    }

    val filteredCoins = remember(tradableCoins, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) tradableCoins.take(12)
        else tradableCoins.filter {
            it.symbol.lowercase().contains(q) || it.nameFa.lowercase().contains(q)
        }
    }

    val usdtToman = liveUsdtTomanQuote?.priceToman ?: 0.0
    val parsedAmount = AccountValidators.normalizeDigits(amountText)
        .replace(",", "")
        .toDoubleOrNull()
        ?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0

    val orderValueUsd = when {
        inputInToman && usdtToman > 0.0 -> parsedAmount / usdtToman
        !inputInToman -> parsedAmount
        else -> 0.0
    }
    val commissionRate = StoreConfig.SIMULATOR_COMMISSION_PERCENT / 100.0
    val commissionUsd = orderValueUsd * commissionRate
    val netOrderUsd = (orderValueUsd - commissionUsd).coerceAtLeast(0.0)
    val coinQuantity = if (selectedQuote.priceUsd > 0.0) netOrderUsd / selectedQuote.priceUsd else 0.0
    val baseTicker = selectedQuote.symbol.substringBefore("/")
    val hasEnoughBalance = if (side == PrivateServerSide.BUY) {
        orderValueUsd <= walletBalance.balanceUsd + 1e-6
    } else true

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "خرید و فروش آسان",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "تبدیل سریع به همه رمزارزها با قیمت لحظه‌ای • کارمزد شفاف ${StoreConfig.SIMULATOR_COMMISSION_PERCENT}٪",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onRefreshPrices,
                        enabled = !livePricesLoading,
                        modifier = Modifier.testTag("easy_buy_refresh_button")
                    ) {
                        if (livePricesLoading) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(Icons.Outlined.Refresh, contentDescription = "به‌روزرسانی قیمت")
                        }
                    }
                }
            }

            // Verified Risco Wallet Balance Pill
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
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
                                text = "موجودی قابل معامله (دلار)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LtrMonoText(
                                text = NumberFormatUtils.formatCurrency(walletBalance.balanceUsd, CurrencyUnit.USD),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenWallet,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("easy_buy_topup_button")
                        ) {
                            Text("شارژ کیف پول")
                        }
                    }
                }
            }

            // Buy / Sell segmented toggle
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val isBuy = side == PrivateServerSide.BUY
                    Button(
                        onClick = {
                            side = PrivateServerSide.BUY
                            errorMsg = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isBuy) RiscoMintAccent else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (isBuy) RiscoMintDarkInk else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("easy_buy_side_buy")
                    ) {
                        Icon(RiscoIcons.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("خرید آسان", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            side = PrivateServerSide.SELL
                            errorMsg = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (!isBuy) semantic.risk else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (!isBuy) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("easy_buy_side_sell")
                    ) {
                        Text("فروش آسان", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Crypto selector with search
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "انتخاب رمزارز",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("جستجو: بیت‌کوین، BNB، اتریوم، طلا...") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("easy_buy_search_input")
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filteredCoins.forEach { quote ->
                                val sym = quote.symbol.substringBefore("/")
                                val selected = selectedQuote.symbol == quote.symbol
                                Surface(
                                    onClick = { selectedSymbol = quote.symbol },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) RiscoMintAccent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) RiscoMintAccent else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("easy_buy_coin_chip_$sym")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        CryptoCoinIcon(symbol = quote.symbol, size = 26.dp)
                                        Column {
                                            Text(
                                                text = sym,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) RiscoMintAccent else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = quote.nameFa.substringBefore(" ("),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CryptoCoinIcon(
                                    symbol = selectedQuote.symbol,
                                    size = 42.dp,
                                    contentDescriptionText = "لوگوی ${selectedQuote.nameFa}"
                                )
                                Column {
                                    Text(
                                        text = "${selectedQuote.nameFa} ($baseTicker)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = selectedQuote.sourceName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                LtrMonoText(
                                    text = "$${NumberFormatUtils.formatPrice(selectedQuote.priceUsd)}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (usdtToman > 0.0) {
                                    Text(
                                        text = NumberFormatUtils.formatCurrency(selectedQuote.priceUsd * usdtToman, CurrencyUnit.TOMAN),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Amount input + currency toggle + summary card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = !inputInToman,
                                onClick = { inputInToman = false; amountText = "" },
                                label = { Text("مبلغ به دلار ($)") },
                                modifier = Modifier.height(48.dp)
                            )
                            FilterChip(
                                selected = inputInToman,
                                enabled = usdtToman > 0.0,
                                onClick = { inputInToman = true; amountText = "" },
                                label = { Text("مبلغ به تومان") },
                                modifier = Modifier.height(48.dp)
                            )
                        }

                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it; errorMsg = null },
                            label = { Text(if (inputInToman) "مبلغ (تومان)" else "مبلغ (دلار)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("easy_buy_amount_input")
                        )

                        // Quick amount presets
                        val presets = if (inputInToman) {
                            listOf("1000000" to "۱ میلیون", "5000000" to "۵ میلیون", "10000000" to "۱۰ میلیون", "25000000" to "۲۵ میلیون")
                        } else {
                            listOf("25" to "$25", "50" to "$50", "100" to "$100", "500" to "$500")
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            presets.forEach { (raw, label) ->
                                OutlinedButton(
                                    onClick = { amountText = raw; errorMsg = null },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(label)
                                }
                            }
                        }

                        if (parsedAmount > 0.0) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    EasySummaryRow("ارزش سفارش (دلار)", "$${NumberFormatUtils.formatDecimal(orderValueUsd, 2)}")
                                    EasySummaryRow("کارمزد شفاف (${StoreConfig.SIMULATOR_COMMISSION_PERCENT}٪)", "$${NumberFormatUtils.formatDecimal(commissionUsd, 4)}")
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    EasySummaryRow(
                                        if (side == PrivateServerSide.BUY) "مقدار دریافتی ($baseTicker)" else "مقدار فروش ($baseTicker)",
                                        "${NumberFormatUtils.formatDecimal(coinQuantity, 6)} $baseTicker"
                                    )
                                }
                            }
                        }

                        if (errorMsg != null) {
                            Text(
                                text = errorMsg!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.risk
                            )
                        }

                        if (lastOrderCode != null) {
                            Surface(
                                color = semantic.profitContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "سفارش ثبت شد • کد پیگیری: $lastOrderCode",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.profit,
                                        fontWeight = FontWeight.Bold
                                    )
                                    RiskStatusPill("در سرور", RiskSeverity.SAFE)
                                }
                            }
                        }

                        if (side == PrivateServerSide.BUY && parsedAmount > 0.0 && !hasEnoughBalance) {
                            Button(
                                onClick = onOpenWallet,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("easy_buy_insufficient_balance_button")
                            ) {
                                Text("موجودی کافی نیست — شارژ کیف پول")
                            }
                        } else {
                            Button(
                                onClick = {
                                    when {
                                        orderValueUsd < 1.0 -> errorMsg = "حداقل مبلغ سفارش ۱ دلار است."
                                        coinQuantity <= 0.0 -> errorMsg = "قیمت لحظه‌ای دریافت نشد؛ دوباره تلاش کنید."
                                        else -> {
                                            errorMsg = null
                                            val market = PrivateServerMarket(
                                                symbol = baseTicker,
                                                nameFa = selectedQuote.nameFa,
                                                priceUsd = selectedQuote.priceUsd,
                                                active = true
                                            )
                                            onSubmitOrder(market, side, coinQuantity) { code ->
                                                lastOrderCode = code
                                                amountText = ""
                                            }
                                        }
                                    }
                                },
                                enabled = !isBusy && parsedAmount > 0.0,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (side == PrivateServerSide.BUY) RiscoMintAccent else semantic.risk,
                                    contentColor = if (side == PrivateServerSide.BUY) RiscoMintDarkInk else MaterialTheme.colorScheme.onError
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("easy_buy_submit_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                } else {
                                    Text(
                                        text = if (side == PrivateServerSide.BUY) "ثبت خرید آسان $baseTicker" else "ثبت فروش آسان $baseTicker",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EasySummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LtrMonoText(value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}
