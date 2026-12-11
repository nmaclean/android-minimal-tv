package com.nmaclean.minimaltv

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.Locale
import kotlin.math.roundToInt

data class CameraItem(
    val id: String,
    val name: String,
    val snapshotUrl: String,
    val latestSnapshotAt: String = ""
)

data class MusicSpeakerItem(
    val entityId: String,
    val name: String,
    val isOn: Boolean,
    val available: Boolean
)

data class MusicMediaPlayerItem(
    val entityId: String,
    val name: String,
    val state: String,
    val mediaTitle: String? = null,
    val mediaArtist: String? = null,
    val mediaAlbum: String? = null,
    val entityPicture: String? = null,
    val volumeLevel: Double? = null
)

data class MusicModeItem(
    val id: String,
    val label: String,
    val mediaId: String,
    val imageUrl: String? = null,
    val isLive: Boolean = false
)

data class MusicStateData(
    val speakers: List<MusicSpeakerItem>,
    val musicModes: List<MusicModeItem>,
    val mediaPlayers: List<MusicMediaPlayerItem>
)

class HomeApiManager(
    private val preferences: HomeApiPreferences,
    private val onStatesUpdated: (DashboardData) -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())

    fun getBaseUrl(): String = preferences.getUrl().trimEnd('/')

    fun getToken(): String = preferences.getToken()
    @Volatile
    private var isFetching = false
    private var hasLoadedOnce = false

    private val pollRunnable = object : Runnable {
        override fun run() {
            fetchState()
            handler.postDelayed(this, 30_000L)
        }
    }

    fun startPolling() {
        handler.removeCallbacks(pollRunnable)
        handler.post(pollRunnable)
    }

    fun stopPolling() {
        handler.removeCallbacks(pollRunnable)
    }

    fun toggleLight(light: HomeLightItem) {
        val domain = light.entityId.substringBefore('.', "light")
        val service = if (light.isOn) "turn_off" else "turn_on"
        sendCommand(light.entityId, domain, service)
    }

    fun setLightBrightness(light: HomeLightItem, pct: Int) {
        val clamped = pct.coerceIn(1, 100)
        val haBrightness = ((clamped / 100.0) * 255.0).roundToInt().coerceIn(1, 255)
        sendCommand(
            entityId = light.entityId,
            domain = "light",
            service = "turn_on",
            data = JSONObject().put("brightness", haBrightness)
        )
    }

    fun setClimateTemperature(entityId: String, targetTempC: Double) {
        val clamped = targetTempC.coerceIn(10.0, 28.0)
        sendCommand(
            entityId = entityId,
            domain = "climate",
            service = "set_temperature",
            data = JSONObject().put("temperature", clamped)
        )
    }

    fun setEvCharging(turnOn: Boolean) {
        sendCommand(
            entityId = "switch.ev3_ev_charging",
            domain = "switch",
            service = if (turnOn) "turn_on" else "turn_off"
        )
    }

    fun setEvChargeLimit(pct: Int) {
        val clamped = pct.coerceIn(50, 100)
        sendCommand(
            entityId = "number.ev3_ac_charging_limit",
            domain = "number",
            service = "set_value",
            data = JSONObject().put("value", clamped)
        )
    }

    fun setEvPreheat(turnOn: Boolean) {
        sendCommand(
            entityId = "switch.ev3_climate",
            domain = "switch",
            service = if (turnOn) "turn_on" else "turn_off"
        )
    }

    fun fetchMoviePickerMovies(
        theme: String = MoviePicker.DEFAULT_SEASON_THEME,
        includeSuggestions: Boolean = true,
        onResult: (Result<List<MoviePickerItem>>) -> Unit
    ) {
        if (!preferences.isConfigured()) {
            handler.post { onResult(Result.failure(IllegalStateException("Home API is not configured"))) }
            return
        }
        val baseUrl = preferences.getUrl()
        val token = preferences.getToken()

        Thread {
            var conn: HttpURLConnection? = null
            val result = try {
                val encodedTheme = java.net.URLEncoder.encode(theme, "UTF-8")
                val url = URL("$baseUrl/api/movie-picker?theme=$encodedTheme&includeSuggestions=$includeSuggestions")
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Accept", "application/json")
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                val code = conn.responseCode
                if (code == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    Result.success(parseMoviePickerMovies(JSONObject(body)))
                } else {
                    Result.failure(IllegalStateException("HTTP $code"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                conn?.disconnect()
            }
            handler.post { onResult(result) }
        }.start()
    }

    fun fetchWatching(onResult: (Result<WatchingData>) -> Unit) {
        if (!preferences.isConfigured()) {
            handler.post { onResult(Result.failure(IllegalStateException("Home API is not configured"))) }
            return
        }
        val baseUrl = preferences.getUrl()
        val token = preferences.getToken()

        Thread {
            var conn: HttpURLConnection? = null
            val result = try {
                val url = URL("$baseUrl/api/watching")
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Accept", "application/json")
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                val code = conn.responseCode
                if (code == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    Result.success(parseWatching(JSONObject(body)))
                } else {
                    Result.failure(IllegalStateException("HTTP $code"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                conn?.disconnect()
            }
            handler.post { onResult(result) }
        }.start()
    }

    fun fetchCameras(onResult: (Result<List<CameraItem>>) -> Unit) {
        if (!preferences.isConfigured()) {
            handler.post { onResult(Result.failure(IllegalStateException("Home API is not configured"))) }
            return
        }
        val baseUrl = preferences.getUrl().trimEnd('/')
        val token = preferences.getToken()

        Thread {
            var conn: HttpURLConnection? = null
            val result = try {
                val url = URL("$baseUrl/api/cameras")
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Accept", "application/json")
                    connectTimeout = 10000
                    readTimeout = 12000
                }
                val code = conn.responseCode
                if (code == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val root = JSONObject(body)
                    val arr = root.optJSONArray("cameras") ?: org.json.JSONArray()
                    val list = buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val id = obj.optString("id", "").ifBlank { continue }
                            val name = obj.optString("name", id)
                            val snap = obj.optString("snapshotUrl", "/api/cameras/$id/snapshot")
                            val at = obj.optString("latestSnapshotAt", "")
                            add(CameraItem(id = id, name = name, snapshotUrl = snap, latestSnapshotAt = at))
                        }
                    }
                    Result.success(list)
                } else {
                    Result.failure(IllegalStateException("HTTP $code"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                conn?.disconnect()
            }
            handler.post { onResult(result) }
        }.start()
    }

    fun fetchCameraSnapshot(snapshotPath: String, onResult: (android.graphics.Bitmap?) -> Unit) {
        if (!preferences.isConfigured()) {
            handler.post { onResult(null) }
            return
        }
        val baseUrl = preferences.getUrl().trimEnd('/')
        val token = preferences.getToken()
        val fullUrl = if (snapshotPath.startsWith("http")) snapshotPath else "$baseUrl$snapshotPath"

        Thread {
            var conn: HttpURLConnection? = null
            val bitmap = try {
                conn = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Authorization", "Bearer $token")
                    connectTimeout = 6000
                    readTimeout = 8000
                }
                if (conn.responseCode == 200) {
                    conn.inputStream.use { android.graphics.BitmapFactory.decodeStream(it) }
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            } finally {
                conn?.disconnect()
            }
            handler.post { onResult(bitmap) }
        }.start()
    }

    fun fetchHistory(hours: Int = 24, onResult: (Result<HomeHistoryData>) -> Unit) {
        if (!preferences.isConfigured()) {
            handler.post { onResult(Result.failure(IllegalStateException("Home API is not configured"))) }
            return
        }
        val baseUrl = preferences.getUrl()
        val token = preferences.getToken()

        Thread {
            var conn: HttpURLConnection? = null
            val result = try {
                val url = URL("$baseUrl/api/home/history?hours=$hours")
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Accept", "application/json")
                    connectTimeout = 10000
                    readTimeout = 12000
                }
                val code = conn.responseCode
                if (code == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    Result.success(parseHistory(JSONObject(body)))
                } else {
                    Result.failure(IllegalStateException("HTTP $code"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                conn?.disconnect()
            }
            handler.post { onResult(result) }
        }.start()
    }

    fun fetchEnergySavings(
        year: Int = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR),
        onResult: (Result<EnergySavingsData>) -> Unit
    ) {
        if (!preferences.isConfigured()) {
            handler.post { onResult(Result.failure(IllegalStateException("Home API is not configured"))) }
            return
        }
        val baseUrl = preferences.getUrl()
        val token = preferences.getToken()

        Thread {
            var conn: HttpURLConnection? = null
            val result = try {
                val url = URL("$baseUrl/api/energy/savings?year=$year")
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Accept", "application/json")
                    connectTimeout = 10000
                    readTimeout = 12000
                }
                val code = conn.responseCode
                if (code == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    Result.success(parseEnergySavings(JSONObject(body)))
                } else {
                    Result.failure(IllegalStateException("HTTP $code"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                conn?.disconnect()
            }
            handler.post { onResult(result) }
        }.start()
    }

    fun sendCommand(
        entityId: String,
        domain: String,
        service: String,
        data: JSONObject? = null
    ) {
        if (!preferences.isConfigured()) return
        val baseUrl = preferences.getUrl()
        val token = preferences.getToken()

        Thread {
            var conn: HttpURLConnection? = null
            try {
                val url = URL("$baseUrl/api/home/command")
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Content-Type", "application/json")
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                val payload = JSONObject().apply {
                    put("entityId", entityId)
                    put("domain", domain)
                    put("service", service)
                    if (data != null) put("data", data)
                }.toString()
                conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                conn.responseCode
            } catch (_: Exception) {
                // ignore; next poll refreshes state
            } finally {
                conn?.disconnect()
            }
            fetchState()
        }.start()
    }

    fun fetchMusicState(onResult: (Result<MusicStateData>) -> Unit) {
        if (!preferences.isConfigured()) {
            handler.post { onResult(Result.failure(IllegalStateException("Home API not configured"))) }
            return
        }
        val baseUrl = preferences.getUrl().trimEnd('/')
        val token = preferences.getToken()

        Thread {
            var conn: HttpURLConnection? = null
            val result: Result<MusicStateData> = try {
                val url = URL("$baseUrl/api/home/state")
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Accept", "application/json")
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                val code = conn.responseCode
                if (code in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    Result.success(parseMusicState(JSONObject(body)))
                } else {
                    Result.failure(RuntimeException("HTTP $code"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                conn?.disconnect()
            }
            handler.post { onResult(result) }
        }.start()
    }

    fun fetchAlbumArt(urlOrPath: String, onResult: (android.graphics.Bitmap?) -> Unit) {
        if (urlOrPath.isBlank()) {
            handler.post { onResult(null) }
            return
        }
        val baseUrl = preferences.getUrl().trimEnd('/')
        val token = preferences.getToken()
        val fullUrl = if (urlOrPath.startsWith("http://") || urlOrPath.startsWith("https://")) {
            urlOrPath
        } else {
            "$baseUrl${if (urlOrPath.startsWith("/")) "" else "/"}$urlOrPath"
        }

        Thread {
            var conn: HttpURLConnection? = null
            val bitmap: android.graphics.Bitmap? = try {
                conn = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    if (!urlOrPath.startsWith("http")) {
                        setRequestProperty("Authorization", "Bearer $token")
                    }
                    connectTimeout = 5000
                    readTimeout = 5000
                }
                if (conn.responseCode in 200..299) {
                    conn.inputStream.use { android.graphics.BitmapFactory.decodeStream(it) }
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            } finally {
                conn?.disconnect()
            }
            handler.post { onResult(bitmap) }
        }.start()
    }

    fun sendMusicCommand(
        commandId: String,
        entityId: String,
        domain: String,
        service: String,
        data: JSONObject? = null,
        onResult: (Result<Unit>) -> Unit
    ) {
        if (!preferences.isConfigured()) {
            handler.post { onResult(Result.failure(IllegalStateException("Home API not configured"))) }
            return
        }
        val baseUrl = preferences.getUrl().trimEnd('/')
        val token = preferences.getToken()

        Thread {
            var conn: HttpURLConnection? = null
            val result: Result<Unit> = try {
                val url = URL("$baseUrl/api/home/command")
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Content-Type", "application/json")
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                val payload = JSONObject().apply {
                    put("commandId", commandId)
                    put("entityId", entityId)
                    put("domain", domain)
                    put("service", service)
                    if (data != null) put("data", data)
                }.toString()
                conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                if (code in 200..299) {
                    Result.success(Unit)
                } else {
                    Result.failure(RuntimeException("HTTP $code"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                conn?.disconnect()
            }
            handler.post { onResult(result) }
        }.start()
    }

    private fun fetchState() {
        if (!preferences.isConfigured()) {
            handler.post {
                onStatesUpdated(unconfiguredData("Configure Home API in Settings"))
            }
            return
        }

        val baseUrl = preferences.getUrl()
        val token = preferences.getToken()

        if (isFetching) return
        isFetching = true

        Thread {
            try {
                val maxAttempts = 3
                var attempt = 0
                var parsed: DashboardData? = null
                var errorReason = ""

                while (attempt < maxAttempts && parsed == null) {
                    attempt++
                    var conn: HttpURLConnection? = null
                    try {
                        val url = URL("$baseUrl/api/home/state")
                        conn = (url.openConnection() as HttpURLConnection).apply {
                            requestMethod = "GET"
                            setRequestProperty("Authorization", "Bearer $token")
                            setRequestProperty("Accept", "application/json")
                            connectTimeout = 8000
                            readTimeout = 8000
                        }

                        val responseCode = conn.responseCode
                        if (responseCode == 200) {
                            val response = conn.inputStream.bufferedReader().use { it.readText() }
                            parsed = parseHomeState(JSONObject(response))
                            hasLoadedOnce = true
                            break
                        } else {
                            errorReason = "HTTP $responseCode"
                            if (responseCode == 401 || responseCode == 403) {
                                break
                            }
                        }
                    } catch (_: UnknownHostException) {
                        errorReason = "No Internet / DNS"
                    } catch (_: SocketTimeoutException) {
                        errorReason = "Timeout"
                    } catch (_: ConnectException) {
                        errorReason = "Unreachable"
                    } catch (e: Exception) {
                        errorReason = e.localizedMessage ?: "Error"
                    } finally {
                        conn?.disconnect()
                    }

                    if (parsed == null && attempt < maxAttempts) {
                        if (!hasLoadedOnce && attempt == 1) {
                            handler.post { onStatesUpdated(connectingData()) }
                        }
                        try {
                            Thread.sleep(1500L)
                        } catch (_: InterruptedException) {
                            break
                        }
                    }
                }

                val finalData = parsed ?: unconfiguredData(
                    if (!hasLoadedOnce) "Connecting..." else errorReason.ifEmpty { "Offline" }
                )
                handler.post { onStatesUpdated(finalData) }
            } finally {
                isFetching = false
            }
        }.start()
    }

    data class ConnectionTestResult(
        val success: Boolean,
        val message: String
    )

    companion object {
        fun testConnection(rawUrl: String, rawToken: String): ConnectionTestResult {
            val baseUrl = HomeApiPreferences.normalizeUrl(rawUrl)
            val token = rawToken.trim()
            if (baseUrl.isEmpty()) {
                return ConnectionTestResult(false, "Enter a Home API URL")
            }
            if (token.isEmpty()) {
                return ConnectionTestResult(false, "Enter a Bearer Token")
            }

            var conn: HttpURLConnection? = null
            val startMs = System.currentTimeMillis()
            return try {
                val url = URL("$baseUrl/api/home/state")
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Accept", "application/json")
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                val code = conn.responseCode
                val elapsedMs = System.currentTimeMillis() - startMs
                when (code) {
                    in 200..299 -> ConnectionTestResult(true, "Connected (HTTP $code • ${elapsedMs} ms)")
                    401, 403 -> ConnectionTestResult(false, "Auth failed (HTTP $code • ${elapsedMs} ms)")
                    else -> ConnectionTestResult(false, "Unexpected HTTP $code (${elapsedMs} ms)")
                }
            } catch (_: UnknownHostException) {
                ConnectionTestResult(false, "DNS / Host not found")
            } catch (_: SocketTimeoutException) {
                ConnectionTestResult(false, "Connection timed out")
            } catch (_: ConnectException) {
                ConnectionTestResult(false, "Host unreachable")
            } catch (e: Exception) {
                ConnectionTestResult(false, e.localizedMessage ?: "Connection error")
            } finally {
                conn?.disconnect()
            }
        }

        internal fun parseHomeState(root: JSONObject): DashboardData {
            // 1. Energy / Solar / Battery
            val energy = root.optJSONObject("energy") ?: JSONObject()
            val batteryPct = energy.optInt("batteryPct", 0).coerceIn(0, 100)
            val solarKw = energy.optDouble("solarKw", 0.0)
            val acLoadW = energy.optInt("acLoadW", 0)
            val gridPowerKw = energy.optDouble("gridPowerKw", 0.0)
            val chargingW = energy.optInt("chargingW", 0)
            val dischargingW = energy.optInt("dischargingW", 0)
            val batteryKwh = energy.optString("batteryKwh", "—").ifBlank { "—" }
            val chargeDischargeTime = energy.optString("chargeDischargeTime", "").ifBlank { "—" }
            val solarTodayKwh = energy.optString("solarTodayKwh", "—").ifBlank { "—" }
            val forecastToday = energy.optString("forecastToday", "").ifBlank { "—" }
            val forecastTomorrow = energy.optString("forecastTomorrow", "").ifBlank { "—" }

            val solarKwText = formatNumber(solarKw, 1) + " kW"
            val solarPct = if (energy.has("batteryPct")) "$batteryPct%" else "—"
            val solarFooter = "PV $solarKwText • Load ${acLoadW} W • Today $solarTodayKwh"

            val solarRows = buildList {
                add(HomeDetailRow("Battery Charge", solarPct, highlight = true))
                add(HomeDetailRow("Live Solar PV", solarKwText, highlight = solarKw > 0.0))
                add(HomeDetailRow("AC House Load", "$acLoadW W"))
                add(HomeDetailRow("Grid Power", "${formatNumber(gridPowerKw, 2)} kW"))
                if (chargingW > 0) add(HomeDetailRow("Battery Charging", "$chargingW W", highlight = true))
                if (dischargingW > 0) add(HomeDetailRow("Battery Discharging", "$dischargingW W"))
                add(HomeDetailRow("Battery Energy", batteryKwh))
                if (chargeDischargeTime != "—") add(HomeDetailRow("Est. Time", chargeDischargeTime))
                add(HomeDetailRow("Solar Today", solarTodayKwh))
                if (forecastToday != "—") add(HomeDetailRow("Solar Forecast Today", forecastToday))
                if (forecastTomorrow != "—") add(HomeDetailRow("Solar Forecast Tomorrow", forecastTomorrow))
            }

            // 2. Climate & Lights
            val climateArr = root.optJSONArray("climate")
            val climateZones = buildList {
                if (climateArr != null) {
                    for (i in 0 until climateArr.length()) {
                        climateArr.optJSONObject(i)?.let { add(it) }
                    }
                }
            }
            val primaryZone = climateZones.firstOrNull { it.optBoolean("available", true) } ?: climateZones.firstOrNull()
            val tempMain = if (primaryZone != null && primaryZone.has("currentTempC")) {
                "${formatNumber(primaryZone.optDouble("currentTempC"), 1)}°C"
            } else {
                "—"
            }

            val lightsArr = root.optJSONArray("lights")
            val lights = buildList {
                if (lightsArr != null) {
                    for (i in 0 until lightsArr.length()) {
                        val obj = lightsArr.optJSONObject(i) ?: continue
                        val entityId = obj.optString("entityId", "")
                        if (entityId.isEmpty()) continue
                        val isOn = obj.optBoolean("isOn", false)
                        val supportsDimming = obj.optBoolean("supportsDimming", false)
                        val brightness = if (isOn && supportsDimming) {
                            obj.optInt("brightnessPct", -1).takeIf { it in 1..100 }
                        } else null
                        add(
                            HomeLightItem(
                                entityId = entityId,
                                name = obj.optString("name", entityId),
                                room = obj.optString("room", ""),
                                isOn = isOn,
                                brightnessPct = brightness,
                                supportsDimming = supportsDimming,
                                available = obj.optBoolean("available", true)
                            )
                        )
                    }
                }
            }
            val lightsOnCount = lights.count { it.isOn }
            val otherZonesSummary = climateZones.drop(1).take(2).joinToString(" • ") { zone ->
                val name = zone.optString("name", "")
                val t = if (zone.has("currentTempC")) "${formatNumber(zone.optDouble("currentTempC"), 1)}°C" else "—"
                "$name $t"
            }
            val tempFooter = listOfNotNull(
                otherZonesSummary.takeIf { it.isNotBlank() },
                "Lights $lightsOnCount On"
            ).joinToString(" • ")

            val climateRows = buildList {
                climateZones.forEach { zone ->
                    val name = zone.optString("name", zone.optString("entityId", "Zone"))
                    val cur = if (zone.has("currentTempC")) "${formatNumber(zone.optDouble("currentTempC"), 1)}°C" else "—"
                    val target = if (zone.has("targetTempC")) "${zone.optInt("targetTempC")}°C" else null
                    val mode = zone.optString("mode", "").takeIf { it.isNotBlank() }
                    val details = listOfNotNull(
                        cur,
                        target?.let { "Target $it" },
                        mode?.replaceFirstChar { it.uppercase() }
                    ).joinToString(" • ")
                    add(HomeDetailRow(name, details, highlight = zone == primaryZone))
                }
            }

            // 3. EV
            val ev = root.optJSONObject("ev") ?: JSONObject()
            val evSoc = ev.optInt("socPct", 0).coerceIn(0, 100)
            val evPct = if (ev.has("socPct")) "$evSoc%" else "—"
            val rangeMiles = ev.optInt("rangeKm", 0)
            val pluggedIn = ev.optBoolean("pluggedIn", false)
            val charging = ev.optBoolean("charging", false)
            val chargeStatus = when {
                charging -> "Charging"
                pluggedIn -> "Plugged In"
                else -> "Unplugged"
            }
            val evFooter = "Range $rangeMiles mi • $chargeStatus"
            val evRows = buildList {
                ev.optString("model", "").takeIf { it.isNotBlank() }?.let {
                    add(HomeDetailRow("Vehicle", it))
                }
                add(HomeDetailRow("Battery", evPct, highlight = true))
                add(HomeDetailRow("Estimated Range", "$rangeMiles mi"))
                add(HomeDetailRow("Charging Status", chargeStatus, highlight = charging))
                if (ev.has("chargeLimitPct")) {
                    add(HomeDetailRow("Charge Limit", "${ev.optInt("chargeLimitPct")}%"))
                }
                add(HomeDetailRow("Wallbox Connected", if (ev.optBoolean("wallboxConnected", false)) "Yes" else "No"))
                add(HomeDetailRow("Climate Preheat", if (ev.optBoolean("preheatOn", false)) "On" else "Off"))
            }

            // 4. Meta: Weather & Doorbell
            val meta = root.optJSONObject("meta") ?: JSONObject()
            val weatherCond = meta.optString("weather", "")
            val weatherEmoji = weatherEmoji(weatherCond)
            val weatherText = if (meta.has("weatherTempC")) {
                "$weatherEmoji ${formatNumber(meta.optDouble("weatherTempC"), 1).removeSuffix(".0")}°C"
            } else {
                "☁️ —"
            }
            val rings = meta.optInt("doorbellRings", 0)
            val lastRing = meta.optString("doorbellLastTime", "").ifBlank { "No recent rings" }
            val syncedAt = root.optString("syncedAt", "").ifBlank { "—" }

            val doorbellMain = if (rings > 0) "$rings Rings" else "Quiet"
            val doorbellFooter = "$weatherText • Last: $lastRing"
            val doorbellRows = buildList {
                add(HomeDetailRow("Doorbell Rings Today", rings.toString(), highlight = rings > 0))
                add(HomeDetailRow("Last Ring", lastRing))
                add(HomeDetailRow("Weather", "${weatherCond.replaceFirstChar { it.uppercase() }} ($weatherText)"))
                add(HomeDetailRow("Last Synced", syncedAt))
            }

            val climates = climateZones.map { zone ->
                val entityId = zone.optString("entityId", "")
                val available = zone.optBoolean("available", true)
                HomeClimateItem(
                    entityId = entityId,
                    name = zone.optString("name", entityId.ifBlank { "Zone" }),
                    currentTempC = if (zone.has("currentTempC")) zone.optDouble("currentTempC") else null,
                    targetTempC = if (zone.has("targetTempC")) zone.optDouble("targetTempC") else null,
                    mode = zone.optString("mode", ""),
                    available = available,
                    isControllable = entityId.startsWith("climate.") && available
                )
            }

            val evState = HomeEvState(
                model = ev.optString("model", ""),
                pluggedIn = pluggedIn,
                charging = charging,
                socPct = evSoc,
                rangeMiles = rangeMiles,
                chargeLimitPct = ev.optInt("chargeLimitPct", 80).coerceIn(50, 100),
                preheatOn = ev.optBoolean("preheatOn", false),
                wallboxConnected = ev.optBoolean("wallboxConnected", false),
                available = ev.optBoolean("available", true)
            )

            return DashboardData(
                solarPct = solarPct,
                solarProgress = batteryPct,
                solarFooter = solarFooter,
                tempMain = tempMain,
                tempFooter = tempFooter,
                evPct = evPct,
                evProgress = evSoc,
                evFooter = evFooter,
                doorbellMain = doorbellMain,
                doorbellProgress = if (rings > 0) 100 else 0,
                doorbellFooter = doorbellFooter,
                weatherText = weatherText,
                details = SmartHomeDetails(
                    solarRows = solarRows,
                    climateRows = climateRows,
                    climates = climates,
                    lights = lights,
                    ev = evState,
                    evRows = evRows,
                    doorbellRows = doorbellRows,
                    lightsOnCount = lightsOnCount
                )
            )
        }

        private fun weatherEmoji(condition: String): String = when (condition.lowercase(Locale.US)) {
            "sunny", "clear-night" -> "☀️"
            "rainy", "pouring" -> "🌧️"
            "cloudy" -> "☁️"
            "partlycloudy" -> "⛅"
            "snowy" -> "❄️"
            "windy" -> "🌬️"
            "fog", "foggy" -> "🌫️"
            else -> "☁️"
        }

        private fun formatNumber(value: Double, decimals: Int): String {
            val s = String.format(Locale.US, "%.${decimals}f", value)
            return if (s.endsWith(".0")) s.substringBefore(".0") else s
        }

        private fun connectingData() = DashboardData(
            solarPct = "...",
            solarProgress = 0,
            solarFooter = "Connecting...",
            tempMain = "...",
            tempFooter = "Connecting...",
            evPct = "...",
            evProgress = 0,
            evFooter = "Connecting...",
            doorbellMain = "...",
            doorbellProgress = 0,
            doorbellFooter = "Connecting...",
            weatherText = "☁️ —"
        )

        private fun unconfiguredData(statusMsg: String) = DashboardData(
            solarPct = "—",
            solarProgress = 0,
            solarFooter = statusMsg,
            tempMain = "—",
            tempFooter = statusMsg,
            evPct = "—",
            evProgress = 0,
            evFooter = statusMsg,
            doorbellMain = "—",
            doorbellProgress = 0,
            doorbellFooter = statusMsg,
            weatherText = "☁️ —"
        )

        internal fun parseHistory(root: JSONObject): HomeHistoryData {
            val hours = root.optInt("hours", 24)
            val seriesObj = root.optJSONObject("series") ?: JSONObject()
            val lightNames = root.optJSONObject("lightNames") ?: JSONObject()

            val energySeries = mutableListOf<HistorySeries>()
            val tempSeries = mutableListOf<HistorySeries>()
            val lightSeries = mutableListOf<HistorySeries>()

            val keys = seriesObj.keys()
            while (keys.hasNext()) {
                val entityId = keys.next()
                val arr = seriesObj.optJSONArray(entityId) ?: continue
                if (arr.length() == 0) continue

                val points = buildList {
                    for (i in 0 until arr.length()) {
                        val pt = arr.optJSONObject(i) ?: continue
                        val t = pt.optString("t", "")
                        val v = pt.optDouble("v", Double.NaN)
                        if (!v.isNaN()) add(HistoryPoint(t, v))
                    }
                }
                if (points.isEmpty()) continue

                val (category, label, unit) = classifySeries(entityId, lightNames.optString(entityId, ""))
                val item = HistorySeries(
                    entityId = entityId,
                    label = label,
                    unit = unit,
                    points = points,
                    category = category
                )
                when (category) {
                    TrendCategory.SAVINGS -> Unit
                    TrendCategory.ENERGY -> energySeries.add(item)
                    TrendCategory.TEMPS -> tempSeries.add(item)
                    TrendCategory.LIGHTS -> lightSeries.add(item)
                    TrendCategory.CAMERAS -> Unit
                }
            }

            val cameraObj = root.optJSONObject("cameraEvents") ?: JSONObject()
            val cameraEvents = buildList {
                val camKeys = cameraObj.keys()
                while (camKeys.hasNext()) {
                    val entityId = camKeys.next()
                    val obj = cameraObj.optJSONObject(entityId) ?: continue
                    add(
                        CameraMotionEvent(
                            entityId = entityId,
                            name = obj.optString("name", entityId),
                            count = obj.optInt("count", 0),
                            lastAt = obj.optString("lastAt", "")
                        )
                    )
                }
            }.sortedByDescending { it.count }

            return HomeHistoryData(
                hours = hours,
                energySeries = energySeries.sortedBy { it.label },
                tempSeries = tempSeries.sortedBy { it.label },
                lightSeries = lightSeries.sortedBy { it.label },
                cameraEvents = cameraEvents
            )
        }

        internal fun parseEnergySavings(root: JSONObject): EnergySavingsData {
            val tariff = root.optJSONObject("tariffSource") ?: JSONObject()
            val ytd = root.optJSONObject("ytd") ?: JSONObject()
            val fallbackYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
            return EnergySavingsData(
                year = root.optInt("year", fallbackYear),
                activeOffPeakRateGbp = tariff.optDouble("activeOffPeakRateGbp", 0.0),
                benchmarkRateGbp = tariff.optDouble("benchmarkRateGbp", 0.0),
                consumptionKwh = ytd.optDouble("consumptionKwh", 0.0),
                fromGridKwh = ytd.optDouble("fromGridKwh", 0.0),
                toGridKwh = ytd.optDouble("toGridKwh", 0.0),
                solarKwh = ytd.optDouble("solarKwh", 0.0),
                evChargingKwh = ytd.optDouble("evChargingKwh", 0.0),
                actualGridCostGbp = ytd.optDouble("actualGridCostGbp", 0.0),
                baselineStandardCostGbp = ytd.optDouble("baselineStandardCostGbp", 0.0),
                electricitySavingGbp = ytd.optDouble("electricitySavingGbp", 0.0),
                arbitrageSavingGbp = ytd.optDouble("arbitrageSavingGbp", 0.0),
                solarSavingGbp = ytd.optDouble("solarSavingGbp", 0.0),
                evOdometerMi = ytd.optDouble("evOdometerMi", 0.0),
                evEfficiencyMiPerKwh = ytd.optDouble("evEfficiencyMiPerKwh", 0.0),
                evCostPerMilePence = ytd.optDouble("evCostPerMilePence", 0.0),
                evPetrolSavingGbp = ytd.optDouble("evPetrolSavingGbp", 0.0),
                combinedTotalSavingGbp = ytd.optDouble("combinedTotalSavingGbp", 0.0)
            )
        }

        private fun classifySeries(entityId: String, friendlyName: String): Triple<TrendCategory, String, String> {
            val id = entityId.lowercase(Locale.US)
            return when {
                id.contains("temperature") || id.contains("temp") -> {
                    val label = when {
                        id.contains("downstairs") -> "Downstairs"
                        id.contains("upstairs") -> "Upstairs"
                        id.contains("gardenroom") -> "Garden Room"
                        id.contains("met_office") -> "Outside"
                        friendlyName.isNotBlank() -> friendlyName
                        else -> cleanEntityName(entityId)
                    }
                    Triple(TrendCategory.TEMPS, label, "°C")
                }
                id.startsWith("light.") || id.startsWith("switch.") -> {
                    val label = friendlyName.ifBlank { cleanEntityName(entityId) }
                    Triple(TrendCategory.LIGHTS, label, "")
                }
                else -> {
                    val (label, unit) = when {
                        id.contains("pylontech") && id.endsWith("_charge") -> "Battery Charge" to "%"
                        id.contains("battery_charging") -> "Battery Charging" to "W"
                        id.contains("battery_discharging") -> "Battery Discharging" to "W"
                        id.contains("pv_yield_power") -> "Solar PV Power" to "W"
                        id.contains("output_power") -> "House AC Load" to "W"
                        id.contains("kwh") -> (friendlyName.ifBlank { "Daily Output" }) to "kWh"
                        id.contains("consumption") -> (friendlyName.ifBlank { cleanEntityName(entityId) }) to "W"
                        else -> (friendlyName.ifBlank { cleanEntityName(entityId) }) to ""
                    }
                    Triple(TrendCategory.ENERGY, label, unit)
                }
            }
        }

        private fun cleanEntityName(entityId: String): String =
            entityId.substringAfter('.').replace('_', ' ').replaceFirstChar { it.uppercase() }

        internal fun parseWatching(root: JSONObject): WatchingData {
            val tvArr = root.optJSONArray("tvStreams")
            val tvStreams = buildList {
                if (tvArr != null) {
                    for (i in 0 until tvArr.length()) {
                        val obj = tvArr.optJSONObject(i) ?: continue
                        add(
                            TvStreamSession(
                                id = obj.optString("id", i.toString()),
                                channel = obj.optString("channel", "Unknown Channel"),
                                username = obj.optString("username", ""),
                                hostname = obj.optString("hostname", ""),
                                client = obj.optString("client", ""),
                                startedAt = obj.optString("startedAt", "")
                            )
                        )
                    }
                }
            }

            val mediaArr = root.optJSONArray("mediaSessions")
            val mediaSessions = buildList {
                if (mediaArr != null) {
                    for (i in 0 until mediaArr.length()) {
                        val obj = mediaArr.optJSONObject(i) ?: continue
                        add(
                            MediaPlaybackSession(
                                id = obj.optString("id", i.toString()),
                                itemName = obj.optString("itemName", "Unknown Title"),
                                userName = obj.optString("userName", "Unknown"),
                                deviceName = obj.optString("deviceName", ""),
                                client = obj.optString("client", ""),
                                positionSec = if (obj.has("positionSec") && !obj.isNull("positionSec")) obj.optInt("positionSec") else null,
                                isPaused = obj.optBoolean("isPaused", false)
                            )
                        )
                    }
                }
            }

            return WatchingData(tvStreams = tvStreams, mediaSessions = mediaSessions)
        }

        internal fun parseMusicState(root: JSONObject): MusicStateData {
            val speakers = buildList {
                val arr = root.optJSONArray("speakers") ?: return@buildList
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val entityId = obj.optString("entityId", "")
                    if (entityId.isBlank()) continue
                    add(
                        MusicSpeakerItem(
                            entityId = entityId,
                            name = obj.optString("name", entityId),
                            isOn = obj.optBoolean("isOn", false),
                            available = obj.optBoolean("available", true)
                        )
                    )
                }
            }

            val musicModes = buildList {
                val arr = root.optJSONArray("musicModes") ?: return@buildList
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "")
                    val label = obj.optString("label", "")
                    val mediaId = obj.optString("mediaId", "")
                    val imageUrl = obj.optString("imageUrl", "").takeIf { it.isNotBlank() && it != "null" }
                    val isLive = obj.optBoolean("isLive", false)
                    if (id.isBlank() || label.isBlank() || mediaId.isBlank()) continue
                    add(
                        MusicModeItem(
                            id = id,
                            label = label,
                            mediaId = mediaId,
                            imageUrl = imageUrl,
                            isLive = isLive
                        )
                    )
                }
            }

            val mediaPlayers = buildList {
                val arr = root.optJSONArray("mediaPlayers") ?: return@buildList
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val entityId = obj.optString("entityId", "")
                    if (entityId.isBlank()) continue
                    val name = obj.optString("name", entityId)
                    val title = obj.optString("mediaTitle", "").takeIf { it.isNotBlank() && it != "null" }
                    val artist = obj.optString("mediaArtist", "").takeIf { it.isNotBlank() && it != "null" }
                    val album = obj.optString("mediaAlbum", "").takeIf { it.isNotBlank() && it != "null" }
                    val picture = obj.optString("entityPicture", "").takeIf { it.isNotBlank() && it != "null" }
                        ?: obj.optString("albumArtUrl", "").takeIf { it.isNotBlank() && it != "null" }
                    val volume = if (obj.has("volumeLevel") && !obj.isNull("volumeLevel")) {
                        obj.optDouble("volumeLevel").takeIf { !it.isNaN() }
                    } else null
                    add(
                        MusicMediaPlayerItem(
                            entityId = entityId,
                            name = name,
                            state = obj.optString("state", "OFF").uppercase(Locale.US),
                            mediaTitle = title,
                            mediaArtist = artist,
                            mediaAlbum = album,
                            entityPicture = picture,
                            volumeLevel = volume
                        )
                    )
                }
            }

            return MusicStateData(
                speakers = speakers,
                musicModes = musicModes,
                mediaPlayers = mediaPlayers
            )
        }

        internal fun parseMoviePickerMovies(root: JSONObject): List<MoviePickerItem> {
            val array = root.optJSONArray("movies") ?: root.optJSONArray("items") ?: return emptyList()
            return buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                    val title = obj.optString("title", "").takeIf { it.isNotBlank() } ?: continue
                    val year = obj.optInt("year", 0).takeIf { it > 0 }
                    val runtime = obj.optInt("runtimeMinutes", obj.optInt("runtime", 0)).takeIf { it > 0 }
                    val overview = obj.optString("overview", "").takeIf { it != "null" } ?: ""
                    val posterUrl = obj.optString("posterUrl", "").takeIf { it.isNotBlank() && it != "null" }
                    val genresArray = obj.optJSONArray("genres")
                    val genres = if (genresArray != null) {
                        buildList {
                            for (g in 0 until genresArray.length()) {
                                val genre = genresArray.optString(g, "").trim()
                                if (genre.isNotEmpty() && genre != "null") add(genre)
                            }
                        }
                    } else emptyList()
                    val watched = obj.optBoolean("watched", false)
                    val source = obj.optString("source", "jellyfin").takeIf { it.isNotBlank() && it != "null" } ?: "jellyfin"
                    val jellyfinId = obj.optString("jellyfinId", "").takeIf { it.isNotBlank() && it != "null" }
                    add(
                        MoviePickerItem(
                            id = id,
                            title = title,
                            year = year,
                            runtimeMinutes = runtime,
                            overview = overview,
                            posterUrl = posterUrl,
                            genres = genres,
                            watched = watched,
                            source = source,
                            jellyfinId = jellyfinId
                        )
                    )
                }
            }
        }
    }
}
