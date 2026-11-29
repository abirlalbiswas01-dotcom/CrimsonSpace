package com.crimsonspace.v5

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.TypedValue
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

class FloatingCockpitService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var diamondParams: WindowManager.LayoutParams
    private lateinit var diamondView: FloatingDiamondTriggerView

    private var dismissZoneView: DismissTargetView? = null
    private var dockContainer: FrameLayout? = null
    private var dockBackdrop: CockpitWingBackdropView? = null
    private var crosshairView: CrosshairOverlayView? = null
    private var miniInfoView: TextView? = null

    private var clockBatText: TextView? = null
    private var centerStatText: TextView? = null
    private var dockFeedbackText: TextView? = null
    private var dockLoaderSpinner: OverlaySpinnerView? = null
    private var batterySegmentsView: BatterySegmentsView? = null
    private var showingInfoTab = false

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var gyroCalibrator: GyroCalibrator

    // Real Choreographer FPS counter
    private var fpsFrameCount = 0
    private var fpsWindowStartNs = 0L
    private var fpsRunning = false
    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!fpsRunning) return
            if (fpsWindowStartNs == 0L) fpsWindowStartNs = frameTimeNanos
            fpsFrameCount++
            val elapsedNs = frameTimeNanos - fpsWindowStartNs
            if (elapsedNs >= 1_000_000_000L) {
                val measured = ((fpsFrameCount * 1_000_000_000.0) / elapsedNs).toInt().coerceIn(1, 240)
                CrimsonStateBus.setLiveFps(measured)
                fpsFrameCount = 0
                fpsWindowStartNs = frameTimeNanos
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private val telemetryTick = object : Runnable {
        override fun run() {
            val mode = CrimsonStateBus.state.value.mode
            if (dockContainer != null || miniInfoView != null) {
                refreshLiveTelemetryAsync()
            }
            handler.postDelayed(this, mode.telemetryPollMs)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        gyroCalibrator = GyroCalibrator(this)
        HardwareBoostEngine.initPreferences(this)
        startForegroundSafe()
        createFloatingDiamond()
        CrimsonStateBus.setFloatingActive(true)
        observeState()
        handler.post(telemetryTick)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        diamondView.updateMode(CrimsonStateBus.state.value.mode)
        syncCrosshairOverlay()
        syncMiniInfoOverlay()
        return START_STICKY
    }

    override fun onDestroy() {
        fpsRunning = false
        handler.removeCallbacks(telemetryTick)
        scope.cancel()
        gyroCalibrator.cancel()
        HardwareBoostEngine.stopAdpfSession()
        hideDismissZone()
        closeBottomDock(immediate = true)
        removeCrosshairOverlay()
        removeMiniInfoOverlay()
        runCatching { windowManager.removeView(diamondView) }
        CrimsonStateBus.setFloatingActive(false)
        super.onDestroy()
    }

    private fun observeState() {
        scope.launch {
            CrimsonStateBus.state.collectLatest { st ->
                diamondView.updateMode(st.mode)
                syncCrosshairOverlay()
                syncMiniInfoOverlay()
            }
        }
    }

    private fun startForegroundSafe() {
        val channelId = "crimson_corner_cockpit_v5"
        val channel = NotificationChannel(
            channelId,
            "Crimson Corner In-Game Cockpit",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        val stopIntent = Intent(this, FloatingCockpitService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            5001,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_crimson_launcher),
            "STOP FLOATING HUD",
            stopPending
        ).build()

        val notif = Notification.Builder(this, channelId)
            .setContentTitle("Crimson Corner Active")
            .setContentText("Drag diamond to bottom X or tap STOP to close")
            .setSmallIcon(R.drawable.ic_crimson_launcher)
            .setOngoing(true)
            .addAction(stopAction)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                startForeground(9005, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            }.onFailure { startForeground(9005, notif) }
        } else {
            startForeground(9005, notif)
        }
    }

    @Suppress("ClickableViewAccessibility")
    private fun createFloatingDiamond() {
        val sizePx = dp(46)
        diamondView = FloatingDiamondTriggerView(this).apply {
            updateMode(CrimsonStateBus.state.value.mode)
        }

        diamondParams = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(18)
            y = dp(44)
        }

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        diamondView.setOnTouchListener { _, event ->
            val dm = resources.displayMetrics
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = diamondParams.x
                    startY = diamondParams.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) {
                        if (!moved) {
                            moved = true
                            showDismissZone()
                        }
                    }
                    diamondParams.x = (startX + dx).coerceIn(0, (dm.widthPixels - sizePx).coerceAtLeast(0))
                    diamondParams.y = (startY + dy).coerceIn(0, (dm.heightPixels - sizePx).coerceAtLeast(0))
                    runCatching { windowManager.updateViewLayout(diamondView, diamondParams) }
                    val nearClose = isNearDismissZone(diamondParams.x + sizePx / 2f, diamondParams.y + sizePx / 2f)
                    dismissZoneView?.setHighlighted(nearClose)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val shouldStop = moved && isNearDismissZone(diamondParams.x + sizePx / 2f, diamondParams.y + sizePx / 2f)
                    hideDismissZone()
                    if (shouldStop) {
                        stopSelf()
                    } else if (!moved) {
                        toggleBottomDock()
                    }
                    true
                }
                else -> false
            }
        }

        windowManager.addView(diamondView, diamondParams)
    }

    private fun showDismissZone() {
        if (dismissZoneView != null) return
        val zone = DismissTargetView(this)
        val sizePx = dp(64)
        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(24)
        }
        windowManager.addView(zone, params)
        dismissZoneView = zone
    }

    private fun hideDismissZone() {
        dismissZoneView?.let { runCatching { windowManager.removeView(it) } }
        dismissZoneView = null
    }

    private fun isNearDismissZone(centerX: Float, centerY: Float): Boolean {
        val dm = resources.displayMetrics
        val targetX = dm.widthPixels / 2f
        val targetY = dm.heightPixels - dp(56).toFloat()
        val dist = hypot((centerX - targetX).toDouble(), (centerY - targetY).toDouble())
        return dist < dp(68)
    }

    private fun toggleBottomDock() {
        if (dockContainer != null) closeBottomDock(immediate = false) else showBottomCockpitDock()
    }

    private fun setDockBusy(busy: Boolean, message: String) {
        dockFeedbackText?.text = message
        dockLoaderSpinner?.visibility = if (busy) View.VISIBLE else View.GONE
        if (busy) dockLoaderSpinner?.startSpin() else dockLoaderSpinner?.stopSpin()
    }

    private fun showBottomCockpitDock() {
        closeBottomDock(immediate = true)
        val state = CrimsonStateBus.state.value
        val mode = state.mode
        val accent = mode.primaryColor
        val dm = resources.displayMetrics
        val dockWidth = (dm.widthPixels * 0.94f).toInt().coerceAtMost(dp(740))
        val dockHeight = dp(214)

        val container = FrameLayout(this)

        val backdrop = CockpitWingBackdropView(this).apply {
            configure(accent, cpuPct = 42, ramPct = 55)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        dockBackdrop = backdrop
        container.addView(backdrop)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(56), dp(6), dp(56), dp(8))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        // TOP COLLAPSE CHEVRON VECTOR
        val chevron = CockpitVectorView(this, CockpitGlyph.CHEVRON_DOWN, Color.WHITE).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(18))
            setOnClickListener { closeBottomDock(immediate = false) }
        }
        content.addView(chevron)

        // UPPER STRIP: Controls/Info Pill + 5 Circular Mode Buttons (100% Vector)
        val topStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(5))
        }

        val viewPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(3), dp(3), dp(3), dp(3))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(0xFF1F1618.toInt())
                setStroke(1, 0x44FFFFFF)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, dp(10), 0) }
        }

        val ctrlTab = FrameLayout(this).apply {
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = GradientDrawable().apply {
                cornerRadius = dp(13).toFloat()
                setColor(if (!showingInfoTab) accent else Color.TRANSPARENT)
            }
            addView(
                CockpitVectorView(this@FloatingCockpitService, CockpitGlyph.GAMEPAD, if (!showingInfoTab) Color.BLACK else Color.WHITE).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                }
            )
            setOnClickListener {
                showingInfoTab = false
                showBottomCockpitDock()
            }
        }

        val infoTab = FrameLayout(this).apply {
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = GradientDrawable().apply {
                cornerRadius = dp(13).toFloat()
                setColor(if (showingInfoTab) accent else Color.TRANSPARENT)
            }
            addView(
                CockpitVectorView(this@FloatingCockpitService, CockpitGlyph.INFO, if (showingInfoTab) Color.BLACK else Color.WHITE).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                }
            )
            setOnClickListener {
                showingInfoTab = true
                showBottomCockpitDock()
            }
        }
        viewPill.addView(ctrlTab)
        viewPill.addView(infoTab)
        topStrip.addView(viewPill)

        PerformanceMode.entries.forEach { m ->
            val selected = m == mode
            val glyph = when (m) {
                PerformanceMode.ULTRA -> CockpitGlyph.FLAME
                PerformanceMode.PRO -> CockpitGlyph.BOLT
                PerformanceMode.NORMAL -> CockpitGlyph.GAUGE
                PerformanceMode.BATTERY_SAVER -> CockpitGlyph.BATTERY
                PerformanceMode.ADVANCED -> CockpitGlyph.SHIELD
            }
            val circle = FrameLayout(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (selected) (m.primaryColor and 0x00FFFFFF) or 0x44000000 else 0xAA161114.toInt())
                    setStroke(dp(if (selected) 2 else 1), if (selected) m.primaryColor else 0x55FFFFFF)
                }
                layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply {
                    setMargins(dp(4), 0, dp(4), 0)
                }
                addView(
                    CockpitVectorView(this@FloatingCockpitService, glyph, if (selected) Color.WHITE else m.primaryColor).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                    }
                )
                setOnClickListener {
                    SoundFxEngine.playModeClick(m)
                    HardwareBoostEngine.applyModeBoost(this@FloatingCockpitService, m)
                    showBottomCockpitDock()
                }
            }
            topStrip.addView(circle)
        }
        content.addView(topStrip)

        // MAIN 3-COLUMN COCKPIT BODY
        val bodyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        if (!showingInfoTab) {
            val leftGrid = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.05f)
            }
            val leftRow1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            leftRow1.addView(
                buildVectorTile(CockpitGlyph.REFRESH, state.refreshRate.label, state.refreshRate != RefreshRateOption.AUTO, true, accent) {
                    val next = CrimsonStateBus.cycleRefreshRate()
                    setDockBusy(false, "REFRESH: ${next.label}")
                    showBottomCockpitDock()
                }
            )
            leftRow1.addView(
                buildVectorTile(CockpitGlyph.INFO, "Info HUD", state.infoMonitorEnabled, true, accent) {
                    CrimsonStateBus.toggleInfoMonitor()
                    syncMiniInfoOverlay()
                    showBottomCockpitDock()
                }
            )
            leftRow1.addView(
                buildVectorTile(CockpitGlyph.WIFI, "DNS Tuner", false, true, accent) {
                    setDockBusy(true, "BENCHMARKING DNS...")
                    HardwareBoostEngine.benchmarkFastestDns { best, ms ->
                        setDockBusy(false, "${best.host} | ${"%.0f".format(ms)}ms")
                    }
                }
            )

            val leftRow2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            leftRow2.addView(
                buildVectorTile(CockpitGlyph.ROTATE, "Rotate Lock", state.rotationLocked, true, accent) {
                    val ok = HardwareBoostEngine.toggleRotationLock(this)
                    setDockBusy(false, if (ok) "ROTATION UPDATED" else "GRANT SETTINGS ACCESS")
                    showBottomCockpitDock()
                }
            )
            leftRow2.addView(
                buildVectorTile(CockpitGlyph.MOON, "DND Mode", state.dndEnabled, true, accent) {
                    val ok = HardwareBoostEngine.toggleDnd(this)
                    setDockBusy(false, if (ok) "DND UPDATED" else "GRANT DND ACCESS")
                    showBottomCockpitDock()
                }
            )
            leftRow2.addView(
                buildVectorTile(CockpitGlyph.SUN, "Brightness", state.brightnessLocked, true, accent) {
                    val ok = HardwareBoostEngine.toggleBrightnessLock(this)
                    setDockBusy(false, if (ok) "BRIGHTNESS LOCKED" else "GRANT SETTINGS ACCESS")
                    showBottomCockpitDock()
                }
            )
            leftGrid.addView(leftRow1)
            leftGrid.addView(leftRow2)
            bodyRow.addView(leftGrid)
        } else {
            val infoLeft = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.05f)
            }
            val t = HardwareBoostEngine.readTelemetry(this)
            infoLeft.addView(buildStatLine("CPU SPEED", "${"%.2f".format(t.cpuGhz)} GHz (${t.cpuPercent}%)", accent))
            infoLeft.addView(buildStatLine("GPU LOAD", "${t.gpuPercent}%", accent))
            infoLeft.addView(buildStatLine("RAM USED", "${t.ramUsedMb}/${t.ramTotalMb} MB", accent))
            bodyRow.addView(infoLeft)
        }

        // CENTER HERO CREST
        val centerCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(4), 0, dp(4), 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.0f)
        }

        val modeBanner = TextView(this).apply {
            text = mode.bannerTitle
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(16), dp(3), dp(16), dp(3))
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor((accent and 0x00FFFFFF) or 0xCC000000.toInt())
                setStroke(1, accent)
            }
        }
        centerCol.addView(modeBanner)

        val batRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(3))
        }
        val clkTxt = TextView(this).apply {
            text = SimpleDateFormat("a hh:mm", Locale.US).format(Date())
            setTextColor(0xFFB5A8A4.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
            typeface = Typeface.MONOSPACE
        }
        val segView = BatterySegmentsView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(9)).apply {
                setMargins(dp(5), 0, dp(5), 0)
            }
        }
        batterySegmentsView = segView
        clockBatText = TextView(this).apply {
            text = "--%"
            setTextColor(0xFFB5A8A4.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
            typeface = Typeface.MONOSPACE
        }
        batRow.addView(clkTxt)
        batRow.addView(segView)
        batRow.addView(clockBatText)
        centerCol.addView(batRow)

        val brandSub = TextView(this).apply {
            text = "CRIMSON"
            setTextColor(0xFF9C8D86.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 8f)
            typeface = Typeface.MONOSPACE
            letterSpacing = 0.18f
        }
        val brandMain = TextView(this).apply {
            text = "GAME CORNER"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.SANS_SERIF
            setTypeface(typeface, Typeface.BOLD)
            letterSpacing = 0.05f
        }
        centerStatText = TextView(this).apply {
            text = "CPU --% | --.-C"
            setTextColor(accent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f)
            typeface = Typeface.MONOSPACE
            setPadding(0, dp(2), 0, 0)
        }

        // Live status + real animated spinner row
        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, 0)
        }
        val spinner = OverlaySpinnerView(this, accent).apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply {
                setMargins(0, 0, dp(5), 0)
            }
        }
        dockLoaderSpinner = spinner
        dockFeedbackText = TextView(this).apply {
            text = "${mode.shortLabel} ENGINE ACTIVE"
            setTextColor(0xFFB0A09A.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 8f)
            typeface = Typeface.MONOSPACE
        }
        statusRow.addView(spinner)
        statusRow.addView(dockFeedbackText)

        centerCol.addView(brandSub)
        centerCol.addView(brandMain)
        centerCol.addView(centerStatText)
        centerCol.addView(statusRow)

        // Footer: Vector BOOST + Vector EXIT HUD
        val footerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        }
        val boostBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(7), dp(2), dp(7), dp(2))
            addView(
                CockpitVectorView(this@FloatingCockpitService, CockpitGlyph.FLAME, accent).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(11), dp(11)).apply { setMargins(0, 0, dp(3), 0) }
                }
            )
            addView(TextView(this@FloatingCockpitService).apply {
                text = "BOOST"
                setTextColor(accent)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f)
                typeface = Typeface.MONOSPACE
                setTypeface(typeface, Typeface.BOLD)
            })
            setOnClickListener {
                SoundFxEngine.playBoostSweep()
                setDockBusy(true, "BOOSTING RAM...")
                Thread {
                    val rep = HardwareBoostEngine.performDeepClean(this@FloatingCockpitService, 2)
                    handler.post {
                        setDockBusy(false, "FREED +${rep.freedMb} MB")
                        refreshLiveTelemetryAsync()
                    }
                }.start()
            }
        }

        val exitBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(7), dp(2), dp(7), dp(2))
            addView(
                CockpitVectorView(this@FloatingCockpitService, CockpitGlyph.POWER, 0xFFCCCCCC.toInt()).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(11), dp(11)).apply { setMargins(0, 0, dp(3), 0) }
                }
            )
            addView(TextView(this@FloatingCockpitService).apply {
                text = "EXIT HUD"
                setTextColor(0xFFCCCCCC.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f)
                typeface = Typeface.MONOSPACE
            })
            setOnClickListener { stopSelf() }
        }
        footerRow.addView(boostBtn)
        footerRow.addView(exitBtn)
        centerCol.addView(footerRow)

        bodyRow.addView(centerCol)

        if (!showingInfoTab) {
            val toolsAllowed = mode.allowCrosshairAndGyro
            val rightGrid = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.05f)
            }
            val rightRow1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            rightRow1.addView(
                buildVectorTile(
                    CockpitGlyph.CROSSHAIR,
                    if (!toolsAllowed) "Locked" else "Crosshair",
                    toolsAllowed && state.crosshairEnabled,
                    toolsAllowed,
                    accent
                ) {
                    CrimsonStateBus.toggleCrosshair()
                    syncCrosshairOverlay()
                    showBottomCockpitDock()
                }
            )
            rightRow1.addView(
                buildVectorTile(CockpitGlyph.BOLT, "Quick Boost", false, true, accent) {
                    SoundFxEngine.playBoostSweep()
                    setDockBusy(true, "PURGING RAM...")
                    Thread {
                        val rep = HardwareBoostEngine.performDeepClean(this@FloatingCockpitService, 2)
                        handler.post {
                            setDockBusy(false, "+${rep.freedMb}MB BOOSTED")
                            refreshLiveTelemetryAsync()
                        }
                    }.start()
                }
            )
            rightRow1.addView(
                buildVectorTile(
                    CockpitGlyph.GYRO,
                    if (!toolsAllowed) "Locked" else "Gyro Cal",
                    toolsAllowed && state.gyroCalibrated,
                    toolsAllowed,
                    accent
                ) {
                    setDockBusy(true, "HOLD FLAT...")
                    gyroCalibrator.startCalibration(
                        onProgress = { p, _, _, _ -> setDockBusy(true, "GYRO ${(p * 100).toInt()}%") },
                        onComplete = { _, msg -> setDockBusy(false, msg) }
                    )
                }
            )

            val rightRow2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            rightRow2.addView(
                buildVectorTile(CockpitGlyph.TOUCH, "Touch+", state.touchEnhancerEnabled, true, accent) {
                    val on = CrimsonStateBus.toggleTouchEnhancer()
                    setDockBusy(false, if (on) "TOUCH+ ACTIVE" else "TOUCH+ OFF")
                    showBottomCockpitDock()
                }
            )
            rightRow2.addView(
                buildVectorTile(
                    CockpitGlyph.STYLE,
                    if (!toolsAllowed) "Locked" else state.crosshairStyle.label,
                    false,
                    toolsAllowed,
                    accent
                ) {
                    val next = CrimsonStateBus.cycleCrosshairStyle()
                    syncCrosshairOverlay()
                    setDockBusy(false, "RETICLE: ${next.label}")
                    showBottomCockpitDock()
                }
            )
            rightRow2.addView(
                buildVectorTile(CockpitGlyph.CLEAN, "Deep Clean", false, true, accent) {
                    SoundFxEngine.playBoostSweep()
                    setDockBusy(true, "DEEP CLEANING...")
                    Thread {
                        val rep = HardwareBoostEngine.performDeepClean(this@FloatingCockpitService, 3)
                        handler.post {
                            setDockBusy(false, "CLEANED +${rep.freedMb}MB")
                            refreshLiveTelemetryAsync()
                        }
                    }.start()
                }
            )
            rightGrid.addView(rightRow1)
            rightGrid.addView(rightRow2)
            bodyRow.addView(rightGrid)
        } else {
            val infoRight = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.05f)
            }
            val t = HardwareBoostEngine.readTelemetry(this)
            infoRight.addView(buildStatLine("PING", "${"%.1f".format(t.pingMs)} ms", accent))
            infoRight.addView(buildStatLine("TEMP", "${"%.1f".format(t.batteryTempC)}\u00B0C (${t.thermalStatusLabel})", accent))
            infoRight.addView(buildStatLine("ADPF ENGINE", if (state.adpfActive) "ACTIVE" else "READY", accent))
            bodyRow.addView(infoRight)
        }

        content.addView(bodyRow)
        container.addView(content)

        // Close smoothly when tapping outside the cockpit dock
        container.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE) {
                closeBottomDock(immediate = false)
                true
            } else {
                false
            }
        }

        val params = WindowManager.LayoutParams(
            dockWidth,
            dockHeight,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = 0
        }

        container.translationY = dockHeight.toFloat()
        container.alpha = 0f
        windowManager.addView(container, params)
        container.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(240L)
            .setInterpolator(DecelerateInterpolator(1.8f))
            .start()

        dockContainer = container
        refreshLiveTelemetryAsync()
    }

    private fun closeBottomDock(immediate: Boolean) {
        dockLoaderSpinner?.stopSpin()
        dockLoaderSpinner = null
        val view = dockContainer ?: return
        dockContainer = null
        dockBackdrop = null
        if (immediate) {
            runCatching { windowManager.removeView(view) }
        } else {
            view.animate()
                .translationY(view.height.toFloat().coerceAtLeast(300f))
                .alpha(0f)
                .setDuration(180L)
                .withEndAction { runCatching { windowManager.removeView(view) } }
                .start()
        }
    }

    private fun refreshLiveTelemetryAsync() {
        Thread {
            val t = HardwareBoostEngine.readTelemetry(this)
            val st = CrimsonStateBus.state.value
            val accent = st.mode.primaryColor
            handler.post {
                dockBackdrop?.configure(accent, t.cpuPercent, t.ramPercent)
                clockBatText?.text = "${t.batteryLevel}%"
                batterySegmentsView?.setPercent(t.batteryLevel)
                centerStatText?.text = "CPU ${t.cpuPercent}% | ${"%.1f".format(t.batteryTempC)}\u00B0C | ${"%.0f".format(t.pingMs)}ms"
                miniInfoView?.text = "FPS ${st.liveFps} | CPU ${t.cpuPercent}% | GPU ${t.gpuPercent}% | RAM ${t.ramPercent}% | ${"%.1f".format(t.batteryTempC)}\u00B0C | ${"%.0f".format(t.pingMs)}ms"
            }
        }.start()
    }

    private fun syncCrosshairOverlay() {
        val state = CrimsonStateBus.state.value
        val show = state.mode.allowCrosshairAndGyro && state.crosshairEnabled
        if (!show) {
            removeCrosshairOverlay()
            return
        }
        if (crosshairView == null) {
            val view = CrosshairOverlayView(this)
            val params = WindowManager.LayoutParams(
                dp(80),
                dp(80),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.CENTER }
            windowManager.addView(view, params)
            crosshairView = view
        }
        crosshairView?.configure(state.crosshairStyle, state.mode.primaryColor, state.crosshairSizeLevel)
    }

    private fun removeCrosshairOverlay() {
        crosshairView?.let { runCatching { windowManager.removeView(it) } }
        crosshairView = null
    }

    private fun syncMiniInfoOverlay() {
        val show = CrimsonStateBus.state.value.infoMonitorEnabled
        if (!show) {
            removeMiniInfoOverlay()
            return
        }
        if (!fpsRunning) {
            fpsRunning = true
            fpsFrameCount = 0
            fpsWindowStartNs = 0L
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }
        if (miniInfoView == null) {
            val accent = CrimsonStateBus.state.value.mode.primaryColor
            val tv = TextView(this).apply {
                text = "FPS -- | CPU --% | GPU --% | RAM --%"
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                typeface = Typeface.MONOSPACE
                setTypeface(typeface, Typeface.BOLD)
                setPadding(dp(10), dp(4), dp(10), dp(4))
                background = GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(0xCC0D080A.toInt())
                    setStroke(1, accent)
                }
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = dp(10)
            }
            windowManager.addView(tv, params)
            miniInfoView = tv
            refreshLiveTelemetryAsync()
        }
    }

    private fun removeMiniInfoOverlay() {
        fpsRunning = false
        miniInfoView?.let { runCatching { windowManager.removeView(it) } }
        miniInfoView = null
    }

    private fun buildVectorTile(
        glyph: CockpitGlyph,
        label: String,
        active: Boolean,
        enabled: Boolean,
        accent: Int,
        onClick: () -> Unit
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            alpha = if (enabled) 1f else 0.35f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dp(2), dp(2), dp(2), dp(2))
            }
            val circle = FrameLayout(this@FloatingCockpitService).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (active) accent else 0xAA1F171A.toInt())
                    setStroke(1, if (active) accent else 0x33FFFFFF)
                }
                layoutParams = LinearLayout.LayoutParams(dp(33), dp(33))
                addView(
                    CockpitVectorView(this@FloatingCockpitService, glyph, if (active) Color.BLACK else 0xFFEAE0DC.toInt()).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                    }
                )
            }
            val txt = TextView(this@FloatingCockpitService).apply {
                text = label
                gravity = Gravity.CENTER
                maxLines = 1
                setTextColor(if (active) accent else 0xFFBFB4B0.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 8f)
                setPadding(0, dp(2), 0, 0)
            }
            addView(circle)
            addView(txt)
            if (enabled) setOnClickListener { onClick() }
        }
    }

    private fun buildStatLine(label: String, value: String, accent: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(4), dp(4), dp(4))
            addView(TextView(this@FloatingCockpitService).apply {
                text = label
                setTextColor(0xFF9C8D86.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 8f)
                typeface = Typeface.MONOSPACE
            })
            addView(TextView(this@FloatingCockpitService).apply {
                text = value
                setTextColor(accent)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                typeface = Typeface.MONOSPACE
                setTypeface(typeface, Typeface.BOLD)
            })
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    companion object {
        const val ACTION_STOP = "com.crimsonspace.v5.STOP_COCKPIT"
    }
}

private enum class CockpitGlyph {
    CHEVRON_DOWN,
    GAMEPAD,
    INFO,
    FLAME,
    BOLT,
    GAUGE,
    BATTERY,
    SHIELD,
    REFRESH,
    WIFI,
    ROTATE,
    MOON,
    SUN,
    CROSSHAIR,
    GYRO,
    TOUCH,
    STYLE,
    CLEAN,
    POWER
}

private class CockpitVectorView(
    context: Context,
    private val glyph: CockpitGlyph,
    tint: Int
) : View(context) {
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = tint
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = tint
        style = Paint.Style.FILL
    }
    private val path = Path()
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val cx = w / 2f
        val cy = h / 2f
        val sw = (minOf(w, h) * 0.11f).coerceAtLeast(2.2f)
        strokePaint.strokeWidth = sw
        path.reset()

        when (glyph) {
            CockpitGlyph.CHEVRON_DOWN -> {
                path.moveTo(w * 0.28f, h * 0.30f)
                path.lineTo(cx, h * 0.72f)
                path.lineTo(w * 0.72f, h * 0.30f)
                canvas.drawPath(path, strokePaint)
            }
            CockpitGlyph.GAMEPAD -> {
                rect.set(w * 0.10f, h * 0.28f, w * 0.90f, h * 0.74f)
                canvas.drawRoundRect(rect, h * 0.22f, h * 0.22f, strokePaint)
                canvas.drawLine(w * 0.25f, cy, w * 0.43f, cy, strokePaint)
                canvas.drawLine(w * 0.34f, cy - h * 0.09f, w * 0.34f, cy + h * 0.09f, strokePaint)
                canvas.drawCircle(w * 0.65f, cy - h * 0.06f, sw * 0.75f, fillPaint)
                canvas.drawCircle(w * 0.75f, cy + h * 0.06f, sw * 0.75f, fillPaint)
            }
            CockpitGlyph.INFO -> {
                canvas.drawCircle(cx, cy, minOf(w, h) * 0.40f, strokePaint)
                canvas.drawCircle(cx, h * 0.32f, sw * 0.75f, fillPaint)
                canvas.drawLine(cx, h * 0.46f, cx, h * 0.72f, strokePaint)
            }
            CockpitGlyph.FLAME -> {
                path.moveTo(cx, h * 0.08f)
                path.lineTo(w * 0.78f, h * 0.56f)
                path.lineTo(w * 0.64f, h * 0.90f)
                path.lineTo(w * 0.36f, h * 0.90f)
                path.lineTo(w * 0.22f, h * 0.56f)
                path.close()
                canvas.drawPath(path, strokePaint)
                canvas.drawCircle(cx, h * 0.66f, w * 0.12f, fillPaint)
            }
            CockpitGlyph.BOLT -> {
                path.moveTo(w * 0.56f, h * 0.08f)
                path.lineTo(w * 0.18f, h * 0.54f)
                path.lineTo(w * 0.48f, h * 0.54f)
                path.lineTo(w * 0.40f, h * 0.92f)
                path.lineTo(w * 0.82f, h * 0.44f)
                path.lineTo(w * 0.52f, h * 0.44f)
                path.close()
                canvas.drawPath(path, fillPaint)
            }
            CockpitGlyph.GAUGE -> {
                rect.set(sw, sw, w - sw, h - sw)
                canvas.drawArc(rect, 145f, 250f, false, strokePaint)
                canvas.drawLine(cx, cy + h * 0.05f, w * 0.74f, h * 0.30f, strokePaint)
                canvas.drawCircle(cx, cy + h * 0.05f, sw * 0.85f, fillPaint)
            }
            CockpitGlyph.BATTERY -> {
                rect.set(w * 0.24f, h * 0.18f, w * 0.76f, h * 0.90f)
                canvas.drawRoundRect(rect, w * 0.10f, w * 0.10f, strokePaint)
                canvas.drawRect(w * 0.38f, h * 0.08f, w * 0.62f, h * 0.16f, fillPaint)
                canvas.drawRect(w * 0.35f, h * 0.44f, w * 0.65f, h * 0.78f, fillPaint)
            }
            CockpitGlyph.SHIELD -> {
                path.moveTo(cx, h * 0.10f)
                path.lineTo(w * 0.84f, h * 0.24f)
                path.lineTo(w * 0.76f, h * 0.66f)
                path.lineTo(cx, h * 0.90f)
                path.lineTo(w * 0.24f, h * 0.66f)
                path.lineTo(w * 0.16f, h * 0.24f)
                path.close()
                canvas.drawPath(path, strokePaint)
            }
            CockpitGlyph.REFRESH -> {
                rect.set(w * 0.16f, h * 0.16f, w * 0.84f, h * 0.84f)
                canvas.drawArc(rect, -40f, 280f, false, strokePaint)
                path.moveTo(w * 0.72f, h * 0.14f)
                path.lineTo(w * 0.88f, h * 0.30f)
                path.lineTo(w * 0.66f, h * 0.34f)
                path.close()
                canvas.drawPath(path, fillPaint)
            }
            CockpitGlyph.WIFI -> {
                rect.set(w * 0.10f, h * 0.20f, w * 0.90f, h * 1.00f)
                canvas.drawArc(rect, 225f, 90f, false, strokePaint)
                rect.set(w * 0.26f, h * 0.38f, w * 0.74f, h * 0.86f)
                canvas.drawArc(rect, 225f, 90f, false, strokePaint)
                canvas.drawCircle(cx, h * 0.76f, sw * 0.95f, fillPaint)
            }
            CockpitGlyph.ROTATE -> {
                rect.set(w * 0.18f, h * 0.18f, w * 0.82f, h * 0.82f)
                canvas.drawArc(rect, 30f, 290f, false, strokePaint)
                canvas.drawRect(w * 0.40f, h * 0.42f, w * 0.60f, h * 0.62f, fillPaint)
            }
            CockpitGlyph.MOON -> {
                rect.set(w * 0.18f, h * 0.16f, w * 0.82f, h * 0.84f)
                canvas.drawArc(rect, 60f, 235f, false, strokePaint)
                canvas.drawArc(RectF(w * 0.36f, h * 0.18f, w * 0.86f, h * 0.74f), 90f, 180f, false, strokePaint)
            }
            CockpitGlyph.SUN -> {
                canvas.drawCircle(cx, cy, minOf(w, h) * 0.22f, strokePaint)
                canvas.drawLine(cx, h * 0.08f, cx, h * 0.20f, strokePaint)
                canvas.drawLine(cx, h * 0.80f, cx, h * 0.92f, strokePaint)
                canvas.drawLine(w * 0.08f, cy, w * 0.20f, cy, strokePaint)
                canvas.drawLine(w * 0.80f, cy, w * 0.92f, cy, strokePaint)
            }
            CockpitGlyph.CROSSHAIR -> {
                canvas.drawCircle(cx, cy, minOf(w, h) * 0.28f, strokePaint)
                canvas.drawLine(w * 0.08f, cy, w * 0.30f, cy, strokePaint)
                canvas.drawLine(w * 0.70f, cy, w * 0.92f, cy, strokePaint)
                canvas.drawLine(cx, h * 0.08f, cx, h * 0.30f, strokePaint)
                canvas.drawLine(cx, h * 0.70f, cx, h * 0.92f, strokePaint)
                canvas.drawCircle(cx, cy, sw * 0.75f, fillPaint)
            }
            CockpitGlyph.GYRO -> {
                canvas.drawCircle(cx, cy, minOf(w, h) * 0.36f, strokePaint)
                rect.set(w * 0.14f, h * 0.36f, w * 0.86f, h * 0.64f)
                canvas.drawOval(rect, strokePaint)
                canvas.drawCircle(cx, cy, sw * 0.8f, fillPaint)
            }
            CockpitGlyph.TOUCH -> {
                canvas.drawCircle(cx, h * 0.36f, minOf(w, h) * 0.22f, strokePaint)
                canvas.drawCircle(cx, h * 0.36f, sw * 0.75f, fillPaint)
                canvas.drawLine(cx, h * 0.56f, cx, h * 0.90f, strokePaint)
                canvas.drawLine(w * 0.36f, h * 0.74f, w * 0.64f, h * 0.74f, strokePaint)
            }
            CockpitGlyph.STYLE -> {
                path.moveTo(cx, h * 0.12f)
                path.lineTo(w * 0.86f, cy)
                path.lineTo(cx, h * 0.88f)
                path.lineTo(w * 0.14f, cy)
                path.close()
                canvas.drawPath(path, strokePaint)
                canvas.drawCircle(cx, cy, sw * 0.9f, fillPaint)
            }
            CockpitGlyph.CLEAN -> {
                canvas.drawLine(w * 0.22f, h * 0.78f, w * 0.78f, h * 0.22f, strokePaint)
                path.moveTo(w * 0.18f, h * 0.52f)
                path.lineTo(w * 0.48f, h * 0.82f)
                path.lineTo(w * 0.26f, h * 0.90f)
                path.lineTo(w * 0.10f, h * 0.74f)
                path.close()
                canvas.drawPath(path, fillPaint)
            }
            CockpitGlyph.POWER -> {
                rect.set(w * 0.18f, h * 0.18f, w * 0.82f, h * 0.82f)
                canvas.drawArc(rect, -55f, 290f, false, strokePaint)
                canvas.drawLine(cx, h * 0.10f, cx, h * 0.48f, strokePaint)
            }
        }
    }
}

private class OverlaySpinnerView(context: Context, accent: Int) : View(context) {
    private var angle = 0f
    private var running = false
    private val rect = RectF()
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x33FFFFFF
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        strokeCap = Paint.Cap.ROUND
    }
    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            angle = (angle + 18f) % 360f
            invalidate()
            postDelayed(this, 24L)
        }
    }

    fun startSpin() {
        if (running) return
        running = true
        post(tick)
    }

    fun stopSpin() {
        running = false
        removeCallbacks(tick)
    }

    override fun onDraw(canvas: Canvas) {
        val pad = 3f
        rect.set(pad, pad, width - pad, height - pad)
        canvas.drawOval(rect, trackPaint)
        canvas.drawArc(rect, angle, 110f, false, arcPaint)
    }
}

private class DismissTargetView(context: Context) : View(context) {
    private var highlighted = false
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC180A0D.toInt() }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFF1733.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }
    private val xPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
    }

    fun setHighlighted(on: Boolean) {
        if (highlighted == on) return
        highlighted = on
        bgPaint.color = if (on) 0xEEFF1733.toInt() else 0xCC180A0D.toInt()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = (minOf(width, height) / 2f) - 6f
        canvas.drawCircle(cx, cy, r, bgPaint)
        canvas.drawCircle(cx, cy, r, ringPaint)
        val s = r * 0.34f
        canvas.drawLine(cx - s, cy - s, cx + s, cy + s, xPaint)
        canvas.drawLine(cx + s, cy - s, cx - s, cy + s, xPaint)
    }
}

private class FloatingDiamondTriggerView(context: Context) : View(context) {
    private var diamondColor: Int = PerformanceMode.ULTRA.primaryColor
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val boltPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val diamondPath = Path()
    private val boltPath = Path()

    fun updateMode(mode: PerformanceMode) {
        diamondColor = mode.primaryColor
        bgPaint.color = diamondColor
        bgPaint.setShadowLayer(12f, 0f, 0f, diamondColor)
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = (minOf(width, height) / 2f) - 10f

        diamondPath.reset()
        diamondPath.moveTo(cx, cy - r)
        diamondPath.lineTo(cx + r, cy)
        diamondPath.lineTo(cx, cy + r)
        diamondPath.lineTo(cx - r, cy)
        diamondPath.close()
        canvas.drawPath(diamondPath, bgPaint)

        val s = r * 0.56f
        boltPath.reset()
        boltPath.moveTo(cx + s * 0.12f, cy - s)
        boltPath.lineTo(cx - s * 0.52f, cy + s * 0.08f)
        boltPath.lineTo(cx - s * 0.04f, cy + s * 0.08f)
        boltPath.lineTo(cx - s * 0.16f, cy + s)
        boltPath.lineTo(cx + s * 0.52f, cy - s * 0.08f)
        boltPath.lineTo(cx + s * 0.04f, cy - s * 0.08f)
        boltPath.close()
        canvas.drawPath(boltPath, boltPaint)
    }
}

private class CockpitWingBackdropView(context: Context) : View(context) {
    private var accentColor: Int = PerformanceMode.ULTRA.primaryColor
    private var cpuPercent: Int = 45
    private var ramPercent: Int = 55

    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xE8100A0C.toInt()
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val wingSegPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFF4D6D.toInt()
        textAlign = Paint.Align.CENTER
        typeface = Typeface.MONOSPACE
        isFakeBoldText = true
        textSize = 23f
    }
    private val wingPath = Path()

    fun configure(accent: Int, cpuPct: Int, ramPct: Int) {
        accentColor = accent
        cpuPercent = cpuPct.coerceIn(0, 100)
        ramPercent = ramPct.coerceIn(0, 100)
        borderPaint.color = (accent and 0x00FFFFFF) or 0xAA000000.toInt()
        labelPaint.color = accent
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val topLeftX = w * 0.25f
        val topRightX = w * 0.75f
        val midY = h * 0.28f
        val wingTipY = h * 0.80f

        wingPath.reset()
        wingPath.moveTo(topLeftX, h * 0.06f)
        wingPath.lineTo(topRightX, h * 0.06f)
        wingPath.lineTo(w * 0.86f, midY)
        wingPath.lineTo(w * 0.99f, wingTipY)
        wingPath.lineTo(w * 0.93f, h)
        wingPath.lineTo(w * 0.07f, h)
        wingPath.lineTo(w * 0.01f, wingTipY)
        wingPath.lineTo(w * 0.14f, midY)
        wingPath.close()

        canvas.drawPath(wingPath, bodyPaint)
        canvas.drawPath(wingPath, borderPaint)

        val totalSegs = 7
        val cpuLit = ((cpuPercent / 100f) * totalSegs).toInt().coerceIn(1, totalSegs)
        val ramLit = ((ramPercent / 100f) * totalSegs).toInt().coerceIn(1, totalSegs)

        for (i in 0 until totalSegs) {
            val frac = i.toFloat() / (totalSegs - 1)
            val segColor = blendWingColor(accentColor, frac)

            val ly = h * 0.92f - frac * (h * 0.62f)
            val lx = w * 0.04f + frac * (w * 0.09f)
            wingSegPaint.color = if (i < cpuLit) segColor else 0x332A1F24
            drawSlantedLed(canvas, lx, ly, w * 0.055f, h * 0.058f, slantLeft = true)

            val rx = w - lx - w * 0.055f
            wingSegPaint.color = if (i < ramLit) segColor else 0x332A1F24
            drawSlantedLed(canvas, rx, ly, w * 0.055f, h * 0.058f, slantLeft = false)
        }

        canvas.drawText("CPU", w * 0.095f, h * 0.88f, labelPaint)
        canvas.drawText("RAM", w * 0.905f, h * 0.88f, labelPaint)
    }

    private fun drawSlantedLed(canvas: Canvas, x: Float, y: Float, bw: Float, bh: Float, slantLeft: Boolean) {
        val p = Path()
        val shift = if (slantLeft) bw * 0.25f else -bw * 0.25f
        p.moveTo(x + shift, y)
        p.lineTo(x + bw + shift, y)
        p.lineTo(x + bw, y + bh)
        p.lineTo(x, y + bh)
        p.close()
        canvas.drawPath(p, wingSegPaint)
    }

    private fun blendWingColor(topAccent: Int, frac: Float): Int {
        val c1 = 0xFF7C2BFF.toInt()
        val c2 = topAccent
        val r = (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * frac).toInt().coerceIn(0, 255)
        val g = (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * frac).toInt().coerceIn(0, 255)
        val b = (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * frac).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}

private class BatterySegmentsView(context: Context) : View(context) {
    private var pct: Int = 50
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    fun setPercent(percent: Int) {
        pct = percent.coerceIn(0, 100)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val segs = 8
        val lit = ((pct / 100f) * segs).toInt().coerceIn(1, segs)
        val gap = 3f
        val sw = (width - gap * (segs - 1)) / segs
        for (i in 0 until segs) {
            paint.color = if (i < lit) 0xFF00E676.toInt() else 0xFF3A3032.toInt()
            val x = i * (sw + gap)
            rect.set(x, 1f, x + sw, height - 1f)
            canvas.drawRect(rect, paint)
        }
    }
}

private class CrosshairOverlayView(context: Context) : View(context) {
    private var style: CrosshairStyle = CrosshairStyle.TACTICAL
    private var scaleFactor: Float = 1.0f

    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xCC000000.toInt()
        strokeWidth = 7f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = PerformanceMode.ULTRA.primaryColor
        strokeWidth = 3.8f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = PerformanceMode.ULTRA.primaryColor
        style = Paint.Style.FILL
    }

    fun configure(style: CrosshairStyle, color: Int, sizeLevel: Int) {
        this.style = style
        this.scaleFactor = when (sizeLevel) {
            1 -> 0.72f
            3 -> 1.32f
            else -> 1.0f
        }
        paint.color = color
        dotPaint.color = color
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val s = scaleFactor
        when (style) {
            CrosshairStyle.DOT -> {
                canvas.drawCircle(cx, cy, 8f * s, outlinePaint)
                canvas.drawCircle(cx, cy, 6f * s, dotPaint)
            }
            CrosshairStyle.CROSS -> {
                canvas.drawLine(cx - 22f * s, cy, cx + 22f * s, cy, outlinePaint)
                canvas.drawLine(cx, cy - 22f * s, cx, cy + 22f * s, outlinePaint)
                canvas.drawLine(cx - 22f * s, cy, cx + 22f * s, cy, paint)
                canvas.drawLine(cx, cy - 22f * s, cx, cy + 22f * s, paint)
            }
            CrosshairStyle.TACTICAL -> {
                canvas.drawLine(cx - 25f * s, cy, cx - 9f * s, cy, outlinePaint)
                canvas.drawLine(cx + 9f * s, cy, cx + 25f * s, cy, outlinePaint)
                canvas.drawLine(cx, cy - 25f * s, cx, cy - 9f * s, outlinePaint)
                canvas.drawLine(cx, cy + 9f * s, cx, cy + 25f * s, outlinePaint)

                canvas.drawLine(cx - 25f * s, cy, cx - 9f * s, cy, paint)
                canvas.drawLine(cx + 9f * s, cy, cx + 25f * s, cy, paint)
                canvas.drawLine(cx, cy - 25f * s, cx, cy - 9f * s, paint)
                canvas.drawLine(cx, cy + 9f * s, cx, cy + 25f * s, paint)
                canvas.drawCircle(cx, cy, 3.8f * s, dotPaint)
            }
            CrosshairStyle.CYBER -> {
                canvas.drawCircle(cx, cy, 18f * s, outlinePaint)
                canvas.drawCircle(cx, cy, 18f * s, paint)
                canvas.drawCircle(cx, cy, 3.5f * s, dotPaint)
                canvas.drawLine(cx - 29f * s, cy, cx - 18f * s, cy, paint)
                canvas.drawLine(cx + 18f * s, cy, cx + 29f * s, cy, paint)
                canvas.drawLine(cx, cy - 29f * s, cx, cy - 18f * s, paint)
                canvas.drawLine(cx, cy + 18f * s, cx, cy + 29f * s, paint)
            }
        }
    }
}
