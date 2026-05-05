package com.anupam.das.authenticpalm.data.model

data class CameraAnalysisData(
    val deviceId: String,
    val brightnessScore: Float,
    val lightCondition: LightCondition,
    val cameraType: CameraType,//all type
    val focalLength: Float,
    val apertureScore: Float,
    val focusDistance: Float,
    val blurScore: Float,
    val timestamp: Long = System.currentTimeMillis()
)

enum class LightCondition {
    LOW_LIGHT,
    NORMAL_LIGHT,
    BRIGHT_LIGHT
}

enum class CameraType {
    FRONT, REAR
}