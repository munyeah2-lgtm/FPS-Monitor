
package com.fpsmonitor.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.*

class MainActivity : Activity() {

    private val navy = Color.rgb(13, 20, 39)
    private val cyan = Color.rgb(0, 220, 255)
    private val white = Color.WHITE

    private lateinit var windowManager: WindowManager
    private var hudView: LinearLayout? = null
    private var hudEnabled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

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
            text = "GAME HUD                         ● OFF"
            textSize = 18f
            setTextColor(white)
            setPadding(12, 25, 12, 25)
            setOnClickListener {
                toggleHud()
                text = if (hudEnabled) {
                    "GAME HUD                         ● ON"
                } else {
                    "GAME HUD                         ● OFF"
                }
            }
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
                id = View.generateViewId()
                text = it
                setTextColor(white)
                buttonTintList =
                    android.content.res.ColorStateList.valueOf(cyan)
            }
            layouts.addView(radio)
        }

        layouts.check(layouts.getChildAt(1).id)
        root.addView(layouts)

        addSlider(root, "HUD SIZE", 50)
        addSlider(root, "TRANSPARENCY", 80)

        listOf(
            "FPS          --",
            "CPU          --",
            "GPU          --",
            "TEMP         --",
            "RAM          --"
        ).forEach {
            val card = TextView(this).apply {
                text = it
                textSize = 19f
                setTextColor(white)
                setPadding(18, 18, 18, 18)
                setBackgroundColor(Color.rgb(25, 36, 61))
            }

            val params = LinearLayout.LayoutParams(-1, -2)
            params.setMargins(0, 8, 0, 8)
            root.addView(card, params)
        }

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun toggleHud() {
        if (hudEnabled) {
            removeHud()
            hudEnabled = false
            return
        }

        if (!android.provider.Settings.canDrawOverlays(this)) {
            val intent = android.content.Intent(
                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                android.net.Uri.parse("package:$packageName")
            )
            startActivity(intent)
            return
        }

        showHud()
        hudEnabled = true
    }

    private fun showHud() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14, 12, 14, 12)
            setBackgroundColor(Color.rgb(25, 36, 61))
        }

        val title = TextView(this).apply {
            text = "FPS MONITOR"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cyan)
            gravity = Gravity.CENTER
        }
        panel.addView(title)

        val stats = TextView(this).apply {
            text = "FPS: --     CPU: --\nGPU: --      TEMP: --\nRAM: --"
            textSize = 14f
            setTextColor(white)
            setPadding(4, 8, 4, 4)
        }
        panel.addView(stats)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 30
            y = 180
        }

        panel.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var touchX = 0f
            private var touchY = 0f

            override fun onTouch(
                view: View,
                event: MotionEvent
            ): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x
                        startY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        params.x = startX +
                            (event.rawX - touchX).toInt()
                        params.y = startY +
                            (event.rawY - touchY).toInt()

                        windowManager.updateViewLayout(panel, params)
                        return true
                    }
                }
                return true
            }
        })

        hudView = panel
        windowManager.addView(panel, params)
    }

    private fun removeHud() {
        hudView?.let {
            if (it.isAttachedToWindow) {
                windowManager.removeView(it)
            }
        }
        hudView = null
    }

    private fun addSlider(
        root: LinearLayout,
        name: String,
        value: Int
    ) {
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

    override fun onDestroy() {
        removeHud()
        super.onDestroy()
    }
}
