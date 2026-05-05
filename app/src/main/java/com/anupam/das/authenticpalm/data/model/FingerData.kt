package com.anupam.das.authenticpalm.data.model

data class FingerData(
    val fingerType: FingerType,
    val handType: HandType,
    val fingerSide: FingerSide,
    val minutiaePoints: List<MinutiaePoint>,
    val imagePath: String,
    val blurScore: Float,
    val brightnessScore: Float,
    val focusDistance: Float,
    val timestamp: Long = System.currentTimeMillis(),
    val isMatched: Boolean = false
)

enum class FingerType(val label: String, val index: Int) {
    THUMB("Thumb", 0),
    INDEX("Index", 1),
    MIDDLE("Middle", 2),
    RING("Ring", 3),
    LITTLE("Little", 4)
}

enum class FingerSide {
    PALM_SIDE,   // valid
    DORSAL       // invalid - back of finger
}
