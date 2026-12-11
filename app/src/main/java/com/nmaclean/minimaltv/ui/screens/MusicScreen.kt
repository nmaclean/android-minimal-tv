package com.nmaclean.minimaltv.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nmaclean.minimaltv.MusicMediaPlayerItem
import com.nmaclean.minimaltv.MusicModeItem
import com.nmaclean.minimaltv.MusicSpeakerItem
import com.nmaclean.minimaltv.MusicStateData
import com.nmaclean.minimaltv.R
import com.nmaclean.minimaltv.ui.theme.MidnightCyanTokens
import com.nmaclean.minimaltv.ui.theme.TvTheme
import com.nmaclean.minimaltv.ui.theme.focusCyanBorder
import kotlinx.coroutines.delay
import org.json.JSONObject
import kotlin.math.roundToInt

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun MusicScreen(
    homeApiConfigured: Boolean,
    onLoadMusicState: (onResult: (Result<MusicStateData>) -> Unit) -> Unit,
    onLoadAlbumArt: (urlOrPath: String, onResult: (Bitmap?) -> Unit) -> Unit,
    onSendCommand: (
        commandId: String,
        entityId: String,
        domain: String,
        service: String,
        data: JSONObject?,
        onResult: (Result<Unit>) -> Unit
    ) -> Unit
) {
    val colors = TvTheme.colors
    var speakers by remember { mutableStateOf<List<MusicSpeakerItem>>(emptyList()) }
    var musicModes by remember { mutableStateOf<List<MusicModeItem>>(emptyList()) }
    var mediaPlayers by remember { mutableStateOf<List<MusicMediaPlayerItem>>(emptyList()) }
    var selectedMode by remember { mutableStateOf<MusicModeItem?>(null) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val refreshFocus = remember { FocusRequester() }
    val speakerFocusRequesters = remember(speakers.size) { List(speakers.size) { FocusRequester() } }
    val modeFocusRequesters = remember(musicModes.size) { List(musicModes.size) { FocusRequester() } }
    val shuffleFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    val prevFocusRequesters = remember(mediaPlayers.size) { List(mediaPlayers.size) { FocusRequester() } }
    val nextFocusRequesters = remember(mediaPlayers.size) { List(mediaPlayers.size) { FocusRequester() } }
    val stopFocusRequesters = remember(mediaPlayers.size) { List(mediaPlayers.size) { FocusRequester() } }

    fun refreshState() {
        if (!homeApiConfigured) return
        onLoadMusicState { result ->
            result.onSuccess { data ->
                speakers = data.speakers
                musicModes = data.musicModes
                if (selectedMode == null || data.musicModes.none { it.id == selectedMode?.id }) {
                    selectedMode = data.musicModes.firstOrNull()
                }
                mediaPlayers = data.mediaPlayers
                errorMessage = null
            }.onFailure { err ->
                errorMessage = err.message ?: "Failed to load music state"
            }
        }
    }

    LaunchedEffect(homeApiConfigured) {
        if (!homeApiConfigured) return@LaunchedEffect
        while (true) {
            refreshState()
            delay(5000L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                horizontal = MidnightCyanTokens.OverscanHorizontal,
                vertical = MidnightCyanTokens.OverscanVertical
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Header: Title "Music & Speakers" + stable Refresh button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Music & Speakers",
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )

            MusicActionButton(
                label = "Refresh",
                enabled = homeApiConfigured,
                onClick = { refreshState() },
                modifier = Modifier
                    .focusRequester(refreshFocus)
                    .focusProperties {
                        down = when {
                            speakerFocusRequesters.isNotEmpty() -> speakerFocusRequesters.first()
                            modeFocusRequesters.isNotEmpty() -> modeFocusRequesters.first()
                            else -> playFocus
                        }
                    }
            )
        }

        if (!homeApiConfigured) {
            Text(
                text = "Configure Home API in Settings to control music and speakers.",
                fontSize = 16.sp,
                color = colors.textSecondary
            )
            return@Column
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage!!,
                fontSize = 14.sp,
                color = Color(0xFFF87171)
            )
        }

        // 2. Select Speakers for Playlist (Multi-select)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Select Speakers for Playlist",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                speakers.forEachIndexed { index, speaker ->
                    val req = speakerFocusRequesters[index]
                    SpeakerToggleChip(
                        speaker = speaker,
                        modifier = Modifier
                            .focusRequester(req)
                            .focusProperties {
                                up = refreshFocus
                                if (modeFocusRequesters.isNotEmpty()) {
                                    down = modeFocusRequesters[index.coerceAtMost(modeFocusRequesters.lastIndex)]
                                } else {
                                    down = playFocus
                                }
                                if (index + 1 < speakerFocusRequesters.size) right = speakerFocusRequesters[index + 1]
                                if (index > 0) left = speakerFocusRequesters[index - 1]
                            },
                        onClick = {
                            val previousSpeakers = speakers
                            speakers = speakers.map {
                                if (it.entityId == speaker.entityId) it.copy(isOn = !it.isOn) else it
                            }
                            onSendCommand(
                                "speaker-${System.currentTimeMillis()}",
                                speaker.entityId,
                                "input_boolean",
                                "toggle",
                                null
                            ) { result ->
                                result.onSuccess {
                                    refreshState()
                                }.onFailure { err ->
                                    speakers = previousSpeakers
                                    errorMessage = err.message ?: "Failed to toggle ${speaker.name}"
                                }
                            }
                        }
                    )
                }
            }
        }

        // 3. Music Modes
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Music Modes",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary
            )

            val showShuffle = selectedMode != null && selectedMode?.isLive != true

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                musicModes.forEachIndexed { index, mode ->
                    val req = modeFocusRequesters[index]
                    PlaylistCard(
                        modeId = mode.id,
                        title = mode.label,
                        imageUrl = mode.imageUrl,
                        onLoadAlbumArt = onLoadAlbumArt,
                        selected = selectedMode?.id == mode.id,
                        onClick = { selectedMode = mode },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(req)
                            .focusProperties {
                                up = if (speakerFocusRequesters.isNotEmpty()) {
                                    speakerFocusRequesters[index.coerceAtMost(speakerFocusRequesters.lastIndex)]
                                } else {
                                    refreshFocus
                                }
                                down = if (showShuffle && index == 0) shuffleFocus else playFocus
                                if (index + 1 < modeFocusRequesters.size) right = modeFocusRequesters[index + 1]
                                if (index > 0) left = modeFocusRequesters[index - 1]
                            }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showShuffle) {
                    ShuffleToggleChip(
                        checked = shuffleEnabled,
                        onClick = { shuffleEnabled = !shuffleEnabled },
                        modifier = Modifier
                            .focusRequester(shuffleFocus)
                            .focusProperties {
                                up = if (modeFocusRequesters.isNotEmpty()) modeFocusRequesters.first() else refreshFocus
                                right = playFocus
                                if (stopFocusRequesters.isNotEmpty()) down = stopFocusRequesters.first()
                            }
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                MusicActionButton(
                    label = selectedMode?.let { "▶  Play ${it.label}" } ?: "▶  Play",
                    accent = true,
                    enabled = selectedMode != null,
                    modifier = Modifier
                        .focusRequester(playFocus)
                        .focusProperties {
                            up = if (modeFocusRequesters.isNotEmpty()) modeFocusRequesters.last() else refreshFocus
                            if (showShuffle) left = shuffleFocus
                            if (stopFocusRequesters.isNotEmpty()) down = stopFocusRequesters.first()
                        },
                    onClick = {
                        val mode = selectedMode ?: return@MusicActionButton
                        if (!mode.isLive) {
                            val shuffleData = JSONObject().apply {
                                put("shuffle", shuffleEnabled)
                            }
                            mediaPlayers.forEach { mp ->
                                onSendCommand(
                                    "shuffle-${System.currentTimeMillis()}-${mp.entityId}",
                                    mp.entityId,
                                    "media_player",
                                    "shuffle_set",
                                    shuffleData
                                ) { }
                            }
                        }
                        val data = JSONObject().apply {
                            put("media_id", mode.mediaId)
                        }
                        onSendCommand(
                            "music-${System.currentTimeMillis()}",
                            "script.play_selected_speakers",
                            "script",
                            "play_selected_speakers",
                            data
                        ) { result ->
                            result.onSuccess {
                                refreshState()
                            }.onFailure { err ->
                                errorMessage = err.message ?: "Failed to start playback"
                            }
                        }
                    }
                )
            }
        }

        // 4. Now Playing
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Now Playing",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary
            )

            if (mediaPlayers.isEmpty()) {
                Text(
                    text = "No speakers available.",
                    fontSize = 15.sp,
                    color = colors.textSecondary
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    mediaPlayers.forEachIndexed { index, player ->
                        val isPlaying = player.state == "PLAYING"
                        val prevReq = prevFocusRequesters[index]
                        val nextReq = nextFocusRequesters[index]
                        val stopReq = stopFocusRequesters[index]
                        NowPlayingCard(
                            player = player,
                            onLoadAlbumArt = onLoadAlbumArt,
                            prevModifier = Modifier
                                .focusRequester(prevReq)
                                .focusProperties {
                                    up = playFocus
                                    right = nextReq
                                    if (index > 0) left = stopFocusRequesters[index - 1]
                                },
                            nextModifier = Modifier
                                .focusRequester(nextReq)
                                .focusProperties {
                                    up = playFocus
                                    left = prevReq
                                    right = stopReq
                                },
                            stopModifier = Modifier
                                .focusRequester(stopReq)
                                .focusProperties {
                                    up = playFocus
                                    if (isPlaying) left = nextReq
                                    else if (index > 0) left = stopFocusRequesters[index - 1]
                                    if (index + 1 < mediaPlayers.size) {
                                        right = if (mediaPlayers[index + 1].state == "PLAYING") {
                                            prevFocusRequesters[index + 1]
                                        } else {
                                            stopFocusRequesters[index + 1]
                                        }
                                    }
                                },
                            onPrevious = {
                                onSendCommand(
                                    "prev-${System.currentTimeMillis()}",
                                    player.entityId,
                                    "media_player",
                                    "media_previous_track",
                                    null
                                ) { result ->
                                    result.onSuccess {
                                        refreshState()
                                    }.onFailure { err ->
                                        errorMessage = err.message ?: "Failed to go to previous track"
                                    }
                                }
                            },
                            onNext = {
                                onSendCommand(
                                    "next-${System.currentTimeMillis()}",
                                    player.entityId,
                                    "media_player",
                                    "media_next_track",
                                    null
                                ) { result ->
                                    result.onSuccess {
                                        refreshState()
                                    }.onFailure { err ->
                                        errorMessage = err.message ?: "Failed to go to next track"
                                    }
                                }
                            },
                            onStop = {
                                onSendCommand(
                                    "stop-${System.currentTimeMillis()}",
                                    player.entityId,
                                    "media_player",
                                    "media_stop",
                                    null
                                ) { result ->
                                    result.onSuccess {
                                        refreshState()
                                    }.onFailure { err ->
                                        errorMessage = err.message ?: "Failed to stop ${player.name}"
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ShuffleToggleChip(
    checked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TvTheme.colors
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val bgColor = if (checked) colors.accent.copy(alpha = 0.2f) else colors.surface
    val borderColor = if (checked) colors.accent else colors.divider

    Row(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(1.5.dp, borderColor, shape)
            .focusCyanBorder(isFocused, 12.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(if (checked) colors.accent else Color.Transparent)
                .border(1.5.dp, if (checked) colors.accent else colors.textSecondary, RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Text(
                    text = "✓",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onAccent
                )
            }
        }
        Text(
            text = "Shuffle playlist",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SpeakerToggleChip(
    speaker: MusicSpeakerItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = TvTheme.colors
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val activeGreen = Color(0xFF34D399)
    val bgColor = if (speaker.isOn) activeGreen.copy(alpha = 0.18f) else colors.surface
    val borderColor = if (speaker.isOn) activeGreen.copy(alpha = 0.7f) else colors.divider

    Row(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(1.5.dp, borderColor, shape)
            .focusCyanBorder(isFocused, 14.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(enabled = speaker.available, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(if (speaker.isOn) activeGreen else colors.textMuted)
        )
        Text(
            text = speaker.name,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(if (speaker.isOn) activeGreen.copy(alpha = 0.25f) else colors.surfaceElevated)
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Text(
                text = if (speaker.isOn) "ON" else "OFF",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (speaker.isOn) activeGreen else colors.textSecondary
            )
        }
    }
}

private val MODE_PALETTE = listOf(
    Color(0xFF8B5CF6), // Violet
    Color(0xFF06B6D4), // Cyan
    Color(0xFFF59E0B), // Amber
    Color(0xFFEC4899), // Pink
    Color(0xFF10B981)  // Emerald
)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PlaylistCard(
    modeId: String,
    title: String,
    imageUrl: String?,
    onLoadAlbumArt: (urlOrPath: String, onResult: (Bitmap?) -> Unit) -> Unit,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TvTheme.colors
    var isFocused by remember { mutableStateOf(false) }
    var artwork by remember(modeId) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(modeId, imageUrl) {
        if (!imageUrl.isNullOrBlank()) {
            onLoadAlbumArt(imageUrl) { bmp ->
                if (bmp != null) artwork = bmp
            }
        }
    }
    val shape = RoundedCornerShape(14.dp)
    val accentColor = MODE_PALETTE[kotlin.math.abs(title.hashCode()) % MODE_PALETTE.size]
    val bgBrush = if (selected) {
        Brush.linearGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.34f),
                accentColor.copy(alpha = 0.14f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.12f),
                colors.surface
            )
        )
    }
    val borderColor = if (selected) accentColor else accentColor.copy(alpha = 0.35f)

    Row(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .border(if (selected) 2.dp else 1.dp, borderColor, shape)
            .focusCyanBorder(isFocused, 14.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accentColor.copy(alpha = if (selected) 0.35f else 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            if (artwork != null) {
                Image(
                    bitmap = artwork!!.asImageBitmap(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    painter = painterResource(id = R.drawable.ic_nav_music),
                    contentDescription = null,
                    tint = if (selected) Color.White else accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun NowPlayingCard(
    player: MusicMediaPlayerItem,
    onLoadAlbumArt: (urlOrPath: String, onResult: (Bitmap?) -> Unit) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    prevModifier: Modifier = Modifier,
    nextModifier: Modifier = Modifier,
    stopModifier: Modifier = Modifier
) {
    val colors = TvTheme.colors
    val shape = RoundedCornerShape(14.dp)
    var albumArt by remember(player.entityPicture) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(player.entityPicture) {
        val pic = player.entityPicture
        if (pic.isNullOrBlank()) {
            albumArt = null
        } else {
            onLoadAlbumArt(pic) { bmp -> albumArt = bmp }
        }
    }

    val trackTitle = player.mediaTitle ?: if (player.state == "PLAYING") "Playing" else "Nothing playing"
    val artistAlbum = listOfNotNull(player.mediaArtist, player.mediaAlbum)
        .filter { it.isNotBlank() }
        .joinToString(" • ")

    val isPlaying = player.state == "PLAYING"
    val activeGreen = Color(0xFF34D399)
    val cardBorder = if (isPlaying) activeGreen.copy(alpha = 0.55f) else colors.divider

    Row(
        modifier = modifier
            .clip(shape)
            .background(colors.surface)
            .border(if (isPlaying) 1.5.dp else 1.dp, cardBorder, shape)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Album art or placeholder
        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceElevated)
                .border(1.dp, colors.divider, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (albumArt != null) {
                Image(
                    bitmap = albumArt!!.asImageBitmap(),
                    contentDescription = trackTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    painter = painterResource(id = R.drawable.ic_nav_music),
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        // Metadata + Stop button
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = player.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (player.state == "PLAYING") Color(0xFF34D399).copy(alpha = 0.2f)
                            else colors.surfaceElevated
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (player.state == "PLAYING") "● PLAYING" else player.state,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (player.state == "PLAYING") Color(0xFF34D399) else colors.textSecondary
                    )
                }
            }

            Text(
                text = trackTitle,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (artistAlbum.isNotEmpty()) {
                Text(
                    text = artistAlbum,
                    fontSize = 13.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val volText = player.volumeLevel?.let { "Vol ${(it * 100).roundToInt()}%" } ?: ""
                Text(
                    text = volText,
                    fontSize = 12.sp,
                    color = colors.textMuted
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isPlaying) {
                        MusicActionButton(
                            label = "⏮",
                            onClick = onPrevious,
                            modifier = prevModifier
                        )
                        MusicActionButton(
                            label = "⏭",
                            onClick = onNext,
                            modifier = nextModifier
                        )
                    }
                    MusicActionButton(
                        label = "Stop",
                        danger = true,
                        onClick = onStop,
                        modifier = stopModifier
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun MusicActionButton(
    label: String,
    accent: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = TvTheme.colors
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    val dangerRed = Color(0xFFF87171)
    val bgColor = when {
        accent -> colors.accent
        danger -> dangerRed.copy(alpha = 0.16f)
        else -> colors.surface
    }
    val textColor = when {
        accent -> colors.onAccent
        danger -> dangerRed
        else -> colors.textPrimary
    }
    val borderColor = when {
        accent && isFocused -> Color.White
        danger && isFocused -> dangerRed
        isFocused -> colors.accent
        danger -> dangerRed.copy(alpha = 0.45f)
        else -> colors.divider
    }
    val borderWidth = if (isFocused) 2.5.dp else 1.dp

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(borderWidth, borderColor, shape)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor
        )
    }
}
