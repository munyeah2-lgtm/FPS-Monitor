
package com.fpsmonitor.app

import android.app.Service
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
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

    private lateinit var metricsReader: DeviceMetricsReader

    private val updateHandler = Handler(Looper.getMainLooper())

    private data class MetricViews(
        val value: TextView,
        val indicator: View
    )

    private val metricViews =
        mutableMapOf<String, MetricViews>()

    private var hudView: LinearLayout? = null
    private var collapsed = false

    private var startX = 0f
    private var startY = 0f
    private var initialX = 0
    private var initialY = 0
    private var moved = false

    private val metricsRunnable = object : Runnable {
        override fun run() {
            if (hudView != null) {
                updateMetricValues()
                updateHandler.postDelayed(this, 1000L)
            }
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    override fun onCreate() {
        super.onCreate()

        windowManager =
            getSystemService(WINDOW_SERVICE) as WindowManager

        prefs = getSharedPreferences(
            "fps_settings",
            Context.MODE_PRIVATE
        )

        metricsReader = DeviceMetricsReader(this)

        createNotificationChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        when (intent?.action) {

            ACTION_START -> {
                startForeground(
                    NOTIFICATION_ID,
                    buildNotification()
                )

                prefs.edit()
                    .putBoolean("hud_enabled", true)
                    .apply()

                showHud()
                startMetricsUpdates()
            }

            ACTION_UPDATE -> {
                showHud()
                updateMetricValues()
            }

            null -> {
                if (prefs.getBoolean("hud_enabled", false)) {
                    startForeground(
                        NOTIFICATION_ID,
                        buildNotification()
                    )

                    showHud()
                    startMetricsUpdates()
                } else {
                    stopSelf()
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

            channel.description =
                "Thông báo duy trì HUD nổi"

            val manager =
                getSystemService(NotificationManager::class.java)

            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {

        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("FPS Monitor")
            .setContentText("HUD đang hoạt động")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setOngoing(true)
            .build()
    }

    private fun startMetricsUpdates() {
        updateHandler.removeCallbacks(metricsRunnable)
        updateHandler.post(metricsRunnable)
    }

    private fun showHud() {

        if (::params.isInitialized && hudView != null) {
            prefs.edit()
                .putInt("hud_x", params.x)
                .putInt("hud_y", params.y)
                .apply()
        }

        hudView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }

        hudView = null
        metricViews.clear()

        val size = prefs.getInt("size", 50)
            .coerceIn(20, 100)

        val scale = size / 50f

        val transparency = prefs.getInt(
            "transparency",
            15
        ).coerceIn(0, 100)

        val alpha = (100 - transparency) * 255 / 100

        val backgroundColor = Color.argb(
            alpha,
            13,
            20,
            39
        )

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(8),
                dp(7),
                dp(8),
                dp(7)
            )

            background = GradientDrawable().apply {
                setColor(backgroundColor)
                cornerRadius = dp(12).toFloat()

                setStroke(
                    dp(1),
                    Color.argb(160, 0, 180, 230)
                )
            }
        }

        if (collapsed) {

            val strip = View(this).apply {

                background = GradientDrawable().apply {
                    setColor(cyan)
                    cornerRadius = dp(3).toFloat()
                }

                layoutParams = LinearLayout.LayoutParams(
                    dp(3),
                    dp(55)
                ).apply {
                    gravity = Gravity.CENTER
                }
            }

            root.addView(strip)

        } else {

            val selectedMetrics = listOf(
                "FPS",
                "CPU",
                "GPU",
                "TEMP",
                "RAM"
            ).filter {
                prefs.getBoolean("metric_$it", true)
            }

            val layout = prefs.getInt(
                "layout",
                0
            ).coerceIn(0, 2)

            when (layout) {

                // BỐ CỤC DỌC
                0 -> {

                    val content = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                    }

                    selectedMetrics.forEach { name ->

                        val item = createMetric(
                            name,
                            scale,
                            false
                        )

                        val lp = LinearLayout.LayoutParams(
                            -1,
                            -2
                        )

                        lp.setMargins(
                            dp(2),
                            dp(2),
                            dp(2),
                            dp(2)
                        )

                        content.addView(item, lp)
                    }

                    root.addView(content)
                }

                // BỐ CỤC NGANG
                1 -> {

                    val content = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }

                    selectedMetrics.forEach { name ->

                        val item = createMetric(
                            name,
                            scale,
                            true
                        )

                        val lp = LinearLayout.LayoutParams(
                            0,
                            -2,
                            1f
                        )

                        lp.setMargins(
                            dp(2),
                            dp(2),
                            dp(2),
                            dp(2)
                        )

                        content.addView(item, lp)
                    }

                    root.addView(content)
                }

                // BỐ CỤC VUÔNG
                2 -> {

                    val content = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                    }

                    selectedMetrics.chunked(2).forEach { rowNames ->

                        val row = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                        }

                        rowNames.forEach { name ->

                            val item = createMetric(
                                name,
                                scale,
                                true
                            )

                            val lp = LinearLayout.LayoutParams(
                                0,
                                -2,
                                1f
                            )

                            lp.setMargins(
                                dp(2),
                                dp(2),
                                dp(2),
                                dp(2)
                            )

                            row.addView(item, lp)
                        }

                        if (rowNames.size == 1) {
                            val empty = View(this)

                            row.addView(
                                empty,
                                LinearLayout.LayoutParams(
                                    0,
                                    dp(1),
                                    1f
                                )
                            )
                        }

                        content.addView(row)
                    }

                    root.addView(content)
                }
            }

            if (selectedMetrics.isEmpty()) {
                val emptyText = TextView(this).apply {
                    text = "Chưa chọn chỉ số"
                    textSize = 11f
                    setTextColor(muted)
                }

                root.addView(emptyText)
            }
        }

        params = WindowManager.LayoutParams(
            if (collapsed) dp(20) else -2,
            -2,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,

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
            updateMetricValues()
        } catch (_: Exception) {
            hudView = null
            stopSelf()
        }
    }

    private fun createMetric(
        name: String,
        scale: Float,
        compact: Boolean
    ): LinearLayout {

        val row = LinearLayout(this).apply {

            orientation = if (compact) {
                LinearLayout.VERTICAL
            } else {
                LinearLayout.HORIZONTAL
            }

            gravity = Gravity.CENTER_VERTICAL

            setPadding(
                dp(4),
                dp(5),
                dp(5),
                dp(5)
            )
        }

        val indicator = View(this).apply {

            background = GradientDrawable().apply {
                setColor(cyan)
                cornerRadius = dp(3).toFloat()
            }
        }

        val indicatorParams =
            if (compact) {
                LinearLayout.LayoutParams(
                    dp(25),
                    dp(3)
                )
            } else {
                LinearLayout.LayoutParams(
                    dp(3),
                    dp((25 * scale).toInt())
                )
            }

        row.addView(
            indicator,
            indicatorParams
        )

        val label = TextView(this).apply {

            text = name
            textSize = 10f * scale
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(muted)

            setPadding(
                if (compact) 0 else dp(6),
                if (compact) dp(3) else 0,
                dp(5),
                0
            )
        }

        row.addView(label)

        val value = TextView(this).apply {

            text = "--"
            textSize = 12f * scale
            typeface = Typeface.DEFAULT_BOLD

            setTextColor(
                when (name) {
                    "FPS", "TEMP", "CPU", "RAM" -> cyan
                    else -> white
                }
            )
        }

        row.addView(value)

        metricViews[name] = MetricViews(
            value = value,
            indicator = indicator
        )

        return row
    }

    private fun updateMetricValues() {

        if (collapsed || metricViews.isEmpty()) {
            return
        }

        val metrics = metricsReader.read()

        // CPU toàn hệ thống
        val cpu = metrics.cpuPercent

        metricViews["CPU"]?.let { views ->

            views.value.text = cpu?.let {
                "$it%"
            } ?: "--"

            views.value.setTextColor(
                cpu?.let { cyan } ?: muted
            )

            setIndicatorColor(
                views.indicator,
                cpu?.let { cyan } ?: muted
            )
        }

        // RAM toàn hệ thống
        val ram = metrics.ramPercent

        metricViews["RAM"]?.let { views ->

            views.value.text = ram?.let {
                "$it%"
            } ?: "--"

            views.value.setTextColor(
                ram?.let { cyan } ?: muted
            )

            setIndicatorColor(
                views.indicator,
                ram?.let { cyan } ?: muted
            )
        }
    }

    private fun setIndicatorColor(
        view: View,
        color: Int
    ) {
        view.background = GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(3).toFloat()
        }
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

                if (
                    abs(dx) > threshold ||
                    abs(dy) > threshold
                ) {

                    moved = true

                    params.x = initialX + dx.toInt()
                    params.y = initialY + dy.toInt()

                    try {
                        hudView?.let {
                            windowManager.updateViewLayout(
                                it,
                                params
                            )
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

            MotionEvent.ACTION_CANCEL -> {
                return true
            }
        }

        return true
    }

    override fun onDestroy() {

        updateHandler.removeCallbacks(metricsRunnable)

        hudView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }

        hudView = null
        metricViews.clear()

        prefs.edit()
            .putBoolean("hud_enabled", false)
            .apply()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
package com.fpsmonitor.app

import android.app.Service
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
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

    private lateinit var metricsReader: DeviceMetricsReader

    private val updateHandler = Handler(Looper.getMainLooper())

    private data class MetricViews(
        val value: TextView,
        val indicator: View
    )

    private val metricViews =
        mutableMapOf<String, MetricViews>()

    private var hudView: LinearLayout? = null
    private var collapsed = false

    private var startX = 0f
    private var startY = 0f
    private var initialX = 0
    private var initialY = 0
    private var moved = false

    private val metricsRunnable = object : Runnable {
        override fun run() {
            if (hudView != null) {
                updateMetricValues()
                updateHandler.postDelayed(this, 1000L)
            }
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    override fun onCreate() {
        super.onCreate()

        windowManager =
            getSystemService(WINDOW_SERVICE) as WindowManager

        prefs = getSharedPreferences(
            "fps_settings",
            Context.MODE_PRIVATE
        )

        metricsReader = DeviceMetricsReader(this)

        createNotificationChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        when (intent?.action) {

            ACTION_START -> {
                startForeground(
                    NOTIFICATION_ID,
                    buildNotification()
                )

                prefs.edit()
                    .putBoolean("hud_enabled", true)
                    .apply()

                showHud()
                startMetricsUpdates()
            }

            ACTION_UPDATE -> {
                showHud()
                updateMetricValues()
            }

            null -> {
                if (prefs.getBoolean("hud_enabled", false)) {
                    startForeground(
                        NOTIFICATION_ID,
                        buildNotification()
                    )

                    showHud()
                    startMetricsUpdates()
                } else {
                    stopSelf()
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

            channel.description =
                "Thông báo duy trì HUD nổi"

            val manager =
                getSystemService(NotificationManager::class.java)

            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {

        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("FPS Monitor")
            .setContentText("HUD đang hoạt động")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setOngoing(true)
            .build()
    }

    private fun startMetricsUpdates() {
        updateHandler.removeCallbacks(metricsRunnable)
        updateHandler.post(metricsRunnable)
    }

    private fun showHud() {

        if (::params.isInitialized && hudView != null) {
            prefs.edit()
                .putInt("hud_x", params.x)
                .putInt("hud_y", params.y)
                .apply()
        }

        hudView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }

        hudView = null
        metricViews.clear()

        val size = prefs.getInt("size", 50)
            .coerceIn(20, 100)

        val scale = size / 50f

        val transparency = prefs.getInt(
            "transparency",
            15
        ).coerceIn(0, 100)

        val alpha = (100 - transparency) * 255 / 100

        val backgroundColor = Color.argb(
            alpha,
            13,
            20,
            39
        )

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(8),
                dp(7),
                dp(8),
                dp(7)
            )

            background = GradientDrawable().apply {
                setColor(backgroundColor)
                cornerRadius = dp(12).toFloat()

                setStroke(
                    dp(1),
                    Color.argb(160, 0, 180, 230)
                )
            }
        }

        if (collapsed) {

            val strip = View(this).apply {

                background = GradientDrawable().apply {
                    setColor(cyan)
                    cornerRadius = dp(3).toFloat()
                }

                layoutParams = LinearLayout.LayoutParams(
                    dp(3),
                    dp(55)
                ).apply {
                    gravity = Gravity.CENTER
                }
            }

            root.addView(strip)

        } else {

            val selectedMetrics = listOf(
                "FPS",
                "CPU",
                "GPU",
                "TEMP",
                "RAM"
            ).filter {
                prefs.getBoolean("metric_$it", true)
            }

            val layout = prefs.getInt(
                "layout",
                0
            ).coerceIn(0, 2)

            when (layout) {

                // BỐ CỤC DỌC
                0 -> {

                    val content = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                    }

                    selectedMetrics.forEach { name ->

                        val item = createMetric(
                            name,
                            scale,
                            false
                        )

                        val lp = LinearLayout.LayoutParams(
                            -1,
                            -2
                        )

                        lp.setMargins(
                            dp(2),
                            dp(2),
                            dp(2),
                            dp(2)
                        )

                        content.addView(item, lp)
                    }

                    root.addView(content)
                }

                // BỐ CỤC NGANG
                1 -> {

                    val content = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }

                    selectedMetrics.forEach { name ->

                        val item = createMetric(
                            name,
                            scale,
                            true
                        )

                        val lp = LinearLayout.LayoutParams(
                            0,
                            -2,
                            1f
                        )

                        lp.setMargins(
                            dp(2),
                            dp(2),
                            dp(2),
                            dp(2)
                        )

                        content.addView(item, lp)
                    }

                    root.addView(content)
                }

                // BỐ CỤC VUÔNG
                2 -> {

                    val content = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                    }

                    selectedMetrics.chunked(2).forEach { rowNames ->

                        val row = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                        }

                        rowNames.forEach { name ->

                            val item = createMetric(
                                name,
                                scale,
                                true
                            )

                            val lp = LinearLayout.LayoutParams(
                                0,
                                -2,
                                1f
                            )

                            lp.setMargins(
                                dp(2),
                                dp(2),
                                dp(2),
                                dp(2)
                            )

                            row.addView(item, lp)
                        }

                        if (rowNames.size == 1) {
                            val empty = View(this)

                            row.addView(
                                empty,
                                LinearLayout.LayoutParams(
                                    0,
                                    dp(1),
                                    1f
                                )
                            )
                        }

                        content.addView(row)
                    }

                    root.addView(content)
                }
            }

            if (selectedMetrics.isEmpty()) {
                val emptyText = TextView(this).apply {
                    text = "Chưa chọn chỉ số"
                    textSize = 11f
                    setTextColor(muted)
                }

                root.addView(emptyText)
            }
        }

        params = WindowManager.LayoutParams(
            if (collapsed) dp(20) else -2,
            -2,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,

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
            updateMetricValues()
        } catch (_: Exception) {
            hudView = null
            stopSelf()
        }
    }

    private fun createMetric(
        name: String,
        scale: Float,
        compact: Boolean
    ): LinearLayout {

        val row = LinearLayout(this).apply {

            orientation = if (compact) {
                LinearLayout.VERTICAL
            } else {
                LinearLayout.HORIZONTAL
            }

            gravity = Gravity.CENTER_VERTICAL

            setPadding(
                dp(4),
                dp(5),
                dp(5),
                dp(5)
            )
        }

        val indicator = View(this).apply {

            background = GradientDrawable().apply {
                setColor(cyan)
                cornerRadius = dp(3).toFloat()
            }
        }

        val indicatorParams =
            if (compact) {
                LinearLayout.LayoutParams(
                    dp(25),
                    dp(3)
                )
            } else {
                LinearLayout.LayoutParams(
                    dp(3),
                    dp((25 * scale).toInt())
                )
            }

        row.addView(
            indicator,
            indicatorParams
        )

        val label = TextView(this).apply {

            text = name
            textSize = 10f * scale
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(muted)

            setPadding(
                if (compact) 0 else dp(6),
                if (compact) dp(3) else 0,
                dp(5),
                0
            )
        }

        row.addView(label)

        val value = TextView(this).apply {

            text = "--"
            textSize = 12f * scale
            typeface = Typeface.DEFAULT_BOLD

            setTextColor(
                when (name) {
                    "FPS", "TEMP", "CPU", "RAM" -> cyan
                    else -> white
                }
            )
        }

        row.addView(value)

        metricViews[name] = MetricViews(
            value = value,
            indicator = indicator
        )

        return row
    }

    private fun updateMetricValues() {

        if (collapsed || metricViews.isEmpty()) {
            return
        }

        val metrics = metricsReader.read()

        // CPU toàn hệ thống
        val cpu = metrics.cpuPercent

        metricViews["CPU"]?.let { views ->

            views.value.text = cpu?.let {
                "$it%"
            } ?: "--"

            views.value.setTextColor(
                cpu?.let { cyan } ?: muted
            )

            setIndicatorColor(
                views.indicator,
                cpu?.let { cyan } ?: muted
            )
        }

        // RAM toàn hệ thống
        val ram = metrics.ramPercent

        metricViews["RAM"]?.let { views ->

            views.value.text = ram?.let {
                "$it%"
            } ?: "--"

            views.value.setTextColor(
                ram?.let { cyan } ?: muted
            )

            setIndicatorColor(
                views.indicator,
                ram?.let { cyan } ?: muted
            )
        }
    }

    private fun setIndicatorColor(
        view: View,
        color: Int
    ) {
        view.background = GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(3).toFloat()
        }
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

                if (
                    abs(dx) > threshold ||
                    abs(dy) > threshold
                ) {

                    moved = true

                    params.x = initialX + dx.toInt()
                    params.y = initialY + dy.toInt()

                    try {
                        hudView?.let {
                            windowManager.updateViewLayout(
                                it,
                                params
                            )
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

            MotionEvent.ACTION_CANCEL -> {
                return true
            }
        }

        return true
    }

    override fun onDestroy() {

        updateHandler.removeCallbacks(metricsRunnable)

        hudView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }

        hudView = null
        metricViews.clear()

        prefs.edit()
            .putBoolean("hud_enabled", false)
            .apply()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
