package com.fpsmonitor.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.*

class MainActivity : Activity() {

    private val navy = Color.rgb(10, 16, 32)
    private val panel = Color.rgb(20, 30, 52)
    private val cardColor = Color.rgb(27, 40, 66)
    private val cyan = Color.rgb(0, 220, 255)
    private val white = Color.WHITE
    private val muted = Color.rgb(145, 162, 190)

    private lateinit var wm: WindowManager
    private var hudView: LinearLayout? = null
    private var hudParams: WindowManager.LayoutParams? = null

    private var hudEnabled = false
    private var hudLayout = "Ngang"
    private var hudSize = 50
    private var hudTransparency = 80

    private val metrics = linkedMapOf(
        "FPS" to true,
        "CPU" to true,
        "GPU" to true,
        "TEMP" to true,
        "RAM" to true
    )

    private lateinit var hudStatus: TextView
    private lateinit var sizeLabel: TextView
    private lateinit var transparencyLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        buildMenu()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun background(color: Int, radius: Int = 16): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun text(
        value: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }
    }

    private fun sectionTitle(value: String): TextView {
        return text(value, 14f, cyan, true).apply {
            setPadding(0, dp(12), 0, dp(10))
        }
    }

    private fun buildMenu() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(24))
            setBackgroundColor(navy)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }

        heading.addView(text("🎮 FPS MONITOR", 23f, cyan, true))
        heading.addView(
            text("GAMING PERFORMANCE HUD", 10f, muted, true)
        )

        val ready = text("● READY", 12f, cyan, true).apply {
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = background(cardColor, 20)
        }

        header.addView(heading)
        header.addView(ready)
        root.addView(header)

        root.addView(sectionTitle("GAME HUD"))

        val hudCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = background(panel)
        }

        val hudInfo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }

        hudInfo.addView(text("Floating HUD", 17f, white, true))
        hudInfo.addView(text("Hiển thị thông số trên màn hình game", 11f, muted))

        hudStatus = text("● OFF", 13f, muted, true).apply {
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = background(cardColor, 20)
        }

        hudCard.addView(hudInfo)
        hudCard.addView(hudStatus)

        hudCard.setOnClickListener {
            toggleHud()
        }

        root.addView(hudCard)

        root.addView(sectionTitle("HUD LAYOUT"))

        val layoutGroup = RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = background(panel)
        }

        val layoutIds = mutableMapOf<String, Int>()

        listOf("Dọc", "Ngang", "Vuông").forEach { name ->
            val radio = RadioButton(this).apply {
                id = View.generateViewId()
                text = name
                textSize = 13f
                setTextColor(white)
                buttonTintList =
                    android.content.res.ColorStateList.valueOf(cyan)
                layoutParams = RadioGroup.LayoutParams(0, -2, 1f)
            }
            layoutIds[name] = radio.id
            layoutGroup.addView(radio)
        }

        layoutGroup.check(layoutIds["Ngang"]!!)
        layoutGroup.setOnCheckedChangeListener { _, checkedId ->
            hudLayout = layoutIds.entries
                .firstOrNull { it.value == checkedId }?.key ?: "Ngang"

            hudLayout = when (hudLayout) {
                "Dọc" -> "Dọc"
                "Vuông" -> "Vuông"
                else -> "Ngang"
            }

            refreshHud()
        }

        root.addView(layoutGroup)

        root.addView(sectionTitle("HUD SIZE"))

        sizeLabel = text("Kích thước: $hudSize%", 13f, white)
        root.addView(sizeLabel)

        val sizeSlider = SeekBar(this).apply {
            max = 100
            progress = hudSize
            progressTintList =
                android.content.res.ColorStateList.valueOf(cyan)
            thumbTintList =
                android.content.res.ColorStateList.valueOf(cyan)
        }

        sizeSlider.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    hudSize = progress.coerceAtLeast(20)
                    sizeLabel.text = "Kích thước: $hudSize%"
                    refreshHud()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            }
        )

        root.addView(sizeSlider)

        root.addView(sectionTitle("TRANSPARENCY"))

        transparencyLabel =
            text("Độ trong suốt: $hudTransparency%", 13f, white)
        root.addView(transparencyLabel)

        val transparencySlider = SeekBar(this).apply {
            max = 100
            progress = hudTransparency
            progressTintList =
                android.content.res.ColorStateList.valueOf(cyan)
            thumbTintList =
                android.content.res.ColorStateList.valueOf(cyan)
        }

        transparencySlider.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    hudTransparency = progress
                    transparencyLabel.text =
                        "Độ trong suốt: $hudTransparency%"
                    refreshHud()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            }
        )

        root.addView(transparencySlider)

        root.addView(sectionTitle("PERFORMANCE METRICS"))

        val metricNames = listOf(
            "FPS" to "Tốc độ khung hình",
            "CPU" to "Bộ xử lý",
            "GPU" to "Đồ họa",
            "TEMP" to "Nhiệt độ",
            "RAM" to "Bộ nhớ"
        )

        val metricGrid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        metricNames.chunked(2).forEach { pair ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            pair.forEach { (key, description) ->
                val metricCard = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(14), dp(14), dp(10), dp(14))
                    background = background(cardColor)
                    layoutParams = LinearLayout.LayoutParams(
                        0, dp(82), 1f
                    ).apply {
                        setMargins(dp(4), dp(4), dp(4), dp(4))
                    }
                }

                metricCard.addView(text(key, 17f, cyan, true))
                metricCard.addView(text("--", 19f, white, true))
                metricCard.addView(text(description, 10f, muted))

                row.addView(metricCard)
            }

            if (pair.size == 1) {
                row.addView(View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, dp(82), 1f)
                })
            }

            metricGrid.addView(row)
        }

        root.addView(metricGrid)

        root.addView(sectionTitle("HUD OPTIONS"))

        metrics.forEach { (key, enabled) ->
            val check = CheckBox(this).apply {
                text = "Hiển thị $key"
                textSize = 13f
                setTextColor(white)
                buttonTintList =
                    android.content.res.ColorStateList.valueOf(cyan)
                isChecked = enabled
            }

            check.setOnCheckedChangeListener { _, checked ->
                metrics[key] = checked
                refreshHud()
            }

            root.addView(check)
        }

        root.addView(
            text(
                "Lưu ý: FPS và GPU của game khác có thể không đọc được bằng Android API thông thường.",
                11f,
                muted
            ).apply {
                setPadding(dp(4), dp(18), dp(4), dp(4))
            }
        )

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun toggleHud() {
        if (hudEnabled) {
            removeHud()
            hudEnabled = false
            updateStatus()
            return
        }

        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            Toast.makeText(
                this,
                "Hãy cấp quyền hiển thị trên ứng dụng khác",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        showHud()
        hudEnabled = true
        updateStatus()
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun updateStatus() {
        if (::hudStatus.isInitialized) {
            hudStatus.text = if (hudEnabled) "● ON" else "● OFF"
            hudStatus.setTextColor(if (hudEnabled) cyan else muted)
        }
    }

    private fun showHud() {
        if (!Settings.canDrawOverlays(this)) return

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(20)
            y = dp(150)
        }

        hudParams = params
        hudView = createHud()
        hudView?.let {
            try {
                wm.addView(it, params)
            } catch (e: Exception) {
                hudView = null
                hudEnabled = false
                updateStatus()
            }
        }
    }

    private fun createHud(): LinearLayout {
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = background(
                Color.argb(
                    (hudTransparency * 2.25).toInt().coerceIn(0, 255),
                    15, 25, 45
                ),
                14
            )
        }

        outer.addView(
            text("FPS MONITOR  ●", 12f, cyan, true).apply {
                gravity = Gravity.CENTER
            }
        )

        val selected = metrics.filterValues { it }.keys.toList()

        val values = if (selected.isEmpty()) listOf("Không có mục") else selected

        val content = LinearLayout(this).apply {
            orientation = when (hudLayout) {
                "Dọc" -> LinearLayout.VERTICAL
                else -> LinearLayout.HORIZONTAL
            }
        }

        val groups = when (hudLayout) {
            "Dọc" -> values.map { listOf(it) }
            "Vuông" -> values.chunked(2)
            else -> listOf(values)
        }

        groups.forEach { group ->
            val row = LinearLayout(this).apply {
                orientation = if (hudLayout == "Vuông")
                    LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
                gravity = Gravity.CENTER
            }

            group.forEach { name ->
                val item = text(
                    if (name == "Không có mục") name else "$name: --",
                    (12f * hudSize / 50f).coerceIn(9f, 20f),
                    white,
                    true
                ).apply {
                    setPadding(dp(7), dp(5), dp(7), dp(5))
                    gravity = Gravity.CENTER
                }
                row.addView(item)
            }

            content.addView(row)
        }

        outer.addView(content)

        outer.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var touchX = 0f
            private var touchY = 0f

            override fun onTouch(view: View, event: MotionEvent): Boolean {
                val params = hudParams ?: return false

                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x
                        startY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        params.x = startX + (event.rawX - touchX).toInt()
                        params.y = startY + (event.rawY - touchY).toInt()

                        try {
                            wm.updateViewLayout(outer, params)
                        } catch (_: Exception) {
                        }
                        return true
                    }
                }
                return true
            }
        })

        return outer
    }

    private fun refreshHud() {
        if (!hudEnabled || hudView == null) return

        val old = hudView
        val params = hudParams ?: return

        try {
            wm.removeView(old)
            hudView = createHud()
            wm.addView(hudView, params)
        } catch (_: Exception) {
            hudView = null
            hudEnabled = false
            updateStatus()
        }
    }

    private fun removeHud() {
        hudView?.let {
            try {
                wm.removeView(it)
            } catch (_: Exception) {
            }
        }

        hudView = null
        hudParams = null
    }

    override fun onDestroy() {
        removeHud()
        super.onDestroy()
    }
}
