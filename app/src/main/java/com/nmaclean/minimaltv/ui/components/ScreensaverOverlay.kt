package com.nmaclean.minimaltv.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.tv.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nmaclean.minimaltv.ui.theme.TvTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

/**
 * Full-screen ambient screensaver overlay with a drifting clock to prevent TV/OLED burn-in.
 */
@Composable
fun ScreensaverOverlay(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(durationMillis = 800)),
        exit = fadeOut(animationSpec = tween(durationMillis = 300))
    ) {
        val colors = TvTheme.colors
        var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
        var targetOffset by remember { mutableStateOf(IntOffset.Zero) }

        LaunchedEffect(visible) {
            if (!visible) return@LaunchedEffect
            var tick = 0
            while (true) {
                nowMs = System.currentTimeMillis()
                if (tick % 30 == 0) {
                    targetOffset = IntOffset(
                        x = Random.nextInt(-180, 181),
                        y = Random.nextInt(-100, 101)
                    )
                }
                tick++
                delay(1000L)
            }
        }

        val animatedOffset by animateIntOffsetAsState(
            targetValue = targetOffset,
            animationSpec = tween(durationMillis = 1500),
            label = "screensaver_drift"
        )

        val timeText = remember(nowMs / 1000L) {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(nowMs))
        }
        val dateText = remember(nowMs / 60_000L) {
            SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date(nowMs))
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { animatedOffset }
            ) {
                Text(
                    text = timeText,
                    color = colors.textPrimary.copy(alpha = 0.92f),
                    fontSize = 84.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-2).sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = dateText,
                    color = colors.accent.copy(alpha = 0.75f),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Normal
                )
            }

            Text(
                text = "Press any button to wake",
                color = colors.textSecondary.copy(alpha = 0.45f),
                fontSize = 14.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp)
            )
        }
    }
}
