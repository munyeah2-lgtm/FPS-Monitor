
package com.fpsmonitor.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*

class GameSelectionActivity : Activity() {

    private val prefs by lazy {
        getSharedPreferences("fps_settings", Context.MODE_PRIVATE)
    }

    private val navy = Color.rgb(13, 20, 39)
    private val card = Color.rgb(23, 33, 57)
    private val cyan = Color.rgb(0, 220, 255)
    private val white = Color.WHITE
    private val muted = Color.rgb(155, 170, 195)

    private lateinit var adapter: GameAdapter
    private lateinit var countText: TextView

    private val allApps = mutableListOf<AppItem>()
    private val selectedApps = mutableSetOf<String>()

    data class AppItem(
        val name: String,
        val packageName: String,
        val icon: android.graphics.drawable.Drawable
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        selectedApps.addAll(
            prefs.getStringSet("selected_games", emptySet()) ?: emptySet()
        )

        loadApps()
        buildScreen()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun bg(color: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun loadApps() {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val pm = packageManager

        @Suppress("DEPRECATION")
        val results = pm.queryIntentActivities(intent, 0)

        results.forEach { info ->
            try {
                val packageName = info.activityInfo.packageName

                if (packageName == packageName()) return@forEach

                val item = AppItem(
                    name = info.loadLabel(pm).toString(),
                    packageName = packageName,
                    icon = info.loadIcon(pm)
                )

                if (allApps.none { it.packageName == item.packageName }) {
                    allApps.add(item)
                }
            } catch (_: Exception) {
            }
        }

        allApps.sortBy { it.name.lowercase() }
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(16))
            setBackgroundColor(navy)
        }

        setContentView(root)

        val header = TextView(this).apply {
            text = "CHỌN GAME CỦA BẠN"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cyan)
        }
        root.addView(header)

        val subtitle = TextView(this).apply {
            text = "Chọn những game muốn tự động hiển thị HUD"
            textSize = 13f
            setTextColor(muted)
            setPadding(0, dp(6), 0, dp(18))
        }
        root.addView(subtitle)

        val search = EditText(this).apply {
            hint = "Tìm kiếm ứng dụng..."
            textSize = 15f
            setTextColor(white)
            setHintTextColor(muted)
            singleLine = true
            setPadding(dp(14), 0, dp(14), 0)
            background = bg(card, 14)
        }

        root.addView(
            search,
            LinearLayout.LayoutParams(-1, dp(50)).apply {
                bottomMargin = dp(16)
            }
        )

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val label = TextView(this).apply {
            text = "ỨNG DỤNG ĐÃ CÀI ĐẶT"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(muted)
        }

        countText = TextView(this).apply {
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cyan)
            gravity = Gravity.END
        }

        topRow.addView(
            label,
            LinearLayout.LayoutParams(0, -2, 1f)
        )
        topRow.addView(countText)

        root.addView(
            topRow,
            LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(12)
            }
        )

        adapter = GameAdapter()

        val list = ListView(this).apply {
            this.adapter = this@GameSelectionActivity.adapter
            divider = null
            dividerHeight = dp(7)
            selector = android.graphics.drawable.ColorDrawable(
                Color.TRANSPARENT
            )
            setBackgroundColor(navy)
            isVerticalScrollBarEnabled = true
        }

        root.addView(
            list,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?, start: Int, count: Int, after: Int
            ) {}

            override fun onTextChanged(
                s: CharSequence?, start: Int,
                before: Int, count: Int
            ) {
                adapter.filterText = s?.toString().orEmpty()
                adapter.notifyDataSetChanged()
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, 0)
        }

        val finishButton = Button(this).apply {
            text = "HOÀN TẤT"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(navy)
            background = bg(cyan, 14)
            setOnClickListener {
                prefs.edit()
                    .putStringSet(
                        "selected_games",
                        selectedApps.toSet()
                    )
                    .apply()

                finish()
            }
        }

        footer.addView(
            finishButton,
            LinearLayout.LayoutParams(-1, dp(52))
        )

        root.addView(footer)

        updateCount()
    }

    private fun updateCount() {
        if (::countText.isInitialized) {
            countText.text = "ĐÃ CHỌN ${selectedApps.size}"
        }
    }

    private inner class GameAdapter : BaseAdapter() {

        var filterText = ""

        private val filteredApps: List<AppItem>
            get() = allApps.filter {
                it.name.contains(filterText, ignoreCase = true)
            }

        override fun getCount(): Int = filteredApps.size

        override fun getItem(position: Int): AppItem =
            filteredApps[position]

        override fun getItemId(position: Int): Long =
            position.toLong()

        override fun getView(
            position: Int,
            convertView: View?,
            parent: ViewGroup
        ): View {
            val item = getItem(position)

            val row = LinearLayout(this@GameSelectionActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(8), dp(12), dp(8))
                background = bg(card, 14)
            }

            val icon = ImageView(this@GameSelectionActivity).apply {
                setImageDrawable(item.icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }

            row.addView(
                icon,
                LinearLayout.LayoutParams(dp(38), dp(38))
            )

            val name = TextView(this@GameSelectionActivity).apply {
                text = item.name
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(white)
                gravity = Gravity.CENTER_VERTICAL
                maxLines = 2
                setPadding(dp(12), 0, dp(6), 0)
            }

            row.addView(
                name,
                LinearLayout.LayoutParams(0, -1, 1f)
            )

            val check = CheckBox(this@GameSelectionActivity).apply {
                buttonTintList =
                    android.content.res.ColorStateList(
                        arrayOf(
                            intArrayOf(android.R.attr.state_checked),
                            intArrayOf()
                        ),
                        intArrayOf(cyan, muted)
                    )

                isChecked = selectedApps.contains(item.packageName)

                setOnCheckedChangeListener { _, checked ->
                    if (checked) {
                        selectedApps.add(item.packageName)
                    } else {
                        selectedApps.remove(item.packageName)
                    }

                    updateCount()
                }
            }

            row.addView(check)

            return row
        }
    }
}
