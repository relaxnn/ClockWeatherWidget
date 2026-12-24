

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

    private lateinit var cityInput: EditText
    private lateinit var cityStatus: TextView
    private var cityBusy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val p = Prefs.get(this)
        val languages = listOf("Русский", "English", "Nederlands", "Deutsch", "Français", "Español", "Українська")
        val languageCodes = listOf("ru", "en", "nl", "de", "fr", "es", "uk")
        val lang = p.getString(Prefs.LANGUAGE, "ru") ?: "ru"

        val strings = when (lang) {
            "en" -> listOf(
                "What to show", "Clock", "Date", "Date format", "Choose date format",
                "Temperature and weather", "Weather city", "Saved city: ",
                "Enter a city, for example London", "Save city", "Enter a city name",
                "Selected city: ", "City saved", "Automatically detect city",
                "Detect city using location", "Position", "Choose position",
                "Size", "Text size: ", "Colors", "Clock color", "Date color",
                "Weather color", "Controls", "Show / update widget", "Hide widget",
                "Weather is shown for the selected city. Location permission is needed for automatic detection. Internet and overlay permission are required.",
                "City not selected", "Detecting location…",
                "Could not detect the city. Enter it manually.",
                "Location unavailable. Choose a city manually.",
                "Detected city: "
            )
            "nl" -> listOf(
                "Weergave", "Klok", "Datum", "Datumformaat", "Kies datumformaat",
                "Temperatuur en weer", "Weerstad", "Opgeslagen stad: ",
                "Voer een stad in, bijvoorbeeld Amsterdam", "Stad opslaan", "Voer een stadsnaam in",
                "Geselecteerde stad: ", "Stad opgeslagen", "Stad automatisch bepalen",
                "Stad bepalen via locatie", "Positie", "Kies positie",
                "Grootte", "Tekstgrootte: ", "Kleuren", "Klokkleur", "Datumkleur",
                "Weerkleur", "Bediening", "Widget tonen / bijwerken", "Widget verbergen",
                "Het weer wordt getoond voor de gekozen stad. Voor automatische detectie is locatietoestemming nodig. Internet en toestemming voor weergave over andere apps zijn vereist.",
                "Geen stad gekozen", "Locatie bepalen…",
                "Stad niet gevonden. Voer deze handmatig in.",
                "Locatie niet beschikbaar. Kies handmatig een stad.",
                "Gevonden stad: "
            )
            "de" -> listOf(
                "Anzeige", "Uhr", "Datum", "Datumsformat", "Datumsformat wählen",
                "Temperatur und Wetter", "Wetterstadt", "Gespeicherte Stadt: ",
                "Stadt eingeben, zum Beispiel Berlin", "Stadt speichern", "Bitte einen Stadtnamen eingeben",
                "Ausgewählte Stadt: ", "Stadt gespeichert", "Stadt automatisch erkennen",
                "Stadt anhand des Standorts erkennen", "Position", "Position wählen",
                "Größe", "Textgröße: ", "Farben", "Uhrfarbe", "Datumsfarbe",
                "Wetterfarbe", "Steuerung", "Widget anzeigen / aktualisieren", "Widget ausblenden",
                "Das Wetter wird für die ausgewählte Stadt angezeigt. Für die automatische Erkennung ist eine Standortberechtigung erforderlich. Internet und die Berechtigung zur Anzeige über anderen Apps werden benötigt.",
                "Keine Stadt ausgewählt", "Standort wird ermittelt…",
                "Stadt konnte nicht erkannt werden. Bitte manuell eingeben.",
                "Standort nicht verfügbar. Bitte Stadt manuell auswählen.",
                "Erkannte Stadt: "
            )
            "fr" -> listOf(
                "Affichage", "Horloge", "Date", "Format de date", "Choisir le format de date",
                "Température et météo", "Ville météo", "Ville enregistrée : ",
                "Entrez une ville, par exemple Paris", "Enregistrer la ville", "Entrez le nom d'une ville",
                "Ville sélectionnée : ", "Ville enregistrée", "Détecter automatiquement la ville",
                "Détecter la ville par localisation", "Position", "Choisir la position",
                "Taille", "Taille du texte : ", "Couleurs", "Couleur de l'horloge", "Couleur de la date",
                "Couleur de la météo", "Commandes", "Afficher / actualiser le widget", "Masquer le widget",
                "La météo est affichée pour la ville sélectionnée. L'autorisation de localisation est nécessaire pour la détection automatique. Internet et l'autorisation de superposition sont requis.",
                "Aucune ville sélectionnée", "Détection de la position…",
                "Ville introuvable. Saisissez-la manuellement.",
                "Localisation indisponible. Choisissez une ville manuellement.",
                "Ville détectée : "
            )
            "es" -> listOf(
                "Mostrar", "Reloj", "Fecha", "Formato de fecha", "Elegir formato de fecha",
                "Temperatura y tiempo", "Ciudad del tiempo", "Ciudad guardada: ",
                "Introduce una ciudad, por ejemplo Madrid", "Guardar ciudad", "Introduce el nombre de la ciudad",
                "Ciudad seleccionada: ", "Ciudad guardada", "Detectar ciudad automáticamente",
                "Detectar ciudad por ubicación", "Posición", "Elegir posición",
                "Tamaño", "Tamaño del texto: ", "Colores", "Color del reloj", "Color de la fecha",
                "Color del tiempo", "Controles", "Mostrar / actualizar widget", "Ocultar widget",
                "El tiempo se muestra para la ciudad seleccionada. Se necesita permiso de ubicación para la detección automática. Se requiere Internet y permiso para mostrarse sobre otras aplicaciones.",
                "Ninguna ciudad seleccionada", "Detectando ubicación…",
                "No se pudo detectar la ciudad. Introdúcela manualmente.",
                "Ubicación no disponible. Elige una ciudad manualmente.",
                "Ciudad detectada: "
            )
            "uk" -> listOf(
                "Що показувати", "Годинник", "Дата", "Формат дати", "Виберіть формат дати",
                "Температура та погода", "Місто для погоди", "Збережене місто: ",
                "Введіть місто, наприклад Київ", "Зберегти місто", "Введіть назву міста",
                "Вибране місто: ", "Місто збережено", "Автоматично визначати місто",
                "Визначити місто за місцезнаходженням", "Розташування", "Виберіть розташування",
                "Розмір", "Розмір тексту: ", "Кольори", "Колір годинника", "Колір дати",
                "Колір погоди", "Керування", "Показати / оновити віджет", "Приховати віджет",
                "Погода показується для вибраного міста. Для автоматичного визначення потрібен дозвіл на місцезнаходження. Потрібен інтернет і дозвіл на показ поверх інших програм.",
                "Місто не вибрано", "Визначаємо місцезнаходження…",
                "Не вдалося визначити місто. Введіть його вручну.",
                "Геолокація недоступна. Виберіть місто вручну.",
                "Визначене місто: "
            )
            else -> listOf(
                "Что показывать", "Часы", "Дата", "Формат даты", "Выберите формат даты",
                "Температура и погода", "Город для погоды", "Сохранённый город: ",
                "Введите город, например Москва", "Сохранить город", "Введите название города",
                "Выбран город: ", "Город сохранён", "Автоматически определять город",
                "Определить город по местоположению", "Расположение", "Выберите положение",
                "Размер", "Размер текста: ", "Цвета", "Цвет часов", "Цвет даты",
                "Цвет погоды", "Управление", "Показать / обновить виджет", "Скрыть виджет",
                "Погода загружается для выбранного города. Для автоматического определения нужно разрешение на местоположение. Нужен интернет и разрешение на отображение поверх других приложений.",
                "Город не выбран", "Определяем местоположение…",
                "Не удалось определить город. Введите его вручную.",
                "Геолокация недоступна. Выберите город вручную.",
                "Определён город: "
            )
        }

        fun s(index: Int) = strings[index]

        val colors = when (lang) {
            "en" -> listOf("White", "Yellow", "Blue", "Green", "Red", "Orange")
            "nl" -> listOf("Wit", "Geel", "Blauw", "Groen", "Rood", "Oranje")
            "de" -> listOf("Weiß", "Gelb", "Blau", "Grün", "Rot", "Orange")
            "fr" -> listOf("Blanc", "Jaune", "Bleu", "Vert", "Rouge", "Orange")
            "es" -> listOf("Blanco", "Amarillo", "Azul", "Verde", "Rojo", "Naranja")
            "uk" -> listOf("Білий", "Жовтий", "Блакитний", "Зелений", "Червоний", "Помаранчевий")
            else -> listOf("Белый", "Жёлтый", "Голубой", "Зелёный", "Красный", "Оранжевый")
        }

        val colorValues = listOf(
            Color.WHITE, Color.YELLOW, Color.CYAN,
            Color.GREEN, Color.RED, 0xFFFF9800.toInt()
        )

        val positions = when (lang) {
            "en" -> listOf("Top left", "Top center", "Top right", "Bottom left", "Bottom center", "Bottom right")
            "nl" -> listOf("Linksboven", "Midden boven", "Rechtsboven", "Linksonder", "Midden onder", "Rechtsonder")
            "de" -> listOf("Oben links", "Oben Mitte", "Oben rechts", "Unten links", "Unten Mitte", "Unten rechts")
            "fr" -> listOf("En haut à gauche", "En haut au centre", "En haut à droite", "En bas à gauche", "En bas au centre", "En bas à droite")
            "es" -> listOf("Arriba izquierda", "Arriba centro", "Arriba derecha", "Abajo izquierda", "Abajo centro", "Abajo derecha")
            "uk" -> listOf("Зліва вгорі", "По центру вгорі", "Справа вгорі", "Зліва внизу", "По центру внизу", "Справа внизу")
            else -> listOf("Слева вверху", "По центру вверху", "Справа вверху", "Слева внизу", "По центру снизу", "Справа внизу")
        }

        val positionValues = listOf(
            "top_left", "top_center", "top_right",
            "bottom_left", "bottom_center", "bottom_right"
        )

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

        fun spinner(
            label: String,
            entries: List<String>,
            selected: Int,
            onPick: (Int) -> Unit
        ) {
            content.addView(TextView(this).apply {
                text = label
                setTextColor(Color.LTGRAY)
            })
            val sp = Spinner(this)
            sp.adapter = ArrayAdapter(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                entries
            )
            sp.setSelection(selected)
            sp.onItemSelectedListener =
                object : android.widget.AdapterView.OnItemSelectedListener {
                    override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
                    override fun onItemSelected(
                        parent: android.widget.AdapterView<*>?,
                        view: android.view.View?,
                        pos: Int,
                        id: Long
                    ) {
                        onPick(pos)
                    }
                }
            content.addView(sp)
        }

        heading("Language / Язык / Taal / Sprache / Langue / Idioma / Мова")
        val currentLanguage = languageCodes.indexOf(lang).coerceAtLeast(0)
        spinner("Выберите язык / Choose language", languages, currentLanguage) {
            val newLanguage = languageCodes[it]
            if (newLanguage != lang) {
                p.edit().putString(Prefs.LANGUAGE, newLanguage).apply()
                refreshOverlay()
                recreate()
            }
        }

        heading(s(0))
        check(s(1), Prefs.CLOCK, true)
        check(s(2), Prefs.DATE, true)

        heading(s(3))
        val dateFormats = listOf(
            "24.12.2026",
            "24 декабря 2026",
            "Четверг, 24 декабря",
            "Четверг, 24 декабря 2026 г.",
            "24-12-2026"
        )
        val savedFormat = p.getInt(Prefs.DATE_FORMAT, 1).coerceIn(0, 4)
        spinner(s(4), dateFormats, savedFormat) {
            p.edit().putInt(Prefs.DATE_FORMAT, it).apply()
            refreshOverlay()
        }

        check(s(5), Prefs.WEATHER, true)

        heading(s(6))
        cityStatus = TextView(this).apply {
            setTextColor(Color.LTGRAY)
            textSize = 14f
            text = s(7) + (p.getString(Prefs.CITY, "")?.ifBlank { s(27) } ?: s(27))
        }
        content.addView(cityStatus)

        cityInput = EditText(this).apply {
            setSingleLine(true)
            hint = s(8)
            setText(p.getString(Prefs.CITY, ""))
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
        }
        content.addView(cityInput)

        content.addView(Button(this).apply {
            text = s(9)
            setOnClickListener {
                val city = cityInput.text.toString().trim()
                if (city.isBlank()) {
                    Toast.makeText(this@MainActivity, s(10), Toast.LENGTH_SHORT).show()
                } else {
                    p.edit()
                        .putString(Prefs.CITY, city)
                        .putBoolean(Prefs.AUTO_CITY, false)
                        .putBoolean(Prefs.CITY_INITIALIZED, true)
                        .remove(Prefs.CITY_LAT)
                        .remove(Prefs.CITY_LON)
                        .apply()
                    cityStatus.text = s(11) + city
                    Toast.makeText(this@MainActivity, s(12), Toast.LENGTH_SHORT).show()
                    refreshOverlay()
                }
            }
        })

        val autoCheck = CheckBox(this).apply {
            text = s(13)
            setTextColor(Color.WHITE)
            isChecked = p.getBoolean(Prefs.AUTO_CITY, true)
        }
        content.addView(autoCheck)

        content.addView(Button(this).apply {
            text = s(14)
            setOnClickListener {
                autoCheck.isChecked = true
                p.edit().putBoolean(Prefs.AUTO_CITY, true).apply()
                detectCity()
            }
        })

        autoCheck.setOnCheckedChangeListener { _, checked ->
            p.edit().putBoolean(Prefs.AUTO_CITY, checked).apply()
            if (checked) detectCity() else refreshOverlay()
        }

        if (p.getBoolean(Prefs.AUTO_CITY, true) &&
            !p.getBoolean(Prefs.CITY_INITIALIZED, false)
        ) {
            detectCity()
        }

        heading(s(15))
        val currentPosition = positionValues
            .indexOf(p.getString(Prefs.POSITION, "top_left"))
            .coerceAtLeast(0)

        spinner(s(16), positions, currentPosition) {
            p.edit().putString(Prefs.POSITION, positionValues[it]).apply()
            refreshOverlay()
        }

        heading(s(17))
        val sizeText = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
        }
        content.addView(sizeText)

        val seek = SeekBar(this).apply {
            max = 68
            progress = (p.getInt(Prefs.SIZE, 28) - 12).coerceIn(0, 68)
        }
        sizeText.text = s(18) + "${seek.progress + 12} sp"

        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val v = progress + 12
                sizeText.text = s(18) + "$v sp"
                p.edit().putInt(Prefs.SIZE, v).apply()
                refreshOverlay()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        content.addView(seek)

        heading(s(19))

        fun colorSpinner(label: String, key: String, default: Int) {
            val currentColor = colorValues.indexOf(p.getInt(key, default)).coerceAtLeast(0)
            spinner(label, colors, currentColor) {
                p.edit().putInt(key, colorValues[it]).apply()
                refreshOverlay()
            }
        }

        colorSpinner(s(20), Prefs.CLOCK_COLOR, Prefs.defaultClockColor)
        colorSpinner(s(21), Prefs.DATE_COLOR, Prefs.defaultDateColor)
        colorSpinner(s(22), Prefs.WEATHER_COLOR, Prefs.defaultWeatherColor)

        heading(s(23))

        content.addView(Button(this).apply {
            text = s(24)
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                } else {
                    refreshOverlay()
                }
            }
        })

        content.addView(Button(this).apply {
            text = s(25)
            setOnClickListener {
                stopService(Intent(this@MainActivity, OverlayService::class.java))
            }
        })

        content.addView(TextView(this).apply {
            text = s(26)
            setTextColor(Color.LTGRAY)
            textSize = 13f
            setPadding(0, 18, 0, 12)
        })

        val scroll = ScrollView(this).apply {
            addView(content)
        }
        scroll.setBackgroundColor(Color.rgb(28, 31, 36))
        setContentView(scroll)
    }

    private fun detectCity() {
        if (cityBusy) return
        cityBusy = true

        val lang = Prefs.get(this).getString(Prefs.LANGUAGE, "ru") ?: "ru"
        val status = when (lang) {
            "en" -> "Detecting location…"
            "nl" -> "Locatie bepalen…"
            "de" -> "Standort wird ermittelt…"
            "fr" -> "Détection de la position…"
            "es" -> "Detectando ubicación…"
            "uk" -> "Визначаємо місцезнаходження…"
            else -> "Определяем местоположение…"
        }
        cityStatus.text = status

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
                        if (loc != null && (best == null || loc.time > best!!.time)) {
                            best = loc
                        }
                    } catch (_: SecurityException) {}
                }

                if (best != null) {
                    lat = best!!.latitude
                    lon = best!!.longitude
                    @Suppress("DEPRECATION")
                    val addresses = Geocoder(this, Locale.getDefault())
                        .getFromLocation(lat!!, lon!!, 1)

                    found = addresses?.firstOrNull()?.locality
                        ?: addresses?.firstOrNull()?.subAdminArea
                        ?: addresses?.firstOrNull()?.adminArea
                }
            } catch (_: Exception) {}

            runOnUiThread {
                cityBusy = false
                val p = Prefs.get(this)

                if (found != null && lat != null && lon != null) {
                    p.edit()
                        .putString(Prefs.CITY, found)
                        .putString(Prefs.CITY_LAT, lat.toString())
                        .putString(Prefs.CITY_LON, lon.toString())
                        .putBoolean(Prefs.CITY_INITIALIZED, true)
                        .apply()

                    cityInput.setText(found)

                    val prefix = when (lang) {
                        "en" -> "Detected city: "
                        "nl" -> "Gevonden stad: "
                        "de" -> "Erkannte Stadt: "
                        "fr" -> "Ville détectée : "
                        "es" -> "Ciudad detectada: "
                        "uk" -> "Визначене місто: "
                        else -> "Определён город: "
                    }
                    cityStatus.text = prefix + found
                    refreshOverlay()
                } else {
                    val message = when (lang) {
                        "en" -> "Could not detect the city. Enter it manually."
                        "nl" -> "Stad niet gevonden. Voer deze handmatig in."
                        "de" -> "Stadt konnte nicht erkannt werden. Bitte manuell eingeben."
                        "fr" -> "Ville introuvable. Saisissez-la manuellement."
                        "es" -> "No se pudo detectar la ciudad. Introdúcela manualmente."
                        "uk" -> "Не вдалося визначити місто. Введіть його вручну."
                        else -> "Не удалось определить город. Введите его вручную."
                    }
                    cityStatus.text = message
                    p.edit().putBoolean(Prefs.CITY_INITIALIZED, true).apply()

                    val toast = when (lang) {
                        "en" -> "Location unavailable. Choose a city manually."
                        "nl" -> "Locatie niet beschikbaar. Kies handmatig een stad."
                        "de" -> "Standort nicht verfügbar. Bitte Stadt manuell auswählen."
                        "fr" -> "Localisation indisponible. Choisissez une ville manuellement."
                        "es" -> "Ubicación no disponible. Elige una ciudad manualmente."
                        "uk" -> "Геолокація недоступна. Виберіть місто вручну."
                        else -> "Геолокация недоступна. Выберите город вручную."
                    }
                    Toast.makeText(this, toast, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun refreshOverlay() {
        if (Settings.canDrawOverlays(this)) {
            startService(
                Intent(this, OverlayService::class.java).setAction("UPDATE")
            )
        }
    }
}
