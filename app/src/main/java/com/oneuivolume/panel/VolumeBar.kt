package com.oneuivolume.panel

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.core.content.ContextCompat
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Satu bar volume vertikal. Digambar tanpa saveLayer/clipPath (ringan untuk Android 8),
 * dan tidak memanggil sistem audio di thread UI saat digeser.
 */
class VolumeBar(context: Context, val def: StreamDef, private val theme: PanelTheme) : View(context) {

    var onUserChange: ((Int) -> Unit)? = null
    var onIconTap: (() -> Unit)? = null
    var onTouching: ((Boolean) -> Unit)? = null
    var haptic = true

    var level = 0
        private set
    private var maxLevel = 15
    private var shown = 0f              // 0..1 yang ditampilkan

    val isDragging: Boolean get() = dragging

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.track }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.fillTop }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.dpf(1f)
        color = 0x66FFFFFF
    }
    private val rect = RectF()
    private val fillRect = RectF()
    private val rimRect = RectF()
    private var corner = 0f
    private var fillCorner = 0f
    private var tapZone = 0

    private fun tinted(res: Int, color: Int): Drawable =
        ContextCompat.getDrawable(context, res)!!.mutate().also { it.setTint(color) }

    private val iconTrack = tinted(def.icon, theme.iconOnTrack)
    private val iconFill = tinted(def.icon, theme.iconOnFill)
    private val muteTrack = tinted(R.drawable.ic_mute, theme.iconOnTrack)
    private val muteFill = tinted(R.drawable.ic_mute, theme.iconOnFill)

    private val holder = FloatValueHolder(0f)
    private val spring = SpringAnimation(holder)
        .setSpring(SpringForce().setStiffness(520f).setDampingRatio(0.86f))
        .also { it.addUpdateListener { _, v, _ -> shown = v / 1000f; invalidate() } }

    private var dragging = false
    private var downY = 0f
    private val slop = ViewConfiguration.get(context).scaledTouchSlop

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        rect.set(0f, 0f, w.toFloat(), h.toFloat())
        corner = w / 2f
        fillRect.set(0.5f, 0.5f, w - 0.5f, h - 0.5f)
        fillCorner = corner - 0.5f
        rimRect.set(0.5f, 0.5f, w - 0.5f, h - 0.5f)
        if (theme.glass) {
            fillPaint.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), theme.fillTop, theme.fillBottom, Shader.TileMode.CLAMP)
        }
        val size = (w * 0.55f).toInt()
        val pad = (w * 0.3f).toInt()
        val l = (w - size) / 2
        val t = h - size - pad
        listOf(iconTrack, iconFill, muteTrack, muteFill).forEach { it.setBounds(l, t, l + size, t + size) }
        tapZone = size + pad * 2
    }

    fun setLevel(l: Int, max: Int, animate: Boolean = true) {
        maxLevel = max.coerceAtLeast(1)
        if (dragging) return                    // jari sedang pegang: jangan diganggu
        level = l
        val t = 1000f * l / maxLevel
        if (animate) spring.animateToFinalPosition(t)
        else { spring.cancel(); holder.value = t; shown = t / 1000f }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val top = h * (1f - shown.coerceIn(0f, 1f))
        val muted = level == 0

        canvas.drawRoundRect(rect, corner, corner, trackPaint)

        if (top < h) {
            val s = canvas.save()
            canvas.clipRect(0f, top, w, h)
            canvas.drawRoundRect(fillRect, fillCorner, fillCorner, fillPaint)
            canvas.restoreToCount(s)
        }

        // ikon: bagian di atas isi pakai warna track, bagian di dalam isi pakai warna isi
        var s = canvas.save()
        canvas.clipRect(0f, 0f, w, top)
        (if (muted) muteTrack else iconTrack).draw(canvas)
        canvas.restoreToCount(s)

        s = canvas.save()
        canvas.clipRect(0f, top, w, h)
        (if (muted) muteFill else iconFill).draw(canvas)
        canvas.restoreToCount(s)

        if (theme.glass) canvas.drawRoundRect(rimRect, corner - 0.5f, corner - 0.5f, rimPaint)
    }

    private fun press(p: Boolean) {
        animate().scaleX(if (p) 1.07f else 1f).setDuration(160).start()
    }

    private fun fromTouch(y: Float, animate: Boolean) {
        val frac = (1f - y / height).coerceIn(0f, 1f)
        val nl = (frac * maxLevel).roundToInt()
        if (animate) {
            spring.animateToFinalPosition(1000f * nl / maxLevel)
        } else {
            spring.cancel(); holder.value = frac * 1000f; shown = frac
        }
        if (nl != level) {
            level = nl
            if (haptic) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            onUserChange?.invoke(nl)            // hanya mengirim permintaan; penulisan di thread lain
        }
        invalidate()
    }

    private fun finish() {
        if (dragging) spring.animateToFinalPosition(1000f * level / maxLevel)
        dragging = false
        press(false)
        onTouching?.invoke(false)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                requestUnbufferedDispatch(e)
                downY = e.y; dragging = false
                press(true); onTouching?.invoke(true)
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging && abs(e.y - downY) > slop) { dragging = true; spring.cancel() }
                if (dragging) fromTouch(e.y, false)
            }
            MotionEvent.ACTION_UP -> {
                if (!dragging) {
                    if (downY > height - tapZone) onIconTap?.invoke()
                    else fromTouch(e.y, true)
                }
                finish()
            }
            MotionEvent.ACTION_CANCEL -> finish()
        }
        return true
    }

    override fun onDetachedFromWindow() {
        spring.cancel()
        super.onDetachedFromWindow()
    }
}
