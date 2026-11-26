package com.example.biobridge.data.model

import kotlinx.serialization.Serializable

@Serializable
data class TelemetryLog(
    val id: String,
    val timestamp: Long = System.currentTimeMillis(),
    val taskType: String,
    val requestedMode: String,
    val actualInferenceSource: String, // "ON_DEVICE", "IN_CLOUD", "LOCAL_FALLBACK", "CLOUD_FAILED_TEMPLATE"
    val latencyMs: Long,
    val bytesSentToCloud: Long,
    val modelName: String,
    val isOffline: Boolean,
    val promptSnippet: String,
    val outputSnippet: String,
    val errorMessage: String? = null
)
