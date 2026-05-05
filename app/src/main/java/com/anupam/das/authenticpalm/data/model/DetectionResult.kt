package com.anupam.das.authenticpalm.data.model


sealed class DetectionResult<out T> {
    data class Success<T>(val data: T) : DetectionResult<T>()
    data class Error(val message: String) : DetectionResult<Nothing>()
    object Loading : DetectionResult<Nothing>()
    object Idle : DetectionResult<Nothing>()
}

/// Finger validation///
sealed class FingerValidationResult {
    data class Matched(val fingerType: FingerType) : FingerValidationResult()
    object NoMatch : FingerValidationResult()          // different person
    object WrongHand : FingerValidationResult()        // left vs right mismatch
    object DorsalSide : FingerValidationResult()       // back of finger shown
    object Blurred : FingerValidationResult()          // image too blurry
}