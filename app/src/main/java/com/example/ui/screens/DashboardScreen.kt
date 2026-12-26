package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import com.example.ui.theme.RiscoIcons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CapitalProfile
import com.example.data.CurrencyUnit
import com.example.domain.DrawdownLimitStatus
import com.example.domain.NumberFormatUtils
import com.example.domain.OpenRiskExposure
import com.example.domain.RiskSeverity
import com.example.domain.RiskWarning
import com.example.domain.SafetyScoreBreakdown
import com.example.ui.components.AllocationDonutChart
import com.example.ui.components.LtrMonoText
import com.example.ui.components.RiskStatusPill
import com.example.ui.components.RiskWarningCard
import com.example.ui.components.SafetyScoreGauge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.BucketEmergencyColor
import com.example.ui.theme.BucketRiskColor
import com.example.ui.theme.BucketSafeColor
import com.example.ui.theme.LocalShieldColors

import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.LaunchedEffect
import com.example.BuildConfig
import com.example.data.AppUpdateConfigData
import com.example.data.LivePriceQuote
import com.example.data.LiveUsdtTomanQuote
import com.example.data.MarketNewsAiAnalysis
import com.example.data.MarketNewsItem
import com.example.ui.components.AiNewsSectionCard
import com.example.ui.components.LiveGlobalPulseMarquee

@Composable
fun DashboardScreen(
    profile: CapitalProfile,
    safetyScore: SafetyScoreBreakdown,
    drawdownStatus: DrawdownLimitStatus,
    openRiskExposure: OpenRiskExposure,
    onEditBuckets: () -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenGuard: () -> Unit,
    onOpenAiCoach: () -> Unit,
    appUpdateConfig: AppUpdateConfigData? = null,
    livePrices: List<LivePriceQuote> = emptyList(),
    liveUsdtTomanQuote: LiveUsdtTomanQuote? = null,
    onRefreshMarketsIfStale: () -> Unit = {},
    onOpenMarkets: () -> Unit = {},
    onOpenWallet: () -> Unit = {},
    onOpenJournal: () -> Unit = {},
    newsItems: List<MarketNewsItem> = emptyList(),
    newsLoading: Boolean = false,
    newsError: String? = null,
    newsAiAnalysis: MarketNewsAiAnalysis? = null,
    newsAiAnalyzing: Boolean = false,
    onRefreshNews: () -> Unit = {},
    onAnalyzeNewsWithAi: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        onRefreshMarketsIfStale()
        if (newsItems.isEmpty()) onRefreshNews()
    }
    val context = LocalContext.current
    val currency = CurrencyUnit.fromCode(profile.currencyCode)
    val semantic = LocalShieldColors.current
    val gaugeColor = when (safetyScore.severity) {
        RiskSeverity.SAFE -> Color(0xFF83C7B3)
        RiskSeverity.CAUTION -> Color(0xFFDFBE85)
        RiskSeverity.DANGER -> Color(0xFFE09292)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "animated_global_pulse_marquee") {
                LiveGlobalPulseMarquee(
                    livePrices = livePrices,
                    usdtTomanQuote = liveUsdtTomanQuote,
                    onClick = onOpenMarkets
                )
            }
            if (appUpdateConfig != null && appUpdateConfig.latestVersionCode > BuildConfig.VERSION_CODE) {
                item(key = "update_notice_banner") {
                    val isMandatory = appUpdateConfig.minVersionCode > BuildConfig.VERSION_CODE
                    Surface(
                        color = if (isMandatory) semantic.cautionContainer else MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(
                            1.dp,
                            if (isMandatory) semantic.caution.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_update_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "نسخه جدید ریسکو (${appUpdateConfig.latestVersionName}) منتشر شد",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (appUpdateConfig.message.isNotBlank()) {
                                    Text(
                                        text = appUpdateConfig.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (appUpdateConfig.downloadUrl.startsWith("https://")) {
                                androidx.compose.material3.Button(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(appUpdateConfig.downloadUrl))
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("دریافت")
                                }
                            }
                        }
                    }
                }
            }

            // Hero Capital Shield Card
            item {
                Card(
                    shape = RoundedCornerShape(26.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(semantic.heroDark)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_slate_blue_1797975020848),
                            contentDescription = stringResource(R.string.cd_hero_banner),
                            contentScale = ContentScale.Crop,
                            alpha = 0.48f,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.horizontalGradient(
                                        0f to semantic.heroDark.copy(alpha = 0.45f),
                                        0.6f to semantic.heroDark.copy(alpha = 0.85f),
                                        1f to semantic.heroDark.copy(alpha = 0.94f)
                                    )
                                )
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        color = Color.White.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(50.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = RiscoIcons.Security,
                                                contentDescription = null,
                                                tint = semantic.gold,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "امتیاز سپر محافظتی",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.92f)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "کل سرمایه ثبت‌شده",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.72f)
                                    )
                                    LtrMonoText(
                                        text = NumberFormatUtils.formatCurrency(profile.totalCapital, currency),
                                        color = Color.White,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = safetyScore.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = gaugeColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                SafetyScoreGauge(
                                    score = safetyScore.score,
                                    accentColor = gaugeColor,
                                    size = 106.dp
                                )
                            }

                            // Disclaimer strip inside hero
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.Black.copy(alpha = 0.28f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = semantic.gold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.disclaimer_short),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }

            // Quick Action Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenCalculator,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("dashboard_calculator_button")
                    ) {
                        Icon(
                            imageVector = RiscoIcons.CalculateOutlined,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("محاسبه حجم و ریسک")
                    }
                    FilledTonalButton(
                        onClick = onOpenWallet,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("open_wallet_button")
                    ) {
                        val actionLabel = "معاملات ریسکو"
                        Icon(
                            imageVector = RiscoIcons.AccountBalance,
                            contentDescription = actionLabel,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(actionLabel)
                    }
                    FilledTonalButton(
                        onClick = onEditBuckets,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("edit_buckets_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.cd_edit_bucket),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // AI Risk Coach Entry Card
            item {
                Surface(
                    onClick = onOpenAiCoach,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_ai_coach_card")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = RiscoIcons.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "دستیار هوش مصنوعی و تحلیل ریسک",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "خلاصه عددی زنده سبد و بخش چت مدیریت سود و زیان",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // Live Markets Pulse Card (Tether, BTC, ETH, Gold)
            item(key = "live_markets_pulse") {
                val btc = livePrices.firstOrNull { it.symbol == "BTC/USDT" }
                val eth = livePrices.firstOrNull { it.symbol == "ETH/USDT" }
                val gold = livePrices.firstOrNull { it.symbol == "XAU/USDT" }
                Card(
                    onClick = onOpenMarkets,
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_open_markets_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = RiscoIcons.TrendingUp,
                                    contentDescription = null,
                                    tint = semantic.profit,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "نبض لحظه‌ای بازارها (تتر، بیت‌کوین، طلا و...)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "همه (${if (livePrices.isNotEmpty()) livePrices.size else 24})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        com.example.ui.components.CryptoCoinIcon(symbol = "USDT", size = 18.dp)
                                        Text("تتر (تومان)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                    LtrMonoText(
                                        text = liveUsdtTomanQuote?.let { NumberFormatUtils.formatDecimal(it.priceToman, 0) } ?: "...",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        com.example.ui.components.CryptoCoinIcon(symbol = "BTC", size = 18.dp)
                                        Text("BTC", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                    LtrMonoText(
                                        text = btc?.let { "$${NumberFormatUtils.formatPrice(it.priceUsd)}" } ?: "...",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if ((btc?.change24hPercent ?: 0.0) >= 0.0) semantic.profit else semantic.risk
                                    )
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        com.example.ui.components.CryptoCoinIcon(
                                            symbol = if (gold != null) "XAU" else "ETH",
                                            size = 18.dp
                                        )
                                        Text(
                                            if (gold != null) "طلا (XAU)" else "ETH",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    val third = gold ?: eth
                                    LtrMonoText(
                                        text = third?.let { "$${NumberFormatUtils.formatPrice(it.priceUsd)}" } ?: "...",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.gold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (profile.strictModeEnabled && drawdownStatus.dailyBreached) {
                item {
                    RiskWarningCard(
                        warning = RiskWarning(
                            title = "قفل سخت‌گیرانه امروز فعال شد",
                            detail = "به‌دلیل رسیدن به سقف ضرر روزانه، ثبت معامله واقعی امروز مسدود است. می‌توانید فقط معاملات تمرینی ثبت کنید.",
                            severity = RiskSeverity.DANGER
                        )
                    )
                }
            }

            // Daily & Weekly Drawdown Limit Monitor
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (drawdownStatus.dailyBreached || drawdownStatus.weeklyBreached)
                            semantic.risk.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.outlineVariant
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
                            SectionHeader(
                                title = "سقف ضرر روزانه و هفتگی",
                                subtitle = if (profile.riskCapital > 0) "محاسبه‌شده بر اساس سرمایه قابل ریسک شما"
                                else "با ثبت سرمایه قابل ریسک فعال می‌شود",
                                modifier = Modifier.weight(1f)
                            )
                            RiskStatusPill(
                                label = when {
                                    drawdownStatus.dailyBreached || drawdownStatus.weeklyBreached -> "هشدار توقف"
                                    drawdownStatus.dailyLossPercent > 0 || drawdownStatus.weeklyLossPercent > 0 -> "تحت کنترل"
                                    else -> "امن"
                                },
                                severity = when {
                                    drawdownStatus.dailyBreached || drawdownStatus.weeklyBreached -> RiskSeverity.DANGER
                                    drawdownStatus.dailyLossPercent > drawdownStatus.dailyLimitPercent * 0.6 -> RiskSeverity.CAUTION
                                    else -> RiskSeverity.SAFE
                                }
                            )
                        }

                        DrawdownLimitRow(
                            label = "ضرر ۲۴ ساعت گذشته",
                            lossPercent = drawdownStatus.dailyLossPercent,
                            limitPercent = drawdownStatus.dailyLimitPercent,
                            pnlText = NumberFormatUtils.formatSignedCurrency(drawdownStatus.dailyPnL, currency),
                            breached = drawdownStatus.dailyBreached
                        )
                        DrawdownLimitRow(
                            label = "ضرر ۷ روز گذشته",
                            lossPercent = drawdownStatus.weeklyLossPercent,
                            limitPercent = drawdownStatus.weeklyLimitPercent,
                            pnlText = NumberFormatUtils.formatSignedCurrency(drawdownStatus.weeklyPnL, currency),
                            breached = drawdownStatus.weeklyBreached
                        )
                    }
                }
            }

            // Total Open Risk Exposure & Correlation Guard
            if (openRiskExposure.openCount > 0) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (openRiskExposure.hasCorrelationWarning) semantic.caution.copy(alpha = 0.6f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SectionHeader(
                                    title = "مجموع ریسک معاملات باز (${openRiskExposure.openCount})",
                                    subtitle = "خرید: ${openRiskExposure.longCount}  •  فروش: ${openRiskExposure.shortCount}",
                                    modifier = Modifier.weight(1f)
                                )
                                LtrMonoText(
                                    text = "${NumberFormatUtils.formatDecimal(openRiskExposure.totalOpenRiskPercent, 1)}%",
                                    color = if (openRiskExposure.totalOpenRiskPercent >= 5.0) semantic.risk
                                    else MaterialTheme.colorScheme.primary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "کل مبلغ در معرض خطر: ${NumberFormatUtils.formatCurrency(openRiskExposure.totalOpenRiskAmount, currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            openRiskExposure.warningMessage?.let { msg ->
                                RiskWarningCard(
                                    warning = RiskWarning(
                                        title = "ریسک تجمعی و همبستگی",
                                        detail = msg,
                                        severity = if (openRiskExposure.totalOpenRiskPercent >= 5.0) RiskSeverity.DANGER else RiskSeverity.CAUTION
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Allocation Donut Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionHeader(
                                title = "تفکیک سرمایه زندگی از ریسک",
                                subtitle = "مهم‌ترین قانون بقا در بازارهای پرنوسان",
                                modifier = Modifier.weight(1f)
                            )
                            RiskStatusPill(
                                label = if (profile.totalCapital <= 0) "خالی"
                                else if (profile.riskAllocationPercent <= 30) "متعادل"
                                else "پُرریسک",
                                severity = if (profile.totalCapital <= 0) RiskSeverity.CAUTION
                                else if (profile.riskAllocationPercent <= 30) RiskSeverity.SAFE
                                else RiskSeverity.DANGER
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            AllocationDonutChart(
                                emergencyFund = profile.emergencyFund,
                                safeAssets = profile.safeAssets,
                                riskCapital = profile.riskCapital,
                                size = 132.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                LegendRow(
                                    label = "صندوق اضطراری",
                                    amount = NumberFormatUtils.formatCurrency(profile.emergencyFund, currency),
                                    percent = profile.emergencyAllocationPercent,
                                    color = BucketEmergencyColor
                                )
                                LegendRow(
                                    label = "دارایی کم‌ریسک",
                                    amount = NumberFormatUtils.formatCurrency(profile.safeAssets, currency),
                                    percent = profile.safeAllocationPercent,
                                    color = BucketSafeColor
                                )
                                LegendRow(
                                    label = "سرمایه قابل ریسک",
                                    amount = NumberFormatUtils.formatCurrency(profile.riskCapital, currency),
                                    percent = profile.riskAllocationPercent,
                                    color = BucketRiskColor
                                )
                            }
                        }
                    }
                }
            }

            // Detailed Bucket Cards
            item {
                SectionHeader(
                    title = "ساختار سه صندوق محافظتی",
                    subtitle = "برای تغییر مبالغ روی دکمه ویرایش بالا یا هر کارت بزنید"
                )
            }

            item {
                BucketDetailCard(
                    title = "صندوق اضطراری (خط قرمز زندگی)",
                    subtitle = if (profile.monthlyExpense > 0) {
                        "پوشش فعلی: ${NumberFormatUtils.formatDecimal(profile.emergencyMonthsCovered, 1)} ماه از هزینه زندگی"
                    } else "این پول نباید وارد ترید یا بازار پرریسک شود.",
                    amountText = NumberFormatUtils.formatCurrency(profile.emergencyFund, currency),
                    icon = Icons.Outlined.Lock,
                    accent = BucketEmergencyColor,
                    progress = profile.emergencyCoverageRatio.toFloat().coerceIn(0f, 1f),
                    progressLabel = if (profile.emergencyTarget > 0) {
                        "هدف: ${NumberFormatUtils.formatCurrency(profile.emergencyTarget, currency)}"
                    } else if (profile.monthlyExpense > 0) {
                        "هدف ۶ ماهه: ${NumberFormatUtils.formatCurrency(profile.monthlyExpense * 6.0, currency)}"
                    } else "هدف خود را تعیین کنید",
                    onClick = onEditBuckets
                )
            }

            item {
                BucketDetailCard(
                    title = "دارایی کم‌ریسک و پس‌انداز امن",
                    subtitle = "دارایی‌های پایدار که پشتوانه آرامش مالی شما هستند.",
                    amountText = NumberFormatUtils.formatCurrency(profile.safeAssets, currency),
                    icon = RiscoIcons.AccountBalance,
                    accent = BucketSafeColor,
                    progress = (profile.safeAllocationPercent / 100.0).toFloat().coerceIn(0f, 1f),
                    progressLabel = "سهم از کل دارایی: ${NumberFormatUtils.formatDecimal(profile.safeAllocationPercent, 1)}%",
                    onClick = onEditBuckets
                )
            }

            item {
                BucketDetailCard(
                    title = "سرمایه قابل ریسک (ترید / کریپتو)",
                    subtitle = "تنها بخشی که مجاز به استفاده در محاسبه‌گر معامله است.",
                    amountText = NumberFormatUtils.formatCurrency(profile.riskCapital, currency),
                    icon = RiscoIcons.ShowChart,
                    accent = BucketRiskColor,
                    progress = (profile.riskAllocationPercent / 100.0).toFloat().coerceIn(0f, 1f),
                    progressLabel = if (profile.largestAssetPercent > 0) {
                        "بیشترین تمرکز روی یک دارایی: ${NumberFormatUtils.formatDecimal(profile.largestAssetPercent, 0)}%"
                    } else "توصیه می‌شود کمتر از ۳۰٪ کل سرمایه باشد",
                    onClick = onEditBuckets
                )
            }

            // Smart Insights
            if (safetyScore.insights.isNotEmpty()) {
                item {
                    SectionHeader(title = "هشدارها و نکات حفاظتی")
                }
                items(safetyScore.insights) { warning ->
                    RiskWarningCard(warning = warning)
                }
            }

            // Risk Guard Banner
            item {
                Surface(
                    onClick = onOpenGuard,
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_guard_card")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondary,
                            shape = CircleShape,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = RiscoIcons.HealthAndSafetyOutlined,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "شبیه‌ساز بقای سرمایه و ضد احساسات",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "قبل از ورود واقعی ببینید ریسک بالا در ۳۰ معامله چه بلایی سر سرمایه می‌آورد.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // AI News Analysis Card
            item(key = "ai_news_section") {
                AiNewsSectionCard(
                    newsItems = newsItems,
                    newsLoading = newsLoading,
                    newsError = newsError,
                    aiAnalysis = newsAiAnalysis,
                    aiAnalyzing = newsAiAnalyzing,
                    onRefreshNews = onRefreshNews,
                    onAnalyzeWithAi = onAnalyzeNewsWithAi
                )
            }

            // Quick Journal & Risk Guard Row
            item(key = "dashboard_quick_links_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onOpenJournal,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("dashboard_open_journal_button")
                    ) {
                        Icon(RiscoIcons.BookOutlined, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ژورنال معاملات")
                    }
                    FilledTonalButton(
                        onClick = onOpenGuard,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("dashboard_open_guard_button")
                    ) {
                        Icon(RiscoIcons.HealthAndSafetyOutlined, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("محافظ ریسک")
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun LegendRow(
    label: String,
    amount: String,
    percent: Double,
    color: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(color, CircleShape)
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LtrMonoText(
                    text = amount,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        LtrMonoText(
            text = "${NumberFormatUtils.formatDecimal(percent, 0)}%",
            color = color,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun BucketDetailCard(
    title: String,
    subtitle: String,
    amountText: String,
    icon: ImageVector,
    accent: Color,
    progress: Float,
    progressLabel: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = accent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LtrMonoText(
                    text = amountText,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            LinearProgressIndicator(
                progress = { progress },
                color = accent,
                trackColor = accent.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50.dp))
            )
        Text(
            text = progressLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        }
    }
}

@Composable
private fun DrawdownLimitRow(
    label: String,
    lossPercent: Double,
    limitPercent: Double,
    pnlText: String,
    breached: Boolean
) {
    val semantic = LocalShieldColors.current
    val progress = if (limitPercent > 0) (lossPercent / limitPercent).toFloat().coerceIn(0f, 1f) else 0f
    val barColor = when {
        breached -> semantic.risk
        progress >= 0.6f -> semantic.caution
        else -> MaterialTheme.colorScheme.primary
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                LtrMonoText(
                    text = pnlText,
                    color = if (lossPercent > 0) semantic.risk else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                LtrMonoText(
                    text = "${NumberFormatUtils.formatDecimal(lossPercent, 1)}% / ${NumberFormatUtils.formatDecimal(limitPercent, 1)}%",
                    color = barColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(50.dp))
        )
    }
}
