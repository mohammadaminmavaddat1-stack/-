package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Extracts the base ticker from any trading pair or exchange symbol.
 * Examples: "BTC/USDT" -> "BTC", "PAXGUSDT" -> "PAXG", "xau-usd" -> "XAU".
 */
fun baseTickerOf(symbol: String): String {
    val clean = symbol.trim().uppercase()
    if (clean.isEmpty()) return "?"
    val raw = clean
        .substringBefore("/")
        .substringBefore("-")
        .substringBefore(" ")
    return when {
        raw == "PAXG" || raw == "PAXGUSDT" || raw == "PAXGTMN" || raw == "GOLD" || raw == "XAUUSDT" -> "XAU"
        raw.endsWith("USDT") && raw.length > 4 -> raw.removeSuffix("USDT")
        raw.endsWith("TMN") && raw.length > 3 -> raw.removeSuffix("TMN")
        raw.endsWith("IRT") && raw.length > 3 -> raw.removeSuffix("IRT")
        raw.endsWith("USD") && raw.length > 3 -> raw.removeSuffix("USD")
        else -> raw
    }
}

/**
 * Displays a crisp, zero-asset circular branded icon for every supported cryptocurrency,
 * digital gold (XAU/PAXG), stablecoin, and major FX currency.
 * Rendered purely with Jetpack Compose Canvas vectors to keep APK size minimal and edges razor-sharp.
 */
@Composable
fun CryptoCoinIcon(
    symbol: String,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
    contentDescriptionText: String? = null
) {
    val ticker = remember(symbol) { baseTickerOf(symbol) }
    val sizeSp = (size.value * 0.44f).coerceAtLeast(8f)
    val a11yLabel = contentDescriptionText ?: "آیکون $ticker"

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .semantics { contentDescription = a11yLabel }
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val r = this.size.minDimension / 2f
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val subtleRim = Color.White.copy(alpha = 0.22f)

            when (ticker) {
                "BTC" -> {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFFFFA726), Color(0xFFF7931A), Color(0xFFE07A0E)),
                            start = Offset.Zero,
                            end = Offset(this.size.width, this.size.height)
                        ),
                        radius = r,
                        center = c
                    )
                }

                "USDT" -> {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF2DC296), Color(0xFF26A17B), Color(0xFF1A8463)),
                            start = Offset.Zero,
                            end = Offset(this.size.width, this.size.height)
                        ),
                        radius = r,
                        center = c
                    )
                    drawTetherMark(c, r)
                }

                "ETH" -> {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFFDDE2EC), Color(0xFFAEB6C8), Color(0xFF7D879F)),
                            start = Offset(0f, 0f),
                            end = Offset(this.size.width, this.size.height)
                        ),
                        radius = r,
                        center = c
                    )
                    drawEthDiamond(c, r)
                }

                "XAU" -> {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color(0xFFFFE566),
                                Color(0xFFE7B11A),
                                Color(0xFFFFF099),
                                Color(0xFFB8860B),
                                Color(0xFFFFE566)
                            ),
                            center = c
                        ),
                        radius = r,
                        center = c
                    )
                    // Inner dark-gold ring resembling PAXG gold coin emblem
                    drawCircle(
                        color = Color(0xFF1C1A12),
                        radius = r * 0.62f,
                        center = c,
                        style = Stroke(width = r * 0.16f)
                    )
                    drawCircle(
                        color = Color(0xFFFFDC4A),
                        radius = r * 0.42f,
                        center = c
                    )
                }

                "BNB" -> {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFFFCD535), Color(0xFFF3BA2F), Color(0xFFDDA116)),
                            start = Offset.Zero,
                            end = Offset(this.size.width, this.size.height)
                        ),
                        radius = r,
                        center = c
                    )
                    drawBnbDiamond(c, r)
                }

                "SOL" -> {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF9945FF), Color(0xFF49A6E9), Color(0xFF14F195)),
                            start = Offset(0f, this.size.height),
                            end = Offset(this.size.width, 0f)
                        ),
                        radius = r,
                        center = c
                    )
                    drawSolanaBars(c, r)
                }

                "XRP" -> {
                    drawCircle(color = Color(0xFF12151A), radius = r, center = c)
                    drawCircle(color = subtleRim, radius = r - 0.8f, center = c, style = Stroke(width = 1.4f))
                    drawXrpCross(c, r)
                }

                "TON" -> {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF2CB5FF), Color(0xFF0098EA), Color(0xFF0077C2)),
                            start = Offset.Zero,
                            end = Offset(this.size.width, this.size.height)
                        ),
                        radius = r,
                        center = c
                    )
                    drawTonTriangle(c, r)
                }

                "TRX" -> {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFFFF3847), Color(0xFFEB0029), Color(0xFFB8001E)),
                            start = Offset.Zero,
                            end = Offset(this.size.width, this.size.height)
                        ),
                        radius = r,
                        center = c
                    )
                    drawTronMark(c, r)
                }

                "ADA" -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF1856D6), Color(0xFF0033AD)),
                            center = c,
                            radius = r
                        ),
                        radius = r,
                        center = c
                    )
                    drawCardanoDots(c, r)
                }

                "DOGE" -> {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFFD9BE4A), Color(0xFFC2A633), Color(0xFF9F8520)),
                            start = Offset.Zero,
                            end = Offset(this.size.width, this.size.height)
                        ),
                        radius = r,
                        center = c
                    )
                }

                "AVAX" -> {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFFFF5556), Color(0xFFE84142), Color(0xFFC52627)),
                            start = Offset.Zero,
                            end = Offset(this.size.width, this.size.height)
                        ),
                        radius = r,
                        center = c
                    )
                    drawAvaxPeak(c, r)
                }

                "LINK" -> {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF4778F5), Color(0xFF2A5ADA), Color(0xFF1C3FA8)),
                            start = Offset.Zero,
                            end = Offset(this.size.width, this.size.height)
                        ),
                        radius = r,
                        center = c
                    )
                    drawHexagonStroke(c, r * 0.56f, Color.White, r * 0.14f)
                }

                "DOT" -> {
                    drawCircle(color = Color(0xFF1B1821), radius = r, center = c)
                    drawCircle(color = Color(0xFFE6007A).copy(alpha = 0.7f), radius = r - 1f, center = c, style = Stroke(width = 1.6f))
                    drawPolkadotRing(c, r)
                }

                "LTC" -> {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF4D77BD), Color(0xFF345D9D), Color(0xFF234275)),
                            start = Offset.Zero,
                            end = Offset(this.size.width, this.size.height)
                        ),
                        radius = r,
                        center = c
                    )
                }

                "SUI" -> {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF6FB8FF), Color(0xFF4DA2FF), Color(0xFF2678DC)),
                            start = Offset.Zero,
                            end = Offset(this.size.width, this.size.height)
                        ),
                        radius = r,
                        center = c
                    )
                    drawSuiDrop(c, r)
                }

                "NEAR" -> {
                    drawCircle(color = Color(0xFF14181F), radius = r, center = c)
                    drawCircle(color = subtleRim, radius = r - 0.8f, center = c, style = Stroke(width = 1.4f))
                }

                "BCH" -> {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF22D49F), Color(0xFF0AC18E), Color(0xFF06936C)),
                            start = Offset.Zero,
                            end = Offset(this.size.width, this.size.height)
                        ),
                        radius = r,
                        center = c
                    )
                }

                "UNI" -> {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFFFF429F), Color(0xFFFF007A), Color(0xFFC9005F)),
                            start = Offset.Zero,
                            end = Offset(this.size.width, this.size.height)
                        ),
                        radius = r,
                        center = c
                    )
                }

                "ATOM" -> {
                    drawCircle(color = Color(0xFF2E3148), radius = r, center = c)
                    drawCircle(color = subtleRim, radius = r - 0.8f, center = c, style = Stroke(width = 1.2f))
                    drawAtomOrbits(c, r)
                }

                "ARB" -> {
                    drawCircle(color = Color(0xFF213147), radius = r, center = c)
                    drawHexagonStroke(c, r * 0.72f, Color(0xFF28A0F0), r * 0.09f)
                }

                "OP" -> {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFFFF3047), Color(0xFFFF0420), Color(0xFFC70016)),
                            start = Offset.Zero,
                            end = Offset(this.size.width, this.size.height)
                        ),
                        radius = r,
                        center = c
                    )
                }

                "SHIB" -> {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFFFFB73B), Color(0xFFFF9309), Color(0xFFE05200)),
                            start = Offset.Zero,
                            end = Offset(this.size.width, this.size.height)
                        ),
                        radius = r,
                        center = c
                    )
                    drawCircle(
                        color = Color(0xFFD9261C),
                        radius = r * 0.78f,
                        center = c,
                        style = Stroke(width = r * 0.12f)
                    )
                }

                "USDC" -> {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF3E8BE0), Color(0xFF2775CA), Color(0xFF1A58A0)),
                            start = Offset.Zero,
                            end = Offset(this.size.width, this.size.height)
                        ),
                        radius = r,
                        center = c
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.75f),
                        radius = r * 0.68f,
                        center = c,
                        style = Stroke(width = r * 0.09f)
                    )
                }

                "DAI" -> {
                    drawCircle(color = Color(0xFFF5AC37), radius = r, center = c)
                }

                "EUR" -> {
                    drawCircle(color = Color(0xFF1D4ED8), radius = r, center = c)
                }

                "GBP" -> {
                    drawCircle(color = Color(0xFF4338CA), radius = r, center = c)
                }

                "JPY" -> {
                    drawCircle(color = Color(0xFFDC2626), radius = r, center = c)
                }

                "CHF" -> {
                    drawCircle(color = Color(0xFFB91C1C), radius = r, center = c)
                }

                "CAD" -> {
                    drawCircle(color = Color(0xFFEA580C), radius = r, center = c)
                }

                "AUD" -> {
                    drawCircle(color = Color(0xFF0F766E), radius = r, center = c)
                }

                else -> {
                    val palette = listOf(
                        Color(0xFF2563EB),
                        Color(0xFF059669),
                        Color(0xFF7C3AED),
                        Color(0xFFD97706),
                        Color(0xFF0891B2),
                        Color(0xFFBE185D)
                    )
                    val bg = palette[abs(ticker.hashCode()) % palette.size]
                    drawCircle(color = bg, radius = r, center = c)
                }
            }
        }

        // Crisp typographic glyph overlays for coins where the glyph itself is the iconic mark
        val glyph: Pair<String, Color>? = when (ticker) {
            "BTC" -> "₿" to Color.White
            "BCH" -> "₿" to Color.White
            "DOGE" -> "Ð" to Color.White
            "LTC" -> "Ł" to Color.White
            "USDC" -> "$" to Color.White
            "DAI" -> "◈" to Color.White
            "NEAR" -> "N" to Color.White
            "ARB" -> "A" to Color.White
            "OP" -> "OP" to Color.White
            "UNI" -> "U" to Color.White
            "SHIB" -> "SH" to Color.White
            "EUR" -> "€" to Color.White
            "GBP" -> "£" to Color.White
            "JPY" -> "¥" to Color.White
            "CHF" -> "Fr" to Color.White
            "CAD" -> "C$" to Color.White
            "AUD" -> "A$" to Color.White
            "USDT", "ETH", "XAU", "BNB", "SOL", "XRP", "TON", "TRX", "ADA", "AVAX", "LINK", "DOT", "SUI", "ATOM" -> null
            else -> ticker.take(2) to Color.White
        }

        if (glyph != null) {
            val scaleFactor = if (glyph.first.length >= 2) 0.72f else 1.0f
            Text(
                text = glyph.first,
                color = glyph.second,
                fontSize = (sizeSp * scaleFactor).sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

private fun DrawScope.drawTetherMark(c: Offset, r: Float) {
    val white = Color.White
    // Top horizontal bar
    drawRoundRect(
        color = white,
        topLeft = Offset(c.x - r * 0.48f, c.y - r * 0.46f),
        size = Size(r * 0.96f, r * 0.19f),
        cornerRadius = CornerRadius(r * 0.04f, r * 0.04f)
    )
    // Vertical stem
    drawRect(
        color = white,
        topLeft = Offset(c.x - r * 0.11f, c.y - r * 0.28f),
        size = Size(r * 0.22f, r * 0.80f)
    )
    // Iconic horizontal ring crossing the stem
    drawOval(
        color = white,
        topLeft = Offset(c.x - r * 0.56f, c.y - r * 0.14f),
        size = Size(r * 1.12f, r * 0.26f),
        style = Stroke(width = r * 0.11f)
    )
}

private fun DrawScope.drawEthDiamond(c: Offset, r: Float) {
    val top = Offset(c.x, c.y - r * 0.68f)
    val midLeft = Offset(c.x - r * 0.44f, c.y + r * 0.02f)
    val midRight = Offset(c.x + r * 0.44f, c.y + r * 0.02f)
    val midCenter = Offset(c.x, c.y + r * 0.22f)
    val bottom = Offset(c.x, c.y + r * 0.70f)

    // Upper left facet (dark)
    drawPath(Path().apply {
        moveTo(top.x, top.y); lineTo(midLeft.x, midLeft.y); lineTo(midCenter.x, midCenter.y); close()
    }, color = Color(0xFF393E4F))
    // Upper right facet (charcoal)
    drawPath(Path().apply {
        moveTo(top.x, top.y); lineTo(midRight.x, midRight.y); lineTo(midCenter.x, midCenter.y); close()
    }, color = Color(0xFF1F2330))
    // Lower left facet
    val gapY = r * 0.09f
    drawPath(Path().apply {
        moveTo(midLeft.x, midLeft.y + gapY); lineTo(midCenter.x, midCenter.y + gapY); lineTo(bottom.x, bottom.y); close()
    }, color = Color(0xFF474E64))
    // Lower right facet
    drawPath(Path().apply {
        moveTo(midRight.x, midRight.y + gapY); lineTo(midCenter.x, midCenter.y + gapY); lineTo(bottom.x, bottom.y); close()
    }, color = Color(0xFF232735))
}

private fun DrawScope.drawBnbDiamond(c: Offset, r: Float) {
    val white = Color.White
    val d = r * 0.16f
    // Outer diamond stroke segments represented cleanly as rotated squares
    rotate(degrees = 45f, pivot = c) {
        drawRect(
            color = white,
            topLeft = Offset(c.x - r * 0.40f, c.y - r * 0.40f),
            size = Size(r * 0.80f, r * 0.80f),
            style = Stroke(width = d)
        )
        drawRect(
            color = white,
            topLeft = Offset(c.x - r * 0.15f, c.y - r * 0.15f),
            size = Size(r * 0.30f, r * 0.30f)
        )
    }
    // Small cutout notches along sides for authentic Binance silhouette
    val bg = Color(0xFFF3BA2F)
    drawCircle(color = bg, radius = r * 0.11f, center = Offset(c.x - r * 0.29f, c.y - r * 0.29f))
    drawCircle(color = bg, radius = r * 0.11f, center = Offset(c.x + r * 0.29f, c.y - r * 0.29f))
    drawCircle(color = bg, radius = r * 0.11f, center = Offset(c.x - r * 0.29f, c.y + r * 0.29f))
    drawCircle(color = bg, radius = r * 0.11f, center = Offset(c.x + r * 0.29f, c.y + r * 0.29f))
}

private fun DrawScope.drawSolanaBars(c: Offset, r: Float) {
    val white = Color.White
    val barH = r * 0.17f
    val skew = r * 0.15f
    val halfW = r * 0.48f
    listOf(-r * 0.32f, 0f, r * 0.32f).forEachIndexed { idx, dy ->
        val path = Path().apply {
            if (idx == 1) {
                moveTo(c.x - halfW, c.y + dy - barH / 2f)
                lineTo(c.x + halfW - skew, c.y + dy - barH / 2f)
                lineTo(c.x + halfW, c.y + dy + barH / 2f)
                lineTo(c.x - halfW + skew, c.y + dy + barH / 2f)
            } else {
                moveTo(c.x - halfW + skew, c.y + dy - barH / 2f)
                lineTo(c.x + halfW, c.y + dy - barH / 2f)
                lineTo(c.x + halfW - skew, c.y + dy + barH / 2f)
                lineTo(c.x - halfW, c.y + dy + barH / 2f)
            }
            close()
        }
        drawPath(path, color = white)
    }
}

private fun DrawScope.drawXrpCross(c: Offset, r: Float) {
    val stroke = Stroke(width = r * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val top = Path().apply {
        moveTo(c.x - r * 0.45f, c.y - r * 0.40f)
        quadraticTo(c.x, c.y + r * 0.12f, c.x + r * 0.45f, c.y - r * 0.40f)
    }
    val bottom = Path().apply {
        moveTo(c.x - r * 0.45f, c.y + r * 0.40f)
        quadraticTo(c.x, c.y - r * 0.12f, c.x + r * 0.45f, c.y + r * 0.40f)
    }
    drawPath(top, color = Color.White, style = stroke)
    drawPath(bottom, color = Color.White, style = stroke)
}

private fun DrawScope.drawTonTriangle(c: Offset, r: Float) {
    val stroke = Stroke(width = r * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val path = Path().apply {
        moveTo(c.x - r * 0.48f, c.y - r * 0.30f)
        lineTo(c.x + r * 0.48f, c.y - r * 0.30f)
        lineTo(c.x, c.y + r * 0.56f)
        close()
    }
    drawPath(path, color = Color.White, style = stroke)
    drawLine(
        color = Color.White,
        start = Offset(c.x, c.y - r * 0.30f),
        end = Offset(c.x, c.y + r * 0.56f),
        strokeWidth = r * 0.12f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawTronMark(c: Offset, r: Float) {
    val stroke = Stroke(width = r * 0.11f, join = StrokeJoin.Round)
    val outer = Path().apply {
        moveTo(c.x - r * 0.46f, c.y - r * 0.40f)
        lineTo(c.x + r * 0.52f, c.y - r * 0.12f)
        lineTo(c.x - r * 0.08f, c.y + r * 0.56f)
        close()
    }
    drawPath(outer, color = Color.White, style = stroke)
    drawLine(Color.White, Offset(c.x - r * 0.46f, c.y - r * 0.40f), Offset(c.x + r * 0.08f, c.y - r * 0.02f), strokeWidth = r * 0.09f)
    drawLine(Color.White, Offset(c.x + r * 0.52f, c.y - r * 0.12f), Offset(c.x + r * 0.08f, c.y - r * 0.02f), strokeWidth = r * 0.09f)
    drawLine(Color.White, Offset(c.x - r * 0.08f, c.y + r * 0.56f), Offset(c.x + r * 0.08f, c.y - r * 0.02f), strokeWidth = r * 0.09f)
}

private fun DrawScope.drawCardanoDots(c: Offset, r: Float) {
    val white = Color.White
    for (i in 0 until 6) {
        val angle = (i * 60.0) * PI / 180.0
        drawCircle(
            color = white,
            radius = r * 0.115f,
            center = Offset(c.x + (cos(angle) * r * 0.25f).toFloat(), c.y + (sin(angle) * r * 0.25f).toFloat())
        )
        val outerAngle = (i * 60.0 + 30.0) * PI / 180.0
        drawCircle(
            color = white.copy(alpha = 0.85f),
            radius = r * 0.075f,
            center = Offset(c.x + (cos(outerAngle) * r * 0.54f).toFloat(), c.y + (sin(outerAngle) * r * 0.54f).toFloat())
        )
    }
}

private fun DrawScope.drawAvaxPeak(c: Offset, r: Float) {
    val mainPeak = Path().apply {
        moveTo(c.x - r * 0.54f, c.y + r * 0.42f)
        lineTo(c.x + r * 0.02f, c.y - r * 0.56f)
        lineTo(c.x + r * 0.22f, c.y - r * 0.20f)
        lineTo(c.x - r * 0.16f, c.y + r * 0.42f)
        close()
    }
    val rightPeak = Path().apply {
        moveTo(c.x + r * 0.16f, c.y + r * 0.42f)
        lineTo(c.x + r * 0.34f, c.y + r * 0.08f)
        lineTo(c.x + r * 0.54f, c.y + r * 0.42f)
        close()
    }
    drawPath(mainPeak, color = Color.White)
    drawPath(rightPeak, color = Color.White)
}

private fun DrawScope.drawHexagonStroke(c: Offset, radius: Float, color: Color, strokeWidth: Float) {
    val path = Path()
    for (i in 0 until 6) {
        val angle = (i * 60.0 - 90.0) * PI / 180.0
        val x = c.x + (cos(angle) * radius).toFloat()
        val y = c.y + (sin(angle) * radius).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color = color, style = Stroke(width = strokeWidth, join = StrokeJoin.Round))
}

private fun DrawScope.drawPolkadotRing(c: Offset, r: Float) {
    val pink = Color(0xFFE6007A)
    for (i in 0 until 6) {
        val angle = (i * 60.0) * PI / 180.0
        drawCircle(
            color = if (i % 2 == 0) Color.White else pink,
            radius = r * 0.135f,
            center = Offset(c.x + (cos(angle) * r * 0.44f).toFloat(), c.y + (sin(angle) * r * 0.44f).toFloat())
        )
    }
}

private fun DrawScope.drawSuiDrop(c: Offset, r: Float) {
    val path = Path().apply {
        moveTo(c.x, c.y - r * 0.56f)
        cubicTo(c.x + r * 0.50f, c.y - r * 0.04f, c.x + r * 0.46f, c.y + r * 0.52f, c.x, c.y + r * 0.52f)
        cubicTo(c.x - r * 0.46f, c.y + r * 0.52f, c.x - r * 0.50f, c.y - r * 0.04f, c.x, c.y - r * 0.56f)
        close()
    }
    drawPath(path, color = Color.White)
}

private fun DrawScope.drawAtomOrbits(c: Offset, r: Float) {
    val stroke = Stroke(width = r * 0.075f)
    listOf(0f, 60f, -60f).forEach { deg ->
        rotate(degrees = deg, pivot = c) {
            drawOval(
                color = Color.White.copy(alpha = 0.9f),
                topLeft = Offset(c.x - r * 0.58f, c.y - r * 0.22f),
                size = Size(r * 1.16f, r * 0.44f),
                style = stroke
            )
        }
    }
    drawCircle(color = Color.White, radius = r * 0.13f, center = c)
}
