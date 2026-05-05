package com.anupam.das.authenticpalm.data.repo


import android.graphics.Bitmap
import com.anupam.das.authenticpalm.data.model.FingerData
import com.anupam.das.authenticpalm.data.model.FingerSide
import com.anupam.das.authenticpalm.data.model.FingerType
import com.anupam.das.authenticpalm.data.model.FingerValidationResult
import com.anupam.das.authenticpalm.data.model.HandType
import com.anupam.das.authenticpalm.data.model.PalmData
import com.anupam.das.authenticpalm.utils.MinutiaeHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DetectionRepository @Inject constructor(
    private val minutiaeHelper: MinutiaeHelper
) {

    /// Session State — holds current palm + all fingers

    private val _currentPalmData = MutableStateFlow<PalmData?>(null)
    val currentPalmData: StateFlow<PalmData?> = _currentPalmData.asStateFlow()

    private val _capturedFingers = MutableStateFlow<List<FingerData>>(emptyList())
    val capturedFingers: StateFlow<List<FingerData>> = _capturedFingers.asStateFlow()

    suspend fun detectPalm(
        bitmap: Bitmap,
        handType: HandType,
        imagePath: String
    ): Result<PalmData> = withContext(Dispatchers.Default) {
        try {
            // Extract minutiae points from palm bitmap
            val minutiaePoints = minutiaeHelper.extractMinutiaeFromPalm(bitmap)

            // Detect palm side (FRONT vs DORSAL)
            val palmSide = minutiaeHelper.detectPalmSide(bitmap)

            val palmData = PalmData(
                handType       = handType,
                palmSide       = palmSide,
                minutiaePoints = minutiaePoints,
                imagePath      = imagePath,
                timestamp      = System.currentTimeMillis()
            )

            _currentPalmData.value = palmData
            Result.success(palmData)

        } catch (e: Exception) {
            Result.failure(Exception("Palm detection failed: ${e.message}"))
        }
    }

    // -------------------------------------------------------
    // Finger Detection + Validation against Palm Minutiae
    // -------------------------------------------------------

    suspend fun detectAndValidateFinger(
        bitmap: Bitmap,
        fingerType: FingerType,
        handType: HandType,
        imagePath: String,
        blurScore: Float,
        brightnessScore: Float,
        focusDistance: Float
    ): Result<FingerValidationResult> = withContext(Dispatchers.Default) {
        try {
            val palmData = _currentPalmData.value
                ?: return@withContext Result.failure(
                    Exception("No palm detected. Please detect palm first.")
                )

            // 1. Check hand type matches
            if (palmData.handType != handType) {
                return@withContext Result.success(FingerValidationResult.WrongHand)
            }

            // 2. Extract minutiae from finger
            val fingerMinutiae = minutiaeHelper.extractMinutiaeFromFinger(bitmap)

            // 3. Detect finger side
            val fingerSide = minutiaeHelper.detectFingerSide(bitmap)
            if (fingerSide == FingerSide.DORSAL) {
                return@withContext Result.success(FingerValidationResult.DorsalSide)
            }

            // 4. Validate finger minutiae against palm minutiae
            val isMatched = minutiaeHelper.validateFingerAgainstPalm(
                fingerMinutiae = fingerMinutiae,
                palmMinutiae   = palmData.minutiaePoints,
                fingerIndex    = fingerType.index
            )

            if (!isMatched) {
                return@withContext Result.success(FingerValidationResult.NoMatch)
            }

            // 5. Save finger data to session
            val fingerData = FingerData(
                fingerType      = fingerType,
                handType        = handType,
                fingerSide      = fingerSide,
                minutiaePoints  = fingerMinutiae,
                imagePath       = imagePath,
                blurScore       = blurScore,
                brightnessScore = brightnessScore,
                focusDistance   = focusDistance,
                isMatched       = true
            )

            val updatedList = _capturedFingers.value.toMutableList()
            updatedList.add(fingerData)
            _capturedFingers.value = updatedList

            Result.success(FingerValidationResult.Matched(fingerType))

        } catch (e: Exception) {
            Result.failure(Exception("Finger detection failed: ${e.message}"))
        }
    }

    // -------------------------------------------------------
    // Getters
    // -------------------------------------------------------

    fun getCapturedFingerCount(): Int = _capturedFingers.value.size

    fun getNextFingerType(): FingerType? {
        val captured = _capturedFingers.value.map { it.fingerType }
        return FingerType.values().firstOrNull { it !in captured }
    }

    fun getFingerProgress(): String {
        val count = getCapturedFingerCount()
        return "$count/${FingerType.values().size}"
    }

    fun isAllFingersScanned(): Boolean {
        return _capturedFingers.value.size == FingerType.values().size
    }

    // -------------------------------------------------------
    // Reset session
    // -------------------------------------------------------

    fun clearSession() {
        _currentPalmData.value  = null
        _capturedFingers.value  = emptyList()
    }
}