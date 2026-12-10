package com.nmaclean.minimaltv.ui.screens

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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.nmaclean.minimaltv.MusicMediaPlayerItem
import com.nmaclean.minimaltv.MusicSpeakerItem
import com.nmaclean.minimaltv.MusicStateData
import com.nmaclean.minimaltv.ui.theme.MidnightCyanTokens
import com.nmaclean.minimaltv.ui.theme.TvTheme
import com.nmaclean.minimaltv.ui.theme.focusCyanBorder
import kotlinx.coroutines.delay
import org.json.JSONObject

private data class MusicPlaylist(
    val title: String,
    val mediaId: String
)

private val MUSIC_PLAYLISTS = listOf(
    MusicPlaylist(
        title = "Christmas Playlist",
        mediaId = "library://playlist/15"
    ),
    MusicPlaylist(
        title = "Easy-Going Pop",
        mediaId = "ytmusic--f8fbSDbB://playlist/RDCLAK5uy_njvsGKIUycy_a4h7zTS8upbKhHcMVzHFM"
    )
)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun MusicScreen(
    homeApiConfigured: Boolean,
    onLoadMusicState: (onResult: (Result<MusicStateData>) -> Unit) -> Unit,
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
    var mediaPlayers by remember { mutableStateOf<List<MusicMediaPlayerItem>>(emptyList()) }
    var selectedPlaylist by remember { mutableStateOf(MUSIC_PLAYLISTS.first()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun refreshState() {
        if (!homeApiConfigured) return
        isLoading = true
        onLoadMusicState { result ->
            isLoading = false
            result.onSuccess { data ->
                speakers = data.speakers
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
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // 1. Header: Title "Music & Speakers" + Refresh button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Music & Speakers",
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )

            MusicActionButton(
                label = if (isLoading) "Refreshing..." else "Refresh",
                enabled = homeApiConfigured && !isLoading,
                onClick = { refreshState() }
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
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Select Speakers for Playlist",
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                speakers.forEach { speaker ->
                    SpeakerToggleChip(
                        speaker = speaker,
                        onClick = {
                            val previousSpeakers = speakers
                            // Optimistically flip UI state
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
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Music Modes",
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                MUSIC_PLAYLISTS.forEach { playlist ->
                    PlaylistCard(
                        title = playlist.title,
                        selected = selectedPlaylist.mediaId == playlist.mediaId,
                        onClick = { selectedPlaylist = playlist },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            MusicActionButton(
                label = "Play",
                accent = true,
                onClick = {
                    val data = JSONObject().apply {
                        put("media_id", selectedPlaylist.mediaId)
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
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Now Playing",
                fontSize = 18.sp,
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
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    mediaPlayers.forEach { player ->
                        NowPlayingCard(
                            player = player,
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
    onClick: () -> Unit
) {
    val colors = TvTheme.colors
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val bgColor = if (speaker.isOn) colors.accent.copy(alpha = 0.2f) else colors.surface
    val borderColor = if (speaker.isOn) colors.accent else colors.divider

    Row(
        modifier = Modifier
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .focusCyanBorder(isFocused, 12.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(enabled = speaker.available, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = speaker.name,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary
        )
        Text(
            text = if (speaker.isOn) "ON" else "OFF",
            fontSize = 13.sp,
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
            .padding(horizontal = 20.dp, vertical = 22.dp)
    ) {
        Text(
            text = title,
            fontSize = 18.sp,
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
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TvTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val mediaLine = listOfNotNull(player.mediaTitle, player.mediaArtist)
        .filter { it.isNotBlank() }
        .joinToString(" — ")

    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.divider, shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = player.name,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Text(
                text = player.state,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (player.state == "PLAYING") colors.accent else colors.textSecondary
            )
        }

        if (mediaLine.isNotEmpty()) {
            Text(
                text = mediaLine,
                fontSize = 14.sp,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        MusicActionButton(
            label = "Stop",
            onClick = onStop
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun MusicActionButton(
    label: String,
    accent: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = TvTheme.colors
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    val bgColor = if (accent) colors.accent else colors.surface
    val textColor = if (accent) colors.onAccent else colors.textPrimary

    Box(
        modifier = Modifier
            .clip(shape)
            .background(bgColor)
            .border(1.dp, colors.divider, shape)
            .focusCyanBorder(isFocused, 10.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor
        )
    }
}
