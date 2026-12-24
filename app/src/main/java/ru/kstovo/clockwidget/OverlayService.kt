package ru.kstovo.clockwidget

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.concurrent.thread

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var overlay: LinearLayout? = null
    private val handler = Handler(Looper.getMainLooper())
    private var temperature = "…"
    private val timeFmt = SimpleDateFormat("HH:mm", Locale("ru", "RU")).apply {
        timeZone = TimeZone.getTimeZone("Europe/Moscow")
    }
    private val dateFmt = SimpleDateFormat("d MMMM yyyy", Locale("ru", "RU")).apply {
        timeZone = TimeZone.getTimeZone("Europe/Moscow")
    }
    private val tick = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 1000)
        }
    }
    private val weatherTick = object : Runnable {
        override fun run() {
            fetchWeather()
            handler.postDelayed(this, 30 * 60 * 1000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        render()
        handler.post(tick)
        handler.post(weatherTick)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        render()
        return START_STICKY
    }

    private fun render() {
        if (!::wm.isInitialized) return
        overlay?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        overlay = null

        val p = Prefs.get(this)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.TRANSPARENT)
        }
        val size = p.getInt(Prefs.SIZE, 28).toFloat()

        if (p.getBoolean(Prefs.CLOCK, true)) {
            row.addView(makeText(timeFmt.format(Date()), size,
                p.getInt(Prefs.CLOCK_COLOR, Prefs.defaultClockColor)))
        }
        if (p.getBoolean(Prefs.DATE, true)) {
            row.addView(makeText(dateFmt.format(Date()), size,
                p.getInt(Prefs.DATE_COLOR, Prefs.defaultDateColor), 10))
        }
        if (p.getBoolean(Prefs.WEATHER, true)) {
            row.addView(makeText("Кстово  $temperature", size,
                p.getInt(Prefs.WEATHER_COLOR, Prefs.defaultWeatherColor), 10))
        }

        val type = if (Build.VERSION.SDK_INT >= 26)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = when (p.getString(Prefs.POSITION, "top_left")) {
            "top_center" -> Gravity.TOP or Gravity.CENTER_HORIZONTAL
            "top_right" -> Gravity.TOP or Gravity.RIGHT
            "bottom_left" -> Gravity.BOTTOM or Gravity.LEFT
            "bottom_center" -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            "bottom_right" -> Gravity.BOTTOM or Gravity.RIGHT
            else -> Gravity.TOP or Gravity.LEFT
        }
        lp.x = 16
        lp.y = 32
        try {
            wm.addView(row, lp)
            overlay = row
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun makeText(value: String, size: Float, color: Int, left: Int = 0) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            setShadowLayer(3f, 1f, 1f, Color.BLACK)
            setPadding(left, 4, 4, 4)
        }

    private fun fetchWeather() {
        thread {
            // Источник №1: Open-Meteo. Источник №2: wttr.in, если первый недоступен.
            val value = fetchOpenMeteo() ?: fetchWttr()
            if (value != null) {
                temperature = String.format(Locale.US, "%.0f°C", value)
                handler.post { render() }
            }
        }
    }

    private fun fetchOpenMeteo(): Double? {
        return try {
            val body = getUrlText(
                "https://api.open-meteo.com/v1/forecast?latitude=56.15&longitude=44.20&current=temperature_2m&temperature_unit=celsius"
            )
            Regex("\"temperature_2m\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)")
                .find(body)?.groupValues?.get(1)?.toDoubleOrNull()
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchWttr(): Double? {
        return try {
            val body = getUrlText("https://wttr.in/Kstovo?format=j1")
            val json = JSONObject(body)
            val current = json.getJSONArray("current_condition").getJSONObject(0)
            current.getString("temp_C").toDoubleOrNull()
        } catch (_: Exception) {
            null
        }
    }

    private fun getUrlText(address: String): String {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 10000
            setRequestProperty("User-Agent", "ClockWeatherWidget/2.2 (Android TV)")
        }
        return try {
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("HTTP ${connection.responseCode}")
            }
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        overlay?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        overlay = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
