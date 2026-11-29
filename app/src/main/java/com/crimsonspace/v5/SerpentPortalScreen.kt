package com.crimsonspace.v5

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun SerpentPortalScreen(
    title: String,
    subtitle: String,
    gameIcon: Bitmap?,
    mode: PerformanceMode,
    durationMs: Long = 1850L,
    onComplete: () -> Unit
) {
    val crimson = Color(0xFFFF1733)
    val ember = Color(0xFFFF4D2E)
    val modeColor = Color(mode.primaryColor)

    var progress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(title, mode) {
        SoundFxEngine.playSerpentPortalSfx(durationMs / 1000.0)
        val steps = 92
        val stepDelay = (durationMs / steps).coerceAtLeast(14L)
        for (i in 1..steps) {
            progress = i / steps.toFloat()
            delay(stepDelay)
        }
        delay(120L)
        onComplete()
    }

    val flash = if (progress > 0.72f) ((1f - (progress - 0.72f) / 0.28f)).coerceIn(0f, 1f) else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060203)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        crimson.copy(alpha = 0.24f + flash * 0.42f),
                        Color(0xFF1A0406),
                        Color(0xFF050203)
                    ),
                    center = Offset(cx, cy),
                    radius = maxOf(w, h) * 0.65f
                )
            )

            // Rotating energy ring crest behind emblem
            val ringR = minOf(w, h) * 0.27f
            drawCircle(
                color = crimson.copy(alpha = 0.22f),
                radius = ringR,
                center = Offset(cx, cy),
                style = Stroke(width = 4f)
            )

            // Drifting glowing embers
            for (k in 0 until 24) {
                val angle = (k * 15.0) * PI / 180.0
                val dist = (minOf(w, h) * 0.12f) + ((progress * 1.4f + (k % 5) * 0.18f) % 1f) * (maxOf(w, h) * 0.55f)
                val ex = cx + cos(angle).toFloat() * dist
                val ey = cy + sin(angle).toFloat() * dist
                drawCircle(
                    color = if (k % 2 == 0) ember.copy(alpha = 0.55f) else crimson.copy(alpha = 0.45f),
                    radius = if (k % 3 == 0) 4.5f else 2.5f,
                    center = Offset(ex, ey)
                )
            }

            // Twin Glowing Crimson Serpents (Slither -> Coil -> Strike!)
            drawViperSerpent(w, h, cx, cy, progress, fromLeft = true, bodyColor = crimson, hotCore = Color.White)
            drawViperSerpent(w, h, cx, cy, progress, fromLeft = false, bodyColor = modeColor, hotCore = Color(0xFFFFB4A2))

            if (progress >= 0.70f) {
                val sp = ((progress - 0.70f) / 0.30f).coerceIn(0f, 1f)
                drawCircle(
                    color = crimson.copy(alpha = (1f - sp) * 0.9f),
                    radius = minOf(w, h) * (0.10f + sp * 0.72f),
                    center = Offset(cx, cy),
                    style = Stroke(width = 16f * (1f - sp) + 2f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = (1f - sp) * 0.85f),
                    radius = minOf(w, h) * (0.06f + sp * 0.50f),
                    center = Offset(cx, cy),
                    style = Stroke(width = 6f * (1f - sp) + 1f)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (gameIcon != null) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(crimson.copy(alpha = 0.25f))
                        .border(2.dp, crimson, RoundedCornerShape(18.dp))
                        .padding(4.dp)
                ) {
                    Image(
                        bitmap = gameIcon.asImageBitmap(),
                        contentDescription = title,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp))
                    )
                }
                Spacer(Modifier.height(12.dp))
            } else {
                ReactorLoadingSpinner(color = crimson, size = 46.dp)
                Spacer(Modifier.height(12.dp))
            }

            Text(
                text = title.uppercase(),
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = 28.sp,
                letterSpacing = 3.5.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle.uppercase(),
                color = Color(0xFFFF8F80),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(14.dp))

            // Sleek Razor Progress Bar
            Box(
                modifier = Modifier
                    .width(240.dp)
                    .height(6.dp)
                    .background(Color(0xFF220A0E), CutCornerShape(3.dp))
                    .border(1.dp, crimson.copy(alpha = 0.7f), CutCornerShape(3.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress)
                        .background(Brush.horizontalGradient(listOf(crimson, modeColor, Color.White)), CutCornerShape(3.dp))
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = "${(progress * 100).toInt()}%",
                color = Color(0xFFD6C7C0),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            )
        }
    }
}

private fun DrawScope.drawViperSerpent(
    w: Float,
    h: Float,
    cx: Float,
    cy: Float,
    progress: Float,
    fromLeft: Boolean,
    bodyColor: Color,
    hotCore: Color
) {
    val segments = 42
    val tailSpan = 0.36f
    val pts = ArrayList<Offset>(segments)
    for (i in 0 until segments) {
        val frac = i.toFloat() / (segments - 1)
        val t = (progress - (1f - frac) * tailSpan).coerceIn(0f, 1f)
        pts.add(serpentCurve(w, h, cx, cy, t, fromLeft))
    }
    if (pts.size < 2) return

    val path = Path().apply {
        moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
    }

    drawPath(path, bodyColor.copy(alpha = 0.26f), style = Stroke(36f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, bodyColor.copy(alpha = 0.88f), style = Stroke(14f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, hotCore.copy(alpha = 0.96f), style = Stroke(4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))

    val head = pts.last()
    val prev = pts[pts.lastIndex - 1]
    val dx = head.x - prev.x
    val dy = head.y - prev.y
    val len = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
    val nx = dx / len
    val ny = dy / len
    val px = -ny
    val py = nx

    val headPath = Path().apply {
        moveTo(head.x + nx * 24f, head.y + ny * 24f)
        lineTo(head.x + px * 13f - nx * 6f, head.y + py * 13f - ny * 6f)
        lineTo(head.x - nx * 15f, head.y - ny * 15f)
        lineTo(head.x - px * 13f - nx * 6f, head.y - py * 13f - ny * 6f)
        close()
    }
    drawPath(headPath, bodyColor)
    drawCircle(Color.White, 6f, head)
    drawCircle(Color.White, 3f, Offset(head.x + px * 6f + nx * 4f, head.y + py * 6f + ny * 4f))
    drawCircle(Color.White, 3f, Offset(head.x - px * 6f + nx * 4f, head.y - py * 6f + ny * 4f))
}

private fun serpentCurve(
    w: Float,
    h: Float,
    cx: Float,
    cy: Float,
    t: Float,
    fromLeft: Boolean
): Offset {
    val dir = if (fromLeft) 1f else -1f
    val orbit = minOf(w, h) * 0.36f
    return when {
        t < 0.38f -> {
            val u = t / 0.38f
            val sx = if (fromLeft) -40f else w + 40f
            val ex = cx - dir * orbit
            val x = sx + (ex - sx) * u
            val wave = sin(u * PI * 3.0).toFloat() * (h * 0.24f) * (1f - u * 0.35f) * dir
            Offset(x, cy + wave)
        }
        t < 0.72f -> {
            val u = (t - 0.38f) / 0.34f
            val startA = if (fromLeft) PI else 0.0
            val angle = startA + u * PI * 2.5
            val r = orbit * (1f - u * 0.44f)
            val slither = sin(u * PI * 8.0).toFloat() * 14f
            Offset(cx + cos(angle).toFloat() * (r + slither), cy + sin(angle).toFloat() * (r + slither))
        }
        else -> {
            val u = (t - 0.72f) / 0.28f
            val startA = if (fromLeft) (PI + PI * 2.5) else (PI * 2.5)
            val r = (orbit * 0.56f) * (1f - u)
            Offset(cx + cos(startA + u * 1.5).toFloat() * r, cy + sin(startA + u * 1.5).toFloat() * r)
        }
    }
}
