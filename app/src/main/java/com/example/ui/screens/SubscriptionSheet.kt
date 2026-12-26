package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import com.example.ui.theme.RiscoIcons
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActivationRequestData
import com.example.data.AiTier
import com.example.data.SubscriptionState
import com.example.domain.PersianDateUtils
import com.example.domain.RiskSeverity
import com.example.domain.RiskWarning
import com.example.ui.components.RiskStatusPill
import com.example.ui.components.RiskWarningCard
import com.example.ui.theme.LocalShieldColors

private val DURATION_OPTIONS = listOf(
    30 to "ماهانه (۳۰ روز)"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionSheet(
    state: SubscriptionState,
    activationRequests: List<ActivationRequestData> = emptyList(),
    activationRequestsLoading: Boolean = false,
    onSelectTier: (AiTier) -> Unit,
    onActivateAccountDirect: (targetUid: String, targetEmail: String, active: Boolean, durationDays: Int) -> Unit = { _, _, _, _ -> },
    onSubmitActivationRequest: (planDurationDays: Int, note: String) -> Unit = { _, _ -> },
    onRefreshRequests: () -> Unit = {},
    onApproveRequest: (ActivationRequestData, Int) -> Unit = { _, _ -> },
    onRejectRequest: (ActivationRequestData) -> Unit = {},
    onRefreshEntitlement: () -> Unit = {},
    onOpenPayment: () -> Unit = {},
    onPublishUpdateNotice: (versionCode: Int, versionName: String, message: String, downloadUrl: String, mandatory: Boolean) -> Unit = { _, _, _, _, _ -> },
    onNotify: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = LocalShieldColors.current
    val clipboard = LocalClipboardManager.current

    var targetUidInput by remember { mutableStateOf("") }
    var targetEmailInput by remember { mutableStateOf("") }
    var ownerDurationDays by remember { mutableIntStateOf(30) }
    var updateVersionCodeInput by remember { mutableStateOf("2") }
    var updateVersionNameInput by remember { mutableStateOf("1.1") }
    var updateMessageInput by remember { mutableStateOf("") }
    var updateUrlInput by remember { mutableStateOf("") }

    LaunchedEffect(state.isOwnerAccount) {
        if (state.isOwnerAccount) {
            onRefreshRequests()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = RiscoIcons.Psychology,
                        contentDescription = null,
                        tint = semantic.gold,
                        modifier = Modifier.size(26.dp)
                    )
                    Column {
                        Text(
                            text = "حالت اشتراکی دستیار تخصصی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "فعال‌سازی مستقیم روی حساب کاربری (بدون گوگل‌پلی)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("subscription_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.cd_close_dialog)
                    )
                }
            }

            // Active Account Card
            Surface(
                color = if (state.isDirectProActive) semantic.profitContainer.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (state.isDirectProActive) semantic.profit.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = RiscoIcons.VerifiedUser,
                                contentDescription = null,
                                tint = if (state.isDirectProActive) semantic.profit else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = when {
                                    state.isOwnerAccount -> "حساب مالک برنامه (تخصصی فعال)"
                                    state.isDirectProActive -> "اشتراک تخصصی مستقیم فعال است"
                                    state.isExpired -> "مهلت اشتراک تخصصی به پایان رسیده"
                                    else -> "وضعیت حساب مستقیم"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(
                            onClick = onRefreshEntitlement,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("subscription_refresh_button")
                        ) {
                            Text("بررسی")
                        }
                    }

                    state.accountEmail?.takeIf { it.isNotBlank() }?.let { email ->
                        Text(
                            text = "ایمیل تأییدشده: $email",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (state.expiresAtMs > 0L && !state.isOwnerAccount) {
                        val dateLabel = PersianDateUtils.formatDateOnlyShamsi(state.expiresAtMs)
                        Text(
                            text = if (state.isExpired) "منقضی‌شده در تاریخ: $dateLabel" else "اعتبار تا تاریخ: $dateLabel",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (state.isExpired) semantic.risk else semantic.profit
                        )
                    } else if (state.isDirectProActive && !state.isOwnerAccount) {
                        Text(
                            text = "اعتبار: اشتراک ماهانه فعال",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = semantic.profit
                        )
                    }

                    state.accountUid?.takeIf { it.isNotBlank() }?.let { uid ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "شناسه حساب: ${uid.take(16)}...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(uid))
                                    onNotify("شناسه حساب کپی شد.")
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("subscription_copy_uid_button")
                            ) {
                                Icon(
                                    imageVector = RiscoIcons.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("کپی شناسه")
                            }
                        }
                    }
                }
            }

            // Entry point to dedicated PaymentSheet window
            Button(
                onClick = onOpenPayment,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("subscription_open_payment_button")
            ) {
                Icon(
                    imageVector = RiscoIcons.WorkspacePremium,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (state.isOwnerAccount) "مشاهده پنجره فعال‌سازی مشتری"
                    else "درخواست فعال‌سازی اشتراک تخصصی"
                )
            }

            // Standard Plan Card
            PlanComparisonCard(
                title = "طرح عادی (رایگان)",
                badgeLabel = if (state.activeTier == AiTier.STANDARD) "فعال" else "رایگان",
                badgeSeverity = RiskSeverity.SAFE,
                highlighted = state.activeTier == AiTier.STANDARD,
                usageText = "پرسش‌های امروز: ${state.standardQueriesToday}",
                features = listOf(
                    "پاسخ سریع و روان با عمق استدلال پایه",
                    "آموزش مفاهیم سرمایه‌گذاری، حد ضرر و نسبت ریسک به ریوارد",
                    "ارسال خلاصه کوتاه سرمایه، امتیاز ایمنی و سقف ضرر"
                )
            )

            // Pro Plan Card (monthly only, 4,950,000 Toman)
            PlanComparisonCard(
                title = if (state.isDirectProActive) "طرح تخصصی (Pro — ماهانه فعال)" else "طرح تخصصی (Pro) • ۴,۹۵۰,۰۰۰ تومان / ماه",
                badgeLabel = if (state.activeTier == AiTier.PRO) "فعال" else "ماهانه",
                badgeSeverity = if (state.activeTier == AiTier.PRO) RiskSeverity.SAFE else RiskSeverity.CAUTION,
                highlighted = state.activeTier == AiTier.PRO,
                usageText = "هزینه: ۴,۹۵۰,۰۰۰ تومان در ماه • تحلیل‌های امروز: ${state.proQueriesToday}",
                features = listOf(
                    "استدلال عمیق‌تر هوش مصنوعی و تحلیل تصویر چارت",
                    "ساختار ۴بخشی: تشخیص ریسک، سناریوسازی، تحلیل احساسات و چک‌لیست کاهش ضرر",
                    "گزارش هفتگی هوشمند ژورنال و بررسی تمرکز سبد",
                    "محاسبه امید ریاضی، میانگین سود/زیان و رشد لازم برای جبران افت واقعی"
                )
            )

            // Action Buttons
            if (state.activeTier == AiTier.PRO) {
                OutlinedButton(
                    onClick = {
                        onSelectTier(AiTier.STANDARD)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("subscription_switch_standard_button")
                ) {
                    Text("استفاده موقت از حالت عادی")
                }
            } else {
                Button(
                    onClick = {
                        onSelectTier(AiTier.PRO)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("subscription_enable_pro_button")
                ) {
                    Icon(
                        imageVector = RiscoIcons.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (state.isDirectProActive) "بازگشت به حالت تخصصی (Pro)"
                        else "آزمایش حالت تخصصی (پیش‌نمایش)"
                    )
                }
            }

            // Owner-Only Direct Account Activation & Requests Panel
            if (state.isOwnerAccount) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_activation_panel")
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
                            Text(
                                text = "مدیریت مستقیم اشتراک (ویژه مالک)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(
                                onClick = onRefreshRequests,
                                enabled = !activationRequestsLoading,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("owner_refresh_requests_button")
                            ) {
                                if (activationRequestsLoading) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("به‌روزرسانی")
                            }
                        }

                        if (activationRequests.isNotEmpty()) {
                            Text(
                                text = "درخواست‌های کاربران (${activationRequests.size}):",
                                style = MaterialTheme.typography.labelLarge
                            )
                            activationRequests.take(15).forEach { req ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = req.email.ifBlank { req.uid.take(14) },
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            RiskStatusPill(
                                                label = when (req.status) {
                                                    "APPROVED" -> "فعال‌شده"
                                                    "REJECTED" -> "ردشده"
                                                    else -> "در انتظار"
                                                },
                                                severity = when (req.status) {
                                                    "APPROVED" -> RiskSeverity.SAFE
                                                    "REJECTED" -> RiskSeverity.DANGER
                                                    else -> RiskSeverity.CAUTION
                                                }
                                            )
                                        }
                                        val durationText = DURATION_OPTIONS.firstOrNull { it.first == req.planDurationDays }?.second
                                            ?: "${req.planDurationDays} روزه"
                                        val dateText = if (req.updatedAtMs > 0L) PersianDateUtils.formatDateTimeShamsi(req.updatedAtMs) else ""
                                        Text(
                                            text = "طرح: $durationText ${if (dateText.isNotBlank()) "• $dateText" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (req.note.isNotBlank()) {
                                            Text(
                                                text = "توضیح: ${req.note}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onApproveRequest(req, req.planDurationDays) },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                            ) {
                                                Text("تأیید و فعال‌سازی")
                                            }
                                            if (req.status == "PENDING") {
                                                OutlinedButton(
                                                    onClick = { onRejectRequest(req) },
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .weight(0.7f)
                                                        .height(48.dp)
                                                ) {
                                                    Text("رد")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }

                        Text(
                            text = "فعال‌سازی دستی با شناسه حساب (UID):",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DURATION_OPTIONS.forEach { (days, label) ->
                                FilterChip(
                                    selected = ownerDurationDays == days,
                                    onClick = { ownerDurationDays = days },
                                    label = { Text(label) },
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                        OutlinedTextField(
                            value = targetUidInput,
                            onValueChange = { targetUidInput = it },
                            label = { Text("شناسه حساب کاربر (UID)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("owner_target_uid_input")
                        )
                        OutlinedTextField(
                            value = targetEmailInput,
                            onValueChange = { targetEmailInput = it },
                            label = { Text("ایمیل کاربر (اختیاری)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("owner_target_email_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    onActivateAccountDirect(targetUidInput, targetEmailInput, true, ownerDurationDays)
                                },
                                enabled = targetUidInput.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("owner_activate_user_button")
                            ) {
                                Text("فعال‌سازی Pro")
                            }
                            OutlinedButton(
                                onClick = {
                                    onActivateAccountDirect(targetUidInput, targetEmailInput, false, 0)
                                },
                                enabled = targetUidInput.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("owner_deactivate_user_button")
                            ) {
                                Text("غیرفعال")
                            }
                        }
                        if (!state.accountUid.isNullOrBlank()) {
                            TextButton(
                                onClick = {
                                    onActivateAccountDirect(
                                        state.accountUid,
                                        state.accountEmail.orEmpty(),
                                        true,
                                        0
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("owner_self_activate_button")
                            ) {
                                Text("ثبت و تثبیت وضعیت Pro روی حساب خودم")
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "اطلاع‌رسانی نسخه جدید به کاربران:",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = updateVersionCodeInput,
                                onValueChange = { updateVersionCodeInput = it.filter(Char::isDigit).take(6) },
                                label = { Text("کد نسخه") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(0.45f)
                            )
                            OutlinedTextField(
                                value = updateVersionNameInput,
                                onValueChange = { updateVersionNameInput = it.take(20) },
                                label = { Text("نام نسخه (مثلاً 1.1)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(0.55f)
                            )
                        }
                        OutlinedTextField(
                            value = updateMessageInput,
                            onValueChange = { updateMessageInput = it.take(280) },
                            label = { Text("توضیح آپدیت (اختیاری)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = updateUrlInput,
                            onValueChange = { updateUrlInput = it.take(280) },
                            label = { Text("لینک دانلود https://... (اختیاری)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = {
                                val code = updateVersionCodeInput.toIntOrNull() ?: 2
                                onPublishUpdateNotice(
                                    code,
                                    updateVersionNameInput.ifBlank { code.toString() },
                                    updateMessageInput,
                                    updateUrlInput,
                                    false
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("owner_publish_update_button")
                        ) {
                            Text("انتشار پیام آپدیت")
                        }
                    }
                }
            }

            RiskWarningCard(
                warning = RiskWarning(
                    title = "درباره پرداخت خودکار بانکی",
                    detail = "برای تأیید و فعال‌سازی کاملاً خودکار پس از پرداخت در درگاه (مثل زرین‌پال)، نیاز به سرور واسط و کلید پذیرنده واقعی است؛ بدون آن، فعال‌سازی از طریق ارسال درخواست بالا انجام می‌شود.",
                    severity = RiskSeverity.SAFE
                )
            )
        }
    }
}

@Composable
private fun PlanComparisonCard(
    title: String,
    badgeLabel: String,
    badgeSeverity: RiskSeverity,
    highlighted: Boolean,
    usageText: String,
    features: List<String>
) {
    val semantic = LocalShieldColors.current
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlighted) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        border = BorderStroke(
            width = if (highlighted) 1.5.dp else 1.dp,
            color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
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
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                RiskStatusPill(label = badgeLabel, severity = badgeSeverity)
            }

            Text(
                text = usageText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            features.forEach { feature ->
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = if (highlighted) semantic.profit else MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp)
                    )
                    Text(
                        text = feature,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
