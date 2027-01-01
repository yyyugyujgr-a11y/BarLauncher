package com.barlauncher

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class PagerScroll(ctx: Context) : HorizontalScrollView(ctx) {
    var pageWidth = 0
    var pageCount = 1
    var startX = 0
    var onPage: (Int) -> Unit = {}

    init {
        isHorizontalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) startX = scrollX
        if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
            val d = scrollX - startX
            var page = Math.round(startX.toFloat() / pageWidth)
            if (d > pageWidth / 8) page++ else if (d < -pageWidth / 8) page--
            page = page.coerceIn(0, pageCount - 1)
            smoothScrollTo(page * pageWidth, 0)
            return true
        }
        return super.onTouchEvent(ev)
    }

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        if (pageWidth > 0) onPage(Math.round(l.toFloat() / pageWidth))
    }
}

class MainActivity : Activity() {
    private lateinit var bar: MediaBar

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onBackPressed() {
    }

    override fun onResume() {
        super.onResume()
        bar.refresh()
    }

    private fun cell(app: ResolveInfo): View {
        val pm = packageManager
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER_HORIZONTAL
        box.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)

        val icon = ImageView(this)
        icon.setImageDrawable(app.loadIcon(pm))
        icon.layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
        icon.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, dp(13).toFloat())
            }
        }
        icon.clipToOutline = true

        val label = TextView(this)
        label.text = app.loadLabel(pm)
        label.setTextColor(Color.WHITE)
        label.setShadowLayer(4f, 0f, 1f, Color.BLACK)
        label.textSize = 11f
        label.maxLines = 1
        label.gravity = Gravity.CENTER
        label.setPadding(0, dp(6), 0, 0)

        box.addView(icon)
        box.addView(label)
        box.setOnClickListener {
            pm.getLaunchIntentForPackage(app.activityInfo.packageName)?.let { startActivity(it) }
        }
        return box
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val pm = packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(query, 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(pm).toString().lowercase() }

        val dm = resources.displayMetrics
        val screenW = dm.widthPixels
        val rows = ((dm.heightPixels - dp(48) - dp(170)) / dp(96)).coerceAtLeast(3)
        val pages = apps.chunked(rows * 4)

        val pager = SmoothPager(this)
        pager.pageWidth = screenW
        pager.pageCount = pages.size

        val strip = LinearLayout(this)
        strip.orientation = LinearLayout.HORIZONTAL
        for (page in pages) {
            val pageView = LinearLayout(this)
            pageView.orientation = LinearLayout.VERTICAL
            pageView.setPadding(dp(8), dp(48), dp(8), 0)
            for (rowApps in page.chunked(4)) {
                val r = LinearLayout(this)
                r.orientation = LinearLayout.HORIZONTAL
                r.layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(96)
                )
                for (a in rowApps) r.addView(cell(a))
                for (i in rowApps.size until 4) {
                    r.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
                }
                pageView.addView(r)
            }
            strip.addView(
                pageView,
                LinearLayout.LayoutParams(screenW, ViewGroup.LayoutParams.MATCH_PARENT)
            )
        }
        pager.addView(
            strip,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        val dots = LinearLayout(this)
        dots.orientation = LinearLayout.HORIZONTAL
        dots.gravity = Gravity.CENTER
        for (i in pages.indices) {
            val d = TextView(this)
            d.text = "●"
            d.textSize = 10f
            d.setPadding(dp(4), 0, dp(4), 0)
            dots.addView(d)
        }
        val updateDots = { p: Int ->
            for (i in 0 until dots.childCount) {
                (dots.getChildAt(i) as TextView)
                    .setTextColor(if (i == p) Color.WHITE else Color.parseColor("#66FFFFFF"))
            }
        }
        updateDots(0)
        pager.onPage = updateDots

        bar = MediaBar(this)
        val root = FrameLayout(this)
        root.addView(
            pager,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        val dlp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM
        )
        dlp.setMargins(0, 0, 0, dp(96))
        root.addView(dots, dlp)

        val lp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM
        )
        lp.setMargins(dp(16), 0, dp(16), dp(20))
        root.addView(bar, lp)
        setContentView(root)
    }
}
