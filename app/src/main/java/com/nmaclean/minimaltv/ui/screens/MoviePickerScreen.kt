package com.nmaclean.minimaltv.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import com.nmaclean.minimaltv.HomeApiManager
import com.nmaclean.minimaltv.MoviePicker
import com.nmaclean.minimaltv.MoviePickerFilter
import com.nmaclean.minimaltv.MoviePickerItem
import com.nmaclean.minimaltv.ui.theme.TvTheme

@Composable
fun MoviePickerScreen(
    homeApiManager: HomeApiManager,
    seasonTheme: String = MoviePicker.DEFAULT_SEASON_THEME,
    seasonTitle: String = MoviePicker.DEFAULT_SEASON_TITLE,
    modifier: Modifier = Modifier
) {
    val colors = TvTheme.colors
    val context = LocalContext.current

    var movies by remember { mutableStateOf<List<MoviePickerItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var selectedFilter by remember { mutableStateOf(MoviePickerFilter.ALL) }
    var pickedMovie by remember { mutableStateOf<MoviePickerItem?>(null) }
    var posterBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isSpinning by remember { mutableStateOf(false) }
    var spinTrigger by remember { mutableStateOf(0) }
    val cardScale = remember { Animatable(1f) }
    val diceRotation = remember { Animatable(0f) }

    val firstChipFocusRequester = remember { FocusRequester() }
    val spinAgainFocusRequester = remember { FocusRequester() }

    LaunchedEffect(seasonTheme) {
        isLoading = true
        errorMessage = null
        homeApiManager.fetchMoviePickerMovies(theme = seasonTheme, includeSuggestions = true) { result ->
            isLoading = false
            result.fold(
                onSuccess = { loaded ->
                    movies = loaded
                    pickedMovie = MoviePicker.pickRandomMovie(loaded, selectedFilter)
                },
                onFailure = { err ->
                    errorMessage = err.message ?: "Failed to load movies"
                }
            )
        }
    }

    LaunchedEffect(spinTrigger) {
        if (spinTrigger == 0) return@LaunchedEffect
        isSpinning = true
        diceRotation.snapTo(0f)
        diceRotation.animateTo(
            targetValue = 360f,
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
        )
        val matching = MoviePicker.filterMovies(movies, selectedFilter)
        if (matching.size > 1) {
            repeat(4) {
                pickedMovie = matching.random()
                delay(75)
            }
        }
        pickedMovie = MoviePicker.pickRandomMovie(
            movies = movies,
            filter = selectedFilter,
            currentMovieId = pickedMovie?.id
        )
        isSpinning = false
        cardScale.snapTo(0.95f)
        cardScale.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
        )
    }

    LaunchedEffect(pickedMovie?.id) {
        if (pickedMovie != null && !isSpinning) {
            runCatching { spinAgainFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(pickedMovie?.id, pickedMovie?.posterUrl, isSpinning) {
        posterBitmap = null
        if (isSpinning) return@LaunchedEffect
        val movie = pickedMovie ?: return@LaunchedEffect
        val url = movie.posterUrl
        if (!url.isNullOrBlank()) {
            val requestedId = movie.id
            homeApiManager.fetchAlbumArt(url) { bmp ->
                if (pickedMovie?.id == requestedId) {
                    posterBitmap = bmp
                }
            }
        }
    }

    val matchingCount = remember(movies, selectedFilter) {
        MoviePicker.filterMovies(movies, selectedFilter).size
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = seasonTitle,
                    color = colors.textPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isLoading) "Loading catalog..." else "$matchingCount matching movies",
                    color = colors.textSecondary,
                    fontSize = 13.sp
                )
            }

            if (pickedMovie == null && !isLoading) {
                TvActionButton(
                    label = "Pick a Movie",
                    isPrimary = true,
                    focusRequester = spinAgainFocusRequester,
                    onClick = { spinTrigger++ }
                )
            }
        }

        // Filter chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(MoviePickerFilter.entries) { filter ->
                FilterChip(
                    label = filter.label,
                    selected = filter == selectedFilter,
                    focusRequester = if (filter == MoviePickerFilter.ALL) firstChipFocusRequester else null,
                    onClick = {
                        selectedFilter = filter
                        pickedMovie = MoviePicker.pickRandomMovie(
                            movies = movies,
                            filter = filter,
                            currentMovieId = null
                        )
                    }
                )
            }
        }

        // Main content area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            when {
                isLoading -> {
                    Text(
                        text = "Fetching movies from Jellyfin...",
                        color = colors.textSecondary,
                        fontSize = 16.sp
                    )
                }
                errorMessage != null -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = errorMessage ?: "Unable to load movies",
                            color = Color(0xFFFF6B6B),
                            fontSize = 15.sp
                        )
                        TvActionButton(
                            label = "Retry",
                            isPrimary = true,
                            onClick = {
                                isLoading = true
                                errorMessage = null
                                homeApiManager.fetchMoviePickerMovies(theme = seasonTheme, includeSuggestions = true) { result ->
                                    isLoading = false
                                    result.fold(
                                        onSuccess = { loaded ->
                                            movies = loaded
                                            pickedMovie = MoviePicker.pickRandomMovie(loaded, selectedFilter)
                                        },
                                        onFailure = { err ->
                                            errorMessage = err.message ?: "Failed to load movies"
                                        }
                                    )
                                }
                            }
                        )
                    }
                }
                pickedMovie == null -> {
                    Text(
                        text = "No movies match \"${selectedFilter.label}\". Try another filter!",
                        color = colors.textSecondary,
                        fontSize = 16.sp
                    )
                }
                else -> {
                    PickedMovieCard(
                        movie = pickedMovie!!,
                        posterBitmap = posterBitmap,
                        isSpinning = isSpinning,
                        cardScale = cardScale.value,
                        diceRotation = diceRotation.value,
                        spinAgainFocusRequester = spinAgainFocusRequester,
                        onPlay = { launchInJellyfin(context, pickedMovie!!) },
                        onSpinAgain = { if (!isSpinning) spinTrigger++ }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChip(
    label: String,
    selected: Boolean,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    val colors = TvTheme.colors
    var focused by remember { mutableStateOf(false) }
    val bgColor = when {
        selected -> colors.accent.copy(alpha = 0.22f)
        focused -> colors.surfaceElevated
        else -> colors.surface
    }
    val borderColor = when {
        focused -> colors.accent
        selected -> colors.accent.copy(alpha = 0.6f)
        else -> colors.surfaceElevated
    }

    Box(
        modifier = Modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .border(width = if (focused) 2.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(20.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (selected || focused) colors.textPrimary else colors.textSecondary,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun PickedMovieCard(
    movie: MoviePickerItem,
    posterBitmap: Bitmap?,
    isSpinning: Boolean,
    cardScale: Float,
    diceRotation: Float,
    spinAgainFocusRequester: FocusRequester,
    onPlay: () -> Unit,
    onSpinAgain: () -> Unit
) {
    val colors = TvTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.92f)
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.surfaceElevated, RoundedCornerShape(16.dp))
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Poster
        Box(
            modifier = Modifier
                .width(190.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            if (posterBitmap != null) {
                Image(
                    bitmap = posterBitmap.asImageBitmap(),
                    contentDescription = movie.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    colors.surfaceElevated,
                                    colors.accent.copy(alpha = 0.18f)
                                )
                            )
                        )
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "🎬",
                            fontSize = 38.sp
                        )
                        Text(
                            text = movie.title,
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        movie.year?.let {
                            Text(
                                text = it.toString(),
                                color = colors.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // Details + Actions
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = movie.title,
                    color = colors.textPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    movie.year?.let {
                        MetaBadge(text = it.toString())
                    }
                    movie.runtimeMinutes?.let {
                        MetaBadge(text = "$it min")
                    }
                    MetaBadge(
                        text = if (movie.isInJellyfin) "In Jellyfin" else "Suggestion",
                        highlight = movie.isInJellyfin
                    )
                    if (movie.isInJellyfin) {
                        MetaBadge(text = if (movie.watched) "Watched" else "Unwatched")
                    }
                }

                if (movie.genres.isNotEmpty()) {
                    Text(
                        text = movie.genres.take(4).joinToString(" • "),
                        color = colors.accent,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = movie.overview.ifBlank { "No overview available." },
                    color = colors.textSecondary,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (movie.isInJellyfin) {
                    TvActionButton(
                        label = "Play in Jellyfin",
                        isPrimary = true,
                        onClick = onPlay
                    )
                }
                TvActionButton(
                    label = if (isSpinning) "Picking..." else "Try Again",
                    isPrimary = !movie.isInJellyfin,
                    focusRequester = spinAgainFocusRequester,
                    showDiceIcon = true,
                    iconRotation = diceRotation,
                    onClick = onSpinAgain
                )
            }
        }
    }
}

@Composable
private fun MetaBadge(
    text: String,
    highlight: Boolean = false
) {
    val colors = TvTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (highlight) colors.accent.copy(alpha = 0.18f)
                else colors.surfaceElevated
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = if (highlight) colors.accent else colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun TvActionButton(
    label: String,
    isPrimary: Boolean,
    focusRequester: FocusRequester? = null,
    showDiceIcon: Boolean = false,
    iconRotation: Float = 0f,
    onClick: () -> Unit
) {
    val colors = TvTheme.colors
    var focused by remember { mutableStateOf(false) }

    val bgColor = when {
        focused -> colors.accent
        isPrimary -> colors.surfaceElevated
        else -> colors.surface
    }
    val textColor = if (focused) colors.onAccent else colors.textPrimary
    val borderColor = when {
        focused -> colors.textPrimary
        isPrimary -> colors.accent.copy(alpha = 0.55f)
        else -> colors.surfaceElevated
    }

    Box(
        modifier = Modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .graphicsLayer {
                val scale = if (focused) 1.05f else 1f
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(10.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 11.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showDiceIcon) {
                DiceIcon(
                    tint = textColor,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = iconRotation }
                )
            }
            Text(
                text = label,
                color = textColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun DiceIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = tint.copy(alpha = 0.22f),
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
        )
        drawRoundRect(
            color = tint,
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.1f)
        )
        val r = w * 0.09f
        val pips = listOf(
            Offset(w * 0.30f, h * 0.30f),
            Offset(w * 0.70f, h * 0.30f),
            Offset(w * 0.50f, h * 0.50f),
            Offset(w * 0.30f, h * 0.70f),
            Offset(w * 0.70f, h * 0.70f)
        )
        pips.forEach { center ->
            drawCircle(color = tint, radius = r, center = center)
        }
    }
}

private fun launchInJellyfin(context: Context, movie: MoviePickerItem) {
    val pm = context.packageManager
    val jellyfinPackage = "org.jellyfin.androidtv"
    val itemId = movie.jellyfinId ?: movie.id

    val launchIntent = pm.getLeanbackLaunchIntentForPackage(jellyfinPackage)
        ?: pm.getLaunchIntentForPackage(jellyfinPackage)
    if (launchIntent != null) {
        launchIntent.putExtra("ItemId", itemId)
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        context.startActivity(launchIntent)
        return
    }

    val deepLinkIntent = Intent(Intent.ACTION_VIEW, Uri.parse("jellyfin://details?id=$itemId")).apply {
        setPackage(jellyfinPackage)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (deepLinkIntent.resolveActivity(pm) != null) {
        context.startActivity(deepLinkIntent)
    } else {
        Toast.makeText(context, "Jellyfin app is not installed", Toast.LENGTH_SHORT).show()
    }
}
