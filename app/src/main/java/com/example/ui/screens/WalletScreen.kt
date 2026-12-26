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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CurrencyUnit
import com.example.data.RiscoWalletBalance
import com.example.data.StoreConfig
import com.example.domain.NumberFormatUtils
import com.example.domain.RiskSeverity
import com.example.domain.SpotHolding
import com.example.domain.UserPnlSummary
import com.example.ui.components.CryptoCoinIcon
import com.example.ui.components.LtrMonoText
import com.example.ui.components.RiscoMintAccent
import com.example.ui.components.RiscoMintDarkInk
import com.example.ui.components.RiskStatusPill
import com.example.ui.theme.LocalShieldColors

private enum class WalletSubTab(val labelFa: String) {
    SPOT("اسپات"),
    PNL("سود و ضرر"),
    DEPOSIT_WITHDRAW("واریز و برداشت")
}

@Composable
fun WalletScreen(
    walletBalance: RiscoWalletBalance,
    spotHoldings: List<SpotHolding>,
    pnlSummary: UserPnlSummary,
    usdtToTomanRate: Double,
    pendingRequestsCount: Int,
    onOpenDepositWithdrawSheet: () -> Unit,
    onJumpToEasyBuy: (symbol: String) -> Unit,
    onOpenJournal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalShieldColors.current
    var selectedSubTab by remember { mutableStateOf(WalletSubTab.SPOT) }

    val totalEquityToman = if (usdtToTomanRate > 0.0) {
        pnlSummary.totalEquityUsd * usdtToTomanRate
    } else {
        walletBalance.balanceToman
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "کیف پول و دارایی من",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            // Total Assets Hero Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, RiscoMintAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().testTag("wallet_tab_hero_card")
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
                            Text(
                                text = "ارزش کل دارایی (نقد + اسپات)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (pendingRequestsCount > 0) {
                                RiskStatusPill("$pendingRequestsCount در انتظار تأیید", RiskSeverity.CAUTION)
                            } else {
                                RiskStatusPill("حساب ریسکو", RiskSeverity.SAFE)
                            }
                        }

                        LtrMonoText(
                            text = NumberFormatUtils.formatCurrency(pnlSummary.totalEquityUsd, CurrencyUnit.USD),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (totalEquityToman > 0.0) {
                            Text(
                                text = "≈ ${NumberFormatUtils.formatCurrency(totalEquityToman, CurrencyUnit.TOMAN)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            WalletBalanceChip("نقد دلاری", NumberFormatUtils.formatCurrency(walletBalance.balanceUsd, CurrencyUnit.USD))
                            WalletBalanceChip("نقد تومانی", "${NumberFormatUtils.formatDecimal(walletBalance.balanceToman, 0)} ت")
                            WalletBalanceChip("ارزش اسپات", NumberFormatUtils.formatCurrency(pnlSummary.spotValueUsd, CurrencyUnit.USD))
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onOpenDepositWithdrawSheet,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RiscoMintAccent,
                                    contentColor = RiscoMintDarkInk
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("wallet_tab_deposit_button")
                            ) {
                                Text("واریز / QR رمزارز", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onJumpToEasyBuy("BTC/USDT") },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("wallet_tab_easy_buy_button")
                            ) {
                                Text("خرید آسان")
                            }
                        }
                    }
                }
            }

            // Sub-tabs: Spot / PnL / Deposit-Withdraw
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WalletSubTab.entries.forEach { tab ->
                        FilterChip(
                            selected = selectedSubTab == tab,
                            onClick = { selectedSubTab = tab },
                            label = { Text(tab.labelFa) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            when (selectedSubTab) {
                WalletSubTab.SPOT -> {
                    item {
                        Text(
                            text = "دارایی‌های اسپات (${spotHoldings.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (spotHoldings.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "هنوز دارایی اسپاتی ثبت نشده است.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "از تب «خرید آسان» هر رمزارزی بخرید تا مقدار، میانگین خرید و سود/ضرر لحظه‌ای آن اینجا نمایش داده شود.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = { onJumpToEasyBuy("BTC/USDT") },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("رفتن به خرید آسان")
                                    }
                                }
                            }
                        }
                    } else {
                        items(spotHoldings, key = { it.symbol }) { holding ->
                            SpotHoldingCard(
                                holding = holding,
                                usdtToTomanRate = usdtToTomanRate,
                                onTrade = { onJumpToEasyBuy("${holding.symbol}/USDT") }
                            )
                        }
                    }
                }

                WalletSubTab.PNL -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().testTag("wallet_pnl_ledger_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "حساب‌وکتاب دقیق سود و ضرر",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                PnlLedgerRow(
                                    label = "سود/ضرر تحقق‌یافته (معاملات بسته‌شده سرور)",
                                    value = formatSignedUsd(pnlSummary.realizedServerPnlUsd),
                                    color = if (pnlSummary.realizedServerPnlUsd >= 0.0) semantic.profit else semantic.risk
                                )
                                PnlLedgerRow(
                                    label = "سود/ضرر لحظه‌ای (اسپات باز)",
                                    value = formatSignedUsd(pnlSummary.unrealizedSpotPnlUsd),
                                    color = if (pnlSummary.unrealizedSpotPnlUsd >= 0.0) semantic.profit else semantic.risk
                                )
                                PnlLedgerRow(
                                    label = "جمع کل سود/ضرر خالص حساب ریسکو",
                                    value = formatSignedUsd(pnlSummary.netServerPnlUsd),
                                    color = if (pnlSummary.netServerPnlUsd >= 0.0) semantic.profit else semantic.risk
                                )
                                PnlLedgerRow(
                                    label = "کل کارمزد پرداختی (${StoreConfig.SIMULATOR_COMMISSION_PERCENT}٪)",
                                    value = NumberFormatUtils.formatCurrency(pnlSummary.totalCommissionPaidUsd, CurrencyUnit.USD),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text(
                                    text = "عملکرد ژورنال شخصی",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                PnlLedgerRow(
                                    label = "سود/ضرر کل ژورنال",
                                    value = formatSignedUsd(pnlSummary.journalClosedPnL),
                                    color = if (pnlSummary.journalClosedPnL >= 0.0) semantic.profit else semantic.risk
                                )
                                PnlLedgerRow(
                                    label = "معاملات سودده / ضررده",
                                    value = "${pnlSummary.journalWinCount} برد / ${pnlSummary.journalLossCount} باخت",
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val pfLabel = when {
                                    pnlSummary.journalProfitFactor == null -> "—"
                                    pnlSummary.journalProfitFactor.isInfinite() -> "بدون ضرر"
                                    else -> NumberFormatUtils.formatDecimal(pnlSummary.journalProfitFactor, 2)
                                }
                                PnlLedgerRow(
                                    label = "ضریب سود (Profit Factor)",
                                    value = pfLabel,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                OutlinedButton(
                                    onClick = onOpenJournal,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("باز کردن ژورنال کامل معاملات")
                                }
                            }
                        }
                    }
                }

                WalletSubTab.DEPOSIT_WITHDRAW -> {
                    item {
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
                                    text = "واریز و برداشت (کارت‌به‌کارت و ولت رمزارز)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "نیازی به درگاه بانکی نیست؛ پس از ثبت رسید کارت‌به‌کارت یا انتقال به ولت رمزارز (BNB / USDT / BTC با QR کد) و تأیید مدیر، موجودی شما شارژ می‌شود.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onOpenDepositWithdrawSheet,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(50.dp)
                                ) {
                                    Text("باز کردن پنل واریز، برداشت و QR کد ولت")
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
private fun WalletBalanceChip(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LtrMonoText(value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun SpotHoldingCard(
    holding: SpotHolding,
    usdtToTomanRate: Double,
    onTrade: () -> Unit
) {
    val semantic = LocalShieldColors.current
    val up = holding.unrealizedPnlUsd >= 0.0
    Card(
        onClick = onTrade,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CryptoCoinIcon(
                symbol = holding.symbol,
                size = 38.dp,
                contentDescriptionText = "لوگوی ${holding.symbol}"
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                Text(holding.symbol, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "مقدار: ${NumberFormatUtils.formatDecimal(holding.quantity, 5)} • میانگین: $${NumberFormatUtils.formatPrice(holding.avgEntryPriceUsd)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "قیمت زنده: $${NumberFormatUtils.formatPrice(holding.livePriceUsd)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                LtrMonoText(
                    text = NumberFormatUtils.formatCurrency(holding.marketValueUsd, CurrencyUnit.USD),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                if (usdtToTomanRate > 0.0) {
                    Text(
                        text = "${NumberFormatUtils.formatDecimal(holding.marketValueUsd * usdtToTomanRate, 0)} ت",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LtrMonoText(
                    text = "${formatSignedUsd(holding.unrealizedPnlUsd)} (${if (up) "+" else ""}${NumberFormatUtils.formatDecimal(holding.unrealizedPnlPercent, 1)}%)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (up) semantic.profit else semantic.risk
                )
            }
        }
    }
}

@Composable
private fun PnlLedgerRow(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.width(8.dp))
        LtrMonoText(value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

private fun formatSignedUsd(value: Double): String {
    val sign = if (value > 0.0) "+" else ""
    return "$sign${NumberFormatUtils.formatCurrency(value, CurrencyUnit.USD)}"
}
