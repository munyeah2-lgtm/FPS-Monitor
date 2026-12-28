package com.fpsmonitor.app

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

data class InstalledApp(
    val packageName: String,
    val appName: String,
    val icon: android.graphics.drawable.Drawable,
    var isGame: Boolean
)

class InstalledAppsAdapter(
    private val context: Context,
    private val apps: MutableList<InstalledApp>,
    private val onGameChanged: (InstalledApp, Boolean) -> Unit
) : BaseAdapter() {

    override fun getCount(): Int = apps.size

    override fun getItem(position: Int): InstalledApp = apps[position]

    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(
        position: Int,
        convertView: View?,
        parent: ViewGroup?
    ): View {
        val app = getItem(position)

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(12, 10, 12, 10)
            minimumHeight = 64
        }

        val iconView = ImageView(context).apply {
            setImageDrawable(app.icon)
            layoutParams = LinearLayout.LayoutParams(48, 48)
        }

        val nameView = TextView(context).apply {
            text = app.appName
            textSize = 15f
            setTextColor(android.graphics.Color.WHITE)
            maxLines = 2
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {
                marginStart = 12
            }
        }

        val checkBox = CheckBox(context).apply {
            buttonTintList =
                android.content.res.ColorStateList.valueOf(
                    android.graphics.Color.rgb(0, 220, 255)
                )

            isChecked = app.isGame

            setOnCheckedChangeListener { _, checked ->
                app.isGame = checked
                onGameChanged(app, checked)
            }
        }

        row.addView(iconView)
        row.addView(nameView)
        row.addView(checkBox)

        return row
    }
}
