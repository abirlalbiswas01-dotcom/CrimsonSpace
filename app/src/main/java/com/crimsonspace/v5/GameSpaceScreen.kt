package com.crimsonspace.v5

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val SlantedParallelogram = GenericShape { size, _ ->
    val slant = size.height * 0.28f
    moveTo(slant, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width - slant, size.height)
    lineTo(0f, size.height)
    close()
}

@Composable
fun GameSpaceScreen(
    allApps: List<InstalledGameItem>,
    initialPackage: String?,
    onToggleAppInLibrary: (String) -> Unit,
    onLaunchGame: (InstalledGameItem, PerformanceMode) -> Unit,
    onExitToLobby: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val runtime by CrimsonStateBus.state.collectAsState()
    val mode = runtime.mode

    val themeColor by animateColorAsState(
        targetValue = Color(mode.primaryColor),
        animationSpec = tween(260),
        label = "spaceTheme"
    )

    val games = remember(allApps) {
        val lib = allApps.filter { it.isInLibrary }
        if (lib.isNotEmpty()) lib else allApps.take(10)
    }

    var selectedPkg by remember(initialPackage) { mutableStateOf(initialPackage) }
    val selectedGame = remember(games, selectedPkg) {
        games.firstOrNull { it.packageName == selectedPkg } ?: games.firstOrNull()
    }

    var telemetry by remember { mutableStateOf(HardwareBoostEngine.readTelemetry(context)) }
    var currentTime by remember { mutableStateOf(formatClockNow()) }
    var showGameGridModal by remember { mutableStateOf(false) }

    val infinite = rememberInfiniteTransition(label = "embers")
    val emberPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
        label = "emberPhase"
    )
    val glowPulse by infinite.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
        label = "glowPulse"
    )

    LaunchedEffect(mode) {
        while (true) {
            telemetry = withContext(Dispatchers.IO) { HardwareBoostEngine.readTelemetry(context) }
            currentTime = formatClockNow()
            delay(mode.telemetryPollMs)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D0808))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(themeColor.copy(alpha = 0.30f * glowPulse), Color.Transparent),
                    center = Offset(w * 0.42f, 0f),
                    radius = w * 0.58f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(themeColor.copy(alpha = 0.22f * glowPulse), Color.Transparent),
                    center = Offset(w * 0.92f, h * 0.12f),
                    radius = w * 0.42f
                )
            )

            val cell = 42f
            var y = cell
            var rowIdx = 0
            while (y < h) {
                var x = if (rowIdx % 2 == 0) cell else cell * 1.5f
                while (x < w) {
                    drawCircle(
                        color = themeColor.copy(alpha = 0.055f),
                        radius = 2.2f,
                        center = Offset(x, y)
                    )
                    x += cell
                }
                y += cell * 0.86f
                rowIdx++
            }

            for (i in 0 until 14) {
                val px = ((i * 197f + 70f) % w)
                val py = h - (((emberPhase * h * 0.85f) + (i * 93f)) % h)
                val r = if (i % 3 == 0) 4.2f else 2.4f
                drawCircle(
                    color = themeColor.copy(alpha = 0.45f),
                    radius = r * 2.2f,
                    center = Offset(px, py)
                )
                drawCircle(
                    color = Color(0xFFFFB28A).copy(alpha = 0.8f),
                    radius = r * 0.8f,
                    center = Offset(px, py)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. TOP BAR
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Canvas(modifier = Modifier.size(width = 40.dp, height = 28.dp)) {
                        val p = Path().apply {
                            moveTo(0f, size.height * 0.50f)
                            lineTo(size.width * 0.62f, 0f)
                            lineTo(size.width, size.height * 0.08f)
                            lineTo(size.width * 0.34f, size.height * 0.50f)
                            lineTo(size.width * 0.68f, size.height * 0.82f)
                            lineTo(size.width * 0.52f, size.height)
                            close()
                        }
                        drawPath(p, themeColor)
                    }
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text("GAME", color = Color(0xFFE0CFC8), fontSize = 9.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Medium)
                        Text("CORNER", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(modifier = Modifier.width(1.dp).height(24.dp).background(Color(0x44FFFFFF)))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        val lvl = when (mode) {
                            PerformanceMode.ULTRA -> 3
                            PerformanceMode.PRO -> 2
                            PerformanceMode.NORMAL -> 1
                            else -> 0
                        }
                        Row {
                            Text("LVL ", color = Color(0xFF9C8D86), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            Text("$lvl", color = themeColor, fontSize = 10.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                            Text("/3", color = Color(0xFF9C8D86), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                        Spacer(Modifier.height(3.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            for (i in 1..3) {
                                Box(
                                    modifier = Modifier
                                        .width(11.dp)
                                        .height(3.dp)
                                        .background(if (i <= lvl) themeColor else Color(0xFF332928))
                                )
                            }
                        }
                    }
                }

                // 5 SLANTED PARALLELOGRAM MODE TILES WITH CRISP VECTOR ICONS
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PerformanceMode.entries.forEach { m ->
                        val active = m == mode
                        val mColor = Color(m.primaryColor)
                        Box(
                            modifier = Modifier
                                .width(54.dp)
                                .height(36.dp)
                                .clip(SlantedParallelogram)
                                .background(
                                    if (active) {
                                        Brush.linearGradient(listOf(mColor, Color(m.glowColor)))
                                    } else {
                                        Brush.linearGradient(listOf(Color(0xCC181213), Color(0xCC110D0E)))
                                    }
                                )
                                .clickable {
                                    SoundFxEngine.playModeClick(m)
                                    HardwareBoostEngine.applyModeBoost(context, m, activity)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                ModeVectorIcon(
                                    mode = m,
                                    tint = if (active) Color.Black else mColor,
                                    size = 14.dp
                                )
                                Text(
                                    text = m.shortLabel,
                                    fontSize = 7.5.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (active) Color.Black else mColor
                                )
                            }
                        }
                    }
                }

                // RIGHT: ENERGY + BATTERY + TIME + VECTOR POWER EXIT
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CrimsonVectorIcon(type = VectorIconType.BOLT, tint = themeColor, size = 13.dp)
                        Spacer(Modifier.width(3.dp))
                        Text("${runtime.energy}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        Text("/${runtime.maxEnergy}", color = Color(0xFF8C7E77), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .width(16.dp)
                                    .height(9.dp)
                                    .border(1.dp, Color(0xFF9C8D86), RoundedCornerShape(2.dp))
                                    .padding(1.5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth((telemetry.batteryLevel / 100f).coerceIn(0.1f, 1f))
                                        .background(if (telemetry.batteryLevel < 20) Color(0xFFFF1733) else themeColor)
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Text("${telemetry.batteryLevel}%", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                        Text(currentTime, color = Color(0xFFD6C7C0), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }

                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(0x55221616))
                            .border(1.dp, Color(0x44FFFFFF), CircleShape)
                            .clickable { onExitToLobby() },
                        contentAlignment = Alignment.Center
                    ) {
                        CrimsonVectorIcon(type = VectorIconType.POWER, tint = Color.White, size = 16.dp)
                    }
                }
            }

            // 2. GAME CAROUSEL
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(games, key = { it.packageName }) { game ->
                    val isSelected = selectedGame?.packageName == game.packageName
                    Box(
                        modifier = Modifier
                            .width(if (isSelected) 315.dp else 185.dp)
                            .fillMaxHeight(if (isSelected) 0.96f else 0.78f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1A1010))
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) themeColor.copy(alpha = 0.8f) else Color(0x33FFFFFF),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedPkg = game.packageName }
                    ) {
                        if (game.iconBitmap != null) {
                            Image(
                                bitmap = game.iconBitmap.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().alpha(0.32f)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(0x33140A0A),
                                            themeColor.copy(alpha = if (isSelected) 0.34f else 0.14f),
                                            Color(0xEE180A0A)
                                        )
                                    )
                                )
                        )

                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .size(30.dp)
                                    .clip(CutCornerShape(6.dp))
                                    .background(Color(0xCC120B0B))
                                    .border(1.dp, themeColor.copy(alpha = 0.6f), CutCornerShape(6.dp))
                                    .clickable { showGameGridModal = true },
                                contentAlignment = Alignment.Center
                            ) {
                                CrimsonVectorIcon(type = VectorIconType.SLIDERS, tint = themeColor, size = 15.dp)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (game.iconBitmap != null) {
                                Image(
                                    bitmap = game.iconBitmap.asImageBitmap(),
                                    contentDescription = game.name,
                                    modifier = Modifier
                                        .size(if (isSelected) 54.dp else 40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(12.dp))
                                )
                                Spacer(Modifier.width(12.dp))
                            }
                            Column {
                                Text(
                                    text = game.name,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = if (isSelected) 16.sp else 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${HardwareBoostEngine.formatPlaytime(game.playtimeMinutes)} | ${game.versionName}",
                                    color = Color(0xFFD9C7C0),
                                    fontSize = if (isSelected) 11.sp else 9.sp
                                )
                            }
                        }
                    }
                }
            }

            // 3. BOTTOM LAUNCH BAR + 3 TELEMETRY CARDS
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = selectedGame?.name ?: "Add a Game",
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = selectedGame?.packageName ?: "Tap grid button to add games",
                        color = Color(0xFF8C7E77),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // SLANTED FIERY LAUNCH BUTTON
                        Box(
                            modifier = Modifier
                                .width(156.dp)
                                .height(40.dp)
                                .clip(SlantedParallelogram)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(themeColor, Color(mode.glowColor))
                                    )
                                )
                                .clickable(enabled = selectedGame != null) {
                                    selectedGame?.let { onLaunchGame(it, mode) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "LAUNCH",
                                    color = Color.Black,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp,
                                    letterSpacing = 1.4.sp
                                )
                                Spacer(Modifier.width(8.dp))
                                Box(modifier = Modifier.width(1.dp).height(16.dp).background(Color(0x55000000)))
                                Spacer(Modifier.width(7.dp))
                                CrimsonVectorIcon(type = VectorIconType.BOLT, tint = Color.Black, size = 12.dp)
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = "80",
                                    color = Color.Black,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        // 9-DOT VECTOR GRID BUTTON
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CutCornerShape(7.dp))
                                .background(Color(0xCC1A1313))
                                .border(1.dp, Color(0x33FFFFFF), CutCornerShape(7.dp))
                                .clickable { showGameGridModal = true },
                            contentAlignment = Alignment.Center
                        ) {
                            CrimsonVectorIcon(type = VectorIconType.GRID, tint = Color.White, size = 18.dp)
                        }

                        // PERFORM % + SEGMENTED BAR
                        Column {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "${telemetry.performPercent}%",
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 15.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "PERFORM",
                                    color = Color(0xFF9C8D86),
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.sp
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            val litSegments = (telemetry.performPercent / 10).coerceIn(1, 10)
                            Row(horizontalArrangement = Arrangement.spacedBy(2.5.dp)) {
                                for (s in 1..10) {
                                    Box(
                                        modifier = Modifier
                                            .width(7.dp)
                                            .height(4.dp)
                                            .background(if (s <= litSegments) themeColor else Color(0xFF2B2222))
                                    )
                                }
                            }
                        }
                    }
                }

                // 3 BOTTOM-RIGHT TELEMETRY CARDS
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(
                        modifier = Modifier
                            .width(106.dp)
                            .height(74.dp)
                            .clip(CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp))
                            .background(Color(0xCC120D0D))
                            .border(1.dp, Color(0x28FFFFFF), CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp))
                            .clickable { HardwareBoostEngine.measureRealPingAsync() }
                            .padding(9.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("PING INTERVAL", color = Color(0xFF9C8D86), fontSize = 8.sp, fontFamily = FontFamily.Monospace, letterSpacing = 0.8.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${"%.1f".format(telemetry.pingMs)} ms",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(Modifier.width(5.dp))
                            val pingColor = when {
                                telemetry.pingMs < 65f -> Color(0xFF00E676)
                                telemetry.pingMs < 130f -> Color(0xFFFFD600)
                                else -> Color(0xFFFF1733)
                            }
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(pingColor))
                        }
                        Text(
                            text = runtime.dnsPreset.host,
                            color = themeColor.copy(alpha = 0.85f),
                            fontSize = 8.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Column(
                        modifier = Modifier
                            .width(106.dp)
                            .height(74.dp)
                            .clip(CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp))
                            .background(Color(0xCC120D0D))
                            .border(1.dp, Color(0x28FFFFFF), CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp))
                            .padding(9.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("TEMPERATURE", color = Color(0xFF9C8D86), fontSize = 8.sp, fontFamily = FontFamily.Monospace, letterSpacing = 0.8.sp)
                        Text(
                            text = "${"%.1f".format(telemetry.batteryTempC)}\u00B0C",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        val tempFrac = ((telemetry.batteryTempC - 20f) / 30f).coerceIn(0.15f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .background(Color(0xFF2B2222), RoundedCornerShape(2.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(tempFrac)
                                    .background(
                                        Brush.horizontalGradient(listOf(Color(0xFF00E676), Color(0xFFFFD600), Color(0xFFFF1733))),
                                        RoundedCornerShape(2.dp)
                                    )
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .width(96.dp)
                            .height(82.dp)
                            .clip(CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp))
                            .background(Color(0xCC120D0D))
                            .border(1.dp, Color(0x28FFFFFF), CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp))
                            .padding(7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("CPU SPEED", color = Color(0xFF9C8D86), fontSize = 8.sp, fontFamily = FontFamily.Monospace, letterSpacing = 0.8.sp)
                        Box(
                            modifier = Modifier.size(56.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val cpuFrac = (telemetry.cpuGhz / 3.2f).coerceIn(0.18f, 1f)
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val pad = 6f
                                val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                                drawArc(
                                    color = Color(0xFF2E2424),
                                    startAngle = 140f,
                                    sweepAngle = 260f,
                                    useCenter = false,
                                    topLeft = Offset(pad, pad),
                                    size = arcSize,
                                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = themeColor,
                                    startAngle = 140f,
                                    sweepAngle = 260f * cpuFrac,
                                    useCenter = false,
                                    topLeft = Offset(pad, pad),
                                    size = arcSize,
                                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                                )
                                val needleDeg = 140.0 + (260.0 * cpuFrac)
                                val rad = needleDeg * PI / 180.0
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val rOuter = (size.width / 2f) - pad
                                val rInner = rOuter - 12f
                                drawLine(
                                    color = Color.White,
                                    start = Offset(cx + cos(rad).toFloat() * rInner, cy + sin(rad).toFloat() * rInner),
                                    end = Offset(cx + cos(rad).toFloat() * rOuter, cy + sin(rad).toFloat() * rOuter),
                                    strokeWidth = 3f,
                                    cap = StrokeCap.Round
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${"%.2f".format(telemetry.cpuGhz)}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "GHz",
                                    color = Color(0xFF9C8D86),
                                    fontSize = 7.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }

        // GAME LIBRARY MODAL
        if (showGameGridModal) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xCC000000))
                    .clickable { showGameGridModal = false },
                contentAlignment = Alignment.Center
            ) {
                val noRipple = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.68f)
                        .fillMaxHeight(0.84f)
                        .clip(CutCornerShape(14.dp))
                        .background(Color(0xFF120B0B))
                        .border(1.5.dp, themeColor, CutCornerShape(14.dp))
                        .clickable(interactionSource = noRipple, indication = null) {}
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("GAME LIBRARY MANAGER", color = themeColor, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                        Row(
                            modifier = Modifier
                                .background(themeColor.copy(alpha = 0.25f), CutCornerShape(6.dp))
                                .clickable { showGameGridModal = false }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("DONE", color = Color.White, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            Spacer(Modifier.width(5.dp))
                            CrimsonVectorIcon(type = VectorIconType.CLOSE, tint = Color.White, size = 11.dp)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        items(allApps, key = { it.packageName }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (app.isInLibrary) themeColor.copy(alpha = 0.18f) else Color(0xFF1A1212))
                                    .border(1.dp, if (app.isInLibrary) themeColor else Color(0xFF2E2222), RoundedCornerShape(8.dp))
                                    .clickable { onToggleAppInLibrary(app.packageName) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    if (app.iconBitmap != null) {
                                        Image(
                                            bitmap = app.iconBitmap.asImageBitmap(),
                                            contentDescription = app.name,
                                            modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp))
                                        )
                                        Spacer(Modifier.width(10.dp))
                                    }
                                    Column {
                                        Text(app.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(app.packageName, color = Color.Gray, fontFamily = FontFamily.Monospace, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CrimsonVectorIcon(
                                        type = if (app.isInLibrary) VectorIconType.CHECK else VectorIconType.PLUS,
                                        tint = if (app.isInLibrary) themeColor else Color.White,
                                        size = 11.dp
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (app.isInLibrary) "ADDED" else "ADD",
                                        color = if (app.isInLibrary) themeColor else Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatClockNow(): String {
    return SimpleDateFormat("hh:mm a", Locale.US).format(Date())
}
