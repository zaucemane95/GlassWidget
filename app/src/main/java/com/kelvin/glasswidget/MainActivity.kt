package com.kelvin.glasswidget

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("glass", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(64, 64, 64, 64)
        }
        root.addView(TextView(this).apply {
            text = "1. Activa el acceso a notificaciones para Glass Music.\n" +
                "2. Mantén presionada la pantalla de inicio → Widgets → Glass Music."
            textSize = 17f
        })
        root.addView(Button(this).apply {
            text = "Activar acceso"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        })
        root.addView(TextView(this).apply { text = "\nOpacidad del cristal" })
        root.addView(SeekBar(this).apply {
            max = 255
            progress = prefs.getInt("alpha", 170)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                    prefs.edit().putInt("alpha", value).apply()
                    MusicWidget.render(this@MainActivity)
                }
                override fun onStartTrackingTouch(bar: SeekBar) {}
                override fun onStopTrackingTouch(bar: SeekBar) {}
            })
        }, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)
    }
}
