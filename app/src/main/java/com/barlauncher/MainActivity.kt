package com.barlauncher

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pm = packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(query, 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(pm).toString().lowercase() }

        val grid = GridView(this)
        grid.numColumns = 4
        grid.verticalSpacing = dp(8)
        grid.setBackgroundColor(Color.BLACK)
        grid.setPadding(dp(8), dp(48), dp(8), dp(24))
        grid.clipToPadding = false
        grid.selector = android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
        grid.adapter = object : BaseAdapter() {
            override fun getCount() = apps.size
            override fun getItem(position: Int) = apps[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val app = apps[position]
                val box = LinearLayout(this@MainActivity)
                box.orientation = LinearLayout.VERTICAL
                box.gravity = Gravity.CENTER_HORIZONTAL
                box.layoutParams = AbsListView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(92)
                )

                val icon = ImageView(this@MainActivity)
                icon.setImageDrawable(app.loadIcon(pm))
                icon.layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
                icon.outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, dp(13).toFloat())
                    }
                }
                icon.clipToOutline = true

                val label = TextView(this@MainActivity)
                label.text = app.loadLabel(pm)
                label.setTextColor(Color.WHITE)
                label.textSize = 11f
                label.maxLines = 1
                label.gravity = Gravity.CENTER
                label.setPadding(0, dp(6), 0, 0)

                box.addView(icon)
                box.addView(label)
                return box
            }
        }
        grid.setOnItemClickListener { _, _, position, _ ->
            val pkg = apps[position].activityInfo.packageName
            pm.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
        }
        setContentView(grid)
    }
}
