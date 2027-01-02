    private fun showShade() {
        if (shadePanel != null) return
        hideMusic()
        hideApps()
        hideQuick()
        hideResult()
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val dm = resources.displayMetrics
        val maxH = dm.heightPixels * 78 / 100
        val panel = ShadePanel(this) { hideShade() }
        val sv = object : android.widget.ScrollView(this) {
            override fun onMeasure(w: Int, h: Int) {
                super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST))
            }
        }
        sv.isVerticalScrollBarEnabled = false
        sv.addView(panel)
        val root = FrameLayout(this)
        root.setBackgroundColor(Color.parseColor("#66000000"))
        val slp = FrameLayout.LayoutParams(
            dm.widthPixels - dp(16),
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL
        )
        slp.topMargin = dp(36)
        root.addView(sv, slp)
        root.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_UP) hideShade()
            true
        }
        val lp = WindowManager.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP
        wm.addView(root, lp)
        shadePanel = root
    }
