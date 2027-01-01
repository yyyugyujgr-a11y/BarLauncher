package com.barlauncher

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pm = packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(query, 0)
            .sortedBy { it.loadLabel(pm).toString().lowercase() }

        val grid = GridView(this)
        grid.numColumns = 4
        grid.setBackgroundColor(Color.BLACK)
        grid.setPadding(0, 80, 0, 0)
        grid.adapter = object : BaseAdapter() {
            override fun getCount() = apps.size
            override fun getItem(position: Int) = apps[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val app = apps[position]
                val t = TextView(this@MainActivity)
                t.text = app.loadLabel(pm)
                t.setTextColor(Color.WHITE)
                t.textSize = 12f
                t.maxLines = 1
                t.gravity = Gravity.CENTER
                t.setPadding(8, 24, 8, 24)
                t.setCompoundDrawablesWithIntrinsicBounds(null, app.loadIcon(pm), null, null)
                return t
            }
        }
        grid.setOnItemClickListener { _, _, position, _ ->
            val pkg = apps[position].activityInfo.packageName
            pm.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
        }
        setContentView(grid)
    }
}
