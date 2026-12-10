package com.nmaclean.minimaltv.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nmaclean.minimaltv.R
import com.nmaclean.minimaltv.ui.theme.MidnightCyanTokens
import com.nmaclean.minimaltv.ui.theme.TvTheme
import com.nmaclean.minimaltv.ui.theme.focusCyanBorder

enum class TvNavDestination(val label: String, @DrawableRes val iconRes: Int) {
    SEARCH("Search", R.drawable.ic_nav_search),
    APPS("Apps", R.drawable.ic_nav_apps),
    INPUTS("Inputs", R.drawable.ic_nav_input),
    SMART_HOME("Smart Home", R.drawable.ic_nav_home),
    CAMERAS("Cameras", R.drawable.ic_nav_camera),
    MUSIC("Music", R.drawable.ic_nav_music),
    CHRISTMAS("Movie Picker", R.drawable.ic_nav_christmas),
    SETTINGS("Settings", R.drawable.ic_nav_settings)
}

/**
 * Collapsible left rail: 64dp icon-only while browsing, expanding to 140dp with labels
 * and a glowing cyan pill indicator while it holds D-pad focus.
 */
@Composable
fun TvNavigationRail(
    selectedDestination: TvNavDestination,
    onSelectDestination: (TvNavDestination) -> Unit,
    showInputs: Boolean = true,
    showSmartHome: Boolean = true,
    showCameras: Boolean = true,
    showMusic: Boolean = true,
    showMoviePicker: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = TvTheme.colors
    var railHasFocus by remember { mutableStateOf(false) }
    val lastTopFocusRequester = remember { FocusRequester() }
    val settingsFocusRequester = remember { FocusRequester() }
    val topDestinations = remember(showInputs, showSmartHome, showCameras, showMusic, showMoviePicker) {
        buildList {
            add(TvNavDestination.SEARCH)
            add(TvNavDestination.APPS)
            if (showInputs) add(TvNavDestination.INPUTS)
            if (showSmartHome) add(TvNavDestination.SMART_HOME)
            if (showCameras) add(TvNavDestination.CAMERAS)
            if (showMusic) add(TvNavDestination.MUSIC)
            if (showMoviePicker) add(TvNavDestination.CHRISTMAS)
        }
    }
    val width by animateDpAsState(
        targetValue = if (railHasFocus) MidnightCyanTokens.RailExpandedWidth else MidnightCyanTokens.RailCollapsedWidth,
        animationSpec = tween(durationMillis = 100),
        label = "railWidth"
    )

    Column(
        modifier = modifier
            .width(width)
            .fillMaxHeight()
            .background(colors.railBg)
            .onFocusChanged { railHasFocus = it.hasFocus }
            .padding(vertical = MidnightCyanTokens.OverscanVertical, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            topDestinations.forEachIndexed { index, destination ->
                val isLastTop = index == topDestinations.lastIndex
                RailNavItem(
                    destination = destination,
                    selected = selectedDestination == destination,
                    expanded = railHasFocus,
                    onClick = { onSelectDestination(destination) },
                    modifier = if (isLastTop) {
                        Modifier
                            .focusRequester(lastTopFocusRequester)
                            .focusProperties { down = settingsFocusRequester }
                    } else {
                        Modifier
                    }
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            RailNavItem(
                destination = TvNavDestination.SETTINGS,
                selected = selectedDestination == TvNavDestination.SETTINGS,
                expanded = railHasFocus,
                onClick = { onSelectDestination(TvNavDestination.SETTINGS) },
                modifier = Modifier
                    .focusRequester(settingsFocusRequester)
                    .focusProperties { up = lastTopFocusRequester }
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun RailNavItem(
    destination: TvNavDestination,
    selected: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TvTheme.colors
    var itemFocused by remember { mutableStateOf(false) }
    val pillColor = when {
        selected -> colors.railSelectedPill
        itemFocused -> colors.surfaceElevated
        else -> Color.Transparent
    }
    val contentColor = if (selected || itemFocused) {
        colors.accent
    } else {
        colors.textSecondary
    }
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .focusCyanBorder(isFocused = itemFocused, cornerRadius = 12.dp)
            .clip(shape)
            .background(pillColor)
            .onFocusChanged { itemFocused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center
    ) {
        Icon(
            painter = painterResource(destination.iconRes),
            contentDescription = destination.label,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
        if (expanded) {
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = destination.label,
                color = if (selected || itemFocused) colors.textPrimary else colors.textSecondary,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
