package com.oneuivolume.panel

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.media.AudioManager
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.Toast
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import kotlin.math.roundToInt

/**
 * Panel volume (3 tema: Dark, White, Liquid Glass).
 * Ukuran menyesuaikan layar HP (lebar, tinggi, orientasi) + pengaturan ukuran dari user.
 */
class VolumePanelView(
    context: Context,
    private val streams: List<StreamDef>,
    private val right: Boolean,
    prefs: Prefs,
    private val request: (stream: Int, level: Int) -> Unit
) : FrameLayout(context) {

    var onActivity: (() -> Unit)? = null
    var onTouching: ((Boolean) -> Unit)? = null
    var onDismissRequest: (() -> Unit)? = null
    var isLeaving = false
        private set

    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val theme = Themes.get(prefs.theme)

    // ---- ukuran adaptif ----
    private val dm = context.resources.displayMetrics
    private val ui = (context.resources.configuration.smallestScreenWidthDp / 360f)
        .coerceIn(0.85f, 1.3f) * (prefs.panelScalePct / 100f)
    private fun u(v: Float): Int = (v * dm.density * ui).roundToInt()

    private val n = streams.size
    private val pad = u(12f)
    private val gap = u(8f)
    private val edgeM = u(8f)
    private val vM = u(10f)
    private val overshoot = u(24f)
    // semua bar harus muat di lebar layar; tinggi dibatasi supaya aman di mode landscape
    private val barW = minOf(u(40f), (dm.widthPixels - edgeM - overshoot - 2 * pad - (n - 1) * gap) / n)
        .coerceAtLeast(u(24f))
    private val barH = minOf(u(180f), (dm.heightPixels * 0.42f).toInt()).coerceAtLeast(u(110f))
    private val dotsSize = u(36f)
    private val dotsGap = u(4f)
    private val collapsedW = 2 * pad + barW
    private val expandedW = 2 * pad + n * barW + (n - 1) * gap
    private val cardH = pad + barH + dotsGap + dotsSize + u(6f)
    val panelWidth = expandedW + edgeM + overshoot
    val panelHeight = cardH + 2 * vM
    private val primaryX = if (right) panelWidth - edgeM - pad - barW else edgeM + pad
    private fun barX(i: Int) = if (right) primaryX - i * (barW + gap) else primaryX + i * (barW + gap)
    private val radius = minOf(u(30f).toFloat(), collapsedW / 2f)

    // ---- cat (dibuat sekali, tidak ada alokasi di onDraw) ----
    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.card }
    private val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = u(1f).toFloat().coerceAtLeast(1f)
        color = theme.cardStroke
    }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x0C000000 }
    private val cardR = RectF()
    private val shadowStep = u(1.6f).toFloat().coerceAtLeast(1f)

    private val bars: List<VolumeBar> = streams.map { VolumeBar(context, it, theme).apply { haptic = prefs.haptic } }
    private val dots = ImageView(context)
    private val maxVol = IntArray(n) { audio.getStreamMaxVolume(streams[it].stream) }
    private val lastReq = IntArray(n) { -1 }
    private val savedVolume = HashMap<Int, Int>()

    private var touchCount = 0
    private var refreshPending = false
    private var lastWarn = 0L

    private var expanded = false
    private var expandP = 0f
    private var appear = 0f
    private var outAnim: ValueAnimator? = null

    private val expandSpring = SpringAnimation(FloatValueHolder(0f))
        .setSpring(SpringForce().setStiffness(420f).setDampingRatio(0.72f))
        .also {
            it.addUpdateListener { _, v, _ -> applyExpand(v / 1000f) }
            it.addEndListener { _, canceled, _, _ ->
                if (!canceled) bars.forEach { b -> b.setLayerType(LAYER_TYPE_NONE, null) }
            }
        }

    private val appearHolder = FloatValueHolder(0f)
    private val appearSpring = SpringAnimation(appearHolder)
        .setSpring(SpringForce().setStiffness(380f).setDampingRatio(0.82f))
        .also {
            it.addUpdateListener { _, v, _ -> applyAppear(v / 1000f) }
            it.addEndListener { _, canceled, _, _ ->
                if (!canceled && !isLeaving) setLayerType(LAYER_TYPE_NONE, null)
            }
        }

    init {
        setWillNotDraw(false)
        clipChildren = false

        if (theme.glass) {
            val w = panelWidth.toFloat()
            val h = panelHeight.toFloat()
            glassPaint.shader = LinearGradient(
                0f, 0f, w, h,
                intArrayOf(0x66FFFFFF.toInt(), 0x12FFFFFF.toInt(), 0x3AFFFFFF.toInt()),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            strokePaint.shader = LinearGradient(
                0f, 0f, w, h,
                intArrayOf(0xB3FFFFFF.toInt(), 0x22FFFFFF.toInt(), 0x66FFFFFF.toInt()),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
            strokePaint.strokeWidth = u(1.4f).toFloat().coerceAtLeast(1f)
        }

        bars.forEachIndexed { i, b ->
            b.onUserChange = { lvl -> requestVol(i, lvl); onActivity?.invoke() }
            b.onIconTap = { toggleMute(i); onActivity?.invoke() }
            b.onTouching = { t ->
                touchCount = (touchCount + if (t) 1 else -1).coerceAtLeast(0)
                onTouching?.invoke(touchCount > 0)
                if (!t && touchCount == 0) refreshSoon(220)
            }
            addView(b)
        }
        dots.apply {
            setImageResource(R.drawable.ic_more)
            setColorFilter(theme.dots)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            val p = u(6f)
            setPadding(p, p, p, p)
            setOnClickListener { toggleExpand() }
            setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.82f).scaleY(0.82f).setDuration(100).start()
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        v.animate().scaleX(1f).scaleY(1f).setDuration(160).start()
                }
                false
            }
        }
        addView(dots)
        applyExpand(0f)
        applyAppear(0f)
    }

    // ---- layout manual ----
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val bw = MeasureSpec.makeMeasureSpec(barW, MeasureSpec.EXACTLY)
        val bh = MeasureSpec.makeMeasureSpec(barH, MeasureSpec.EXACTLY)
        bars.forEach { it.measure(bw, bh) }
        val d = MeasureSpec.makeMeasureSpec(dotsSize, MeasureSpec.EXACTLY)
        dots.measure(d, d)
        setMeasuredDimension(panelWidth, panelHeight)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val top = vM + pad
        bars.forEachIndexed { i, bar -> val x = barX(i); bar.layout(x, top, x + barW, top + barH) }
        val dx = primaryX + (barW - dotsSize) / 2
        val dy = top + barH + dotsGap
        dots.layout(dx, dy, dx + dotsSize, dy + dotsSize)
        pivotX = if (right) panelWidth.toFloat() else 0f
        pivotY = panelHeight / 2f
    }

    private fun cardRect(p: Float, out: RectF) {
        val cw = collapsedW + (expandedW - collapsedW) * p
        val top = vM.toFloat()
        val bottom = top + cardH
        if (right) out.set(panelWidth - edgeM - cw, top, (panelWidth - edgeM).toFloat(), bottom)
        else out.set(edgeM.toFloat(), top, edgeM + cw, bottom)
    }

    override fun onDraw(canvas: Canvas) {
        cardRect(expandP.coerceAtLeast(0f), cardR)
        // bayangan halus (setShadowLayer tidak didukung di hardware canvas Android 8)
        for (k in 3 downTo 1) {
            val d = k * shadowStep
            canvas.drawRoundRect(cardR.left - d, cardR.top - d, cardR.right + d, cardR.bottom + d,
                radius + d, radius + d, shadowPaint)
        }
        canvas.drawRoundRect(cardR, radius, radius, basePaint)
        if (theme.glass) canvas.drawRoundRect(cardR, radius, radius, glassPaint)
        canvas.drawRoundRect(cardR, radius, radius, strokePaint)
    }

    // ---- animasi ----
    private fun applyExpand(p: Float) {
        expandP = p
        val denom = 1f - (n - 2) * 0.04f
        for (i in 1 until n) {
            val b = bars[i]
            val t = ((p - (i - 1) * 0.04f) / denom).coerceIn(0f, 1f)
            b.alpha = t
            val vis = if (t < 0.01f) View.INVISIBLE else View.VISIBLE
            if (b.visibility != vis) b.visibility = vis
            b.translationX = (primaryX - barX(i)) * (1f - p)
            b.scaleY = 0.82f + 0.18f * p.coerceIn(0f, 1f)
        }
        dots.rotation = 180f * p.coerceIn(0f, 1f)
        invalidate()
    }

    private fun applyAppear(a: Float) {
        appear = a
        alpha = (a * 1.6f).coerceIn(0f, 1f)
        translationX = (1f - a) * u(56f) * (if (right) 1 else -1)
        val sc = 0.86f + 0.14f * a
        scaleX = sc; scaleY = sc
    }

    private fun springIn(from: Float) {
        appearSpring.cancel()
        appearHolder.value = from * 1000f
        appearSpring.spring.setStiffness(380f).setDampingRatio(0.82f)
        appearSpring.animateToFinalPosition(1000f)
    }

    fun animateIn() {
        setLayerType(LAYER_TYPE_HARDWARE, null)   // transform + alpha murni di GPU
        applyAppear(0f)
        springIn(0f)
    }

    /** Keluar dengan animasi singkat yang pasti selesai (tanpa loncatan / frame sisa). */
    fun animateOut(onDone: () -> Unit) {
        if (isLeaving) return
        isLeaving = true
        appearSpring.cancel()
        setLayerType(LAYER_TYPE_HARDWARE, null)
        val from = appear.coerceAtLeast(0f)
        var cancelled = false
        outAnim = ValueAnimator.ofFloat(from, 0f).apply {
            duration = (170 + 70 * from.coerceAtMost(1f)).toLong()
            interpolator = PathInterpolator(0.4f, 0f, 1f, 1f)
            addUpdateListener { applyAppear(it.animatedValue as Float) }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationCancel(animation: Animator) { cancelled = true }
                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled) {
                        this@VolumePanelView.visibility = View.INVISIBLE
                        onDone()
                    }
                }
            })
            start()
        }
    }

    /** Dipicu lagi saat sedang menghilang: balik masuk dari posisi sekarang. */
    fun cancelLeave() {
        if (!isLeaving) return
        outAnim?.cancel(); outAnim = null
        isLeaving = false
        springIn(appear)
    }

    private fun toggleExpand() {
        expanded = !expanded
        bars.forEach { it.setLayerType(LAYER_TYPE_HARDWARE, null) }   // animasi expand lebih ringan
        expandSpring.animateToFinalPosition(if (expanded) 1000f else 0f)
        onActivity?.invoke()
    }

    // ---- volume ----
    fun refresh(animate: Boolean = true) {
        if (touchCount > 0) return
        bars.forEachIndexed { i, b ->
            b.setLevel(audio.getStreamVolume(streams[i].stream), maxVol[i], animate)
        }
    }

    /** Gabungkan banyak pemicu refresh (broadcast volume) jadi satu. */
    fun refreshSoon(delayMs: Long = 40) {
        if (refreshPending) return
        refreshPending = true
        postDelayed({ refreshPending = false; refresh() }, delayMs)
    }

    private fun requestVol(i: Int, lvl: Int) {
        lastReq[i] = lvl
        request(streams[i].stream, lvl)
    }

    /** Hasil penulisan dari thread penulis. */
    fun onWriteResult(stream: Int, res: Int, req: Int) {
        val i = streams.indexOfFirst { it.stream == stream }
        if (i < 0 || req != lastReq[i]) return          // hasil lama, abaikan
        val bar = bars[i]
        if (!bar.isDragging) bar.setLevel(res, maxVol[i])
        if (stream != AudioManager.STREAM_VOICE_CALL && res != req.coerceIn(0, maxVol[i])) {
            val now = SystemClock.uptimeMillis()
            if (now - lastWarn > 2500) {
                lastWarn = now
                Toast.makeText(context, "Sistem menolak ubah volume ini. Coba beri akses Jangan Ganggu di app.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun toggleMute(i: Int) {
        val stream = streams[i].stream
        val cur = bars[i].level
        val target = if (cur > 0) {
            savedVolume[stream] = cur; 0
        } else {
            savedVolume[stream] ?: (maxVol[i] / 2).coerceAtLeast(1)
        }
        bars[i].setLevel(target, maxVol[i])
        requestVol(i, target)
    }

    // ---- sentuhan di area kosong = tutup ----
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_OUTSIDE -> onDismissRequest?.invoke()
            MotionEvent.ACTION_DOWN -> {
                cardRect(expandP.coerceAtLeast(0f), cardR)
                if (!cardR.contains(e.x, e.y)) onDismissRequest?.invoke()
                else onActivity?.invoke()
            }
        }
        return true
    }

    override fun onDetachedFromWindow() {
        expandSpring.cancel(); appearSpring.cancel(); outAnim?.cancel()
        super.onDetachedFromWindow()
    }
}
