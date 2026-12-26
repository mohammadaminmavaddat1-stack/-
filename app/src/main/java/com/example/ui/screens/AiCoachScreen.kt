package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import com.example.ui.theme.RiscoIcons
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AiChatMessage
import com.example.data.AiChatRole
import com.example.data.AiCoachStatus
import com.example.data.AiTier
import com.example.data.CapitalProfile
import com.example.data.CurrencyUnit
import com.example.data.ImageAttachmentHelper
import com.example.data.SubscriptionState
import kotlinx.coroutines.launch
import com.example.domain.DrawdownLimitStatus
import com.example.domain.JournalStats
import com.example.domain.NumberFormatUtils
import com.example.domain.OpenRiskExposure
import com.example.domain.ProJournalMetrics
import com.example.domain.RiskCalculatorEngine
import com.example.domain.RiskSeverity
import com.example.domain.RiskWarning
import com.example.domain.SafetyScoreBreakdown
import com.example.ui.components.LtrMonoText
import com.example.ui.components.RiskStatusPill
import com.example.ui.components.RiskWarningCard
import com.example.ui.components.VoiceDictationButton
import com.example.ui.theme.LocalShieldColors

private val StandardQuickPrompts = listOf(
    "چطور ضرر را به حداقل برسانم؟",
    "سود و زیان مرکب و افت سرمایه چطور کار می‌کند؟",
    "تحلیل وضعیت فعلی سبد و ژورنال من",
    "ریسک مناسب هر معامله برای من چقدر است؟"
)

private val ProQuickPrompts = listOf(
    "ممیزی کامل احساسات و معاملات اخیر ژورنال من",
    "مقایسه سناریوی ریسک ۰.۵٪ و ۱٪ و ۲٪ برای سرمایه من",
    "تحلیل ضریب سود، امید ریاضی و نقاط ضعف معاملات من",
    "چک‌لیست تخصصی کاهش افت سرمایه و مدیریت ریسک باز"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiCoachScreen(
    status: AiCoachStatus,
    subscriptionState: SubscriptionState,
    messages: List<AiChatMessage>,
    isBusy: Boolean,
    attachContext: Boolean,
    profile: CapitalProfile,
    safetyScore: SafetyScoreBreakdown,
    drawdownStatus: DrawdownLimitStatus,
    journalStats: JournalStats,
    proMetrics: ProJournalMetrics,
    openRiskExposure: OpenRiskExposure,
    onSelectTier: (AiTier) -> Unit,
    onOpenSubscription: () -> Unit,
    onToggleAttachContext: (Boolean) -> Unit,
    onSendMessage: (String, Bitmap?) -> Unit,
    onNotify: (String) -> Unit = {},
    onClearChat: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var decodingImage by remember { mutableStateOf(false) }
    var snapshotExpanded by remember { mutableStateOf(true) }
    val listState = rememberLazyListState()
    val semantic = LocalShieldColors.current
    val currency = CurrencyUnit.fromCode(profile.currencyCode)

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            decodingImage = true
            ImageAttachmentHelper.decodeScaledBitmap(context, uri, maxDimensionPx = 1024)
                .onSuccess { bmp -> attachedBitmap = bmp }
                .onFailure { onNotify("خواندن تصویر انتخاب‌شده ممکن نشد.") }
            decodingImage = false
        }
    }

    val lastMessageLength = messages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(messages.size, lastMessageLength, isBusy) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = RiscoIcons.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.ai_coach_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.ai_coach_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("ai_coach_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    if (messages.isNotEmpty()) {
                        IconButton(
                            onClick = onClearChat,
                            modifier = Modifier.testTag("ai_coach_clear_button")
                        ) {
                            Icon(
                                imageVector = RiscoIcons.DeleteSweep,
                                contentDescription = stringResource(R.string.cd_clear_chat)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val quickPrompts = if (subscriptionState.activeTier == AiTier.PRO) {
                        ProQuickPrompts
                    } else {
                        StandardQuickPrompts
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickPrompts.forEachIndexed { idx, prompt ->
                            AssistChip(
                                onClick = {
                                    onSendMessage(prompt, attachedBitmap)
                                    attachedBitmap = null
                                },
                                enabled = !isBusy,
                                label = { Text(prompt, maxLines = 1) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("ai_quick_prompt_$idx")
                            )
                        }
                    }

                    if (attachedBitmap != null || decodingImage) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val bmp = attachedBitmap
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "تصویر چارت ضمیمه‌شده",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Text(
                                        text = "اسکرین‌شات چارت آماده تحلیل ریسک است",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { attachedBitmap = null },
                                        modifier = Modifier.testTag("ai_remove_image_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "حذف تصویر ضمیمه"
                                        )
                                    }
                                } else {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "در حال آماده‌سازی تصویر چارت...",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = {
                                imagePickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isBusy && !decodingImage,
                            modifier = Modifier.testTag("ai_attach_chart_button")
                        ) {
                            Icon(
                                imageVector = RiscoIcons.ImageIcon,
                                contentDescription = "انتخاب اسکرین‌شات چارت برای تحلیل",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        VoiceDictationButton(
                            enabled = !isBusy,
                            contentDescription = "گفتن سؤال با صدا",
                            onTextRecognized = { spoken ->
                                draft = if (draft.isBlank()) spoken else "$draft $spoken"
                            },
                            onUnavailable = onNotify,
                            modifier = Modifier.testTag("ai_voice_input_button")
                        )
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = {
                                Text("سؤال یا ارسال چارت برای تحلیل ریسک...")
                            },
                            singleLine = false,
                            maxLines = 3,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_coach_input")
                        )
                        val canSend = (draft.isNotBlank() || attachedBitmap != null) && !isBusy && !decodingImage
                        Surface(
                            color = if (canSend) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            shape = CircleShape
                        ) {
                            IconButton(
                                onClick = {
                                    if (canSend) {
                                        onSendMessage(draft.trim(), attachedBitmap)
                                        draft = ""
                                        attachedBitmap = null
                                    }
                                },
                                enabled = canSend,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("ai_coach_send_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Send,
                                        contentDescription = stringResource(R.string.cd_send_message),
                                        tint = if (canSend) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.ai_coach_disclaimer),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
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
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Subscription Tier Switcher Bar
                item(key = "tier_switcher") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = subscriptionState.activeTier == AiTier.STANDARD,
                                        onClick = { onSelectTier(AiTier.STANDARD) },
                                        label = { Text("عادی") },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("ai_tier_standard_chip")
                                    )
                                    FilterChip(
                                        selected = subscriptionState.activeTier == AiTier.PRO,
                                        onClick = { onSelectTier(AiTier.PRO) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = RiscoIcons.WorkspacePremium,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text("تخصصی (Pro)") },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("ai_tier_pro_chip")
                                    )
                                }
                                TextButton(
                                    onClick = onOpenSubscription,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("ai_open_subscription_button")
                                ) {
                                    Text("طرح‌ها")
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val unlimited = subscriptionState.isDirectProActive || subscriptionState.isOwnerAccount
                                Text(
                                    text = if (unlimited) {
                                        "سهمیه هوش مصنوعی: نامحدود (Pro)"
                                    } else {
                                        "سهمیه رایگان امروز: ${subscriptionState.remainingFreeQueriesToday} از ${com.example.data.SubscriptionManager.FREE_DAILY_AI_LIMIT} پیام"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = when {
                                        unlimited -> semantic.profit
                                        subscriptionState.isFreeQuotaExhausted -> semantic.risk
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                if (!unlimited && subscriptionState.isFreeQuotaExhausted) {
                                    TextButton(onClick = onOpenSubscription) {
                                        Text("ارتقا", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                if (status == AiCoachStatus.UNAVAILABLE_FIREBASE_DECLINED) {
                    item(key = "status_banner") {
                        RiskWarningCard(
                            warning = RiskWarning(
                                title = "سرویس چت هوش مصنوعی ابری غیرفعال است",
                                detail = "راه‌اندازی Firebase AI Logic رد شد؛ بنابراین چت زنده Gemini در دسترس نیست و پاسخ جعلی تولید نمی‌شود. پایین می‌توانید تحلیل عددی واقعی سبد و ژورنال خود را ببینید.",
                                severity = RiskSeverity.CAUTION
                            ),
                            modifier = Modifier.testTag("ai_unavailable_banner")
                        )
                    }
                }

                // Transparent Local Numeric Snapshot (100% real local math)
                item(key = "local_snapshot") {
                    LocalRiskSnapshotCard(
                        profile = profile,
                        currency = currency,
                        safetyScore = safetyScore,
                        drawdown = drawdownStatus,
                        stats = journalStats,
                        proMetrics = proMetrics,
                        openRisk = openRiskExposure,
                        attachContext = attachContext,
                        expanded = snapshotExpanded,
                        onToggleExpanded = { snapshotExpanded = !snapshotExpanded },
                        onToggleAttachContext = onToggleAttachContext
                    )
                }

                if (messages.isEmpty()) {
                    item(key = "empty_chat") {
                        Card(
                            shape = RoundedCornerShape(20.dp),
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
                                    imageVector = RiscoIcons.AutoAwesome,
                                    contentDescription = null,
                                    tint = semantic.gold,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "چت هوشمند مدیریت سرمایه",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = if (status == AiCoachStatus.ACTIVE) {
                                        "هر سؤالی درباره سرمایه‌گذاری، نحوه محاسبه سود و زیان یا کاهش ریسک دارید بپرسید."
                                    } else {
                                        "رابط چت آماده است. پس از تأیید فعال‌سازی Firebase AI Logic، پاسخ‌های زنده و واقعی هوش مصنوعی همین‌جا نمایش داده می‌شوند."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(messages, key = { it.id }) { message ->
                        ChatBubbleItem(message = message)
                    }
                    if (isBusy && messages.lastOrNull()?.role == AiChatRole.USER) {
                        item(key = "thinking_bubble") {
                            ThinkingBubble()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalRiskSnapshotCard(
    profile: CapitalProfile,
    currency: CurrencyUnit,
    safetyScore: SafetyScoreBreakdown,
    drawdown: DrawdownLimitStatus,
    stats: JournalStats,
    proMetrics: ProJournalMetrics,
    openRisk: OpenRiskExposure,
    attachContext: Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onToggleAttachContext: (Boolean) -> Unit
) {
    val semantic = LocalShieldColors.current
    val riskBudget = if (profile.riskCapital > 0.0) {
        profile.riskCapital * (profile.defaultRiskPercent / 100.0)
    } else 0.0
    val recoveryNeeded = if (proMetrics.maxRealDrawdownPercent > 0.0) {
        RiskCalculatorEngine.calculateRecoveryGainPercent(proMetrics.maxRealDrawdownPercent)
    } else 0.0
    val pfText = when {
        proMetrics.profitFactor == null -> "—"
        proMetrics.profitFactor.isInfinite() -> "∞"
        else -> NumberFormatUtils.formatDecimal(proMetrics.profitFactor, 2)
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_local_snapshot_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    Icon(
                        imageVector = RiscoIcons.Analytics,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "خلاصه عددی واقعی سبد و ژورنال",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "محاسبه‌شده به‌صورت واقعی از داده‌های همین گوشی",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onToggleExpanded,
                    modifier = Modifier.testTag("ai_snapshot_toggle")
                ) {
                    Icon(
                        imageVector = if (expanded) RiscoIcons.ExpandLess else RiscoIcons.ExpandMore,
                        contentDescription = if (expanded) "بستن خلاصه" else "نمایش خلاصه"
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SnapshotMiniMetric(
                            label = "امتیاز سپر",
                            value = "${safetyScore.score}/100",
                            valueColor = when (safetyScore.severity) {
                                RiskSeverity.SAFE -> semantic.profit
                                RiskSeverity.CAUTION -> semantic.caution
                                RiskSeverity.DANGER -> semantic.risk
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SnapshotMiniMetric(
                            label = "بودجه ریسک (${NumberFormatUtils.formatDecimal(profile.defaultRiskPercent, 1)}%)",
                            value = NumberFormatUtils.formatCurrency(riskBudget, currency),
                            valueColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1.4f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SnapshotMiniMetric(
                            label = "ضریب سود (PF)",
                            value = pfText,
                            valueColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        SnapshotMiniMetric(
                            label = "نرخ برد",
                            value = if (stats.closedTrades > 0) "${NumberFormatUtils.formatDecimal(stats.winRatePercent, 0)}%" else "—",
                            valueColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        SnapshotMiniMetric(
                            label = "افت بیشینه",
                            value = "${NumberFormatUtils.formatDecimal(proMetrics.maxRealDrawdownPercent, 1)}%",
                            valueColor = if (proMetrics.maxRealDrawdownPercent > 0) semantic.risk else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (proMetrics.maxRealDrawdownPercent > 0.0) {
                        Text(
                            text = "برای جبران افت واقعی ${NumberFormatUtils.formatDecimal(proMetrics.maxRealDrawdownPercent, 1)}% نیاز به ${NumberFormatUtils.formatDecimal(recoveryNeeded, 1)}% رشد سرمایه دارید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (openRisk.openCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "ریسک تجمعی معاملات باز (${openRisk.openCount}):",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            RiskStatusPill(
                                label = "${NumberFormatUtils.formatDecimal(openRisk.totalOpenRiskPercent, 1)}%",
                                severity = if (openRisk.totalOpenRiskPercent >= 5.0) RiskSeverity.DANGER
                                else if (openRisk.hasCorrelationWarning) RiskSeverity.CAUTION
                                else RiskSeverity.SAFE
                            )
                        }
                    }

                    if (drawdown.dailyBreached || drawdown.weeklyBreached) {
                        Text(
                            text = "هشدار واقعی: سقف ضرر ${if (drawdown.dailyBreached) "روزانه" else "هفتگی"} لمس شده است؛ توقف معامله مؤثرترین راه جلوگیری از افت بیشتر است.",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.risk,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ضمیمه کردن خلاصه سبد و ژورنال",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "در صورت فعال‌بودن هوش مصنوعی، فقط اعداد خلاصه برای تحلیل بهتر ارسال می‌شود",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = attachContext,
                            onCheckedChange = onToggleAttachContext,
                            modifier = Modifier.testTag("ai_attach_context_switch")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SnapshotMiniMetric(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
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

@Composable
private fun ChatBubbleItem(message: AiChatMessage) {
    val semantic = LocalShieldColors.current
    val isUser = message.role == AiChatRole.USER
    val isSystem = message.role == AiChatRole.SYSTEM_NOTICE

    val containerColor = when {
        isUser -> MaterialTheme.colorScheme.primaryContainer
        isSystem -> semantic.cautionContainer.copy(alpha = 0.72f)
        else -> MaterialTheme.colorScheme.surface
    }
    val borderStroke = when {
        isUser -> null
        isSystem -> BorderStroke(1.dp, semantic.caution.copy(alpha = 0.35f))
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isUser) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        Surface(
            color = containerColor,
            border = borderStroke,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 4.dp else 18.dp,
                bottomEnd = if (isUser) 18.dp else 4.dp
            ),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isSystem) {
                    Text(
                        text = "پیام سیستم",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.caution,
                        fontWeight = FontWeight.Bold
                    )
                } else if (!isUser) {
                    Text(
                        text = if (message.tier == AiTier.PRO) "تحلیل تخصصی (Pro)" else "پاسخ عادی",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (message.tier == AiTier.PRO) semantic.gold else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (isUser && message.hasImageAttachment) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = RiscoIcons.ImageIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "اسکرین‌شات چارت ضمیمه شد",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface
                )
                LtrMonoText(
                    text = NumberFormatUtils.formatTime(message.timestampMs),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun ThinkingBubble() {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterEnd
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                Text(
                    text = "در حال تحلیل و نوشتن پاسخ...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
