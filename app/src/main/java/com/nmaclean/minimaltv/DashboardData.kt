package com.nmaclean.minimaltv

import androidx.compose.runtime.Immutable

@Immutable
data class HomeDetailRow(
    val label: String,
    val value: String,
    val highlight: Boolean = false
)

@Immutable
data class HomeLightItem(
    val entityId: String,
    val name: String,
    val room: String,
    val isOn: Boolean,
    val brightnessPct: Int? = null,
    val available: Boolean = true
)

@Immutable
data class SmartHomeDetails(
    val solarRows: List<HomeDetailRow> = emptyList(),
    val climateRows: List<HomeDetailRow> = emptyList(),
    val lights: List<HomeLightItem> = emptyList(),
    val evRows: List<HomeDetailRow> = emptyList(),
    val doorbellRows: List<HomeDetailRow> = emptyList(),
    val lightsOnCount: Int = 0
)

@Immutable
data class DashboardData(
    val solarPct: String,
    val solarProgress: Int,
    val solarFooter: String,
    val tempMain: String,
    val tempFooter: String,
    val evPct: String,
    val evProgress: Int,
    val evFooter: String,
    val doorbellMain: String,
    val doorbellProgress: Int,
    val doorbellFooter: String,
    val weatherText: String,
    val details: SmartHomeDetails = SmartHomeDetails()
)
