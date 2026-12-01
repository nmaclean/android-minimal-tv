package com.nmaclean.minimaltv.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.nmaclean.minimaltv.CameraMotionEvent
import com.nmaclean.minimaltv.DashboardData
import com.nmaclean.minimaltv.HomeClimateItem
import com.nmaclean.minimaltv.HomeDetailRow
import com.nmaclean.minimaltv.HomeEvState
import com.nmaclean.minimaltv.EnergySavingsData
import com.nmaclean.minimaltv.HomeHistoryData
import com.nmaclean.minimaltv.HomeLightItem
import com.nmaclean.minimaltv.MediaPlaybackSession
import com.nmaclean.minimaltv.TrendCategory
import com.nmaclean.minimaltv.TvStreamSession
import com.nmaclean.minimaltv.WatchingData
import com.nmaclean.minimaltv.ui.components.HaMetricCard
import com.nmaclean.minimaltv.ui.components.TrendChartCard
import com.nmaclean.minimaltv.ui.components.metricCards
import com.nmaclean.minimaltv.ui.theme.LiveClockHeader
import com.nmaclean.minimaltv.ui.theme.MidnightCyanTokens
import com.nmaclean.minimaltv.ui.theme.TvPillButton
import com.nmaclean.minimaltv.ui.theme.TvTheme
import com.nmaclean.minimaltv.ui.theme.focusCyanBorder
import kotlinx.coroutines.delay
import java.util.Locale

private enum class SmartHomeDetailKind(val title: String) {
    SOLAR("Solar & Battery Details"),
    CLIMATE_LIGHTS("Climate & Lights"),
    EV("Kia EV3 & Charger Details"),
    DOORBELL("Doorbell & Weather")
}

/**
 * Full-size Smart Home dashboard backed by Home API (`maclean-home-bff`),
 * with 2×2 focusable cards, drill-down detail modals, and live light/plug toggles.
 */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalTvMaterial3Api::class)
@Composable
fun SmartHomeScreen(
    dashboard: DashboardData,
    homeApiConfigured: Boolean,
    onToggleLight: (HomeLightItem) -> Unit = {},
    onSetLightBrightness: (HomeLightItem, Int) -> Unit = { _, _ -> },
    onSetClimateTemp: (String, Double) -> Unit = { _, _ -> },
    onToggleEvCharging: (Boolean) -> Unit = {},
    onSetEvChargeLimit: (Int) -> Unit = {},
    onToggleEvPreheat: (Boolean) -> Unit = {},
    onLoadHistory: (hours: Int, onResult: (Result<HomeHistoryData>) -> Unit) -> Unit = { _, cb ->
        cb(Result.failure(IllegalStateException("History unavailable")))
    },
    onLoadSavings: (onResult: (Result<EnergySavingsData>) -> Unit) -> Unit = { cb ->
        cb(Result.failure(IllegalStateException("Savings unavailable")))
    },
    onLoadWatching: (onResult: (Result<WatchingData>) -> Unit) -> Unit = { cb ->
        cb(Result.failure(IllegalStateException("Watching unavailable")))
    },
    modifier: Modifier = Modifier
) {
    val colors = TvTheme.colors
    var activeDetail by remember { mutableStateOf<SmartHomeDetailKind?>(null) }
    var showTrends by remember { mutableStateOf(false) }
    var showWatching by remember { mutableStateOf(false) }

    BackHandler(enabled = activeDetail != null || showTrends || showWatching) {
        when {
            activeDetail != null -> activeDetail = null
            showTrends -> showTrends = false
            showWatching -> showWatching = false
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = MidnightCyanTokens.OverscanHorizontal,
                    vertical = MidnightCyanTokens.OverscanVertical
                )
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Smart Home",
                        color = colors.textPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (homeApiConfigured) "Home API • Select any card for details & controls" else "Home API is not configured",
                        color = colors.textSecondary,
                        fontSize = 14.sp
                    )
                }
                if (homeApiConfigured) {
                    TvPillButton(
                        label = "👁 Watching",
                        selected = false,
                        onClick = { showWatching = true }
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    TvPillButton(
                        label = "📈 Trends",
                        selected = false,
                        onClick = { showTrends = true }
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                }
                LiveClockHeader(weatherText = dashboard.weatherText)
            }

            Spacer(modifier = Modifier.height(22.dp))

            val metrics = dashboard.metricCards(colors)
            val solarExtra = remember(dashboard.details.solarRows) { dashboard.details.solarRows.take(3) }
            val climateExtra = remember(dashboard.details.climateRows) { dashboard.details.climateRows.take(3) }
            val evExtra = remember(dashboard.details.evRows) { dashboard.details.evRows.take(3) }
            val doorbellExtra = remember(dashboard.details.doorbellRows) { dashboard.details.doorbellRows.take(3) }

            Column(
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .focusRestorer()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    HaMetricCard(
                        title = metrics[0].title,
                        value = metrics[0].value,
                        footer = metrics[0].footer,
                        progressPercent = metrics[0].progress,
                        accent = metrics[0].accent,
                        focusable = true,
                        extraRows = solarExtra,
                        onClick = { activeDetail = SmartHomeDetailKind.SOLAR },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    HaMetricCard(
                        title = metrics[1].title,
                        value = metrics[1].value,
                        footer = metrics[1].footer,
                        progressPercent = metrics[1].progress,
                        accent = metrics[1].accent,
                        focusable = true,
                        extraRows = climateExtra,
                        onClick = { activeDetail = SmartHomeDetailKind.CLIMATE_LIGHTS },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    HaMetricCard(
                        title = metrics[2].title,
                        value = metrics[2].value,
                        footer = metrics[2].footer,
                        progressPercent = metrics[2].progress,
                        accent = metrics[2].accent,
                        focusable = true,
                        extraRows = evExtra,
                        onClick = { activeDetail = SmartHomeDetailKind.EV },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    HaMetricCard(
                        title = metrics[3].title,
                        value = metrics[3].value,
                        footer = metrics[3].footer,
                        progressPercent = metrics[3].progress,
                        accent = metrics[3].accent,
                        focusable = true,
                        extraRows = doorbellExtra,
                        onClick = { activeDetail = SmartHomeDetailKind.DOORBELL },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }

        activeDetail?.let { kind ->
            SmartHomeDetailModal(
                kind = kind,
                dashboard = dashboard,
                onToggleLight = onToggleLight,
                onSetLightBrightness = onSetLightBrightness,
                onSetClimateTemp = onSetClimateTemp,
                onToggleEvCharging = onToggleEvCharging,
                onSetEvChargeLimit = onSetEvChargeLimit,
                onToggleEvPreheat = onToggleEvPreheat,
                onDismiss = { activeDetail = null }
            )
        }

        if (showTrends) {
            SmartHomeTrendsDialog(
                onLoadHistory = onLoadHistory,
                onLoadSavings = onLoadSavings,
                onDismiss = { showTrends = false }
            )
        }

        if (showWatching) {
            SmartHomeWatchingDialog(
                onLoadWatching = onLoadWatching,
                onDismiss = { showWatching = false }
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SmartHomeDetailModal(
    kind: SmartHomeDetailKind,
    dashboard: DashboardData,
    onToggleLight: (HomeLightItem) -> Unit,
    onSetLightBrightness: (HomeLightItem, Int) -> Unit,
    onSetClimateTemp: (String, Double) -> Unit,
    onToggleEvCharging: (Boolean) -> Unit,
    onSetEvChargeLimit: (Int) -> Unit,
    onToggleEvPreheat: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TvTheme.colors
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(kind) {
        runCatching { closeFocus.requestFocus() }
    }

    val rows = when (kind) {
        SmartHomeDetailKind.SOLAR -> dashboard.details.solarRows
        SmartHomeDetailKind.CLIMATE_LIGHTS -> if (dashboard.details.climates.isEmpty()) dashboard.details.climateRows else emptyList()
        SmartHomeDetailKind.EV -> dashboard.details.evRows
        SmartHomeDetailKind.DOORBELL -> dashboard.details.doorbellRows
    }
    val lights = if (kind == SmartHomeDetailKind.CLIMATE_LIGHTS) dashboard.details.lights else emptyList()
    val climates = if (kind == SmartHomeDetailKind.CLIMATE_LIGHTS) dashboard.details.climates else emptyList()
    val evState = if (kind == SmartHomeDetailKind.EV) dashboard.details.ev else null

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
                    .widthIn(min = 520.dp, max = 720.dp)
                    .fillMaxHeight(0.84f)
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
                        text = kind.title,
                        color = colors.accent,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    TvPillButton(
                        label = "Close",
                        selected = false,
                        onClick = onDismiss,
                        modifier = Modifier.focusRequester(closeFocus)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp, start = 4.dp, end = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (evState != null) {
                        item {
                            Text(
                                text = "EV CONTROLS",
                                color = colors.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                        item {
                            EvControlSection(
                                ev = evState,
                                onToggleCharging = onToggleEvCharging,
                                onSetChargeLimit = onSetEvChargeLimit,
                                onTogglePreheat = onToggleEvPreheat
                            )
                        }
                        item {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "VEHICLE STATUS",
                                color = colors.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }

                    if (lights.isNotEmpty()) {
                        item {
                            Text(
                                text = "LIGHTS & PLUGS (OK TO TOGGLE • DIM PRESETS)",
                                color = colors.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                        items(lights, key = { it.entityId }) { light ->
                            LightControlRow(
                                light = light,
                                onToggle = { onToggleLight(light) },
                                onSetBrightness = { pct -> onSetLightBrightness(light, pct) }
                            )
                        }
                        item {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "CLIMATE ZONES",
                                color = colors.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }

                    if (climates.isNotEmpty()) {
                        items(climates, key = { it.entityId }) { zone ->
                            ClimateControlRow(
                                zone = zone,
                                onSetTemp = { nextTemp -> onSetClimateTemp(zone.entityId, nextTemp) }
                            )
                        }
                    }

                    items(rows) { row ->
                        DetailKeyValueRow(row = row)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun LightControlRow(
    light: HomeLightItem,
    onToggle: () -> Unit,
    onSetBrightness: (Int) -> Unit
) {
    val colors = TvTheme.colors
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusCyanBorder(isFocused = focused, cornerRadius = 10.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) colors.surfaceElevated else colors.surface)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .onFocusChanged { focused = it.isFocused }
                .clickable(enabled = light.available, onClick = onToggle)
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = light.name,
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                if (light.room.isNotBlank()) {
                    Text(
                        text = light.room,
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }
            val badgeText = when {
                !light.available -> "OFFLINE"
                light.isOn && light.brightnessPct != null -> "ON • ${light.brightnessPct}%"
                light.isOn -> "ON"
                else -> "OFF"
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (light.isOn && light.available) colors.accent else colors.bgBottom)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = badgeText,
                    color = if (light.isOn && light.available) colors.onAccent else colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (light.supportsDimming && light.available) {
            listOf(25, 50, 100).forEach { pct ->
                val isSelected = light.isOn && light.brightnessPct != null && kotlin.math.abs(light.brightnessPct - pct) <= 8
                TvPillButton(
                    label = "$pct%",
                    selected = isSelected,
                    onClick = { onSetBrightness(pct) }
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ClimateControlRow(
    zone: HomeClimateItem,
    onSetTemp: (Double) -> Unit
) {
    val colors = TvTheme.colors
    var pendingTarget by remember(zone.entityId, zone.targetTempC) {
        mutableStateOf(zone.targetTempC)
    }
    val curText = zone.currentTempC?.let {
        String.format(Locale.US, "%.1f", it).removeSuffix(".0") + "°C"
    } ?: "—"
    val targetVal = pendingTarget
    val targetText = targetVal?.let {
        String.format(Locale.US, "%.1f", it).removeSuffix(".0") + "°C"
    } ?: "—"
    val modeText = zone.mode.takeIf { it.isNotBlank() }?.replaceFirstChar { it.uppercase() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = zone.name,
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            val sub = listOfNotNull(
                "Now $curText",
                if (zone.isControllable) "Target $targetText" else null,
                modeText
            ).joinToString(" • ")
            Text(
                text = sub,
                color = colors.textSecondary,
                fontSize = 12.sp
            )
        }
        if (zone.isControllable && targetVal != null) {
            TvPillButton(
                label = "−0.5°",
                selected = false,
                onClick = {
                    val next = (targetVal - 0.5).coerceIn(10.0, 28.0)
                    pendingTarget = next
                    onSetTemp(next)
                }
            )
            TvPillButton(
                label = "+0.5°",
                selected = false,
                onClick = {
                    val next = (targetVal + 0.5).coerceIn(10.0, 28.0)
                    pendingTarget = next
                    onSetTemp(next)
                }
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun EvControlSection(
    ev: HomeEvState,
    onToggleCharging: (Boolean) -> Unit,
    onSetChargeLimit: (Int) -> Unit,
    onTogglePreheat: (Boolean) -> Unit
) {
    val colors = TvTheme.colors
    var pendingLimit by remember(ev.chargeLimitPct) { mutableStateOf(ev.chargeLimitPct) }
    var pendingCharging by remember(ev.charging) { mutableStateOf(ev.charging) }
    var pendingPreheat by remember(ev.preheatOn) { mutableStateOf(ev.preheatOn) }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "EV Charging",
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (pendingCharging) "Charging active" else if (ev.pluggedIn) "Plugged in • Idle" else "Unplugged",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }
            TvPillButton(
                label = if (pendingCharging) "Stop Charging" else "Start Charging",
                selected = pendingCharging,
                onClick = {
                    val next = !pendingCharging
                    pendingCharging = next
                    onToggleCharging(next)
                }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AC Charge Limit",
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Target: $pendingLimit%",
                    color = colors.accent,
                    fontSize = 12.sp
                )
            }
            TvPillButton(
                label = "−5%",
                selected = false,
                onClick = {
                    val next = (pendingLimit - 5).coerceIn(50, 100)
                    pendingLimit = next
                    onSetChargeLimit(next)
                }
            )
            TvPillButton(
                label = "+5%",
                selected = false,
                onClick = {
                    val next = (pendingLimit + 5).coerceIn(50, 100)
                    pendingLimit = next
                    onSetChargeLimit(next)
                }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Cabin Preheat",
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (pendingPreheat) "Climate pre-conditioning on" else "Off",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }
            TvPillButton(
                label = if (pendingPreheat) "Turn Off" else "Turn On",
                selected = pendingPreheat,
                onClick = {
                    val next = !pendingPreheat
                    pendingPreheat = next
                    onTogglePreheat(next)
                }
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun DetailKeyValueRow(row: HomeDetailRow) {
    val colors = TvTheme.colors
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusCyanBorder(isFocused = focused, cornerRadius = 10.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) colors.surfaceElevated else colors.surface)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .padding(horizontal = 16.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = row.label,
            color = colors.textSecondary,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = row.value,
            color = if (row.highlight) colors.accent else colors.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalTvMaterial3Api::class)
@Composable
private fun SmartHomeTrendsDialog(
    onLoadHistory: (hours: Int, onResult: (Result<HomeHistoryData>) -> Unit) -> Unit,
    onLoadSavings: (onResult: (Result<EnergySavingsData>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TvTheme.colors
    var hours by remember { mutableStateOf(24) }
    var category by remember { mutableStateOf(TrendCategory.SAVINGS) }
    var history by remember { mutableStateOf<HomeHistoryData?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var savings by remember { mutableStateOf<EnergySavingsData?>(null) }
    var isLoadingSavings by remember { mutableStateOf(true) }
    var savingsError by remember { mutableStateOf<String?>(null) }
    val closeFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        isLoadingSavings = true
        savingsError = null
        onLoadSavings { res ->
            isLoadingSavings = false
            res.onSuccess { savings = it }
                .onFailure { savingsError = it.localizedMessage ?: "Failed to load savings" }
        }
    }

    LaunchedEffect(hours) {
        isLoading = true
        errorMsg = null
        history = null
        onLoadHistory(hours) { res ->
            isLoading = false
            res.onSuccess { history = it }
                .onFailure { errorMsg = it.localizedMessage ?: "Failed to load trends" }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { closeFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrim)
                .padding(horizontal = 36.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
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
                        text = "Smart Home Trends",
                        color = colors.accent,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TvPillButton(
                            label = "24h",
                            selected = hours == 24,
                            onClick = { hours = 24 }
                        )
                        TvPillButton(
                            label = "7d",
                            selected = hours == 168,
                            onClick = { hours = 168 }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TvPillButton(
                            label = "Close",
                            selected = false,
                            onClick = onDismiss,
                            modifier = Modifier.focusRequester(closeFocus)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.focusRestorer()
                ) {
                    TrendCategory.entries.forEach { cat ->
                        TvPillButton(
                            label = cat.label,
                            selected = category == cat,
                            onClick = { category = cat }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                val data = history
                if (category == TrendCategory.SAVINGS) {
                    SavingsTrendsView(
                        savings = savings,
                        isLoading = isLoadingSavings,
                        errorMsg = savingsError,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                } else when {
                    isLoading && data == null -> {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(text = "Loading ${hours}h history…", color = colors.textSecondary, fontSize = 16.sp)
                        }
                    }
                    errorMsg != null && data == null -> {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(text = errorMsg ?: "Error", color = colors.error, fontSize = 16.sp)
                        }
                    }
                    data != null -> {
                        if (category == TrendCategory.CAMERAS) {
                            if (data.cameraEvents.isEmpty()) {
                                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Text(text = "No camera motion events in last ${hours}h", color = colors.textSecondary, fontSize = 16.sp)
                                }
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(4.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    items(data.cameraEvents, key = { it.entityId }) { cam ->
                                        CameraEventRow(cam)
                                    }
                                }
                            }
                        } else if (category == TrendCategory.LIGHTS) {
                            if (data.lightSeries.isEmpty()) {
                                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Text(text = "No lights history in last ${hours}h", color = colors.textSecondary, fontSize = 16.sp)
                                }
                            } else {
                                val lightUsages = remember(data.lightSeries, data.hours) {
                                    data.lightSeries
                                        .map { it to computeLightHoursOn(it, data.hours) }
                                        .sortedByDescending { it.second }
                                }
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(4.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    items(lightUsages, key = { it.first.entityId }) { (series, hrsOn) ->
                                        LightUsageRow(
                                            label = series.label,
                                            hoursOn = hrsOn,
                                            windowHours = data.hours
                                        )
                                    }
                                }
                            }
                        } else {
                            val list = when (category) {
                                TrendCategory.SAVINGS -> emptyList()
                                TrendCategory.ENERGY -> data.energySeries
                                TrendCategory.TEMPS -> data.tempSeries
                                TrendCategory.LIGHTS -> data.lightSeries
                                TrendCategory.CAMERAS -> emptyList()
                            }
                            if (list.isEmpty()) {
                                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Text(text = "No ${category.label.lowercase()} history in last ${hours}h", color = colors.textSecondary, fontSize = 16.sp)
                                }
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(2),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    contentPadding = PaddingValues(4.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    items(list, key = { it.entityId }) { series ->
                                        val strokeColor = when (category) {
                                            TrendCategory.SAVINGS -> colors.success
                                            TrendCategory.ENERGY -> if (series.entityId.contains("pv")) colors.warning else colors.accent
                                            TrendCategory.TEMPS -> colors.accent
                                            TrendCategory.LIGHTS -> colors.success
                                            TrendCategory.CAMERAS -> colors.accent
                                        }
                                        TrendChartCard(
                                            series = series,
                                            hours = data.hours,
                                            lineColor = strokeColor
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
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SavingsTrendsView(
    savings: EnergySavingsData?,
    isLoading: Boolean,
    errorMsg: String?,
    modifier: Modifier = Modifier
) {
    val colors = TvTheme.colors
    when {
        isLoading && savings == null -> {
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                Text(text = "Loading energy, solar & EV savings…", color = colors.textSecondary, fontSize = 16.sp)
            }
        }
        errorMsg != null && savings == null -> {
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                Text(text = errorMsg, color = colors.error, fontSize = 16.sp)
            }
        }
        savings != null -> {
            val locale = java.util.Locale.UK
            Column(
                modifier = modifier,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${savings.year} Energy, Solar & EV Savings",
                            color = colors.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = String.format(
                                locale,
                                "Grid: %.0f kWh @ %.2fp (£%.2f) vs Baseline %.0f kWh @ %.2fp (£%.2f)",
                                savings.fromGridKwh,
                                savings.activeOffPeakRateGbp * 100.0,
                                savings.actualGridCostGbp,
                                savings.consumptionKwh,
                                savings.benchmarkRateGbp * 100.0,
                                savings.baselineStandardCostGbp
                            ),
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = String.format(locale, "£%.2f", savings.combinedTotalSavingGbp),
                        color = colors.success,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SavingsCard(
                        title = "Electricity Saving",
                        value = String.format(locale, "£%.2f", savings.electricitySavingGbp),
                        subtitle = String.format(
                            locale,
                            "Battery Arbitrage £%.2f • Solar £%.2f",
                            savings.arbitrageSavingGbp,
                            savings.solarSavingGbp
                        ),
                        accentColor = colors.accent,
                        modifier = Modifier.weight(1f)
                    )
                    SavingsCard(
                        title = "EV Petrol Saving",
                        value = String.format(locale, "£%.2f", savings.evPetrolSavingGbp),
                        subtitle = String.format(
                            locale,
                            "%.0f mi • %.2f mi/kWh • %.2fp/mi",
                            savings.evOdometerMi,
                            savings.evEfficiencyMiPerKwh,
                            savings.evCostPerMilePence
                        ),
                        accentColor = colors.success,
                        modifier = Modifier.weight(1f)
                    )
                    SavingsCard(
                        title = "Energy Mix (YTD)",
                        value = String.format(locale, "%.0f kWh", savings.consumptionKwh),
                        subtitle = String.format(
                            locale,
                            "Solar %.0f • Grid %.0f • EV %.0f kWh",
                            savings.solarKwh,
                            savings.fromGridKwh,
                            savings.evChargingKwh
                        ),
                        accentColor = colors.warning,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SavingsCard(
    title: String,
    value: String,
    subtitle: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val colors = TvTheme.colors
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .focusCyanBorder(isFocused = focused, cornerRadius = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) colors.surfaceElevated else colors.surface)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .padding(16.dp)
    ) {
        Text(
            text = title,
            color = colors.textSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            color = accentColor,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            color = colors.textSecondary,
            fontSize = 12.sp
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun CameraEventRow(event: CameraMotionEvent) {
    val colors = TvTheme.colors
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusCyanBorder(isFocused = focused, cornerRadius = 10.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) colors.surfaceElevated else colors.surface)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = event.name,
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (event.lastAt.isNotBlank()) {
                Text(
                    text = "Last motion: ${formatMotionTimestamp(event.lastAt)}",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (event.count > 0) colors.accent else colors.bgBottom)
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Text(
                text = "${event.count} events",
                color = if (event.count > 0) colors.onAccent else colors.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun LightUsageRow(
    label: String,
    hoursOn: Double,
    windowHours: Int
) {
    val colors = TvTheme.colors
    var focused by remember { mutableStateOf(false) }
    val fraction = if (windowHours > 0) (hoursOn / windowHours).toFloat().coerceIn(0f, 1f) else 0f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .focusCyanBorder(isFocused = focused, cornerRadius = 10.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) colors.surfaceElevated else colors.surface)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = String.format(java.util.Locale.US, "%.1fh", hoursOn),
                color = colors.warning,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.bgBottom)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.warning)
            )
        }
    }
}

private fun computeLightHoursOn(series: com.nmaclean.minimaltv.HistorySeries, windowHours: Int): Double {
    val pts = series.points
    val nowMs = System.currentTimeMillis()
    var ms = 0L
    for (i in pts.indices) {
        if (pts[i].v >= 0.5) {
            val t1 = parseIsoMillis(pts[i].t) ?: continue
            val t2 = if (i + 1 < pts.size) (parseIsoMillis(pts[i + 1].t) ?: nowMs) else nowMs
            if (t2 > t1) ms += (t2 - t1)
        }
    }
    return (ms / 3_600_000.0).coerceAtMost(windowHours.toDouble())
}

private fun parseIsoMillis(iso: String): Long? {
    val trimmed = iso.trim()
    if (trimmed.isEmpty()) return null
    val normalized = trimmed.replace(Regex("(\\.\\d{3})\\d+"), "$1")
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSX",
        "yyyy-MM-dd'T'HH:mm:ssX",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'"
    )
    for (pattern in patterns) {
        try {
            val sdf = java.text.SimpleDateFormat(pattern, java.util.Locale.US).apply {
                timeZone = java.util.TimeZone.getTimeZone("UTC")
            }
            val date = sdf.parse(normalized)
            if (date != null) return date.time
        } catch (_: Exception) {
        }
    }
    return null
}

private fun formatMotionTimestamp(iso: String): String {
    val millis = parseIsoMillis(iso) ?: return iso
    val cal = java.util.Calendar.getInstance()
    val todayYear = cal.get(java.util.Calendar.YEAR)
    val todayDay = cal.get(java.util.Calendar.DAY_OF_YEAR)
    cal.timeInMillis = millis
    val isToday = cal.get(java.util.Calendar.YEAR) == todayYear &&
        cal.get(java.util.Calendar.DAY_OF_YEAR) == todayDay
    val pattern = if (isToday) "HH:mm" else "MMM d, HH:mm"
    return java.text.SimpleDateFormat(pattern, java.util.Locale.getDefault()).format(java.util.Date(millis))
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SmartHomeWatchingDialog(
    onLoadWatching: (onResult: (Result<WatchingData>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TvTheme.colors
    var watching by remember { mutableStateOf<WatchingData?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var refreshTick by remember { mutableStateOf(0) }
    val closeFocus = remember { FocusRequester() }

    LaunchedEffect(refreshTick) {
        isLoading = true
        errorMsg = null
        onLoadWatching { res ->
            isLoading = false
            res.onSuccess { watching = it }
                .onFailure { errorMsg = it.localizedMessage ?: "Failed to load active streams" }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { closeFocus.requestFocus() }
        while (true) {
            delay(15_000L)
            refreshTick++
        }
    }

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
                    .widthIn(min = 540.dp, max = 760.dp)
                    .fillMaxHeight(0.82f)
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
                        text = "Who's Watching What",
                        color = colors.accent,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvPillButton(
                            label = if (isLoading) "Refreshing…" else "Refresh",
                            selected = false,
                            onClick = { refreshTick++ }
                        )
                        TvPillButton(
                            label = "Close",
                            selected = false,
                            onClick = onDismiss,
                            modifier = Modifier.focusRequester(closeFocus)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                val data = watching
                when {
                    isLoading && data == null -> {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(text = "Loading active streams…", color = colors.textSecondary, fontSize = 16.sp)
                        }
                    }
                    errorMsg != null && data == null -> {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(text = errorMsg ?: "Error", color = colors.error, fontSize = 16.sp)
                        }
                    }
                    data != null -> {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            item {
                                Text(
                                    text = "LIVE TV (TVHEADEND)",
                                    color = colors.accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                )
                            }
                            if (data.tvStreams.isEmpty()) {
                                item {
                                    DetailKeyValueRow(HomeDetailRow("Live TV", "No active streams"))
                                }
                            } else {
                                items(data.tvStreams, key = { "${it.id}-${it.channel}" }) { stream ->
                                    TvStreamRow(stream)
                                }
                            }

                            item {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "MOVIES & TV (JELLYFIN)",
                                    color = colors.accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                )
                            }
                            if (data.mediaSessions.isEmpty()) {
                                item {
                                    DetailKeyValueRow(HomeDetailRow("Jellyfin", "No active playback"))
                                }
                            } else {
                                items(data.mediaSessions, key = { it.id }) { session ->
                                    MediaSessionRow(session)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvStreamRow(stream: TvStreamSession) {
    val who = stream.username.ifBlank { stream.hostname.ifBlank { "Unknown" } }
    val device = stream.client.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
    DetailKeyValueRow(
        HomeDetailRow(
            label = stream.channel,
            value = "$who$device",
            highlight = true
        )
    )
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun MediaSessionRow(session: MediaPlaybackSession) {
    val device = listOf(session.client, session.deviceName).filter { it.isNotBlank() }.joinToString(" / ")
    val pos = session.positionSec?.let { formatDurationSec(it) } ?: ""
    val status = buildString {
        append(session.userName)
        if (device.isNotBlank()) append(" ($device)")
        if (pos.isNotBlank()) append(" • $pos")
        if (session.isPaused) append(" • Paused")
    }
    DetailKeyValueRow(
        HomeDetailRow(
            label = session.itemName,
            value = status,
            highlight = !session.isPaused
        )
    )
}

private fun formatDurationSec(totalSec: Int): String {
    val mins = totalSec / 60
    val hrs = mins / 60
    val remMins = mins % 60
    return when {
        hrs > 0 -> "${hrs}h ${remMins}m"
        mins > 0 -> "${mins}m"
        else -> "${totalSec.coerceAtLeast(0)}s"
    }
}
