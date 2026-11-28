package com.example.biobridge.data.model

import com.example.biobridge.data.ai.AiModels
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
    val isAdaptedForRecovery: Boolean = false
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
    val isOfflineCached: Boolean = false,
    val isTemplateFallback: Boolean = false,
    val isUngrounded: Boolean = false,
    val cloudErrorMessage: String? = null,
    val searchEntryPointContent: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
