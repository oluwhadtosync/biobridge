package com.example.biobridge.data.model

import kotlinx.serialization.Serializable

@Serializable
data class LocalHealthProfile(
    val id: String = "primary_user_profile",
    val rawHealthNotes: String = "",
    val medications: String = "",
    val symptomNotes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class PendingPlanQueueItem(
    val id: String = "",
    val constraintVectorJson: String = "",
    val requestedAt: Long = System.currentTimeMillis(),
    val status: String = "PENDING", // PENDING, PROCESSING, COMPLETED, FAILED
    val retryCount: Int = 0,
    val errorMessage: String? = null
)
