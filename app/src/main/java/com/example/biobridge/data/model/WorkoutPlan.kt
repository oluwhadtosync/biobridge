package com.example.biobridge.data.model

import com.example.biobridge.data.ai.AiModels
import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.Serializable

@Serializable
data class GroundingSource(
    val title: String = "",
    val uri: String = "",
    val domain: String = ""
)

@Serializable
data class ExerciseItem(
    val name: String = "",
    val sets: Int = 0,
    val repsOrDuration: String = "",
    val jointSafetyNote: String = "",
    val recoveryTip: String = "",
    @get:PropertyName("isAdaptedForRecovery") @set:PropertyName("isAdaptedForRecovery")
    var isAdaptedForRecovery: Boolean = false
)

@Serializable
data class WorkoutDay(
    val dayNumber: Int = 1,
    val dayName: String = "",
    val focus: String = "",
    val originalDurationMinutes: Int = 30,
    val adaptedDurationMinutes: Int = 30,
    val intensity: String = "LOW_TO_MODERATE",
    val exercises: List<ExerciseItem> = emptyList(),
    val safetyAdaptations: List<String> = emptyList()
)

@Serializable
data class WorkoutPlan(
    val id: String = "",
    val weekTitle: String = "",
    val summary: String = "",
    val days: List<WorkoutDay> = emptyList(),
    val groundingSources: List<GroundingSource> = emptyList(),
    val cloudModelUsed: String = AiModels.DEFAULT_CLOUD_MODEL,
    val latencyMs: Long = 0L,
    @get:PropertyName("isOfflineCached") @set:PropertyName("isOfflineCached")
    var isOfflineCached: Boolean = false,
    @get:PropertyName("isTemplateFallback") @set:PropertyName("isTemplateFallback")
    var isTemplateFallback: Boolean = false,
    @get:PropertyName("isUngrounded") @set:PropertyName("isUngrounded")
    var isUngrounded: Boolean = false,
    @get:PropertyName("isOnDeviceDraft") @set:PropertyName("isOnDeviceDraft")
    var isOnDeviceDraft: Boolean = false,
    val cloudErrorMessage: String? = null,
    val searchEntryPointContent: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
