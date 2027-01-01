package com.barlauncher

import android.animation.ObjectAnimator
import android.content.Context
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.animation.DecelerateInterpolator
import android.widget.HorizontalScrollView

class SmoothPager(ctx: Context) : HorizontalScrollView(ctx) {
    var pageWidth = 0
    var pageCount = 1
    var onPage: (Int) -> Unit = {}
    private var startX = 0
    private var tracker: VelocityTracker? = null
    private var anim: ObjectAnimator? = null

    init {
        isHorizontalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
    }

    override fun fling(velocityX: Int) {
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        val action = ev.actionMasked
        if (action == MotionEvent.ACTION_DOWN) {
            anim?.cancel()
            startX = scrollX
            tracker?.recycle()
            tracker = VelocityTracker.obtain()
        }
        tracker?.addMovement(ev)
        val handled = super.onTouchEvent(ev)
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            tracker?.computeCurrentVelocity(1000)
            val vx = tracker?.xVelocity ?: 0f
            tracker?.recycle()
            tracker = null
            val startPage = Math.round(startX.toFloat() / pageWidth)
            val d = scrollX - startX
            var target = startPage
            if (d > pageWidth / 6 || vx < -800) target = startPage + 1
            else if (d < -pageWidth / 6 || vx > 800) target = startPage - 1
            target = target.coerceIn(0, pageCount - 1)
            anim = ObjectAnimator.ofInt(this, "scrollX", scrollX, target * pageWidth)
            anim?.duration = 220
            anim?.interpolator = DecelerateInterpolator()
            anim?.start()
        }
        return handled
    }

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        if (pageWidth > 0) onPage(Math.round(l.toFloat() / pageWidth))
    }
}
