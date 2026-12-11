package com.nmaclean.minimaltv

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

import android.Manifest
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableLongStateOf
import com.nmaclean.minimaltv.ui.components.ScreensaverOverlay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.nmaclean.minimaltv.ui.components.TvNavDestination
import com.nmaclean.minimaltv.ui.components.TvNavigationRail
import com.nmaclean.minimaltv.ui.screens.AppsScreen
import com.nmaclean.minimaltv.ui.screens.CamerasScreen
import com.nmaclean.minimaltv.ui.screens.MoviePickerScreen
import com.nmaclean.minimaltv.ui.screens.MusicScreen
import com.nmaclean.minimaltv.ui.screens.InputsScreen
import com.nmaclean.minimaltv.ui.screens.SearchScreen
import com.nmaclean.minimaltv.ui.screens.SmartHomeScreen
import com.nmaclean.minimaltv.ui.theme.MidnightCyanTokens
import com.nmaclean.minimaltv.ui.theme.TvTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * MinimalTV home launcher hosting the Midnight-Navy & Electric-Cyan Jetpack Compose for TV shell.
 */
class MainActivity : ComponentActivity() {

    private lateinit var homeApiPreferences: HomeApiPreferences
    private lateinit var homeApiManager: HomeApiManager
    private lateinit var voiceAssistantManager: VoiceAssistantManager
    private lateinit var appLoader: AppLoader

    private val appsState = mutableStateOf<List<AppEntry>>(emptyList())
    private val inputsState = mutableStateOf<List<TvInputEntry>>(emptyList())
    private val hasHdmiInputsState = mutableStateOf(false)
    private val dashboardState = mutableStateOf(INITIAL_DASHBOARD)
    private val voiceStatusState = mutableStateOf<String?>(null)
    private val homeApiConfiguredState = mutableStateOf(false)
    private val showOverlayPermissionDialog = mutableStateOf(false)
    private val lastInteractionMs = mutableLongStateOf(System.currentTimeMillis())
    private val isScreensaverActive = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep the screen on so Android's system timeout doesn't turn off the app
        // before the TV's own hardware idle timeout triggers.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 2001)
        }

        ThemeRepository.init(this)
        FeatureRepository.init(this)

        appLoader = AppLoader(packageManager)
        loadAppsAsync()

        homeApiPreferences = HomeApiPreferences(this)
        homeApiConfiguredState.value = homeApiPreferences.isConfigured()
        homeApiManager = HomeApiManager(homeApiPreferences) { data ->
            dashboardState.value = data
        }
        if (homeApiPreferences.isConfigured() && FeatureRepository.flags.value.homeEnabled) {
            DoorbellOverlayService.start(this)
            val uiPrefs = getSharedPreferences("minimal_tv_ui_prefs", MODE_PRIVATE)
            if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                !Settings.canDrawOverlays(this) &&
                !uiPrefs.getBoolean("overlay_permission_prompted", false)
            ) {
                uiPrefs.edit().putBoolean("overlay_permission_prompted", true).apply()
                showOverlayPermissionDialog.value = true
            }
        }

        voiceAssistantManager = VoiceAssistantManager(this) { status, show ->
            voiceStatusState.value = if (show) status else null
        }
        voiceAssistantManager.handleAssistIntent(intent)

        setContent {
            val palette by ThemeRepository.palette.collectAsState()
            val featureFlags by FeatureRepository.flags.collectAsState()
            val timeoutMinutes = featureFlags.screensaverTimeoutMinutes

            LaunchedEffect(timeoutMinutes, lastInteractionMs.longValue, isScreensaverActive.value) {
                if (timeoutMinutes > 0 && !isScreensaverActive.value) {
                    val timeoutMs = timeoutMinutes * 60_000L
                    val elapsed = System.currentTimeMillis() - lastInteractionMs.longValue
                    val remaining = (timeoutMs - elapsed).coerceAtLeast(0L)
                    kotlinx.coroutines.delay(remaining)
                    isScreensaverActive.value = true
                } else if (timeoutMinutes <= 0 && isScreensaverActive.value) {
                    isScreensaverActive.value = false
                }
            }

            TvTheme(palette = palette) {
                MinimalTvShell()
                ScreensaverOverlay(
                    visible = isScreensaverActive.value,
                    theme = ScreensaverTheme.fromId(featureFlags.screensaverTheme),
                    customVideoUrl = featureFlags.screensaverVideoUrl,
                    onDismiss = {
                        lastInteractionMs.longValue = System.currentTimeMillis()
                        isScreensaverActive.value = false
                    }
                )
                if (showOverlayPermissionDialog.value) {
                    OverlayPermissionDialog(
                        onOpenSettings = {
                            showOverlayPermissionDialog.value = false
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:$packageName")
                            )
                            try {
                                startActivity(intent)
                            } catch (_: Exception) {
                                startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:$packageName")
                                    )
                                )
                            }
                        },
                        onDismiss = { showOverlayPermissionDialog.value = false }
                    )
                }
            }
        }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        lastInteractionMs.longValue = System.currentTimeMillis()
        if (isScreensaverActive.value) {
            isScreensaverActive.value = false
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        lastInteractionMs.longValue = System.currentTimeMillis()
        if (isScreensaverActive.value) {
            if (event.action == KeyEvent.ACTION_UP) {
                isScreensaverActive.value = false
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    @Composable
    private fun MinimalTvShell() {
        var destination by rememberSaveable { mutableStateOf(TvNavDestination.APPS) }
        val apps by appsState
        val inputs by inputsState
        val dashboard by dashboardState
        val voiceStatus by voiceStatusState
        val homeApiConfigured by homeApiConfiguredState
        val hasHdmiInputs by hasHdmiInputsState
        val featureFlags by FeatureRepository.flags.collectAsState()

        LaunchedEffect(featureFlags, hasHdmiInputs) {
            if (destination == TvNavDestination.INPUTS && !hasHdmiInputs) {
                destination = TvNavDestination.APPS
            } else if (destination == TvNavDestination.SMART_HOME && !featureFlags.homeEnabled) {
                destination = TvNavDestination.APPS
            } else if (destination == TvNavDestination.CAMERAS && !featureFlags.camerasEnabled) {
                destination = TvNavDestination.APPS
            } else if (destination == TvNavDestination.CHRISTMAS && !featureFlags.moviePickerEnabled) {
                destination = TvNavDestination.APPS
            }
        }

        val launchApp = remember { { app: AppEntry -> appLoader.launchApp(this@MainActivity, app.packageName) } }

        // Launcher contract: Back never leaves the home screen; from other tabs it returns to Apps.
        BackHandler {
            if (destination != TvNavDestination.APPS) destination = TvNavDestination.APPS
        }

    

        // Overlay rail over a fixed 64dp inset with a solid background to avoid full-screen gradient overdraw.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TvTheme.colors.bgTop)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = MidnightCyanTokens.RailCollapsedWidth)
            ) {
                when (destination) {
                    TvNavDestination.SEARCH -> SearchScreen(
                        apps = apps,
                        youTubeApp = apps.firstOrNull { it.packageName == YOUTUBE_PACKAGE },
                        onLaunchApp = launchApp,
                        onSearchYouTube = { voiceAssistantManager.searchYouTube(it) },
                        weatherText = dashboard.weatherText
                    )
                    TvNavDestination.INPUTS -> InputsScreen(
                        inputs = inputs,
                        onSelectInput = { TvInputRepository.launchInput(this@MainActivity, it) },
                        onOpenSystemInputs = { TvInputRepository.openSystemInputs(this@MainActivity) },
                        weatherText = dashboard.weatherText
                    )
                    TvNavDestination.SMART_HOME -> SmartHomeScreen(
                        dashboard = dashboard,
                        homeApiConfigured = homeApiConfigured,
                        onToggleLight = { homeApiManager.toggleLight(it) },
                        onSetLightBrightness = { light, pct -> homeApiManager.setLightBrightness(light, pct) },
                        onSetClimateTemp = { id, temp -> homeApiManager.setClimateTemperature(id, temp) },
                        onToggleEvCharging = { turnOn -> homeApiManager.setEvCharging(turnOn) },
                        onSetEvChargeLimit = { pct -> homeApiManager.setEvChargeLimit(pct) },
                        onToggleEvPreheat = { turnOn -> homeApiManager.setEvPreheat(turnOn) },
                        onLoadHistory = { hours, cb -> homeApiManager.fetchHistory(hours, cb) },
                        onLoadSavings = { cb -> homeApiManager.fetchEnergySavings(onResult = cb) },
                        onLoadWatching = { cb -> homeApiManager.fetchWatching(cb) }
                    )
                    TvNavDestination.CAMERAS -> CamerasScreen(
                        homeApiConfigured = homeApiConfiguredState.value,
                        bffBaseUrl = homeApiManager.getBaseUrl(),
                        bffToken = homeApiManager.getToken(),
                        onLoadCameras = { cb -> homeApiManager.fetchCameras(cb) },
                        onLoadSnapshot = { path, cb -> homeApiManager.fetchCameraSnapshot(path, cb) }
                    )
                    TvNavDestination.MUSIC -> MusicScreen(
                        homeApiConfigured = homeApiConfiguredState.value,
                        onLoadMusicState = { cb -> homeApiManager.fetchMusicState(cb) },
                        onLoadAlbumArt = { urlOrPath, cb -> homeApiManager.fetchAlbumArt(urlOrPath, cb) },
                        onSendCommand = { commandId, entityId, domain, service, data, cb ->
                            homeApiManager.sendMusicCommand(commandId, entityId, domain, service, data, cb)
                        }
                    )
                    TvNavDestination.CHRISTMAS -> {
                        val seasonTheme = MoviePickerSeasonTheme.fromId(featureFlags.moviePickerTheme)
                        MoviePickerScreen(
                            homeApiManager = homeApiManager,
                            seasonTheme = seasonTheme.id,
                            seasonTitle = seasonTheme.screenTitle
                        )
                    }
                    TvNavDestination.APPS, TvNavDestination.SETTINGS -> AppsScreen(
                        apps = apps,
                        dashboard = dashboard,
                        showDashboardCards = featureFlags.homeEnabled,
                        voiceStatus = voiceStatus,
                        onLaunchApp = launchApp
                    )
                }
            }

            TvNavigationRail(
                selectedDestination = destination,
                onSelectDestination = { dest ->
                    if (dest == TvNavDestination.SETTINGS) openConfig() else destination = dest
                },
                showInputs = hasHdmiInputs,
                showSmartHome = featureFlags.homeEnabled,
                showCameras = featureFlags.camerasEnabled,
                showMoviePicker = featureFlags.moviePickerEnabled,
                modifier = Modifier.align(Alignment.CenterStart)
            )
        }
    }

    private fun openConfig() {
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    override fun onResume() {
        super.onResume()
        lastInteractionMs.longValue = System.currentTimeMillis()
        isScreensaverActive.value = false
        // Refresh after returning from Settings or after apps were (un)installed.
        homeApiConfiguredState.value = homeApiPreferences.isConfigured()
        if (homeApiPreferences.isConfigured() && FeatureRepository.flags.value.homeEnabled) {
            DoorbellOverlayService.start(this)
        } else {
            stopService(Intent(this, DoorbellOverlayService::class.java))
        }
        loadAppsAsync()
        homeApiManager.startPolling()
    }

    private fun loadAppsAsync() {
        lifecycleScope.launch {
            val (loadedApps, loadedInputs, hasHdmi) = withContext(Dispatchers.IO) {
                val allowedPackages = DashboardAppsPreferences(this@MainActivity).getDashboardPackages()
                Triple(
                    appLoader.loadInstalledApps(allowedPackages),
                    TvInputRepository.loadInputs(this@MainActivity),
                    TvInputRepository.hasHdmiInputs(this@MainActivity)
                )
            }
            appsState.value = loadedApps
            inputsState.value = loadedInputs
            hasHdmiInputsState.value = hasHdmi
        }
    }

    override fun onPause() {
        super.onPause()
        homeApiManager.stopPolling()
    }

    override fun onDestroy() {
        super.onDestroy()
        voiceAssistantManager.destroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_ASSIST || keyCode == KeyEvent.KEYCODE_VOICE_ASSIST) {
            if (event?.repeatCount == 0) {
                voiceAssistantManager.startListening()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_ASSIST || keyCode == KeyEvent.KEYCODE_VOICE_ASSIST) {
            voiceAssistantManager.stopListening()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        voiceAssistantManager.handleAssistIntent(intent)
    }

    companion object {
        private const val YOUTUBE_PACKAGE = "com.google.android.youtube.tv"

        private val INITIAL_DASHBOARD = DashboardData(
            solarPct = "—",
            solarProgress = 0,
            solarFooter = "Connecting...",
            tempMain = "—",
            tempFooter = "Connecting...",
            evPct = "—",
            evProgress = 0,
            evFooter = "Connecting...",
            doorbellMain = "—",
            doorbellProgress = 0,
            doorbellFooter = "Connecting...",
            weatherText = "☁️ —"
        )
    }
}

@androidx.compose.runtime.Composable
private fun OverlayPermissionDialog(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TvTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .background(
                    colors.modalBg,
                    RoundedCornerShape(16.dp)
                )
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            BasicText(
                text = "Enable Doorbell Overlay",
                style = TextStyle(
                    color = colors.accent,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            BasicText(
                text = "Doorbell alerts need the \"Display over other apps\" permission so they can appear while watching YouTube or other apps.",
                style = TextStyle(
                    color = colors.textPrimary,
                    fontSize = 14.sp
                )
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BasicText(
                    text = "Open Settings",
                    style = TextStyle(
                        color = colors.onAccent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier
                        .background(
                            colors.accent,
                            RoundedCornerShape(50)
                        )
                        .clickable { onOpenSettings() }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                )
                BasicText(
                    text = "Later",
                    style = TextStyle(
                        color = colors.textSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier
                        .background(
                            colors.surface,
                            RoundedCornerShape(50)
                        )
                        .clickable { onDismiss() }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
        }
    }
}
