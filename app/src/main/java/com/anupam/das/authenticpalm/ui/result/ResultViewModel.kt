package com.anupam.das.authenticpalm.ui.result


import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anupam.das.authenticpalm.data.model.CameraType
import com.anupam.das.authenticpalm.data.model.HandType
import com.anupam.das.authenticpalm.data.repo.CameraAnalysisRepository
import com.anupam.das.authenticpalm.data.repo.DetectionRepository
import com.anupam.das.authenticpalm.data.repo.StorageRepository
import com.anupam.das.authenticpalm.ui.finger.ResultSummary
import com.anupam.das.authenticpalm.utils.BlurDetectionHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ResultViewModel @Inject constructor(
    private val detectionRepository: DetectionRepository,
    private val storageRepository: StorageRepository,
    private val cameraAnalysisRepository: CameraAnalysisRepository,
    private val blurDetectionHelper: BlurDetectionHelper
) : ViewModel() {

    // -------------------------------------------------------
    // Result Summary StateFlow
    // -------------------------------------------------------

    private val _resultSummary = MutableStateFlow<ResultSummary?>(null)
    val resultSummary: StateFlow<ResultSummary?> = _resultSummary.asStateFlow()

    private val _savedImagePaths = MutableStateFlow<List<String>>(emptyList())
    val savedImagePaths: StateFlow<List<String>> = _savedImagePaths.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // -------------------------------------------------------
    // Init — load result summary
    // -------------------------------------------------------

    init {
        loadResultSummary()
        loadSavedImages()
    }

    // -------------------------------------------------------
    // Load Summary from repositories
    // -------------------------------------------------------

    private fun loadResultSummary() {
        val lastAnalysis = cameraAnalysisRepository.getLastCaptureAnalysis()
        val fingers      = detectionRepository.capturedFingers.value
        val palm         = detectionRepository.currentPalmData.value

        _resultSummary.value = ResultSummary(
            handType        = palm?.handType       ?: HandType.UNKNOWN,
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

    // -------------------------------------------------------
    // Load saved images from storage
    // -------------------------------------------------------

    private fun loadSavedImages() {
        viewModelScope.launch {
            _isLoading.value = true
            _savedImagePaths.value = storageRepository.getAllSavedImages()
            _isLoading.value = false
        }
    }

    // -------------------------------------------------------
    // Blur label helper
    // -------------------------------------------------------

    fun getBlurLabel(score: Float): String =
        blurDetectionHelper.getBlurLabel(score)

    // -------------------------------------------------------
    // Brightness label
    // -------------------------------------------------------

    fun getBrightnessLabel(score: Float): String {
        return when {
            score < 60f  -> "Low ⚠️"
            score > 200f -> "Bright ⚠️"
            else         -> "Normal ✅"
        }
    }

    // -------------------------------------------------------
    // Format score display
    // -------------------------------------------------------

    fun formatScore(value: Float, unit: String = ""): String {
        return if (value == 0f) "N/A"
        else "%.2f%s".format(value, unit)
    }

    // -------------------------------------------------------
    // Reset full session — for Scan Again
    // -------------------------------------------------------

    fun resetSession() {
        detectionRepository.clearSession()
        cameraAnalysisRepository.clearHistory()
        _resultSummary.value   = null
        _savedImagePaths.value = emptyList()
    }
}