package ru.kstovo.clockwidget

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.widget.*

class MainActivity : Activity() {
    private val colors = listOf("Белый", "Жёлтый", "Голубой", "Зелёный", "Красный", "Оранжевый")
    private val colorValues = listOf(Color.WHITE, Color.YELLOW, Color.CYAN, Color.GREEN, Color.RED, 0xFFFF9800.toInt())
    private val positions = listOf("Слева вверху", "По центру вверху", "Справа вверху",
        "Слева внизу", "По центру снизу", "Справа внизу")
    private val positionValues = listOf("top_left", "top_center", "top_right",
        "bottom_left", "bottom_center", "bottom_right")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = Prefs.get(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 20, 24, 20)
        }
        fun heading(t: String) {
            content.addView(TextView(this).apply { text=t; textSize=19f; setTextColor(Color.WHITE); setPadding(0,16,0,8) })
        }
        fun check(label: String, key: String, default: Boolean) {
            content.addView(CheckBox(this).apply {
                text=label; textSize=16f; setTextColor(Color.WHITE)
                isChecked=p.getBoolean(key, default)
                setOnCheckedChangeListener { _, checked -> p.edit().putBoolean(key, checked).apply(); refreshOverlay() }
            })
        }
        fun spinner(label: String, entries: List<String>, selected: Int, onPick: (Int) -> Unit) {
            content.addView(TextView(this).apply { text=label; setTextColor(Color.LTGRAY) })
            val sp=Spinner(this)
            sp.adapter=ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, entries)
            sp.setSelection(selected)
            sp.onItemSelectedListener=object: android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, pos: Int, id: Long) { onPick(pos) }
            }
            content.addView(sp)
        }
        heading("Что показывать")
        check("Часы", Prefs.CLOCK, true)
        check("Дата", Prefs.DATE, true)
        check("Температура и погода", Prefs.WEATHER, true)

        heading("Расположение")
        val current=positionValues.indexOf(p.getString(Prefs.POSITION,"top_left")).coerceAtLeast(0)
        spinner("Выберите положение", positions, current) {
            p.edit().putString(Prefs.POSITION,positionValues[it]).apply(); refreshOverlay()
        }

        heading("Размер")
        val sizeText=TextView(this).apply { setTextColor(Color.WHITE); textSize=15f }
        content.addView(sizeText)
        val seek=SeekBar(this).apply { max=68; progress=(p.getInt(Prefs.SIZE,28)-12).coerceIn(0,68) }
        sizeText.text="Размер текста: ${seek.progress+12} sp"
        seek.setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val v=progress+12; sizeText.text="Размер текста: $v sp"
                p.edit().putInt(Prefs.SIZE,v).apply(); refreshOverlay()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        content.addView(seek)

        heading("Цвета")
        fun colorSpinner(label:String,key:String,default:Int) {
            val currentColor=colorValues.indexOf(p.getInt(key,default)).coerceAtLeast(0)
            spinner(label,colors,currentColor) { p.edit().putInt(key,colorValues[it]).apply(); refreshOverlay() }
        }
        colorSpinner("Цвет часов",Prefs.CLOCK_COLOR,Prefs.defaultClockColor)
        colorSpinner("Цвет даты",Prefs.DATE_COLOR,Prefs.defaultDateColor)
        colorSpinner("Цвет погоды",Prefs.WEATHER_COLOR,Prefs.defaultWeatherColor)

        heading("Управление")
        content.addView(Button(this).apply {
            text="Показать / обновить виджет"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity))
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                else refreshOverlay()
            }
        })
        content.addView(Button(this).apply {
            text="Скрыть виджет"
            setOnClickListener { stopService(Intent(this@MainActivity,OverlayService::class.java)) }
        })
        content.addView(TextView(this).apply {
            text="Погода всегда запрашивается для Кстово, но название города на виджете не показывается. Нужен интернет и разрешение Android на отображение поверх других приложений."
            setTextColor(Color.LTGRAY); textSize=13f; setPadding(0,18,0,12)
        })
        val scroll=ScrollView(this).apply { addView(content) }
        scroll.setBackgroundColor(Color.rgb(28,31,36))
        setContentView(scroll)
    }
    private fun refreshOverlay() {
        if (Settings.canDrawOverlays(this))
            startService(Intent(this,OverlayService::class.java).setAction("UPDATE"))
    }
}
