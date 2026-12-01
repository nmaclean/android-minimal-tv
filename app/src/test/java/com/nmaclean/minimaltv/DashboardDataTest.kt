package com.nmaclean.minimaltv

import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardDataTest {
    @Test
    fun testDashboardDataProperties() {
        val data = DashboardData(
            solarPct = "82%",
            solarProgress = 82,
            solarFooter = "PV 1.4 kW • Load 420 W • Today 6.4 kWh",
            tempMain = "21.5°C",
            tempFooter = "Upstairs 20.1°C • Lights 1 On",
            evPct = "74%",
            evProgress = 74,
            evFooter = "Range 290 km • Unplugged",
            doorbellMain = "Quiet",
            doorbellProgress = 0,
            doorbellFooter = "🌤️ 15°C • Last: No recent rings",
            weatherText = "🌤️ 15°C"
        )
        assertEquals("82%", data.solarPct)
        assertEquals(82, data.solarProgress)
        assertEquals("21.5°C", data.tempMain)
        assertEquals("74%", data.evPct)
        assertEquals("Quiet", data.doorbellMain)
        assertEquals("🌤️ 15°C", data.weatherText)
    }
}
