
package ru.kstovo.clockwidget

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.widget.*
import kotlin.concurrent.thread
import java.util.Locale

class MainActivity : Activity() {
    private val colors = listOf("Белый", "Жёлтый", "Голубой", "Зелёный", "Красный", "Оранжевый")
    private val colorValues = listOf(Color.WHITE, Color.YELLOW, Color.CYAN, Color.GREEN, Color.RED, 0xFFFF9800.toInt())
    private val positions = listOf("Слева вверху", "По центру вверху", "Справа вверху",
        "Слева внизу", "По центру снизу", "Справа внизу")
    private val positionValues = listOf("top_left", "top_center", "top_right",
        "bottom_left", "bottom_center", "bottom_right")

    private lateinit var cityInput: EditText
    private lateinit var cityStatus: TextView
    private var cityBusy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = Prefs.get(this)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 20, 24, 20)
        }

        fun heading(t: String) {
            content.addView(TextView(this).apply {
                text = t
                textSize = 19f
                setTextColor(Color.WHITE)
                setPadding(0, 16, 0, 8)
            })
        }

        fun check(label: String, key: String, default: Boolean) {
            content.addView(CheckBox(this).apply {
                text = label
                textSize = 16f
                setTextColor(Color.WHITE)
                isChecked = p.getBoolean(key, default)
                setOnCheckedChangeListener { _, checked ->
                    p.edit().putBoolean(key, checked).apply()
                    refreshOverlay()
                }
            })
        }

        fun spinner(label: String, entries: List<String>, selected: Int, onPick: (Int) -> Unit) {
            content.addView(TextView(this).apply {
                text = label
                setTextColor(Color.LTGRAY)
            })
            val sp = Spinner(this)
            sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, entries)
            sp.setSelection(selected)
            sp.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, pos: Int, id: Long) {
                    onPick(pos)
                }
            }
            content.addView(sp)
        }

        heading("Что показывать")
        check("Часы", Prefs.CLOCK, true)
        check("Дата", Prefs.DATE, true)
        heading("Формат даты")

val dateFormats = listOf(
    "24.12.2026",
    "24 декабря 2026",
    "Четверг, 24 декабря",
    "Четверг, 24 декабря 2026 г.",
    "24-12-2026"
)

val savedFormat = p.getInt(Prefs.DATE_FORMAT, 1).coerceIn(0, 4)

spinner("Выберите формат даты", dateFormats, savedFormat) {
    p.edit().putInt(Prefs.DATE_FORMAT, it).apply()
    refreshOverlay()
}
        check("Температура и погода", Prefs.WEATHER, true)

        heading("Город для погоды")

        cityStatus = TextView(this).apply {
            setTextColor(Color.LTGRAY)
            textSize = 14f
            text = "Сохранённый город: ${p.getString(Prefs.CITY, "не выбран")}"
        }
        content.addView(cityStatus)

        cityInput = EditText(this).apply {
            setSingleLine(true)
            hint = "Введите город, например Москва"
            setText(p.getString(Prefs.CITY, ""))
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
        }
        content.addView(cityInput)

        content.addView(Button(this).apply {
            text = "Сохранить город"
            setOnClickListener {
                val city = cityInput.text.toString().trim()
                if (city.isBlank()) {
                    Toast.makeText(this@MainActivity, "Введите название города", Toast.LENGTH_SHORT).show()
                } else {
                    p.edit()
                        .putString(Prefs.CITY, city)
                        .putBoolean(Prefs.AUTO_CITY, false)
                        .putBoolean(Prefs.CITY_INITIALIZED, true)
                        .remove(Prefs.CITY_LAT)
                        .remove(Prefs.CITY_LON)
                        .apply()
                    cityStatus.text = "Выбран город: $city"
                    Toast.makeText(this@MainActivity, "Город сохранён", Toast.LENGTH_SHORT).show()
                    refreshOverlay()
                }
            }
        })

        val autoCheck = CheckBox(this).apply {
            text = "Автоматически определять город"
            setTextColor(Color.WHITE)
            isChecked = p.getBoolean(Prefs.AUTO_CITY, true)
        }
        content.addView(autoCheck)

        content.addView(Button(this).apply {
            text = "Определить город по местоположению"
            setOnClickListener {
                autoCheck.isChecked = true
                p.edit().putBoolean(Prefs.AUTO_CITY, true).apply()
                detectCity()
            }
        })

        autoCheck.setOnCheckedChangeListener { _, checked ->
            p.edit().putBoolean(Prefs.AUTO_CITY, checked).apply()
            if (checked) detectCity()
            else refreshOverlay()
        }

        if (p.getBoolean(Prefs.AUTO_CITY, true) &&
            !p.getBoolean(Prefs.CITY_INITIALIZED, false)) {
            detectCity()
        }

        heading("Расположение")
        val current = positionValues.indexOf(p.getString(Prefs.POSITION, "top_left")).coerceAtLeast(0)
        spinner("Выберите положение", positions, current) {
            p.edit().putString(Prefs.POSITION, positionValues[it]).apply()
            refreshOverlay()
        }

        heading("Размер")
        val sizeText = TextView(this).apply { setTextColor(Color.WHITE); textSize = 15f }
        content.addView(sizeText)
        val seek = SeekBar(this).apply {
            max = 68
            progress = (p.getInt(Prefs.SIZE, 28) - 12).coerceIn(0, 68)
        }
        sizeText.text = "Размер текста: ${seek.progress + 12} sp"
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val v = progress + 12
                sizeText.text = "Размер текста: $v sp"
                p.edit().putInt(Prefs.SIZE, v).apply()
                refreshOverlay()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        content.addView(seek)

        heading("Цвета")
        fun colorSpinner(label: String, key: String, default: Int) {
            val currentColor = colorValues.indexOf(p.getInt(key, default)).coerceAtLeast(0)
            spinner(label, colors, currentColor) {
                p.edit().putInt(key, colorValues[it]).apply()
                refreshOverlay()
            }
        }
        colorSpinner("Цвет часов", Prefs.CLOCK_COLOR, Prefs.defaultClockColor)
        colorSpinner("Цвет даты", Prefs.DATE_COLOR, Prefs.defaultDateColor)
        colorSpinner("Цвет погоды", Prefs.WEATHER_COLOR, Prefs.defaultWeatherColor)

        heading("Управление")
        content.addView(Button(this).apply {
            text = "Показать / обновить виджет"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity))
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                else refreshOverlay()
            }
        })
        content.addView(Button(this).apply {
            text = "Скрыть виджет"
            setOnClickListener {
                stopService(Intent(this@MainActivity, OverlayService::class.java))
            }
        })

        content.addView(TextView(this).apply {
            text = "Погода загружается для выбранного города. Для автоматического определения нужно разрешение на местоположение. Нужен интернет и разрешение на отображение поверх других приложений."
            setTextColor(Color.LTGRAY)
            textSize = 13f
            setPadding(0, 18, 0, 12)
        })

        val scroll = ScrollView(this).apply { addView(content) }
        scroll.setBackgroundColor(Color.rgb(28, 31, 36))
        setContentView(scroll)
    }

    private fun detectCity() {
        if (cityBusy) return
        cityBusy = true
        cityStatus.text = "Определяем местоположение…"

        thread {
            var found: String? = null
            var lat: Double? = null
            var lon: Double? = null

            try {
                val manager = getSystemService(LOCATION_SERVICE) as LocationManager
                val providers = manager.getProviders(true)
                var best: Location? = null

                for (provider in providers) {
                    try {
                        val loc = manager.getLastKnownLocation(provider)
                        if (loc != null && (best == null || loc.time > best!!.time)) best = loc
                    } catch (_: SecurityException) {}
                }

                if (best != null) {
                    lat = best!!.latitude
                    lon = best!!.longitude
                    @Suppress("DEPRECATION")
                    val addresses = Geocoder(this, Locale.getDefault()).getFromLocation(lat!!, lon!!, 1)
                    found = addresses?.firstOrNull()?.locality
                        ?: addresses?.firstOrNull()?.subAdminArea
                        ?: addresses?.firstOrNull()?.adminArea
                }
            } catch (_: Exception) {}

            runOnUiThread {
                cityBusy = false
                if (found != null && lat != null && lon != null) {
                    Prefs.get(this).edit()
                        .putString(Prefs.CITY, found)
                        .putString(Prefs.CITY_LAT, lat.toString())
                        .putString(Prefs.CITY_LON, lon.toString())
                        .putBoolean(Prefs.CITY_INITIALIZED, true)
                        .apply()
                    cityInput.setText(found)
                    cityStatus.text = "Определён город: $found"
                    refreshOverlay()
                } else {
                    cityStatus.text = "Не удалось определить город. Введите его вручную."
                    Prefs.get(this).edit().putBoolean(Prefs.CITY_INITIALIZED, true).apply()
                    Toast.makeText(this, "Геолокация недоступна. Выберите город вручную.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun refreshOverlay() {
        if (Settings.canDrawOverlays(this))
            startService(Intent(this, OverlayService::class.java).setAction("UPDATE"))
    }
}
