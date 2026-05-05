package com.anupam.das.authenticpalm.utils

import android.graphics.Bitmap
import android.graphics.Color
import androidx.camera.core.ImageProxy
import java.nio.ByteBuffer
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class BlurDetectionHelper @Inject constructor() {

    companion object {
        // Score below this = image is blurred
        const val BLUR_THRESHOLD        = 100f
        const val SHARP_THRESHOLD       = 300f
        const val SAMPLE_STEP           = 4    // sample every 4th pixel
    }

    // Check blur from ImageProxy (live camera frame)
    fun getBlurScore(image: ImageProxy): Float {
        val buffer: ByteBuffer = image.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.rewind()
        buffer.get(bytes)

        return calculateLaplacianVariance(
            bytes  = bytes,
            width  = image.width,
            height = image.height
        )
    }

    // Check blur from Bitmap (post-capture check)
    fun getBlurScoreFromBitmap(bitmap: Bitmap): Float {
        val width  = bitmap.width
        val height = bitmap.height
        val bytes  = bitmapToGrayscaleBytes(bitmap)

        return calculateLaplacianVariance(bytes, width, height)
    }

    // Laplacian Variance — core blur algorithm//
    // Higher = sharper | Lower = more blurred...(test)

    private fun calculateLaplacianVariance(
        bytes: ByteArray,
        width: Int,
        height: Int
    ): Float {
        var sum       = 0.0
        var sumSq     = 0.0
        var count     = 0

        for (y in 1 until height - 1 step SAMPLE_STEP) {
            for (x in 1 until width - 1 step SAMPLE_STEP) {
                val idx = y * width + x

                if (idx + width + 1 >= bytes.size ||
                    idx - width - 1 < 0) continue

                val center = bytes[idx].toInt() and 0xFF
                val top    = bytes[idx - width].toInt() and 0xFF
                val bottom = bytes[idx + width].toInt() and 0xFF
                val left   = bytes[idx - 1].toInt() and 0xFF
                val right  = bytes[idx + 1].toInt() and 0xFF

                // Laplacian kernel
                val laplacian = (-4 * center + top + bottom + left + right).toDouble()

                sum   += laplacian
                sumSq += laplacian * laplacian
                count++
            }
        }

        if (count == 0) return 0f

        val mean     = sum / count
        val variance = (sumSq / count) - (mean * mean)
        return variance.toFloat()
    }

    // Convert Bitmap to grayscale byte array...
    private fun bitmapToGrayscaleBytes(bitmap: Bitmap): ByteArray {
        val width  = bitmap.width
        val height = bitmap.height
        val bytes  = ByteArray(width * height)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val pixel = bitmap.getPixel(x, y)
                // Standard luminance formula
                val gray = (0.299 * Color.red(pixel) +
                        0.587 * Color.green(pixel) +
                        0.114 * Color.blue(pixel)).toInt()
                bytes[y * width + x] = gray.toByte()
            }
        }
        return bytes
    }

    // //Blur Classification

    fun isBlurred(score: Float): Boolean = score < BLUR_THRESHOLD

    fun isSharp(score: Float): Boolean = score >= SHARP_THRESHOLD

    fun getBlurLabel(score: Float): String {
        return when {
            score < BLUR_THRESHOLD  -> "Blurred"
            score < SHARP_THRESHOLD -> "Acceptable"
            else                    -> "Sharp"
        }
    }

    fun getBlurMessage(score: Float): String? {
        return if (isBlurred(score)) {
            "Image is blurry. Please hold steady and recapture."
        } else null
    }
}