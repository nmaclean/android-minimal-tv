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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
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
import com.nmaclean.minimaltv.DashboardData
import com.nmaclean.minimaltv.HomeDetailRow
import com.nmaclean.minimaltv.HomeLightItem
import com.nmaclean.minimaltv.ui.components.HaMetricCard
import com.nmaclean.minimaltv.ui.components.metricCards
import com.nmaclean.minimaltv.ui.theme.LiveClockHeader
import com.nmaclean.minimaltv.ui.theme.MidnightCyanTokens
import com.nmaclean.minimaltv.ui.theme.TvPillButton
import com.nmaclean.minimaltv.ui.theme.TvTheme
import com.nmaclean.minimaltv.ui.theme.focusCyanBorder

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
    modifier: Modifier = Modifier
) {
    val colors = TvTheme.colors
    var activeDetail by remember { mutableStateOf<SmartHomeDetailKind?>(null) }

    BackHandler(enabled = activeDetail != null) {
        activeDetail = null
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
                onDismiss = { activeDetail = null }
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
    onDismiss: () -> Unit
) {
    val colors = TvTheme.colors
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(kind) {
        runCatching { closeFocus.requestFocus() }
    }

    val rows = when (kind) {
        SmartHomeDetailKind.SOLAR -> dashboard.details.solarRows
        SmartHomeDetailKind.CLIMATE_LIGHTS -> dashboard.details.climateRows
        SmartHomeDetailKind.EV -> dashboard.details.evRows
        SmartHomeDetailKind.DOORBELL -> dashboard.details.doorbellRows
    }
    val lights = if (kind == SmartHomeDetailKind.CLIMATE_LIGHTS) dashboard.details.lights else emptyList()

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
                    if (lights.isNotEmpty()) {
                        item {
                            Text(
                                text = "LIGHTS & PLUGS (PRESS OK TO TOGGLE)",
                                color = colors.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                        items(lights, key = { it.entityId }) { light ->
                            LightControlRow(light = light, onToggle = { onToggleLight(light) })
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
private fun LightControlRow(light: HomeLightItem, onToggle: () -> Unit) {
    val colors = TvTheme.colors
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusCyanBorder(isFocused = focused, cornerRadius = 10.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) colors.surfaceElevated else colors.surface)
            .onFocusChanged { focused = it.isFocused }
            .clickable(enabled = light.available, onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 12.dp),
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
