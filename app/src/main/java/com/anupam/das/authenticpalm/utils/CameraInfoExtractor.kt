package com.anupam.das.authenticpalm.utils


import android.annotation.SuppressLint
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.core.CameraInfo
import android.hardware.camera2.CameraCharacteristics
import com.anupam.das.authenticpalm.data.model.CameraType

@SuppressLint("UnsafeOptInUsageError")
object CameraInfoExtractor {

    // Extract focal length from camera hardware
    fun getFocalLength(cameraInfo: CameraInfo): Float {
        return try {
            val camera2Info = Camera2CameraInfo.from(cameraInfo)
            val focalLengths = camera2Info.getCameraCharacteristic(
                CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS
            )
            focalLengths?.firstOrNull() ?: 0f
        } catch (e: Exception) {
            0f
        }
    }

    // Extract aperture score
    fun getApertureScore(cameraInfo: CameraInfo): Float {
        return try {
            val camera2Info = Camera2CameraInfo.from(cameraInfo)
            val apertures = camera2Info.getCameraCharacteristic(
                CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES
            )
            apertures?.firstOrNull() ?: 0f
        } catch (e: Exception) {
            0f
        }
    }

    // Extract minimum focus distance
    fun getMinFocusDistance(cameraInfo: CameraInfo): Float {
        return try {
            val camera2Info = Camera2CameraInfo.from(cameraInfo)
            camera2Info.getCameraCharacteristic(
                CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE
            ) ?: 0f
        } catch (e: Exception) {
            0f
        }
    }

    // Determine camera type (FRONT/REAR)
    fun getCameraType(cameraInfo: CameraInfo): CameraType {
        return try {
            val camera2Info = Camera2CameraInfo.from(cameraInfo)
            val facing = camera2Info.getCameraCharacteristic(
                CameraCharacteristics.LENS_FACING
            )
            if (facing == CameraCharacteristics.LENS_FACING_FRONT) {
                CameraType.FRONT
            } else {
                CameraType.REAR
            }
        } catch (e: Exception) {
            CameraType.REAR
        }
    }
}