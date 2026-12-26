package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import com.example.ui.theme.RiscoIcons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CapitalProfile
import com.example.data.CurrencyUnit
import com.example.data.TradingRules
import com.example.domain.NumberFormatUtils
import com.example.domain.RiskCalculatorEngine
import com.example.domain.RiskSeverity
import com.example.domain.SurvivalSimulationResult
import com.example.ui.SimulatorInputs
import com.example.ui.components.DualEquityCurveChart
import com.example.ui.components.LtrMonoText
import com.example.ui.components.RiskStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalShieldColors

private val GuardChecklistQuestions = listOf(
    "این پول خارج از صندوق اضطراری و هزینه زندگی است.",
    "حد ضرر قطعی را قبل از ورود تعیین و ثبت کرده‌ام.",
    "برای جبران ضرر قبلی (معامله انتقامی) وارد نمی‌شوم.",
    "نسبت سود به ریسک معامله منطقی و قابل دفاع است.",
    "اگر کامل به حد ضرر بخورد، آرامش و برنامه من حفظ می‌شود."
)

@Composable
fun RiskGuardScreen(
    profile: CapitalProfile,
    checklist: List<Boolean>,
    coolingOffRemainingMs: Long,
    tradingRules: TradingRules,
    todayTradesCount: Int,
    simInputs: SimulatorInputs,
    simResult: SurvivalSimulationResult,
    simCompareResult: SurvivalSimulationResult,
    onToggleCheck: (Int) -> Unit,
    onResetChecklist: () -> Unit,
    onStartCoolingOff: () -> Unit,
    onCancelCoolingOff: () -> Unit,
    onSaveTradingRules: (TradingRules) -> Unit,
    onUpdateSimInputs: ((SimulatorInputs) -> SimulatorInputs) -> Unit,
    onRerunSimulation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalShieldColors.current
    val currency = CurrencyUnit.fromCode(profile.currencyCode)
    val checkedCount = checklist.count { it }
    val (readinessLabel, readinessSeverity, readinessColor) = when {
        checkedCount == 5 -> Triple("آماده تصمیم منطقی", RiskSeverity.SAFE, semantic.profit)
        checkedCount >= 3 -> Triple("نیاز به بازنگری", RiskSeverity.CAUTION, semantic.caution)
        else -> Triple("توقف! ریسک احساسی بالاست", RiskSeverity.DANGER, semantic.risk)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SectionHeader(
                    title = "ضد تصمیم‌های احساسی",
                    subtitle = "بیشتر ضررهای سنگین از شکستن قوانین و عجله به وجود می‌آیند، نه از نمودار"
                )
            }

            // Cooling-off Timer Card
            item {
                val active = coolingOffRemainingMs > 0L
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (active) semantic.cautionContainer else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (active) semantic.caution.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (active) Icons.Outlined.Lock else RiscoIcons.Timer,
                                    contentDescription = null,
                                    tint = if (active) semantic.caution else MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = if (active) "قرنطینه ۲۴ ساعته فعال است" else "قرنطینه ۲۴ ساعته قبل از خرید",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (active) "تا پایان زمان، آرام بمانید و دوباره ارزیابی کنید."
                                        else "وقتی هیجان یا ترس دارید، تصمیم را ۲۴ ساعت عقب بیندازید.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (active) {
                                LtrMonoText(
                                    text = NumberFormatUtils.formatCountdown(coolingOffRemainingMs),
                                    color = semantic.caution,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (active) {
                            OutlinedButton(
                                onClick = onCancelCoolingOff,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("cancel_cooling_off_button")
                            ) {
                                Text("پایان دادن به قرنطینه")
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onStartCoolingOff,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("start_cooling_off_button")
                            ) {
                                Icon(
                                    imageVector = RiscoIcons.Timer,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("فعال‌سازی وقفه ۲۴ ساعته تصمیم")
                            }
                        }
                    }
                }
            }

            // Personal Trading Rules Engine Card
            item {
                TradingRulesCard(
                    rules = tradingRules,
                    todayTradesCount = todayTradesCount,
                    onSaveRules = onSaveTradingRules
                )
            }

            // Pre-Trade 5-Question Checklist
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                text = "چک‌لیست پیش از ورود ($checkedCount از ۵)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            RiskStatusPill(
                                label = readinessLabel,
                                severity = readinessSeverity
                            )
                        }

                        LinearProgressIndicator(
                            progress = { checkedCount / 5f },
                            color = readinessColor,
                            trackColor = readinessColor.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50.dp))
                        )

                        GuardChecklistQuestions.forEachIndexed { index, question ->
                            val isChecked = checklist.getOrElse(index) { false }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onToggleCheck(index) }
                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { onToggleCheck(index) },
                                    modifier = Modifier.testTag("guard_check_$index")
                                )
                                Text(
                                    text = question,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isChecked) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (index < GuardChecklistQuestions.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }

                        if (checkedCount > 0) {
                            OutlinedButton(
                                onClick = onResetChecklist,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("بازنشانی چک‌لیست")
                            }
                        }
                    }
                }
            }

            // Survival Simulator (Monte Carlo 30 Trades)
            item {
                SectionHeader(
                    title = "شبیه‌ساز بقای سرمایه (۳۰ معامله)",
                    subtitle = "این شبیه‌ساز پیش‌بینی قیمت نیست؛ فقط ریاضیات واقعی مدیریت ریسک را نشان می‌دهد"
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
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "موجودی فرضی اولیه",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LtrMonoText(
                                    text = NumberFormatUtils.formatCurrency(simResult.initialBalance, currency),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            RiskStatusPill(
                                label = if (simResult.riskOfSevereLoss) "خطر افت سنگین" else "روند کنترل‌شده",
                                severity = if (simResult.riskOfSevereLoss) RiskSeverity.DANGER else RiskSeverity.SAFE
                            )
                        }

                        DualEquityCurveChart(
                            curveA = simResult.equityCurve,
                            curveB = simCompareResult.equityCurve,
                            initialBalance = simResult.initialBalance,
                            colorA = MaterialTheme.colorScheme.primary,
                            colorB = semantic.risk
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "استراتژی الف (${NumberFormatUtils.formatDecimal(simInputs.riskPercent, 1)}% ریسک): ${NumberFormatUtils.formatCurrency(simResult.finalBalance, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "استراتژی ب (${NumberFormatUtils.formatDecimal(simInputs.compareRiskPercent, 1)}%): ${NumberFormatUtils.formatCurrency(simCompareResult.finalBalance, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.risk,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Key simulation results
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SimStatTile(
                                label = "سرمایه نهایی",
                                value = NumberFormatUtils.formatCurrency(simResult.finalBalance, currency),
                                valueColor = if (simResult.netChangePercent >= 0) semantic.profit else semantic.risk,
                                modifier = Modifier.weight(1f)
                            )
                            SimStatTile(
                                label = "بیشترین افت (DD)",
                                value = "-${NumberFormatUtils.formatDecimal(simResult.maxDrawdownPercent, 1)}%",
                                valueColor = if (simResult.maxDrawdownPercent >= 25) semantic.risk else semantic.caution,
                                modifier = Modifier.weight(1f)
                            )
                            SimStatTile(
                                label = "طولانی‌ترین باخت",
                                value = "${simResult.maxLosingStreak}",
                                valueColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "امید ریاضی هر معامله (EV):",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LtrMonoText(
                                text = "${if (simResult.expectedRPerTrade >= 0) "+" else ""}${NumberFormatUtils.formatDecimal(simResult.expectedRPerTrade)}R",
                                color = if (simResult.expectedRPerTrade >= 0) semantic.profit else semantic.risk,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Sliders
                        SimSliderRow(
                            label = "درصد ریسک استراتژی الف",
                            valueText = "${NumberFormatUtils.formatDecimal(simInputs.riskPercent, 1)}%",
                            value = simInputs.riskPercent.toFloat(),
                            range = 0.5f..5f,
                            accent = MaterialTheme.colorScheme.primary,
                            onValueChange = { v ->
                                val rounded = kotlin.math.round(v * 2f) / 2.0
                                onUpdateSimInputs { it.copy(riskPercent = rounded) }
                            }
                        )
                        SimSliderRow(
                            label = "درصد ریسک استراتژی مقایسه (ب)",
                            valueText = "${NumberFormatUtils.formatDecimal(simInputs.compareRiskPercent, 1)}%",
                            value = simInputs.compareRiskPercent.toFloat(),
                            range = 1.0f..10f,
                            accent = semantic.risk,
                            onValueChange = { v ->
                                val rounded = kotlin.math.round(v * 2f) / 2.0
                                onUpdateSimInputs { it.copy(compareRiskPercent = rounded) }
                            }
                        )
                        SimSliderRow(
                            label = "نرخ برد فرضی (Win Rate)",
                            valueText = "${simInputs.winRatePercent.toInt()}%",
                            value = simInputs.winRatePercent.toFloat(),
                            range = 20f..80f,
                            accent = MaterialTheme.colorScheme.primary,
                            onValueChange = { v ->
                                val rounded = kotlin.math.round(v / 5f) * 5.0
                                onUpdateSimInputs { it.copy(winRatePercent = rounded) }
                            }
                        )
                        SimSliderRow(
                            label = "نسبت سود به ریسک (R:R)",
                            valueText = "1 : ${NumberFormatUtils.formatDecimal(simInputs.riskRewardRatio, 1)}",
                            value = simInputs.riskRewardRatio.toFloat(),
                            range = 1.0f..4.0f,
                            accent = semantic.gold,
                            onValueChange = { v ->
                                val rounded = kotlin.math.round(v * 10f) / 10.0
                                onUpdateSimInputs { it.copy(riskRewardRatio = rounded) }
                            }
                        )

                        Button(
                            onClick = onRerunSimulation,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("rerun_sim_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تست سناریوی تصادفی جدید")
                        }
                    }
                }
            }

            // Drawdown Recovery Asymmetry Calculator
            item {
                DrawdownRecoveryCard()
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }
}

@Composable
private fun DrawdownRecoveryCard() {
    val semantic = LocalShieldColors.current
    var lossPercent by remember { mutableFloatStateOf(30f) }
    val requiredGain = RiskCalculatorEngine.calculateRecoveryGainPercent(lossPercent.toDouble())
    val maxBar = maxOf(requiredGain, 100.0).toFloat()

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(
                title = "ریاضیات بازیابی ضرر (Drawdown Recovery)",
                subtitle = "هرچه ضرر بزرگ‌تر شود، برگشتن به نقطه صفر به‌شدت سخت‌تر می‌شود"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SimStatTile(
                    label = "درصد ضرر",
                    value = "-${lossPercent.toInt()}%",
                    valueColor = semantic.risk,
                    modifier = Modifier.weight(1f)
                )
                SimStatTile(
                    label = "سود لازم برای بازگشت",
                    value = "+${NumberFormatUtils.formatDecimal(requiredGain, 1)}%",
                    valueColor = semantic.profit,
                    modifier = Modifier.weight(1.3f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("میزان افت سرمایه", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LinearProgressIndicator(
                    progress = { (lossPercent / maxBar).coerceIn(0f, 1f) },
                    color = semantic.risk,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(50.dp))
                )
                Text("سود موردنیاز برای جبران", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LinearProgressIndicator(
                    progress = { (requiredGain.toFloat() / maxBar).coerceIn(0f, 1f) },
                    color = semantic.profit,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(50.dp))
                )
            }

            Slider(
                value = lossPercent,
                onValueChange = { lossPercent = kotlin.math.round(it / 5f) * 5f },
                valueRange = 5f..80f,
                colors = SliderDefaults.colors(
                    thumbColor = semantic.risk,
                    activeTrackColor = semantic.risk
                ),
                modifier = Modifier.testTag("recovery_loss_slider")
            )

            Text(
                text = "اگر ۵۰٪ از سرمایه را از دست بدهید، برای برگشت به نقطه صفر باید ۱۰۰٪ سود کنید؛ به همین دلیل حفظ اصل سرمایه از شکار سودهای بزرگ مهم‌تر است.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SimStatTile(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            LtrMonoText(
                text = value,
                color = valueColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SimSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: androidx.compose.ui.graphics.Color,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, style = MaterialTheme.typography.labelMedium)
            LtrMonoText(
                text = valueText,
                color = accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent
            )
        )
    }
}

@Composable
private fun TradingRulesCard(
    rules: TradingRules,
    todayTradesCount: Int,
    onSaveRules: (TradingRules) -> Unit
) {
    val semantic = LocalShieldColors.current
    val reachedLimit = rules.enabled && todayTradesCount >= rules.maxTradesPerDay

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (reachedLimit) semantic.risk.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("trading_rules_card")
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "قوانین شخصی معاملاتی",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "امروز: $todayTradesCount از ${rules.maxTradesPerDay} معامله مجاز",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (reachedLimit) semantic.risk else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = rules.enabled,
                    onCheckedChange = { onSaveRules(rules.copy(enabled = it)) },
                    modifier = Modifier.testTag("trading_rules_enabled_switch")
                )
            }

            if (rules.enabled) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                SimSliderRow(
                    label = "حداکثر تعداد معامله در روز",
                    valueText = "${rules.maxTradesPerDay}",
                    value = rules.maxTradesPerDay.toFloat(),
                    range = 1f..10f,
                    accent = MaterialTheme.colorScheme.primary,
                    onValueChange = { v ->
                        onSaveRules(rules.copy(maxTradesPerDay = kotlin.math.round(v).toInt().coerceIn(1, 10)))
                    }
                )
                SimSliderRow(
                    label = "حداکثر اهرم مجاز",
                    valueText = "${rules.maxLeverage}x",
                    value = rules.maxLeverage.toFloat(),
                    range = 1f..20f,
                    accent = if (rules.maxLeverage >= 10) semantic.risk else semantic.caution,
                    onValueChange = { v ->
                        onSaveRules(rules.copy(maxLeverage = kotlin.math.round(v).toInt().coerceIn(1, 20)))
                    }
                )
                SimSliderRow(
                    label = "حداکثر ریسک مجاز هر معامله",
                    valueText = "${NumberFormatUtils.formatDecimal(rules.maxRiskPercent, 1)}%",
                    value = rules.maxRiskPercent.toFloat(),
                    range = 0.5f..5f,
                    accent = MaterialTheme.colorScheme.primary,
                    onValueChange = { v ->
                        val rounded = (kotlin.math.round(v * 2f) / 2.0).coerceIn(0.5, 5.0)
                        onSaveRules(rules.copy(maxRiskPercent = rounded))
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "محدودیت ساعت مجاز معامله",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "هشدار اگر خارج از ساعت تمرکز شما باشد",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = rules.tradingHoursEnabled,
                        onCheckedChange = { onSaveRules(rules.copy(tradingHoursEnabled = it)) },
                        modifier = Modifier.testTag("trading_hours_switch")
                    )
                }
                if (rules.tradingHoursEnabled) {
                    val startText = "${rules.allowedStartHour.toString().padStart(2, '0')}:00"
                    val endText = "${rules.allowedEndHour.toString().padStart(2, '0')}:00"
                    SimSliderRow(
                        label = "شروع بازه مجاز",
                        valueText = startText,
                        value = rules.allowedStartHour.toFloat(),
                        range = 0f..23f,
                        accent = MaterialTheme.colorScheme.primary,
                        onValueChange = { v ->
                            onSaveRules(rules.copy(allowedStartHour = kotlin.math.round(v).toInt().coerceIn(0, 23)))
                        }
                    )
                    SimSliderRow(
                        label = "پایان بازه مجاز",
                        valueText = endText,
                        value = rules.allowedEndHour.toFloat(),
                        range = 0f..23f,
                        accent = MaterialTheme.colorScheme.primary,
                        onValueChange = { v ->
                            onSaveRules(rules.copy(allowedEndHour = kotlin.math.round(v).toInt().coerceIn(0, 23)))
                        }
                    )
                }
            }
        }
    }
}
