package com.crimsonspace.v5

import android.Manifest
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed class AppRoute {
    data object Lobby : AppRoute()
    data class EnteringSpace(val focusPkg: String?) : AppRoute()
    data class GameSpace(val focusPkg: String?) : AppRoute()
    data class LaunchingGame(val game: InstalledGameItem, val mode: PerformanceMode) : AppRoute()
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        HardwareBoostEngine.initPreferences(this)
        requestNotificationPermissionIfNeeded()

        setContent {
            val runtime by CrimsonStateBus.state.collectAsState()
            var allApps by remember { mutableStateOf<List<InstalledGameItem>>(emptyList()) }
            var isScanningApps by remember { mutableStateOf(true) }
            var route by remember { mutableStateOf<AppRoute>(AppRoute.Lobby) }

            LaunchedEffect(Unit) {
                isScanningApps = true
                allApps = withContext(Dispatchers.IO) {
                    HardwareBoostEngine.loadLaunchableApps(this@MainActivity)
                }
                isScanningApps = false
            }

            LaunchedEffect(route) {
                when (route) {
                    is AppRoute.Lobby -> {
                        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        applyImmersiveMode(false)
                    }
                    else -> {
                        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        applyImmersiveMode(true)
                    }
                }
            }

            when (val r = route) {
                is AppRoute.Lobby -> {
                    LobbyScreen(
                        allApps = allApps,
                        isScanningApps = isScanningApps,
                        onToggleAppInLibrary = { pkg ->
                            HardwareBoostEngine.toggleLibraryPackage(this@MainActivity, pkg)
                            allApps = allApps.map {
                                if (it.packageName == pkg) it.copy(isInLibrary = !it.isInLibrary) else it
                            }.sortedWith(
                                compareByDescending<InstalledGameItem> { it.isInLibrary }
                                    .thenBy { it.name.lowercase() }
                            )
                        },
                        onEnterGameSpace = { focusPkg ->
                            route = AppRoute.EnteringSpace(focusPkg)
                        }
                    )
                }

                is AppRoute.EnteringSpace -> {
                    SerpentPortalScreen(
                        title = "GAME CORNER",
                        subtitle = "INITIALIZING CRIMSON ENGINE",
                        gameIcon = null,
                        mode = runtime.mode,
                        durationMs = 1500L,
                        onComplete = {
                            route = AppRoute.GameSpace(r.focusPkg)
                        }
                    )
                }

                is AppRoute.GameSpace -> {
                    GameSpaceScreen(
                        allApps = allApps,
                        initialPackage = r.focusPkg,
                        onToggleAppInLibrary = { pkg ->
                            HardwareBoostEngine.toggleLibraryPackage(this@MainActivity, pkg)
                            allApps = allApps.map {
                                if (it.packageName == pkg) it.copy(isInLibrary = !it.isInLibrary) else it
                            }.sortedWith(
                                compareByDescending<InstalledGameItem> { it.isInLibrary }
                                    .thenBy { it.name.lowercase() }
                            )
                        },
                        onLaunchGame = { game, mode ->
                            CrimsonStateBus.consumeEnergy(80)
                            HardwareBoostEngine.recordGameLaunch(this@MainActivity, game.packageName)
                            HardwareBoostEngine.applyModeBoost(this@MainActivity, mode, this@MainActivity)
                            route = AppRoute.LaunchingGame(game, mode)
                        },
                        onExitToLobby = {
                            route = AppRoute.Lobby
                        }
                    )
                }

                is AppRoute.LaunchingGame -> {
                    SerpentPortalScreen(
                        title = r.game.name,
                        subtitle = "${r.mode.displayName} HARDWARE BOOST ENGAGED",
                        gameIcon = r.game.iconBitmap,
                        mode = r.mode,
                        durationMs = 1850L,
                        onComplete = {
                            startFloatingCockpitIfPermitted()
                            launchExternalGame(r.game.packageName)
                            route = AppRoute.GameSpace(r.game.packageName)
                        }
                    )
                }
            }
        }
    }

    private fun applyImmersiveMode(enable: Boolean) {
        WindowCompat.setDecorFitsSystemWindows(window, !enable)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (enable) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1005)
            }
        }
    }

    private fun startFloatingCockpitIfPermitted() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(
                this,
                "Grant 'Display over other apps' so Crimson Corner appears in-game",
                Toast.LENGTH_LONG
            ).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            return
        }
        startForegroundService(Intent(this, FloatingCockpitService::class.java))
    }

    private fun launchExternalGame(packageName: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(launchIntent)
        } else {
            Toast.makeText(this, "Cannot launch $packageName", Toast.LENGTH_SHORT).show()
        }
    }
}
