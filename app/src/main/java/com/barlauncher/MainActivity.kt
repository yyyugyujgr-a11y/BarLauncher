package com.barlauncher

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private val iconSize get() = Prefs.iconSize(this)
    private val cols get() = Prefs.columns(this)
    private val topMargin get() = Prefs.topMargin(this)
    private val rowHeight = 82
    private var pendingRefresh = false
    private var searchBox: EditText? = null

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun hideNav() {
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    override fun onBackPressed() {
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideNav()
    }

    override fun onResume() {
        super.onResume()
        hideNav()
        searchBox?.setText("")
        searchBox?.clearFocus()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(window.decorView.windowToken, 0)
        if (pendingRefresh) {
            pendingRefresh = false
            recreate()
        }
    }

    private fun appMenu(app: ResolveInfo) {
        val pkg = app.activityInfo.packageName
        val name = app.loadLabel(packageManager).toString()
        val items = arrayOf("معلومات التطبيق", "حذف التطبيق")
        AlertDialog.Builder(this)
            .setTitle(name)
            .setItems(items) { _, which ->
                if (which == 0) {
                    val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    i.data = Uri.parse("package:$pkg")
                    startActivity(i)
                } else {
                    pendingRefresh = true
                    val i = Intent(Intent.ACTION_DELETE)
                    i.data = Uri.parse("package:$pkg")
                    startActivity(i)
                }
            }
            .show()
    }

    private fun cell(app: ResolveInfo): View {
        val pm = packageManager
        val circle = Prefs.circleIcons(this)
        val labels = Prefs.showLabels(this)
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = if (labels) Gravity.CENTER_HORIZONTAL else Gravity.CENTER
        box.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)

        val icon = ImageView(this)
        icon.setImageDrawable(app.loadIcon(pm))
        icon.layoutParams = LinearLayout.LayoutParams(dp(iconSize), dp(iconSize))
        icon.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                if (circle) {
                    outline.setOval(0, 0, view.width, view.height)
                } else {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(iconSize / 4).toFloat())
                }
            }
        }
        icon.clipToOutline = true
        box.addView(icon)

        if (labels) {
            val label = TextView(this)
            label.text = app.loadLabel(pm)
            label.setTextColor(Color.WHITE)
            label.setShadowLayer(4f, 0f, 1f, Color.BLACK)
            label.textSize = 10f
            label.maxLines = 1
            label.gravity = Gravity.CENTER
            label.setPadding(0, dp(5), 0, 0)
            box.addView(label)
        }

        box.setOnClickListener {
            pm.getLaunchIntentForPackage(app.activityInfo.packageName)?.let { startActivity(it) }
        }
        box.setOnLongClickListener {
            appMenu(app)
            true
        }
        return box
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.statusBarColor = Color.TRANSPARENT

        val pm = packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(query, 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(pm).toString().lowercase() }

        val c = cols
        val top = topMargin
        val dm = resources.displayMetrics
        val screenW = dm.widthPixels
        val rows = ((dm.heightPixels - dp(top) - dp(100)) / dp(rowHeight)).coerceAtLeast(3)
        val pages = apps.chunked(rows * c)

        val pager = SmoothPager(this)
        pager.pageWidth = screenW
        pager.pageCount = pages.size

        val strip = LinearLayout(this)
        strip.orientation = LinearLayout.HORIZONTAL
        for (page in pages) {
            val pageView = LinearLayout(this)
            pageView.orientation = LinearLayout.VERTICAL
            pageView.setPadding(dp(8), dp(top), dp(8), 0)
            for (rowApps in page.chunked(c)) {
                val r = LinearLayout(this)
                r.orientation = LinearLayout.HORIZONTAL
                r.layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(rowHeight)
                )
                for (a in rowApps) r.addView(cell(a))
                for (i in rowApps.size until c) {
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

        val results = LinearLayout(this)
        results.orientation = LinearLayout.VERTICAL
        results.setPadding(dp(8), 0, dp(8), 0)
        results.visibility = View.GONE

        val search = EditText(this)
        searchBox = search
        search.hint = "ابحث عن تطبيق"
        search.setHintTextColor(Color.parseColor("#AAFFFFFF"))
        search.setTextColor(Color.WHITE)
        search.textSize = 14f
        search.isSingleLine = true
        search.inputType = InputType.TYPE_CLASS_TEXT
        search.imeOptions = EditorInfo.IME_ACTION_SEARCH
        search.setPadding(dp(18), 0, dp(18), 0)
        val sbg = GradientDrawable()
        sbg.setColor(Color.parseColor("#80000000"))
        sbg.cornerRadius = dp(22).toFloat()
        search.background = sbg
        if (!Prefs.showSearch(this)) search.visibility = View.GONE

        val matches = { q: String ->
            apps.filter { it.loadLabel(pm).toString().contains(q.trim(), ignoreCase = true) }
        }

        val applyFilter = { q: String ->
            results.removeAllViews()
            if (q.isBlank()) {
                results.visibility = View.GONE
                pager.visibility = View.VISIBLE
                dots.visibility = View.VISIBLE
            } else {
                for (rowApps in matches(q).take(c * 4).chunked(c)) {
                    val r = LinearLayout(this)
                    r.orientation = LinearLayout.HORIZONTAL
                    r.layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(rowHeight)
                    )
                    for (a in rowApps) r.addView(cell(a))
                    for (i in rowApps.size until c) {
                        r.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
                    }
                    results.addView(r)
                }
                results.visibility = View.VISIBLE
                pager.visibility = View.INVISIBLE
                dots.visibility = View.INVISIBLE
            }
        }

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                applyFilter(s?.toString() ?: "")
            }
        })
        search.setOnEditorActionListener { v, _, _ ->
            val first = matches(v.text.toString()).firstOrNull()
            if (first != null) {
                pm.getLaunchIntentForPackage(first.activityInfo.packageName)?.let { startActivity(it) }
            }
            true
        }

        val gear = TextView(this)
        gear.text = "⚙"
        gear.textSize = 22f
        gear.setTextColor(Color.WHITE)
        gear.gravity = Gravity.CENTER
        val gbg = GradientDrawable()
        gbg.setColor(Color.parseColor("#80000000"))
        gbg.cornerRadius = dp(22).toFloat()
        gear.background = gbg
        gear.setOnClickListener {
            pendingRefresh = true
            startActivity(Intent(this, SettingsActivity::class.java))
        }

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
        dlp.setMargins(0, 0, 0, dp(40))
        root.addView(dots, dlp)

        val rlp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        rlp.setMargins(0, dp(top), 0, 0)
        root.addView(results, rlp)

        val slp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44))
        slp.setMargins(dp(20), dp(48), dp(72), 0)
        root.addView(search, slp)

        val glp = FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP or Gravity.RIGHT)
        glp.setMargins(0, dp(48), dp(20), 0)
        root.addView(gear, glp)

        setContentView(root)
        hideNav()
        window.decorView.setOnSystemUiVisibilityChangeListener { hideNav() }
    }
}
