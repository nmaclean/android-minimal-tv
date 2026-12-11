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
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val refreshFocus = remember { FocusRequester() }
    val speakerFocusRequesters = remember(speakers.size) { List(speakers.size) { FocusRequester() } }
    val modeFocusRequesters = remember(musicModes.size) { List(musicModes.size) { FocusRequester() } }
    val playFocus = remember { FocusRequester() }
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

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                musicModes.forEachIndexed { index, mode ->
                    val req = modeFocusRequesters[index]
                    PlaylistCard(
                        title = mode.label,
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
                                down = playFocus
                                if (index + 1 < modeFocusRequesters.size) right = modeFocusRequesters[index + 1]
                                if (index > 0) left = modeFocusRequesters[index - 1]
                            }
                    )
                }
            }

            MusicActionButton(
                label = "Play",
                accent = true,
                enabled = selectedMode != null,
                modifier = Modifier
                    .focusRequester(playFocus)
                    .focusProperties {
                        up = if (modeFocusRequesters.isNotEmpty()) modeFocusRequesters.first() else refreshFocus
                        if (stopFocusRequesters.isNotEmpty()) down = stopFocusRequesters.first()
                    },
                onClick = {
                    val mode = selectedMode ?: return@MusicActionButton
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
                        val stopReq = stopFocusRequesters[index]
                        NowPlayingCard(
                            player = player,
                            onLoadAlbumArt = onLoadAlbumArt,
                            stopModifier = Modifier
                                .focusRequester(stopReq)
                                .focusProperties {
                                    up = playFocus
                                    if (index + 1 < stopFocusRequesters.size) right = stopFocusRequesters[index + 1]
                                    if (index > 0) left = stopFocusRequesters[index - 1]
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
private fun SpeakerToggleChip(
    speaker: MusicSpeakerItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = TvTheme.colors
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val bgColor = if (speaker.isOn) colors.accent.copy(alpha = 0.2f) else colors.surface
    val borderColor = if (speaker.isOn) colors.accent else colors.divider

    Row(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .focusCyanBorder(isFocused, 12.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(enabled = speaker.available, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = speaker.name,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary
        )
        Text(
            text = if (speaker.isOn) "ON" else "OFF",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (speaker.isOn) colors.accent else colors.textSecondary
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PlaylistCard(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TvTheme.colors
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val bgColor = if (selected) colors.accent.copy(alpha = 0.18f) else colors.surface
    val borderColor = if (selected) colors.accent else colors.divider

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(1.5.dp, borderColor, shape)
            .focusCyanBorder(isFocused, 14.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun NowPlayingCard(
    player: MusicMediaPlayerItem,
    onLoadAlbumArt: (urlOrPath: String, onResult: (Bitmap?) -> Unit) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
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

    Row(
        modifier = modifier
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.divider, shape)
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
                Text(
                    text = player.state,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (player.state == "PLAYING") colors.accent else colors.textSecondary
                )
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

                MusicActionButton(
                    label = "Stop",
                    onClick = onStop,
                    modifier = stopModifier
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun MusicActionButton(
    label: String,
    accent: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = TvTheme.colors
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    val bgColor = if (accent) colors.accent else colors.surface
    val textColor = if (accent) colors.onAccent else colors.textPrimary
    val borderColor = when {
        accent && isFocused -> Color.White
        isFocused -> colors.accent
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
