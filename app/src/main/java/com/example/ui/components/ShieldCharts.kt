package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BucketEmergencyColor
import com.example.ui.theme.BucketRiskColor
import com.example.ui.theme.BucketSafeColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalShieldColors

@Composable
fun SafetyScoreGauge(
    score: Int,
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp
) {
    val animatedSweep by animateFloatAsState(
        targetValue = (score.coerceIn(0, 100) / 100f) * 260f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "safety_score_sweep"
    )

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 10.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            // Track
            drawArc(
                color = Color.White.copy(alpha = 0.14f),
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            // Active Sweep
            if (animatedSweep > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to accentColor.copy(alpha = 0.7f),
                        0.5f to accentColor,
                        1f to accentColor
                    ),
                    startAngle = 140f,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = score.toString(),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = Color.White
            )
            Text(
                text = "از 100",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f)
            )
        }
    }
}

@Composable
fun AllocationDonutChart(
    emergencyFund: Double,
    safeAssets: Double,
    riskCapital: Double,
    modifier: Modifier = Modifier,
    size: Dp = 148.dp
) {
    val total = (emergencyFund + safeAssets + riskCapital).coerceAtLeast(0.0)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    val emergTarget = if (total > 0) (emergencyFund / total * 360.0).toFloat() else 0f
    val safeTarget = if (total > 0) (safeAssets / total * 360.0).toFloat() else 0f
    val riskTarget = if (total > 0) (riskCapital / total * 360.0).toFloat() else 0f

    val emergSweep by animateFloatAsState(emergTarget, spring(stiffness = Spring.StiffnessLow), label = "e")
    val safeSweep by animateFloatAsState(safeTarget, spring(stiffness = Spring.StiffnessLow), label = "s")
    val riskSweep by animateFloatAsState(riskTarget, spring(stiffness = Spring.StiffnessLow), label = "r")

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 18.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            if (total <= 0.0) {
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx)
                )
            } else {
                val gap = 3f
                var start = -90f
                if (emergSweep > 0.5f) {
                    drawArc(
                        color = BucketEmergencyColor,
                        startAngle = start,
                        sweepAngle = (emergSweep - gap).coerceAtLeast(1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                    )
                    start += emergSweep
                }
                if (safeSweep > 0.5f) {
                    drawArc(
                        color = BucketSafeColor,
                        startAngle = start,
                        sweepAngle = (safeSweep - gap).coerceAtLeast(1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                    )
                    start += safeSweep
                }
                if (riskSweep > 0.5f) {
                    drawArc(
                        color = BucketRiskColor,
                        startAngle = start,
                        sweepAngle = (riskSweep - gap).coerceAtLeast(1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (total > 0) "${((emergencyFund + safeAssets) / total * 100).toInt()}%" else "—",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "امن",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun RiskRewardBar(
    riskRatio: Double,
    modifier: Modifier = Modifier
) {
    val shieldColors = LocalShieldColors.current
    val riskFraction = if (riskRatio > 0.0) {
        (1.0 / (1.0 + riskRatio)).toFloat().coerceIn(0.12f, 0.85f)
    } else 0.5f

    val animRisk by animateFloatAsState(
        targetValue = riskFraction,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "rr_bar"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
    ) {
        val gap = 4.dp.toPx()
        val riskWidth = (size.width - gap) * animRisk
        val rewardWidth = (size.width - gap) - riskWidth
        val radius = CornerRadius(7.dp.toPx(), 7.dp.toPx())

        drawRoundRect(
            color = shieldColors.risk,
            topLeft = Offset.Zero,
            size = Size(riskWidth.coerceAtLeast(8f), size.height),
            cornerRadius = radius
        )
        drawRoundRect(
            color = shieldColors.profit,
            topLeft = Offset(riskWidth + gap, 0f),
            size = Size(rewardWidth.coerceAtLeast(8f), size.height),
            cornerRadius = radius
        )
    }
}

@Composable
fun EquityCurveChart(
    curve: List<Double>,
    initialBalance: Double,
    modifier: Modifier = Modifier
) {
    val shieldColors = LocalShieldColors.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val isPositive = (curve.lastOrNull() ?: initialBalance) >= initialBalance
    val lineColor = if (isPositive) shieldColors.profit else shieldColors.risk

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(190.dp)
    ) {
        if (curve.size < 2) return@Canvas
        val minVal = minOf(curve.minOrNull() ?: initialBalance, initialBalance * 0.92)
        val maxVal = maxOf(curve.maxOrNull() ?: initialBalance, initialBalance * 1.08)
        val range = (maxVal - minVal).coerceAtLeast(1.0)

        val padH = 10.dp.toPx()
        val padV = 16.dp.toPx()
        val usableW = size.width - padH * 2
        val usableH = size.height - padV * 2

        fun xFor(index: Int): Float = padH + (index.toFloat() / (curve.size - 1)) * usableW
        fun yFor(value: Double): Float = padV + ((maxVal - value) / range).toFloat() * usableH

        // Subtle horizontal grid lines
        repeat(4) { i ->
            val y = padV + (i / 3f) * usableH
            drawLine(
                color = gridColor.copy(alpha = 0.55f),
                start = Offset(padH, y),
                end = Offset(size.width - padH, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        // Initial balance dashed baseline
        val baseY = yFor(initialBalance)
        drawLine(
            color = shieldColors.gold.copy(alpha = 0.85f),
            start = Offset(padH, baseY),
            end = Offset(size.width - padH, baseY),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
        )

        val linePath = Path()
        val fillPath = Path()
        curve.forEachIndexed { idx, value ->
            val x = xFor(idx)
            val y = yFor(value)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height - padV)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(xFor(curve.lastIndex), size.height - padV)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                0f to lineColor.copy(alpha = 0.28f),
                1f to Color.Transparent
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // End marker
        val lastX = xFor(curve.lastIndex)
        val lastY = yFor(curve.last())
        drawCircle(color = Color.White, radius = 6.dp.toPx(), center = Offset(lastX, lastY))
        drawCircle(color = lineColor, radius = 4.dp.toPx(), center = Offset(lastX, lastY))
    }
}

@Composable
fun DualEquityCurveChart(
    curveA: List<Double>,
    curveB: List<Double>,
    initialBalance: Double,
    colorA: Color,
    colorB: Color,
    modifier: Modifier = Modifier
) {
    val semantic = LocalShieldColors.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(200.dp)
    ) {
        if (curveA.size < 2 || curveB.size < 2) return@Canvas
        val combined = curveA + curveB
        val minVal = minOf(combined.minOrNull() ?: initialBalance, initialBalance * 0.85)
        val maxVal = maxOf(combined.maxOrNull() ?: initialBalance, initialBalance * 1.15)
        val range = (maxVal - minVal).coerceAtLeast(1.0)

        val padH = 10.dp.toPx()
        val padV = 16.dp.toPx()
        val usableW = size.width - padH * 2
        val usableH = size.height - padV * 2

        val maxIdx = maxOf(curveA.lastIndex, curveB.lastIndex).coerceAtLeast(1)
        fun xFor(index: Int): Float = padH + (index.toFloat() / maxIdx) * usableW
        fun yFor(value: Double): Float = padV + ((maxVal - value) / range).toFloat() * usableH

        repeat(4) { i ->
            val y = padV + (i / 3f) * usableH
            drawLine(
                color = gridColor.copy(alpha = 0.55f),
                start = Offset(padH, y),
                end = Offset(size.width - padH, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        val baseY = yFor(initialBalance)
        drawLine(
            color = semantic.gold.copy(alpha = 0.8f),
            start = Offset(padH, baseY),
            end = Offset(size.width - padH, baseY),
            strokeWidth = 1.4.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
        )

        fun drawCurve(points: List<Double>, strokeColor: Color, strokeWidthDp: Float) {
            val path = Path()
            points.forEachIndexed { idx, value ->
                val x = xFor(idx)
                val y = yFor(value)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = strokeColor,
                style = Stroke(width = strokeWidthDp.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            val lx = xFor(points.lastIndex)
            val ly = yFor(points.last())
            drawCircle(color = Color.White, radius = 5.dp.toPx(), center = Offset(lx, ly))
            drawCircle(color = strokeColor, radius = 3.5.dp.toPx(), center = Offset(lx, ly))
        }

        drawCurve(curveB, colorB, 2.3f)
        drawCurve(curveA, colorA, 2.8f)
    }
}
