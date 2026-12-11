package com.nmaclean.minimaltv.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.nmaclean.minimaltv.ScreensaverTheme
import com.nmaclean.minimaltv.ui.theme.TvTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class AmbientParticle(
    val xFraction: Float,
    val yFraction: Float,
    val radius: Float,
    val speed: Float,
    val phase: Float,
    val colorIndex: Int
)

/**
 * Full-screen ambient screensaver overlay with seasonal/holiday scenes and a drifting clock
 * to prevent TV/OLED burn-in.
 */
@Composable
fun ScreensaverOverlay(
    visible: Boolean,
    theme: ScreensaverTheme = ScreensaverTheme.MINIMAL_CLOCK,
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
            if (theme != ScreensaverTheme.MINIMAL_CLOCK) {
                ScreensaverSceneCanvas(theme = theme)
            }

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
                    color = colors.accent.copy(alpha = 0.80f),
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

@Composable
private fun ScreensaverSceneCanvas(theme: ScreensaverTheme) {
    val particles = remember(theme) {
        val rng = Random(theme.ordinal * 997 + 42)
        List(48) {
            AmbientParticle(
                xFraction = rng.nextFloat(),
                yFraction = rng.nextFloat(),
                radius = 3f + rng.nextFloat() * 8f,
                speed = 0.4f + rng.nextFloat() * 0.9f,
                phase = rng.nextFloat() * 2f * PI.toFloat(),
                colorIndex = rng.nextInt(4)
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "screensaver_scene")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scene_progress"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        when (theme) {
            ScreensaverTheme.MINIMAL_CLOCK -> Unit
            ScreensaverTheme.FIREPLACE -> drawFireplaceScene(progress, particles)
            ScreensaverTheme.SUMMERS_DAY -> drawSummersDayScene(progress, particles)
            ScreensaverTheme.SPRING_BLOSSOM -> drawFallingScene(
                progress = progress,
                particles = particles,
                bgTop = Color(0xFF14111E),
                bgBottom = Color(0xFF281A2E),
                palette = listOf(Color(0xFFFFB7C5), Color(0xFFFFD1DC), Color(0xFFFF9EB5), Color(0xFFFCE4EC))
            )
            ScreensaverTheme.AUTUMN_LEAVES -> drawFallingScene(
                progress = progress,
                particles = particles,
                bgTop = Color(0xFF1A100B),
                bgBottom = Color(0xFF331A0D),
                palette = listOf(Color(0xFFE65100), Color(0xFFFF8F00), Color(0xFFD84315), Color(0xFFFFB300))
            )
            ScreensaverTheme.WINTER_SNOW -> drawFallingScene(
                progress = progress,
                particles = particles,
                bgTop = Color(0xFF07111F),
                bgBottom = Color(0xFF0F223A),
                palette = listOf(Color(0xFFFFFFFF), Color(0xFFE3F2FD), Color(0xFFBBDEFB), Color(0xFF90CAF9))
            )
            ScreensaverTheme.CHRISTMAS -> drawChristmasScene(progress, particles)
            ScreensaverTheme.HALLOWEEN -> drawHalloweenScene(progress, particles)
        }
    }
}

private fun DrawScope.drawFireplaceScene(progress: Float, particles: List<AmbientParticle>) {
    val flicker = 0.85f + 0.15f * sin(progress * 2f * PI.toFloat() * 6f)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF0E0503), Color(0xFF2B0D04), Color(0xFF4A1805))
        )
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFF6D00).copy(alpha = 0.45f * flicker),
                Color(0xFFD50000).copy(alpha = 0.22f * flicker),
                Color.Transparent
            ),
            center = Offset(size.width * 0.5f, size.height * 0.88f),
            radius = size.width * 0.45f
        ),
        center = Offset(size.width * 0.5f, size.height * 0.88f),
        radius = size.width * 0.45f
    )
    val emberColors = listOf(Color(0xFFFFAB00), Color(0xFFFF6D00), Color(0xFFFF3D00), Color(0xFFFFD180))
    particles.forEach { p ->
        val y = (1f - ((p.yFraction + progress * p.speed) % 1f)) * size.height
        val sway = sin(progress * 2f * PI.toFloat() * 2f + p.phase) * 28f
        val x = (p.xFraction * 0.6f + 0.2f) * size.width + sway
        val alpha = (y / size.height).coerceIn(0.15f, 0.9f)
        drawCircle(
            color = emberColors[p.colorIndex].copy(alpha = alpha),
            radius = p.radius * 0.65f,
            center = Offset(x, y)
        )
    }
}

private fun DrawScope.drawSummersDayScene(progress: Float, particles: List<AmbientParticle>) {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF0D2B45), Color(0xFF1A4B6E), Color(0xFF2E6F7E))
        )
    )
    val sunCenter = Offset(size.width * 0.80f, size.height * 0.22f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFE082).copy(alpha = 0.55f),
                Color(0xFFFFB300).copy(alpha = 0.20f),
                Color.Transparent
            ),
            center = sunCenter,
            radius = size.width * 0.35f
        ),
        center = sunCenter,
        radius = size.width * 0.35f
    )
    val fireflyColors = listOf(Color(0xFFFFF59D), Color(0xFFFFE082), Color(0xFFC5E1A5), Color(0xFFFFF9C4))
    particles.forEach { p ->
        val x = ((p.xFraction + progress * 0.15f * p.speed) % 1f) * size.width
        val y = (0.35f + p.yFraction * 0.60f) * size.height +
            sin(progress * 2f * PI.toFloat() * 2f + p.phase) * 24f
        val pulse = 0.35f + 0.55f * (0.5f + 0.5f * sin(progress * 2f * PI.toFloat() * 3f + p.phase))
        drawCircle(
            color = fireflyColors[p.colorIndex].copy(alpha = pulse),
            radius = p.radius * 0.7f,
            center = Offset(x, y)
        )
    }
}

private fun DrawScope.drawFallingScene(
    progress: Float,
    particles: List<AmbientParticle>,
    bgTop: Color,
    bgBottom: Color,
    palette: List<Color>
) {
    drawRect(brush = Brush.verticalGradient(colors = listOf(bgTop, bgBottom)))
    particles.forEach { p ->
        val y = ((p.yFraction + progress * p.speed) % 1f) * size.height
        val sway = sin(progress * 2f * PI.toFloat() * 2f + p.phase) * 32f
        val x = p.xFraction * size.width + sway
        drawCircle(
            color = palette[p.colorIndex].copy(alpha = 0.72f),
            radius = p.radius,
            center = Offset(x, y)
        )
    }
}

private fun DrawScope.drawChristmasScene(progress: Float, particles: List<AmbientParticle>) {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF07161B), Color(0xFF0B2524), Color(0xFF123028))
        )
    )
    val lightColors = listOf(Color(0xFFFF1744), Color(0xFF00E676), Color(0xFFFFD600), Color(0xFF40C4FF))
    particles.forEachIndexed { index, p ->
        if (index % 3 == 0) {
            val twinkle = 0.3f + 0.7f * (0.5f + 0.5f * sin(progress * 2f * PI.toFloat() * 4f + p.phase))
            drawCircle(
                color = lightColors[p.colorIndex].copy(alpha = twinkle),
                radius = p.radius * 1.1f,
                center = Offset(p.xFraction * size.width, p.yFraction * size.height)
            )
        } else {
            val y = ((p.yFraction + progress * p.speed) % 1f) * size.height
            val x = p.xFraction * size.width + cos(progress * 2f * PI.toFloat() + p.phase) * 20f
            drawCircle(
                color = Color.White.copy(alpha = 0.75f),
                radius = p.radius * 0.7f,
                center = Offset(x, y)
            )
        }
    }
}

private fun DrawScope.drawHalloweenScene(progress: Float, particles: List<AmbientParticle>) {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF0D0814), Color(0xFF1E102C), Color(0xFF2D160C))
        )
    )
    val moonCenter = Offset(size.width * 0.18f, size.height * 0.22f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFF8E1).copy(alpha = 0.65f),
                Color(0xFFFFB74D).copy(alpha = 0.18f),
                Color.Transparent
            ),
            center = moonCenter,
            radius = size.width * 0.22f
        ),
        center = moonCenter,
        radius = size.width * 0.22f
    )
    val spookyColors = listOf(Color(0xFFFF6D00), Color(0xFFAA00FF), Color(0xFFFFAB00), Color(0xFF7C4DFF))
    particles.forEach { p ->
        val x = ((p.xFraction + progress * 0.25f * p.speed) % 1f) * size.width
        val y = p.yFraction * size.height + sin(progress * 2f * PI.toFloat() * 2f + p.phase) * 26f
        val pulse = 0.35f + 0.55f * (0.5f + 0.5f * cos(progress * 2f * PI.toFloat() * 3f + p.phase))
        drawCircle(
            color = spookyColors[p.colorIndex].copy(alpha = pulse),
            radius = p.radius * 0.85f,
            center = Offset(x, y)
        )
    }
}
