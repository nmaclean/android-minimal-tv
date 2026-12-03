package com.nmaclean.minimaltv

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

class DoorbellOverlayService : Service() {

    private val running = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var workerThread: Thread? = null
    private var activeOverlay: View? = null
    private var lastEventId: String? = null

    private val dismissRunnable = Runnable { removeOverlay() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (running.compareAndSet(false, true)) {
            startSseLoop()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running.set(false)
        workerThread?.interrupt()
        mainHandler.removeCallbacks(dismissRunnable)
        mainHandler.post { removeOverlay() }
        super.onDestroy()
    }

    private fun startSseLoop() {
        val prefs = HomeApiPreferences(applicationContext)
        workerThread = Thread {
            var backoffMs = 2000L
            while (running.get()) {
                if (!prefs.isConfigured()) {
                    try {
                        Thread.sleep(5000)
                    } catch (_: InterruptedException) {
                        break
                    }
                    continue
                }

                val baseUrl = prefs.getUrl().trimEnd('/')
                val token = prefs.getToken()
                var conn: HttpURLConnection? = null
                try {
                    val url = URL("$baseUrl/api/home/events")
                    conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        setRequestProperty("Authorization", "Bearer $token")
                        setRequestProperty("Accept", "text/event-stream")
                        connectTimeout = 10000
                        readTimeout = 65000
                    }
                    if (conn.responseCode == 200) {
                        backoffMs = 2000L
                        BufferedReader(InputStreamReader(conn.inputStream)).use { reader ->
                            var currentEvent = ""
                            while (running.get()) {
                                val line = reader.readLine() ?: break
                                when {
                                    line.startsWith("event:") -> {
                                        currentEvent = line.removePrefix("event:").trim()
                                    }
                                    line.startsWith("data:") -> {
                                        val data = line.removePrefix("data:").trim()
                                        if (currentEvent == "doorbell" && data.isNotEmpty()) {
                                            handleDoorbellPayload(data)
                                        }
                                    }
                                    line.isEmpty() -> {
                                        currentEvent = ""
                                    }
                                }
                            }
                        }
                    }
                } catch (_: InterruptedException) {
                    break
                } catch (_: Exception) {
                    // Reconnect with backoff
                } finally {
                    conn?.disconnect()
                }

                if (!running.get()) break
                try {
                    Thread.sleep(backoffMs)
                } catch (_: InterruptedException) {
                    break
                }
                backoffMs = (backoffMs * 2).coerceAtMost(30000L)
            }
        }.apply {
            name = "DoorbellSseClient"
            isDaemon = true
            start()
        }
    }

    private fun handleDoorbellPayload(rawJson: String) {
        try {
            val obj = JSONObject(rawJson)
            val id = obj.optString("id", "")
            if (id.isNotEmpty() && id == lastEventId) return
            lastEventId = id

            val title = obj.optString("title", "Front Door").ifBlank { "Front Door" }
            val message = obj.optString("message", "Doorbell pressed").ifBlank { "Doorbell pressed" }
            val snapshotUrl = obj.optString("snapshotUrl", "").ifBlank { DEFAULT_SNAPSHOT_URL }
            mainHandler.post { showOverlay(title, message, snapshotUrl) }
        } catch (_: Exception) {
        }
    }

    private fun showOverlay(title: String, message: String, snapshotUrl: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            return
        }
        val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        mainHandler.removeCallbacks(dismissRunnable)
        removeOverlay()

        val imageView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(dp(120), dp(68)).apply {
                marginEnd = dp(14)
            }
            clipToOutline = true
            outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(view: View, outline: android.graphics.Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(8).toFloat())
                }
            }
        }
        val badgeView = TextView(this).apply {
            text = "🔔"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            setPadding(0, 0, dp(14), 0)
        }

        val card = buildToastView(title, message, imageView, badgeView)
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            dp(380),
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(28)
            y = dp(28)
        }

        try {
            wm.addView(card, params)
            activeOverlay = card
            mainHandler.postDelayed(dismissRunnable, TOAST_DURATION_MS)
            loadSnapshotAsync(snapshotUrl, card, imageView, badgeView)
        } catch (_: Exception) {
            activeOverlay = null
        }
    }

    private fun loadSnapshotAsync(
        snapshotUrl: String,
        card: View,
        imageView: ImageView,
        badgeView: TextView
    ) {
        Thread {
            var conn: HttpURLConnection? = null
            val bitmap: Bitmap? = try {
                conn = (URL(snapshotUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4000
                    readTimeout = 4000
                }
                if (conn.responseCode == 200) {
                    conn.inputStream.use { BitmapFactory.decodeStream(it) }
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            } finally {
                conn?.disconnect()
            }

            if (bitmap != null) {
                mainHandler.post {
                    if (activeOverlay === card) {
                        imageView.setImageBitmap(bitmap)
                        imageView.visibility = View.VISIBLE
                        badgeView.visibility = View.GONE
                    }
                }
            }
        }.apply {
            isDaemon = true
            start()
        }
    }

    private fun removeOverlay() {
        val view = activeOverlay ?: return
        activeOverlay = null
        val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        try {
            wm.removeViewImmediate(view)
        } catch (_: Exception) {
        }
    }

    private fun buildToastView(
        title: String,
        message: String,
        imageView: ImageView,
        badgeView: TextView
    ): View {
        val bg = GradientDrawable().apply {
            setColor(Color.parseColor("#EE121826"))
            cornerRadius = dp(14).toFloat()
            setStroke(dp(2), Color.parseColor("#38BDF8"))
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bg
            setPadding(dp(18), dp(14), dp(18), dp(14))
        }

        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val titleView = TextView(this).apply {
            text = title
            setTextColor(Color.parseColor("#F8FAFC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

        val msgView = TextView(this).apply {
            text = "$message • Just now"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }

        textCol.addView(titleView)
        textCol.addView(msgView)
        container.addView(imageView)
        container.addView(badgeView)
        container.addView(textCol)
        return container
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Doorbell Alerts",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Listens for doorbell events from Maclean Home"
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("Minimal TV")
            .setContentText("Listening for doorbell alerts")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "doorbell_monitor"
        private const val NOTIFICATION_ID = 4102
        private const val TOAST_DURATION_MS = 8000L
        private const val DEFAULT_SNAPSHOT_URL =
            "https://nmaclean.com/nest-camera-bff/api/snapshots/latest/AVPHwEtjRfHlMP5RZnNaS9sBZAksAUz6Li00eubbj96DLdpvIuI_Ry-5uFgCHwEqWqPONifg_OgoZNRSVCRQFhDJsh0WVg?token=nest_ha_9f4c2e8a1b7d3e6f0a5c8b2d4e7f1a3c"

        fun start(context: Context) {
            val intent = Intent(context, DoorbellOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
