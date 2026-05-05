package com.anupam.das.authenticpalm.ui.custom


import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import com.anupam.das.authenticpalm.data.model.MinutiaePoint

class FingerOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    // -------------------------------------------------------
    // Paints
    // -------------------------------------------------------

    private val dimPaint = Paint().apply {
        color = Color.parseColor("#BB000000")
        style = Paint.Style.FILL
    }

    private val ovalBorderPaint = Paint().apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 3f
        isAntiAlias = true
        pathEffect = DashPathEffect(floatArrayOf(18f, 9f), 0f)
    }

    private val scanLinePaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        isAntiAlias = true
    }

    private val minutiaePaint = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private val successPaint = Paint().apply {
        color = Color.parseColor("#4CAF50")
        style = Paint.Style.STROKE
        strokeWidth = 5f
        isAntiAlias = true
    }

    private val errorPaint = Paint().apply {
        color = Color.parseColor("#F44336")
        style = Paint.Style.STROKE
        strokeWidth = 5f
        isAntiAlias = true
    }

    // -------------------------------------------------------
    // State
    // -------------------------------------------------------

    private val ovalRect       = RectF()
    private var scanLineY      = 0f
    private var isScanning     = false
    private var matchState     = MatchState.IDLE
    private var minutiaePoints: List<MinutiaePoint> = emptyList()
    private var scanAnimator: ValueAnimator? = null

    enum class MatchState { IDLE, SCANNING, MATCHED, ERROR }

    // -------------------------------------------------------
    // Draw
    // -------------------------------------------------------

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()

        // Centered oval — 55% width, 40% height
        val ovalW = w * 0.55f
        val ovalH = h * 0.40f
        val left  = (w - ovalW) / 2f
        val top   = (h - ovalH) / 2f
        ovalRect.set(left, top, left + ovalW, top + ovalH)

        // 1. Blurred dim layer (outside oval)
        drawDimLayer(canvas, w, h)

        // 2. Oval border — color changes by state
        updateBorderByState()
        canvas.drawOval(ovalRect, ovalBorderPaint)

        // 3. Scan line inside oval
        if (isScanning) drawScanLine(canvas)

        // 4. Minutiae dots
        if (minutiaePoints.isNotEmpty()) drawMinutiaePoints(canvas)

        // 5. State icon (tick / cross)
        when (matchState) {
            MatchState.MATCHED -> drawSuccessTick(canvas)
            MatchState.ERROR   -> drawErrorCross(canvas)
            else               -> Unit
        }
    }

    // -------------------------------------------------------
    // Dim outside oval using Path xor
    // -------------------------------------------------------

    private fun drawDimLayer(canvas: Canvas, w: Float, h: Float) {
        val path = Path().apply {
            addRect(0f, 0f, w, h, Path.Direction.CW)
            addOval(ovalRect, Path.Direction.CCW)
        }
        canvas.drawPath(path, dimPaint)
    }

    // -------------------------------------------------------
    // Border color based on match state
    // -------------------------------------------------------

    private fun updateBorderByState() {
        ovalBorderPaint.color = when (matchState) {
            MatchState.MATCHED  -> Color.parseColor("#4CAF50")
            MatchState.ERROR    -> Color.parseColor("#F44336")
            MatchState.SCANNING -> Color.parseColor("#2196F3")
            MatchState.IDLE     -> Color.WHITE
        }
        ovalBorderPaint.pathEffect = when (matchState) {
            MatchState.MATCHED,
            MatchState.ERROR -> null
            else             -> DashPathEffect(floatArrayOf(18f, 9f), 0f)
        }
    }

    // -------------------------------------------------------
    // Animated scan line inside oval
    // -------------------------------------------------------

    private fun drawScanLine(canvas: Canvas) {
        // Gradient scan line
        val gradient = LinearGradient(
            ovalRect.left, scanLineY,
            ovalRect.right, scanLineY,
            intArrayOf(
                Color.TRANSPARENT,
                Color.parseColor("#882196F3"),
                Color.parseColor("#CC2196F3"),
                Color.parseColor("#882196F3"),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.2f, 0.5f, 0.8f, 1f),
            Shader.TileMode.CLAMP
        )
        scanLinePaint.shader = gradient
        canvas.drawLine(ovalRect.left, scanLineY, ovalRect.right, scanLineY, scanLinePaint)
    }

    // -------------------------------------------------------
    // Minutiae dots inside oval
    // -------------------------------------------------------

    private fun drawMinutiaePoints(canvas: Canvas) {
        val ovalW = ovalRect.width()
        val ovalH = ovalRect.height()

        for (point in minutiaePoints) {
            val px = ovalRect.left + (point.x * ovalW)
            val py = ovalRect.top  + (point.y * ovalH)

            minutiaePaint.color = when (point.type) {
                "ridge_ending" -> Color.parseColor("#4CAF50")
                "bifurcation"  -> Color.parseColor("#03A9F4")
                else           -> Color.WHITE
            }
            canvas.drawCircle(px, py, 3.5f, minutiaePaint)
        }
    }

    // -------------------------------------------------------
    // Success Tick
    // -------------------------------------------------------

    private fun drawSuccessTick(canvas: Canvas) {
        val cx   = ovalRect.centerX()
        val cy   = ovalRect.centerY()
        val size = 40f

        val path = Path().apply {
            moveTo(cx - size, cy)
            lineTo(cx - size * 0.3f, cy + size * 0.6f)
            lineTo(cx + size, cy - size * 0.6f)
        }
        canvas.drawPath(path, successPaint)
    }

    // -------------------------------------------------------
    // Error Cross
    // -------------------------------------------------------

    private fun drawErrorCross(canvas: Canvas) {
        val cx   = ovalRect.centerX()
        val cy   = ovalRect.centerY()
        val size = 35f

        canvas.drawLine(cx - size, cy - size, cx + size, cy + size, errorPaint)
        canvas.drawLine(cx + size, cy - size, cx - size, cy + size, errorPaint)
    }

    // -------------------------------------------------------
    // Scan Line Animation — ValueAnimator
    // -------------------------------------------------------

    private fun startScanAnimation() {
        scanAnimator?.cancel()
        scanAnimator = ValueAnimator.ofFloat(
            ovalRect.top,
            ovalRect.bottom
        ).apply {
            duration       = 1500
            repeatCount    = ValueAnimator.INFINITE
            repeatMode     = ValueAnimator.RESTART
            interpolator   = LinearInterpolator()
            addUpdateListener { animator ->
                scanLineY = animator.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun stopScanAnimation() {
        scanAnimator?.cancel()
        scanAnimator = null
        invalidate()
    }

    // -------------------------------------------------------
    // Public API
    // -------------------------------------------------------

    fun startScanning() {
        isScanning   = true
        matchState   = MatchState.SCANNING
        minutiaePoints = emptyList()
        startScanAnimation()
    }

    fun stopScanning() {
        isScanning = false
        stopScanAnimation()
    }

    fun showMatchSuccess(points: List<MinutiaePoint> = emptyList()) {
        isScanning     = false
        matchState     = MatchState.MATCHED
        minutiaePoints = points
        stopScanAnimation()
        invalidate()
    }

    fun showMatchError() {
        isScanning = false
        matchState = MatchState.ERROR
        stopScanAnimation()
        invalidate()

        // Auto-reset after 2s
        postDelayed({ resetState() }, 2000)
    }

    fun resetState() {
        isScanning     = false
        matchState     = MatchState.IDLE
        minutiaePoints = emptyList()
        stopScanAnimation()
        invalidate()
    }

    // -------------------------------------------------------
    // Cleanup
    // -------------------------------------------------------

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        scanAnimator?.cancel()
    }
}