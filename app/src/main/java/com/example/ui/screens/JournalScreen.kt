package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import com.example.ui.theme.RiscoIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CapitalProfile
import com.example.data.CurrencyUnit
import com.example.data.LivePriceQuote
import com.example.data.LivePriceService
import com.example.data.TradeDirection
import com.example.data.TradeEntry
import com.example.data.TradeMode
import com.example.data.TradeStatus
import com.example.domain.EmotionPerformance
import com.example.domain.JournalStats
import com.example.domain.NumberFormatUtils
import com.example.domain.PortfolioConcentrationReport
import com.example.domain.ProJournalMetrics
import com.example.domain.RiskCalculatorEngine
import com.example.domain.RiskSeverity
import com.example.ui.components.EquityCurveChart
import com.example.ui.components.LtrMonoText
import com.example.ui.components.RiskStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalShieldColors

enum class JournalFilter(val labelFa: String) {
    ALL("همه"),
    OPEN("باز"),
    WIN("سود"),
    LOSS("ضرر"),
    PAPER("تمرینی"),
    REAL("واقعی")
}

enum class JournalSort(val labelFa: String) {
    NEWEST("جدیدترین"),
    HIGHEST_PROFIT("بیشترین سود"),
    HIGHEST_LOSS("بیشترین ضرر"),
    HIGHEST_RISK("بیشترین ریسک")
}

@Composable
fun JournalScreen(
    profile: CapitalProfile,
    trades: List<TradeEntry>,
    stats: JournalStats,
    proMetrics: ProJournalMetrics,
    realEquityCurve: List<Double>,
    emotionPerformance: List<EmotionPerformance>,
    concentrationReport: PortfolioConcentrationReport,
    livePrices: List<LivePriceQuote>,
    livePricesLoading: Boolean,
    livePricesUpdatedAtMs: Long?,
    onFetchLivePrices: () -> Unit,
    onFetchLivePricesIfStale: () -> Unit,
    onSelectPortfolio: (String) -> Unit,
    onAddPortfolio: (String) -> Unit,
    onAddTrade: () -> Unit,
    onEditTrade: (TradeEntry) -> Unit,
    onCloseTrade: (TradeEntry) -> Unit,
    onDeleteTrade: (Long) -> Unit,
    onOpenAiCoach: () -> Unit,
    onRequestWeeklyAiReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        onFetchLivePricesIfStale()
    }
    val currency = CurrencyUnit.fromCode(profile.currencyCode)
    val semantic = LocalShieldColors.current
    var activeFilter by remember { mutableStateOf(JournalFilter.ALL) }
    var activeSort by remember { mutableStateOf(JournalSort.NEWEST) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddPortfolioDialog by remember { mutableStateOf(false) }
    var newPortfolioName by remember { mutableStateOf("") }

    val filteredTrades = remember(trades, activeFilter, activeSort, searchQuery) {
        val statusFiltered = when (activeFilter) {
            JournalFilter.ALL -> trades
            JournalFilter.OPEN -> trades.filter { it.status == TradeStatus.OPEN }
            JournalFilter.WIN -> trades.filter { it.status == TradeStatus.WIN }
            JournalFilter.LOSS -> trades.filter { it.status == TradeStatus.LOSS }
            JournalFilter.PAPER -> trades.filter { it.mode == TradeMode.PAPER }
            JournalFilter.REAL -> trades.filter { it.mode == TradeMode.REAL }
        }
        val query = searchQuery.trim()
        val searched = if (query.isEmpty()) statusFiltered else {
            statusFiltered.filter {
                it.symbol.contains(query, ignoreCase = true) ||
                    it.notes.contains(query, ignoreCase = true) ||
                    it.portfolioName.contains(query, ignoreCase = true)
            }
        }
        when (activeSort) {
            JournalSort.NEWEST -> searched.sortedByDescending { it.createdAtMs }
            JournalSort.HIGHEST_PROFIT -> searched.sortedByDescending { it.actualPnL ?: Double.NEGATIVE_INFINITY }
            JournalSort.HIGHEST_LOSS -> searched.sortedBy { it.actualPnL ?: Double.POSITIVE_INFINITY }
            JournalSort.HIGHEST_RISK -> searched.sortedByDescending { it.riskPercent }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "ژورنال معاملات و عملکرد واقعی",
                        subtitle = if (livePricesUpdatedAtMs != null) {
                            "سود/زیان شناور معاملات باز زنده (${NumberFormatUtils.formatTime(livePricesUpdatedAtMs)})"
                        } else {
                            "ثبت دقیق تصمیم‌ها و احساسات، کلید تشخیص اشتباهات تکرارشونده است"
                        },
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onOpenAiCoach,
                        modifier = Modifier.testTag("journal_ai_coach_button")
                    ) {
                        Icon(
                            imageVector = RiscoIcons.AutoAwesome,
                            contentDescription = stringResource(R.string.cd_open_ai_coach),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onFetchLivePrices,
                        enabled = !livePricesLoading,
                        modifier = Modifier.testTag("journal_refresh_live_prices")
                    ) {
                        if (livePricesLoading) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "به‌روزرسانی قیمت لحظه‌ای"
                            )
                        }
                    }
                }
            }

            // Multi-Portfolio Filter Strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = profile.activePortfolio == "همه",
                        onClick = { onSelectPortfolio("همه") },
                        label = { Text("همه سبدها") },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("journal_portfolio_all")
                    )
                    profile.portfolioList.forEach { portfolio ->
                        FilterChip(
                            selected = profile.activePortfolio == portfolio,
                            onClick = { onSelectPortfolio(portfolio) },
                            label = { Text(portfolio) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = {
                            newPortfolioName = ""
                            showAddPortfolioDialog = true
                        },
                        label = { Text("+ سبد جدید") },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("journal_add_portfolio_chip")
                    )
                }
            }

            // One-tap AI Weekly Report Button
            item {
                FilledTonalButton(
                    onClick = onRequestWeeklyAiReport,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("journal_weekly_ai_report_button")
                ) {
                    Icon(
                        imageVector = RiscoIcons.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("گزارش هفتگی هوشمند با هوش مصنوعی")
                }
            }

            // Summary KPIs
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    JournalKpiCard(
                        label = "نرخ برد",
                        value = if (stats.closedTrades > 0) "${NumberFormatUtils.formatDecimal(stats.winRatePercent, 0)}%" else "—",
                        color = if (stats.winRatePercent >= 50) semantic.profit else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    JournalKpiCard(
                        label = "سود/زیان بسته",
                        value = NumberFormatUtils.formatSignedCurrency(stats.netPnL, currency),
                        color = when {
                            stats.netPnL > 0 -> semantic.profit
                            stats.netPnL < 0 -> semantic.risk
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.weight(1.3f)
                    )
                    JournalKpiCard(
                        label = "انضباط",
                        value = if (stats.totalTrades > 0) "${NumberFormatUtils.formatDecimal(stats.disciplinePercent, 0)}%" else "—",
                        color = when {
                            stats.totalTrades == 0 -> MaterialTheme.colorScheme.onSurface
                            stats.disciplinePercent >= 75 -> semantic.profit
                            stats.disciplinePercent >= 50 -> semantic.caution
                            else -> semantic.risk
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Pro Journal Metrics Card
            item {
                val pfText = when {
                    proMetrics.profitFactor == null -> "—"
                    proMetrics.profitFactor.isInfinite() -> "∞"
                    else -> NumberFormatUtils.formatDecimal(proMetrics.profitFactor, 2)
                }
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
                            title = "شاخص‌های حرفه‌ای عملکرد",
                            subtitle = "تحلیل عمق سودآوری و افت سرمایه بر اساس معاملات بسته‌شده"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProMetricPill(
                                label = "Profit Factor",
                                value = pfText,
                                color = when {
                                    proMetrics.profitFactor == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                    proMetrics.profitFactor.isInfinite() || proMetrics.profitFactor >= 1.5 -> semantic.profit
                                    proMetrics.profitFactor >= 1.0 -> semantic.caution
                                    else -> semantic.risk
                                },
                                modifier = Modifier.weight(1f)
                            )
                            ProMetricPill(
                                label = "امید ریاضی",
                                value = if (stats.closedTrades > 0)
                                    NumberFormatUtils.formatSignedCurrency(proMetrics.expectancyPnL, currency) else "—",
                                color = when {
                                    stats.closedTrades == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
                                    proMetrics.expectancyPnL >= 0 -> semantic.profit
                                    else -> semantic.risk
                                },
                                modifier = Modifier.weight(1f)
                            )
                            ProMetricPill(
                                label = "Max DD واقعی",
                                value = if (stats.closedTrades > 0)
                                    "${NumberFormatUtils.formatDecimal(proMetrics.maxRealDrawdownPercent, 1)}%" else "—",
                                color = when {
                                    stats.closedTrades == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
                                    proMetrics.maxRealDrawdownPercent >= 15.0 -> semantic.risk
                                    proMetrics.maxRealDrawdownPercent >= 6.0 -> semantic.caution
                                    else -> semantic.profit
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProMetricPill(
                                label = "بزرگ‌ترین سود / ضرر",
                                value = if (stats.closedTrades > 0)
                                    "${NumberFormatUtils.formatSignedCurrency(proMetrics.largestWin, currency)} / ${NumberFormatUtils.formatSignedCurrency(proMetrics.largestLoss, currency)}"
                                else "—",
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            ProMetricPill(
                                label = "میانگین سود / ضرر",
                                value = if (stats.closedTrades > 0)
                                    "${NumberFormatUtils.formatCurrency(proMetrics.averageWin, currency)} / ${NumberFormatUtils.formatCurrency(kotlin.math.abs(proMetrics.averageLoss), currency)}"
                                else "—",
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Real Equity Curve (only when closed trades exist)
            if (realEquityCurve.size >= 2) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SectionHeader(
                                title = "منحنی واقعی سرمایه (معاملات بسته)",
                                subtitle = "مجموع نتیجه ثبت‌شده بر حسب ترتیب زمانی بسته‌شدن معاملات"
                            )
                            EquityCurveChart(
                                curve = realEquityCurve,
                                initialBalance = realEquityCurve.first()
                            )
                        }
                    }
                }
            }

            // Emotion Performance Breakdown
            if (emotionPerformance.isNotEmpty()) {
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
                                title = "تحلیل عملکرد بر اساس حالت احساسی",
                                subtitle = "ببینید کدام احساس بیشترین سود یا ضرر را برای شما ساخته است"
                            )
                            emotionPerformance.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.emotion.labelFa,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (item.emotion.isRisky) semantic.risk else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${item.tradeCount} معامله • نرخ برد ${NumberFormatUtils.formatDecimal(item.winRatePercent, 0)}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    LtrMonoText(
                                        text = NumberFormatUtils.formatSignedCurrency(item.netPnL, currency),
                                        color = when {
                                            item.netPnL > 0 -> semantic.profit
                                            item.netPnL < 0 -> semantic.risk
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Asset Concentration & Market Breakdown
            if (concentrationReport.byMarket.isNotEmpty()) {
                item {
                    AssetConcentrationCard(
                        report = concentrationReport,
                        currency = currency
                    )
                }
            }

            // Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("جستجو در نماد، یادداشت یا نام سبد...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "جستجو"
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "پاک کردن جستجو"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("journal_search_input")
                )
            }

            // Status & Sort Filters
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        JournalFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = activeFilter == filter,
                                onClick = { activeFilter = filter },
                                label = { Text(filter.labelFa) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("journal_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        JournalSort.entries.forEach { sort ->
                            FilterChip(
                                selected = activeSort == sort,
                                onClick = { activeSort = sort },
                                label = { Text("مرتب‌سازی: ${sort.labelFa}") },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("journal_sort_${sort.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (filteredTrades.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_journal_1797974579381),
                                contentDescription = stringResource(R.string.cd_empty_journal),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(18.dp))
                            )
                            Text(
                                text = if (trades.isEmpty()) "هنوز معامله‌ای ثبت نکرده‌اید"
                                else "موردی در این فیلتر یافت نشد",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "قبل از وارد کردن پول واقعی، چند معامله تمرینی ثبت کنید تا استراتژی و پایبندی خودتان را بسنجید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (trades.isEmpty()) {
                                Button(
                                    onClick = onAddTrade,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("empty_journal_add_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("ثبت اولین معامله")
                                }
                            }
                        }
                    }
                }
            } else {
                items(filteredTrades, key = { it.id }) { trade ->
                    val matchedQuote = remember(trade.symbol, livePrices) {
                        LivePriceService.matchQuote(trade.symbol, livePrices)
                    }
                    TradeJournalCard(
                        trade = trade,
                        currency = currency,
                        liveQuote = matchedQuote,
                        onEditTrade = { onEditTrade(trade) },
                        onCloseTrade = { onCloseTrade(trade) },
                        onDeleteTrade = { onDeleteTrade(trade.id) }
                    )
                }
            }
        }
    }

    if (showAddPortfolioDialog) {
        AlertDialog(
            onDismissRequest = { showAddPortfolioDialog = false },
            title = { Text("ایجاد سبد معاملاتی جدید") },
            text = {
                OutlinedTextField(
                    value = newPortfolioName,
                    onValueChange = { if (it.length <= 20) newPortfolioName = it },
                    label = { Text("نام سبد (مثلاً بورس، آلت‌کوین، فارکس)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_portfolio_name_input")
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newPortfolioName.isNotBlank()) {
                        onAddPortfolio(newPortfolioName)
                        showAddPortfolioDialog = false
                    }
                }) {
                    Text("ایجاد")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddPortfolioDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }
}

@Composable
private fun ProMetricPill(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            LtrMonoText(
                text = value,
                color = color,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun JournalKpiCard(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            LtrMonoText(
                text = value,
                color = color,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun TradeJournalCard(
    trade: TradeEntry,
    currency: CurrencyUnit,
    liveQuote: LivePriceQuote?,
    onEditTrade: () -> Unit,
    onCloseTrade: () -> Unit,
    onDeleteTrade: () -> Unit
) {
    val semantic = LocalShieldColors.current
    val dirColor = if (trade.direction == TradeDirection.LONG) semantic.profit else semantic.risk
    val statusSeverity = when (trade.status) {
        TradeStatus.WIN -> RiskSeverity.SAFE
        TradeStatus.LOSS -> RiskSeverity.DANGER
        TradeStatus.BREAKEVEN -> RiskSeverity.CAUTION
        TradeStatus.OPEN -> RiskSeverity.CAUTION
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("trade_card_${trade.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = dirColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (trade.direction == TradeDirection.LONG)
                                    RiscoIcons.TrendingUp else RiscoIcons.TrendingDown,
                                contentDescription = trade.direction.labelFa,
                                tint = dirColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LtrMonoText(
                                text = trade.symbol,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                color = if (trade.mode == TradeMode.REAL) semantic.goldContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = trade.mode.labelFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (trade.mode == TradeMode.REAL) semantic.gold
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "${trade.direction.labelFa} • سبد ${trade.portfolioName} • ${NumberFormatUtils.formatDate(trade.createdAtMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                RiskStatusPill(
                    label = trade.status.labelFa,
                    severity = statusSeverity
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniTradeStat("ورود", NumberFormatUtils.formatPrice(trade.entryPrice))
                MiniTradeStat("حد ضرر", NumberFormatUtils.formatPrice(trade.stopLoss), semantic.risk)
                MiniTradeStat(
                    "ریسک",
                    "${NumberFormatUtils.formatCurrency(trade.riskAmount, currency)} (${NumberFormatUtils.formatDecimal(trade.riskPercent, 1)}%)"
                )
            }

            if (trade.status == TradeStatus.OPEN && liveQuote != null) {
                val (_, unrealizedPnL, unrealizedR) = remember(trade, liveQuote.priceUsd) {
                    RiskCalculatorEngine.computeTradeExitResult(trade, liveQuote.priceUsd)
                }
                val liveColor = when {
                    unrealizedPnL > 0.0 -> semantic.profit
                    unrealizedPnL < 0.0 -> semantic.risk
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    color = liveColor.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "قیمت لحظه‌ای واقعی (CoinGecko)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LtrMonoText(
                                text = "$${NumberFormatUtils.formatPrice(liveQuote.priceUsd)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "سود/زیان شناور",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LtrMonoText(
                                text = "${NumberFormatUtils.formatSignedCurrency(unrealizedPnL, CurrencyUnit.USD)} (${if (unrealizedR >= 0) "+" else ""}${NumberFormatUtils.formatDecimal(unrealizedR, 2)}R)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = liveColor
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (trade.emotion.isRisky) semantic.riskContainer
                        else semantic.profitContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = trade.emotion.labelFa,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (trade.emotion.isRisky) semantic.risk else semantic.profit,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "چک‌لیست ${trade.checklistScore}/۵",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                if (trade.actualPnL != null) {
                    LtrMonoText(
                        text = NumberFormatUtils.formatSignedCurrency(trade.actualPnL, currency),
                        color = when {
                            trade.actualPnL > 0 -> semantic.profit
                            trade.actualPnL < 0 -> semantic.risk
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (trade.notes.isNotBlank()) {
                Text(
                    text = trade.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (trade.status == TradeStatus.OPEN) {
                    OutlinedButton(
                        onClick = onCloseTrade,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("close_trade_button_${trade.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("بستن و ثبت نتیجه")
                    }
                } else {
                    Text(
                        text = "بازدهی: ${trade.actualRMultiple?.let { "${if (it >= 0) "+" else ""}${NumberFormatUtils.formatDecimal(it)}R" } ?: "—"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEditTrade,
                        modifier = Modifier.testTag("edit_trade_button_${trade.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "ویرایش معامله",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onDeleteTrade,
                        modifier = Modifier.testTag("delete_trade_button_${trade.id}")
                    ) {
                        Icon(
                            imageVector = RiscoIcons.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_trade),
                            tint = semantic.risk
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniTradeStat(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LtrMonoText(
            text = value,
            color = valueColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun AssetConcentrationCard(
    report: PortfolioConcentrationReport,
    currency: CurrencyUnit
) {
    val semantic = LocalShieldColors.current
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (report.hasConcentrationWarning) semantic.caution.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("journal_asset_concentration_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionHeader(
                title = "توزیع دارایی‌ها و تمرکز ریسک",
                subtitle = "بر اساس سهم ریسک در معاملات فعال (استاندارد پیشنهادی: حداکثر ۳۵٪ روی یک نماد)"
            )

            report.byMarket.forEach { item ->
                val barColor = if (item.isConcentrated) semantic.caution else MaterialTheme.colorScheme.primary
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${item.label} (${item.tradeCount} معامله)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        LtrMonoText(
                            text = "${NumberFormatUtils.formatDecimal(item.sharePercent, 0)}%",
                            color = barColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (item.sharePercent / 100.0).toFloat().coerceIn(0f, 1f) },
                        color = barColor,
                        trackColor = barColor.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50.dp))
                    )
                }
            }

            if (report.bySymbol.size > 1) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Text(
                    text = "بیشترین نمادها:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                report.bySymbol.take(4).forEach { sym ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LtrMonoText(
                            text = sym.label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (sym.isConcentrated) semantic.caution else MaterialTheme.colorScheme.onSurface
                        )
                        LtrMonoText(
                            text = "${NumberFormatUtils.formatCurrency(sym.totalRiskAmount, currency)} (${NumberFormatUtils.formatDecimal(sym.sharePercent, 0)}%)",
                            fontSize = 11.sp,
                            color = if (sym.isConcentrated) semantic.caution else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (report.hasConcentrationWarning && report.warningMessage != null) {
                Surface(
                    color = semantic.cautionContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = report.warningMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.caution,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}
