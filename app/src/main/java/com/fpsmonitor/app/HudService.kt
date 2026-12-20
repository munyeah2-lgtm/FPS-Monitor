
package com.fpsmonitor.app

import android.app.Service
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.content.Context
import kotlin.math.abs

class HudService : Service() {

    companion object {
        const val ACTION_START = "com.fpsmonitor.app.START"
        const val ACTION_UPDATE = "com.fpsmonitor.app.UPDATE"
        const val CHANNEL_ID = "fps_hud_channel"
        const val NOTIFICATION_ID = 1001
    }

    private val navy = Color.rgb(13, 20, 39)
    private val cyan = Color.rgb(0, 220, 255)
    private val white = Color.WHITE
    private val muted = Color.rgb(155, 170, 195)

    private lateinit var windowManager: WindowManager
    private lateinit var params: WindowManager.LayoutParams
    private lateinit var prefs: android.content.SharedPreferences

    private var hudView: LinearLayout? = null
    private var collapsed = false
    private var startX = 0f
    private var startY = 0f
    private var initialX = 0
    private var initialY = 0
    private var moved = false

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = getSharedPreferences("fps_settings", Context.MODE_PRIVATE)
        createNotificationChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        when (intent?.action) {
            ACTION_START -> {
                startForeground(NOTIFICATION_ID, buildNotification())
                prefs.edit().putBoolean("hud_enabled", true).apply()
                showHud()
            }

            ACTION_UPDATE -> {
                if (hudView != null) {
                    showHud()
                }
            }
        }
        return START_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "FPS Monitor HUD",
                NotificationManager.IMPORTANCE_LOW
            )
            channel.description = "Thông báo duy trì HUD nổi"
            val manager =
                getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("FPS Monitor")
                .setContentText("HUD đang hoạt động")
                .setSmallIcon(android.R.drawable.ic_menu_info_details)
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("FPS Monitor")
                .setContentText("HUD đang hoạt động")
                .setSmallIcon(android.R.drawable.ic_menu_info_details)
                .setOngoing(true)
                .build()
        }
    }

    private fun showHud() {
        if (hudView != null) {
            try {
                windowManager.removeView(hudView)
            } catch (_: Exception) {
            }
            hudView = null
        }

        val size = prefs.getInt("size", 50).coerceIn(20, 100)
        val scale = size / 50f
        val transparency =
            prefs.getInt("transparency", 15).coerceIn(0, 100)

        val alpha = ((100 - transparency) * 255 / 100)
        val backgroundColor = Color.argb(alpha, 13, 20, 39)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(7), dp(8), dp(7))
            background = GradientDrawable().apply {
                setColor(backgroundColor)
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), Color.argb(160, 0, 180, 230))
            }
        }

        if (collapsed) {
            val strip = View(this).apply {
                background = GradientDrawable().apply {
                    setColor(cyan)
                    cornerRadius = dp(3).toFloat()
                }
                layoutParams = LinearLayout.LayoutParams(
                    dp(4), dp(48)
                ).apply {
                    gravity = Gravity.CENTER
                }
            }
            root.addView(strip)
        } else {
            val selected = listOf("FPS", "CPU", "GPU", "TEMP", "RAM")
                .filter {
                    prefs.getBoolean("metric_$it", true)
                }

            val layout = prefs.getInt("layout", 0)

            val content = LinearLayout(this).apply {
                orientation = when (layout) {
                    1 -> LinearLayout.HORIZONTAL
                    2 -> LinearLayout.HORIZONTAL
                    else -> LinearLayout.VERTICAL
                }
            }

            selected.forEachIndexed { index, name ->
                val item = createMetric(name, scale)

                if (layout == 2) {
                    val wrapper = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(item)
                    }
                    val lp = LinearLayout.LayoutParams(
                        0, -2, 1f
                    )
                    lp.setMargins(dp(2), dp(2), dp(2), dp(2))

                    if (index % 2 == 0) {
                        val column = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                        }
                        column.addView(wrapper, lp)
                        content.addView(column)
                    } else {
                        val column = content.getChildAt(content.childCount - 1)
                                as? LinearLayout
                        column?.addView(wrapper, lp)
                    }
                } else {
                    val lp = LinearLayout.LayoutParams(
                        if (layout == 1) -2 else -1,
                        -2
                    )
                    lp.setMargins(dp(2), dp(2), dp(2), dp(2))
                    content.addView(item, lp)
                }
            }

            root.addView(content)
        }

        val type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

        params = WindowManager.LayoutParams(
            if (collapsed) dp(20) else -2,
            -2,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("hud_x", dp(12))
            y = prefs.getInt("hud_y", dp(150))
        }

        root.setOnTouchListener { _, event ->
            handleTouch(event)
        }

        hudView = root

        try {
            windowManager.addView(root, params)
        } catch (e: Exception) {
            hudView = null
            stopSelf()
        }
    }

    private fun createMetric(name: String, scale: Float): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(5), dp(5), dp(5))
        }

        val indicator = View(this).apply {
            background = GradientDrawable().apply {
                setColor(cyan)
                cornerRadius = dp(3).toFloat()
            }
        }

        row.addView(
    indicator,
    LinearLayout.LayoutParams(
        dp(3),
        dp((25 * scale).toInt())
    )
)

        val label = TextView(this).apply {
            text = name
            textSize = 10f * scale
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(muted)
            setPadding(dp(6), 0, dp(5), 0)
        }

        row.addView(label)

        val value = TextView(this).apply {
            text = "--"
            textSize = 12f * scale
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(
                when (name) {
                    "FPS", "TEMP" -> cyan
                    else -> white
                }
            )
        }

        row.addView(value)

        return row
    }

    private fun handleTouch(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.rawX
                startY = event.rawY
                initialX = params.x
                initialY = params.y
                moved = false
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - startX
                val dy = event.rawY - startY

                val threshold =
                    ViewConfiguration.get(this).scaledTouchSlop

                if (abs(dx) > threshold || abs(dy) > threshold) {
                    moved = true
                    params.x = initialX + dx.toInt()
                    params.y = initialY + dy.toInt()

                    try {
                        hudView?.let {
                            windowManager.updateViewLayout(it, params)
                        }
                    } catch (_: Exception) {
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                if (moved) {
                    prefs.edit()
                        .putInt("hud_x", params.x)
                        .putInt("hud_y", params.y)
                        .apply()
                } else {
                    collapsed = !collapsed
                    showHud()
                }
                return true
            }
        }
        return true
    }

    override fun onDestroy() {
        try {
            hudView?.let {
                windowManager.removeView(it)
            }
        } catch (_: Exception) {
        }

        hudView = null
        prefs.edit().putBoolean("hud_enabled", false).apply()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

