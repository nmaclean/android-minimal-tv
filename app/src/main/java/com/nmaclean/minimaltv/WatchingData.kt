package com.nmaclean.minimaltv

import androidx.compose.runtime.Immutable

@Immutable
data class TvStreamSession(
    val id: String,
    val channel: String,
    val username: String,
    val hostname: String,
    val client: String,
    val startedAt: String
)

@Immutable
data class MediaPlaybackSession(
    val id: String,
    val itemName: String,
    val userName: String,
    val deviceName: String,
    val client: String,
    val positionSec: Int?,
    val isPaused: Boolean
)

@Immutable
data class WatchingData(
    val tvStreams: List<TvStreamSession> = emptyList(),
    val mediaSessions: List<MediaPlaybackSession> = emptyList()
)
