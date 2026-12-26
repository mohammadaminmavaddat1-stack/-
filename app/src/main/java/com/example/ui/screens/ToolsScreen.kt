package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.example.data.CapitalProfile
import com.example.data.CurrencyUnit
import com.example.data.LiveFxQuote
import com.example.data.LivePriceQuote
import com.example.data.LivePriceService
import com.example.data.LiveUsdtTomanQuote
import com.example.domain.DcaStepInput
import com.example.domain.IranMarketHelper
import com.example.domain.NumberFormatUtils
import com.example.domain.ProToolsEngine
import com.example.ui.components.LtrMonoText
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalShieldColors

@Composable
fun ToolsScreen(
    profile: CapitalProfile,
    liveFxQuote: LiveFxQuote?,
    liveFxLoading: Boolean,
    liveFxError: String?,
    onFetchLiveFx: () -> Unit,
    livePrices: List<LivePriceQuote> = emptyList(),
    livePricesLoading: Boolean = false,
    onFetchLivePrices: () -> Unit = {},
    liveUsdtTomanQuote: LiveUsdtTomanQuote? = null,
    liveUsdtTomanLoading: Boolean = false,
    liveUsdtTomanError: String? = null,
    onFetchLiveUsdtToman: () -> Unit = {},
    onOpenMarkets: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currency = CurrencyUnit.fromCode(profile.currencyCode)
    val semantic = LocalShieldColors.current

    // Smart DCA Planner states
    var p1 by remember { mutableStateOf("") }
    var a1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var a2 by remember { mutableStateOf("") }
    var p3 by remember { mutableStateOf("") }
    var a3 by remember { mutableStateOf("") }
    var dcaStop by remember { mutableStateOf("") }

    val dcaResult = remember(p1, a1, p2, a2, p3, a3, dcaStop) {
        ProToolsEngine.calculateDcaPlan(
            steps = listOf(
                DcaStepInput(NumberFormatUtils.parseDoubleOrZero(p1), NumberFormatUtils.parseDoubleOrZero(a1)),
                DcaStepInput(NumberFormatUtils.parseDoubleOrZero(p2), NumberFormatUtils.parseDoubleOrZero(a2)),
                DcaStepInput(NumberFormatUtils.parseDoubleOrZero(p3), NumberFormatUtils.parseDoubleOrZero(a3))
            ),
            finalStopLoss = NumberFormatUtils.parseDoubleOrZero(dcaStop)
        )
    }

    // Currency Converter states: EUR/USD fetched live from Frankfurter (ECB); Toman is user-entered
    var usdAmountText by remember { mutableStateOf("100") }
    var usdToTomanRateText by remember { mutableStateOf(IranMarketHelper.loadSavedUsdtRate(context)) }
    var eurToUsdRateText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (liveFxQuote == null && !liveFxLoading) {
            onFetchLiveFx()
        }
        if (livePrices.isEmpty() && !livePricesLoading) {
            onFetchLivePrices()
        }
        if (liveUsdtTomanQuote == null && !liveUsdtTomanLoading) {
            onFetchLiveUsdtToman()
        }
    }
    LaunchedEffect(liveFxQuote) {
        if (liveFxQuote != null) {
            eurToUsdRateText = NumberFormatUtils.formatInputNumber(liveFxQuote.eurToUsd)
        }
    }
    LaunchedEffect(liveUsdtTomanQuote) {
        if (liveUsdtTomanQuote != null) {
            val formatted = liveUsdtTomanQuote.priceToman.toLong().toString()
            usdToTomanRateText = formatted
            IranMarketHelper.saveUsdtRate(context, formatted)
        }
    }
    val goldQuote = remember(livePrices) { LivePriceService.matchQuote("XAU/USDT", livePrices) }
    val tetherQuote = remember(livePrices) { LivePriceService.matchQuote("USDT/USD", livePrices) }
    val goldEstimate = remember(goldQuote, tetherQuote, usdToTomanRateText) {
        val g = goldQuote?.priceUsd ?: return@remember null
        val t = tetherQuote?.priceUsd ?: 1.0
        IranMarketHelper.calculateGoldEstimate(
            goldOunceUsd = g,
            tetherUsd = t,
            usdtToTomanRate = NumberFormatUtils.parseDoubleOrZero(usdToTomanRateText)
        )
    }

    val usdAmount = NumberFormatUtils.parseDoubleOrZero(usdAmountText)
    val usdToToman = NumberFormatUtils.parseDoubleOrZero(usdToTomanRateText)
    val eurToUsd = NumberFormatUtils.parseDoubleOrZero(eurToUsdRateText)
    val tomanResult = if (usdToToman > 0.0) usdAmount * usdToToman else null
    val eurResult = if (eurToUsd > 0.0) usdAmount / eurToUsd else null

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Smart DCA Planner
            item {
                SectionHeader(
                    title = "برنامه‌ریزی خرید پله‌ای (Smart DCA)",
                    subtitle = "میانگین قیمت ورود، کل مبلغ درگیر و حداکثر ضرر نهایی را قبل از خرید محاسبه کنید"
                )
            }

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
                        DcaStepRow("پله اول", p1, { p1 = it }, a1, { a1 = it }, "dca_p1")
                        DcaStepRow("پله دوم", p2, { p2 = it }, a2, { a2 = it }, "dca_p2")
                        DcaStepRow("پله سوم", p3, { p3 = it }, a3, { a3 = it }, "dca_p3")
                        OutlinedTextField(
                            value = dcaStop,
                            onValueChange = { dcaStop = it },
                            label = { Text("حد ضرر نهایی کل پله‌ها (اختیاری)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        if (!dcaResult.isValid) {
                            Text(
                                text = dcaResult.validationError ?: "اطلاعات پله‌ها را وارد کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            ToolStatLine("میانگین قیمت ورود جدید", NumberFormatUtils.formatPrice(dcaResult.averageEntryPrice), MaterialTheme.colorScheme.primary)
                            ToolStatLine("مجموع سرمایه درگیر", NumberFormatUtils.formatCurrency(dcaResult.totalInvested, currency), MaterialTheme.colorScheme.onSurface)
                            ToolStatLine("مجموع تعداد واحد", NumberFormatUtils.formatUnits(dcaResult.totalUnits), MaterialTheme.colorScheme.onSurface)
                            if (dcaResult.priceDropPercentToFinalStep > 0.0) {
                                ToolStatLine(
                                    "فاصله افت تا پله آخر",
                                    "-${NumberFormatUtils.formatDecimal(dcaResult.priceDropPercentToFinalStep, 1)}%",
                                    semantic.caution
                                )
                            }
                            if (dcaResult.maxLossAtStop > 0.0) {
                                ToolStatLine(
                                    "حداکثر ضرر در حد ضرر",
                                    "-${NumberFormatUtils.formatCurrency(dcaResult.maxLossAtStop, currency)} (${NumberFormatUtils.formatDecimal(dcaResult.lossPercentFromTotal, 1)}%)",
                                    semantic.risk
                                )
                            }
                        }
                    }
                }
            }

            // 2. Live Currency Converter (USD / EUR live from ECB + optional Toman rate)
            item {
                SectionHeader(
                    title = "مبدل واقعی ارز (USD / EUR / تومان)",
                    subtitle = "نرخ یورو زنده از بانک مرکزی اروپا و نرخ تتر/تومان زنده از نوبیتکس/والکس (با امکان ویرایش دستی)"
                )
            }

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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (liveFxQuote != null) {
                                    "نرخ رسمی ECB (${liveFxQuote.date})"
                                } else {
                                    "دریافت نرخ زنده یورو به دلار"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onFetchLiveFx,
                                enabled = !liveFxLoading,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("fetch_live_fx_button")
                            ) {
                                if (liveFxLoading) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (liveFxQuote == null) "دریافت" else "به‌روزرسانی")
                            }
                        }
                        if (liveFxError != null) {
                            Text(
                                text = liveFxError,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.risk
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    liveUsdtTomanQuote != null -> "نرخ تتر زنده از ${liveUsdtTomanQuote.sourceName}"
                                    liveUsdtTomanLoading -> "در حال دریافت نرخ تتر..."
                                    else -> "دریافت نرخ زنده تتر به تومان"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (liveUsdtTomanQuote != null) semantic.profit else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onFetchLiveUsdtToman,
                                enabled = !liveUsdtTomanLoading,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("fetch_live_usdt_toman_button")
                            ) {
                                if (liveUsdtTomanLoading) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (liveUsdtTomanQuote == null) "دریافت تتر" else "به‌روزرسانی تتر")
                            }
                        }
                        if (liveUsdtTomanError != null) {
                            Text(
                                text = liveUsdtTomanError,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.risk
                            )
                        }
                        OutlinedTextField(
                            value = usdAmountText,
                            onValueChange = { usdAmountText = it },
                            label = { Text("مبلغ به دلار ($)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("converter_usd_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = usdToTomanRateText,
                                onValueChange = {
                                    usdToTomanRateText = it
                                    IranMarketHelper.saveUsdtRate(context, it)
                                },
                                label = { Text("نرخ تتر/دلار (تومان)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = eurToUsdRateText,
                                onValueChange = { eurToUsdRateText = it },
                                label = { Text("نرخ یورو به دلار") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ToolStatLine(
                            "معادل یورو",
                            eurResult?.let { NumberFormatUtils.formatCurrency(it, CurrencyUnit.EUR) } ?: "در انتظار نرخ زنده",
                            MaterialTheme.colorScheme.primary
                        )
                        ToolStatLine(
                            "معادل تومان",
                            tomanResult?.let { NumberFormatUtils.formatCurrency(it, CurrencyUnit.TOMAN) } ?: "نرخ تومان را وارد کنید",
                            MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // 2b. Iran Gold & Tether Reference Card (Live CoinGecko PAXG + USDT)
            item {
                SectionHeader(
                    title = "مرجع طلا، سکه و تتر (بازار ایران)",
                    subtitle = "اونس جهانی (PAXG) و تتر زنده از CoinGecko؛ محاسبه ارزش ذاتی واقعی بر اساس نرخ تتر شما"
                )
            }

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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "اونس طلا و تتر جهانی",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(
                                onClick = onFetchLivePrices,
                                enabled = !livePricesLoading,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("fetch_gold_tether_button")
                            ) {
                                if (livePricesLoading) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("به‌روزرسانی")
                            }
                        }
                        ToolStatLine(
                            "اونس جهانی طلا (PAXG)",
                            goldQuote?.let { NumberFormatUtils.formatCurrency(it.priceUsd, CurrencyUnit.USD) } ?: "در انتظار دریافت...",
                            semantic.gold
                        )
                        ToolStatLine(
                            "تتر به دلار (USDT)",
                            tetherQuote?.let { "$${NumberFormatUtils.formatDecimal(it.priceUsd, 4)}" } ?: "در انتظار دریافت...",
                            MaterialTheme.colorScheme.primary
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        if (goldEstimate != null) {
                            ToolStatLine(
                                "۱ گرم طلای ۲۴ عیار (ذاتی)",
                                NumberFormatUtils.formatCurrency(goldEstimate.gram24kToman, CurrencyUnit.TOMAN),
                                MaterialTheme.colorScheme.onSurface
                            )
                            ToolStatLine(
                                "۱ گرم طلای ۱۸ عیار (ذاتی)",
                                NumberFormatUtils.formatCurrency(goldEstimate.gram18kToman, CurrencyUnit.TOMAN),
                                semantic.gold
                            )
                            ToolStatLine(
                                "ارزش ذاتی سکه امامی (بدون حباب)",
                                NumberFormatUtils.formatCurrency(goldEstimate.emamiCoinIntrinsicToman, CurrencyUnit.TOMAN),
                                semantic.profit
                            )
                        } else {
                            Text(
                                text = "برای مشاهده معادل تومانی طلا و سکه، نرخ تتر/دلار را در کادر مبدل بالا وارد کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = onOpenMarkets,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("tools_open_markets_button")
                        ) {
                            Text("مشاهده تابلوی زنده همه بازارها (تتر، بیت‌کوین، طلا و ارز)")
                        }
                    }
                }
            }

            // 3. Risk Management Micro-Lessons
            item {
                SectionHeader(
                    title = "اصول کلیدی حفظ سرمایه",
                    subtitle = "درس‌های کوتاه و عملی که باید قبل از هر معامله در ذهن بمانند"
                )
            }

            items(ProToolsEngine.microLessons, key = { it.id }) { lesson ->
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = lesson.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Text(
                                    text = lesson.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = lesson.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "قاعده کلیدی: ${lesson.keyRule}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }
}

@Composable
private fun DcaStepRow(
    stepLabel: String,
    priceText: String,
    onPriceChange: (String) -> Unit,
    amountText: String,
    onAmountChange: (String) -> Unit,
    tagPrefix: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = priceText,
            onValueChange = onPriceChange,
            label = { Text("قیمت $stepLabel") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .weight(1f)
                .testTag("${tagPrefix}_price")
        )
        OutlinedTextField(
            value = amountText,
            onValueChange = onAmountChange,
            label = { Text("مبلغ $stepLabel") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .weight(1f)
                .testTag("${tagPrefix}_amount")
        )
    }
}

@Composable
private fun ToolStatLine(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LtrMonoText(
            text = value,
            color = color,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
