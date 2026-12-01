package com.nmaclean.minimaltv

import androidx.compose.runtime.Immutable

enum class TrendCategory(val label: String) {
    SAVINGS("Savings"),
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

@Immutable
data class EnergySavingsData(
    val year: Int,
    val activeOffPeakRateGbp: Double = 0.0,
    val benchmarkRateGbp: Double = 0.0,
    val consumptionKwh: Double = 0.0,
    val fromGridKwh: Double = 0.0,
    val toGridKwh: Double = 0.0,
    val solarKwh: Double = 0.0,
    val evChargingKwh: Double = 0.0,
    val actualGridCostGbp: Double = 0.0,
    val baselineStandardCostGbp: Double = 0.0,
    val electricitySavingGbp: Double = 0.0,
    val arbitrageSavingGbp: Double = 0.0,
    val solarSavingGbp: Double = 0.0,
    val evOdometerMi: Double = 0.0,
    val evEfficiencyMiPerKwh: Double = 0.0,
    val evCostPerMilePence: Double = 0.0,
    val evPetrolSavingGbp: Double = 0.0,
    val combinedTotalSavingGbp: Double = 0.0
)
