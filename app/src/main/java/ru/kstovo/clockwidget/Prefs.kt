package ru.kstovo.clockwidget
import android.content.Context
import android.graphics.Color
object Prefs {
    fun get(c: Context) = c.getSharedPreferences("widget_settings", Context.MODE_PRIVATE)
    const val CLOCK = "show_clock"
    const val DATE = "show_date"
    const val WEATHER = "show_weather"
    const val SIZE = "size_sp"
    const val POSITION = "position"
    const val CLOCK_COLOR = "clock_color"
    const val DATE_COLOR = "date_color"
    const val WEATHER_COLOR = "weather_color"
    val defaultClockColor = Color.WHITE
    val defaultDateColor = Color.YELLOW
    val defaultWeatherColor = Color.CYAN
}
