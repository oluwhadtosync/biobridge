package com.example.biobridge.data.model

import kotlinx.serialization.Serializable

@Serializable
data class DailyCheckIn(
    val id: String = "",
    val dateIso: String = "",
    val sleepHours: Float = 7.0f,
    val sorenessLevel: Int = 1, // 1 to 10
    val energyLevel: Int = 7,   // 1 to 10
    val flareNote: String = "",
    val readinessScore: Int = 75, // 0 to 100
    val isScaledDown: Boolean = false,
    val scaleReason: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
