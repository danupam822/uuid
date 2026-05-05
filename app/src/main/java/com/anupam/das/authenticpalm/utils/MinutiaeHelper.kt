package com.anupam.das.authenticpalm.utils


import android.graphics.Bitmap
import android.graphics.Color
import com.anupam.das.authenticpalm.data.model.FingerSide
import com.anupam.das.authenticpalm.data.model.MinutiaePoint
import com.anupam.das.authenticpalm.data.model.PalmSide

import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.sqrt

@Singleton
class MinutiaeHelper @Inject constructor() {

    companion object {
        const val MATCH_THRESHOLD       = 0.65f   // 65% match = valid
        const val MINUTIAE_SAMPLE_STEP  = 8
        const val MAX_MINUTIAE_POINTS   = 50
    }

    // -------------------------------------------------------
    // Extract Minutiae Points from Palm Bitmap
    // -------------------------------------------------------

    fun extractMinutiaeFromPalm(bitmap: Bitmap): List<MinutiaePoint> {
        return extractMinutiaePoints(bitmap, fingerIndex = -1)  // -1 = whole palm
    }

    // -------------------------------------------------------
    // Extract Minutiae Points from Finger Bitmap
    // -------------------------------------------------------

    fun extractMinutiaeFromFinger(bitmap: Bitmap): List<MinutiaePoint> {
        return extractMinutiaePoints(bitmap, fingerIndex = 0)
    }

    // -------------------------------------------------------
    // Core Minutiae Extraction — Ridge endings & bifurcations
    // -------------------------------------------------------

    private fun extractMinutiaePoints(
        bitmap: Bitmap,
        fingerIndex: Int
    ): List<MinutiaePoint> {
        val width  = bitmap.width
        val height = bitmap.height
        val points = mutableListOf<MinutiaePoint>()

        // Convert to grayscale + apply threshold
        val grayBitmap = toGrayscale(bitmap)

        for (y in MINUTIAE_SAMPLE_STEP until height - MINUTIAE_SAMPLE_STEP
                step MINUTIAE_SAMPLE_STEP) {
            for (x in MINUTIAE_SAMPLE_STEP until width - MINUTIAE_SAMPLE_STEP
                    step MINUTIAE_SAMPLE_STEP) {

                val pixel = grayBitmap.getPixel(x, y)
                val gray  = Color.red(pixel) // grayscale R=G=B

                // Only process dark ridges (fingerprint ridges are dark)
                if (gray > 128) continue

                // Count dark neighbors (crossing number algorithm)
                val crossingNumber = calculateCrossingNumber(grayBitmap, x, y)

                val type = when (crossingNumber) {
                    1 -> "ridge_ending"
                    3 -> "bifurcation"
                    else -> continue
                }

                points.add(
                    MinutiaePoint(
                        x           = x.toFloat() / width,   // normalize 0-1
                        y           = y.toFloat() / height,
                        fingerIndex = fingerIndex,
                        angle       = calculateRidgeAngle(grayBitmap, x, y),
                        type        = type
                    )
                )

                if (points.size >= MAX_MINUTIAE_POINTS) break
            }
            if (points.size >= MAX_MINUTIAE_POINTS) break
        }

        return points
    }

    // -------------------------------------------------------
    // Crossing Number — detects ridge endings & bifurcations
    // -------------------------------------------------------

    private fun calculateCrossingNumber(bitmap: Bitmap, x: Int, y: Int): Int {
        // 8 neighbors in clockwise order
        val neighbors = listOf(
            Pair(x - 1, y - 1), Pair(x, y - 1), Pair(x + 1, y - 1),
            Pair(x + 1, y),
            Pair(x + 1, y + 1), Pair(x, y + 1), Pair(x - 1, y + 1),
            Pair(x - 1, y)
        )

        var crossings = 0
        for (i in neighbors.indices) {
            val curr = getPixelValue(bitmap, neighbors[i].first, neighbors[i].second)
            val next = getPixelValue(bitmap, neighbors[(i + 1) % 8].first, neighbors[(i + 1) % 8].second)
            crossings += abs(curr - next)
        }

        return crossings / 2
    }

    private fun getPixelValue(bitmap: Bitmap, x: Int, y: Int): Int {
        if (x < 0 || y < 0 || x >= bitmap.width || y >= bitmap.height) return 0
        val pixel = bitmap.getPixel(x, y)
        return if (Color.red(pixel) < 128) 1 else 0
    }

    // -------------------------------------------------------
    // Ridge Angle Estimation
    // -------------------------------------------------------

    private fun calculateRidgeAngle(bitmap: Bitmap, x: Int, y: Int): Float {
        val dx = getPixelValue(bitmap, x + 1, y) - getPixelValue(bitmap, x - 1, y)
        val dy = getPixelValue(bitmap, x, y + 1) - getPixelValue(bitmap, x, y - 1)
        return Math.toDegrees(Math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
    }

    // -------------------------------------------------------
    // Validate Finger Minutiae vs Palm Minutiae
    // -------------------------------------------------------

    fun validateFingerAgainstPalm(
        fingerMinutiae: List<MinutiaePoint>,
        palmMinutiae: List<MinutiaePoint>,
        fingerIndex: Int
    ): Boolean {
        if (fingerMinutiae.isEmpty() || palmMinutiae.isEmpty()) return false

        // Filter palm minutiae for this finger region
        val palmFingerPoints = palmMinutiae.filter {
            it.fingerIndex == fingerIndex || it.fingerIndex == -1
        }

        if (palmFingerPoints.isEmpty()) return false

        var matchCount = 0
        for (fingerPoint in fingerMinutiae) {
            for (palmPoint in palmFingerPoints) {
                if (isPointMatch(fingerPoint, palmPoint)) {
                    matchCount++
                    break
                }
            }
        }

        val matchRatio = matchCount.toFloat() / fingerMinutiae.size
        return matchRatio >= MATCH_THRESHOLD
    }

    // -------------------------------------------------------
    // Point Match — distance + angle similarity
    // -------------------------------------------------------

    private fun isPointMatch(
        p1: MinutiaePoint,
        p2: MinutiaePoint,
        distanceThreshold: Float = 0.05f,
        angleThreshold: Float    = 15f
    ): Boolean {
        val distance = sqrt(
            ((p1.x - p2.x) * (p1.x - p2.x) +
                    (p1.y - p2.y) * (p1.y - p2.y)).toDouble()
        ).toFloat()

        val angleDiff = abs(p1.angle - p2.angle)
        return distance < distanceThreshold &&
                angleDiff < angleThreshold &&
                p1.type == p2.type
    }

    // -------------------------------------------------------
    // Detect Palm Side (FRONT vs DORSAL)
    // -------------------------------------------------------

    fun detectPalmSide(bitmap: Bitmap): PalmSide {
        // Analyze skin texture — palm side has more ridge patterns
        val ridgeDensity = calculateRidgeDensity(bitmap)
        return if (ridgeDensity > 0.15f) PalmSide.FRONT else PalmSide.DORSAL
    }

    // -------------------------------------------------------
    // Detect Finger Side (PALM_SIDE vs DORSAL)
    // -------------------------------------------------------

    fun detectFingerSide(bitmap: Bitmap): FingerSide {
        val ridgeDensity = calculateRidgeDensity(bitmap)
        return if (ridgeDensity > 0.12f) FingerSide.PALM_SIDE else FingerSide.DORSAL
    }

    // -------------------------------------------------------
    // Ridge Density — ratio of dark pixels (ridges)
    // -------------------------------------------------------

    private fun calculateRidgeDensity(bitmap: Bitmap): Float {
        val gray       = toGrayscale(bitmap)
        val width      = gray.width
        val height     = gray.height
        var darkPixels = 0
        var total      = 0

        for (y in 0 until height step 4) {
            for (x in 0 until width step 4) {
                val pixel = gray.getPixel(x, y)
                if (Color.red(pixel) < 128) darkPixels++
                total++
            }
        }

        return if (total > 0) darkPixels.toFloat() / total else 0f
    }

    // -------------------------------------------------------
    // Convert Bitmap to Grayscale
    // -------------------------------------------------------

    private fun toGrayscale(bitmap: Bitmap): Bitmap {
        val result = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val gray  = (0.299 * Color.red(pixel) +
                        0.587 * Color.green(pixel) +
                        0.114 * Color.blue(pixel)).toInt()
                result.setPixel(x, y, Color.rgb(gray, gray, gray))
            }
        }
        return result
    }
}