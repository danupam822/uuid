package com.anupam.das.authenticpalm.ui.finger


import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anupam.das.authenticpalm.data.model.CameraAnalysisData
import com.anupam.das.authenticpalm.data.model.CameraType
import com.anupam.das.authenticpalm.data.model.DetectionResult
import com.anupam.das.authenticpalm.data.model.FingerData
import com.anupam.das.authenticpalm.data.model.FingerSide
import com.anupam.das.authenticpalm.data.model.FingerType
import com.anupam.das.authenticpalm.data.model.FingerValidationResult
import com.anupam.das.authenticpalm.data.model.HandType
import com.anupam.das.authenticpalm.data.model.LightCondition
import com.anupam.das.authenticpalm.data.model.PalmData
import com.anupam.das.authenticpalm.data.repo.CameraAnalysisRepository
import com.anupam.das.authenticpalm.data.repo.DetectionRepository
import com.anupam.das.authenticpalm.data.repo.StorageRepository
import com.anupam.das.authenticpalm.utils.BlurDetectionHelper
import com.anupam.das.authenticpalm.utils.CameraAdjustmentHelper

import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FingerDetectionViewModel @Inject constructor(
    private val detectionRepository: DetectionRepository,
    private val storageRepository: StorageRepository,
    private val cameraAnalysisRepository: CameraAnalysisRepository,
    private val blurDetectionHelper: BlurDetectionHelper
) : ViewModel() {

    // -------------------------------------------------------
    // UI States
    // -------------------------------------------------------

    private val _fingerDetectionState =
        MutableStateFlow<DetectionResult<FingerData>>(DetectionResult.Idle)
    val fingerDetectionState: StateFlow<DetectionResult<FingerData>> =
        _fingerDetectionState.asStateFlow()

    private val _validationResult =
        MutableStateFlow<FingerValidationResult?>(null)
    val validationResult: StateFlow<FingerValidationResult?> =
        _validationResult.asStateFlow()

    private val _currentFingerType =
        MutableStateFlow(FingerType.THUMB)
    val currentFingerType: StateFlow<FingerType> =
        _currentFingerType.asStateFlow()

    private val _fingerProgress =
        MutableStateFlow("0/5")
    val fingerProgress: StateFlow<String> =
        _fingerProgress.asStateFlow()

    private val _capturedFingers =
        MutableStateFlow<List<FingerData>>(emptyList())
    val capturedFingers: StateFlow<List<FingerData>> =
        _capturedFingers.asStateFlow()

    private val _lightCondition =
        MutableStateFlow(LightCondition.NORMAL_LIGHT)
    val lightCondition: StateFlow<LightCondition> =
        _lightCondition.asStateFlow()

    private val _lightMessage =
        MutableStateFlow("")
    val lightMessage: StateFlow<String> =
        _lightMessage.asStateFlow()

    private val _errorMessage =
        MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> =
        _errorMessage.asStateFlow()

    private val _dorsalWarning =
        MutableStateFlow<String?>(null)
    val dorsalWarning: StateFlow<String?> =
        _dorsalWarning.asStateFlow()

    private val _toastMessage =
        MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> =
        _toastMessage.asStateFlow()

    private val _isAllFingersScanned =
        MutableStateFlow(false)
    val isAllFingersScanned: StateFlow<Boolean> =
        _isAllFingersScanned.asStateFlow()

    // -------------------------------------------------------
    // Session — current palm data
    // -------------------------------------------------------

    val currentPalmData: StateFlow<PalmData?> =
        detectionRepository.currentPalmData

    // -------------------------------------------------------
    // Init — set first finger from session
    // -------------------------------------------------------

    init {
        initFingerSession()
    }

    private fun initFingerSession() {
        val nextFinger = detectionRepository.getNextFingerType()
        if (nextFinger != null) {
            _currentFingerType.value = nextFinger
        }
        updateProgress()
    }

    // -------------------------------------------------------
    // Camera Analysis — per frame
    // -------------------------------------------------------

    fun onCameraAnalysisResult(data: CameraAnalysisData) {
        cameraAnalysisRepository.updateAnalysis(data)
        _lightCondition.value = data.lightCondition
        _lightMessage.value   = CameraAdjustmentHelper.getLightMessage(data.lightCondition)
    }

    // -------------------------------------------------------
    // CAPTURE + VALIDATE FINGER — main flow
    // -------------------------------------------------------

    fun captureAndValidateFinger(bitmap: Bitmap) {
        viewModelScope.launch {
            _fingerDetectionState.value = DetectionResult.Loading

            try {
                // ── Step 1: Blur Check ──────────────────────────
                val blurScore = blurDetectionHelper.getBlurScoreFromBitmap(bitmap)

                if (blurDetectionHelper.isBlurred(blurScore)) {
                    _fingerDetectionState.value = DetectionResult.Error(
                        "Image is blurry. Please hold steady and recapture."
                    )
                    _validationResult.value = FingerValidationResult.Blurred
                    return@launch
                }

                // ── Step 2: Get current analysis snapshot ───────
                val analysisSnapshot = cameraAnalysisRepository.latestAnalysis.value

                val brightnessScore = analysisSnapshot?.brightnessScore ?: 0f
                val focusDistance   = analysisSnapshot?.focusDistance   ?: 0f

                val palmData = currentPalmData.value
                val handType = palmData?.handType ?: HandType.UNKNOWN

                // ── Step 3: Save finger image ────────────────────
                val saveResult = storageRepository.saveFingerImage(
                    bitmap      = bitmap,
                    handType    = handType,
                    fingerType  = _currentFingerType.value
                )

                if (saveResult.isFailure) {
                    _fingerDetectionState.value = DetectionResult.Error(
                        "Failed to save finger image."
                    )
                    return@launch
                }

                val imagePath = saveResult.getOrNull() ?: ""

                // ── Step 4: Detect + Validate ────────────────────
                val validationResult = detectionRepository.detectAndValidateFinger(
                    bitmap          = bitmap,
                    fingerType      = _currentFingerType.value,
                    handType        = handType,
                    imagePath       = imagePath,
                    blurScore       = blurScore,
                    brightnessScore = brightnessScore,
                    focusDistance   = focusDistance
                )

                validationResult.onSuccess { result ->
                    handleValidationResult(
                        result          = result,
                        blurScore       = blurScore,
                        brightnessScore = brightnessScore,
                        focusDistance   = focusDistance,
                        imagePath       = imagePath,
                        handType        = handType
                    )
                }.onFailure { error ->
                    _fingerDetectionState.value = DetectionResult.Error(
                        error.message ?: "Validation failed"
                    )
                }

            } catch (e: Exception) {
                _fingerDetectionState.value = DetectionResult.Error(
                    "Unexpected error: ${e.message}"
                )
            }
        }
    }

    // -------------------------------------------------------
    // Handle Each Validation Result Case
    // -------------------------------------------------------

    private suspend fun handleValidationResult(
        result: FingerValidationResult,
        blurScore: Float,
        brightnessScore: Float,
        focusDistance: Float,
        imagePath: String,
        handType: HandType
    ) {
        _validationResult.value = result

        when (result) {

            // ── SUCCESS ──────────────────────────────────────────
            is FingerValidationResult.Matched -> {
                val fingerData = FingerData(
                    fingerType      = result.fingerType,
                    handType        = handType,
                    fingerSide      = FingerSide.PALM_SIDE,
                    minutiaePoints  = emptyList(),
                    imagePath       = imagePath,
                    blurScore       = blurScore,
                    brightnessScore = brightnessScore,
                    focusDistance   = focusDistance,
                    isMatched       = true
                )

                _fingerDetectionState.value = DetectionResult.Success(fingerData)

                // Toast with finger name
                _toastMessage.value =
                    "${result.fingerType.label} finger matched ✅"

                // Save analysis snapshot
                cameraAnalysisRepository.latestAnalysis.value?.let {
                    cameraAnalysisRepository.saveAnalysisSnapshot(it)
                }

                // Update progress
                updateProgress()

                // Advance to next finger after delay
                delay(1200)
                moveToNextFinger()
            }

            // ── NO MATCH — different person ──────────────────────
            is FingerValidationResult.NoMatch -> {
                _fingerDetectionState.value = DetectionResult.Error(
                    "Finger does not match"
                )
                _errorMessage.value = "Finger does not match"
                _toastMessage.value = "❌ Finger does not match"
            }

            // ── WRONG HAND ───────────────────────────────────────
            is FingerValidationResult.WrongHand -> {
                val palmHand = currentPalmData.value?.handType?.name ?: "detected"
                _fingerDetectionState.value = DetectionResult.Error(
                    "Incorrect Finger — Please use your $palmHand hand"
                )
                _errorMessage.value =
                    "Incorrect Finger — Please use your $palmHand hand"
                _toastMessage.value = "❌ Incorrect Finger"
            }

            // ── DORSAL SIDE ──────────────────────────────────────
            is FingerValidationResult.DorsalSide -> {
                _fingerDetectionState.value = DetectionResult.Error(
                    "Finger dorsal side detected, please show palm side finger " +
                            "which contains finger record or minutiae points"
                )
                _dorsalWarning.value =
                    "Finger dorsal side detected, please show palm side finger " +
                            "which contains finger record or minutiae points"

                // Auto-hide dorsal warning
                delay(3000)
                _dorsalWarning.value = null
            }

            // ── BLURRED ──────────────────────────────────────────
            is FingerValidationResult.Blurred -> {
                _fingerDetectionState.value = DetectionResult.Error(
                    "Image is blurry. Please hold steady and recapture."
                )
                _errorMessage.value =
                    "Image is blurry. Please hold steady and recapture."
            }
        }
    }

    // -------------------------------------------------------
    // Move to Next Finger
    // -------------------------------------------------------

    private fun moveToNextFinger() {
        val nextFinger = detectionRepository.getNextFingerType()

        if (nextFinger == null) {
            // All 5 fingers captured
            _isAllFingersScanned.value = true
            _fingerDetectionState.value = DetectionResult.Idle
        } else {
            _currentFingerType.value  = nextFinger
            _fingerDetectionState.value = DetectionResult.Idle
            _errorMessage.value       = null
            _dorsalWarning.value      = null
        }

        updateProgress()
    }

    // -------------------------------------------------------
    // Skip Current Finger
    // -------------------------------------------------------

    fun skipCurrentFinger() {
        viewModelScope.launch {
            _fingerDetectionState.value = DetectionResult.Idle
            _errorMessage.value         = null
            _dorsalWarning.value        = null
            moveToNextFinger()
        }
    }

    // -------------------------------------------------------
    // Retake — reset current finger state
    // -------------------------------------------------------

    fun retakeCurrentFinger() {
        _fingerDetectionState.value = DetectionResult.Idle
        _validationResult.value     = null
        _errorMessage.value         = null
        _dorsalWarning.value        = null
    }

    // -------------------------------------------------------
    // Progress Update
    // -------------------------------------------------------

    private fun updateProgress() {
        val count = detectionRepository.getCapturedFingerCount()
        _fingerProgress.value = "$count/5"
        _capturedFingers.value = detectionRepository.capturedFingers.value
    }

    // -------------------------------------------------------
    // Get finger dot states for UI
    // -------------------------------------------------------

    fun isFingerCaptured(fingerType: FingerType): Boolean {
        return detectionRepository.capturedFingers.value
            .any { it.fingerType == fingerType }
    }

    fun isCurrentFinger(fingerType: FingerType): Boolean {
        return _currentFingerType.value == fingerType
    }

    // -------------------------------------------------------
    // Camera Analysis - live StateFlow
    // -------------------------------------------------------

    val liveAnalysis: StateFlow<CameraAnalysisData?> =
        cameraAnalysisRepository.latestAnalysis

    // -------------------------------------------------------
    // Clear toast after consumed
    // -------------------------------------------------------

    fun clearToast() {
        _toastMessage.value = null
    }

    fun clearError() {
        _errorMessage.value = null
    }

    // -------------------------------------------------------
    // Get final result summary for Result screen
    // -------------------------------------------------------

    fun getResultSummary(): ResultSummary {
        val lastAnalysis = cameraAnalysisRepository.getLastCaptureAnalysis()
        val fingers      = detectionRepository.capturedFingers.value
        val palm         = detectionRepository.currentPalmData.value

        return ResultSummary(
            handType        = palm?.handType ?: HandType.UNKNOWN,
            totalFingers    = fingers.size,
            blurScore       = lastAnalysis?.blurScore       ?: 0f,
            brightnessScore = lastAnalysis?.brightnessScore ?: 0f,
            focusDistance   = lastAnalysis?.focusDistance   ?: 0f,
            focalLength     = lastAnalysis?.focalLength     ?: 0f,
            apertureScore   = lastAnalysis?.apertureScore   ?: 0f,
            cameraType      = lastAnalysis?.cameraType      ?: CameraType.REAR,
            capturedFingers = fingers
        )
    }
}

// -------------------------------------------------------
// Result Summary Data class — passed to Result screen
// -------------------------------------------------------

data class ResultSummary(
    val handType: HandType,
    val totalFingers: Int,
    val blurScore: Float,
    val brightnessScore: Float,
    val focusDistance: Float,
    val focalLength: Float,
    val apertureScore: Float,
    val cameraType: CameraType,
    val capturedFingers: List<FingerData>
)