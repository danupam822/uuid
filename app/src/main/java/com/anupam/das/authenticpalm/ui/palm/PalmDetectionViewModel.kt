package com.anupam.das.authenticpalm.ui.palm

import androidx.lifecycle.ViewModel


import android.graphics.Bitmap
import androidx.lifecycle.viewModelScope
import com.anupam.das.authenticpalm.data.model.CameraAnalysisData
import com.anupam.das.authenticpalm.data.model.DetectionResult
import com.anupam.das.authenticpalm.data.model.HandType
import com.anupam.das.authenticpalm.data.model.LightCondition
import com.anupam.das.authenticpalm.data.model.PalmData
import com.anupam.das.authenticpalm.data.model.PalmSide
import com.anupam.das.authenticpalm.data.repo.CameraAnalysisRepository
import com.anupam.das.authenticpalm.data.repo.DetectionRepository
import com.anupam.das.authenticpalm.data.repo.StorageRepository
import com.anupam.das.authenticpalm.utils.BlurDetectionHelper
import com.anupam.das.authenticpalm.utils.CameraAdjustmentHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PalmDetectionViewModel @Inject constructor(
    private val detectionRepository: DetectionRepository,
    private val storageRepository: StorageRepository,
    private val cameraAnalysisRepository: CameraAnalysisRepository,
    private val blurDetectionHelper: BlurDetectionHelper
) : ViewModel() {

    // -------------------------------------------------------
    // UI State
    // -------------------------------------------------------

    private val _palmDetectionState =
        MutableStateFlow<DetectionResult<PalmData>>(DetectionResult.Idle)
    val palmDetectionState: StateFlow<DetectionResult<PalmData>> =
        _palmDetectionState.asStateFlow()

    private val _handType = MutableStateFlow(HandType.UNKNOWN)
    val handType: StateFlow<HandType> = _handType.asStateFlow()

    private val _lightMessage = MutableStateFlow("")
    val lightMessage: StateFlow<String> = _lightMessage.asStateFlow()

    private val _lightCondition = MutableStateFlow(LightCondition.NORMAL_LIGHT)
    val lightCondition: StateFlow<LightCondition> = _lightCondition.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _dorsalWarning = MutableStateFlow<String?>(null)
    val dorsalWarning: StateFlow<String?> = _dorsalWarning.asStateFlow()

    // -------------------------------------------------------
    // Live Camera Analysis Updates
    // -------------------------------------------------------

    val liveAnalysis: StateFlow<CameraAnalysisData?> =
        cameraAnalysisRepository.latestAnalysis

    // -------------------------------------------------------
    // Handle Camera Analysis Result (per frame)
    // -------------------------------------------------------

    fun onCameraAnalysisResult(data: CameraAnalysisData) {
        cameraAnalysisRepository.updateAnalysis(data)

        // Update light message
        _lightCondition.value = data.lightCondition
        _lightMessage.value   = CameraAdjustmentHelper.getLightMessage(data.lightCondition)
    }

    // -------------------------------------------------------
    // Set Detected Hand Type
    // -------------------------------------------------------

    fun setHandType(handType: HandType) {
        _handType.value = handType
    }

    // -------------------------------------------------------
    // Capture + Detect Palm
    // -------------------------------------------------------

    fun capturePalm(bitmap: Bitmap) {
        viewModelScope.launch {
            _palmDetectionState.value = DetectionResult.Loading

            try {
                // 1. Check blur
                val blurScore = blurDetectionHelper.getBlurScoreFromBitmap(bitmap)
                if (blurDetectionHelper.isBlurred(blurScore)) {
                    _palmDetectionState.value = DetectionResult.Error(
                        "Image is blurry. Please hold steady and try again."
                    )
                    return@launch
                }

                // 2. Save palm image
                val saveResult = storageRepository.savePalmImage(
                    bitmap   = bitmap,
                    handType = _handType.value
                )

                if (saveResult.isFailure) {
                    _palmDetectionState.value = DetectionResult.Error(
                        "Failed to save palm image."
                    )
                    return@launch
                }

                val imagePath = saveResult.getOrNull() ?: ""

                // 3. Detect palm + extract minutiae
                val detectionResult = detectionRepository.detectPalm(
                    bitmap    = bitmap,
                    handType  = _handType.value,
                    imagePath = imagePath
                )

                detectionResult.onSuccess { palmData ->
                    // Check dorsal side
                    if (palmData.palmSide == PalmSide.DORSAL) {
                        _dorsalWarning.value =
                            "Palm dorsal side detected, minutiae points won't be extracted."
                        _palmDetectionState.value = DetectionResult.Error(
                            "Please show the palm side of your hand."
                        )
                    } else {
                        _dorsalWarning.value = null
                        _palmDetectionState.value = DetectionResult.Success(palmData)

                        // Save analysis snapshot
                        cameraAnalysisRepository.latestAnalysis.value?.let {
                            cameraAnalysisRepository.saveAnalysisSnapshot(it)
                        }
                    }
                }.onFailure { error ->
                    _palmDetectionState.value = DetectionResult.Error(
                        error.message ?: "Detection failed"
                    )
                }

            } catch (e: Exception) {
                _palmDetectionState.value = DetectionResult.Error(
                    "Unexpected error: ${e.message}"
                )
            }
        }
    }

    // -------------------------------------------------------
    // Hand Detection (Left / Right)
    // -------------------------------------------------------

    fun detectHandType(bitmap: Bitmap) {
        viewModelScope.launch {
            // Placeholder — integrate MediaPipe hand landmark
            // for real left/right detection
            val detectedHand = HandType.RIGHT // default fallback
            _handType.value  = detectedHand
        }
    }

    // -------------------------------------------------------
    // Reset
    // -------------------------------------------------------

    fun reset() {
        _palmDetectionState.value = DetectionResult.Idle
        _handType.value           = HandType.UNKNOWN
        _errorMessage.value       = null
        _dorsalWarning.value      = null
        detectionRepository.clearSession()
        cameraAnalysisRepository.clearHistory()
    }

    fun clearError() {
        _errorMessage.value = null
    }
}