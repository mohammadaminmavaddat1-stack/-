package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AccountValidators
import com.example.data.BankAccountData
import com.example.data.ExchangeProvider
import com.example.data.KycRequestData
import com.example.data.TotpSecurityHelper
import com.example.data.VerificationStatus
import com.example.domain.RiskSeverity
import com.example.ui.components.LtrMonoText
import com.example.ui.components.QrCodeImage
import com.example.ui.components.RiskStatusPill
import com.example.ui.theme.LocalShieldColors
import com.example.ui.theme.RiscoIcons
import kotlinx.coroutines.launch

private enum class AccountSectionTab(val labelFa: String) {
    PROFILE_KYC("احراز هویت"),
    BANK("اطلاعات بانکی"),
    SECURITY("امنیت و ۲FA"),
    API_KEYS("مدیریت API"),
    OWNER_REVIEW("تأییدهای مدیر")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(
    userEmail: String?,
    isOwnerAccount: Boolean,
    myKyc: KycRequestData?,
    ownerKycList: List<KycRequestData>,
    myBankAccount: BankAccountData?,
    ownerBankList: List<BankAccountData>,
    isBusy: Boolean,
    connectedExchanges: Set<ExchangeProvider>,
    pinLockEnabled: Boolean,
    biometricEnabled: Boolean,
    biometricAvailable: Boolean,
    onSubmitKyc: (fullName: String, nationalCode: String, idCardBase64: String, selfieBase64: String) -> Unit,
    onSubmitBankAccount: (bankName: String, holderName: String, cardNumber: String, shebaNumber: String) -> Unit,
    onRefreshOwnerReviews: () -> Unit,
    onReviewKyc: (uid: String, approve: Boolean, note: String) -> Unit,
    onReviewBank: (uid: String, approve: Boolean, note: String) -> Unit,
    onOpenExchangeApi: () -> Unit,
    onOpenSettings: () -> Unit,
    onSignOut: () -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val semantic = LocalShieldColors.current

    var selectedTab by remember { mutableStateOf(AccountSectionTab.PROFILE_KYC) }
    val tabs = remember(isOwnerAccount) {
        if (isOwnerAccount) AccountSectionTab.entries
        else AccountSectionTab.entries.filter { it != AccountSectionTab.OWNER_REVIEW }
    }

    // KYC form state
    var kycName by remember(myKyc?.fullName) { mutableStateOf(myKyc?.fullName.orEmpty()) }
    var kycNationalCode by remember(myKyc?.nationalCode) { mutableStateOf(myKyc?.nationalCode.orEmpty()) }
    var idCardBase64 by remember(myKyc?.idCardImageBase64) { mutableStateOf(myKyc?.idCardImageBase64.orEmpty()) }
    var selfieBase64 by remember(myKyc?.selfieImageBase64) { mutableStateOf(myKyc?.selfieImageBase64.orEmpty()) }
    var idCardPreview by remember(idCardBase64) { mutableStateOf<Bitmap?>(AccountValidators.decodeBase64Bitmap(idCardBase64)) }
    var selfiePreview by remember(selfieBase64) { mutableStateOf<Bitmap?>(AccountValidators.decodeBase64Bitmap(selfieBase64)) }
    var kycError by remember { mutableStateOf<String?>(null) }

    val idCardPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            AccountValidators.encodeKycPhotoBase64(context, uri)
                .onSuccess { b64 ->
                    idCardBase64 = b64
                    idCardPreview = AccountValidators.decodeBase64Bitmap(b64)
                    kycError = null
                }
                .onFailure { onNotify(it.message ?: "خطا در انتخاب تصویر کارت ملی") }
        }
    }

    val selfiePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            AccountValidators.encodeKycPhotoBase64(context, uri)
                .onSuccess { b64 ->
                    selfieBase64 = b64
                    selfiePreview = AccountValidators.decodeBase64Bitmap(b64)
                    kycError = null
                }
                .onFailure { onNotify(it.message ?: "خطا در انتخاب عکس چهره") }
        }
    }

    // Bank form state
    var bankName by remember(myBankAccount?.bankName) { mutableStateOf(myBankAccount?.bankName.orEmpty()) }
    var cardHolderName by remember(myBankAccount?.cardHolderName) { mutableStateOf(myBankAccount?.cardHolderName.orEmpty()) }
    var cardNumber by remember(myBankAccount?.cardNumber) { mutableStateOf(myBankAccount?.cardNumber.orEmpty()) }
    var shebaNumber by remember(myBankAccount?.shebaNumber) { mutableStateOf(myBankAccount?.shebaNumber.orEmpty()) }
    var bankError by remember { mutableStateOf<String?>(null) }

    // 2FA TOTP state
    var is2faEnabled by remember { mutableStateOf(TotpSecurityHelper.is2faEnabled(context)) }
    var pendingSecret by remember { mutableStateOf("") }
    var totpCodeInput by remember { mutableStateOf("") }
    var totpError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isOwnerAccount, selectedTab) {
        if (isOwnerAccount && selectedTab == AccountSectionTab.OWNER_REVIEW) {
            onRefreshOwnerReviews()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "حساب کاربری",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = userEmail?.ifBlank { "کاربر ریسکو" } ?: "کاربر ریسکو",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("account_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "بازگشت")
                    }
                },
                actions = {
                    if (isOwnerAccount) {
                        IconButton(onClick = onRefreshOwnerReviews, enabled = !isBusy) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "به‌روزرسانی درخواست‌ها")
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Summary status pills row
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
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
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("وضعیت حساب شما", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            RiskStatusPill(
                                label = "احراز: ${(myKyc?.status ?: VerificationStatus.NONE).labelFa}",
                                severity = statusSeverity(myKyc?.status ?: VerificationStatus.NONE)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RiskStatusPill(
                                label = "بانک: ${(myBankAccount?.status ?: VerificationStatus.NONE).labelFa}",
                                severity = statusSeverity(myBankAccount?.status ?: VerificationStatus.NONE)
                            )
                            RiskStatusPill(
                                label = if (is2faEnabled) "۲FA فعال" else "۲FA غیرفعال",
                                severity = if (is2faEnabled) RiskSeverity.SAFE else RiskSeverity.CAUTION
                            )
                        }
                    }
                }
            }

            // Section filter chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEach { tab ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = { Text(tab.labelFa) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            when (selectedTab) {
                AccountSectionTab.PROFILE_KYC -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "احراز هویت (کارت ملی + عکس چهره)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "تصویر کارت ملی و یک عکس واضح از چهره خودتان را بارگذاری کنید تا پس از تأیید مدیر، حساب شما احراز شود.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (myKyc != null && myKyc.ownerNote.isNotBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "توضیح مدیر: ${myKyc.ownerNote}",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = kycName,
                                    onValueChange = { kycName = it; kycError = null },
                                    label = { Text("نام و نام خانوادگی مطابق کارت ملی") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("kyc_name_input")
                                )
                                OutlinedTextField(
                                    value = kycNationalCode,
                                    onValueChange = {
                                        if (it.length <= 10) kycNationalCode = it
                                        kycError = null
                                    },
                                    label = { Text("کد ملی (۱۰ رقم)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("kyc_national_code_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    KycPhotoPickCard(
                                        label = "عکس کارت ملی",
                                        bitmap = idCardPreview,
                                        onPick = {
                                            idCardPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        modifier = Modifier.weight(1f).testTag("kyc_pick_id_card")
                                    )
                                    KycPhotoPickCard(
                                        label = "عکس چهره (سلفی)",
                                        bitmap = selfiePreview,
                                        onPick = {
                                            selfiePicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        modifier = Modifier.weight(1f).testTag("kyc_pick_selfie")
                                    )
                                }

                                if (kycError != null) {
                                    Text(kycError!!, color = semantic.risk, style = MaterialTheme.typography.bodySmall)
                                }

                                Button(
                                    onClick = {
                                        val normCode = AccountValidators.normalizeDigits(kycNationalCode).filter { it.isDigit() }
                                        when {
                                            kycName.trim().length < 3 -> kycError = "نام و نام خانوادگی کامل را وارد کنید."
                                            !AccountValidators.isValidIranianNationalCode(normCode) -> kycError = "کد ملی ۱۰ رقمی معتبر نیست."
                                            idCardBase64.isBlank() -> kycError = "لطفاً عکس کارت ملی را انتخاب کنید."
                                            selfieBase64.isBlank() -> kycError = "لطفاً عکس چهره خود را انتخاب کنید."
                                            else -> {
                                                kycError = null
                                                onSubmitKyc(kycName.trim(), normCode, idCardBase64, selfieBase64)
                                            }
                                        }
                                    },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("kyc_submit_button")
                                ) {
                                    if (isBusy) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                    else Text("ارسال مدارک برای تأیید مدیر")
                                }
                            }
                        }
                    }
                }

                AccountSectionTab.BANK -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "اطلاعات بانکی (با تأیید مدیر)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "کارت و شبای بانکی به نام خودتان را ثبت کنید. برداشت‌ها فقط به حسابی که مدیر تأیید کرده واریز می‌شوند.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (myBankAccount != null && myBankAccount.ownerNote.isNotBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "توضیح مدیر: ${myBankAccount.ownerNote}",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = bankName,
                                    onValueChange = { bankName = it; bankError = null },
                                    label = { Text("نام بانک (مثلاً ملت، سامان، بلو)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("bank_name_input")
                                )
                                OutlinedTextField(
                                    value = cardHolderName,
                                    onValueChange = { cardHolderName = it; bankError = null },
                                    label = { Text("نام صاحب حساب") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("bank_holder_input")
                                )
                                OutlinedTextField(
                                    value = cardNumber,
                                    onValueChange = {
                                        val d = AccountValidators.normalizeDigits(it).filter { c -> c.isDigit() }.take(16)
                                        cardNumber = d
                                        bankError = null
                                    },
                                    label = { Text("شماره کارت ۱۶ رقمی") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("bank_card_input")
                                )
                                OutlinedTextField(
                                    value = shebaNumber,
                                    onValueChange = { shebaNumber = it.take(28); bankError = null },
                                    label = { Text("شماره شبا (IR + ۲۴ رقم)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("bank_sheba_input")
                                )
                                if (bankError != null) {
                                    Text(bankError!!, color = semantic.risk, style = MaterialTheme.typography.bodySmall)
                                }
                                Button(
                                    onClick = {
                                        val cleanCard = AccountValidators.normalizeDigits(cardNumber).filter { it.isDigit() }
                                        val cleanSheba = AccountValidators.normalizeSheba(shebaNumber)
                                        when {
                                            bankName.trim().length < 2 -> bankError = "نام بانک را وارد کنید."
                                            cardHolderName.trim().length < 3 -> bankError = "نام صاحب حساب را وارد کنید."
                                            !AccountValidators.isValidIranianCardNumber(cleanCard) -> bankError = "شماره کارت ۱۶ رقمی معتبر نیست."
                                            !AccountValidators.isValidIranianSheba(cleanSheba) -> bankError = "شماره شبا باید IR همراه ۲۴ رقم باشد."
                                            else -> {
                                                bankError = null
                                                onSubmitBankAccount(bankName.trim(), cardHolderName.trim(), cleanCard, cleanSheba)
                                            }
                                        }
                                    },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("bank_submit_button")
                                ) {
                                    if (isBusy) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                    else Text("ثبت کارت و ارسال برای تأیید مدیر")
                                }
                            }
                        }
                    }
                }

                AccountSectionTab.SECURITY -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "امنیت حساب و ورود دو مرحله‌ای (اختیاری)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("تأیید دو مرحله‌ای (Google Authenticator)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = if (is2faEnabled) "فعال است" else "برای امنیت بالاتر می‌توانید فعال کنید",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = is2faEnabled,
                                        onCheckedChange = { enable ->
                                            if (enable) {
                                                pendingSecret = TotpSecurityHelper.generateSecretBase32()
                                                totpCodeInput = ""
                                                totpError = null
                                            } else {
                                                TotpSecurityHelper.disable2fa(context)
                                                is2faEnabled = false
                                                pendingSecret = ""
                                                onNotify("ورود دو مرحله‌ای غیرفعال شد.")
                                            }
                                        },
                                        modifier = Modifier.testTag("account_2fa_switch")
                                    )
                                }

                                if (pendingSecret.isNotBlank() && !is2faEnabled) {
                                    val otpUri = TotpSecurityHelper.buildOtpAuthUri(
                                        accountEmail = userEmail ?: "user@risco.app",
                                        secretBase32 = pendingSecret
                                    )
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "این QR کد را با برنامه Google Authenticator اسکن کنید یا کلید را کپی کنید:",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        QrCodeImage(
                                            content = otpUri,
                                            contentDescription = "کد QR تأیید دو مرحله‌ای Google Authenticator",
                                            size = 180.dp
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(pendingSecret))
                                                onNotify("کلید ۲FA کپی شد.")
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("کپی کلید: ${pendingSecret.take(8)}…")
                                        }
                                        OutlinedTextField(
                                            value = totpCodeInput,
                                            onValueChange = { if (it.length <= 6) totpCodeInput = it; totpError = null },
                                            label = { Text("کد ۶ رقمی برنامه Authenticator") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        if (totpError != null) {
                                            Text(totpError!!, color = semantic.risk, style = MaterialTheme.typography.bodySmall)
                                        }
                                        Button(
                                            onClick = {
                                                if (TotpSecurityHelper.verifyTotpCode(pendingSecret, totpCodeInput)) {
                                                    TotpSecurityHelper.saveEnabledSecret(context, pendingSecret)
                                                    is2faEnabled = true
                                                    pendingSecret = ""
                                                    totpCodeInput = ""
                                                    onNotify("امنیت دو مرحله‌ای با موفقیت فعال شد.")
                                                } else {
                                                    totpError = "کد ۶ رقمی صحیح نیست."
                                                }
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth().height(48.dp)
                                        ) {
                                            Text("تأیید و فعال‌سازی ۲FA")
                                        }
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text(
                                    text = "قفل پین‌کد برنامه: ${if (pinLockEnabled) "فعال" else "غیرفعال"} • بیومتریک: ${if (biometricAvailable && biometricEnabled) "فعال" else "غیرفعال"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = onOpenSettings,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("مدیریت پین‌کد، بیومتریک و تم در تنظیمات")
                                }
                                OutlinedButton(
                                    onClick = onSignOut,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.risk),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("خروج از حساب گوگل")
                                }
                            }
                        }
                    }
                }

                AccountSectionTab.API_KEYS -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(RiscoIcons.KeyIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("مدیریت API صرافی‌های شخصی", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = "کلیدهای API به‌صورت رمزنگاری‌شده فقط در حافظه امن دستگاه شما نگهداری می‌شوند و هیچ‌وقت به سرور ارسال نمی‌گردند.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                ExchangeProvider.entries.forEach { provider ->
                                    val connected = provider in connectedExchanges
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(provider.labelFa, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            RiskStatusPill(
                                                label = if (connected) "متصل" else "تنظیم نشده",
                                                severity = if (connected) RiskSeverity.SAFE else RiskSeverity.CAUTION
                                            )
                                        }
                                    }
                                }
                                Button(
                                    onClick = onOpenExchangeApi,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("account_manage_api_button")
                                ) {
                                    Text("افزودن / ویرایش یا حذف کلیدهای API")
                                }
                            }
                        }
                    }
                }

                AccountSectionTab.OWNER_REVIEW -> {
                    item {
                        Text(
                            text = "درخواست‌های احراز هویت (${ownerKycList.count { it.status == VerificationStatus.PENDING }} در انتظار)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (ownerKycList.isEmpty()) {
                        item {
                            Text("درخواست احراز هویتی ثبت نشده است.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(ownerKycList, key = { "kyc_${it.uid}" }) { req ->
                            OwnerKycReviewCard(
                                req = req,
                                isBusy = isBusy,
                                onApprove = { onReviewKyc(req.uid, true, "مدارک توسط مدیر تأیید شد.") },
                                onReject = { onReviewKyc(req.uid, false, "مدارک واضح نبود؛ لطفاً دوباره ارسال کنید.") }
                            )
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "درخواست‌های تأیید کارت بانکی (${ownerBankList.count { it.status == VerificationStatus.PENDING }} در انتظار)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (ownerBankList.isEmpty()) {
                        item {
                            Text("کارت بانکی ثبت‌شده‌ای وجود ندارد.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(ownerBankList, key = { "bank_${it.uid}" }) { bank ->
                            OwnerBankReviewCard(
                                bank = bank,
                                isBusy = isBusy,
                                onApprove = { onReviewBank(bank.uid, true, "اطلاعات بانکی توسط مدیر تأیید شد.") },
                                onReject = { onReviewBank(bank.uid, false, "شماره کارت یا شبا با مشخصات همخوانی نداشت.") }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KycPhotoPickCard(
    label: String,
    bitmap: Bitmap?,
    onPick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onPick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.height(128.dp)
    ) {
        if (bitmap != null) {
            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp))
                )
                Surface(
                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f),
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                ) {
                    Text(
                        text = "$label (تعویض)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(4.dp)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(8.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(RiscoIcons.ImageIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Text("انتخاب عکس", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun OwnerKycReviewCard(
    req: KycRequestData,
    isBusy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val idBmp = remember(req.idCardImageBase64) { AccountValidators.decodeBase64Bitmap(req.idCardImageBase64) }
    val selfieBmp = remember(req.selfieImageBase64) { AccountValidators.decodeBase64Bitmap(req.selfieImageBase64) }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(req.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${req.email} • کد ملی: ${req.nationalCode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                RiskStatusPill(req.status.labelFa, statusSeverity(req.status))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (idBmp != null) {
                    Image(
                        bitmap = idBmp.asImageBitmap(),
                        contentDescription = "کارت ملی ${req.fullName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.weight(1f).height(96.dp).clip(RoundedCornerShape(10.dp))
                    )
                }
                if (selfieBmp != null) {
                    Image(
                        bitmap = selfieBmp.asImageBitmap(),
                        contentDescription = "سلفی ${req.fullName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.weight(1f).height(96.dp).clip(RoundedCornerShape(10.dp))
                    )
                }
            }
            if (req.status == VerificationStatus.PENDING) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onApprove,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("تأیید هویت") }
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("رد کردن") }
                }
            }
        }
    }
}

@Composable
private fun OwnerBankReviewCard(
    bank: BankAccountData,
    isBusy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${bank.bankName} — ${bank.cardHolderName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(bank.email, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                RiskStatusPill(bank.status.labelFa, statusSeverity(bank.status))
            }
            LtrMonoText(AccountValidators.formatCardNumber(bank.cardNumber), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            LtrMonoText(bank.shebaNumber, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (bank.status == VerificationStatus.PENDING) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onApprove,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("تأیید کارت") }
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("رد کردن") }
                }
            }
        }
    }
}

private fun statusSeverity(status: VerificationStatus): RiskSeverity = when (status) {
    VerificationStatus.APPROVED -> RiskSeverity.SAFE
    VerificationStatus.PENDING -> RiskSeverity.CAUTION
    VerificationStatus.REJECTED -> RiskSeverity.DANGER
    VerificationStatus.NONE -> RiskSeverity.CAUTION
}
