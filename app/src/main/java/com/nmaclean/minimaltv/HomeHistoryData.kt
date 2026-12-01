package com.nmaclean.minimaltv

import androidx.compose.runtime.Immutable

enum class TrendCategory(val label: String) {
    ENERGY("Energy"),
    TEMPS("Temperatures"),
    LIGHTS("Lights"),
    CAMERAS("Cameras")
}

@Immutable
data class HistoryPoint(
    val t: String,
    val v: Double
)

@Immutable
data class HistorySeries(
    val entityId: String,
    val label: String,
    val unit: String,
    val points: List<HistoryPoint>,
    val category: TrendCategory
) {
    val latestValue: Double get() = points.lastOrNull()?.v ?: 0.0
    val minValue: Double get() = points.minOfOrNull { it.v } ?: 0.0
    val maxValue: Double get() = points.maxOfOrNull { it.v } ?: 0.0
    val avgValue: Double get() = if (points.isEmpty()) 0.0 else points.sumOf { it.v } / points.size
}

@Immutable
data class CameraMotionEvent(
    val entityId: String,
    val name: String,
    val count: Int,
    val lastAt: String
)

@Immutable
data class HomeHistoryData(
    val hours: Int = 24,
    val energySeries: List<HistorySeries> = emptyList(),
    val tempSeries: List<HistorySeries> = emptyList(),
    val lightSeries: List<HistorySeries> = emptyList(),
    val cameraEvents: List<CameraMotionEvent> = emptyList()
)
