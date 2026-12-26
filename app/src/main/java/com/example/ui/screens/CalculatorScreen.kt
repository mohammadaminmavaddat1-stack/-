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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import com.example.ui.theme.RiscoIcons
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CapitalProfile
import com.example.data.CurrencyUnit
import com.example.data.LivePriceQuote
import com.example.data.TradeDirection
import com.example.domain.DrawdownLimitStatus
import com.example.domain.FeeImpactResult
import com.example.domain.GlobalMarketTechnicalSnapshot
import com.example.domain.NumberFormatUtils
import com.example.domain.PartialTakeProfitPlan
import com.example.domain.PositionCalculationResult
import com.example.domain.RiskSeverity
import com.example.domain.RiskWarning
import com.example.ui.CalculatorInputs
import com.example.ui.components.LtrMonoText
import com.example.ui.components.RiskRewardBar
import com.example.ui.components.RiskStatusPill
import com.example.ui.components.RiskWarningCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalShieldColors

@Composable
fun CalculatorScreen(
    profile: CapitalProfile,
    inputs: CalculatorInputs,
    result: PositionCalculationResult,
    feeImpact: FeeImpactResult,
    partialTpPlan: PartialTakeProfitPlan?,
    drawdownStatus: DrawdownLimitStatus,
    ruleViolations: List<RiskWarning> = emptyList(),
    coolingOffRemainingMs: Long,
    livePrices: List<LivePriceQuote>,
    livePricesLoading: Boolean,
    livePricesError: String?,
    livePricesUpdatedAtMs: Long?,
    marketTechnicals: GlobalMarketTechnicalSnapshot? = null,
    marketTechnicalsLoading: Boolean = false,
    marketTechnicalsError: String? = null,
    onFetchLivePrices: () -> Unit,
    onFetchLivePricesIfStale: () -> Unit,
    onFetchMarketTechnicals: () -> Unit = {},
    onOpenMarkets: () -> Unit = {},
    onApplyLivePrice: (LivePriceQuote) -> Unit,
    onUpdateInputs: ((CalculatorInputs) -> CalculatorInputs) -> Unit,
    onOpenGuardAndSave: () -> Unit,
    onOpenEditBuckets: () -> Unit,
    onOpenExchange: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        onFetchLivePricesIfStale()
    }
    val currency = CurrencyUnit.fromCode(profile.currencyCode)
    val semantic = LocalShieldColors.current
    val riskPresets = listOf(0.5, 1.0, 1.5, 2.0, 3.0)
    val leverageOptions = listOf(1, 2, 3, 5, 10)
    val sliderColor = when {
        inputs.riskPercent >= 5.0 -> semantic.risk
        inputs.riskPercent > 2.0 -> semantic.caution
        else -> MaterialTheme.colorScheme.primary
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionHeader(
                    title = "محاسبه‌گر حجم معامله و حد ضرر",
                    subtitle = "دقیقاً محاسبه کنید چه مقدار وارد شوید تا حتی در بدترین حالت فقط درصد مجاز از بین برود"
                )
            }

            if (coolingOffRemainingMs > 0L) {
                item {
                    Surface(
                        color = semantic.cautionContainer,
                        border = BorderStroke(1.dp, semantic.caution.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = semantic.caution
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "قرنطینه ۲۴ ساعته تصمیم فعال است",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = semantic.caution,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "پیشنهاد می‌شود تا پایان زمان از ورود با پول واقعی خودداری کنید.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            LtrMonoText(
                                text = NumberFormatUtils.formatCountdown(coolingOffRemainingMs),
                                color = semantic.caution,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (drawdownStatus.dailyBreached || drawdownStatus.weeklyBreached) {
                item {
                    RiskWarningCard(
                        warning = RiskWarning(
                            title = when {
                                profile.strictModeEnabled && drawdownStatus.dailyBreached ->
                                    "قفل سخت‌گیرانه فعال: معامله واقعی امروز مسدود است"
                                drawdownStatus.dailyBreached ->
                                    "سقف ضرر روزانه پر شده است"
                                else ->
                                    "سقف ضرر هفتگی پر شده است"
                            },
                            detail = if (profile.strictModeEnabled && drawdownStatus.dailyBreached)
                                "طبق قانون حالت سخت‌گیرانه، امروز فقط مجاز به ثبت معامله در حالت «تمرینی» هستید تا از ضرر احساسی جلوگیری شود."
                            else
                                "برای جلوگیری از معاملات احساسی و آسیب بیشتر به سرمایه، پیشنهاد می‌شود تا بازنشانی دوره وارد معامله جدید نشوید.",
                            severity = RiskSeverity.DANGER
                        )
                    )
                }
            }

            // Live Price Quick-Fill Strip (CoinGecko public API)
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "قیمت لحظه‌ای واقعی بازارهای جهانی",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (livePricesUpdatedAtMs != null) {
                                        "آخرین دریافت: ${NumberFormatUtils.formatTime(livePricesUpdatedAtMs)} (${livePrices.size} بازار)"
                                    } else {
                                        "اتصال مستقیم به Binance / CoinGecko (رمزارز، تتر و انس طلا)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = onOpenMarkets,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("calculator_open_markets_button")
                            ) {
                                Text("همه بازارها")
                            }
                            TextButton(
                                onClick = onFetchLivePrices,
                                enabled = !livePricesLoading,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("fetch_live_prices_button")
                            ) {
                                if (livePricesLoading) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (livePrices.isEmpty()) "دریافت قیمت" else "به‌روزرسانی")
                            }
                        }
                        if (livePricesError != null) {
                            Text(
                                text = livePricesError,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.risk
                            )
                        }
                        if (livePrices.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                livePrices.forEach { quote ->
                                    val up = (quote.change24hPercent ?: 0.0) >= 0.0
                                    FilterChip(
                                        selected = inputs.symbol.equals(quote.symbol, ignoreCase = true),
                                        onClick = { onApplyLivePrice(quote) },
                                        label = {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(quote.symbol.substringBefore("/"), fontWeight = FontWeight.Bold)
                                                LtrMonoText(
                                                    text = "$${NumberFormatUtils.formatPrice(quote.priceUsd)}",
                                                    fontSize = 11.sp,
                                                    color = if (up) semantic.profit else semantic.risk
                                                )
                                            }
                                        },
                                        modifier = Modifier.height(48.dp)
                                    )
                                }
                            }
                        }
                        if (marketTechnicalsLoading || marketTechnicals != null || marketTechnicalsError != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                            when {
                                marketTechnicalsLoading -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = "در حال دریافت کندل و اندیکاتورهای جهانی...",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                marketTechnicals != null -> {
                                    val snap = marketTechnicals
                                    val trendColor = when {
                                        "صعودی" in snap.trendLabelFa || "صعود" in snap.trendLabelFa -> semantic.profit
                                        "نزولی" in snap.trendLabelFa || "نزول" in snap.trendLabelFa -> semantic.risk
                                        else -> semantic.caution
                                    }
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "نبض تکنیکال ${snap.symbol} (${snap.timeframeLabel} • ${snap.sourceName})",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = snap.trendLabelFa,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = trendColor
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            snap.rsi14?.let { rsi ->
                                                LtrMonoText(
                                                    text = "RSI14: ${NumberFormatUtils.formatDecimal(rsi, 1)}",
                                                    fontSize = 11.sp,
                                                    color = when {
                                                        rsi >= 70.0 -> semantic.risk
                                                        rsi <= 30.0 -> semantic.profit
                                                        else -> MaterialTheme.colorScheme.onSurface
                                                    }
                                                )
                                            }
                                            snap.atrPercent?.let { atrPct ->
                                                LtrMonoText(
                                                    text = "ATR: ${NumberFormatUtils.formatDecimal(atrPct, 2)}%",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            snap.ema20?.let { ema ->
                                                LtrMonoText(
                                                    text = "EMA20: ${NumberFormatUtils.formatPrice(ema)}",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "حمایت: ${NumberFormatUtils.formatPrice(snap.supportLevel)}  |  مقاومت: ${NumberFormatUtils.formatPrice(snap.resistanceLevel)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            TextButton(
                                                onClick = onFetchMarketTechnicals,
                                                enabled = !marketTechnicalsLoading,
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("refresh_market_technicals_button")
                                            ) {
                                                Text("بروزرسانی تحلیل", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                                marketTechnicalsError != null -> {
                                    Text(
                                        text = marketTechnicalsError,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Direction & Capital Source Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Direction toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TradeDirection.entries.forEach { dir ->
                                val selected = inputs.direction == dir
                                val activeColor = if (dir == TradeDirection.LONG) semantic.profit else semantic.risk
                                FilterChip(
                                    selected = selected,
                                    onClick = { onUpdateInputs { it.copy(direction = dir) } },
                                    label = {
                                        Text(
                                            text = dir.labelFa,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (dir == TradeDirection.LONG)
                                                RiscoIcons.TrendingUp else RiscoIcons.TrendingDown,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = activeColor.copy(alpha = 0.16f),
                                        selectedLabelColor = activeColor,
                                        selectedLeadingIconColor = activeColor
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("direction_${dir.name.lowercase()}")
                                )
                            }
                        }

                        // Symbol & Capital Source
                        OutlinedTextField(
                            value = inputs.symbol,
                            onValueChange = { v -> onUpdateInputs { it.copy(symbol = v) } },
                            label = { Text("نماد / دارایی (مثلاً BTC/USDT یا طلا)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calc_symbol_input")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "سبد مقصد:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            profile.portfolioList.forEach { portfolio ->
                                FilterChip(
                                    selected = inputs.portfolioName == portfolio,
                                    onClick = { onUpdateInputs { it.copy(portfolioName = portfolio) } },
                                    label = { Text(portfolio) },
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = inputs.useProfileCapital,
                                onClick = { onUpdateInputs { it.copy(useProfileCapital = true) } },
                                label = { Text("سرمایه قابل ریسک سبد") },
                                modifier = Modifier.height(48.dp)
                            )
                            FilterChip(
                                selected = !inputs.useProfileCapital,
                                onClick = { onUpdateInputs { it.copy(useProfileCapital = false) } },
                                label = { Text("مبلغ دلخواه") },
                                modifier = Modifier.height(48.dp)
                            )
                        }

                        if (inputs.useProfileCapital) {
                            Surface(
                                onClick = onOpenEditBuckets,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "سرمایه مجاز متصل از داشبورد:",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    LtrMonoText(
                                        text = if (profile.riskCapital > 0)
                                            NumberFormatUtils.formatCurrency(profile.riskCapital, currency)
                                        else "تنظیم نشده",
                                        color = if (profile.riskCapital > 0)
                                            MaterialTheme.colorScheme.primary else semantic.caution,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = inputs.customCapitalText,
                                onValueChange = { v -> onUpdateInputs { it.copy(customCapitalText = v) } },
                                label = { Text("مبلغ سرمایه قابل ریسک (${currency.labelFa})") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("calc_custom_capital_input")
                            )
                        }

                        // Risk Percent Slider + Presets
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "حداکثر ریسک در این معامله",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                LtrMonoText(
                                    text = "${NumberFormatUtils.formatDecimal(inputs.riskPercent, 2)}%",
                                    color = sliderColor,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = inputs.riskPercent.toFloat().coerceIn(0.25f, 10f),
                                onValueChange = { value ->
                                    val snapped = kotlin.math.round(value * 4f) / 4.0
                                    onUpdateInputs { it.copy(riskPercent = snapped) }
                                },
                                valueRange = 0.25f..10f,
                                colors = SliderDefaults.colors(
                                    thumbColor = sliderColor,
                                    activeTrackColor = sliderColor
                                ),
                                modifier = Modifier.testTag("calc_risk_slider")
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                riskPresets.forEach { preset ->
                                    FilterChip(
                                        selected = kotlin.math.abs(inputs.riskPercent - preset) < 0.01,
                                        onClick = { onUpdateInputs { it.copy(riskPercent = preset) } },
                                        label = { Text("${NumberFormatUtils.formatDecimal(preset)}%") },
                                        modifier = Modifier.height(48.dp)
                                    )
                                }
                            }
                        }

                        // Price Inputs
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = inputs.entryPriceText,
                                onValueChange = { v -> onUpdateInputs { it.copy(entryPriceText = v) } },
                                label = { Text("قیمت ورود") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("calc_entry_input")
                            )
                            OutlinedTextField(
                                value = inputs.stopLossText,
                                onValueChange = { v -> onUpdateInputs { it.copy(stopLossText = v) } },
                                label = { Text("حد ضرر (SL)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("calc_stop_input")
                            )
                        }

                        OutlinedTextField(
                            value = inputs.takeProfitText,
                            onValueChange = { v -> onUpdateInputs { it.copy(takeProfitText = v) } },
                            label = { Text("حد سود هدف (TP — اختیاری ولی مهم)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calc_tp_input")
                        )

                        // Leverage selector
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "اهرم معامله (Leverage)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                leverageOptions.forEach { lev ->
                                    val selected = inputs.leverage == lev
                                    val color = when {
                                        lev >= 5 -> semantic.risk
                                        lev >= 2 -> semantic.caution
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onUpdateInputs { it.copy(leverage = lev) } },
                                        label = {
                                            Text(
                                                text = if (lev == 1) "1x (بدون اهرم)" else "${lev}x"
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = color.copy(alpha = 0.16f),
                                            selectedLabelColor = color
                                        ),
                                        modifier = Modifier.height(48.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Output Card
            item {
                if (!result.isValid) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = result.validationError ?: "برای مشاهده حجم دقیق، قیمت ورود و حد ضرر را وارد کنید.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                } else {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.5.dp,
                            when (result.verdictSeverity) {
                                RiskSeverity.SAFE -> semantic.profit.copy(alpha = 0.5f)
                                RiskSeverity.CAUTION -> semantic.caution.copy(alpha = 0.5f)
                                RiskSeverity.DANGER -> semantic.risk.copy(alpha = 0.6f)
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "نتیجه دقیق مدیریت سرمایه",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                RiskStatusPill(
                                    label = result.verdictLabel,
                                    severity = result.verdictSeverity
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            ResultMetricRow(
                                label = "حجم مجاز معامله (Notional)",
                                value = NumberFormatUtils.formatCurrency(result.positionValue, currency),
                                valueColor = MaterialTheme.colorScheme.onSurface,
                                bold = true
                            )
                            ResultMetricRow(
                                label = "تعداد واحد قابل خرید/فروش",
                                value = NumberFormatUtils.formatUnits(result.units),
                                valueColor = MaterialTheme.colorScheme.primary
                            )
                            ResultMetricRow(
                                label = "مارجین / سرمایه درگیر",
                                value = NumberFormatUtils.formatCurrency(result.requiredMargin, currency),
                                valueColor = if (result.marginExceedsCapital) semantic.caution else MaterialTheme.colorScheme.onSurface
                            )
                            ResultMetricRow(
                                label = "حداکثر ضرر قطعی (در حد ضرر)",
                                value = "-${NumberFormatUtils.formatCurrency(result.maxRiskAmount, currency)}",
                                valueColor = semantic.risk,
                                bold = true
                            )
                            if (result.targetProfitAmount > 0.0) {
                                ResultMetricRow(
                                    label = "سود احتمالی (در حد سود)",
                                    value = "+${NumberFormatUtils.formatCurrency(result.targetProfitAmount, currency)}",
                                    valueColor = semantic.profit,
                                    bold = true
                                )
                            }
                            ResultMetricRow(
                                label = "فاصله تا حد ضرر",
                                value = "${NumberFormatUtils.formatDecimal(result.stopDistancePercent)}%",
                                valueColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (result.approxLiquidationPrice != null) {
                                ResultMetricRow(
                                    label = "قیمت تقریبی لیکویید شدن",
                                    value = NumberFormatUtils.formatPrice(result.approxLiquidationPrice),
                                    valueColor = semantic.risk
                                )
                            }

                            if (result.riskRewardRatio > 0.0) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "نسبت سود به ریسک (Risk : Reward)",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    LtrMonoText(
                                        text = "1 : ${NumberFormatUtils.formatDecimal(result.riskRewardRatio)}",
                                        color = if (result.riskRewardRatio >= profile.minRiskReward)
                                            semantic.profit else semantic.caution,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                RiskRewardBar(riskRatio = result.riskRewardRatio)
                            }
                        }
                    }
                }
            }

            // Personal Trading Rules warnings
            items(ruleViolations) { warning ->
                RiskWarningCard(warning = warning)
            }

            // Dynamic warnings
            items(result.warnings) { warning ->
                RiskWarningCard(warning = warning)
            }

            // Fee & Slippage Impact Card
            if (result.isValid) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionHeader(
                                title = "محاسبه دقیق سود خالص و هزینه‌های واقعی",
                                subtitle = "کارمزد ورود/خروج روی ارزش واقعی، اسلیپیج دوطرفه و فاندینگ فیوچرز"
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = NumberFormatUtils.formatInputNumber(inputs.feeRatePercentPerSide),
                                    onValueChange = { v ->
                                        onUpdateInputs {
                                            it.copy(feeRatePercentPerSide = NumberFormatUtils.parseDoubleOrZero(v).coerceIn(0.0, 2.0))
                                        }
                                    },
                                    label = { Text("کارمزد هر طرف (%)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = NumberFormatUtils.formatInputNumber(inputs.slippagePercent),
                                    onValueChange = { v ->
                                        onUpdateInputs {
                                            it.copy(slippagePercent = NumberFormatUtils.parseDoubleOrZero(v).coerceIn(0.0, 2.0))
                                        }
                                    },
                                    label = { Text("اسلیپیج هر طرف (%)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (inputs.leverage > 1) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = NumberFormatUtils.formatInputNumber(inputs.fundingRatePercentPer8h),
                                        onValueChange = { v ->
                                            onUpdateInputs {
                                                it.copy(
                                                    fundingRatePercentPer8h = NumberFormatUtils.parseDoubleOrZero(v).coerceIn(-2.0, 2.0)
                                                )
                                            }
                                        },
                                        label = { Text("فاندینگ هر ۸ ساعت (%)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = if (inputs.holdIntervals8h == 0) "" else inputs.holdIntervals8h.toString(),
                                        onValueChange = { v ->
                                            onUpdateInputs {
                                                it.copy(holdIntervals8h = v.filter(Char::isDigit).toIntOrNull()?.coerceIn(0, 365) ?: 0)
                                            }
                                        },
                                        label = { Text("تعداد دوره ۸س") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            if (result.targetProfitAmount > 0.0) {
                                ResultMetricRow(
                                    label = "سود ناخالص روی هدف",
                                    value = NumberFormatUtils.formatSignedCurrency(feeImpact.grossProfitAmount, currency),
                                    valueColor = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            ResultMetricRow(
                                label = "کارمزد صرافی رفت‌وبرگشت",
                                value = "-${NumberFormatUtils.formatCurrency(feeImpact.exchangeFeesAmount, currency)}",
                                valueColor = semantic.caution
                            )
                            ResultMetricRow(
                                label = "هزینه اسلیپیج دوطرفه",
                                value = "-${NumberFormatUtils.formatCurrency(feeImpact.slippageCostAmount, currency)}",
                                valueColor = semantic.caution
                            )
                            if (feeImpact.fundingCostAmount != 0.0) {
                                val fundingIsCost = feeImpact.fundingCostAmount > 0.0
                                ResultMetricRow(
                                    label = if (fundingIsCost) "هزینه فاندینگ فیوچرز" else "دریافتی فاندینگ فیوچرز",
                                    value = NumberFormatUtils.formatSignedCurrency(-feeImpact.fundingCostAmount, currency),
                                    valueColor = if (fundingIsCost) semantic.caution else semantic.profit
                                )
                            }
                            ResultMetricRow(
                                label = "مجموع هزینه‌های واقعی",
                                value = NumberFormatUtils.formatSignedCurrency(-feeImpact.totalFeesAmount, currency),
                                valueColor = semantic.caution,
                                bold = true
                            )
                            ResultMetricRow(
                                label = "قیمت سر‌به‌سر دقیق (Break-Even)",
                                value = NumberFormatUtils.formatPrice(feeImpact.trueBreakEvenPrice),
                                valueColor = MaterialTheme.colorScheme.primary,
                                bold = true
                            )
                            if (feeImpact.effectiveStopLossAmount > 0.0) {
                                ResultMetricRow(
                                    label = "ضرر واقعی در استاپ (با هزینه‌ها)",
                                    value = "-${NumberFormatUtils.formatCurrency(feeImpact.effectiveStopLossAmount, currency)}",
                                    valueColor = semantic.risk
                                )
                            }
                            if (result.targetProfitAmount > 0.0) {
                                ResultMetricRow(
                                    label = "سود خالص واقعی پس از همه هزینه‌ها",
                                    value = NumberFormatUtils.formatSignedCurrency(feeImpact.netProfitAmount, currency),
                                    valueColor = if (feeImpact.netProfitAmount >= 0) semantic.profit else semantic.risk,
                                    bold = true
                                )
                                ResultMetricRow(
                                    label = "نسبت R:R خالص واقعی",
                                    value = "1 : ${NumberFormatUtils.formatDecimal(feeImpact.netRiskRewardRatio)}",
                                    valueColor = if (feeImpact.netRiskRewardRatio >= profile.minRiskReward) semantic.profit else semantic.caution
                                )
                            }
                        }
                    }
                }
            }

            // Partial Take-Profit Planner (TP1/TP2/TP3)
            if (result.isValid) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionHeader(
                                title = "خروج پله‌ای و ریسک‌فری (Partial TP)",
                                subtitle = "توزیع استاندارد: ۵۰٪ پله اول، ۳۰٪ دوم، ۲۰٪ سوم"
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = inputs.tp1Text,
                                    onValueChange = { v -> onUpdateInputs { it.copy(tp1Text = v) } },
                                    label = { Text("TP1 (50%)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = inputs.tp2Text,
                                    onValueChange = { v -> onUpdateInputs { it.copy(tp2Text = v) } },
                                    label = { Text("TP2 (30%)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = inputs.tp3Text,
                                    onValueChange = { v -> onUpdateInputs { it.copy(tp3Text = v) } },
                                    label = { Text("TP3 (20%)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (partialTpPlan != null) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                partialTpPlan.levels.forEach { lvl ->
                                    ResultMetricRow(
                                        label = "${lvl.label} (${NumberFormatUtils.formatDecimal(lvl.allocationPercent, 0)}% • ${NumberFormatUtils.formatUnits(lvl.unitsToClose)})",
                                        value = "${NumberFormatUtils.formatSignedCurrency(lvl.expectedProfit, currency)} (${NumberFormatUtils.formatDecimal(lvl.rMultiple, 1)}R)",
                                        valueColor = if (lvl.expectedProfit >= 0) semantic.profit else semantic.risk
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                ResultMetricRow(
                                    label = "سود ترکیبی پله‌ها (R:R ترکیبی)",
                                    value = "${NumberFormatUtils.formatSignedCurrency(partialTpPlan.totalExpectedProfit, currency)} (${NumberFormatUtils.formatDecimal(partialTpPlan.blendedRR, 2)}R)",
                                    valueColor = semantic.profit,
                                    bold = true
                                )
                                Text(
                                    text = "نکته ریسک‌فری: بعد از رسیدن به TP1 می‌توانید حد ضرر باقی‌مانده را به نقطه سر‌به‌سر واقعی با احتساب هزینه‌ها (${NumberFormatUtils.formatPrice(partialTpPlan.breakEvenAfterTp1Price)}) منتقل کنید.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // Guard & Save Button
            if (result.isValid) {
                item {
                    Button(
                        onClick = onOpenGuardAndSave,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("calc_guard_save_button")
                    ) {
                        Icon(
                            imageVector = RiscoIcons.HealthAndSafetyOutlined,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("بررسی ضد احساسات و ذخیره در ژورنال")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    androidx.compose.material3.OutlinedButton(
                        onClick = onOpenExchange,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("calc_open_exchange_button")
                    ) {
                        Icon(
                            imageVector = RiscoIcons.Security,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ارسال سفارش به صرافی متصل (Nobitex / Binance)")
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }
}

@Composable
private fun ResultMetricRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LtrMonoText(
            text = value,
            color = valueColor,
            fontSize = if (bold) 16.sp else 14.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}
