package com.anupam.das.authenticpalm.utils


import android.Manifest
import android.os.Build

object PermissionHelper {

    // All permissions needed by the app
    val CAMERA_PERMISSIONS = arrayOf(
        Manifest.permission.CAMERA
    )

    val STORAGE_PERMISSIONS = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
    } else {
        arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        )
    }

    // All at once
    val ALL_PERMISSIONS = CAMERA_PERMISSIONS + STORAGE_PERMISSIONS

    // Human-readable rationale per permission
    fun getRationaleMessage(permission: String): String {
        return when (permission) {
            Manifest.permission.CAMERA ->
                "Camera access is required to capture palm and finger images for detection."

            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE ->
                "Storage access is required to save finger images to the 'Finger Data' folder."

            Manifest.permission.READ_MEDIA_IMAGES ->
                "Media access is required to read and save captured finger images."

            else -> "This permission is required for the app to function correctly."
        }
    }
}