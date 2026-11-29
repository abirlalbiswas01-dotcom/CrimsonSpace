package com.crimsonspace.v5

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LobbyScreen(
    allApps: List<InstalledGameItem>,
    isScanningApps: Boolean,
    onToggleAppInLibrary: (String) -> Unit,
    onEnterGameSpace: (String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val runtime by CrimsonStateBus.state.collectAsState()

    var bottomTab by remember { mutableIntStateOf(1) }
    var showAddGamesModal by remember { mutableStateOf(false) }
    var isCleaningRam by remember { mutableStateOf(false) }
    var telemetry by remember { mutableStateOf(HardwareBoostEngine.readTelemetry(context)) }

    val libraryGames = remember(allApps) {
        val inLib = allApps.filter { it.isInLibrary }
        if (inLib.isNotEmpty()) inLib else allApps.take(8)
    }

    val bgTopGlow = Color(0xFF2E170F)
    val bgDark = Color(0xFF0D0A09)
    val accentEmber = Color(0xFFFF6A2B)
    val accentCrimson = Color(0xFFFF1733)
    val cardDark = Color(0xFF171312)

    LaunchedEffect(Unit) {
        while (true) {
            telemetry = withContext(Dispatchers.IO) { HardwareBoostEngine.readTelemetry(context) }
            delay(1800L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(bgTopGlow, bgDark, Color(0xFF090707)),
                    center = Offset(720f, 180f),
                    radius = 1250f
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            // HEADER
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = when (bottomTab) {
                            0 -> "Engine"
                            2 -> "Game Labs"
                            else -> "Lobby"
                        },
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 26.sp
                    )
                    Text(
                        text = "By CrimsonSpace",
                        color = Color(0xFF9C8D86),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    modifier = Modifier
                        .background(Color(0xFF1D1513), RoundedCornerShape(14.dp))
                        .border(1.dp, Color(0xFF3A241C), RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .background(Color(0xFF421E16), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "ID",
                            color = accentEmber,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = runtime.deviceId,
                        color = Color(0xFFEAE0DC),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (bottomTab) {
                    1 -> LobbyHomeContent(
                        runtime = runtime,
                        libraryGames = libraryGames,
                        isScanningApps = isScanningApps,
                        accentEmber = accentEmber,
                        cardDark = cardDark,
                        onRefillEnergy = {
                            SoundFxEngine.playBoostSweep()
                            CrimsonStateBus.refillEnergy()
                        },
                        onEnterGameSpace = onEnterGameSpace,
                        onOpenAddGames = { showAddGamesModal = true }
                    )

                    0 -> LobbyHardwareContent(
                        runtime = runtime,
                        telemetry = telemetry,
                        isCleaningRam = isCleaningRam,
                        accentEmber = accentEmber,
                        accentCrimson = accentCrimson,
                        cardDark = cardDark,
                        onRunDeepClean = {
                            if (!isCleaningRam) {
                                isCleaningRam = true
                                SoundFxEngine.playBoostSweep()
                                scope.launch {
                                    withContext(Dispatchers.IO) { HardwareBoostEngine.performDeepClean(context, 2) }
                                    delay(350L)
                                    telemetry = withContext(Dispatchers.IO) { HardwareBoostEngine.readTelemetry(context) }
                                    isCleaningRam = false
                                }
                            }
                        }
                    )

                    2 -> LobbyLabsContent(
                        runtime = runtime,
                        telemetry = telemetry,
                        accentEmber = accentEmber,
                        cardDark = cardDark
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // CHAMFERED BOTTOM DOCK WITH CRISP VECTOR ICONS (ZERO EMOJIS)
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(58.dp)
                        .background(Color(0xFF1A1412), CutCornerShape(14.dp))
                        .border(1.dp, Color(0xFF33231D), CutCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BottomDockTab(
                        active = bottomTab == 0,
                        label = "Engine",
                        accent = accentEmber,
                        iconType = VectorIconType.CHIP,
                        onClick = { bottomTab = 0 }
                    )
                    BottomDockTab(
                        active = bottomTab == 1,
                        label = "Lobby",
                        accent = accentEmber,
                        iconType = VectorIconType.GAMEPAD,
                        onClick = { bottomTab = 1 }
                    )
                    BottomDockTab(
                        active = bottomTab == 2,
                        label = "Labs",
                        accent = accentEmber,
                        iconType = VectorIconType.FLASK,
                        onClick = { bottomTab = 2 }
                    )
                }
            }
        }

        if (showAddGamesModal) {
            LobbyAddGamesModal(
                allApps = allApps,
                accent = accentEmber,
                onToggleApp = onToggleAppInLibrary,
                onDismiss = { showAddGamesModal = false }
            )
        }
    }
}

@Composable
private fun LobbyHomeContent(
    runtime: CrimsonRuntimeState,
    libraryGames: List<InstalledGameItem>,
    isScanningApps: Boolean,
    accentEmber: Color,
    cardDark: Color,
    onRefillEnergy: () -> Unit,
    onEnterGameSpace: (String?) -> Unit,
    onOpenAddGames: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // GAME CORNER HERO CARD
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF472112), Color(0xFF21120D), Color(0xFF130D0B))
                    )
                )
                .border(1.dp, Color(0xFF5A2B19), RoundedCornerShape(22.dp))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val wing = Path().apply {
                    moveTo(w * 0.48f, h * 0.42f)
                    lineTo(w * 0.78f, h * 0.14f)
                    lineTo(w * 0.96f, h * 0.17f)
                    lineTo(w * 0.62f, h * 0.44f)
                    lineTo(w * 0.78f, h * 0.62f)
                    lineTo(w * 0.68f, h * 0.72f)
                    close()
                }
                drawPath(wing, color = Color(0x44FFD4BE))

                val innerWing = Path().apply {
                    moveTo(w * 0.65f, h * 0.45f)
                    lineTo(w * 0.86f, h * 0.30f)
                    lineTo(w * 0.74f, h * 0.56f)
                    close()
                }
                drawPath(innerWing, color = Color(0x38FFB494))
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "GAME",
                        color = Color(0xFFD7B5A5),
                        fontSize = 12.sp,
                        letterSpacing = 1.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "CORNER",
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.8.sp
                    )
                    Text(
                        text = "V5.0.0-APEX",
                        color = Color(0xFFB39486),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF24140E))
                                .border(2.dp, accentEmber, CircleShape)
                                .clickable { onRefillEnergy() },
                            contentAlignment = Alignment.Center
                        ) {
                            CrimsonVectorIcon(
                                type = VectorIconType.BOLT,
                                tint = accentEmber,
                                size = 18.dp
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Energy", color = Color(0xFFB09B92), fontSize = 11.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${runtime.energy}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = " / ${runtime.maxEnergy}",
                                    color = Color(0xFF8C7A72),
                                    fontSize = 12.sp
                                )
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF472215))
                                        .clickable { onRefillEnergy() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    CrimsonVectorIcon(
                                        type = VectorIconType.PLUS,
                                        tint = accentEmber,
                                        size = 11.dp
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF5C2814), Color(0xFF7A3519))
                                )
                            )
                            .border(1.dp, Color(0xFF9C4B28), RoundedCornerShape(22.dp))
                            .clickable { onEnterGameSpace(libraryGames.firstOrNull()?.packageName) }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Game", color = Color(0xFFE8C8B8), fontSize = 11.sp)
                            Text("Space", color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp)
                        }
                        Spacer(Modifier.width(14.dp))
                        CrimsonVectorIcon(
                            type = VectorIconType.ROCKET,
                            tint = Color(0xFFFFD8C4),
                            size = 24.dp
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // GAME LIBRARY HEADER
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(18.dp)
                        .background(accentEmber, RoundedCornerShape(2.dp))
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = "Game Library",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${libraryGames.size}/20",
                    color = Color(0xFF8C7E77),
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF211A18))
                    .border(1.dp, Color(0xFF3B2C26), RoundedCornerShape(16.dp))
                    .clickable { onOpenAddGames() }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Add Games", color = Color(0xFFEBE2DE), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(7.dp))
                CrimsonVectorIcon(type = VectorIconType.PLUS, tint = accentEmber, size = 12.dp)
            }
        }

        Spacer(Modifier.height(14.dp))

        if (isScanningApps) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ReactorLoadingSpinner(color = accentEmber, size = 40.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "SCANNING INSTALLED GAMES...",
                        color = Color(0xFFB5A49C),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        letterSpacing = 1.2.sp
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(libraryGames, key = { it.packageName }) { game ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF221A17), cardDark)
                                )
                            )
                            .border(1.dp, Color(0xFF2C221F), RoundedCornerShape(18.dp))
                            .clickable { onEnterGameSpace(game.packageName) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (game.iconBitmap != null) {
                                Image(
                                    bitmap = game.iconBitmap.asImageBitmap(),
                                    contentDescription = game.name,
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF3B2016)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(game.name.take(2).uppercase(), color = Color.White, fontWeight = FontWeight.Black)
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = game.name,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CrimsonVectorIcon(
                                        type = VectorIconType.CLOCK,
                                        tint = Color(0xFF9C8D86),
                                        size = 12.dp
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = "${HardwareBoostEngine.formatPlaytime(game.playtimeMinutes)}  |  ${game.versionName}",
                                        color = Color(0xFF9C8D86),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF261E1C)),
                            contentAlignment = Alignment.Center
                        ) {
                            CrimsonVectorIcon(
                                type = VectorIconType.CHEVRON_RIGHT,
                                tint = Color(0xFFD6C7C0),
                                size = 15.dp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LobbyHardwareContent(
    runtime: CrimsonRuntimeState,
    telemetry: TelemetrySnapshot,
    isCleaningRam: Boolean,
    accentEmber: Color,
    accentCrimson: Color,
    cardDark: Color,
    onRunDeepClean: () -> Unit
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardDark)
                    .border(1.dp, Color(0xFF33231D), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("NON-ROOT HARDWARE ACCELERATOR", color = accentEmber, fontWeight = FontWeight.Black, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                Text(HardwareBoostEngine.getDeviceChipSummary(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(
                    text = "ADPF Power HAL: ${if (runtime.adpfActive) "LOCKED & BOOSTING" else "STANDBY (SELECT ULTRA OR PRO)"}",
                    color = if (runtime.adpfActive) Color(0xFF00E676) else Color(0xFFB5A49C),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
                Text(
                    text = "Thermal: ${telemetry.thermalStatusLabel} | ${"%.1f".format(telemetry.batteryTempC)}\u00B0C | CPU ${"%.2f".format(telemetry.cpuGhz)} GHz",
                    color = Color(0xFFD0C2BC),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardDark)
                    .border(1.dp, Color(0xFF33231D), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("LIVE CPU / GPU / RAM TELEMETRY", color = accentEmber, fontWeight = FontWeight.Black, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                LobbyMeter("CPU LOAD", telemetry.cpuPercent, accentCrimson)
                LobbyMeter("GPU LOAD", telemetry.gpuPercent, accentEmber)
                LobbyMeter("RAM (${telemetry.ramUsedMb}/${telemetry.ramTotalMb} MB)", telemetry.ramPercent, Color(0xFFFFD600))
                LobbyMeter("BATTERY", telemetry.batteryLevel, Color(0xFF00E676))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.horizontalGradient(listOf(accentCrimson, accentEmber)))
                        .clickable(enabled = !isCleaningRam) { onRunDeepClean() }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCleaningRam) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ReactorLoadingSpinner(color = Color.White, size = 18.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "PURGING BACKGROUND RAM...",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        Text(
                            text = if (runtime.lastCleanedMb > 0) "DEEP CLEAN RAM (+${runtime.lastCleanedMb} MB FREED)" else "RUN DEEP CLEAN NOW",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardDark)
                    .border(1.dp, Color(0xFF33231D), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text("ENGINE LOG", color = accentEmber, fontWeight = FontWeight.Black, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                runtime.boostLogs.reversed().take(6).forEach { log ->
                    Text("> $log", color = Color(0xFFD6C7C0), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun LobbyLabsContent(
    runtime: CrimsonRuntimeState,
    telemetry: TelemetrySnapshot,
    accentEmber: Color,
    cardDark: Color
) {
    val context = LocalContext.current
    val calibrator = remember { GyroCalibrator(context) }
    var isCalibrating by remember { mutableStateOf(false) }
    var gyroProgress by remember { mutableFloatStateOf(0f) }
    var gyroMsg by remember { mutableStateOf(if (runtime.gyroCalibrated) "ZEROED & ACTIVE" else "READY TO CALIBRATE") }
    var isTestingDns by remember { mutableStateOf(false) }
    var dnsStatus by remember { mutableStateOf("${runtime.dnsPreset.label} | ${"%.1f".format(telemetry.pingMs)} ms") }

    DisposableEffect(Unit) { onDispose { calibrator.cancel() } }

    val toolsAllowed = runtime.mode.allowCrosshairAndGyro

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (toolsAllowed) 1f else 0.45f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardDark)
                    .border(1.dp, Color(0xFF33231D), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CrimsonVectorIcon(type = VectorIconType.CROSSHAIR, tint = accentEmber, size = 16.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("CROSSHAIR STUDIO", color = accentEmber, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    }
                    Text(
                        text = if (!toolsAllowed) "LOCKED" else if (runtime.crosshairEnabled) "ON" else "OFF",
                        color = if (toolsAllowed && runtime.crosshairEnabled) Color(0xFF00E676) else Color.Gray,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                }
                if (toolsAllowed) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        CrosshairStyle.entries.forEach { st ->
                            val chosen = runtime.crosshairStyle == st
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (chosen) accentEmber else Color(0xFF241B18))
                                    .clickable { CrimsonStateBus.setCrosshairStyle(st) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(st.label, color = if (chosen) Color.Black else Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(1.4f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (runtime.crosshairEnabled) accentEmber else Color(0xFF2B1E1A))
                                .clickable { CrimsonStateBus.toggleCrosshair() }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(if (runtime.crosshairEnabled) "DISABLE CROSSHAIR" else "ENABLE CROSSHAIR", color = if (runtime.crosshairEnabled) Color.Black else Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                        Box(
                            modifier = Modifier
                                .weight(0.6f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF2B1E1A))
                                .clickable { CrimsonStateBus.cycleCrosshairSize() }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("SIZE ${runtime.crosshairSizeLevel}", color = accentEmber, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (toolsAllowed) 1f else 0.45f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardDark)
                    .border(1.dp, Color(0xFF33231D), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CrimsonVectorIcon(type = VectorIconType.GYRO, tint = accentEmber, size = 16.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("GYRO CALIBRATION", color = accentEmber, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
                Text(
                    text = if (!toolsAllowed) "Locked in Battery Saver mode" else if (isCalibrating) "Hold device flat... ${(gyroProgress * 100).toInt()}%" else gyroMsg,
                    color = Color.White,
                    fontSize = 12.sp
                )
                if (isCalibrating) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF2A201D))
                    ) {
                        Box(
                            modifier = Modifier.fillMaxHeight().fillMaxWidth(gyroProgress).background(accentEmber, RoundedCornerShape(3.dp))
                        )
                    }
                }
                if (toolsAllowed) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentEmber)
                            .clickable(enabled = !isCalibrating) {
                                isCalibrating = true
                                gyroProgress = 0f
                                calibrator.startCalibration(
                                    onProgress = { p, _, _, _ -> gyroProgress = p },
                                    onComplete = { _, msg ->
                                        isCalibrating = false
                                        gyroMsg = msg
                                    }
                                )
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCalibrating) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ReactorLoadingSpinner(color = Color.Black, size = 16.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("CALIBRATING...", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            }
                        } else {
                            Text("ZERO GYRO DRIFT", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardDark)
                    .border(1.dp, Color(0xFF33231D), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CrimsonVectorIcon(type = VectorIconType.WIFI, tint = accentEmber, size = 16.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("DNS & PING TUNER", color = accentEmber, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
                Text(dnsStatus, color = Color(0xFFD6C7C0), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF2B1E1A))
                        .border(1.dp, accentEmber, RoundedCornerShape(10.dp))
                        .clickable(enabled = !isTestingDns) {
                            isTestingDns = true
                            dnsStatus = "BENCHMARKING GAMING DNS..."
                            HardwareBoostEngine.benchmarkFastestDns { best, ms ->
                                isTestingDns = false
                                dnsStatus = "BEST: ${best.label} (${"%.1f".format(ms)} ms)"
                            }
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isTestingDns) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ReactorLoadingSpinner(color = accentEmber, size = 16.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("BENCHMARKING...", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    } else {
                        Text("TEST & PICK LOWEST PING DNS", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun LobbyMeter(label: String, pct: Int, color: Color) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color(0xFFCBBDB6), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            Text("$pct%", color = color, fontWeight = FontWeight.Bold, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF2A201D))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                    .background(color, RoundedCornerShape(4.dp))
            )
        }
    }
}

@Composable
private fun BottomDockTab(
    active: Boolean,
    label: String,
    accent: Color,
    iconType: VectorIconType,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) Color(0xFF2D1B14) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = if (active) 16.dp else 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CrimsonVectorIcon(
                type = iconType,
                tint = if (active) accent else Color(0xFFC7B8B0),
                size = 18.dp
            )
            if (active) {
                Spacer(Modifier.width(7.dp))
                Text(label, color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }
        }
        if (active) {
            Spacer(Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .width(26.dp)
                    .height(2.5.dp)
                    .background(accent, RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
private fun LobbyAddGamesModal(
    allApps: List<InstalledGameItem>,
    accent: Color,
    onToggleApp: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC000000))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        val noRipple = remember { MutableInteractionSource() }
        Column(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .fillMaxHeight(0.76f)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF15100F))
                .border(1.5.dp, accent, RoundedCornerShape(20.dp))
                .clickable(interactionSource = noRipple, indication = null) {}
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Add Games to Library", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                Text(
                    text = "DONE",
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable { onDismiss() }.padding(6.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                items(allApps, key = { it.packageName }) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (app.isInLibrary) Color(0xFF2B1812) else Color(0xFF1D1716))
                            .border(1.dp, if (app.isInLibrary) accent else Color(0xFF2E2421), RoundedCornerShape(12.dp))
                            .clickable { onToggleApp(app.packageName) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            if (app.iconBitmap != null) {
                                Image(
                                    bitmap = app.iconBitmap.asImageBitmap(),
                                    contentDescription = app.name,
                                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(9.dp))
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Column {
                                Text(app.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(app.packageName, color = Color(0xFF8C7E77), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CrimsonVectorIcon(
                                type = if (app.isInLibrary) VectorIconType.CHECK else VectorIconType.PLUS,
                                tint = if (app.isInLibrary) accent else Color.White,
                                size = 13.dp
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (app.isInLibrary) "ADDED" else "ADD",
                                color = if (app.isInLibrary) accent else Color.White,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
