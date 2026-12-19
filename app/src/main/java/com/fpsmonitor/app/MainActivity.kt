package com.fpsmonitor.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {

    private val navy = Color.rgb(13, 20, 39)
    private val cyan = Color.rgb(0, 220, 255)
    private val white = Color.WHITE

    override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    if (!android.provider.Settings.canDrawOverlays(this)) {
        val intent = android.content.Intent(
            android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            android.net.Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 25, 20, 20)
            setBackgroundColor(navy)
        }

        val title = TextView(this).apply {
            text = "🎮 FPS Monitor       ● READY"
            textSize = 22f
            setTextColor(cyan)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        root.addView(title)

        val hud = TextView(this).apply {
            text = "GAME HUD                         ● ON"
            textSize = 18f
            setTextColor(white)
            setPadding(12, 25, 12, 25)
        }
        root.addView(hud)

        val layoutTitle = TextView(this).apply {
            text = "HUD LAYOUT"
            textSize = 16f
            setTextColor(cyan)
        }
        root.addView(layoutTitle)

        val layouts = RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
        }

        listOf("Dọc", "Ngang", "Vuông").forEach {
            val radio = RadioButton(this).apply {
                text = it
                setTextColor(white)
                buttonTintList = android.content.res.ColorStateList.valueOf(cyan)
            }
            layouts.addView(radio)
        }
        layouts.check(layouts.getChildAt(1).id)
        root.addView(layouts)

        addSlider(root, "HUD SIZE", 50)
        addSlider(root, "TRANSPARENCY", 80)

        val metrics = listOf(
            "FPS          --",
            "CPU          --",
            "GPU          --",
            "TEMP         --",
            "RAM          --"
        )

        metrics.forEach {
            val card = TextView(this).apply {
                text = it
                textSize = 19f
                setTextColor(white)
                setPadding(18, 18, 18, 18)
                setBackgroundColor(Color.rgb(25, 36, 61))
            }
            val params = LinearLayout.LayoutParams(
                -1, -2
            )
            params.setMargins(0, 8, 0, 8)
            root.addView(card, params)
        }

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun addSlider(root: LinearLayout, name: String, value: Int) {
        val label = TextView(this).apply {
            text = "$name: $value%"
            textSize = 15f
            setTextColor(white)
        }
        root.addView(label)

        val seek = SeekBar(this).apply {
            progress = value
            progressTintList =
                android.content.res.ColorStateList.valueOf(cyan)
            thumbTintList =
                android.content.res.ColorStateList.valueOf(cyan)
        }
        root.addView(seek)
    }
}
