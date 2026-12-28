
package com.fpsmonitor.app

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import android.content.Context
import android.content.pm.PackageManager

class MainActivity : Activity() {

    private val prefs by lazy {
        getSharedPreferences("fps_settings", Context.MODE_PRIVATE)
    }

    private val navy = Color.rgb(13, 20, 39)
    private val card = Color.rgb(23, 33, 57)
    private val cyan = Color.rgb(0, 220, 255)
    private val white = Color.WHITE
    private val muted = Color.rgb(155, 170, 195)

    private lateinit var statusText: TextView
    private lateinit var hudButton: Button
    private lateinit var layoutGroup: RadioGroup
    private lateinit var sizeSeek: SeekBar
    private lateinit var transparencySeek: SeekBar
    private lateinit var gameCountText: TextView

    private val metricNames = listOf("FPS", "CPU", "GPU", "TEMP", "RAM")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
        if (::gameCountText.isInitialized) {
            updateGameCount()
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun background(color: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun buildScreen() {
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(navy)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(24))
        }

        scroll.addView(root)
        setContentView(scroll)

        val header = TextView(this).apply {
            text = "🎮  FPS MONITOR"
            textSize = 25f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cyan)
            gravity = Gravity.CENTER_VERTICAL
        }
        root.addView(header)

        val subtitle = TextView(this).apply {
            text = "THEO DÕI HIỆU SUẤT GAME"
            textSize = 11f
            setTextColor(muted)
            setPadding(0, dp(5), 0, dp(20))
        }
        root.addView(subtitle)

        val statusCard = makeCard()
        root.addView(statusCard)

        statusText = TextView(this).apply {
            textSize = 15f
            setTextColor(white)
            typeface = Typeface.DEFAULT_BOLD
        }
        statusCard.addView(statusText)

        hudButton = Button(this).apply {
            text = "BẬT HUD"
            setTextColor(navy)
            setBackgroundColor(cyan)
            setOnClickListener { toggleHud() }
        }
        statusCard.addView(hudButton)

        // BỐ CỤC HUD
        addSectionTitle(root, "BỐ CỤC HUD")

        val layoutCard = makeCard()
        root.addView(layoutCard)

        layoutGroup = RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
        }

        val layouts = listOf("Dọc", "Ngang", "Vuông")
        layouts.forEachIndexed { index, name ->
            val radio = RadioButton(this).apply {
                text = name
                textSize = 14f
                setTextColor(white)
                id = View.generateViewId()
                tag = index
            }
            layoutGroup.addView(radio)
        }

        layoutCard.addView(layoutGroup)

        val savedLayout = prefs.getInt("layout", 0).coerceIn(0, 2)
        layoutGroup.check(layoutGroup.getChildAt(savedLayout).id)

        layoutGroup.setOnCheckedChangeListener { group, checkedId ->
            val selected = group.findViewById<RadioButton>(checkedId)
            val index = selected?.tag as? Int ?: 0
            prefs.edit().putInt("layout", index).apply()
            updateService()
        }

        // KÍCH THƯỚC HUD
        addSectionTitle(root, "KÍCH THƯỚC HUD")

        val sizeCard = makeCard()
        root.addView(sizeCard)

        sizeSeek = addSeekBar(
            sizeCard,
            "Kích thước",
            20,
            100,
            prefs.getInt("size", 50)
        ) {
            prefs.edit().putInt("size", it).apply()
            updateService()
        }

        // ĐỘ TRONG SUỐT
        addSectionTitle(root, "ĐỘ TRONG SUỐT")

        val transparencyCard = makeCard()
        root.addView(transparencyCard)

        transparencySeek = addSeekBar(
            transparencyCard,
            "Độ trong suốt",
            0,
            100,
            prefs.getInt("transparency", 15)
        ) {
            prefs.edit().putInt("transparency", it).apply()
            updateService()
        }

        // HIỂN THỊ CHỈ SỐ
        addSectionTitle(root, "HIỂN THỊ CHỈ SỐ")

        val metricsCard = makeCard()
        root.addView(metricsCard)

        metricNames.forEach { name ->
            val check = CheckBox(this).apply {
                text = name
                textSize = 15f
                setTextColor(white)
                isChecked = prefs.getBoolean("metric_$name", true)

                setOnCheckedChangeListener { _, checked ->
                    prefs.edit().putBoolean("metric_$name", checked).apply()
                    updateService()
                }
            }
            metricsCard.addView(check)
        }

        // QUẢN LÝ GAME
        addSectionTitle(root, "QUẢN LÝ GAME")

        val gameCard = makeCard()
        root.addView(gameCard)

        val gameDescription = TextView(this).apply {
            text = "Chọn những ứng dụng mà bạn muốn FPS Monitor tự động nhận diện là game."
            textSize = 13f
            setTextColor(muted)
        }
        gameCard.addView(gameDescription)

        gameCountText = TextView(this).apply {
            textSize = 14f
            setTextColor(cyan)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(12), 0, dp(8))
        }
        gameCard.addView(gameCountText)

        val chooseGameButton = Button(this).apply {
            text = "CHỌN ỨNG DỤNG"
            setTextColor(navy)
            setBackgroundColor(cyan)
            setOnClickListener {
                showInstalledApps()
            }
        }
        gameCard.addView(chooseGameButton)

        updateGameCount()

        // HƯỚNG DẪN
        addSectionTitle(root, "HƯỚNG DẪN")

        val help = TextView(this).apply {
            text = "• Bật quyền hiển thị trên ứng dụng khác.\n" +
                    "• Bật HUD để hiển thị cửa sổ nổi.\n" +
                    "• Chạm HUD để thu gọn hoặc mở rộng.\n" +
                    "• Giữ và kéo HUD để thay đổi vị trí.\n" +
                    "• HUD tiếp tục hoạt động khi bạn chuyển sang game."
            textSize = 13f
            setTextColor(muted)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = this@MainActivity.background(card, 14)
        }
        root.addView(help)
    }

    private fun showInstalledApps() {
        val pm = packageManager

        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val apps = try {
            pm.queryIntentActivities(intent, 0)
                .mapNotNull { resolveInfo ->
                    val packageName =
                        resolveInfo.activityInfo?.packageName ?: return@mapNotNull null

                    if (packageName == this.packageName) {
                        return@mapNotNull null
                    }

                    val appName = resolveInfo.loadLabel(pm).toString()

                    InstalledApp(
                        packageName = packageName,
                        appName = appName,
                        icon = resolveInfo.loadIcon(pm),
                        isGame = prefs.getBoolean("game_$packageName", false)
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.appName.lowercase() }
                .toMutableList()
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Không thể tải danh sách ứng dụng.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (apps.isEmpty()) {
            Toast.makeText(
                this,
                "Không tìm thấy ứng dụng nào.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val adapter = InstalledAppsAdapter(
            this,
            apps
        ) { app, checked ->
            prefs.edit()
                .putBoolean("game_${app.packageName}", checked)
                .apply()

            updateGameCount()
        }

        val listView = ListView(this).apply {
            this.adapter = adapter
            divider = null
            setBackgroundColor(navy)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("CHỌN GAME CỦA BẠN")
            .setView(listView)
            .setPositiveButton("HOÀN TẤT", null)
            .create()

        dialog.show()

        dialog.window?.setBackgroundDrawable(
            background(navy, 18)
        )

        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.92f).toInt(),
            dp(520)
        )
    }

    private fun updateGameCount() {
        if (!::gameCountText.isInitialized) return

        val count = prefs.all.count { entry ->
            entry.key.startsWith("game_") && entry.value == true
        }

        gameCountText.text = "Đã chọn $count ứng dụng làm game"
    }

    private fun makeCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(13), dp(15), dp(13))
            background = this@MainActivity.background(card, 16)

            val params = LinearLayout.LayoutParams(-1, -2)
            params.bottomMargin = dp(12)
            layoutParams = params
        }
    }

    private fun addSectionTitle(root: LinearLayout, title: String) {
        val text = TextView(this).apply {
            this.text = title
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cyan)
            setPadding(dp(2), dp(12), 0, dp(9))
        }
        root.addView(text)
    }

    private fun addSeekBar(
        parent: LinearLayout,
        title: String,
        min: Int,
        max: Int,
        initial: Int,
        changed: (Int) -> Unit
    ): SeekBar {
        val label = TextView(this).apply {
            text = "$title: $initial%"
            textSize = 14f
            setTextColor(white)
        }
        parent.addView(label)

        val seek = SeekBar(this).apply {
            this.max = max - min
            progress = (initial - min).coerceIn(0, max - min)
            progressTintList =
                android.content.res.ColorStateList.valueOf(cyan)
            thumbTintList =
                android.content.res.ColorStateList.valueOf(cyan)
        }
        parent.addView(seek)

        seek.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    bar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    val value = progress + min
                    label.text = "$title: $value%"
                    if (fromUser) changed(value)
                }

                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {}
            }
        )
        return seek
    }

    private fun toggleHud() {
        val enabled = prefs.getBoolean("hud_enabled", false)

        if (enabled) {
            stopService(Intent(this, HudService::class.java))
            prefs.edit().putBoolean("hud_enabled", false).apply()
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
                "Hãy cấp quyền hiển thị trên ứng dụng khác rồi bật HUD.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        prefs.edit().putBoolean("hud_enabled", true).apply()

        val intent = Intent(this, HudService::class.java).apply {
            action = HudService.ACTION_START
        }

        try {
            startForegroundService(intent)
        } catch (e: Exception) {
            prefs.edit().putBoolean("hud_enabled", false).apply()
            Toast.makeText(
                this,
                "Không thể bật HUD: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }

        updateStatus()
    }

    private fun updateService() {
        if (!prefs.getBoolean("hud_enabled", false)) return

        val intent = Intent(this, HudService::class.java).apply {
            action = HudService.ACTION_UPDATE
        }
        startService(intent)
    }

    private fun updateStatus() {
        if (!::statusText.isInitialized) return

        val enabled = prefs.getBoolean("hud_enabled", false)

        statusText.text = if (enabled) {
            "● HUD ĐANG BẬT"
        } else {
            "○ HUD ĐANG TẮT"
        }

        hudButton.text = if (enabled) "TẮT HUD" else "BẬT HUD"
    }
}
