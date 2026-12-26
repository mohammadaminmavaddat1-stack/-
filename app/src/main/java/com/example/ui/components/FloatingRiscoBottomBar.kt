package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.APP_OWNER_EMAIL
import com.example.ui.ShieldTab
import com.example.ui.theme.RiscoIcons

val RiscoMintAccent = Color(0xFF10D98E)
val RiscoMintDarkInk = Color(0xFF0A1712)

data class RiscoFloatingNavItem(
    val tab: ShieldTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

val RiscoFloatingNavItems = listOf(
    RiscoFloatingNavItem(
        tab = ShieldTab.DASHBOARD,
        label = "خانه",
        selectedIcon = RiscoIcons.HomeFilled,
        unselectedIcon = RiscoIcons.HomeOutlined,
        testTag = "nav_home"
    ),
    RiscoFloatingNavItem(
        tab = ShieldTab.MARKETS,
        label = "بازارها",
        selectedIcon = RiscoIcons.BarChart,
        unselectedIcon = RiscoIcons.BarChart,
        testTag = "nav_markets"
    ),
    RiscoFloatingNavItem(
        tab = ShieldTab.TRADE,
        label = "معامله",
        selectedIcon = RiscoIcons.SwapVert,
        unselectedIcon = RiscoIcons.SwapVert,
        testTag = "nav_trade"
    ),
    RiscoFloatingNavItem(
        tab = ShieldTab.EASY_BUY,
        label = "خرید آسان",
        selectedIcon = RiscoIcons.Bolt,
        unselectedIcon = RiscoIcons.Bolt,
        testTag = "nav_easy_buy"
    ),
    RiscoFloatingNavItem(
        tab = ShieldTab.WALLET,
        label = "کیف پول",
        selectedIcon = RiscoIcons.WalletOutlined,
        unselectedIcon = RiscoIcons.WalletOutlined,
        testTag = "nav_wallet"
    )
)

/**
 * Floating pill-shaped bottom navigation bar matching the attached reference screenshot:
 * - Dark obsidian frosted pill in dark mode (clean crisp light pill in light mode)
 * - Active tab highlights with the bright mint-green badge (#10D98E)
 * - 5 RTL tabs: خانه، بازارها، معامله، خرید آسان، کیف پول
 */
@Composable
fun FloatingRiscoBottomBar(
    selectedTab: ShieldTab,
    onSelectTab: (ShieldTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminanceApprox() < 0.4f
    val pillColor = if (isDark) Color(0xFF14181B) else Color(0xFFFFFFFF)
    val pillBorder = if (isDark) Color.White.copy(alpha = 0.09f) else Color(0xFFD2DCE4)
    val inactiveColor = if (isDark) Color(0xFFD0D7DE) else Color(0xFF526270)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = pillColor,
            shape = RoundedCornerShape(36.dp),
            border = BorderStroke(1.dp, pillBorder),
            shadowElevation = if (isDark) 12.dp else 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 10.dp,
                    shape = RoundedCornerShape(36.dp),
                    ambientColor = Color.Black.copy(alpha = 0.3f),
                    spotColor = Color.Black.copy(alpha = 0.3f)
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RiscoFloatingNavItems.forEach { item ->
                    val selected = selectedTab == item.tab
                    val textColor by animateColorAsState(
                        targetValue = if (selected) RiscoMintAccent else inactiveColor,
                        animationSpec = tween(180),
                        label = "nav_text_color"
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true, color = RiscoMintAccent.copy(alpha = 0.25f)),
                                onClick = { onSelectTab(item.tab) }
                            )
                            .padding(vertical = 6.dp, horizontal = 2.dp)
                            .height(52.dp)
                            .testTag(item.testTag)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(if (selected) 32.dp else 26.dp)
                                .then(
                                    if (selected) {
                                        Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(RiscoMintAccent)
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                                tint = if (selected) RiscoMintDarkInk else inactiveColor,
                                modifier = Modifier.size(if (selected) 20.dp else 22.dp)
                            )
                            if (selected && item.tab == ShieldTab.DASHBOARD) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .size(width = 2.dp, height = 6.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(RiscoMintDarkInk)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = item.label,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Bright mint-green circular support button positioned on the left side above the floating bar
 * (matching the user's attached screenshot). Tapping opens email support directly to owner email.
 */
@Composable
fun SupportHeadsetFab(
    userEmail: String?,
    onNoEmailAppFallback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Surface(
        onClick = { openSupportEmail(context, userEmail, onNoEmailAppFallback) },
        color = RiscoMintAccent,
        shape = CircleShape,
        shadowElevation = 10.dp,
        modifier = modifier
            .size(56.dp)
            .testTag("support_headset_fab")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = RiscoIcons.HeadsetMic,
                contentDescription = "پشتیبانی ایمیلی ریسکو",
                tint = RiscoMintDarkInk,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

fun openSupportEmail(
    context: Context,
    userEmail: String?,
    onFallback: (String) -> Unit
) {
    val subject = "پشتیبانی اپلیکیشن ریسکو (گزارش مشکل یا سؤال)"
    val body = buildString {
        appendLine("سلام پشتیبانی ریسکو،")
        appendLine()
        appendLine("توضیح مشکل یا درخواست من:")
        appendLine()
        appendLine("---")
        appendLine("ایمیل حساب: ${userEmail?.ifBlank { "ثبت نشده" } ?: "ثبت نشده"}")
        appendLine("نسخه برنامه: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
    }
    val mailUri = Uri.parse(
        "mailto:$APP_OWNER_EMAIL?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}"
    )
    val intent = Intent(Intent.ACTION_SENDTO, mailUri)
    val launched = runCatching {
        context.startActivity(intent)
    }.isSuccess
    if (!launched) {
        onFallback(APP_OWNER_EMAIL)
    }
}

private fun Color.luminanceApprox(): Float =
    0.299f * red + 0.587f * green + 0.114f * blue
