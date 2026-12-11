package com.nmaclean.minimaltv

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nmaclean.minimaltv.ui.theme.LiveClockHeader
import com.nmaclean.minimaltv.ui.theme.MidnightCyanTokens
import com.nmaclean.minimaltv.ui.theme.ThemePresets
import com.nmaclean.minimaltv.ui.theme.TvPalette
import com.nmaclean.minimaltv.ui.theme.TvPillButton
import com.nmaclean.minimaltv.ui.theme.TvTheme
import com.nmaclean.minimaltv.ui.theme.focusCyanBorder
import java.util.concurrent.Executors

private enum class SettingsPage {
    HUB,
    GENERAL,
    DASHBOARD_APPS,
    HOME_API
}

private enum class StatusTone {
    NEUTRAL,
    ACCENT,
    SUCCESS,
    ERROR
}

private data class SettingsHubOption(
    val title: String,
    val subtitle: String,
    @param:DrawableRes val iconRes: Int,
    val onClick: () -> Unit
)

/**
 * Compose Settings Hub + sub-screens (General Settings, Home API, App Updates),
 * structured after android-tvheadend-tif's InputManagerActivity / GeneralSettingsActivity.
 */
class SettingsActivity : ComponentActivity() {

    private lateinit var preferences: HomeApiPreferences
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private var localConfigWebServer: LocalConfigWebServer? = null

    private val urlState = mutableStateOf("")
    private val tokenState = mutableStateOf("")
    private val savedUrlPreviewState = mutableStateOf("")
    private val maskedTokenPreviewState = mutableStateOf("")
    private val haStatusState = mutableStateOf<Pair<String, StatusTone>?>(null)
    private val isTestingState = mutableStateOf(false)

    private val webServerRunningState = mutableStateOf(false)
    private val webServerBannerState = mutableStateOf("Web config server stopped" to StatusTone.NEUTRAL)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeRepository.init(this)
        FeatureRepository.init(this)
        preferences = HomeApiPreferences(this)
        populateCurrentConfig()

        setContent {
            val palette by ThemeRepository.palette.collectAsState()
            TvTheme(palette = palette) {
                SettingsHost()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        stopLocalConfigServer()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopLocalConfigServer()
        ioExecutor.shutdownNow()
    }

    @Composable
    private fun SettingsHost() {
        var page by remember { mutableStateOf(SettingsPage.HUB) }

        BackHandler(enabled = page != SettingsPage.HUB) {
            if (page == SettingsPage.HOME_API) {
                stopLocalConfigServer()
            }
            page = SettingsPage.HUB
        }

        when (page) {
            SettingsPage.HUB -> SettingsHubScreen(
                onOpenGeneral = { page = SettingsPage.GENERAL },
                onOpenDashboardApps = { page = SettingsPage.DASHBOARD_APPS },
                onOpenHomeApi = { page = SettingsPage.HOME_API },
                onOpenUpdates = { UpdatePromptDialog(this@SettingsActivity).show() }
            )
            SettingsPage.GENERAL -> GeneralSettingsScreen()
            SettingsPage.DASHBOARD_APPS -> DashboardAppsSettingsScreen()
            SettingsPage.HOME_API -> HomeApiSettingsScreen()
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Composable
    private fun SettingsHubScreen(
        onOpenGeneral: () -> Unit,
        onOpenDashboardApps: () -> Unit,
        onOpenHomeApi: () -> Unit,
        onOpenUpdates: () -> Unit
    ) {
        val colors = TvTheme.colors
        val options = remember {
            listOf(
                SettingsHubOption(
                    title = "General Settings",
                    subtitle = "App theme, system settings, network, TV inputs & permissions",
                    iconRes = R.drawable.ic_nav_settings,
                    onClick = onOpenGeneral
                ),
                SettingsHubOption(
                    title = "Dashboard Apps",
                    subtitle = "Add, remove, and reorder apps on the home dashboard",
                    iconRes = R.drawable.ic_nav_apps,
                    onClick = onOpenDashboardApps
                ),
                SettingsHubOption(
                    title = "Home API",
                    subtitle = "Server URL, bearer token, browser setup & test",
                    iconRes = R.drawable.ic_nav_home,
                    onClick = onOpenHomeApi
                ),
                SettingsHubOption(
                    title = "App Updates",
                    subtitle = "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                    iconRes = R.drawable.ic_nav_update,
                    onClick = onOpenUpdates
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bgTop)
                .padding(
                    horizontal = MidnightCyanTokens.OverscanHorizontal,
                    vertical = MidnightCyanTokens.OverscanVertical
                )
        ) {
            SettingsHeader(
                title = "Settings",
                subtitle = "Configure MinimalTV, Home API & app updates"
            )

            Spacer(modifier = Modifier.height(28.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp, start = 4.dp, end = 4.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .focusRestorer()
            ) {
                items(options, key = { it.title }) { option ->
                    SettingsHubCard(option = option)
                }
            }
        }
    }

    @OptIn(ExperimentalTvMaterial3Api::class)
    @Composable
    private fun SettingsHubCard(option: SettingsHubOption) {
        val colors = TvTheme.colors
        var isFocused by remember { mutableStateOf(false) }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
                .focusCyanBorder(isFocused = isFocused)
                .clip(RoundedCornerShape(MidnightCyanTokens.CardCornerRadius))
                .background(if (isFocused) colors.surfaceElevated else colors.surface)
                .onFocusChanged { isFocused = it.isFocused }
                .clickable(onClick = option.onClick)
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Icon(
                painter = painterResource(option.iconRes),
                contentDescription = option.title,
                tint = if (isFocused) colors.accent else colors.textSecondary,
                modifier = Modifier.size(34.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = option.title,
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = option.subtitle,
                    color = colors.textSecondary,
                    fontSize = 13.sp
                )
            }
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Composable
    private fun GeneralSettingsScreen() {
        val colors = TvTheme.colors
        val featureFlags by FeatureRepository.flags.collectAsState()
        val firstItemFocus = remember { FocusRequester() }
        var showThemePicker by remember { mutableStateOf(false) }
        var showVideoUrlDialog by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) { runCatching { firstItemFocus.requestFocus() } }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bgTop)
                .padding(
                    horizontal = MidnightCyanTokens.OverscanHorizontal,
                    vertical = MidnightCyanTokens.OverscanVertical
                )
        ) {
            SettingsHeader(
                title = "General Settings",
                subtitle = "Theme, Android TV system settings, inputs & app permissions"
            )

            Spacer(modifier = Modifier.height(22.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp, start = 4.dp, end = 4.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .focusRestorer()
            ) {
                item { SectionLabel("APPEARANCE") }
                item {
                    SettingsRowItem(
                        title = "App Theme",
                        summary = "Choose launcher color palette",
                        badgeText = colors.displayName,
                        onClick = { showThemePicker = true },
                        modifier = Modifier.focusRequester(firstItemFocus)
                    )
                }
                item {
                    val currentTimeout = ScreensaverTimeout.fromMinutes(featureFlags.screensaverTimeoutMinutes)
                    SettingsRowItem(
                        title = "Screensaver",
                        summary = "Show ambient screensaver after inactivity (tap to cycle)",
                        badgeText = currentTimeout.label,
                        onClick = {
                            val options = ScreensaverTimeout.entries
                            val nextIndex = (options.indexOf(currentTimeout) + 1) % options.size
                            FeatureRepository.setScreensaverTimeoutMinutes(
                                this@SettingsActivity,
                                options[nextIndex].minutes
                            )
                        }
                    )
                }
                item {
                    val currentScreensaverTheme = ScreensaverTheme.fromId(featureFlags.screensaverTheme)
                    SettingsRowItem(
                        title = "Screensaver Scene",
                        summary = "Choose seasonal or holiday screensaver scene (tap to cycle)",
                        badgeText = currentScreensaverTheme.label,
                        onClick = {
                            val themes = ScreensaverTheme.entries
                            val nextIndex = (themes.indexOf(currentScreensaverTheme) + 1) % themes.size
                            FeatureRepository.setScreensaverTheme(
                                this@SettingsActivity,
                                themes[nextIndex].id
                            )
                        }
                    )
                }
                item {
                    SettingsRowItem(
                        title = "Custom Video URL",
                        summary = if (featureFlags.screensaverVideoUrl.isNotBlank()) {
                            featureFlags.screensaverVideoUrl
                        } else {
                            "Set a local network .mp4 URL for the Custom Video screensaver"
                        },
                        badgeText = if (featureFlags.screensaverVideoUrl.isNotBlank()) "Set" else "None",
                        onClick = { showVideoUrlDialog = true }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    SectionLabel("FEATURES")
                }
                item {
                    SettingsRowItem(
                        title = "Home",
                        summary = "Show Smart Home tab, dashboard cards, and doorbell notifications",
                        badgeText = if (featureFlags.homeEnabled) "On" else "Off",
                        onClick = {
                            FeatureRepository.setHomeEnabled(
                                this@SettingsActivity,
                                !featureFlags.homeEnabled
                            )
                        }
                    )
                }
                item {
                    SettingsRowItem(
                        title = "Cameras",
                        summary = "Show Cameras tab in the side navigation rail",
                        badgeText = if (featureFlags.camerasEnabled) "On" else "Off",
                        onClick = {
                            FeatureRepository.setCamerasEnabled(
                                this@SettingsActivity,
                                !featureFlags.camerasEnabled
                            )
                        }
                    )
                }
                item {
                    SettingsRowItem(
                        title = "Movie Picker",
                        summary = "Show Movie Picker tab in the side navigation rail",
                        badgeText = if (featureFlags.moviePickerEnabled) "On" else "Off",
                        onClick = {
                            FeatureRepository.setMoviePickerEnabled(
                                this@SettingsActivity,
                                !featureFlags.moviePickerEnabled
                            )
                        }
                    )
                }
                item {
                    val currentTheme = MoviePickerSeasonTheme.fromId(featureFlags.moviePickerTheme)
                    SettingsRowItem(
                        title = "Movie Picker Theme",
                        summary = "Tap to cycle seasonal themes (Christmas, Halloween, Family, Date Night...)",
                        badgeText = currentTheme.label,
                        onClick = {
                            val themes = MoviePickerSeasonTheme.entries
                            val nextIndex = (themes.indexOf(currentTheme) + 1) % themes.size
                            FeatureRepository.setMoviePickerTheme(
                                this@SettingsActivity,
                                themes[nextIndex].id
                            )
                        }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    SectionLabel("SYSTEM")
                }
                item {
                    SettingsRowItem(
                        title = "Android TV Settings",
                        summary = "Open device display, sound, apps & accounts settings",
                        onClick = { launchAction(Settings.ACTION_SETTINGS) }
                    )
                }
                item {
                    SettingsRowItem(
                        title = "Network & Wi-Fi",
                        summary = "Configure Wi-Fi, Ethernet & IP address",
                        onClick = { launchAction(Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_SETTINGS) }
                    )
                }
                item {
                    SettingsRowItem(
                        title = "System TV Inputs",
                        summary = "Open Android TV hardware input selector",
                        onClick = { launchAction("com.android.tv.action.VIEW_INPUTS", Settings.ACTION_SETTINGS) }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    SectionLabel("APP & PERMISSIONS")
                }
                item {
                    SettingsRowItem(
                        title = "Install Unknown Apps",
                        summary = "Required for in-app GitHub Releases APK updates",
                        onClick = {
                            val pkgUri = Uri.parse("package:$packageName")
                            if (runCatching {
                                    startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, pkgUri))
                                }.isFailure
                            ) {
                                launchAction(Settings.ACTION_SETTINGS)
                            }
                        }
                    )
                }
                item {
                    SettingsRowItem(
                        title = "MinimalTV Version",
                        summary = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • nmaclean/android-minimal-tv",
                        badgeText = "v${BuildConfig.VERSION_NAME}",
                        onClick = { UpdatePromptDialog(this@SettingsActivity).show() }
                    )
                }
            }
        }

        if (showThemePicker) {
            ThemePickerDialog(
                currentPalette = colors,
                onSelect = { selected ->
                    ThemeRepository.selectTheme(this@SettingsActivity, selected.id)
                    showThemePicker = false
                },
                onDismiss = { showThemePicker = false }
            )
        }

        if (showVideoUrlDialog) {
            VideoUrlDialog(
                initialUrl = featureFlags.screensaverVideoUrl,
                onSave = { url ->
                    FeatureRepository.setScreensaverVideoUrl(this@SettingsActivity, url)
                    showVideoUrlDialog = false
                },
                onDismiss = { showVideoUrlDialog = false }
            )
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Composable
    private fun VideoUrlDialog(
        initialUrl: String,
        onSave: (String) -> Unit,
        onDismiss: () -> Unit
    ) {
        val colors = TvTheme.colors
        var text by remember { mutableStateOf(initialUrl) }
        val textFieldFocus = remember { FocusRequester() }
        val cancelFocus = remember { FocusRequester() }
        val saveFocus = remember { FocusRequester() }

        LaunchedEffect(Unit) {
            runCatching { textFieldFocus.requestFocus() }
        }

        androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface, RoundedCornerShape(16.dp))
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Custom Screensaver Video URL",
                    color = colors.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Enter a local network .mp4 URL (e.g. http://192.168.1.10/fireplace.mp4)",
                    color = colors.textSecondary,
                    fontSize = 14.sp
                )
                androidx.compose.foundation.text.BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = colors.textPrimary,
                        fontSize = 16.sp
                    ),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(textFieldFocus)
                        .onPreviewKeyEvent { keyEvent ->
                            if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.DirectionDown) {
                                runCatching { saveFocus.requestFocus() }
                                true
                            } else {
                                false
                            }
                        }
                        .background(colors.bgTop, RoundedCornerShape(8.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    androidx.tv.material3.Button(
                        onClick = onDismiss,
                        modifier = Modifier.focusRequester(cancelFocus)
                    ) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    androidx.tv.material3.Button(
                        onClick = { onSave(text) },
                        modifier = Modifier.focusRequester(saveFocus)
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }

    @OptIn(ExperimentalTvMaterial3Api::class)
    @Composable
    private fun ThemePickerDialog(
        currentPalette: TvPalette,
        onSelect: (TvPalette) -> Unit,
        onDismiss: () -> Unit
    ) {
        val colors = TvTheme.colors
        val selectedFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { selectedFocus.requestFocus() } }

        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.scrim),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(min = 480.dp, max = 640.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.modalBg)
                        .focusCyanBorder(isFocused = false, cornerRadius = 16.dp)
                        .padding(24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Select App Theme",
                            color = colors.accent,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        TvPillButton(label = "Close", selected = false, onClick = onDismiss)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(4.dp)
                    ) {
                        items(ThemePresets.all, key = { it.id }) { preset ->
                            val isSelected = preset.id == currentPalette.id
                            var focused by remember { mutableStateOf(false) }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (isSelected) Modifier.focusRequester(selectedFocus) else Modifier)
                                    .focusCyanBorder(isFocused = focused, cornerRadius = 10.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (focused) colors.surfaceElevated else colors.surface)
                                    .onFocusChanged { focused = it.isFocused }
                                    .clickable { onSelect(preset) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    // Palette preview swatches: background, surface, accent
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        ColorSwatch(preset.bgTop, colors.divider)
                                        ColorSwatch(preset.surface, colors.divider)
                                        ColorSwatch(preset.accent, colors.divider)
                                    }
                                    Text(
                                        text = preset.displayName,
                                        color = colors.textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(colors.accent)
                                            .padding(horizontal = 10.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = "ACTIVE",
                                            color = colors.onAccent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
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

    @Composable
    private fun ColorSwatch(color: Color, borderColor: Color) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, borderColor, CircleShape)
        )
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Composable
    private fun DashboardAppsSettingsScreen() {
        val colors = TvTheme.colors
        val appLoader = remember { AppLoader(packageManager) }
        val appsPrefs = remember { DashboardAppsPreferences(this@SettingsActivity) }
        var enabledPackages by remember { mutableStateOf(appsPrefs.getDashboardPackages()) }
        var installedApps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
        var isLoading by remember { mutableStateOf(true) }

        LaunchedEffect(Unit) {
            ioExecutor.execute {
                val loaded = AppLoader(packageManager).loadAllInstalledApps(excludePackage = packageName)
                runOnUiThread {
                    installedApps = loaded
                    isLoading = false
                }
            }
        }

        val installedByPkg = remember(installedApps) { installedApps.associateBy { it.packageName } }
        val enabledApps = remember(enabledPackages, installedByPkg) {
            enabledPackages.mapNotNull { pkg -> installedByPkg[pkg] }
        }
        val availableApps = remember(enabledPackages, installedApps) {
            val enabledSet = enabledPackages.toSet()
            installedApps.filter { it.packageName !in enabledSet }
        }

        fun updateEnabled(next: List<String>) {
            enabledPackages = next
            appsPrefs.saveDashboardPackages(next)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bgTop)
                .padding(
                    horizontal = MidnightCyanTokens.OverscanHorizontal,
                    vertical = MidnightCyanTokens.OverscanVertical
                )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsHeader(
                    title = "Dashboard Apps",
                    subtitle = "Add, remove, and reorder apps shown on the home dashboard"
                )
                TvPillButton(
                    label = "Reset Default",
                    selected = false,
                    onClick = {
                        appsPrefs.resetToDefault()
                        enabledPackages = appsPrefs.getDashboardPackages()
                    }
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            if (isLoading) {
                Text(
                    text = "Loading installed applications...",
                    color = colors.textSecondary,
                    fontSize = 15.sp
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp, start = 4.dp, end = 4.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .focusRestorer()
                ) {
                    item { SectionLabel("DASHBOARD ORDER (${enabledApps.size})") }
                    if (enabledApps.isEmpty()) {
                        item {
                            Text(
                                text = "No apps selected. Add apps from the list below.",
                                color = colors.textSecondary,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    } else {
                        items(enabledApps.size, key = { idx -> "enabled_${enabledApps[idx].packageName}" }) { index ->
                            val app = enabledApps[index]
                            DashboardEnabledAppRow(
                                position = index + 1,
                                app = app,
                                canMoveUp = index > 0,
                                canMoveDown = index < enabledApps.lastIndex,
                                onMoveUp = {
                                    val visiblePackages = enabledApps.map { it.packageName }
                                    updateEnabled(DashboardAppsPreferences.moveUp(visiblePackages, app.packageName))
                                },
                                onMoveDown = {
                                    val visiblePackages = enabledApps.map { it.packageName }
                                    updateEnabled(DashboardAppsPreferences.moveDown(visiblePackages, app.packageName))
                                },
                                onLaunch = { appLoader.launchApp(this@SettingsActivity, app.packageName) },
                                onRemove = { updateEnabled(DashboardAppsPreferences.togglePackage(enabledPackages, app.packageName)) }
                            )
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(10.dp))
                        SectionLabel("AVAILABLE APPS (${availableApps.size})")
                    }
                    items(availableApps, key = { "avail_${it.packageName}" }) { app ->
                        DashboardAvailableAppRow(
                            app = app,
                            onUninstall = {
                                val pkgUri = Uri.parse("package:${app.packageName}")
                                val deleteIntent = Intent(Intent.ACTION_DELETE, pkgUri).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                if (runCatching { startActivity(deleteIntent) }.isFailure) {
                                    val detailsIntent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        pkgUri
                                    ).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    runCatching { startActivity(detailsIntent) }
                                }
                            },
                            onLaunch = { appLoader.launchApp(this@SettingsActivity, app.packageName) },
                            onAdd = { updateEnabled(DashboardAppsPreferences.togglePackage(enabledPackages, app.packageName)) }
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun DashboardAppIcon(app: AppEntry) {
        val colors = TvTheme.colors
        if (app.bitmap != null) {
            Image(
                bitmap = app.bitmap,
                contentDescription = app.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(56.dp)
                    .height(32.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.surfaceElevated)
            )
        } else {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(32.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.surfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = app.label.take(1).uppercase(),
                    color = colors.textSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    @Composable
    private fun DashboardEnabledAppRow(
        position: Int,
        app: AppEntry,
        canMoveUp: Boolean,
        canMoveDown: Boolean,
        onMoveUp: () -> Unit,
        onMoveDown: () -> Unit,
        onLaunch: () -> Unit,
        onRemove: () -> Unit
    ) {
        val colors = TvTheme.colors
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(MidnightCyanTokens.CardCornerRadius))
                .background(colors.surface)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "$position.",
                color = colors.accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(30.dp)
            )
            DashboardAppIcon(app)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = app.packageName,
                    color = colors.textMuted,
                    fontSize = 12.sp
                )
            }
            TvPillButton(label = "▲", selected = false, enabled = canMoveUp, onClick = onMoveUp)
            TvPillButton(label = "▼", selected = false, enabled = canMoveDown, onClick = onMoveDown)
            TvPillButton(label = "Launch", selected = false, onClick = onLaunch)
            Box(modifier = Modifier.width(96.dp), contentAlignment = Alignment.CenterEnd) {
                TvPillButton(label = "Remove", selected = false, onClick = onRemove)
            }
        }
    }

    @Composable
    private fun DashboardAvailableAppRow(
        app: AppEntry,
        onUninstall: () -> Unit,
        onLaunch: () -> Unit,
        onAdd: () -> Unit
    ) {
        val colors = TvTheme.colors
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(MidnightCyanTokens.CardCornerRadius))
                .background(colors.surface)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DashboardAppIcon(app)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = app.packageName,
                    color = colors.textMuted,
                    fontSize = 12.sp
                )
            }
            if (app.canUninstall) {
                TvPillButton(label = "Uninstall", selected = false, onClick = onUninstall)
            }
            TvPillButton(label = "Launch", selected = false, onClick = onLaunch)
            Box(modifier = Modifier.width(96.dp), contentAlignment = Alignment.CenterEnd) {
                TvPillButton(label = "+ Add", selected = false, onClick = onAdd)
            }
        }
    }

    @OptIn(ExperimentalComposeUiApi::class, ExperimentalTvMaterial3Api::class)
    @Composable
    private fun HomeApiSettingsScreen() {
        val colors = TvTheme.colors
        val url by urlState
        val token by tokenState
        val savedUrlPreview by savedUrlPreviewState
        val maskedTokenPreview by maskedTokenPreviewState
        val haStatus by haStatusState
        val isTesting by isTestingState
        val webRunning by webServerRunningState
        val webBanner by webServerBannerState
        val firstButtonFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { firstButtonFocus.requestFocus() } }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bgTop)
                .padding(
                    horizontal = MidnightCyanTokens.OverscanHorizontal,
                    vertical = MidnightCyanTokens.OverscanVertical
                )
        ) {
            SettingsHeader(
                title = "Home API",
                subtitle = "BFF server URL, bearer token & browser paste setup"
            )

            Spacer(modifier = Modifier.height(20.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp, start = 4.dp, end = 4.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .focusRestorer()
            ) {
                item { SectionLabel("BROWSER SETUP") }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(MidnightCyanTokens.CardCornerRadius))
                            .background(colors.surface)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                            Text(
                                text = "Local Web Config Server",
                                color = colors.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = webBanner.first,
                                color = toneColor(webBanner.second, colors),
                                fontSize = 13.sp
                            )
                        }
                        TvPillButton(
                            label = if (webRunning) "Stop Web Config" else "Start Web Config",
                            selected = webRunning,
                            onClick = {
                                if (webRunning) stopLocalConfigServer() else startLocalConfigServer()
                            },
                            modifier = Modifier.focusRequester(firstButtonFocus)
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    SectionLabel("HOME API CONNECTION")
                }
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(MidnightCyanTokens.CardCornerRadius))
                            .background(colors.surface)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        TvInputField(
                            label = "Home API URL",
                            preview = savedUrlPreview.ifBlank { "Not configured" },
                            value = url,
                            onValueChange = { urlState.value = it },
                            placeholder = "Press OK to enter URL",
                            keyboardType = KeyboardType.Uri,
                            isPassword = false
                        )

                        TvInputField(
                            label = "Bearer Token",
                            preview = maskedTokenPreview.ifBlank { "Not configured" },
                            value = token,
                            onValueChange = { tokenState.value = it },
                            placeholder = "Press OK to enter token",
                            keyboardType = KeyboardType.Password,
                            isPassword = true
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TvPillButton(
                                label = if (isTesting) "Testing…" else "Test Connection",
                                selected = false,
                                onClick = { if (!isTesting) runConnectionTest() }
                            )
                            TvPillButton(
                                label = "Save",
                                selected = false,
                                onClick = ::saveConfiguration
                            )
                            haStatus?.let { (msg, tone) ->
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = msg,
                                    color = toneColor(tone, colors),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun toneColor(tone: StatusTone, colors: TvPalette): Color = when (tone) {
        StatusTone.NEUTRAL -> colors.textSecondary
        StatusTone.ACCENT -> colors.accent
        StatusTone.SUCCESS -> colors.success
        StatusTone.ERROR -> colors.error
    }

    @OptIn(ExperimentalTvMaterial3Api::class)
    @Composable
    private fun SettingsHeader(
        title: String,
        subtitle: String
    ) {
        val colors = TvTheme.colors
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 14.sp
                )
            }
            LiveClockHeader()
        }
    }

    @OptIn(ExperimentalTvMaterial3Api::class)
    @Composable
    private fun SettingsRowItem(
        title: String,
        summary: String,
        badgeText: String? = null,
        onClick: () -> Unit,
        modifier: Modifier = Modifier
    ) {
        val colors = TvTheme.colors
        var isFocused by remember { mutableStateOf(false) }

        Row(
            modifier = modifier
                .fillMaxWidth()
                .focusCyanBorder(isFocused = isFocused)
                .clip(RoundedCornerShape(MidnightCyanTokens.CardCornerRadius))
                .background(if (isFocused) colors.surfaceElevated else colors.surface)
                .onFocusChanged { isFocused = it.isFocused }
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = summary,
                    color = colors.textSecondary,
                    fontSize = 13.sp
                )
            }
            if (badgeText != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.bgBottom)
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = colors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    @OptIn(ExperimentalComposeUiApi::class, ExperimentalTvMaterial3Api::class)
    @Composable
    private fun TvInputField(
        label: String,
        preview: String,
        value: String,
        onValueChange: (String) -> Unit,
        placeholder: String,
        keyboardType: KeyboardType,
        isPassword: Boolean
    ) {
        val colors = TvTheme.colors
        var boxFocused by remember { mutableStateOf(false) }
        var editing by remember { mutableStateOf(false) }
        val boxFocus = remember { FocusRequester() }
        val fieldFocus = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current

        LaunchedEffect(editing) {
            if (editing) {
                runCatching { fieldFocus.requestFocus() }
                keyboard?.show()
            }
        }

        fun finishEditing() {
            keyboard?.hide()
            editing = false
            runCatching { boxFocus.requestFocus() }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = preview,
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .focusCyanBorder(isFocused = boxFocused || editing, cornerRadius = 10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.modalBg)
                    .focusRequester(boxFocus)
                    .onFocusChanged { boxFocused = it.hasFocus }
                    .clickable { editing = true }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = colors.textMuted,
                        fontSize = 14.sp
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                    textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.sp),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = keyboardType,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { finishEditing() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(fieldFocus)
                        .focusProperties { canFocus = editing }
                        .onFocusChanged { if (!it.isFocused && editing) editing = false }
                )
            }
        }
    }

    @OptIn(ExperimentalTvMaterial3Api::class)
    @Composable
    private fun SectionLabel(text: String) {
        Text(
            text = text,
            color = TvTheme.colors.accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
    }

    private fun launchAction(primary: String, fallback: String? = null) {
        if (runCatching { startActivity(Intent(primary)) }.isFailure && fallback != null) {
            runCatching { startActivity(Intent(fallback)) }
        }
    }

    private fun startLocalConfigServer() {
        if (localConfigWebServer != null) return
        val ip = LocalConfigWebServer.getLocalIpv4Address(this)
        if (ip == null) {
            webServerBannerState.value = "Local setup server unavailable" to StatusTone.NEUTRAL
            return
        }

        try {
            val server = LocalConfigWebServer(
                preferences = preferences,
                onConfigSaved = { savedUrl ->
                    populateCurrentConfig()
                    haStatusState.value = "Saved from browser for $savedUrl" to StatusTone.SUCCESS
                }
            )
            val port = server.start()
            localConfigWebServer = server
            webServerRunningState.value = true
            webServerBannerState.value = "Configure from phone/PC browser: http://$ip:$port" to StatusTone.ACCENT
        } catch (_: Exception) {
            webServerBannerState.value = "Local setup server unavailable" to StatusTone.NEUTRAL
        }
    }

    private fun stopLocalConfigServer() {
        localConfigWebServer?.stop()
        localConfigWebServer = null
        webServerRunningState.value = false
        webServerBannerState.value = "Web config server stopped" to StatusTone.NEUTRAL
    }

    private fun populateCurrentConfig() {
        val currentUrl = preferences.getUrl()
        val currentToken = preferences.getToken()
        urlState.value = currentUrl
        tokenState.value = currentToken
        savedUrlPreviewState.value = currentUrl
        maskedTokenPreviewState.value = HomeApiPreferences.maskToken(currentToken)
    }

    private fun saveConfiguration() {
        val normalizedUrl = HomeApiPreferences.normalizeUrl(urlState.value)
        val trimmedToken = tokenState.value.trim()

        if (normalizedUrl.isEmpty() || trimmedToken.isEmpty()) {
            haStatusState.value = "Enter both a Home API URL and a bearer token." to StatusTone.ERROR
            return
        }

        preferences.save(normalizedUrl, trimmedToken)
        populateCurrentConfig()
        haStatusState.value = "Saved configuration for $normalizedUrl" to StatusTone.SUCCESS
    }

    private fun runConnectionTest() {
        val url = urlState.value
        val token = tokenState.value
        isTestingState.value = true
        haStatusState.value = "Testing connection..." to StatusTone.NEUTRAL

        ioExecutor.execute {
            val result = HomeApiManager.testConnection(url, token)
            runOnUiThread {
                isTestingState.value = false
                haStatusState.value = result.message to if (result.success) {
                    StatusTone.SUCCESS
                } else {
                    StatusTone.ERROR
                }
            }
        }
    }
}
