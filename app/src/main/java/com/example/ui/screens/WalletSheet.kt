package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CryptoDepositNetwork
import com.example.data.CryptoWalletConfig
import com.example.data.CurrencyUnit
import com.example.data.RiscoWalletBalance
import com.example.data.WalletCurrency
import com.example.data.WalletRequestStatus
import com.example.data.WalletRequestType
import com.example.data.WalletTransactionRequest
import com.example.domain.NumberFormatUtils
import com.example.domain.PersianDateUtils
import com.example.domain.RiskSeverity
import com.example.ui.components.LtrMonoText
import com.example.ui.components.QrCodeImage
import com.example.ui.components.RiskStatusPill
import com.example.ui.theme.LocalShieldColors
import com.example.ui.theme.RiscoIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletSheet(
    walletBalance: RiscoWalletBalance,
    myRequests: List<WalletTransactionRequest>,
    ownerRequests: List<WalletTransactionRequest>,
    cryptoWalletConfig: CryptoWalletConfig = CryptoWalletConfig(),
    isOwnerAccount: Boolean,
    isBusy: Boolean,
    onSubmitRequest: (
        type: WalletRequestType,
        currency: WalletCurrency,
        amount: Double,
        trackingOrDestination: String,
        onSuccess: (trackingCode: String) -> Unit
    ) -> Unit,
    onSaveCryptoWalletConfig: (CryptoWalletConfig) -> Unit = {},
    onRefreshOwnerRequests: () -> Unit,
    onApproveRequest: (WalletTransactionRequest) -> Unit,
    onRejectRequest: (WalletTransactionRequest) -> Unit,
    onOpenExchange: () -> Unit,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalShieldColors.current
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedType by remember { mutableStateOf(WalletRequestType.DEPOSIT) }
    var selectedCurrency by remember { mutableStateOf(WalletCurrency.TOMAN) }
    var useCryptoDeposit by remember { mutableStateOf(false) }
    var selectedCryptoNetwork by remember { mutableStateOf(CryptoDepositNetwork.BNB_BEP20) }
    var amountText by remember { mutableStateOf("") }
    var trackingOrDestText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var lastTrackingCode by remember { mutableStateOf<String?>(null) }
    var ownerSearchQuery by remember { mutableStateOf("") }
    var editBnbAddr by remember(cryptoWalletConfig.bnbBep20Address) { mutableStateOf(cryptoWalletConfig.bnbBep20Address) }
    var editUsdtBepAddr by remember(cryptoWalletConfig.usdtBep20Address) { mutableStateOf(cryptoWalletConfig.usdtBep20Address) }
    var editUsdtTrcAddr by remember(cryptoWalletConfig.usdtTrc20Address) { mutableStateOf(cryptoWalletConfig.usdtTrc20Address) }
    var editBtcAddr by remember(cryptoWalletConfig.btcAddress) { mutableStateOf(cryptoWalletConfig.btcAddress) }

    LaunchedEffect(isOwnerAccount) {
        if (isOwnerAccount) {
            onRefreshOwnerRequests()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "کیف پول و حساب معاملات ریسکو",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "نیازی به درگاه نیست • پس از تأیید مدیر شارژ می‌شود",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("wallet_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.cd_close_dialog)
                    )
                }
            }

            // Live verified balance card (from Risco's own backend API)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wallet_balance_card")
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
                            text = "موجودی تأییدشده کیف پول",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        RiskStatusPill(
                            label = "سرور ریسکو",
                            severity = RiskSeverity.SAFE
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "تومان",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LtrMonoText(
                                text = NumberFormatUtils.formatDecimal(walletBalance.balanceToman, 0),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "دلار (USD)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LtrMonoText(
                                text = NumberFormatUtils.formatCurrency(walletBalance.balanceUsd, CurrencyUnit.USD),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Simple 2-button toggle: Deposit / Withdraw
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val depositSelected = selectedType == WalletRequestType.DEPOSIT
                Button(
                    onClick = {
                        selectedType = WalletRequestType.DEPOSIT
                        errorMsg = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (depositSelected) semantic.profit else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (depositSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("wallet_tab_deposit")
                ) {
                    Text("واریز", fontWeight = FontWeight.Bold)
                }

                val withdrawSelected = selectedType == WalletRequestType.WITHDRAW
                Button(
                    onClick = {
                        selectedType = WalletRequestType.WITHDRAW
                        errorMsg = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (withdrawSelected) semantic.risk else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (withdrawSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("wallet_tab_withdraw")
                ) {
                    Text("برداشت", fontWeight = FontWeight.Bold)
                }
            }

            // Currency selector chips
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WalletCurrency.entries.forEach { curr ->
                    FilterChip(
                        selected = selectedCurrency == curr,
                        onClick = {
                            selectedCurrency = curr
                            errorMsg = null
                        },
                        label = { Text(curr.labelFa) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("wallet_currency_${curr.code.lowercase()}")
                    )
                }
            }

            // Deposit method selector: Card-to-card (owner approval) OR Crypto Wallet QR (BNB BEP-20 / USDT / BTC)
            if (selectedType == WalletRequestType.DEPOSIT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !useCryptoDeposit,
                        onClick = { useCryptoDeposit = false },
                        label = { Text("کارت‌به‌کارت (تأیید مدیر)") },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("wallet_deposit_method_card")
                    )
                    FilterChip(
                        selected = useCryptoDeposit,
                        onClick = {
                            useCryptoDeposit = true
                            selectedCurrency = WalletCurrency.USD
                        },
                        label = { Text("ولت رمزارز و QR") },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("wallet_deposit_method_crypto")
                    )
                }

                if (!useCryptoDeposit) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "حساب مستقیم ریسکو • $OWNER_ACCOUNT_HOLDER",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LtrMonoText(
                                    text = OWNER_CARD_FORMATTED,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            TextButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(OWNER_CARD_RAW))
                                    onNotify("شماره کارت کپی شد.")
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("wallet_copy_card_button")
                            ) {
                                Icon(
                                    imageVector = RiscoIcons.ContentCopy,
                                    contentDescription = "کپی شماره کارت",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("کپی")
                            }
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wallet_crypto_qr_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "انتخاب شبکه واریز رمزارز",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CryptoDepositNetwork.entries.take(2).forEach { net ->
                                    FilterChip(
                                        selected = selectedCryptoNetwork == net,
                                        onClick = { selectedCryptoNetwork = net },
                                        label = { Text(net.shortLabel) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("wallet_network_${net.code.lowercase()}")
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CryptoDepositNetwork.entries.drop(2).forEach { net ->
                                    FilterChip(
                                        selected = selectedCryptoNetwork == net,
                                        onClick = { selectedCryptoNetwork = net },
                                        label = { Text(net.shortLabel) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("wallet_network_${net.code.lowercase()}")
                                    )
                                }
                            }

                            val walletAddress = selectedCryptoNetwork.addressFrom(cryptoWalletConfig)
                            if (walletAddress.isNotBlank()) {
                                QrCodeImage(
                                    content = walletAddress,
                                    contentDescription = "کد QR واریز ${selectedCryptoNetwork.labelFa}",
                                    size = 184.dp,
                                    modifier = Modifier.testTag("wallet_crypto_qr_image")
                                )
                                LtrMonoText(
                                    text = walletAddress,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                TextButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(walletAddress))
                                        onNotify("آدرس ${selectedCryptoNetwork.shortLabel} کپی شد.")
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("wallet_copy_crypto_address_button")
                                ) {
                                    Icon(
                                        imageVector = RiscoIcons.ContentCopy,
                                        contentDescription = "کپی آدرس ولت",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("کپی آدرس ولت")
                                }
                                Text(
                                    text = "لطفاً فقط روی شبکه ${selectedCryptoNetwork.labelFa} ارسال کنید و سپس هش تراکنش (TxID) را در کادر پایین ثبت نمایید.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.caution
                                )
                            } else {
                                Text(
                                    text = "آدرس ولت ${selectedCryptoNetwork.labelFa} هنوز توسط مدیر ثبت نشده است. پس از ثبت آدرس در پنل مدیر، QR کد اینجا نمایش داده می‌شود.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Amount input
            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    errorMsg = null
                },
                label = {
                    Text(
                        if (selectedType == WalletRequestType.DEPOSIT)
                            "مبلغ واریز (${selectedCurrency.labelFa})"
                        else
                            "مبلغ برداشت (${selectedCurrency.labelFa})"
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wallet_amount_input")
            )

            // One-tap quick amount chips for faster deposit/withdraw
            val quickPresets = remember(selectedCurrency) {
                if (selectedCurrency == WalletCurrency.TOMAN) {
                    listOf(
                        "500000" to "۵۰۰ هزار",
                        "2000000" to "۲ میلیون",
                        "5000000" to "۵ میلیون"
                    )
                } else {
                    listOf(
                        "50" to "$50",
                        "100" to "$100",
                        "500" to "$500"
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickPresets.forEach { (rawValue, label) ->
                    FilterChip(
                        selected = amountText.trim() == rawValue,
                        onClick = {
                            amountText = rawValue
                            errorMsg = null
                        },
                        label = { Text(label) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("wallet_quick_amount_$rawValue")
                    )
                }
            }

            // Tracking code (deposit) or destination card/Sheba (withdraw)
            OutlinedTextField(
                value = trackingOrDestText,
                onValueChange = {
                    trackingOrDestText = it
                    errorMsg = null
                },
                label = {
                    Text(
                        if (selectedType == WalletRequestType.DEPOSIT)
                            "کد پیگیری بانکی یا شماره ارجاع"
                        else
                            "شماره کارت، شبا یا آدرس مقصد"
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(
                        if (selectedType == WalletRequestType.DEPOSIT)
                            "wallet_tracking_input"
                        else
                            "wallet_destination_input"
                    )
            )

            errorMsg?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.risk
                )
            }

            Button(
                enabled = !isBusy,
                onClick = {
                    val amount = NumberFormatUtils.parseDoubleOrZero(amountText)
                    if (amount <= 0.0) {
                        errorMsg = "لطفاً مبلغ معتبر وارد کنید."
                        return@Button
                    }
                    if (selectedType == WalletRequestType.WITHDRAW) {
                        val avail = if (selectedCurrency == WalletCurrency.USD) {
                            walletBalance.balanceUsd
                        } else {
                            walletBalance.balanceToman
                        }
                        if (amount > avail + 1e-6) {
                            errorMsg = "مبلغ برداشت بیشتر از موجودی کیف پول ریسکو است."
                            return@Button
                        }
                    }
                    val trimmedDest = trackingOrDestText.trim()
                    if (trimmedDest.isEmpty()) {
                        errorMsg = if (selectedType == WalletRequestType.DEPOSIT) {
                            "لطفاً کد پیگیری واریز را وارد کنید."
                        } else {
                            "لطفاً شماره کارت یا شبا مقصد را وارد کنید."
                        }
                        return@Button
                    }
                    if (selectedType == WalletRequestType.WITHDRAW) {
                        val destError = validateWithdrawDestination(trimmedDest, selectedCurrency)
                        if (destError != null) {
                            errorMsg = destError
                            return@Button
                        }
                    }
                    val normalizedPayload = if (selectedType == WalletRequestType.WITHDRAW) {
                        normalizeDestinationText(trimmedDest)
                    } else {
                        trimmedDest
                    }
                    onSubmitRequest(
                        selectedType,
                        selectedCurrency,
                        amount,
                        normalizedPayload
                    ) { trackingCode ->
                        lastTrackingCode = trackingCode
                        amountText = ""
                        trackingOrDestText = ""
                        errorMsg = null
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("wallet_submit_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    if (selectedType == WalletRequestType.DEPOSIT)
                        "ثبت درخواست واریز در ریسکو"
                    else
                        "ثبت درخواست برداشت از ریسکو"
                )
            }

            // Receipt card with generated tracking code immediately after submission
            lastTrackingCode?.let { code ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = semantic.profitContainer.copy(alpha = 0.55f)
                    ),
                    border = BorderStroke(1.dp, semantic.profit.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wallet_receipt_card")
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
                            Text(
                                text = "درخواست با موفقیت ثبت شد",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = semantic.profit
                            )
                            IconButton(
                                onClick = { lastTrackingCode = null }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "بستن رسید",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "کد رهگیری ریسکو:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LtrMonoText(
                                    text = code,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            TextButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(code))
                                    onNotify("کد رهگیری $code کپی شد.")
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("wallet_copy_receipt_code_button")
                            ) {
                                Icon(
                                    imageVector = RiscoIcons.ContentCopy,
                                    contentDescription = "کپی کد رهگیری",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("کپی کد")
                            }
                        }
                        Text(
                            text = "این کد را برای پیگیری سریع‌تر نزد خود نگه دارید.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // My recent requests inside Risco
            if (myRequests.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "تراکنش‌های اخیر من",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                myRequests.take(6).forEach { req ->
                    WalletRequestRow(
                        req = req,
                        onCopyTrackingCode = { code ->
                            clipboard.setText(AnnotatedString(code))
                            onNotify("کد رهگیری $code کپی شد.")
                        }
                    )
                }
            }

            // Owner-only approval panel (visible ONLY to verified owner)
            if (isOwnerAccount) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val pendingCount = remember(ownerRequests) {
                    ownerRequests.count { it.status == WalletRequestStatus.PENDING }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "مدیریت درخواست‌های واریز و برداشت",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (pendingCount > 0) {
                            RiskStatusPill(
                                label = "$pendingCount در انتظار",
                                severity = RiskSeverity.CAUTION
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefreshOwnerRequests,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("wallet_owner_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "به‌روزرسانی درخواست‌ها"
                        )
                    }
                }
                if (ownerRequests.isNotEmpty()) {
                    OutlinedTextField(
                        value = ownerSearchQuery,
                        onValueChange = { ownerSearchQuery = it },
                        label = { Text("جستجو با کد رهگیری یا ایمیل") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wallet_owner_search_input")
                    )
                }
                val filteredOwnerRequests = remember(ownerRequests, ownerSearchQuery) {
                    val q = ownerSearchQuery.trim()
                    if (q.isEmpty()) ownerRequests
                    else ownerRequests.filter { req ->
                        req.displayTrackingCode.contains(q, ignoreCase = true) ||
                            req.email.contains(q, ignoreCase = true) ||
                            req.trackingOrDestination.contains(q, ignoreCase = true)
                    }
                }
                if (filteredOwnerRequests.isEmpty()) {
                    Text(
                        text = if (ownerRequests.isEmpty()) "هنوز درخواستی ثبت نشده است."
                        else "درخواستی با این کد رهگیری پیدا نشد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    filteredOwnerRequests.take(15).forEach { req ->
                        WalletOwnerRequestCard(
                            req = req,
                            isBusy = isBusy,
                            onCopyDestination = { value ->
                                clipboard.setText(AnnotatedString(value))
                                val msg = if (req.type == WalletRequestType.WITHDRAW) {
                                    "شماره حساب/کارت مقصد کپی شد."
                                } else {
                                    "کد پیگیری بانکی کپی شد."
                                }
                                onNotify(msg)
                            },
                            onApprove = { onApproveRequest(req) },
                            onReject = { onRejectRequest(req) }
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wallet_owner_crypto_editor")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "تنظیم آدرس ولت و QR کد (ویژه مالک)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = editBnbAddr,
                            onValueChange = { editBnbAddr = it },
                            label = { Text("آدرس BNB (BEP-20)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = editUsdtBepAddr,
                            onValueChange = { editUsdtBepAddr = it },
                            label = { Text("آدرس USDT (BEP-20)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = editUsdtTrcAddr,
                            onValueChange = { editUsdtTrcAddr = it },
                            label = { Text("آدرس USDT (TRC-20)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = editBtcAddr,
                            onValueChange = { editBtcAddr = it },
                            label = { Text("آدرس BTC (بیت‌کوین)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            enabled = !isBusy,
                            onClick = {
                                onSaveCryptoWalletConfig(
                                    CryptoWalletConfig(
                                        bnbBep20Address = editBnbAddr.trim(),
                                        usdtBep20Address = editUsdtBepAddr.trim(),
                                        usdtTrc20Address = editUsdtTrcAddr.trim(),
                                        btcAddress = editBtcAddr.trim()
                                    )
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("wallet_owner_save_crypto_button")
                        ) {
                            Text("ذخیره آدرس ولت‌ها و ساخت QR کد")
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onOpenExchange()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("wallet_open_private_server_button")
            ) {
                Icon(
                    imageVector = RiscoIcons.TrendingUp,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("ورود به معاملات ریسکو (کمیسیون ۰.۵٪)")
            }
        }
    }
}

@Composable
private fun WalletRequestRow(
    req: WalletTransactionRequest,
    onCopyTrackingCode: (String) -> Unit
) {
    val semantic = LocalShieldColors.current
    val formattedAmount = if (req.currency == WalletCurrency.USD) {
        NumberFormatUtils.formatCurrency(req.amount, CurrencyUnit.USD)
    } else {
        "${NumberFormatUtils.formatDecimal(req.amount, 0)} تومان"
    }
    val severity = when (req.status) {
        WalletRequestStatus.APPROVED -> RiskSeverity.SAFE
        WalletRequestStatus.REJECTED -> RiskSeverity.DANGER
        WalletRequestStatus.PENDING -> RiskSeverity.CAUTION
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "${req.type.labelFa} • $formattedAmount",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (req.type == WalletRequestType.DEPOSIT) semantic.profit else semantic.risk
                )
                Text(
                    text = "کد رهگیری: ${req.displayTrackingCode}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = buildString {
                        append(req.trackingOrDestination)
                        if (req.createdAtMs > 0L) {
                            append(" • ")
                            append(PersianDateUtils.formatDateOnlyShamsi(req.createdAtMs))
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                RiskStatusPill(
                    label = req.status.labelFa,
                    severity = severity
                )
                IconButton(
                    onClick = { onCopyTrackingCode(req.displayTrackingCode) },
                    modifier = Modifier.testTag("wallet_row_copy_code_${req.requestId}")
                ) {
                    Icon(
                        imageVector = RiscoIcons.ContentCopy,
                        contentDescription = "کپی کد رهگیری",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun WalletOwnerRequestCard(
    req: WalletTransactionRequest,
    isBusy: Boolean,
    onCopyDestination: (String) -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val semantic = LocalShieldColors.current
    val formattedAmount = if (req.currency == WalletCurrency.USD) {
        NumberFormatUtils.formatCurrency(req.amount, CurrencyUnit.USD)
    } else {
        "${NumberFormatUtils.formatDecimal(req.amount, 0)} تومان"
    }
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
                Text(
                    text = "${req.type.labelFa} $formattedAmount",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                RiskStatusPill(
                    label = req.status.labelFa,
                    severity = when (req.status) {
                        WalletRequestStatus.APPROVED -> RiskSeverity.SAFE
                        WalletRequestStatus.REJECTED -> RiskSeverity.DANGER
                        WalletRequestStatus.PENDING -> RiskSeverity.CAUTION
                    }
                )
            }
            Text(
                text = "کد رهگیری ریسکو: ${req.displayTrackingCode}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "کاربر: ${req.email.ifBlank { req.uid.take(12) }}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (req.type == WalletRequestType.DEPOSIT)
                        "پیگیری بانکی: ${req.trackingOrDestination}"
                    else
                        "مقصد: ${req.trackingOrDestination}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { onCopyDestination(req.trackingOrDestination) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("wallet_owner_copy_dest_${req.requestId}")
                ) {
                    Icon(
                        imageVector = RiscoIcons.ContentCopy,
                        contentDescription = if (req.type == WalletRequestType.WITHDRAW) "کپی حساب مقصد" else "کپی کد بانکی",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (req.type == WalletRequestType.WITHDRAW) "کپی حساب مقصد" else "کپی کد بانکی",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            if (req.status == WalletRequestStatus.PENDING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        enabled = !isBusy,
                        onClick = onApprove,
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.profit),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("تأیید و اعمال")
                    }
                    OutlinedButton(
                        enabled = !isBusy,
                        onClick = onReject,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("رد")
                    }
                }
            }
        }
    }
}

private fun normalizeAsciiDigits(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input) {
        when (ch) {
            in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
            in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

private fun normalizeDestinationText(raw: String): String {
    return normalizeAsciiDigits(raw)
        .replace(" ", "")
        .replace("-", "")
        .uppercase()
}

private fun validateWithdrawDestination(raw: String, currency: WalletCurrency): String? {
    val cleaned = normalizeDestinationText(raw)
    val isIranCard = Regex("^\\d{16}$").matches(cleaned)
    val isIranSheba = Regex("^IR\\d{24}$").matches(cleaned)
    if (currency == WalletCurrency.TOMAN) {
        return if (isIranCard || isIranSheba) {
            null
        } else {
            "برای برداشت تومان، شماره کارت ۱۶ رقمی یا شبای معتبر (IR و ۲۴ رقم) وارد کنید."
        }
    }
    val isWalletAddress = Regex("^[A-Z0-9:._-]{12,}$").matches(cleaned)
    return if (isIranCard || isIranSheba || isWalletAddress) {
        null
    } else {
        "شماره کارت ۱۶ رقمی، شبای معتبر (IR و ۲۴ رقم) یا آدرس ولت معتبر وارد کنید."
    }
}
