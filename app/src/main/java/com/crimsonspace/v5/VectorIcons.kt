package com.crimsonspace.v5

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class VectorIconType {
    FLAME,
    BOLT,
    GAUGE,
    BATTERY,
    SHIELD,
    ROCKET,
    GAMEPAD,
    CHIP,
    FLASK,
    POWER,
    GRID,
    CLOCK,
    CHEVRON_RIGHT,
    CLOSE,
    PLUS,
    CHECK,
    SLIDERS,
    CROSSHAIR,
    GYRO,
    WIFI
}

@Composable
fun CrimsonVectorIcon(
    type: VectorIconType,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val sw = (minOf(w, h) * 0.10f).coerceAtLeast(2.2f)
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (type) {
            VectorIconType.FLAME -> {
                val p = Path().apply {
                    moveTo(cx, h * 0.08f)
                    cubicTo(w * 0.78f, h * 0.34f, w * 0.88f, h * 0.62f, w * 0.68f, h * 0.86f)
                    cubicTo(w * 0.58f, h * 0.96f, w * 0.42f, h * 0.96f, w * 0.32f, h * 0.86f)
                    cubicTo(w * 0.12f, h * 0.62f, w * 0.22f, h * 0.34f, cx, h * 0.08f)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
                val inner = Path().apply {
                    moveTo(cx, h * 0.45f)
                    lineTo(w * 0.60f, h * 0.72f)
                    lineTo(cx, h * 0.84f)
                    lineTo(w * 0.40f, h * 0.72f)
                    close()
                }
                drawPath(inner, color = tint)
            }

            VectorIconType.BOLT -> {
                val p = Path().apply {
                    moveTo(w * 0.56f, h * 0.06f)
                    lineTo(w * 0.18f, h * 0.54f)
                    lineTo(w * 0.48f, h * 0.54f)
                    lineTo(w * 0.40f, h * 0.94f)
                    lineTo(w * 0.82f, h * 0.44f)
                    lineTo(w * 0.52f, h * 0.44f)
                    close()
                }
                drawPath(p, color = tint)
            }

            VectorIconType.GAUGE -> {
                val pad = sw * 1.1f
                drawArc(
                    color = tint,
                    startAngle = 145f,
                    sweepAngle = 250f,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = Size(w - pad * 2f, h - pad * 2f),
                    style = stroke
                )
                drawLine(tint, Offset(cx, cy + h * 0.05f), Offset(w * 0.74f, h * 0.32f), strokeWidth = sw, cap = StrokeCap.Round)
                drawCircle(tint, radius = sw * 0.95f, center = Offset(cx, cy + h * 0.05f))
            }

            VectorIconType.BATTERY -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.24f, h * 0.18f),
                    size = Size(w * 0.52f, h * 0.72f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = stroke
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.38f, h * 0.08f),
                    size = Size(w * 0.24f, h * 0.08f),
                    cornerRadius = CornerRadius(2f, 2f)
                )
                drawRect(
                    color = tint,
                    topLeft = Offset(w * 0.35f, h * 0.44f),
                    size = Size(w * 0.30f, h * 0.34f)
                )
            }

            VectorIconType.SHIELD -> {
                val p = Path().apply {
                    moveTo(cx, h * 0.10f)
                    lineTo(w * 0.84f, h * 0.24f)
                    lineTo(w * 0.80f, h * 0.60f)
                    cubicTo(w * 0.74f, h * 0.78f, cx, h * 0.92f, cx, h * 0.92f)
                    cubicTo(cx, h * 0.92f, w * 0.26f, h * 0.78f, w * 0.20f, h * 0.60f)
                    lineTo(w * 0.16f, h * 0.24f)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
                drawLine(tint, Offset(cx, h * 0.30f), Offset(cx, h * 0.68f), strokeWidth = sw * 0.85f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.34f, h * 0.48f), Offset(w * 0.66f, h * 0.48f), strokeWidth = sw * 0.85f, cap = StrokeCap.Round)
            }

            VectorIconType.ROCKET -> {
                val body = Path().apply {
                    moveTo(w * 0.86f, h * 0.14f)
                    cubicTo(w * 0.56f, h * 0.16f, w * 0.34f, h * 0.34f, w * 0.24f, h * 0.60f)
                    lineTo(w * 0.40f, h * 0.76f)
                    cubicTo(w * 0.66f, h * 0.66f, w * 0.84f, h * 0.44f, w * 0.86f, h * 0.14f)
                    close()
                }
                drawPath(body, color = tint, style = stroke)
                drawCircle(tint, radius = w * 0.08f, center = Offset(w * 0.60f, h * 0.40f))
                drawLine(tint, Offset(w * 0.24f, h * 0.60f), Offset(w * 0.12f, h * 0.58f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.40f, h * 0.76f), Offset(w * 0.42f, h * 0.88f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.26f, h * 0.74f), Offset(w * 0.14f, h * 0.86f), strokeWidth = sw, cap = StrokeCap.Round)
            }

            VectorIconType.GAMEPAD -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.10f, h * 0.28f),
                    size = Size(w * 0.80f, h * 0.46f),
                    cornerRadius = CornerRadius(h * 0.22f, h * 0.22f),
                    style = stroke
                )
                drawLine(tint, Offset(w * 0.26f, cy), Offset(w * 0.42f, cy), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.34f, cy - h * 0.08f), Offset(w * 0.34f, cy + h * 0.08f), strokeWidth = sw, cap = StrokeCap.Round)
                drawCircle(tint, radius = sw * 0.75f, center = Offset(w * 0.64f, cy - h * 0.06f))
                drawCircle(tint, radius = sw * 0.75f, center = Offset(w * 0.74f, cy + h * 0.06f))
            }

            VectorIconType.CHIP -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.24f, h * 0.24f),
                    size = Size(w * 0.52f, h * 0.52f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke
                )
                drawRect(
                    color = tint,
                    topLeft = Offset(w * 0.39f, h * 0.39f),
                    size = Size(w * 0.22f, h * 0.22f)
                )
                for (i in 0..2) {
                    val pos = w * (0.32f + i * 0.18f)
                    drawLine(tint, Offset(pos, h * 0.10f), Offset(pos, h * 0.22f), strokeWidth = sw * 0.85f, cap = StrokeCap.Round)
                    drawLine(tint, Offset(pos, h * 0.78f), Offset(pos, h * 0.90f), strokeWidth = sw * 0.85f, cap = StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.10f, pos), Offset(w * 0.22f, pos), strokeWidth = sw * 0.85f, cap = StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.78f, pos), Offset(w * 0.90f, pos), strokeWidth = sw * 0.85f, cap = StrokeCap.Round)
                }
            }

            VectorIconType.FLASK -> {
                val p = Path().apply {
                    moveTo(w * 0.36f, h * 0.14f)
                    lineTo(w * 0.64f, h * 0.14f)
                    moveTo(w * 0.42f, h * 0.14f)
                    lineTo(w * 0.42f, h * 0.40f)
                    lineTo(w * 0.18f, h * 0.82f)
                    lineTo(w * 0.82f, h * 0.82f)
                    lineTo(w * 0.58f, h * 0.40f)
                    lineTo(w * 0.58f, h * 0.14f)
                }
                drawPath(p, color = tint, style = stroke)
                drawLine(tint, Offset(w * 0.29f, h * 0.66f), Offset(w * 0.71f, h * 0.66f), strokeWidth = sw * 0.85f)
            }

            VectorIconType.POWER -> {
                val pad = sw * 1.4f
                drawArc(
                    color = tint,
                    startAngle = -55f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = Size(w - pad * 2f, h - pad * 2f),
                    style = stroke
                )
                drawLine(tint, Offset(cx, h * 0.10f), Offset(cx, h * 0.48f), strokeWidth = sw, cap = StrokeCap.Round)
            }

            VectorIconType.GRID -> {
                val r = w * 0.085f
                for (row in 0..2) {
                    for (col in 0..2) {
                        val x = w * (0.24f + col * 0.26f)
                        val y = h * (0.24f + row * 0.26f)
                        drawCircle(tint, radius = r, center = Offset(x, y))
                    }
                }
            }

            VectorIconType.CLOCK -> {
                drawCircle(tint, radius = minOf(w, h) * 0.38f, center = Offset(cx, cy), style = stroke)
                drawLine(tint, Offset(cx, cy), Offset(cx, h * 0.28f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
                drawLine(tint, Offset(cx, cy), Offset(w * 0.68f, cy), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
            }

            VectorIconType.CHEVRON_RIGHT -> {
                val p = Path().apply {
                    moveTo(w * 0.36f, h * 0.22f)
                    lineTo(w * 0.66f, cy)
                    lineTo(w * 0.36f, h * 0.78f)
                }
                drawPath(p, color = tint, style = stroke)
            }

            VectorIconType.CLOSE -> {
                drawLine(tint, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.24f, h * 0.76f), strokeWidth = sw, cap = StrokeCap.Round)
            }

            VectorIconType.PLUS -> {
                drawLine(tint, Offset(w * 0.20f, cy), Offset(w * 0.80f, cy), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(cx, h * 0.20f), Offset(cx, h * 0.80f), strokeWidth = sw, cap = StrokeCap.Round)
            }

            VectorIconType.CHECK -> {
                val p = Path().apply {
                    moveTo(w * 0.18f, h * 0.54f)
                    lineTo(w * 0.42f, h * 0.76f)
                    lineTo(w * 0.84f, h * 0.26f)
                }
                drawPath(p, color = tint, style = stroke)
            }

            VectorIconType.SLIDERS -> {
                drawLine(tint, Offset(w * 0.18f, h * 0.28f), Offset(w * 0.82f, h * 0.28f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.18f, h * 0.50f), Offset(w * 0.82f, h * 0.50f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.18f, h * 0.72f), Offset(w * 0.82f, h * 0.72f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
                drawCircle(tint, radius = sw * 1.1f, center = Offset(w * 0.36f, h * 0.28f))
                drawCircle(tint, radius = sw * 1.1f, center = Offset(w * 0.66f, h * 0.50f))
                drawCircle(tint, radius = sw * 1.1f, center = Offset(w * 0.44f, h * 0.72f))
            }

            VectorIconType.CROSSHAIR -> {
                drawCircle(tint, radius = minOf(w, h) * 0.30f, center = Offset(cx, cy), style = stroke)
                drawLine(tint, Offset(w * 0.08f, cy), Offset(w * 0.30f, cy), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.70f, cy), Offset(w * 0.92f, cy), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(cx, h * 0.08f), Offset(cx, h * 0.30f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(cx, h * 0.70f), Offset(cx, h * 0.92f), strokeWidth = sw, cap = StrokeCap.Round)
                drawCircle(tint, radius = sw * 0.75f, center = Offset(cx, cy))
            }

            VectorIconType.GYRO -> {
                drawCircle(tint, radius = minOf(w, h) * 0.38f, center = Offset(cx, cy), style = stroke)
                drawOval(
                    color = tint,
                    topLeft = Offset(w * 0.12f, h * 0.34f),
                    size = Size(w * 0.76f, h * 0.32f),
                    style = Stroke(width = sw * 0.75f)
                )
                drawCircle(tint, radius = sw * 0.9f, center = Offset(cx, cy))
            }

            VectorIconType.WIFI -> {
                drawArc(tint, 225f, 90f, false, Offset(w * 0.12f, h * 0.22f), Size(w * 0.76f, h * 0.76f), style = stroke)
                drawArc(tint, 225f, 90f, false, Offset(w * 0.26f, h * 0.36f), Size(w * 0.48f, h * 0.48f), style = stroke)
                drawCircle(tint, radius = sw * 1.0f, center = Offset(cx, h * 0.76f))
            }
        }
    }
}

@Composable
fun ReactorLoadingSpinner(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    val infinite = rememberInfiniteTransition(label = "reactorLoader")
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "angle"
    )
    Canvas(modifier = modifier.size(size)) {
        val pad = 4f
        val arcSize = Size(this.size.width - pad * 2f, this.size.height - pad * 2f)
        drawArc(
            color = color.copy(alpha = 0.22f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = arcSize,
            style = Stroke(width = 4.5f)
        )
        drawArc(
            color = color,
            startAngle = angle,
            sweepAngle = 115f,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = arcSize,
            style = Stroke(width = 5f, cap = StrokeCap.Round)
        )
        drawArc(
            color = Color.White.copy(alpha = 0.85f),
            startAngle = angle + 180f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = Offset(pad + 5f, pad + 5f),
            size = Size(arcSize.width - 10f, arcSize.height - 10f),
            style = Stroke(width = 2.8f, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun ModeVectorIcon(
    mode: PerformanceMode,
    tint: Color,
    size: Dp = 15.dp
) {
    val type = when (mode) {
        PerformanceMode.ULTRA -> VectorIconType.FLAME
        PerformanceMode.PRO -> VectorIconType.BOLT
        PerformanceMode.NORMAL -> VectorIconType.GAUGE
        PerformanceMode.BATTERY_SAVER -> VectorIconType.BATTERY
        PerformanceMode.ADVANCED -> VectorIconType.SHIELD
    }
    CrimsonVectorIcon(type = type, tint = tint, size = size)
}
