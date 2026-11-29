package com.crimsonspace.v5

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PerformanceMode(
    val displayName: String,
    val bannerTitle: String,
    val shortLabel: String,
    val primaryColor: Int,
    val glowColor: Int,
    val tagline: String,
    val allowCrosshairAndGyro: Boolean,
    val telemetryPollMs: Long,
    val targetFrameNs: Long,
    val targetFps: Int,
    val enableAdpfBoost: Boolean,
    val basePerformScore: Int
) {
    ULTRA(
        displayName = "ULTRA",
        bannerTitle = "ULTRA-MODE",
        shortLabel = "ULT",
        primaryColor = 0xFFFF002B.toInt(),
        glowColor = 0xFFFF4D6D.toInt(),
        tagline = "MAX OVERDRIVE - ADPF 120FPS + DEEP RAM PURGE",
        allowCrosshairAndGyro = true,
        telemetryPollMs = 850L,
        targetFrameNs = 8_333_333L,
        targetFps = 120,
        enableAdpfBoost = true,
        basePerformScore = 96
    ),
    PRO(
        displayName = "PRO",
        bannerTitle = "PRO-MODE",
        shortLabel = "PRO",
        primaryColor = 0xFFFF3D00.toInt(),
        glowColor = 0xFFFF7A33.toInt(),
        tagline = "PRO BOOST - SUSTAINED 90FPS & COOLER THERMALS",
        allowCrosshairAndGyro = true,
        telemetryPollMs = 1100L,
        targetFrameNs = 11_111_111L,
        targetFps = 90,
        enableAdpfBoost = true,
        basePerformScore = 86
    ),
    NORMAL(
        displayName = "NORMAL",
        bannerTitle = "NORMAL-MODE",
        shortLabel = "NRM",
        primaryColor = 0xFFFFD600.toInt(),
        glowColor = 0xFFFFEA61.toInt(),
        tagline = "BALANCED - SMOOTH 60FPS STANDARD PLAY",
        allowCrosshairAndGyro = true,
        telemetryPollMs = 1600L,
        targetFrameNs = 16_666_666L,
        targetFps = 60,
        enableAdpfBoost = false,
        basePerformScore = 68
    ),
    BATTERY_SAVER(
        displayName = "BATTERY SAVER",
        bannerTitle = "ECO-SAVER",
        shortLabel = "SAV",
        primaryColor = 0xFF00E676.toInt(),
        glowColor = 0xFF69F0AE.toInt(),
        tagline = "ECO SAVE - CROSSHAIR & GYRO LOCKED",
        allowCrosshairAndGyro = false,
        telemetryPollMs = 2800L,
        targetFrameNs = 22_222_222L,
        targetFps = 45,
        enableAdpfBoost = false,
        basePerformScore = 44
    ),
    ADVANCED(
        displayName = "ADVANCED",
        bannerTitle = "ADVANCED-ECO",
        shortLabel = "ADV",
        primaryColor = 0xFF00B0FF.toInt(),
        glowColor = 0xFF80D8FF.toInt(),
        tagline = "GOD-ECO - ZERO OVERHEAD & MAX BATTERY",
        allowCrosshairAndGyro = true,
        telemetryPollMs = 4500L,
        targetFrameNs = 33_333_333L,
        targetFps = 30,
        enableAdpfBoost = false,
        basePerformScore = 26
    )
}

enum class CrosshairStyle(val label: String) {
    DOT("DOT"),
    CROSS("CROSS"),
    TACTICAL("TACTICAL"),
    CYBER("CYBER")
}

enum class RefreshRateOption(val label: String, val hz: Float) {
    AUTO("AUTO", 0f),
    HZ_60("60 Hz", 60f),
    HZ_90("90 Hz", 90f),
    HZ_120("120 Hz", 120f)
}

enum class DnsPreset(val label: String, val host: String, val port: Int) {
    CLOUDFLARE("Cloudflare 1.1.1.1", "1.1.1.1", 443),
    GOOGLE("Google 8.8.8.8", "8.8.8.8", 53),
    QUAD9("Quad9 9.9.9.9", "9.9.9.9", 443)
}

data class CrimsonRuntimeState(
    val deviceId: String = "c500a9f2",
    val energy: Int = 560,
    val maxEnergy: Int = 560,
    val mode: PerformanceMode = PerformanceMode.ULTRA,
    val refreshRate: RefreshRateOption = RefreshRateOption.AUTO,
    val dnsPreset: DnsPreset = DnsPreset.CLOUDFLARE,
    val crosshairEnabled: Boolean = false,
    val crosshairStyle: CrosshairStyle = CrosshairStyle.TACTICAL,
    val crosshairSizeLevel: Int = 2,
    val infoMonitorEnabled: Boolean = false,
    val rotationLocked: Boolean = false,
    val brightnessLocked: Boolean = false,
    val touchEnhancerEnabled: Boolean = true,
    val dndEnabled: Boolean = false,
    val sfxEnabled: Boolean = true,
    val floatingActive: Boolean = false,
    val adpfActive: Boolean = false,
    val liveFps: Int = 60,
    val gyroBiasX: Float = 0f,
    val gyroBiasY: Float = 0f,
    val gyroBiasZ: Float = 0f,
    val gyroCalibrated: Boolean = false,
    val lastCleanedMb: Long = 0L,
    val lastKilledCount: Int = 0,
    val boostLogs: List<String> = listOf("CRIMSON CORNER v5.0 HARDWARE ENGINE ONLINE")
)

object CrimsonStateBus {
    private val _state = MutableStateFlow(CrimsonRuntimeState())
    val state: StateFlow<CrimsonRuntimeState> = _state.asStateFlow()

    fun setDeviceId(id: String) {
        _state.value = _state.value.copy(deviceId = id)
    }

    fun refillEnergy() {
        _state.value = _state.value.copy(energy = _state.value.maxEnergy)
    }

    fun consumeEnergy(amount: Int) {
        val next = (_state.value.energy - amount).coerceAtLeast(80)
        _state.value = _state.value.copy(energy = next)
    }

    fun setMode(mode: PerformanceMode) {
        val current = _state.value
        _state.value = current.copy(
            mode = mode,
            crosshairEnabled = if (mode.allowCrosshairAndGyro) current.crosshairEnabled else false
        )
    }

    fun cycleRefreshRate(): RefreshRateOption {
        val all = RefreshRateOption.entries
        val next = all[(_state.value.refreshRate.ordinal + 1) % all.size]
        _state.value = _state.value.copy(refreshRate = next)
        return next
    }

    fun setDnsPreset(preset: DnsPreset) {
        _state.value = _state.value.copy(dnsPreset = preset)
    }

    fun toggleCrosshair(): Boolean {
        val current = _state.value
        if (!current.mode.allowCrosshairAndGyro) return false
        val next = !current.crosshairEnabled
        _state.value = current.copy(crosshairEnabled = next)
        return next
    }

    fun setCrosshairStyle(style: CrosshairStyle) {
        if (!_state.value.mode.allowCrosshairAndGyro) return
        _state.value = _state.value.copy(crosshairStyle = style)
    }

    fun cycleCrosshairStyle(): CrosshairStyle {
        val all = CrosshairStyle.entries
        val next = all[(_state.value.crosshairStyle.ordinal + 1) % all.size]
        _state.value = _state.value.copy(crosshairStyle = next)
        return next
    }

    fun cycleCrosshairSize(): Int {
        val next = when (_state.value.crosshairSizeLevel) {
            1 -> 2
            2 -> 3
            else -> 1
        }
        _state.value = _state.value.copy(crosshairSizeLevel = next)
        return next
    }

    fun toggleInfoMonitor(): Boolean {
        val next = !_state.value.infoMonitorEnabled
        _state.value = _state.value.copy(infoMonitorEnabled = next)
        return next
    }

    fun toggleRotationLock(): Boolean {
        val next = !_state.value.rotationLocked
        _state.value = _state.value.copy(rotationLocked = next)
        return next
    }

    fun toggleBrightnessLock(): Boolean {
        val next = !_state.value.brightnessLocked
        _state.value = _state.value.copy(brightnessLocked = next)
        return next
    }

    fun toggleTouchEnhancer(): Boolean {
        val next = !_state.value.touchEnhancerEnabled
        _state.value = _state.value.copy(touchEnhancerEnabled = next)
        return next
    }

    fun setDnd(enabled: Boolean) {
        _state.value = _state.value.copy(dndEnabled = enabled)
    }

    fun toggleSfx(): Boolean {
        val next = !_state.value.sfxEnabled
        _state.value = _state.value.copy(sfxEnabled = next)
        return next
    }

    fun setFloatingActive(active: Boolean) {
        _state.value = _state.value.copy(floatingActive = active)
    }

    fun setAdpfActive(active: Boolean) {
        _state.value = _state.value.copy(adpfActive = active)
    }

    fun setLiveFps(fps: Int) {
        _state.value = _state.value.copy(liveFps = fps.coerceIn(1, 240))
    }

    fun setGyroCalibration(bx: Float, by: Float, bz: Float) {
        _state.value = _state.value.copy(
            gyroBiasX = bx,
            gyroBiasY = by,
            gyroBiasZ = bz,
            gyroCalibrated = true
        )
    }

    fun setDeepCleanResult(freedMb: Long, killedCount: Int) {
        _state.value = _state.value.copy(
            lastCleanedMb = freedMb,
            lastKilledCount = killedCount
        )
    }

    fun appendLog(msg: String) {
        val updated = (_state.value.boostLogs + msg).takeLast(14)
        _state.value = _state.value.copy(boostLogs = updated)
    }
}
