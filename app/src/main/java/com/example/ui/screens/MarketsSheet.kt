package com.example.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CurrencyUnit
import com.example.data.LiveFxQuote
import com.example.data.LiveMarketCategory
import com.example.data.LivePriceQuote
import com.example.data.LivePriceService
import com.example.data.LiveUsdtTomanQuote
import com.example.domain.IranMarketHelper
import com.example.domain.NumberFormatUtils
import com.example.ui.components.CryptoCoinIcon
import com.example.ui.components.LtrMonoText
import com.example.ui.components.RiscoMintAccent
import com.example.ui.components.RiscoMintDarkInk
import com.example.ui.components.baseTickerOf
import com.example.ui.theme.LocalShieldColors
import com.example.ui.theme.RiscoIcons
import kotlinx.coroutines.delay

private const val WATCHLIST_PREFS = "risco_watchlist_prefs"
private const val WATCHLIST_KEY = "favorite_tickers"
private val DEFAULT_WATCHLIST = setOf("BTC", "USDT", "ETH", "XRP", "XAU")

private enum class MarketBoardTab(val labelFa: String) {
    WATCHLIST("دیده‌بان"),
    TOMAN("پایه تومان"),
    USDT("پایه تتر")
}

private enum class MarketFilter(val labelFa: String) {
    ALL("همه"),
    CRYPTO("رمزارز"),
    GOLD("طلا و سکه"),
    STABLE("تتر"),
    FX("ارز و فارکس")
}

private enum class MarketSort { DEFAULT, PRICE_DESC, CHANGE_DESC, CHANGE_ASC }

private data class FxDisplayRow(
    val pair: String,
    val nameFa: String,
    val rate: Double,
    val decimals: Int,
    val tomanEquivalent: Double?
)

private fun loadWatchlist(context: Context): Set<String> {
    val prefs = context.getSharedPreferences(WATCHLIST_PREFS, Context.MODE_PRIVATE)
    return prefs.getStringSet(WATCHLIST_KEY, null)?.toSet() ?: DEFAULT_WATCHLIST
}

private fun saveWatchlist(context: Context, tickers: Set<String>) {
    context.getSharedPreferences(WATCHLIST_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putStringSet(WATCHLIST_KEY, tickers)
        .apply()
}

private fun displayPair(quote: LivePriceQuote, isTomanBase: Boolean): String {
    val base = baseTickerOf(quote.symbol)
    val labelBase = if (base == "XAU") "PAXG" else base
    return if (isTomanBase) "$labelBase/IRT" else "$labelBase/USDT"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketsSheet(
    livePrices: List<LivePriceQuote>,
    livePricesLoading: Boolean,
    livePricesError: String?,
    livePricesUpdatedAtMs: Long?,
    liveFxQuote: LiveFxQuote?,
    liveFxLoading: Boolean,
    liveUsdtTomanQuote: LiveUsdtTomanQuote?,
    liveUsdtTomanLoading: Boolean,
    liveUsdtTomanError: String?,
    onRefreshAll: () -> Unit,
    onSelectForCalculator: (LivePriceQuote) -> Unit,
    onAskAiAboutMarket: (String, String) -> Unit,
    onBack: () -> Unit,
    onEasyBuyCoin: ((LivePriceQuote) -> Unit)? = null,
    onTradeCoin: ((LivePriceQuote) -> Unit)? = null,
    embedded: Boolean = false
) {
    if (!embedded) BackHandler(onBack = onBack)

    val context = LocalContext.current
    val semantic = LocalShieldColors.current

    var searchQuery by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(MarketBoardTab.TOMAN) }
    var selectedFilter by remember { mutableStateOf(MarketFilter.ALL) }
    var sortMode by remember { mutableStateOf(MarketSort.DEFAULT) }
    var expandedId by remember { mutableStateOf<String?>(null) }
    var watchlist by remember { mutableStateOf(loadWatchlist(context)) }

    val toggleFavorite: (String) -> Unit = { symbol ->
        val key = baseTickerOf(symbol)
        val updated = if (key in watchlist) watchlist - key else watchlist + key
        watchlist = updated
        saveWatchlist(context, updated)
    }

    // Auto-refresh every 12 seconds while visible
    LaunchedEffect(Unit) {
        while (true) {
            onRefreshAll()
            delay(12_000L)
        }
    }

    val anyLoading = livePricesLoading || liveFxLoading || liveUsdtTomanLoading
    val usdtToman = liveUsdtTomanQuote?.priceToman ?: 0.0
    val isTomanBase = activeTab != MarketBoardTab.USDT

    val enrichedPrices = remember(livePrices, liveUsdtTomanQuote) {
        livePrices.map { q ->
            val wallexKey = LivePriceService.wallexSymbolForPair(q.symbol)
            val directTmn = wallexKey?.let { liveUsdtTomanQuote?.marketPricesToman?.get(it) }
            val fallbackTmn = if (directTmn == null && usdtToman > 0.0) {
                if (baseTickerOf(q.symbol) == "USDT") usdtToman else q.priceUsd * usdtToman
            } else null
            q.copy(priceToman = directTmn ?: fallbackTmn)
        }
    }

    // Highlight carousels: محبوب‌ترین‌ها & پرسودترین‌ها
    val popularQuotes = remember(enrichedPrices) {
        val order = listOf("USDT", "BTC", "XRP", "ETH")
        order.mapNotNull { ticker ->
            enrichedPrices.firstOrNull { baseTickerOf(it.symbol) == ticker }
        }.ifEmpty { enrichedPrices.take(4) }
    }
    val topGainerQuotes = remember(enrichedPrices) {
        enrichedPrices
            .filter { it.category != LiveMarketCategory.STABLE && it.change24hPercent != null }
            .sortedByDescending { it.change24hPercent ?: Double.NEGATIVE_INFINITY }
            .take(4)
    }

    val goldQuote = remember(enrichedPrices) { enrichedPrices.firstOrNull { baseTickerOf(it.symbol) == "XAU" } }
    val usdtQuote = remember(enrichedPrices) { enrichedPrices.firstOrNull { baseTickerOf(it.symbol) == "USDT" } }
    val goldEstimate = remember(goldQuote, usdtQuote, usdtToman) {
        val g = goldQuote?.priceUsd ?: return@remember null
        if (usdtToman <= 0.0) return@remember null
        IranMarketHelper.calculateGoldEstimate(
            goldOunceUsd = g,
            tetherUsd = usdtQuote?.priceUsd ?: 1.0,
            usdtToTomanRate = usdtToman
        )
    }

    val fxRows = remember(liveFxQuote, usdtToman) {
        val rates = liveFxQuote?.ratesPerUsd ?: return@remember emptyList()
        val items = mutableListOf<FxDisplayRow>()
        rates["EUR"]?.let { r ->
            val eurUsd = 1.0 / r
            items.add(FxDisplayRow("EUR/USD", "یورو به دلار", eurUsd, 4, if (usdtToman > 0) eurUsd * usdtToman else null))
        }
        rates["GBP"]?.let { r ->
            val gbpUsd = 1.0 / r
            items.add(FxDisplayRow("GBP/USD", "پوند به دلار", gbpUsd, 4, if (usdtToman > 0) gbpUsd * usdtToman else null))
        }
        rates["JPY"]?.let { r ->
            items.add(FxDisplayRow("USD/JPY", "دلار به ین ژاپن", r, 2, null))
        }
        rates["CHF"]?.let { r ->
            items.add(FxDisplayRow("USD/CHF", "دلار به فرانک سوئیس", r, 4, null))
        }
        rates["CAD"]?.let { r ->
            items.add(FxDisplayRow("USD/CAD", "دلار به دلار کانادا", r, 4, null))
        }
        rates["AUD"]?.let { r ->
            val audUsd = 1.0 / r
            items.add(FxDisplayRow("AUD/USD", "دلار استرالیا به دلار", audUsd, 4, if (usdtToman > 0) audUsd * usdtToman else null))
        }
        items
    }

    val queryTrim = searchQuery.trim().lowercase()
    val filteredQuotes = remember(enrichedPrices, activeTab, watchlist, selectedFilter, queryTrim, sortMode) {
        val baseList = enrichedPrices.filter { q ->
            val matchesTab = when (activeTab) {
                MarketBoardTab.WATCHLIST -> baseTickerOf(q.symbol) in watchlist
                MarketBoardTab.TOMAN, MarketBoardTab.USDT -> true
            }
            val matchesFilter = when (selectedFilter) {
                MarketFilter.ALL -> true
                MarketFilter.CRYPTO -> q.category == LiveMarketCategory.CRYPTO
                MarketFilter.STABLE -> q.category == LiveMarketCategory.STABLE
                MarketFilter.GOLD -> q.category == LiveMarketCategory.GOLD
                MarketFilter.FX -> false
            }
            val matchesQuery = queryTrim.isEmpty() ||
                q.symbol.lowercase().contains(queryTrim) ||
                q.nameFa.lowercase().contains(queryTrim) ||
                baseTickerOf(q.symbol).lowercase().contains(queryTrim)
            matchesTab && matchesFilter && matchesQuery
        }
        when (sortMode) {
            MarketSort.DEFAULT -> baseList
            MarketSort.PRICE_DESC -> baseList.sortedByDescending { it.priceToman ?: it.priceUsd }
            MarketSort.CHANGE_DESC -> baseList.sortedByDescending { it.change24hPercent ?: Double.NEGATIVE_INFINITY }
            MarketSort.CHANGE_ASC -> baseList.sortedBy { it.change24hPercent ?: Double.POSITIVE_INFINITY }
        }
    }

    val filteredFx = remember(fxRows, activeTab, selectedFilter, queryTrim) {
        if (activeTab == MarketBoardTab.WATCHLIST && selectedFilter != MarketFilter.FX) {
            emptyList()
        } else if (selectedFilter != MarketFilter.ALL && selectedFilter != MarketFilter.FX) {
            emptyList()
        } else {
            fxRows.filter { row ->
                queryTrim.isEmpty() ||
                    row.pair.lowercase().contains(queryTrim) ||
                    row.nameFa.lowercase().contains(queryTrim)
            }
        }
    }

    val lastTime = livePricesUpdatedAtMs ?: liveUsdtTomanQuote?.fetchedAtMs ?: liveFxQuote?.fetchedAtMs

    Scaffold(
        contentWindowInsets = if (embedded) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (!embedded) {
                CenterAlignedTopAppBar(
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "بازارهای زنده",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (anyLoading) semantic.caution else RiscoMintAccent)
                                )
                                Text(
                                    text = if (lastTime != null) {
                                        "زنده • ${NumberFormatUtils.formatTime(lastTime)}"
                                    } else {
                                        "اتصال مستقیم به بازار جهانی و ایران"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("markets_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "بازگشت"
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onRefreshAll,
                            enabled = !anyLoading,
                            modifier = Modifier.testTag("markets_refresh_button")
                        ) {
                            if (anyLoading) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "به‌روزرسانی همه قیمت‌ها"
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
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
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 8.dp,
                    bottom = if (embedded) 128.dp else 20.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Sleek Search Bar (inspired by screenshot)
                item(key = "search_bar") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("جستجو کنید: بیت‌کوین، BTC، تتر، طلا...") },
                            leadingIcon = {
                                Icon(
                                    imageVector = RiscoIcons.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Outlined.Close, contentDescription = "پاک کردن جستجو")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedBorderColor = RiscoMintAccent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("markets_search_input")
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            onClick = onRefreshAll,
                            enabled = !anyLoading,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (anyLoading) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = "به‌روزرسانی قیمت‌ها",
                                        tint = RiscoMintAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Horizontal Highlight Carousels: محبوب‌ترین‌ها & پرسودترین‌ها
                if (popularQuotes.isNotEmpty()) {
                    item(key = "highlight_carousels") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MarketHighlightPanel(
                                title = "محبوب‌ترین‌ها",
                                icon = RiscoIcons.Flame,
                                iconTint = Color(0xFFFF4D67),
                                quotes = popularQuotes,
                                isTomanBase = isTomanBase,
                                onSelectCoin = { q ->
                                    if (onEasyBuyCoin != null) onEasyBuyCoin(q)
                                    else expandedId = if (expandedId == q.id) null else q.id
                                },
                                modifier = Modifier.width(276.dp)
                            )
                            if (topGainerQuotes.isNotEmpty()) {
                                MarketHighlightPanel(
                                    title = "پرسودترین‌ها",
                                    icon = RiscoIcons.TrendingUp,
                                    iconTint = RiscoMintAccent,
                                    quotes = topGainerQuotes,
                                    isTomanBase = isTomanBase,
                                    onSelectCoin = { q ->
                                        if (onEasyBuyCoin != null) onEasyBuyCoin(q)
                                        else expandedId = if (expandedId == q.id) null else q.id
                                    },
                                    modifier = Modifier.width(276.dp)
                                )
                            }
                        }
                    }
                }

                // Underlined Tabs: دیده‌بان | پایه تومان | پایه تتر
                item(key = "board_tabs") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MarketBoardTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { activeTab = tab }
                                        .padding(top = 10.dp)
                                        .testTag("markets_tab_${tab.name.lowercase()}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (tab == MarketBoardTab.WATCHLIST) {
                                            Icon(
                                                imageVector = if (selected) RiscoIcons.StarFilled else RiscoIcons.StarOutlined,
                                                contentDescription = null,
                                                tint = if (selected) Color(0xFFF5C518) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Text(
                                            text = tab.labelFa,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(44.dp)
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(if (selected) RiscoMintAccent else Color.Transparent)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                // Category filter chips
                item(key = "category_chips") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MarketFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = { Text(filter.labelFa) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                }

                // Error banner (only when empty)
                if ((livePricesError != null && enrichedPrices.isEmpty()) || (liveUsdtTomanError != null && liveUsdtTomanQuote == null)) {
                    item(key = "error_banner") {
                        Surface(
                            color = semantic.riskContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = livePricesError ?: liveUsdtTomanError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.risk,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // Gold & Emami Coin intrinsic Toman card
                if (goldEstimate != null && selectedFilter == MarketFilter.GOLD) {
                    item(key = "iran_gold_card") {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CryptoCoinIcon(symbol = "XAU", size = 28.dp)
                                    Text(
                                        text = "ارزش ذاتی طلا و سکه (بدون حباب)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.gold
                                    )
                                }
                                CompactMarketStat("هر گرم طلای ۱۸ عیار", NumberFormatUtils.formatCurrency(goldEstimate.gram18kToman, CurrencyUnit.TOMAN))
                                CompactMarketStat("هر گرم طلای ۲۴ عیار", NumberFormatUtils.formatCurrency(goldEstimate.gram24kToman, CurrencyUnit.TOMAN))
                                CompactMarketStat("سکه امامی", NumberFormatUtils.formatCurrency(goldEstimate.emamiCoinIntrinsicToman, CurrencyUnit.TOMAN))
                            }
                        }
                    }
                }

                // Column Headers Row (نام رمزارز | آخرین قیمت | 24h)
                item(key = "table_headers") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "نام رمزارز",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .weight(1.35f)
                                .clickable { sortMode = MarketSort.DEFAULT }
                                .padding(vertical = 4.dp)
                        )
                        Text(
                            text = if (sortMode == MarketSort.PRICE_DESC) "آخرین قیمت ↓" else "آخرین قیمت ⇅",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sortMode == MarketSort.PRICE_DESC) RiscoMintAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .weight(1.1f)
                                .clickable {
                                    sortMode = if (sortMode == MarketSort.PRICE_DESC) MarketSort.DEFAULT else MarketSort.PRICE_DESC
                                }
                                .padding(vertical = 4.dp)
                        )
                        Text(
                            text = when (sortMode) {
                                MarketSort.CHANGE_DESC -> "24h ↓"
                                MarketSort.CHANGE_ASC -> "24h ↑"
                                else -> "24h ⇅"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sortMode == MarketSort.CHANGE_DESC || sortMode == MarketSort.CHANGE_ASC) RiscoMintAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clickable {
                                    sortMode = when (sortMode) {
                                        MarketSort.CHANGE_DESC -> MarketSort.CHANGE_ASC
                                        MarketSort.CHANGE_ASC -> MarketSort.DEFAULT
                                        else -> MarketSort.CHANGE_DESC
                                    }
                                }
                                .padding(vertical = 4.dp)
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }

                // Empty watchlist hint
                if (activeTab == MarketBoardTab.WATCHLIST && filteredQuotes.isEmpty()) {
                    item(key = "watchlist_empty") {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = RiscoIcons.StarOutlined,
                                    contentDescription = null,
                                    tint = Color(0xFFF5C518),
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "دیده‌بان شما خالی است",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "روی ستاره کنار هر رمزارز بزنید تا همیشه سریع آن را ببینید و خرید و فروش کنید.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = { activeTab = MarketBoardTab.TOMAN },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("مشاهده همه رمزارزها")
                                }
                            }
                        }
                    }
                }

                // Main Cryptocurrency & Gold Rows (with Star + Branded Coin Icon + Pair + Persian Name + Price + 24h%)
                items(filteredQuotes, key = { it.id }) { quote ->
                    val isFav = baseTickerOf(quote.symbol) in watchlist
                    val isExpanded = expandedId == quote.id
                    LiveMarketRowCard(
                        quote = quote,
                        isTomanBase = isTomanBase,
                        isFavorite = isFav,
                        isExpanded = isExpanded,
                        onToggleFavorite = { toggleFavorite(quote.symbol) },
                        onToggleExpand = {
                            expandedId = if (isExpanded) null else quote.id
                        },
                        onEasyBuy = if (onEasyBuyCoin != null && quote.category != LiveMarketCategory.STABLE) {
                            { onEasyBuyCoin(quote) }
                        } else null,
                        onTrade = if (onTradeCoin != null) {
                            { onTradeCoin(quote) }
                        } else null,
                        onOpenCalculator = { onSelectForCalculator(quote) },
                        onAskAi = if (quote.category != LiveMarketCategory.STABLE) {
                            { onAskAiAboutMarket(quote.symbol, quote.nameFa) }
                        } else null
                    )
                }

                // Forex live pairs (ECB) with circular FX icons
                if (filteredFx.isNotEmpty()) {
                    item(key = "fx_header") {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "ارزهای جهانی (بانک مرکزی اروپا • ${liveFxQuote?.date.orEmpty()})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(filteredFx, key = { it.pair }) { fx ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CryptoCoinIcon(symbol = fx.pair, size = 36.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(fx.pair, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        fx.nameFa,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    LtrMonoText(
                                        text = NumberFormatUtils.formatDecimal(fx.rate, fx.decimals),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    fx.tomanEquivalent?.let { tmn ->
                                        if (isTomanBase) {
                                            Text(
                                                text = "≈ ${NumberFormatUtils.formatDecimal(tmn, 0)} تومان",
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

                item(key = "bottom_note") {
                    Text(
                        text = "روی هر رمزارز بزنید تا دکمه‌های خرید آسان، معامله، محاسبه‌گر ریسک و تحلیل هوش مصنوعی آن باز شود.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MarketHighlightPanel(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    quotes: List<LivePriceQuote>,
    isTomanBase: Boolean,
    onSelectCoin: (LivePriceQuote) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalShieldColors.current
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            quotes.forEachIndexed { idx, q ->
                val chg = q.change24hPercent
                val up = (chg ?: 0.0) >= 0.0
                val displayPrice = if (isTomanBase && q.priceToman != null && q.priceToman > 0.0) {
                    NumberFormatUtils.formatDecimal(q.priceToman, 0)
                } else {
                    "$${NumberFormatUtils.formatPrice(q.priceUsd)}"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectCoin(q) }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CryptoCoinIcon(symbol = q.symbol, size = 32.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = q.nameFa.substringBefore(" ("),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        LtrMonoText(
                            text = displayPair(q, isTomanBase),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        LtrMonoText(
                            text = displayPrice,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (chg != null) {
                            LtrMonoText(
                                text = "${if (up) "+" else ""}${NumberFormatUtils.formatDecimal(chg, 2)}%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (up) semantic.profit else semantic.risk
                            )
                        }
                    }
                }
                if (idx < quotes.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
            }
        }
    }
}

@Composable
private fun CompactMarketStat(label: String, value: String) {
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
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun LiveMarketRowCard(
    quote: LivePriceQuote,
    isTomanBase: Boolean,
    isFavorite: Boolean,
    isExpanded: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleExpand: () -> Unit,
    onEasyBuy: (() -> Unit)?,
    onTrade: (() -> Unit)?,
    onOpenCalculator: () -> Unit,
    onAskAi: (() -> Unit)?
) {
    val semantic = LocalShieldColors.current
    val chg = quote.change24hPercent
    val up = (chg ?: 0.0) >= 0.0
    val changeColor = if (up) semantic.profit else semantic.risk
    val shortName = quote.nameFa.substringBefore(" (")
    val pairText = displayPair(quote, isTomanBase)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isExpanded) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.background,
        border = if (isExpanded) BorderStroke(1.dp, RiscoMintAccent.copy(alpha = 0.45f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("market_row_${quote.id}")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(vertical = 8.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Start (Right in RTL): Favorite Star + Branded Circular Coin Icon + Pair / Persian Name
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("market_fav_${quote.id}")
                ) {
                    Icon(
                        imageVector = if (isFavorite) RiscoIcons.StarFilled else RiscoIcons.StarOutlined,
                        contentDescription = if (isFavorite) "حذف $shortName از دیده‌بان" else "افزودن $shortName به دیده‌بان",
                        tint = if (isFavorite) Color(0xFFF5C518) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                CryptoCoinIcon(
                    symbol = quote.symbol,
                    size = 38.dp,
                    contentDescriptionText = "لوگوی $shortName"
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1.25f)) {
                    LtrMonoText(
                        text = pairText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = shortName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Middle: Live Price (Toman or USD primary)
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.weight(1.1f)
                ) {
                    if (isTomanBase && quote.priceToman != null && quote.priceToman > 0.0) {
                        LtrMonoText(
                            text = NumberFormatUtils.formatDecimal(quote.priceToman, 0),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "تومان",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LtrMonoText(
                            text = "$${NumberFormatUtils.formatPrice(quote.priceUsd)}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "تتر",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                // End (Left in RTL): 24h % change
                Box(
                    contentAlignment = Alignment.CenterEnd,
                    modifier = Modifier.width(62.dp)
                ) {
                    if (chg != null) {
                        LtrMonoText(
                            text = "${if (up) "+" else ""}${NumberFormatUtils.formatDecimal(chg, 2)}%",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = changeColor
                        )
                    } else {
                        LtrMonoText(
                            text = "—",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Expandable quick-action bar so users know immediately how to buy/sell/analyze
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onEasyBuy != null) {
                        Button(
                            onClick = onEasyBuy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RiscoMintAccent,
                                contentColor = RiscoMintDarkInk
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1.1f)
                                .height(48.dp)
                                .testTag("market_buy_${quote.id}")
                        ) {
                            Text("خرید آسان", fontWeight = FontWeight.Bold, maxLines = 1, fontSize = 12.sp)
                        }
                    }
                    if (onTrade != null) {
                        OutlinedButton(
                            onClick = onTrade,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("market_trade_${quote.id}")
                        ) {
                            Text("معامله", fontWeight = FontWeight.SemiBold, maxLines = 1, fontSize = 12.sp)
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenCalculator,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("market_calc_${quote.id}")
                    ) {
                        Text("محاسبه ریسک", maxLines = 1, fontSize = 11.sp)
                    }
                    if (onAskAi != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            onClick = onAskAi,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("market_ai_${quote.id}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = RiscoIcons.AutoAwesome,
                                    contentDescription = "تحلیل هوش مصنوعی $shortName",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (!isExpanded) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
        }
    }
}
