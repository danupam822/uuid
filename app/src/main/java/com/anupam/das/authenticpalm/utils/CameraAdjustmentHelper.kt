package com.anupam.das.authenticpalm.utils


import androidx.camera.core.Camera
import androidx.camera.core.ExposureState
import com.anupam.das.authenticpalm.data.model.LightCondition

object CameraAdjustmentHelper {

    // Adjust camera exposure based on light condition
    fun adjustCameraForLight(
        camera: Camera,
        lightCondition: LightCondition
    ) {
        val exposureState: ExposureState = camera.cameraInfo.exposureState

        if (!exposureState.isExposureCompensationSupported) return

        val exposureIndex = when (lightCondition) {
            LightCondition.LOW_LIGHT    -> exposureState.exposureCompensationRange.upper   // brighten
            LightCondition.BRIGHT_LIGHT -> exposureState.exposureCompensationRange.lower   // darken
            LightCondition.NORMAL_LIGHT -> 0  // no adjustment
        }

        camera.cameraControl.setExposureCompensationIndex(exposureIndex)
    }

    // Returns a user-facing message for light condition
    fun getLightMessage(lightCondition: LightCondition): String {
        return when (lightCondition) {
            LightCondition.LOW_LIGHT    ->
                "⚠️ Low light detected. Adjusting brightness..."
            LightCondition.BRIGHT_LIGHT ->
                "⚠️ Bright light detected. Adjusting exposure..."
            LightCondition.NORMAL_LIGHT ->
                "✅ Lighting is good."
        }
    }

    // Returns color for light indicator (hex string)
    fun getLightIndicatorColor(lightCondition: LightCondition): Int {
        return when (lightCondition) {
            LightCondition.LOW_LIGHT    -> android.graphics.Color.RED
            LightCondition.BRIGHT_LIGHT -> android.graphics.Color.YELLOW
            LightCondition.NORMAL_LIGHT -> android.graphics.Color.GREEN
        }
    }
}