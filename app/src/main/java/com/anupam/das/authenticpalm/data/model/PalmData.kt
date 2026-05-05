package com.anupam.das.authenticpalm.data.model

data class PalmData(
    val handType: HandType,           // LEFT or RIGHT
    val palmSide: PalmSide,           // FRONT (palm) or DORSAL (back)
    val minutiaePoints: List<MinutiaePoint>,
    val imagePath: String,
    val timestamp: Long = System.currentTimeMillis(),
    val deviceId: String = ""
)

enum class HandType {
    LEFT, RIGHT, UNKNOWN
}

enum class PalmSide {
    FRONT,    // valid - contains fingerprint data
    DORSAL    // invalid - back of hand
}

data class MinutiaePoint(
    val x: Float,
    val y: Float,
    val fingerIndex: Int,   // 0=Thumb, 1=Index, 2=Middle, 3=Ring, 4=Little
    val angle: Float = 0f,
    val type: String = "ridge_ending"
)
