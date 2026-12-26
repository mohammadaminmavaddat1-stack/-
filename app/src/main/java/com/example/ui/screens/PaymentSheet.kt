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
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import com.example.data.StoreBillingManager
import com.example.data.SubscriptionState
import com.example.domain.RiskSeverity
import com.example.ui.components.LtrMonoText
import com.example.ui.components.RiskStatusPill
import com.example.ui.theme.LocalShieldColors
import com.example.ui.theme.RiscoIcons

internal const val OWNER_CARD_RAW = "6219861831799241"
internal const val OWNER_CARD_FORMATTED = "6219 8618 3179 9241"
internal const val OWNER_ACCOUNT_HOLDER = "محمد امین مودت"

/**
 * Dedicated monthly Pro subscription payment window.
 * Payment goes directly to the owner's bank card; once approved by the owner,
 * the 30-day monthly Pro plan activates on the user's account. No lifetime plan exists.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentSheet(
    state: SubscriptionState,
    onSubmitActivationRequest: (planDurationDays: Int, note: String) -> Unit,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = LocalShieldColors.current
    val clipboard = LocalClipboardManager.current

    var requestTrackingCode by remember { mutableStateOf("") }
    var requestPromoCode by remember { mutableStateOf("") }
    var requestNoteError by remember { mutableStateOf<String?>(null) }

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
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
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
                        imageVector = RiscoIcons.WorkspacePremium,
                        contentDescription = null,
                        tint = semantic.gold,
                        modifier = Modifier.size(26.dp)
                    )
                    Column {
                        Text(
                            text = "فعال‌سازی اشتراک ماهانه Pro",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "واریز مستقیم به حساب مدیر • فعال‌سازی پس از تأیید",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("payment_sheet_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.cd_close_dialog)
                    )
                }
            }

            // Status Banner
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RiskStatusPill(
                    label = when {
                        state.isOwnerAccount -> "پیش‌نمایش صفحه مشتری"
                        state.isDirectProActive -> "اشتراک ماهانه فعال است"
                        else -> "اشتراک ماهانه (۳۰ روزه)"
                    },
                    severity = when {
                        state.isOwnerAccount -> RiskSeverity.CAUTION
                        state.isDirectProActive -> RiskSeverity.SAFE
                        else -> RiskSeverity.CAUTION
                    }
                )
                state.accountEmail?.takeIf { it.isNotBlank() }?.let { email ->
                    Text(
                        text = email,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            // Monthly Price Highlight Box (no lifetime plan)
            Surface(
                color = semantic.goldContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.2.dp, semantic.gold.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_price_box")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "هزینه اشتراک تخصصی (Pro)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "اعتبار: ماهانه (۳۰ روز)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = StoreBillingManager.PRO_MONTHLY_PRICE_LABEL_FA,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Owner Bank Card Box
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_card_box")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "شماره کارت واریز اشتراک",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "به‌نام: $OWNER_ACCOUNT_HOLDER",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "شماره کارت:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LtrMonoText(
                                text = OWNER_CARD_FORMATTED,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(OWNER_CARD_RAW))
                                onNotify("شماره کارت کپی شد.")
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("payment_copy_card_button")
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
            }

            Text(
                text = "مبلغ ${StoreBillingManager.PRO_MONTHLY_PRICE_LABEL_FA} را به شماره کارت بالا واریز کنید و کد پیگیری بانکی را در فرم زیر ثبت نمایید. پس از تأیید مدیر، اشتراک ماهانه (۳۰ روزه) روی حساب شما فعال می‌شود.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = requestTrackingCode,
                onValueChange = {
                    requestTrackingCode = it
                    requestNoteError = null
                },
                label = { Text("کد پیگیری بانکی یا شماره ارجاع") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_tracking_input")
            )

            OutlinedTextField(
                value = requestPromoCode,
                onValueChange = { requestPromoCode = it.take(40) },
                label = { Text("کد معرف یا توضیح کوتاه (اختیاری)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_promo_input")
            )

            requestNoteError?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.risk
                )
            }

            Button(
                onClick = {
                    if (state.isOwnerAccount) {
                        onNotify("این پیش‌نمایش دقیقاً همان پنجره‌ای است که مشتری می‌بیند.")
                        return@Button
                    }
                    val tracking = requestTrackingCode.trim()
                    if (tracking.isEmpty()) {
                        requestNoteError = "لطفاً کد پیگیری بانکی را وارد کنید."
                        return@Button
                    }
                    val combinedNote = buildString {
                        append("مبلغ: ${StoreBillingManager.PRO_MONTHLY_RAW_AMOUNT} تومان (ماهانه)")
                        val p = requestPromoCode.trim()
                        if (p.isNotEmpty()) {
                            append(" | کد معرف: $p")
                        }
                        append(" | پیگیری: $tracking")
                    }.take(280)
                    onSubmitActivationRequest(30, combinedNote)
                    requestTrackingCode = ""
                    requestPromoCode = ""
                    onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("payment_submit_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (state.isOwnerAccount) "پیش‌نمایش ثبت درخواست (ویژه مشتری)"
                    else "ثبت کد پیگیری و فعال‌سازی ماهانه"
                )
            }
        }
    }
}
