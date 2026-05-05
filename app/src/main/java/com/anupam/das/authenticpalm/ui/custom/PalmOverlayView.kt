package com.anupam.das.authenticpalm.ui.custom


import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import com.anupam.das.authenticpalm.data.model.MinutiaePoint

class PalmOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    // -------------------------------------------------------
    // Paints
    // -------------------------------------------------------

    private val overlayPaint = Paint().apply {
        color = Color.parseColor("#99000000")
        style = Paint.Style.FILL
    }

    private val borderPaint = Paint().apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 3f
        isAntiAlias = true
        pathEffect = DashPathEffect(floatArrayOf(20f, 10f), 0f)
    }

    private val cornerPaint = Paint().apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
        isAntiAlias = true
    }

    private val minutiaePaint = Paint().apply {
        color = Color.parseColor("#4CAF50")
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private val scanLinePaint = Paint().apply {
        color = Color.parseColor("#8800FF00")
        strokeWidth = 3f
        style = Paint.Style.STROKE
    }

    // -------------------------------------------------------
    // State
    // -------------------------------------------------------

    private var minutiaePoints: List<MinutiaePoint> = emptyList()
    private var isScanning = false
    private var scanLineY  = 0f
    private var isMatched  = false

    // Palm outline RectF (centered, 75% width)
    private val palmRect = RectF()

    // -------------------------------------------------------
    // Draw
    // -------------------------------------------------------

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()

        // Palm outline area
        val rectW = w * 0.75f
        val rectH = h * 0.55f
        val left  = (w - rectW) / 2f
        val top   = (h - rectH) / 2f
        palmRect.set(left, top, left + rectW, top + rectH)

        // 1. Darken everything outside palm rect
        drawDimmedOverlay(canvas, w, h)

        // 2. Dashed palm border
        canvas.drawRoundRect(palmRect, 24f, 24f, borderPaint)

        // 3. Corner accents
        drawCornerAccents(canvas)

        // 4. Scan line animation
        if (isScanning) drawScanLine(canvas)

        // 5. Minutiae dots
        if (minutiaePoints.isNotEmpty()) drawMinutiaePoints(canvas)
    }

    // -------------------------------------------------------
    // Dimmed overlay with transparent cut-out
    // -------------------------------------------------------

    private fun drawDimmedOverlay(canvas: Canvas, w: Float, h: Float) {
        val path = Path().apply {
            addRect(0f, 0f, w, h, Path.Direction.CW)
            addRoundRect(palmRect, 24f, 24f, Path.Direction.CCW)
        }
        canvas.drawPath(path, overlayPaint)
    }

    // -------------------------------------------------------
    // Corner L-shaped accents
    // -------------------------------------------------------

    private fun drawCornerAccents(canvas: Canvas) {
        val len = 40f
        val r   = 24f

        // Top-left
        canvas.drawLine(palmRect.left, palmRect.top + r, palmRect.left, palmRect.top + r + len, cornerPaint)
        canvas.drawLine(palmRect.left + r, palmRect.top, palmRect.left + r + len, palmRect.top, cornerPaint)

        // Top-right
        canvas.drawLine(palmRect.right, palmRect.top + r, palmRect.right, palmRect.top + r + len, cornerPaint)
        canvas.drawLine(palmRect.right - r, palmRect.top, palmRect.right - r - len, palmRect.top, cornerPaint)

        // Bottom-left
        canvas.drawLine(palmRect.left, palmRect.bottom - r, palmRect.left, palmRect.bottom - r - len, cornerPaint)
        canvas.drawLine(palmRect.left + r, palmRect.bottom, palmRect.left + r + len, palmRect.bottom, cornerPaint)

        // Bottom-right
        canvas.drawLine(palmRect.right, palmRect.bottom - r, palmRect.right, palmRect.bottom - r - len, cornerPaint)
        canvas.drawLine(palmRect.right - r, palmRect.bottom, palmRect.right - r - len, palmRect.bottom, cornerPaint)
    }

    // -------------------------------------------------------
    // Scan Line
    // -------------------------------------------------------

    private fun drawScanLine(canvas: Canvas) {
        canvas.drawLine(
            palmRect.left + 8f,
            scanLineY,
            palmRect.right - 8f,
            scanLineY,
            scanLinePaint
        )

        scanLineY += 4f
        if (scanLineY > palmRect.bottom) scanLineY = palmRect.top
        invalidate()
    }

    // -------------------------------------------------------
    // Minutiae Points
    // -------------------------------------------------------

    private fun drawMinutiaePoints(canvas: Canvas) {
        val rectW = palmRect.width()
        val rectH = palmRect.height()

        for (point in minutiaePoints) {
            val px = palmRect.left + (point.x * rectW)
            val py = palmRect.top  + (point.y * rectH)

            minutiaePaint.color = when (point.type) {
                "ridge_ending"  -> Color.parseColor("#4CAF50") // green
                "bifurcation"   -> Color.parseColor("#2196F3") // blue
                else            -> Color.WHITE
            }

            canvas.drawCircle(px, py, 4f, minutiaePaint)
        }
    }

    // -------------------------------------------------------
    // Public API
    // -------------------------------------------------------

    fun setMinutiaePoints(points: List<MinutiaePoint>) {
        minutiaePoints = points
        invalidate()
    }

    fun startScanning() {
        isScanning = true
        scanLineY  = palmRect.top
        invalidate()
    }

    fun stopScanning() {
        isScanning = false
        invalidate()
    }

    fun setMatched(matched: Boolean) {
        isMatched = matched
        borderPaint.color = if (matched) Color.GREEN else Color.WHITE
        invalidate()
    }

    fun reset() {
        minutiaePoints = emptyList()
        isScanning     = false
        isMatched      = false
        borderPaint.color = Color.WHITE
        invalidate()
    }
}