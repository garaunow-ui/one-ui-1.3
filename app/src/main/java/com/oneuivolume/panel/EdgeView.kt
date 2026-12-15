package com.oneuivolume.panel

import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View

/** Area tipis di tepi layar. Geser ke arah dalam layar = munculkan panel volume. */
class EdgeView(
    context: Context,
    private val fromRight: Boolean,
    private val distancePx: Int,
    private val haptic: Boolean,
    private val onTrigger: () -> Unit
) : View(context) {

    private var downX = 0f
    private var fired = false

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.rawX; fired = false }
            MotionEvent.ACTION_MOVE -> {
                val dx = if (fromRight) downX - e.rawX else e.rawX - downX
                if (!fired && dx > distancePx) {
                    fired = true
                    if (haptic) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onTrigger()
                }
            }
        }
        return true
    }
}
