package com.example.biobridge.data.model

import kotlinx.serialization.Serializable

@Serializable
data class MovementConstraintVector(
    val redFlagDetected: Boolean = false,
    val redFlagReason: String? = null,
    val detectionSource: String = "On-device safety rules",
    val intensityCap: String = "LOW_TO_MODERATE",
    val avoidJointLoad: List<String> = emptyList(),
    val cardioMode: String = "steady_state_low_breath_strain",
    val maxSessionMinutes: Int = 30,
    val redactedTagCount: Int = 0,
    val redactedCategories: List<String> = emptyList(),
    val rawTextWordCount: Int = 0,
    val localLatencyMs: Long = 0L,
    val localTimestamp: Long = System.currentTimeMillis()
)
