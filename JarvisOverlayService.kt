package com.jarvis.ai.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.animation.ValueAnimator
import kotlin.math.cos
import kotlin.math.sin

/**
 * Displays the glowing circular holographic JARVIS ring directly over ANY app/screen
 * whenever "Hey Jarvis" is detected — no need to manually reopen MainActivity!
 *
 * Requires the standard Android "Display over other apps" permission (SYSTEM_ALERT_WINDOW).
 * Tap the ring anytime to dismiss it immediately.
 */
class JarvisOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: HolographicOverlayView? = null
    private val handler = Handler(Looper.getMainLooper())
    private val autoDismissRunnable = Runnable { removeOverlayAndStop() }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_HIDE) {
            removeOverlayAndStop()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val stateTag = intent?.getStringExtra(EXTRA_STATE_TAG) ?: "LISTENING..."
        val caption = intent?.getStringExtra(EXTRA_CAPTION) ?: "Listening..."
        val autoHideMs = intent?.getLongExtra(EXTRA_AUTO_HIDE_MS, 6_500L) ?: 6_500L

        if (overlayView == null) {
            showOverlay(stateTag, caption)
        } else {
            overlayView?.updateContent(stateTag, caption)
        }

        handler.removeCallbacks(autoDismissRunnable)
        handler.postDelayed(autoDismissRunnable, autoHideMs)
        return START_NOT_STICKY
    }

    private fun showOverlay(stateTag: String, caption: String) {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val density = resources.displayMetrics.density
        val view = HolographicOverlayView(this, stateTag, caption).apply {
            setOnClickListener { removeOverlayAndStop() }
        }

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        @Suppress("DEPRECATION")
        val params = WindowManager.LayoutParams(
            (280 * density).toInt(),
            (300 * density).toInt(),
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        runCatching {
            windowManager?.addView(view, params)
            overlayView = view
        }.onFailure {
            stopSelf()
        }
    }

    private fun removeOverlayAndStop() {
        handler.removeCallbacks(autoDismissRunnable)
        overlayView?.let { view ->
            view.stopAnimation()
            runCatching { windowManager?.removeView(view) }
        }
        overlayView = null
        stopSelf()
    }

    override fun onDestroy() {
        removeOverlayAndStop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private class HolographicOverlayView(
        context: Context,
        private var stateTag: String,
        private var caption: String
    ) : View(context) {

        private var rotationDeg = 0f
        private val animator = ValueAnimator.ofFloat(0f, 360f).apply {
            duration = 3_200L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                rotationDeg = it.animatedValue as Float
                invalidate()
            }
            start()
        }

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 6, 9, 15)
        }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(110, 34, 211, 238)
            strokeWidth = 2.5f
        }
        private val ringOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(220, 56, 189, 248)
            strokeWidth = 6f
            strokeCap = Paint.Cap.ROUND
        }
        private val ringInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(230, 34, 211, 238)
            strokeWidth = 4f
            strokeCap = Paint.Cap.ROUND
        }
        private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 14, 165, 233)
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(125, 211, 252)
        }
        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(34, 211, 238)
            textAlign = Paint.Align.CENTER
            textSize = 32f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        private val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(241, 245, 249)
            textAlign = Paint.Align.CENTER
            textSize = 26f
        }

        fun updateContent(newState: String, newCaption: String) {
            stateTag = newState
            caption = newCaption.take(54)
            invalidate()
        }

        fun stopAnimation() {
            animator.cancel()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val cx = w / 2f
            val cy = h * 0.42f
            val density = resources.displayMetrics.density
            val outerR = 76f * density
            val innerR = 54f * density

            // Rounded translucent dark backing card
            val cardRect = RectF(8f, 8f, w - 8f, h - 8f)
            canvas.drawRoundRect(cardRect, 48f, 48f, bgPaint)
            canvas.drawRoundRect(cardRect, 48f, 48f, borderPaint)

            // Pulsing central core glow
            val pulse = 1f + 0.08f * sin(Math.toRadians((rotationDeg * 2f).toDouble())).toFloat()
            canvas.drawCircle(cx, cy, 34f * density * pulse, corePaint)

            // Outer counter-rotating arcs
            val outerRect = RectF(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
            canvas.save()
            canvas.rotate(rotationDeg, cx, cy)
            canvas.drawArc(outerRect, 0f, 95f, false, ringOuterPaint)
            canvas.drawArc(outerRect, 125f, 75f, false, ringOuterPaint)
            canvas.drawArc(outerRect, 230f, 100f, false, ringOuterPaint)
            canvas.restore()

            // Inner opposite-rotating arcs
            val innerRect = RectF(cx - innerR, cy - innerR, cx + innerR, cy + innerR)
            canvas.save()
            canvas.rotate(-rotationDeg * 1.4f, cx, cy)
            canvas.drawArc(innerRect, 20f, 120f, false, ringInnerPaint)
            canvas.drawArc(innerRect, 190f, 120f, false, ringInnerPaint)
            canvas.restore()

            // Orbital particles
            for (i in 0 until 6) {
                val angle = Math.toRadians((rotationDeg + i * 60f).toDouble())
                val pr = outerR + 12f * density
                canvas.drawCircle(
                    cx + pr * cos(angle).toFloat(),
                    cy + pr * sin(angle).toFloat(),
                    3.2f * density,
                    dotPaint
                )
            }

            // State & short caption
            titlePaint.textSize = 13f * density
            captionPaint.textSize = 11.5f * density
            canvas.drawText(stateTag, cx, h - 52f * density, titlePaint)
            canvas.drawText(caption, cx, h - 28f * density, captionPaint)
        }
    }

    companion object {
        private const val ACTION_SHOW = "com.jarvis.ai.overlay.SHOW"
        private const val ACTION_HIDE = "com.jarvis.ai.overlay.HIDE"
        private const val EXTRA_STATE_TAG = "extra_state_tag"
        private const val EXTRA_CAPTION = "extra_caption"
        private const val EXTRA_AUTO_HIDE_MS = "extra_auto_hide_ms"

        fun show(
            context: Context,
            stateTag: String,
            caption: String,
            autoHideMs: Long = 6_500L
        ) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, JarvisOverlayService::class.java).apply {
                action = ACTION_SHOW
                putExtra(EXTRA_STATE_TAG, stateTag)
                putExtra(EXTRA_CAPTION, caption)
                putExtra(EXTRA_AUTO_HIDE_MS, autoHideMs)
            }
            runCatching { context.startService(intent) }
        }

        fun hide(context: Context) {
            val intent = Intent(context, JarvisOverlayService::class.java).apply {
                action = ACTION_HIDE
            }
            runCatching { context.startService(intent) }
        }
    }
}
