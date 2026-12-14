package com.screengate

import android.animation.Animator
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import kotlin.math.ceil
import kotlin.math.min

/**
 * 真正負責「蓋在畫面上」的那層 View。
 * 用 TYPE_APPLICATION_OVERLAY 視窗，可以是全螢幕，也可以只蓋某個區域。
 */
class OverlayController(
    private val ctx: Context,
    private val rule: Rule,
    private val preview: Boolean,
    private val onDone: () -> Unit,
) {
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val animators = mutableListOf<Animator>()
    private val loaded = mutableListOf<Drawable>()

    private var root: FrameLayout? = null
    private lateinit var stage: FrameLayout
    private lateinit var front: ImageView
    private lateinit var back: ImageView
    private var countdown: TextView? = null
    private var pressBar: ProgressBar? = null

    private var endAt = 0L
    private var areaW = 0
    private var areaH = 0
    private var names: List<String> = emptyList()
    private var slideIndex = 0

    var isShowing = false
        private set

    // ─────────────────────────── 顯示 ───────────────────────────

    fun show() {
        if (!Settings.canDrawOverlays(ctx)) { onDone(); return }

        val all = Store.listImages(ctx)
        names = rule.images.filter { it in all }.ifEmpty { all }

        val params = layoutParams()
        areaW = if (params.width > 0) params.width else screen().x
        areaH = if (params.height > 0) params.height else screen().y

        val r = FrameLayout(ctx).apply {
            setBackgroundColor(withAlpha(rule.bgColor, rule.dimAlpha))
            alpha = 0f
        }
        root = r

        stage = FrameLayout(ctx)
        front = newImageView()
        back = newImageView().apply { alpha = 0f }
        stage.addView(back, FrameLayout.LayoutParams(-1, -1))
        stage.addView(front, FrameLayout.LayoutParams(-1, -1))
        stage.alpha = rule.imageAlpha.coerceIn(10, 100) / 100f
        r.addView(stage, FrameLayout.LayoutParams(-1, -1))

        addTexts(r)
        if (!rule.passThrough) setupTouch(r)

        try {
            wm.addView(r, params)
        } catch (e: Exception) {
            onDone(); return
        }
        isShowing = true
        r.animate().alpha(1f).setDuration(400).start()

        startContent()
        startMotion()

        val durSec = if (preview) min(rule.durationSec, 10) else rule.durationSec
        endAt = SystemClock.elapsedRealtime() + durSec.coerceAtLeast(1) * 1000L
        handler.post(tick)
    }

    private fun newImageView() = ImageView(ctx).apply {
        scaleType = if (rule.fit == Rule.FIT_COVER) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER
        val pad = if (rule.fit == Rule.FIT_COVER) 0 else dp(24)
        setPadding(pad, pad, pad, pad)
    }

    private fun layoutParams(): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        if (rule.passThrough) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE

        val s = screen()
        val (px, py, pw, ph) = when (rule.area) {
            Rule.AREA_TOP -> listOf(0, 0, 100, 50)
            Rule.AREA_BOTTOM -> listOf(0, 50, 100, 50)
            Rule.AREA_LEFT -> listOf(0, 0, 50, 100)
            Rule.AREA_RIGHT -> listOf(50, 0, 50, 100)
            Rule.AREA_CENTER -> listOf(0, 30, 100, 40)
            Rule.AREA_CORNER -> listOf(55, 62, 42, 30)
            Rule.AREA_CUSTOM -> listOf(rule.cx, rule.cy, rule.cw, rule.ch)
            else -> listOf(0, 0, 100, 100)
        }
        val full = rule.area == Rule.AREA_FULL
        if (full) flags = flags or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

        val w = if (full) WindowManager.LayoutParams.MATCH_PARENT else (s.x * pw.coerceIn(5, 100) / 100)
        val h = if (full) WindowManager.LayoutParams.MATCH_PARENT else (s.y * ph.coerceIn(5, 100) / 100)

        return WindowManager.LayoutParams(
            w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (full) 0 else s.x * px.coerceIn(0, 95) / 100
            y = if (full) 0 else s.y * py.coerceIn(0, 95) / 100
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            // Android 12+：其他 App 的視窗不透明度 > 0.8 時，觸控不會穿透過去
            if (rule.passThrough) alpha = 0.8f
        }
    }

    private fun screen(): Point =
        if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.currentWindowMetrics.bounds
            Point(b.width(), b.height())
        } else {
            Point().also {
                @Suppress("DEPRECATION")
                wm.defaultDisplay.getRealSize(it)
            }
        }

    private fun addTexts(r: FrameLayout) {
        val light = isLight(rule.bgColor) && rule.dimAlpha > 50
        val fg = if (light) Color.parseColor("#222222") else Color.WHITE
        val shadow = if (light) Color.TRANSPARENT else Color.parseColor("#AA000000")
        val small = areaH < dp(260)

        if (rule.message.isNotBlank()) {
            r.addView(TextView(ctx).apply {
                text = rule.message
                setTextColor(fg)
                textSize = if (small) 18f else 26f
                gravity = Gravity.CENTER
                setShadowLayer(6f, 0f, 2f, shadow)
                setPadding(dp(16), dp(if (rule.area == Rule.AREA_FULL) 56 else 12), dp(16), 0)
            }, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        }

        val bottom = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), 0, dp(24), dp(if (rule.area == Rule.AREA_FULL) 48 else 10))
        }
        if (rule.showCountdown) {
            val cd = TextView(ctx).apply {
                setTextColor(fg)
                textSize = if (small) 20f else 40f
                setShadowLayer(6f, 0f, 2f, shadow)
                typeface = android.graphics.Typeface.MONOSPACE
            }
            countdown = cd
            bottom.addView(cd)
        }
        val hint = when {
            rule.passThrough -> ""
            rule.dismiss == Rule.DISMISS_LONG || (preview && rule.dismiss == Rule.DISMISS_NONE) -> "長按 ${rule.longPressSec} 秒可關閉"
            rule.dismiss == Rule.DISMISS_DOUBLE -> "點兩下關閉"
            rule.dismiss == Rule.DISMISS_TAP -> "點一下關閉"
            else -> ""
        } + if (preview) "（預覽最多 10 秒）" else ""
        if (hint.isNotBlank()) {
            bottom.addView(TextView(ctx).apply {
                text = hint
                setTextColor(fg)
                alpha = 0.7f
                textSize = 13f
            })
        }
        val bar = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            visibility = View.INVISIBLE
        }
        pressBar = bar
        bottom.addView(bar, LinearLayout.LayoutParams(dp(200), dp(8)).apply { topMargin = dp(8) })
        r.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
    }

    // ─────────────────────────── 內容：單張 / 輪播 / 逐格 ───────────────────────────

    private fun startContent() {
        if (names.isEmpty()) return
        when (rule.content) {
            Rule.CONTENT_FRAMES -> startFrames()
            Rule.CONTENT_SLIDESHOW -> {
                if (rule.pickMode == Rule.PICK_RANDOM) names = names.shuffled()
                slideIndex = 0
                setImage(front, names[0])
                if (names.size > 1) handler.postDelayed(slide, rule.slideSec.coerceAtLeast(1) * 1000L)
            }
            else -> {
                val name = if (rule.pickMode == Rule.PICK_RANDOM || preview) names.random()
                else names[Store.nextSeq(ctx, rule.id) % names.size]
                setImage(front, name)
            }
        }
    }

    private fun setImage(v: ImageView, name: String) {
        val d = ImageLoader.load(Store.imageFile(ctx, name), areaW, areaH) ?: return
        loaded.add(d)
        v.setImageDrawable(d)
        if (d is AnimatedImageDrawable) {
            d.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
            d.start()
        }
    }

    private val slide = object : Runnable {
        override fun run() {
            if (!isShowing) return
            slideIndex = (slideIndex + 1) % names.size
            setImage(back, names[slideIndex])
            back.animate().alpha(1f).setDuration(800).start()
            front.animate().alpha(0f).setDuration(800).withEndAction {
                // 交換前後兩張，釋放舊圖
                (front.drawable as? AnimatedImageDrawable)?.stop()
                front.setImageDrawable(null)
                val t = front; front = back; back = t
                front.bringToFront()
            }.start()
            handler.postDelayed(this, rule.slideSec.coerceAtLeast(1) * 1000L)
        }
    }

    private fun startFrames() {
        val frameNames = names.sorted().take(240)
        setImage(front, frameNames[0])
        if (frameNames.size < 2) return
        // 在背景先把每一格解碼好，再開始播放
        Thread {
            val frames = frameNames.mapNotNull { ImageLoader.load(Store.imageFile(ctx, it), areaW, areaH, staticOnly = true) }
            handler.post {
                if (!isShowing || frames.isEmpty()) return@post
                loaded.addAll(frames)
                val step = 1000L / rule.fps.coerceIn(1, 60)
                var i = 0
                val r = object : Runnable {
                    override fun run() {
                        if (!isShowing) return
                        front.setImageDrawable(frames[i % frames.size])
                        i++
                        handler.postDelayed(this, step)
                    }
                }
                handler.post(r)
            }
        }.start()
    }

    // ─────────────────────────── 動態效果 ───────────────────────────

    private fun startMotion() {
        val period = rule.motionPeriod.coerceIn(1, 60) * 1000L
        val v = stage
        fun loop(a: ObjectAnimator, interp: android.animation.TimeInterpolator = AccelerateDecelerateInterpolator()) =
            a.apply {
                duration = period
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                interpolator = interp
            }

        val anim: ObjectAnimator? = when (rule.motion) {
            Rule.MOTION_BREATHE -> loop(ObjectAnimator.ofPropertyValuesHolder(v,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.08f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.08f)))
            Rule.MOTION_FLOAT -> loop(ObjectAnimator.ofFloat(v, View.TRANSLATION_Y, -areaH * 0.03f, areaH * 0.03f))
            Rule.MOTION_SWAY -> loop(ObjectAnimator.ofFloat(v, View.ROTATION, -5f, 5f))
            Rule.MOTION_BOUNCE -> loop(ObjectAnimator.ofFloat(v, View.TRANSLATION_Y, 0f, -areaH * 0.08f), DecelerateInterpolator()).apply {
                duration = period / 2
            }
            Rule.MOTION_SPIN -> ObjectAnimator.ofFloat(v, View.ROTATION, 0f, 360f).apply {
                duration = period
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
            }
            Rule.MOTION_KENBURNS -> loop(ObjectAnimator.ofPropertyValuesHolder(v,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.2f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.2f),
                PropertyValuesHolder.ofFloat(View.TRANSLATION_X, -areaW * 0.03f, areaW * 0.03f)),
                LinearInterpolator()).apply { duration = period * 4 }
            else -> null
        }
        anim?.let { animators.add(it); it.start() }
    }

    // ─────────────────────────── 倒數與關閉 ───────────────────────────

    private val tick = object : Runnable {
        override fun run() {
            if (!isShowing) return
            val left = endAt - SystemClock.elapsedRealtime()
            if (left <= 0) { dismiss(); return }
            val s = ceil(left / 1000.0).toInt()
            countdown?.text = "%d:%02d".format(s / 60, s % 60)
            handler.postDelayed(this, 250)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupTouch(r: View) {
        val mode = if (preview && rule.dismiss == Rule.DISMISS_NONE) Rule.DISMISS_LONG else rule.dismiss
        val detector = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (mode == Rule.DISMISS_DOUBLE) dismiss()
                return true
            }
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (mode == Rule.DISMISS_TAP) dismiss()
                return true
            }
        })
        val holdMs = rule.longPressSec.coerceIn(1, 30) * 1000L
        var downAt = 0L
        val progress = object : Runnable {
            override fun run() {
                if (!isShowing || downAt == 0L) return
                val p = (SystemClock.elapsedRealtime() - downAt).toFloat() / holdMs
                pressBar?.progress = (p * 1000).toInt()
                if (p >= 1f) dismiss() else handler.postDelayed(this, 30)
            }
        }
        r.setOnTouchListener { _, e ->
            detector.onTouchEvent(e)
            if (mode == Rule.DISMISS_LONG) {
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downAt = SystemClock.elapsedRealtime()
                        pressBar?.visibility = View.VISIBLE
                        handler.post(progress)
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        downAt = 0L
                        handler.removeCallbacks(progress)
                        pressBar?.progress = 0
                        pressBar?.visibility = View.INVISIBLE
                    }
                }
            }
            true   // 吃掉觸控，下面的 App 收不到
        }
    }

    /** 淡出後移除 */
    fun dismiss() {
        if (!isShowing) return
        isShowing = false
        stopAll()
        val r = root
        if (r == null) { onDone(); return }
        r.animate().alpha(0f).setDuration(300).withEndAction {
            try { wm.removeView(r) } catch (_: Exception) {}
            root = null
            onDone()
        }.start()
    }

    /** 立即移除（服務被銷毀時用） */
    fun removeNow() {
        isShowing = false
        stopAll()
        root?.let { try { wm.removeViewImmediate(it) } catch (_: Exception) {} }
        root = null
    }

    private fun stopAll() {
        handler.removeCallbacksAndMessages(null)
        animators.forEach { it.cancel() }
        animators.clear()
        loaded.forEach { (it as? AnimatedImageDrawable)?.stop() }
    }

    // ─────────────────────────── 小工具 ───────────────────────────

    private fun dp(v: Int) = (v * ctx.resources.displayMetrics.density).toInt()

    private fun withAlpha(color: Int, percent: Int) =
        Color.argb(percent.coerceIn(0, 100) * 255 / 100, Color.red(color), Color.green(color), Color.blue(color))

    private fun isLight(c: Int) = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000 > 160
}
