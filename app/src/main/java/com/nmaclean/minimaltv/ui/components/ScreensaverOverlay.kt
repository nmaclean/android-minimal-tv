package com.nmaclean.minimaltv.ui.components

import android.net.Uri
import android.widget.VideoView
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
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
    customVideoUrl: String = "",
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
            val isPlayingCustomVideo = theme == ScreensaverTheme.CUSTOM_VIDEO && customVideoUrl.isNotBlank()
            if (isPlayingCustomVideo) {
                AndroidView(
                    factory = { context ->
                        VideoView(context).apply {
                            setVideoURI(Uri.parse(customVideoUrl))
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                start()
                            }
                            setOnErrorListener { _, _, _ -> true }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                if (theme != ScreensaverTheme.MINIMAL_CLOCK && theme != ScreensaverTheme.CUSTOM_VIDEO) {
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
            ScreensaverTheme.CUSTOM_VIDEO -> Unit
        }
    }
}

private fun DrawScope.drawFireplaceScene(progress: Float, particles: List<AmbientParticle>) {
    val t = progress * 2f * PI.toFloat()
    val flicker = 0.88f + 0.12f * sin(t * 7f) * cos(t * 3f)

    // Dark room background
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF0A0504), Color(0xFF1A0B06), Color(0xFF240F07))
        )
    )

    // Fireplace opening dimensions
    val fireLeft = size.width * 0.22f
    val fireRight = size.width * 0.78f
    val fireTop = size.height * 0.30f
    val fireBottom = size.height * 0.88f
    val fireWidth = fireRight - fireLeft
    val fireHeight = fireBottom - fireTop

    // Subtle brick wall around the fireplace
    val brickH = size.height * 0.055f
    val brickW = size.width * 0.075f
    val brickRows = (size.height / brickH).toInt() + 1
    val brickCols = (size.width / brickW).toInt() + 2
    for (row in 0 until brickRows) {
        val y = row * brickH
        val offset = if (row % 2 == 0) 0f else brickW * 0.5f
        for (col in -1 until brickCols) {
            val x = col * brickW + offset
            if (x + brickW > fireLeft && x < fireRight && y + brickH > fireTop && y < fireBottom) {
                continue
            }
            val distFromFire = kotlin.math.hypot(
                (x + brickW * 0.5f) - size.width * 0.5f,
                (y + brickH * 0.5f) - size.height * 0.65f
            )
            val warmth = (1f - (distFromFire / (size.width * 0.65f))).coerceIn(0f, 1f)
            val brickColor = Color(
                red = (0.10f + 0.16f * warmth * flicker).coerceIn(0f, 1f),
                green = (0.04f + 0.05f * warmth * flicker).coerceIn(0f, 1f),
                blue = 0.03f
            )
            drawRoundRect(
                color = brickColor,
                topLeft = Offset(x + 2f, y + 2f),
                size = Size(brickW - 4f, brickH - 4f),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }

    // Wooden mantlepiece
    drawRoundRect(
        color = Color(0xFF1B0E08),
        topLeft = Offset(fireLeft - size.width * 0.05f, fireTop - size.height * 0.06f),
        size = Size(fireWidth + size.width * 0.10f, size.height * 0.05f),
        cornerRadius = CornerRadius(6f, 6f)
    )

    // Firebox interior (deep soot black)
    drawRoundRect(
        color = Color(0xFF070302),
        topLeft = Offset(fireLeft, fireTop),
        size = Size(fireWidth, fireHeight),
        cornerRadius = CornerRadius(18f, 18f)
    )

    // Warm radial glow inside firebox
    val glowCenter = Offset(size.width * 0.5f, fireBottom - fireHeight * 0.22f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFF6D00).copy(alpha = 0.55f * flicker),
                Color(0xFFD50000).copy(alpha = 0.28f * flicker),
                Color.Transparent
            ),
            center = glowCenter,
            radius = fireWidth * 0.58f
        ),
        center = glowCenter,
        radius = fireWidth * 0.58f
    )

    // Glowing ember bed at the bottom
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFAB00).copy(alpha = 0.9f * flicker),
                Color(0xFFFF3D00).copy(alpha = 0.65f * flicker),
                Color.Transparent
            ),
            center = Offset(size.width * 0.5f, fireBottom - 16f),
            radius = fireWidth * 0.40f
        ),
        topLeft = Offset(fireLeft + fireWidth * 0.12f, fireBottom - 44f),
        size = Size(fireWidth * 0.76f, 52f)
    )

    // Multi-layered Bezier flames
    val flameCount = 7
    for (i in 0 until flameCount) {
        val frac = (i + 0.5f) / flameCount
        val baseX = fireLeft + fireWidth * (0.20f + 0.60f * frac)
        val baseY = fireBottom - 26f
        val sway = sin(t * (3f + (i % 3)) + i * 1.4f) * (fireWidth * 0.035f)
        val heightFactor = 0.52f + 0.22f * sin(t * 4f + i * 1.9f) +
            (1f - kotlin.math.abs(frac - 0.5f) * 2f) * 0.22f
        val flameH = fireHeight * heightFactor.coerceIn(0.35f, 0.85f)
        val flameW = fireWidth * (0.11f + (i % 2) * 0.03f)

        // Outer red-orange flame
        val outerPath = Path().apply {
            moveTo(baseX - flameW, baseY)
            cubicTo(
                baseX - flameW * 1.1f, baseY - flameH * 0.4f,
                baseX - flameW * 0.3f + sway * 0.6f, baseY - flameH * 0.75f,
                baseX + sway, baseY - flameH
            )
            cubicTo(
                baseX + flameW * 0.35f + sway * 0.6f, baseY - flameH * 0.72f,
                baseX + flameW * 1.05f, baseY - flameH * 0.38f,
                baseX + flameW, baseY
            )
            close()
        }
        drawPath(
            path = outerPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFFF3D00).copy(alpha = 0.15f),
                    Color(0xFFFF6D00).copy(alpha = 0.75f),
                    Color(0xFFD50000).copy(alpha = 0.90f)
                ),
                startY = baseY - flameH,
                endY = baseY
            )
        )

        // Inner bright yellow-amber core
        val innerH = flameH * 0.62f
        val innerW = flameW * 0.52f
        val innerPath = Path().apply {
            moveTo(baseX - innerW, baseY)
            cubicTo(
                baseX - innerW * 0.8f, baseY - innerH * 0.45f,
                baseX + sway * 0.5f, baseY - innerH * 0.8f,
                baseX + sway * 0.7f, baseY - innerH
            )
            cubicTo(
                baseX + innerW * 0.5f + sway * 0.5f, baseY - innerH * 0.75f,
                baseX + innerW * 0.8f, baseY - innerH * 0.4f,
                baseX + innerW, baseY
            )
            close()
        }
        drawPath(
            path = innerPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFFFF59D).copy(alpha = 0.85f),
                    Color(0xFFFFD600).copy(alpha = 0.92f),
                    Color(0xFFFFAB00).copy(alpha = 0.95f)
                ),
                startY = baseY - innerH,
                endY = baseY
            )
        )
    }

    // Charred wooden logs
    val logY = fireBottom - 36f
    drawRoundRect(
        color = Color(0xFF23120B),
        topLeft = Offset(fireLeft + fireWidth * 0.15f, logY),
        size = Size(fireWidth * 0.42f, 26f),
        cornerRadius = CornerRadius(12f, 12f)
    )
    drawRoundRect(
        color = Color(0xFF1C0E08),
        topLeft = Offset(fireLeft + fireWidth * 0.45f, logY - 6f),
        size = Size(fireWidth * 0.40f, 28f),
        cornerRadius = CornerRadius(12f, 12f)
    )
    drawRoundRect(
        color = Color(0xFF2C170E),
        topLeft = Offset(fireLeft + fireWidth * 0.28f, logY - 18f),
        size = Size(fireWidth * 0.44f, 22f),
        cornerRadius = CornerRadius(10f, 10f)
    )

    // Rising glowing sparks
    val emberColors = listOf(Color(0xFFFFD180), Color(0xFFFFAB00), Color(0xFFFF6D00), Color(0xFFFF3D00))
    particles.forEach { p ->
        val life = (p.yFraction + progress * p.speed * 1.4f) % 1f
        val y = fireBottom - life * fireHeight * 0.95f
        val sway = sin(t * 3f + p.phase) * 24f
        val x = fireLeft + fireWidth * (0.20f + 0.60f * p.xFraction) + sway
        val alpha = (1f - life).coerceIn(0f, 0.9f)
        drawCircle(
            color = emberColors[p.colorIndex].copy(alpha = alpha),
            radius = (p.radius * 0.45f) * (1f - life * 0.5f),
            center = Offset(x, y)
        )
    }

    // Hearth floor
    drawRect(
        color = Color(0xFF140906),
        topLeft = Offset(0f, fireBottom),
        size = Size(size.width, size.height - fireBottom)
    )
}

private fun DrawScope.drawSummersDayScene(progress: Float, particles: List<AmbientParticle>) {
    val t = progress * 2f * PI.toFloat()

    // Warm summer sky gradient
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF0E3B66),
                Color(0xFF1F6BA1),
                Color(0xFF5CA4C9),
                Color(0xFFF3D59B)
            )
        )
    )

    // Radiant sun with soft pulsing halo
    val sunCenter = Offset(size.width * 0.78f, size.height * 0.22f)
    val sunPulse = 0.95f + 0.05f * sin(t * 2f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFF8E1).copy(alpha = 0.95f),
                Color(0xFFFFE082).copy(alpha = 0.55f),
                Color(0xFFFFB300).copy(alpha = 0.18f),
                Color.Transparent
            ),
            center = sunCenter,
            radius = size.width * 0.30f * sunPulse
        ),
        center = sunCenter,
        radius = size.width * 0.30f * sunPulse
    )
    drawCircle(
        color = Color(0xFFFFF9C4),
        radius = size.height * 0.065f,
        center = sunCenter
    )

    // Drifting soft clouds
    val cloudPositions = listOf(
        Triple(0.18f, 0.18f, 1.0f),
        Triple(0.52f, 0.26f, 0.85f),
        Triple(0.82f, 0.34f, 0.70f)
    )
    cloudPositions.forEachIndexed { idx, (startX, yFrac, scale) ->
        val cx = ((startX + progress * (0.12f + idx * 0.04f)) % 1.25f - 0.12f) * size.width
        val cy = size.height * yFrac
        val r = size.height * 0.045f * scale
        val cloudColor = Color.White.copy(alpha = 0.45f)
        drawCircle(color = cloudColor, radius = r * 1.1f, center = Offset(cx, cy))
        drawCircle(color = cloudColor, radius = r * 0.9f, center = Offset(cx - r * 1.0f, cy + r * 0.2f))
        drawCircle(color = cloudColor, radius = r * 0.85f, center = Offset(cx + r * 1.05f, cy + r * 0.22f))
        drawCircle(color = cloudColor, radius = r * 0.7f, center = Offset(cx + r * 0.45f, cy - r * 0.35f))
    }

    // Rolling green hills
    val backHill = Path().apply {
        moveTo(0f, size.height * 0.72f)
        cubicTo(
            size.width * 0.30f, size.height * 0.62f,
            size.width * 0.65f, size.height * 0.78f,
            size.width, size.height * 0.68f
        )
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(
        path = backHill,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF2E6F40), Color(0xFF1B4332)),
            startY = size.height * 0.62f,
            endY = size.height
        )
    )

    val frontHill = Path().apply {
        moveTo(0f, size.height * 0.80f)
        cubicTo(
            size.width * 0.35f, size.height * 0.88f,
            size.width * 0.70f, size.height * 0.72f,
            size.width, size.height * 0.82f
        )
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(
        path = frontHill,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF40916C), Color(0xFF1B4332)),
            startY = size.height * 0.72f,
            endY = size.height
        )
    )

    // Warm floating pollen / fireflies
    val pollenColors = listOf(Color(0xFFFFF59D), Color(0xFFFFE082), Color(0xFFC5E1A5), Color(0xFFFFF9C4))
    particles.forEach { p ->
        val x = ((p.xFraction + progress * 0.12f * p.speed) % 1f) * size.width
        val y = (0.38f + p.yFraction * 0.55f) * size.height +
            sin(t * 2f + p.phase) * 20f
        val pulse = 0.30f + 0.50f * (0.5f + 0.5f * sin(t * 3f + p.phase))
        drawCircle(
            color = pollenColors[p.colorIndex].copy(alpha = pulse),
            radius = p.radius * 0.55f,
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
