package com.anupam.das.authenticpalm.data.local


import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.anupam.das.authenticpalm.data.model.FileNameHelper
import com.anupam.das.authenticpalm.data.model.FingerType
import com.anupam.das.authenticpalm.data.model.HandType

import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FileStorageHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun savePalmImage(
        bitmap: Bitmap,
        handType: HandType
    ): Result<String> {
        val fileName = FileNameHelper.getPalmFileName(handType)
        return saveImageToFingerDataFolder(bitmap, fileName)
    }

//save image...
    fun saveFingerImage(
        bitmap: Bitmap,
        handType: HandType,
        fingerType: FingerType
    ): Result<String> {
        val fileName = FileNameHelper.getFingerFileName(handType, fingerType)
        return saveImageToFingerDataFolder(bitmap, fileName)
    }

///save..
    private fun saveImageToFingerDataFolder(
        bitmap: Bitmap,
        fileName: String
    ): Result<String> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveImageMediaStore(bitmap, fileName)
            } else {
                saveImageLegacy(bitmap, fileName)
            }
        } catch (e: Exception) {
            Result.failure(Exception("Failed to save image: ${e.message}"))
        }
    }

    // -------------------------------------------------------
    // Android 10+ — MediaStore API
    // -------------------------------------------------------

    private fun saveImageMediaStore(
        bitmap: Bitmap,
        fileName: String
    ): Result<String> {
        val resolver = context.contentResolver

        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/${FileNameHelper.FOLDER_NAME}"
            )
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val imageUri: Uri = resolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            contentValues
        ) ?: return Result.failure(Exception("MediaStore insert failed"))

        resolver.openOutputStream(imageUri)?.use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream)
        }

        // Mark as complete
        contentValues.clear()
        contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(imageUri, contentValues, null, null)

        return Result.success(imageUri.toString())
    }
    private fun saveImageLegacy(
        bitmap: Bitmap,
        fileName: String
    ): Result<String> {
        val folder = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            FileNameHelper.FOLDER_NAME
        )

        if (!folder.exists()) {
            folder.mkdirs()
        }

        val file = File(folder, fileName)
        FileOutputStream(file).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream)
            stream.flush()
        }

        return Result.success(file.absolutePath)
    }

    fun getSavedImages(): List<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            getSavedImagesMediaStore()
        } else {
            getSavedImagesLegacy()
        }
    }

    private fun getSavedImagesMediaStore(): List<String> {
        val paths = mutableListOf<String>()
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.RELATIVE_PATH
        )
        val selection =
            "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
        val selectionArgs = arrayOf(
            "%${FileNameHelper.FOLDER_NAME}%"
        )

        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection, selection, selectionArgs, null
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val uri = Uri.withAppendedPath(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    id.toString()
                )
                paths.add(uri.toString())
            }
        }
        return paths
    }

    private fun getSavedImagesLegacy(): List<String> {
        val folder = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            FileNameHelper.FOLDER_NAME
        )
        return if (folder.exists()) {
            folder.listFiles()?.map { it.absolutePath } ?: emptyList()
        } else {
            emptyList()
        }
    }

    fun deleteImage(path: String): Boolean {
        return try {
            if (path.startsWith("content://")) {
                val uri = Uri.parse(path)
                context.contentResolver.delete(uri, null, null) > 0
            } else {
                File(path).delete()
            }
        } catch (e: Exception) {
            false
        }
    }

    fun isFingerDataFolderExists(): Boolean {
        return if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                FileNameHelper.FOLDER_NAME
            ).exists()
        } else {
            true
        }
    }
}