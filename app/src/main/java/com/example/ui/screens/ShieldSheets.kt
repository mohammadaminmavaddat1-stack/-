package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import com.example.ui.theme.RiscoIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppDiagnosticsLogger
import com.example.data.CapitalProfile
import com.example.data.CloudSyncStatus
import com.example.data.CurrencyUnit
import com.example.data.EmotionState
import com.example.data.PriceAlertAsset
import com.example.data.PriceAlertNotifier
import com.example.data.ShieldNotifier
import com.example.data.TradeDirection
import com.example.data.TradeEntry
import com.example.data.TradeMode
import com.example.data.TradingRules
import com.example.data.TradingRulesEngine
import kotlinx.coroutines.launch
import com.example.domain.NumberFormatUtils
import com.example.domain.RiskSeverity
import com.example.domain.RiskWarning
import com.example.ui.components.RiskWarningCard
import com.example.ui.components.VoiceDictationButton
import com.example.ui.theme.LocalShieldColors
import com.example.ui.theme.ThemeMode
import com.example.data.TotpSecurityHelper
import com.example.widget.ShieldWidgetUpdater

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditBucketsSheet(
    profile: CapitalProfile,
    onDismiss: () -> Unit,
    onSave: (
        emergencyFund: Double,
        emergencyTarget: Double,
        safeAssets: Double,
        riskCapital: Double,
        monthlyExpense: Double,
        largestAssetPercent: Double
    ) -> Unit
) {
    val currency = CurrencyUnit.fromCode(profile.currencyCode)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var emergency by remember { mutableStateOf(NumberFormatUtils.formatInputNumber(profile.emergencyFund)) }
    var target by remember { mutableStateOf(NumberFormatUtils.formatInputNumber(profile.emergencyTarget)) }
    var safe by remember { mutableStateOf(NumberFormatUtils.formatInputNumber(profile.safeAssets)) }
    var risk by remember { mutableStateOf(NumberFormatUtils.formatInputNumber(profile.riskCapital)) }
    var expense by remember { mutableStateOf(NumberFormatUtils.formatInputNumber(profile.monthlyExpense)) }
    var largestAsset by remember { mutableStateOf(NumberFormatUtils.formatInputNumber(profile.largestAssetPercent)) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetHeader(title = "تنظیم سه صندوق سرمایه", onDismiss = onDismiss)
            Text(
                text = "سرمایه زندگی و صندوق اضطراری را کاملاً از پول قابل ریسک جدا کنید. تمام اطلاعات فقط روی گوشی شما ذخیره می‌شوند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = emergency,
                onValueChange = { emergency = it },
                label = { Text("صندوق اضطراری فعلی (${currency.labelFa})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bucket_emergency_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = expense,
                    onValueChange = { expense = it },
                    label = { Text("هزینه ماهانه زندگی") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = { Text("هدف صندوق (اختیاری)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = safe,
                onValueChange = { safe = it },
                label = { Text("دارایی کم‌ریسک و پس‌انداز امن (${currency.labelFa})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bucket_safe_input")
            )
            OutlinedTextField(
                value = risk,
                onValueChange = { risk = it },
                label = { Text("سرمایه قابل ریسک / ترید (${currency.labelFa})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bucket_risk_input")
            )
            OutlinedTextField(
                value = largestAsset,
                onValueChange = { largestAsset = it },
                label = { Text("درصد تمرکز روی بزرگ‌ترین دارایی پرریسک (۰ تا ۱۰۰)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = {
                    onSave(
                        NumberFormatUtils.parseDoubleOrZero(emergency),
                        NumberFormatUtils.parseDoubleOrZero(target),
                        NumberFormatUtils.parseDoubleOrZero(safe),
                        NumberFormatUtils.parseDoubleOrZero(risk),
                        NumberFormatUtils.parseDoubleOrZero(expense),
                        NumberFormatUtils.parseDoubleOrZero(largestAsset)
                    )
                    onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_buckets_button")
            ) {
                Text("ذخیره سبد سرمایه")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreTradeGuardSaveSheet(
    symbol: String,
    checklistScore: Int,
    realTradeLocked: Boolean = false,
    ruleViolations: List<RiskWarning> = emptyList(),
    onNotify: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (symbol: String, mode: TradeMode, emotion: EmotionState, notes: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var sym by remember { mutableStateOf(symbol) }
    var mode by remember { mutableStateOf(TradeMode.PAPER) }
    var emotion by remember { mutableStateOf(EmotionState.CALM) }
    var notes by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetHeader(title = "تأیید نهایی و ثبت در ژورنال", onDismiss = onDismiss)

            if (realTradeLocked) {
                RiskWarningCard(
                    warning = RiskWarning(
                        title = "حالت سخت‌گیرانه: معامله واقعی قفل است",
                        detail = "سقف ضرر روزانه امروز پر شده است. گزینه «واقعی» تا پایان بازه ۲۴ ساعته قفل شده و فقط ثبت «تمرینی» مجاز است.",
                        severity = RiskSeverity.DANGER
                    )
                )
            } else if (checklistScore < 4 || emotion.isRisky) {
                RiskWarningCard(
                    warning = RiskWarning(
                        title = "هشدار انضباط قبل از ورود",
                        detail = "امتیاز چک‌لیست ($checklistScore/۵) یا حالت احساسی شما نشان می‌دهد ریسک تصمیم هیجانی بالاست. پیشنهاد می‌شود ابتدا به‌عنوان «تمرینی» ثبت کنید.",
                        severity = RiskSeverity.CAUTION
                    )
                )
            }
            ruleViolations.forEach { warning ->
                RiskWarningCard(warning = warning)
            }

            OutlinedTextField(
                value = sym,
                onValueChange = { sym = it },
                label = { Text("نماد / دارایی") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text("نوع معامله:", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TradeMode.entries.forEach { m ->
                    val enabled = !(realTradeLocked && m == TradeMode.REAL)
                    FilterChip(
                        selected = mode == m,
                        enabled = enabled,
                        onClick = { mode = m },
                        label = {
                            Text(if (!enabled) "${m.labelFa} (قفل)" else m.labelFa)
                        },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }

            Text("وضعیت احساسی فعلی شما:", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EmotionState.entries.forEach { em ->
                    FilterChip(
                        selected = emotion == em,
                        onClick = { emotion = em },
                        label = { Text(em.labelFa) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("دلیل ورود و برنامه خروج (اختیاری)") },
                trailingIcon = {
                    VoiceDictationButton(
                        contentDescription = "ثبت صوتی یادداشت",
                        onTextRecognized = { spoken ->
                            notes = if (notes.isBlank()) spoken else "$notes $spoken"
                        },
                        onUnavailable = onNotify,
                        modifier = Modifier.testTag("guard_save_voice_button")
                    )
                },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onSave(sym, mode, emotion, notes)
                    onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_save_trade_button")
            ) {
                Text("ثبت در ژورنال معاملات")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddManualTradeSheet(
    profile: CapitalProfile,
    checklistScore: Int,
    realTradeLocked: Boolean = false,
    tradingRules: TradingRules = TradingRules(enabled = false),
    todayTradesCount: Int = 0,
    onNotify: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (
        symbol: String,
        direction: TradeDirection,
        mode: TradeMode,
        portfolioName: String,
        entryPrice: Double,
        stopLoss: Double,
        takeProfit: Double,
        riskAmount: Double,
        riskPercent: Double,
        leverage: Int,
        emotion: EmotionState,
        checklistScore: Int,
        notes: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var symbol by remember { mutableStateOf("BTC/USDT") }
    var direction by remember { mutableStateOf(TradeDirection.LONG) }
    var mode by remember { mutableStateOf(TradeMode.PAPER) }
    var portfolio by remember {
        mutableStateOf(
            if (profile.activePortfolio != "همه") profile.activePortfolio
            else profile.portfolioList.firstOrNull() ?: "اصلی"
        )
    }
    var entry by remember { mutableStateOf("") }
    var stop by remember { mutableStateOf("") }
    var tp by remember { mutableStateOf("") }
    var riskAmount by remember {
        val defaultAmt = if (profile.riskCapital > 0) profile.riskCapital * (profile.defaultRiskPercent / 100.0) else 50.0
        mutableStateOf(NumberFormatUtils.formatInputNumber(defaultAmt))
    }
    var emotion by remember { mutableStateOf(EmotionState.CALM) }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SheetHeader(title = "ثبت معامله جدید", onDismiss = onDismiss)

            val parsedRiskAmt = NumberFormatUtils.parseDoubleOrZero(riskAmount)
            val proposedRiskPct = if (profile.riskCapital > 0.0) {
                (parsedRiskAmt / profile.riskCapital) * 100.0
            } else {
                profile.defaultRiskPercent
            }
            val manualViolations = remember(tradingRules, todayTradesCount, proposedRiskPct) {
                TradingRulesEngine.evaluate(
                    rules = tradingRules,
                    todayTradesCount = todayTradesCount,
                    proposedLeverage = 1,
                    proposedRiskPercent = proposedRiskPct
                )
            }
            manualViolations.forEach { warning ->
                RiskWarningCard(warning = warning)
            }

            OutlinedTextField(
                value = symbol,
                onValueChange = { symbol = it },
                label = { Text("نماد / دارایی") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_symbol_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TradeDirection.entries.forEach { d ->
                    FilterChip(
                        selected = direction == d,
                        onClick = { direction = d },
                        label = { Text(d.labelFa) },
                        modifier = Modifier.height(48.dp)
                    )
                }
                TradeMode.entries.forEach { m ->
                    val enabled = !(realTradeLocked && m == TradeMode.REAL)
                    FilterChip(
                        selected = mode == m,
                        enabled = enabled,
                        onClick = { mode = m },
                        label = { Text(if (!enabled) "${m.labelFa} (قفل)" else m.labelFa) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("سبد:", style = MaterialTheme.typography.labelMedium)
                profile.portfolioList.forEach { p ->
                    FilterChip(
                        selected = portfolio == p,
                        onClick = { portfolio = p },
                        label = { Text(p) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = entry,
                    onValueChange = { entry = it; errorMsg = null },
                    label = { Text("قیمت ورود") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = stop,
                    onValueChange = { stop = it; errorMsg = null },
                    label = { Text("حد ضرر (SL)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = tp,
                    onValueChange = { tp = it },
                    label = { Text("حد سود (TP)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = riskAmount,
                    onValueChange = { riskAmount = it; errorMsg = null },
                    label = { Text("مبلغ ریسک") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EmotionState.entries.forEach { em ->
                    FilterChip(
                        selected = emotion == em,
                        onClick = { emotion = em },
                        label = { Text(em.labelFa) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("یادداشت") },
                trailingIcon = {
                    VoiceDictationButton(
                        contentDescription = "ثبت صوتی یادداشت",
                        onTextRecognized = { spoken ->
                            notes = if (notes.isBlank()) spoken else "$notes $spoken"
                        },
                        onUnavailable = onNotify,
                        modifier = Modifier.testTag("manual_trade_voice_button")
                    )
                },
                singleLine = false,
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Button(
                onClick = {
                    val e = NumberFormatUtils.parseDoubleOrZero(entry)
                    val s = NumberFormatUtils.parseDoubleOrZero(stop)
                    val t = NumberFormatUtils.parseDoubleOrZero(tp)
                    val r = NumberFormatUtils.parseDoubleOrZero(riskAmount)
                    if (e <= 0 || s <= 0 || e == s || r <= 0) {
                        errorMsg = "قیمت ورود، حد ضرر متفاوت و مبلغ ریسک معتبر وارد کنید."
                        return@Button
                    }
                    val riskPct = if (profile.riskCapital > 0) (r / profile.riskCapital) * 100.0 else profile.defaultRiskPercent
                    onSave(symbol, direction, mode, portfolio, e, s, t, r, riskPct, 1, emotion, checklistScore, notes)
                    onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("manual_save_trade_button")
            ) {
                Text("ثبت در ژورنال")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloseTradeSheet(
    trade: TradeEntry,
    onNotify: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onConfirmClose: (exitPrice: Double, notes: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var exitPrice by remember { mutableStateOf(NumberFormatUtils.formatInputNumber(trade.takeProfit.takeIf { it > 0 } ?: trade.entryPrice)) }
    var notes by remember { mutableStateOf(trade.notes) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetHeader(title = "بستن معامله ${trade.symbol}", onDismiss = onDismiss)
            Text(
                text = "قیمت خروج واقعی را وارد کنید تا سود/زیان و بازدهی بر حسب واحد ریسک (R) به‌صورت دقیق ثبت شود.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = exitPrice,
                onValueChange = { exitPrice = it },
                label = { Text("قیمت خروج واقعی") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("close_trade_exit_input")
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("جمع‌بندی و درس این معامله") },
                trailingIcon = {
                    VoiceDictationButton(
                        contentDescription = "ثبت صوتی جمع‌بندی",
                        onTextRecognized = { spoken ->
                            notes = if (notes.isBlank()) spoken else "$notes $spoken"
                        },
                        onUnavailable = onNotify,
                        modifier = Modifier.testTag("close_trade_voice_button")
                    )
                },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    val price = NumberFormatUtils.parseDoubleOrZero(exitPrice)
                    if (price > 0.0) {
                        onConfirmClose(price, notes)
                        onDismiss()
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_close_trade_button")
            ) {
                Text("ثبت نتیجه نهایی")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTradeSheet(
    trade: TradeEntry,
    profile: CapitalProfile,
    onNotify: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onConfirmEdit: (
        symbol: String,
        direction: TradeDirection,
        mode: TradeMode,
        portfolioName: String,
        entryPrice: Double,
        stopLoss: Double,
        takeProfit: Double,
        riskAmount: Double,
        emotion: EmotionState,
        notes: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var symbol by remember { mutableStateOf(trade.symbol) }
    var direction by remember { mutableStateOf(trade.direction) }
    var mode by remember { mutableStateOf(trade.mode) }
    var portfolio by remember { mutableStateOf(trade.portfolioName) }
    var entry by remember { mutableStateOf(NumberFormatUtils.formatInputNumber(trade.entryPrice)) }
    var stop by remember { mutableStateOf(NumberFormatUtils.formatInputNumber(trade.stopLoss)) }
    var tp by remember { mutableStateOf(if (trade.takeProfit > 0) NumberFormatUtils.formatInputNumber(trade.takeProfit) else "") }
    var riskAmount by remember { mutableStateOf(NumberFormatUtils.formatInputNumber(trade.riskAmount)) }
    var emotion by remember { mutableStateOf(trade.emotion) }
    var notes by remember { mutableStateOf(trade.notes) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SheetHeader(title = "ویرایش معامله ${trade.symbol}", onDismiss = onDismiss)

            OutlinedTextField(
                value = symbol,
                onValueChange = { symbol = it },
                label = { Text("نماد / دارایی") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_trade_symbol_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TradeDirection.entries.forEach { d ->
                    FilterChip(
                        selected = direction == d,
                        onClick = { direction = d },
                        label = { Text(d.labelFa) },
                        modifier = Modifier.height(48.dp)
                    )
                }
                TradeMode.entries.forEach { m ->
                    FilterChip(
                        selected = mode == m,
                        onClick = { mode = m },
                        label = { Text(m.labelFa) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("سبد:", style = MaterialTheme.typography.labelMedium)
                profile.portfolioList.forEach { p ->
                    FilterChip(
                        selected = portfolio == p,
                        onClick = { portfolio = p },
                        label = { Text(p) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = entry,
                    onValueChange = { entry = it; errorMsg = null },
                    label = { Text("قیمت ورود") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = stop,
                    onValueChange = { stop = it; errorMsg = null },
                    label = { Text("حد ضرر (SL)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = tp,
                    onValueChange = { tp = it },
                    label = { Text("حد سود (TP)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = riskAmount,
                    onValueChange = { riskAmount = it; errorMsg = null },
                    label = { Text("مبلغ ریسک") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EmotionState.entries.forEach { em ->
                    FilterChip(
                        selected = emotion == em,
                        onClick = { emotion = em },
                        label = { Text(em.labelFa) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("یادداشت") },
                trailingIcon = {
                    VoiceDictationButton(
                        contentDescription = "ثبت صوتی یادداشت",
                        onTextRecognized = { spoken ->
                            notes = if (notes.isBlank()) spoken else "$notes $spoken"
                        },
                        onUnavailable = onNotify,
                        modifier = Modifier.testTag("edit_trade_voice_button")
                    )
                },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Button(
                onClick = {
                    val e = NumberFormatUtils.parseDoubleOrZero(entry)
                    val s = NumberFormatUtils.parseDoubleOrZero(stop)
                    val t = NumberFormatUtils.parseDoubleOrZero(tp)
                    val r = NumberFormatUtils.parseDoubleOrZero(riskAmount)
                    if (e <= 0 || s <= 0 || e == s || r <= 0) {
                        errorMsg = "قیمت ورود، حد ضرر متفاوت و مبلغ ریسک معتبر وارد کنید."
                        return@Button
                    }
                    onConfirmEdit(symbol, direction, mode, portfolio, e, s, t, r, emotion, notes)
                    onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_edit_trade_button")
            ) {
                Text("ذخیره تغییرات")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    profile: CapitalProfile,
    biometricAvailable: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        currency: CurrencyUnit,
        defaultRisk: Double,
        minRR: Double,
        dailyLossLimit: Double,
        weeklyLossLimit: Double,
        strictModeEnabled: Boolean,
        biometricLockEnabled: Boolean,
        themeMode: ThemeMode
    ) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    onScheduleWeeklyReminder: () -> Unit,
    dailyJournalReminderEnabled: Boolean = false,
    onToggleDailyJournalReminder: (Boolean) -> Unit = {},
    onEnablePin: (String) -> Unit,
    onDisablePin: () -> Unit,
    userEmail: String? = null,
    syncStatus: CloudSyncStatus = CloudSyncStatus.IDLE,
    lastSyncedAtMs: Long? = null,
    onSyncNow: () -> Unit = {},
    onOpenPayment: () -> Unit = {},
    onOpenExchange: () -> Unit = {},
    onOpenAccountSecurity: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onClearAll: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = LocalShieldColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var currency by remember { mutableStateOf(CurrencyUnit.fromCode(profile.currencyCode)) }
    var defaultRisk by remember { mutableStateOf(NumberFormatUtils.formatInputNumber(profile.defaultRiskPercent)) }
    var minRR by remember { mutableStateOf(NumberFormatUtils.formatInputNumber(profile.minRiskReward)) }
    var dailyLimit by remember { mutableStateOf(NumberFormatUtils.formatInputNumber(profile.dailyLossLimitPercent)) }
    var weeklyLimit by remember { mutableStateOf(NumberFormatUtils.formatInputNumber(profile.weeklyLossLimitPercent)) }
    var strictMode by remember { mutableStateOf(profile.strictModeEnabled) }
    var biometricEnabled by remember { mutableStateOf(profile.biometricLockEnabled) }
    var themeMode by remember {
        mutableStateOf(ThemeMode.entries.firstOrNull { it.name == profile.themeModeName } ?: ThemeMode.SYSTEM)
    }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showPrivacySheet by remember { mutableStateOf(false) }
    var showDiagnosticsDialog by remember { mutableStateOf(false) }
    var diagnosticsText by remember { mutableStateOf("") }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var newPinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var pinSetupError by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    var priceAlertSettings by remember { mutableStateOf(PriceAlertNotifier.loadSettings(context)) }
    var widgetAssets by remember { mutableStateOf(ShieldWidgetUpdater.getSelectedAssets(context)) }
    var widgetFeedback by remember { mutableStateOf<String?>(null) }
    val is2faEnabled = remember { TotpSecurityHelper.is2faEnabled(context) }
    var priceAlertTesting by remember { mutableStateOf(false) }
    var priceAlertFeedback by remember { mutableStateOf<String?>(null) }
    val priceNotifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val updated = priceAlertSettings.copy(enabled = true)
            priceAlertSettings = updated
            PriceAlertNotifier.saveSettings(context, updated)
            priceAlertFeedback = "اعلان زنده قیمت‌ها فعال شد."
        } else {
            priceAlertFeedback = "برای دریافت نوتیف قیمت‌ها، مجوز اعلان را فعال کنید."
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetHeader(title = "تنظیمات و ایمنی مالی", onDismiss = onDismiss)

            // Upgraded Visual Light / Dark / System Theme Picker
            Text("پوسته و ظاهر برنامه:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val modes = listOf(
                    Triple(ThemeMode.LIGHT, "روشن", Pair(Color(0xFFF3F6F9), Color(0xFFFFFFFF))),
                    Triple(ThemeMode.DARK, "تیره", Pair(Color(0xFF0E1317), Color(0xFF171E24))),
                    Triple(ThemeMode.SYSTEM, "سیستم", Pair(Color(0xFFE3E8EC), Color(0xFF1E2D38)))
                )
                modes.forEach { (mode, label, colors) ->
                    val selected = themeMode == mode
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { themeMode = mode }
                            .testTag("settings_theme_${mode.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.first)
                                    .padding(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(14.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(colors.second)
                                    )
                                }
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Live Price Notification Settings Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_price_alerts_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "اعلان خودکار قیمت‌ها",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "ارسال نوتیف طلا، دلار و رمزارزهای انتخابی شما",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = priceAlertSettings.enabled,
                            onCheckedChange = { wantOn ->
                                if (wantOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !ShieldNotifier.hasNotificationPermission(context)
                                ) {
                                    priceNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    val updated = priceAlertSettings.copy(enabled = wantOn)
                                    priceAlertSettings = updated
                                    PriceAlertNotifier.saveSettings(context, updated)
                                    priceAlertFeedback = if (wantOn) "اعلان دوره‌ای قیمت‌ها فعال شد." else "اعلان قیمت‌ها خاموش شد."
                                }
                            },
                            modifier = Modifier.testTag("settings_price_alerts_switch")
                        )
                    }

                    Text(
                        text = "انتخاب دارایی‌ها:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PriceAlertAsset.entries.forEach { asset ->
                            val isSelected = asset in priceAlertSettings.selectedAssets
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    val next = priceAlertSettings.selectedAssets.toMutableSet()
                                    if (isSelected && next.size > 1) {
                                        next.remove(asset)
                                    } else {
                                        next.add(asset)
                                    }
                                    val updated = priceAlertSettings.copy(selectedAssets = next)
                                    priceAlertSettings = updated
                                    PriceAlertNotifier.saveSettings(context, updated)
                                },
                                label = { Text(asset.shortFa) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("price_alert_asset_${asset.code.lowercase()}")
                            )
                        }
                    }

                    Text(
                        text = "فاصله زمانی ارسال:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PriceAlertNotifier.INTERVAL_OPTIONS.forEach { hours ->
                            FilterChip(
                                selected = priceAlertSettings.intervalHours == hours,
                                onClick = {
                                    val updated = priceAlertSettings.copy(intervalHours = hours)
                                    priceAlertSettings = updated
                                    PriceAlertNotifier.saveSettings(context, updated)
                                },
                                label = { Text("هر $hours ساعت") },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }

                    OutlinedButton(
                        enabled = !priceAlertTesting,
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !ShieldNotifier.hasNotificationPermission(context)
                            ) {
                                priceNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                return@OutlinedButton
                            }
                            scope.launch {
                                priceAlertTesting = true
                                priceAlertFeedback = null
                                PriceAlertNotifier.fetchAndShowNow(context)
                                    .onSuccess {
                                        priceAlertFeedback = "اعلان زنده قیمت‌ها ارسال شد."
                                    }
                                    .onFailure { err ->
                                        priceAlertFeedback = err.localizedMessage ?: "ارسال اعلان ناموفق بود."
                                    }
                                priceAlertTesting = false
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_test_price_alert_button")
                    ) {
                        if (priceAlertTesting) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text("ارسال اعلان قیمت الان (تست)")
                    }

                    priceAlertFeedback?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Home Screen Live Price Preview Widget Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_widget_preview_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "پیش‌نمایش قیمت روی صفحه گوشی (ویجت)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "تا ۳ دارایی را انتخاب کنید تا قیمت لحظه‌ای آن‌ها روی صفحه اصلی گوشی نمایش داده شود:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PriceAlertAsset.entries.forEach { asset ->
                            val selected = asset in widgetAssets
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val next = widgetAssets.toMutableSet()
                                    if (selected && next.size > 1) {
                                        next.remove(asset)
                                    } else if (!selected) {
                                        if (next.size >= 3) {
                                            next.remove(next.first())
                                        }
                                        next.add(asset)
                                    }
                                    widgetAssets = next
                                    ShieldWidgetUpdater.setSelectedAssets(context, next)
                                    widgetFeedback = "دارایی‌های ویجت ذخیره و به‌روزرسانی شد."
                                },
                                label = { Text(asset.shortFa) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("widget_asset_${asset.code.lowercase()}")
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val pinned = ShieldWidgetUpdater.requestPinWidget(context)
                            widgetFeedback = if (pinned) {
                                "پنجره افزودن ویجت ریسکو به صفحه اصلی گوشی باز شد."
                            } else {
                                "برای افزودن ویجت، صفحه اصلی گوشی را نگه دارید و ویجت «ریسکو» را اضافه کنید."
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_pin_widget_button")
                    ) {
                        Text("افزودن ویجت قیمت به صفحه گوشی")
                    }
                    widgetFeedback?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Optional 2-Step Verification (2FA) Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_2fa_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "امنیت دو مرحله‌ای (۲FA)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (is2faEnabled) "فعال — محافظت‌شده با Google Authenticator"
                            else "اختیاری — برای امنیت بیشتر در بخش حساب کاربری فعال کنید",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (is2faEnabled) semantic.profit else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = onOpenAccountSecurity,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("settings_manage_2fa_button")
                    ) {
                        Text(if (is2faEnabled) "مدیریت" else "فعال‌سازی")
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = defaultRisk,
                    onValueChange = { defaultRisk = it },
                    label = { Text("ریسک پیش‌فرض (%)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = minRR,
                    onValueChange = { minRR = it },
                    label = { Text("حداقل R:R") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = dailyLimit,
                    onValueChange = { dailyLimit = it },
                    label = { Text("سقف ضرر روزانه (%)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = weeklyLimit,
                    onValueChange = { weeklyLimit = it },
                    label = { Text("سقف ضرر هفتگی (%)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            // Strict Mode Switch
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "حالت سخت‌گیرانه (Strict Mode)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "اگر ضرر روزانه به سقف برسد، ثبت معامله واقعی امروز قفل می‌شود (تمرینی مجاز است).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = strictMode,
                        onCheckedChange = { strictMode = it },
                        modifier = Modifier.testTag("strict_mode_switch")
                    )
                }
            }

            // Biometric Switch
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "باز کردن قفل با اثر انگشت / چهره",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = when {
                                !biometricAvailable -> "سخت‌افزار بیومتریک در این دستگاه فعال نیست."
                                !profile.pinLockEnabled -> "ابتدا قفل پین‌کد ۴ رقمی را پایین فعال کنید."
                                else -> "برای ورود سریع در کنار پین‌کد ۴ رقمی استفاده می‌شود."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = biometricEnabled && profile.pinLockEnabled && biometricAvailable,
                        onCheckedChange = { biometricEnabled = it },
                        enabled = biometricAvailable && profile.pinLockEnabled,
                        modifier = Modifier.testTag("biometric_lock_switch")
                    )
                }
            }

            Button(
                onClick = {
                    onSave(
                        currency,
                        NumberFormatUtils.parseDoubleOrZero(defaultRisk).takeIf { it > 0 } ?: 1.0,
                        NumberFormatUtils.parseDoubleOrZero(minRR).takeIf { it > 0 } ?: 1.5,
                        NumberFormatUtils.parseDoubleOrZero(dailyLimit).takeIf { it > 0 } ?: 3.0,
                        NumberFormatUtils.parseDoubleOrZero(weeklyLimit).takeIf { it > 0 } ?: 6.0,
                        strictMode,
                        biometricEnabled && profile.pinLockEnabled && biometricAvailable,
                        themeMode
                    )
                    onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_settings_button")
            ) {
                Text("ذخیره تنظیمات")
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Backup & Export section
            Text("پشتیبان‌گیری و خروجی اکسل:", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onExportJson,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_json_button")
                ) {
                    Text("بکاپ JSON")
                }
                OutlinedButton(
                    onClick = onImportJson,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("import_json_button")
                ) {
                    Text("بازیابی")
                }
                OutlinedButton(
                    onClick = onExportCsv,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_csv_button")
                ) {
                    Text("خروجی CSV")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onExportPdf,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_pdf_button")
                ) {
                    Text("گزارش PDF")
                }
                OutlinedButton(
                    onClick = onScheduleWeeklyReminder,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("weekly_reminder_button")
                ) {
                    Text("یادآور هفتگی")
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "یادآور روزانه ژورنال (ساعت ۲۱:۰۰)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "هر شب برای ثبت معاملات و احساسات یادآوری می‌شود",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = dailyJournalReminderEnabled,
                        onCheckedChange = onToggleDailyJournalReminder,
                        modifier = Modifier.testTag("daily_journal_reminder_switch")
                    )
                }
            }

            // Optional 4-digit PIN lock
            Text("امنیت و قفل برنامه:", style = MaterialTheme.typography.labelLarge)
            if (profile.pinLockEnabled) {
                OutlinedButton(
                    onClick = onDisablePin,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("disable_pin_button")
                ) {
                    Text("غیرفعال کردن قفل پین‌کد ۴ رقمی")
                }
            } else {
                OutlinedButton(
                    onClick = {
                        newPinInput = ""
                        confirmPinInput = ""
                        pinSetupError = null
                        showPinSetupDialog = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("enable_pin_button")
                ) {
                    Text("فعال کردن قفل پین‌کد ۴ رقمی")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = semantic.gold,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.disclaimer_full),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Cloud Sync Card (Firebase Firestore)
            if (!userEmail.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (syncStatus == CloudSyncStatus.SYNCED) RiscoIcons.CloudDone
                                else RiscoIcons.CloudSync,
                                contentDescription = null,
                                tint = when (syncStatus) {
                                    CloudSyncStatus.SYNCED -> semantic.profit
                                    CloudSyncStatus.ERROR -> semantic.risk
                                    else -> MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "همگام‌سازی ابری (${syncStatus.labelFa})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (lastSyncedAtMs != null) {
                                        "آخرین همگام‌سازی: ${NumberFormatUtils.formatTime(lastSyncedAtMs)}"
                                    } else {
                                        "پشتیبان خصوصی سبد، معاملات و قوانین (بدون رمز عبور)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(
                            onClick = onSyncNow,
                            enabled = syncStatus != CloudSyncStatus.SYNCING,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("settings_cloud_sync_button")
                        ) {
                            Text(if (syncStatus == CloudSyncStatus.SYNCING) "در حال ارسال..." else "همگام‌سازی")
                        }
                    }
                }
            }

            if (!userEmail.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = RiscoIcons.AlternateEmail,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "حساب تأییدشده و ذخیره‌شده (ورود خودکار)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.profit
                                )
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Text(
                                    text = "دیگر برای ورود درخواست نمی‌شود.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(
                            onClick = { showSignOutConfirm = true },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("settings_sign_out_button")
                        ) {
                            Icon(
                                imageVector = RiscoIcons.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("خروج")
                        }
                    }
                }
            }

            Button(
                onClick = onOpenPayment,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_open_payment_button")
            ) {
                Icon(
                    imageVector = RiscoIcons.WorkspacePremium,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("فعال‌سازی اشتراک تخصصی (Pro)")
            }

            OutlinedButton(
                onClick = onOpenExchange,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_open_exchange_button")
            ) {
                Icon(
                    imageVector = RiscoIcons.Security,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("تنظیمات اتصال صرافی (API شخصی)")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showPrivacySheet = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("settings_privacy_policy_button")
                ) {
                    Icon(
                        imageVector = RiscoIcons.Policy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("قوانین و حریم خصوصی")
                }
                OutlinedButton(
                    onClick = {
                        diagnosticsText = AppDiagnosticsLogger.readLogs(context)
                        showDiagnosticsDialog = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("settings_diagnostics_button")
                ) {
                    Icon(
                        imageVector = RiscoIcons.BugReport,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("گزارش خطاها")
                }
            }

            OutlinedButton(
                onClick = { showClearConfirm = true },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.risk),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = RiscoIcons.DeleteForever,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("پاک‌سازی کامل داده‌های محلی")
            }
        }
    }

    if (showPinSetupDialog) {
        AlertDialog(
            onDismissRequest = { showPinSetupDialog = false },
            title = { Text("تنظیم پین‌کد ۴ رقمی") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "پین‌کد به‌صورت رمزنگاری‌شده فقط روی گوشی شما ذخیره می‌شود. در صورت فراموشی، برای بازنشانی باید حافظه برنامه را پاک کنید.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = newPinInput,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPinInput = it },
                        label = { Text("پین‌کد جدید (۴ رقم)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPinInput,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) confirmPinInput = it },
                        label = { Text("تکرار پین‌کد") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinSetupError != null) {
                        Text(pinSetupError!!, color = semantic.risk, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        newPinInput.length != 4 -> pinSetupError = "لطفاً دقیقاً ۴ رقم وارد کنید."
                        newPinInput != confirmPinInput -> pinSetupError = "پین‌کد و تکرار آن یکسان نیستند."
                        else -> {
                            onEnablePin(newPinInput)
                            showPinSetupDialog = false
                        }
                    }
                }) {
                    Text("فعال‌سازی")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinSetupDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("پاک‌سازی تمام اطلاعات؟") },
            text = { Text("سبد سرمایه و کل معاملات ذخیره‌شده روی گوشی شما حذف خواهند شد.") },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    onClearAll()
                    onDismiss()
                }) {
                    Text("حذف همه", color = semantic.risk)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("انصراف")
                }
            }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("خروج از حساب گوگل؟") },
            text = {
                Text("با خروج از حساب، نشست ذخیره‌شده روی این دستگاه پاک می‌شود و برای ورود بعدی باید دوباره با حساب گوگل تأیید هویت کنید.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        onDismiss()
                        onSignOut()
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text("خروج از حساب", color = semantic.risk)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSignOutConfirm = false },
                    modifier = Modifier.testTag("cancel_sign_out_button")
                ) {
                    Text("انصراف")
                }
            }
        )
    }

    if (showPrivacySheet) {
        PrivacyPolicySheet(onDismiss = { showPrivacySheet = false })
    }

    if (showDiagnosticsDialog) {
        AlertDialog(
            onDismissRequest = { showDiagnosticsDialog = false },
            title = { Text("گزارش خطاهای فنی (محلی)") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (diagnosticsText.isBlank()) {
                            "هیچ خطا یا کرشی روی این دستگاه ثبت نشده است."
                        } else {
                            diagnosticsText
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                if (diagnosticsText.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "گزارش خطای برنامه ریسکو")
                                putExtra(Intent.EXTRA_TEXT, diagnosticsText)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(sendIntent, "ارسال گزارش خطا"))
                            }
                        }) {
                            Text("ارسال")
                        }
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString(diagnosticsText))
                            showDiagnosticsDialog = false
                        }) {
                            Text("کپی")
                        }
                    }
                } else {
                    TextButton(onClick = { showDiagnosticsDialog = false }) {
                        Text("بستن")
                    }
                }
            },
            dismissButton = {
                if (diagnosticsText.isNotBlank()) {
                    TextButton(onClick = {
                        AppDiagnosticsLogger.clearLogs(context)
                        diagnosticsText = ""
                        showDiagnosticsDialog = false
                    }) {
                        Text("پاک کردن", color = semantic.risk)
                    }
                }
            }
        )
    }
}

@Composable
private fun SheetHeader(title: String, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        IconButton(onClick = onDismiss) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.cd_close_dialog)
            )
        }
    }
}
