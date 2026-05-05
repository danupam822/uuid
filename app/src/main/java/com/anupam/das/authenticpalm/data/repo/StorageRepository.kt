package com.anupam.das.authenticpalm.data.repo


import android.graphics.Bitmap
import com.anupam.das.authenticpalm.data.local.FileStorageHelper
import com.anupam.das.authenticpalm.data.model.FingerType
import com.anupam.das.authenticpalm.data.model.HandType

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StorageRepository @Inject constructor(
    private val fileStorageHelper: FileStorageHelper
) {

    // Save palm image on IO thread
    suspend fun savePalmImage(
        bitmap: Bitmap,
        handType: HandType
    ): Result<String> = withContext(Dispatchers.IO) {
        fileStorageHelper.savePalmImage(bitmap, handType)
    }

    // Save finger image on IO thread
    suspend fun saveFingerImage(
        bitmap: Bitmap,
        handType: HandType,
        fingerType: FingerType
    ): Result<String> = withContext(Dispatchers.IO) {
        fileStorageHelper.saveFingerImage(bitmap, handType, fingerType)
    }

    // Get all saved images
    suspend fun getAllSavedImages(): List<String> = withContext(Dispatchers.IO) {
        fileStorageHelper.getSavedImages()
    }

    // Delete image
    suspend fun deleteImage(path: String): Boolean = withContext(Dispatchers.IO) {
        fileStorageHelper.deleteImage(path)
    }

    // Check folder
    fun isFolderReady(): Boolean {
        return fileStorageHelper.isFingerDataFolderExists()
    }
}