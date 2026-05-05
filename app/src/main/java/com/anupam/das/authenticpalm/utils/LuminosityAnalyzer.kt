package com.anupam.das.authenticpalm.utils

import android.annotation.SuppressLint
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureResult
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import com.anupam.das.authenticpalm.data.model.CameraAnalysisData
import com.anupam.das.authenticpalm.data.model.CameraType
import com.anupam.das.authenticpalm.data.model.LightCondition

import java.nio.ByteBuffer

class LuminosityAnalyzer(
    private val deviceId: String,
    private val cameraType: CameraType,
    private val onAnalysisResult: (CameraAnalysisData) -> Unit
) : ImageAnalysis.Analyzer {

    companion object {
        // Brightness thresholds (0–255 range)
        const val LOW_LIGHT_THRESHOLD    = 60f
        const val BRIGHT_LIGHT_THRESHOLD = 200f

        // Blur threshold (Laplacian variance)
        const val BLUR_THRESHOLD = 100f
    }

    // -------------------------------------------------------
    // Core Analyze — called per frame by CameraX
    // -------------------------------------------------------

    @SuppressLint("UnsafeOptInUsageError")
    override fun analyze(image: ImageProxy) {
        try {
            val brightnessScore = calculateBrightness(image)
            val blurScore       = calculateBlurScore(image)
            val lightCondition  = classifyLight(brightnessScore)

            val analysisData = CameraAnalysisData(
                deviceId        = deviceId,
                brightnessScore = brightnessScore,
                lightCondition  = lightCondition,
                cameraType      = cameraType,
                focalLength     = 0f,   // updated via CameraInfo below
                apertureScore   = 0f,
                focusDistance   = 0f,
                blurScore       = blurScore
            )

            onAnalysisResult(analysisData)

        } finally {
            image.close() // always close to release buffer
        }
    }

    // -------------------------------------------------------
    // Brightness — average luma from Y plane (YUV_420_888)
    // -------------------------------------------------------

    private fun calculateBrightness(image: ImageProxy): Float {
        val buffer: ByteBuffer = image.planes[0].buffer // Y plane = luma
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)

        var totalLuma = 0L
        for (byte in bytes) {
            totalLuma += (byte.toInt() and 0xFF)
        }

        return if (bytes.isNotEmpty()) {
            (totalLuma.toFloat() / bytes.size)
        } else 0f
    }

    // -------------------------------------------------------
    // Blur Score — Laplacian variance on Y plane
    // Higher score = sharper image
    // -------------------------------------------------------

    private fun calculateBlurScore(image: ImageProxy): Float {
        val buffer: ByteBuffer = image.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.rewind()
        buffer.get(bytes)

        val width  = image.width
        val height = image.height

        // Sample every 4th pixel to reduce computation
        val step = 4
        var sumOfSquares = 0.0
        var count = 0

        for (y in 1 until height - 1 step step) {
            for (x in 1 until width - 1 step step) {
                val idx = y * width + x

                if (idx + width + 1 >= bytes.size || idx - width - 1 < 0) continue

                val center = bytes[idx].toInt() and 0xFF
                val top    = bytes[idx - width].toInt() and 0xFF
                val bottom = bytes[idx + width].toInt() and 0xFF
                val left   = bytes[idx - 1].toInt() and 0xFF
                val right  = bytes[idx + 1].toInt() and 0xFF

                // Laplacian kernel: -4*center + top + bottom + left + right
                val laplacian = (-4 * center + top + bottom + left + right).toDouble()
                sumOfSquares += laplacian * laplacian
                count++
            }
        }

        return if (count > 0) (sumOfSquares / count).toFloat() else 0f
    }

    // -------------------------------------------------------
    // Light Classification
    // -------------------------------------------------------

    private fun classifyLight(brightness: Float):
            LightCondition {
        return when {
            brightness < LOW_LIGHT_THRESHOLD    -> LightCondition.LOW_LIGHT
            brightness > BRIGHT_LIGHT_THRESHOLD -> LightCondition.BRIGHT_LIGHT
            else                                -> LightCondition.NORMAL_LIGHT
        }
    }

    // -------------------------------------------------------
    // Check if image is blurred
    // -------------------------------------------------------

    fun isBlurred(blurScore: Float): Boolean {
        return blurScore < BLUR_THRESHOLD
    }
}