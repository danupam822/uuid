package com.anupam.das.authenticpalm.data.repo


import com.anupam.das.authenticpalm.data.model.CameraAnalysisData
import com.anupam.das.authenticpalm.data.model.LightCondition
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CameraAnalysisRepository @Inject constructor() {


    private val _latestAnalysis = MutableStateFlow<CameraAnalysisData?>(null)
    val latestAnalysis: StateFlow<CameraAnalysisData?> = _latestAnalysis.asStateFlow()

    private val _analysisHistory = mutableListOf<CameraAnalysisData>()
    val analysisHistory: List<CameraAnalysisData> get() = _analysisHistory.toList()


    fun updateAnalysis(data: CameraAnalysisData) {
        _latestAnalysis.value = data
    }


    // Save snapshot at capture moment
    fun saveAnalysisSnapshot(data: CameraAnalysisData) {
        _analysisHistory.add(data) }

    fun getLastCaptureAnalysis(): CameraAnalysisData? {
        return _analysisHistory.lastOrNull()
    }
    // Clear history (on new session)...

    fun clearHistory() {
        _analysisHistory.clear()
        _latestAnalysis.value = null
    }
    // Check if current light is suitable to capture...
    fun isLightSuitableForCapture(): Boolean {
        val current = _latestAnalysis.value ?: return false
        return current.lightCondition == LightCondition.NORMAL_LIGHT
    }
}