package com.anupam.das.authenticpalm.data.model

import java.text.SimpleDateFormat
import java.util.*

object FileNameHelper {

    private fun timestamp(): String {
        return SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
            .format(Date())
    }

    /// Output: "Left_Hand_20240315_143022.jpg"
    fun getPalmFileName(handType: HandType): String {
        val hand = if (handType == HandType.LEFT) "Left" else "Right"
        return "${hand}_Hand_${timestamp()}.jpg"
    }

    /// Output: "Left_Hand_Thumb_Finger_20240315_143022.jpg"
    fun getFingerFileName(handType: HandType, fingerType: FingerType): String {
        val hand = if (handType == HandType.LEFT) "Left" else "Right"
        return "${hand}_Hand_${fingerType.label}_Finger_${timestamp()}.jpg"
    }

    const val FOLDER_NAME = "Finger Data"
}