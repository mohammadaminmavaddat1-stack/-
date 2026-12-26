package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LivePriceQuote
import com.example.data.LiveUsdtTomanQuote
import com.example.domain.NumberFormatUtils
import com.example.ui.theme.LocalShieldColors
import kotlin.math.roundToInt

/**
 * Animated continuously flowing global market pulse ticker bar with pulsing live dot.
 * Shows live BTC, ETH, BNB, SOL, Gold (XAU), and Tether/Toman moving gently inside the app.
 */
@Composable
fun LiveGlobalPulseMarquee(
    livePrices: List<LivePriceQuote>,
    usdtTomanQuote: LiveUsdtTomanQuote?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalShieldColors.current
    val tickerItems = remember(livePrices, usdtTomanQuote) {
        val list = mutableListOf<Triple<String, String, Double?>>()
        usdtTomanQuote?.let {
            list.add(Triple("تتر", "${NumberFormatUtils.formatDecimal(it.priceToman, 0)} ت", it.change24hPercent))
        }
        val featured = listOf("BTC/USDT", "ETH/USDT", "BNB/USDT", "XAU/USDT", "SOL/USDT", "XRP/USDT")
        featured.forEach { sym ->
            livePrices.firstOrNull { it.symbol == sym }?.let { q ->
                val short = when (sym) {
                    "XAU/USDT" -> "طلا"
                    else -> sym.substringBefore("/")
                }
                list.add(Triple(short, "$${NumberFormatUtils.formatPrice(q.priceUsd)}", q.change24hPercent))
            }
        }
        if (list.isEmpty()) {
            list.add(Triple("نبض بازار جهانی", "در حال اتصال زنده...", null))
        }
        list
    }

    val infiniteTransition = rememberInfiniteTransition(label = "global_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_dot_alpha"
    )
    val scrollFraction by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "marquee_scroll"
    )

    var trackWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, RiscoMintAccent.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("global_pulse_marquee")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Fixed Live Indicator badge
            Surface(
                color = RiscoMintAccent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .alpha(pulseAlpha)
                            .clip(CircleShape)
                            .background(RiscoMintAccent)
                    )
                    Text(
                        text = "نبض زنده",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = RiscoMintAccent,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Smooth continuously moving ticker track
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .onSizeChanged { trackWidthPx = it.width }
            ) {
                val estimatedContentPx = with(density) { (tickerItems.size * 124).dp.toPx() }.coerceAtLeast(300f)
                val offsetPx = if (trackWidthPx > 0 && tickerItems.size > 1) {
                    val distance = estimatedContentPx
                    ((scrollFraction * distance) - (distance * 0.1f)).roundToInt()
                } else {
                    0
                }
                Row(
                    modifier = Modifier.offset { IntOffset(x = offsetPx % (estimatedContentPx.toInt().coerceAtLeast(1)), y = 0) },
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val repeated = if (tickerItems.size > 1) tickerItems + tickerItems else tickerItems
                    repeated.forEach { (symbol, priceText, change) ->
                        val up = (change ?: 0.0) >= 0.0
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            val iconTicker = when (symbol) {
                                "تتر" -> "USDT"
                                "طلا" -> "XAU"
                                else -> symbol
                            }
                            if (symbol != "نبض بازار جهانی") {
                                CryptoCoinIcon(symbol = iconTicker, size = 16.dp)
                            }
                            Text(
                                text = symbol,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            LtrMonoText(
                                text = priceText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            change?.let { pct ->
                                LtrMonoText(
                                    text = "${if (up) "+" else ""}${NumberFormatUtils.formatDecimal(pct, 1)}%",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (up) semantic.profit else semantic.risk
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
