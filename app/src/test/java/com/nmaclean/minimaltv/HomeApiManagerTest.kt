package com.nmaclean.minimaltv

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeApiManagerTest {

    @Test
    fun parseHomeState_mapsEnergyClimateLightsEvAndMeta() {
        val sampleJson = """
            {
              "climate": [
                {"entityId": "climate.downstairs", "name": "Downstairs", "currentTempC": 21.5, "targetTempC": 20, "mode": "heat", "available": true},
                {"entityId": "climate.upstairs", "name": "Upstairs", "currentTempC": 19.0, "targetTempC": 18, "mode": "auto", "available": true}
              ],
              "lights": [
                {"entityId": "light.kitchen", "name": "Kitchen", "room": "Kitchen", "isOn": true, "brightnessPct": 80, "supportsDimming": true, "available": true},
                {"entityId": "switch.lamp", "name": "Lamp", "room": "Living Room", "isOn": false, "brightnessPct": 0, "supportsDimming": false, "available": true}
              ],
              "ev": {
                "model": "Kia EV3",
                "pluggedIn": true,
                "charging": true,
                "socPct": 74,
                "rangeKm": 310,
                "chargeLimitPct": 80,
                "preheatOn": false,
                "wallboxConnected": true,
                "available": true
              },
              "energy": {
                "solarKw": 2.4,
                "batteryPct": 85,
                "acLoadW": 450,
                "gridPowerKw": -0.3,
                "chargingW": 1500,
                "dischargingW": 0,
                "batteryKwh": "12.4 kWh",
                "chargeDischargeTime": "1h 20m",
                "solarTodayKwh": "8.2 kWh",
                "forecastToday": "10.5 kWh",
                "forecastTomorrow": "9.0 kWh"
              },
              "meta": {
                "doorbellRings": 2,
                "doorbellLastTime": "14:22",
                "weather": "partlycloudy",
                "weatherTempC": 15.0
              },
              "syncedAt": "2026-12-01T01:00:00Z"
            }
        """.trimIndent()

        val data = HomeApiManager.parseHomeState(JSONObject(sampleJson))

        assertEquals("85%", data.solarPct)
        assertEquals(85, data.solarProgress)
        assertTrue(data.solarFooter.contains("2.4 kW"))
        assertEquals("21.5°C", data.tempMain)
        assertTrue(data.tempFooter.contains("Lights 1 On"))
        assertEquals("74%", data.evPct)
        assertEquals(74, data.evProgress)
        assertTrue(data.evFooter.contains("310 km"))
        assertTrue(data.evFooter.contains("Charging"))
        assertEquals("2 Rings", data.doorbellMain)
        assertEquals("⛅ 15°C", data.weatherText)
        assertEquals(2, data.details.lights.size)
        assertEquals(80, data.details.lights[0].brightnessPct)
        assertEquals(2, data.details.climateRows.size)
    }
}
