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
        assertTrue(data.evFooter.contains("310 mi"))
        assertTrue(data.evFooter.contains("Charging"))
        assertEquals("2 Rings", data.doorbellMain)
        assertEquals("⛅ 15°C", data.weatherText)
        assertEquals(2, data.details.lights.size)
        assertEquals(80, data.details.lights[0].brightnessPct)
        assertTrue(data.details.lights[0].supportsDimming)
        assertEquals(2, data.details.climateRows.size)
        assertEquals(2, data.details.climates.size)
        assertTrue(data.details.climates[0].isControllable)
        assertEquals(310, data.details.ev?.rangeMiles)
        assertEquals(80, data.details.ev?.chargeLimitPct)
    }

    @Test
    fun parseWatching_extractsTvStreamsAndMediaSessions() {
        val watchingJson = """
            {
              "tvStreams": [
                {
                  "id": "tvh-1",
                  "channel": "BBC One HD",
                  "username": "niall",
                  "hostname": "192.168.1.50",
                  "client": "Android TV",
                  "startedAt": "2026-12-01T01:00:00Z"
                }
              ],
              "mediaSessions": [
                {
                  "id": "jf-1",
                  "itemName": "Severance S02E01",
                  "userName": "niall",
                  "deviceName": "Chromecast",
                  "client": "Jellyfin AndroidTV",
                  "positionSec": 625,
                  "isPaused": true
                }
              ]
            }
        """.trimIndent()

        val watching = HomeApiManager.parseWatching(JSONObject(watchingJson))

        assertEquals(1, watching.tvStreams.size)
        assertEquals("BBC One HD", watching.tvStreams[0].channel)
        assertEquals("niall", watching.tvStreams[0].username)
        assertEquals(1, watching.mediaSessions.size)
        assertEquals("Severance S02E01", watching.mediaSessions[0].itemName)
        assertEquals(625, watching.mediaSessions[0].positionSec)
        assertTrue(watching.mediaSessions[0].isPaused)
    }

    @Test
    fun parseHistory_classifiesSeriesAndSortsCameraEvents() {
        val historyJson = """
            {
              "hours": 24,
              "series": {
                "sensor.downstairs_temperature": [{"t": "2026-12-01T00:00:00Z", "v": 20.5}, {"t": "2026-12-01T01:00:00Z", "v": 21.0}],
                "sensor.smartsolar_charger_mppt_150_35_id_278_pv_yield_power": [{"t": "2026-12-01T00:00:00Z", "v": 0}, {"t": "2026-12-01T01:00:00Z", "v": 1200}],
                "switch.frontdoor_lamp": [{"t": "2026-12-01T00:00:00Z", "v": 1}]
              },
              "cameraEvents": {
                "event.side_camera_motion": {"count": 2, "name": "Side Camera", "lastAt": "01:00"},
                "event.frontgarden_camera_motion": {"count": 5, "name": "Front Garden", "lastAt": "01:10"}
              },
              "lightNames": {
                "switch.frontdoor_lamp": "Front Door Lamp"
              }
            }
        """.trimIndent()

        val history = HomeApiManager.parseHistory(JSONObject(historyJson))

        assertEquals(24, history.hours)
        assertEquals(1, history.tempSeries.size)
        assertEquals("Downstairs", history.tempSeries[0].label)
        assertEquals("°C", history.tempSeries[0].unit)
        assertEquals(1, history.energySeries.size)
        assertEquals("Solar PV Power", history.energySeries[0].label)
        assertEquals(1, history.lightSeries.size)
        assertEquals("Front Door Lamp", history.lightSeries[0].label)
        assertEquals(2, history.cameraEvents.size)
        assertEquals("Front Garden", history.cameraEvents[0].name)
        assertEquals(5, history.cameraEvents[0].count)
    }
}
