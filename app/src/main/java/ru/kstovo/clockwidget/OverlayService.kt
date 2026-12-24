


package ru.kstovo.clockwidget

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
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
import android.location.Geocoder
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.concurrent.thread

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private var overlay: LinearLayout? = null
    private val handler = Handler(Looper.getMainLooper())

    private val channelId = "clock_weather_service"
    private val notificationId = 1001

    @Volatile
    private var temperature = "…"

    private fun createServiceNotification(): Notification {
        val manager =
            getSystemService(NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Часы и погода",
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setContentTitle("Часы и погода")
            .setContentText("Виджет часов и погоды работает")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setOngoing(true)
            .build()
    }

    private fun language(): String =
        Prefs.get(this).getString(Prefs.LANGUAGE, "ru") ?: "ru"

    private fun locale(): Locale = when (language()) {
        "en" -> Locale.ENGLISH
        "nl" -> Locale("nl", "NL")
        "de" -> Locale.GERMAN
        "fr" -> Locale.FRENCH
        "es" -> Locale("es", "ES")
        "uk" -> Locale("uk", "UA")
        else -> Locale("ru", "RU")
    }

    private fun message(key: String): String {
        return when (language()) {
            "en" -> when (key) {
                "no_city" -> "No city selected"
                "no_data" -> "No data"
                else -> "No weather data"
            }
            "nl" -> when (key) {
                "no_city" -> "Geen stad gekozen"
                "no_data" -> "Geen gegevens"
                else -> "Geen weergegevens"
            }
            "de" -> when (key) {
                "no_city" -> "Keine Stadt ausgewählt"
                "no_data" -> "Keine Daten"
                else -> "Keine Wetterdaten"
            }
            "fr" -> when (key) {
                "no_city" -> "Aucune ville choisie"
                "no_data" -> "Aucune donnée"
                else -> "Aucune donnée météo"
            }
            "es" -> when (key) {
                "no_city" -> "Ninguna ciudad seleccionada"
                "no_data" -> "Sin datos"
                else -> "Sin datos meteorológicos"
            }
            "uk" -> when (key) {
                "no_city" -> "Місто не вибрано"
                "no_data" -> "Немає даних"
                else -> "Немає даних про погоду"
            }
            else -> when (key) {
                "no_city" -> "Город не выбран"
                "no_data" -> "Нет данных"
                else -> "Нет данных о погоде"
            }
        }
    }

    private val timeFmt: SimpleDateFormat
        get() = SimpleDateFormat("HH:mm", locale()).apply {
            timeZone = TimeZone.getDefault()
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

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        val notification = createServiceNotification()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(notificationId, notification)
        }

        render()
        fetchWeather()
        return START_STICKY
    }

    private fun getDateText(): String {
        val p = Prefs.get(this)
        val format = p.getInt(Prefs.DATE_FORMAT, 1)
        val loc = locale()

        val pattern = when (format) {
            0 -> "dd.MM.yyyy"
            1 -> "d MMMM yyyy"
            2 -> "EEEE, d MMMM"
            3 -> if (language() == "ru") {
                "EEEE, d MMMM yyyy 'г.'"
            } else {
                "EEEE, d MMMM yyyy"
            }
            4 -> "dd-MM-yyyy"
            else -> "d MMMM yyyy"
        }

        return SimpleDateFormat(pattern, loc).apply {
            timeZone = TimeZone.getDefault()
        }.format(Date()).replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(loc) else it.toString()
        }
    }

    private fun render() {
        if (!::wm.isInitialized) return

        overlay?.let {
            try {
                wm.removeView(it)
            } catch (_: Exception) {}
        }
        overlay = null

        val p = Prefs.get(this)
        val city = p.getString(Prefs.CITY, "")?.trim().orEmpty()

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.TRANSPARENT)
        }

        val size = p.getInt(Prefs.SIZE, 28).toFloat()

        if (p.getBoolean(Prefs.CLOCK, true)) {
            row.addView(
                makeText(
                    timeFmt.format(Date()),
                    size,
                    p.getInt(Prefs.CLOCK_COLOR, Prefs.defaultClockColor)
                )
            )
        }

        if (p.getBoolean(Prefs.DATE, true)) {
            row.addView(
                makeText(
                    getDateText(),
                    size,
                    p.getInt(Prefs.DATE_COLOR, Prefs.defaultDateColor),
                    10
                )
            )
        }

        if (p.getBoolean(Prefs.WEATHER, true)) {
            val cityLabel = if (city.isNotBlank()) city else message("no_city")

            row.addView(
                makeText(
                    "$cityLabel  $temperature",
                    size,
                    p.getInt(Prefs.WEATHER_COLOR, Prefs.defaultWeatherColor),
                    10
                )
            )
        }

        val type = if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }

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

    private fun makeText(
        value: String,
        size: Float,
        color: Int,
        left: Int = 0
    ) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        setShadowLayer(3f, 1f, 1f, Color.BLACK)
        setPadding(left, 4, 4, 4)
    }

    private fun fetchWeather() {
        thread {
            try {
                val p = Prefs.get(this)
                val city = p.getString(Prefs.CITY, "")?.trim().orEmpty()

                if (city.isBlank()) {
                    temperature = message("no_city")
                    handler.post { render() }
                    return@thread
                }

                var lat = p.getString(Prefs.CITY_LAT, "")?.toDoubleOrNull()
                var lon = p.getString(Prefs.CITY_LON, "")?.toDoubleOrNull()

                if (lat == null || lon == null) {
                    val coordinates = findCityCoordinates(city)

                    if (coordinates != null) {
                        lat = coordinates.first
                        lon = coordinates.second

                        p.edit()
                            .putString(Prefs.CITY_LAT, lat.toString())
                            .putString(Prefs.CITY_LON, lon.toString())
                            .apply()
                    }
                }

                val value = if (lat != null && lon != null) {
                    fetchOpenMeteo(lat, lon) ?: fetchWttr(city)
                } else {
                    fetchWttr(city)
                }

                temperature = if (value != null) {
                    String.format(Locale.US, "%.0f°C", value)
                } else {
                    message("no_data")
                }

                handler.post { render() }

            } catch (_: Exception) {
                temperature = message("no_data")
                handler.post { render() }
            }
        }
    }

    private fun findCityCoordinates(
        city: String
    ): Pair<Double, Double>? {
        return try {
            @Suppress("DEPRECATION")
            val addresses = Geocoder(this, locale())
                .getFromLocationName(city, 1)

            val address = addresses?.firstOrNull()

            if (address != null) {
                Pair(address.latitude, address.longitude)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchOpenMeteo(
        lat: Double,
        lon: Double
    ): Double? {
        return try {
            val address =
                "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m&temperature_unit=celsius"

            val body = getUrlText(address)

            Regex("\"temperature_2m\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)")
                .find(body)?.groupValues?.get(1)?.toDoubleOrNull()

        } catch (_: Exception) {
            null
        }
    }

    private fun fetchWttr(city: String): Double? {
        return try {
            val encodedCity = URLEncoder.encode(city, "UTF-8")
            val body = getUrlText(
                "https://wttr.in/$encodedCity?format=j1"
            )

            val json = JSONObject(body)
            val current = json.getJSONArray("current_condition")
                .getJSONObject(0)

            current.getString("temp_C").toDoubleOrNull()

        } catch (_: Exception) {
            null
        }
    }

    private fun getUrlText(address: String): String {
        val connection =
            (URL(address).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 10000
                setRequestProperty(
                    "User-Agent",
                    "ClockWeatherWidget/2.3 (Android TV)"
                )
            }

        return try {
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException(
                    "HTTP ${connection.responseCode}"
                )
            }

            connection.inputStream.bufferedReader(Charsets.UTF_8).use {
                it.readText()
            }
        } finally {
            connection.disconnect()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)

        overlay?.let {
            try {
                wm.removeView(it)
            } catch (_: Exception) {}
        }

        overlay = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
