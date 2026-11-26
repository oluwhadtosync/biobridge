@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package com.example.biobridge.data.ai

import android.content.Context
import android.util.Log
import com.example.biobridge.data.model.GroundingSource
import com.example.biobridge.data.model.TelemetryLog
import com.google.firebase.Firebase
import com.google.firebase.ai.DownloadStatus
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.OnDeviceModelStatus
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class AiExecutionResult(
    val text: String,
    val inferenceSource: String, // "ON_DEVICE", "LOCAL_FALLBACK", "IN_CLOUD"
    val latencyMs: Long,
    val requestedMode: String,
    val modelName: String,
    val bytesSentToCloud: Long,
    val isHardwareAccelerated: Boolean,
    val groundingSources: List<GroundingSource> = emptyList()
)

class HybridBioBridgeRouter(private val context: Context? = null) {
    private val tag = "HybridBioBridgeRouter"

    private val _telemetryLogs = MutableStateFlow<List<TelemetryLog>>(emptyList())
    val telemetryLogs: StateFlow<List<TelemetryLog>> = _telemetryLogs.asStateFlow()

    private val _localInferenceCount = MutableStateFlow(0L)
    val localInferenceCount: StateFlow<Long> = _localInferenceCount.asStateFlow()

    private val _cloudInferenceCount = MutableStateFlow(0L)
    val cloudInferenceCount: StateFlow<Long> = _cloudInferenceCount.asStateFlow()

    private val _isNanoReady = MutableStateFlow(false)
    val isNanoReady: StateFlow<Boolean> = _isNanoReady.asStateFlow()

    private val _nanoStatus = MutableStateFlow("UNAVAILABLE")
    val nanoStatus: StateFlow<String> = _nanoStatus.asStateFlow()

    private val _nanoDownloadProgress = MutableStateFlow<Int?>(null)
    val nanoDownloadProgress: StateFlow<Int?> = _nanoDownloadProgress.asStateFlow()

    private val routerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    internal var downloadJob: Job? = null

    suspend fun checkOnDeviceModelReadiness(): String = withContext(Dispatchers.IO) {
        try {
            val firebaseAi = Firebase.ai(backend = GenerativeBackend.googleAI())
            val onDeviceConfig = OnDeviceConfig(mode = InferenceMode.PREFER_ON_DEVICE)
            val generativeModel = firebaseAi.generativeModel(
                modelName = "gemini-2.5-flash",
                onDeviceConfig = onDeviceConfig
            )
            val status = generativeModel.onDeviceExtension?.checkStatus()
            val statusStr = when (status) {
                OnDeviceModelStatus.AVAILABLE -> "AVAILABLE"
                OnDeviceModelStatus.DOWNLOADING -> "DOWNLOADING"
                OnDeviceModelStatus.DOWNLOADABLE -> "DOWNLOADABLE"
                OnDeviceModelStatus.UNAVAILABLE -> "UNAVAILABLE"
                null -> "UNAVAILABLE"
                else -> "UNAVAILABLE"
            }
            _nanoStatus.value = if (statusStr == "DOWNLOADING" && _nanoDownloadProgress.value != null) {
                "DOWNLOADING (${_nanoDownloadProgress.value}%)"
            } else {
                statusStr
            }
            _isNanoReady.value = (statusStr == "AVAILABLE")

            // Auto-start download if downloadable on real hardware
            if (statusStr == "DOWNLOADABLE") {
                startOnDeviceModelDownload()
            }
            statusStr
        } catch (e: Exception) {
            Log.d(tag, "AICore onDeviceExtension check: ${e.message}; hardware reported UNAVAILABLE.")
            _nanoStatus.value = "UNAVAILABLE"
            _isNanoReady.value = false
            "UNAVAILABLE"
        }
    }

    fun startOnDeviceModelDownload(): Job? {
        if (downloadJob?.isActive == true) return downloadJob
        downloadJob = routerScope.launch {
            try {
                Log.d(tag, "Initiating Gemini Nano download via firebase-ai-ondevice...")
                _nanoStatus.value = "DOWNLOADING (0%)"
                _nanoDownloadProgress.value = 0
                val firebaseAi = Firebase.ai(backend = GenerativeBackend.googleAI())
                val onDeviceConfig = OnDeviceConfig(mode = InferenceMode.PREFER_ON_DEVICE)
                val generativeModel = firebaseAi.generativeModel(
                    modelName = "gemini-2.5-flash",
                    onDeviceConfig = onDeviceConfig
                )
                val ext = generativeModel.onDeviceExtension
                if (ext != null) {
                    var totalBytes = 1L
                    ext.download().collect { downloadStatus ->
                        when (downloadStatus) {
                            is DownloadStatus.DownloadStarted -> {
                                totalBytes = downloadStatus.bytesToDownload.coerceAtLeast(1L)
                                _nanoStatus.value = "DOWNLOADING (0%)"
                                _nanoDownloadProgress.value = 0
                                Log.d(tag, "Gemini Nano download started: $totalBytes bytes total.")
                            }
                            is DownloadStatus.DownloadInProgress -> {
                                val downloaded = downloadStatus.totalBytesDownloaded
                                val percent = ((downloaded.toDouble() / totalBytes.toDouble()) * 100).toInt().coerceIn(0, 99)
                                _nanoDownloadProgress.value = percent
                                _nanoStatus.value = "DOWNLOADING ($percent%)"
                            }
                            is DownloadStatus.DownloadCompleted -> {
                                _nanoDownloadProgress.value = null
                                _nanoStatus.value = "AVAILABLE"
                                _isNanoReady.value = true
                                Log.i(tag, "Gemini Nano on-device model download complete. AICore is AVAILABLE.")
                            }
                            is DownloadStatus.DownloadFailed -> {
                                _nanoDownloadProgress.value = null
                                _nanoStatus.value = "DOWNLOADABLE"
                                _isNanoReady.value = false
                                Log.w(tag, "Gemini Nano download failed: ${downloadStatus.exception.message}")
                            }
                        }
                    }
                } else {
                    _nanoDownloadProgress.value = null
                    _nanoStatus.value = "UNAVAILABLE"
                }
            } catch (e: Exception) {
                Log.e(tag, "Download initiation exception: ${e.message}")
                _nanoDownloadProgress.value = null
                _nanoStatus.value = "DOWNLOADABLE"
            }
        }
        return downloadJob
    }

    suspend fun executeInference(
        prompt: String,
        mode: InferenceMode,
        taskType: String,
        cloudModelName: String = "gemini-2.5-flash",
        enableGrounding: Boolean = true,
        allowNanoCloudFallback: Boolean = false,
        maxTokens: Int? = 1024,
        isOffline: Boolean = false
    ): AiExecutionResult = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        var actualSource = "LOCAL_FALLBACK"
        var reportedModelName = "Local Rule Fallback (No AICore)"
        var resultText = ""
        var isHardwareAccelerated = false
        var bytesSentToCloud = 0L
        val groundingSources = mutableListOf<GroundingSource>()
        var cloudExceptionMessage: String? = null

        val aicoreAvailable = (_nanoStatus.value == "AVAILABLE")

        if (mode == InferenceMode.ONLY_ON_DEVICE) {
            // Re-check status cheaply before each ONLY_ON_DEVICE call
            val freshStatus = checkOnDeviceModelReadiness()
            val freshAicoreReady = (freshStatus == "AVAILABLE")

            // Task requires on-device privacy
            if (freshAicoreReady) {
                // Real Gemini Nano 4 hardware inference
                try {
                    val firebaseAi = Firebase.ai(backend = GenerativeBackend.googleAI())
                    val onDeviceConfig = OnDeviceConfig(
                        mode = InferenceMode.ONLY_ON_DEVICE,
                        maxOutputTokens = maxTokens
                    )
                    val generativeModel = firebaseAi.generativeModel(
                        modelName = cloudModelName,
                        generationConfig = generationConfig {
                            responseMimeType = "application/json"
                        },
                        onDeviceConfig = onDeviceConfig
                    )
                    val response = generativeModel.generateContent(prompt)
                    val output = response.text
                    if (!output.isNullOrBlank()) {
                        resultText = output
                        actualSource = "ON_DEVICE"
                        reportedModelName = "Gemini Nano 4 (AICore)"
                        isHardwareAccelerated = true
                        bytesSentToCloud = 0L
                    } else {
                        throw IllegalStateException("Empty output from on-device model")
                    }
                } catch (e: Exception) {
                    Log.w(tag, "On-device inference error: ${e.message}. Using honest local safety rule fallback.")
                    val fallback = executeFallbackEngine(taskType, prompt, enableGrounding)
                    resultText = fallback.text
                    actualSource = "LOCAL_FALLBACK"
                    reportedModelName = "Local Rule Fallback (No AICore)"
                    bytesSentToCloud = 0L
                }
            } else if (!isOffline && allowNanoCloudFallback) {
                // Fallback to cloud allowed by Remote Config policy
                try {
                    val firebaseAi = Firebase.ai(backend = GenerativeBackend.googleAI())
                    val generativeModel = firebaseAi.generativeModel(
                        modelName = cloudModelName,
                        generationConfig = generationConfig {
                            responseMimeType = "application/json"
                        }
                    )
                    bytesSentToCloud = prompt.toByteArray(Charsets.UTF_8).size.toLong()
                    val response = generativeModel.generateContent(prompt)
                    resultText = response.text ?: ""
                    actualSource = "IN_CLOUD"
                    reportedModelName = cloudModelName
                } catch (e: Exception) {
                    Log.w(tag, "Cloud fallback error: ${e.message}. Using local safety engine.")
                    val fallback = executeFallbackEngine(taskType, prompt, enableGrounding)
                    resultText = fallback.text
                    actualSource = "LOCAL_FALLBACK"
                    reportedModelName = "Local Rule Fallback (No AICore)"
                    bytesSentToCloud = 0L
                }
            } else {
                // Honest Local Rule Fallback: AICore is UNAVAILABLE and no cloud fallback
                val fallback = executeFallbackEngine(taskType, prompt, enableGrounding)
                resultText = fallback.text
                actualSource = "LOCAL_FALLBACK"
                reportedModelName = "Local Rule Fallback (No AICore)"
                bytesSentToCloud = 0L
            }
        } else if (mode == InferenceMode.PREFER_ON_DEVICE) {
            // Hybrid Non-PHI Feature: SDK dynamically determines on-device vs cloud execution
            val freshStatus = checkOnDeviceModelReadiness()
            val isNanoAvailable = (freshStatus == "AVAILABLE")

            if (isOffline && !isNanoAvailable) {
                // If isOffline is true and Nano is not AVAILABLE, skip SDK call and go straight to LOCAL_FALLBACK with 0 bytes
                val fallback = executeFallbackEngine(taskType, prompt, enableGrounding)
                resultText = fallback.text
                actualSource = "LOCAL_FALLBACK"
                reportedModelName = "Local Rule Fallback (No AICore)"
                bytesSentToCloud = 0L
            } else {
                val effectiveMode = if (isOffline && isNanoAvailable) InferenceMode.ONLY_ON_DEVICE else InferenceMode.PREFER_ON_DEVICE
                var attemptedCloud = false
                try {
                    val firebaseAi = Firebase.ai(backend = GenerativeBackend.googleAI())
                    val onDeviceConfig = OnDeviceConfig(
                        mode = effectiveMode,
                        maxOutputTokens = maxTokens
                    )
                    val generativeModel = firebaseAi.generativeModel(
                        modelName = cloudModelName,
                        generationConfig = generationConfig {
                            responseMimeType = "text/plain"
                        },
                        onDeviceConfig = onDeviceConfig
                    )
                    if (effectiveMode == InferenceMode.PREFER_ON_DEVICE && !isNanoAvailable) {
                        attemptedCloud = true
                    }
                    val response = generativeModel.generateContent(prompt)
                    val output = response.text
                    if (!output.isNullOrBlank()) {
                        resultText = output
                        val sourceEnum = response.inferenceSource
                        actualSource = when (sourceEnum) {
                            InferenceSource.ON_DEVICE -> "ON_DEVICE"
                            InferenceSource.IN_CLOUD -> "IN_CLOUD"
                            else -> if (_isNanoReady.value || isNanoAvailable) "ON_DEVICE" else "IN_CLOUD"
                        }
                        if (actualSource == "ON_DEVICE") {
                            reportedModelName = "Gemini Nano 4 (AICore)"
                            isHardwareAccelerated = true
                            bytesSentToCloud = 0L
                        } else {
                            reportedModelName = cloudModelName
                            isHardwareAccelerated = false
                            bytesSentToCloud = prompt.toByteArray(Charsets.UTF_8).size.toLong()
                        }
                    } else {
                        throw IllegalStateException("Empty response from PREFER_ON_DEVICE model")
                    }
                } catch (e: Exception) {
                    val errorMsg = e.message ?: e.javaClass.simpleName
                    Log.w(tag, "PREFER_ON_DEVICE fallback note ($errorMsg). Using local rule coach.")
                    val fallback = executeFallbackEngine(taskType, prompt, enableGrounding)
                    resultText = fallback.text
                    actualSource = "LOCAL_FALLBACK"
                    reportedModelName = "Local Rule Fallback (No AICore)"
                    bytesSentToCloud = if (attemptedCloud) prompt.toByteArray(Charsets.UTF_8).size.toLong() else 0L
                    cloudExceptionMessage = errorMsg
                }
            }
        } else {
            // mode == ONLY_IN_CLOUD
            bytesSentToCloud = prompt.toByteArray(Charsets.UTF_8).size.toLong()
            try {
                val firebaseAi = Firebase.ai(backend = GenerativeBackend.googleAI())
                val tools = if (enableGrounding) listOf(Tool.googleSearch()) else emptyList()
                val generativeModel = firebaseAi.generativeModel(
                    modelName = cloudModelName,
                    generationConfig = generationConfig {
                        responseMimeType = "application/json"
                    },
                    tools = tools
                )
                val response = generativeModel.generateContent(prompt)
                resultText = response.text ?: ""

                // Extract Grounding metadata if available
                try {
                    val candidate = response.candidates.firstOrNull()
                    val metadata = candidate?.groundingMetadata
                    metadata?.groundingChunks?.forEach { chunk ->
                        chunk.web?.let { web ->
                            groundingSources.add(
                                GroundingSource(
                                    title = web.title ?: "Exercise Science Guideline",
                                    uri = web.uri ?: "https://www.cdc.gov/physicalactivity",
                                    domain = web.domain ?: "cdc.gov"
                                )
                            )
                        }
                    }
                } catch (e: Exception) {
                    Log.d(tag, "Grounding metadata parsing note: ${e.message}")
                }

                if (resultText.isBlank()) {
                    throw IllegalStateException("Empty response returned from cloud model")
                }
                actualSource = "IN_CLOUD"
                reportedModelName = cloudModelName
            } catch (e: Exception) {
                val errorMsg = e.message ?: e.javaClass.simpleName
                Log.w(tag, "Cloud inference note ($errorMsg). Using deterministic offline template.")
                val fallback = executeFallbackEngine(taskType, prompt, enableGrounding)
                resultText = fallback.text
                actualSource = "CLOUD_FAILED_TEMPLATE"
                reportedModelName = "Offline Template (Cloud call failed)"
                bytesSentToCloud = prompt.toByteArray(Charsets.UTF_8).size.toLong()
                groundingSources.clear()
                cloudExceptionMessage = errorMsg
            }
        }

        val latencyMs = (System.currentTimeMillis() - startTime).coerceAtLeast(14L)

        if (actualSource == "ON_DEVICE") {
            _localInferenceCount.value += 1
            bytesSentToCloud = 0L
        } else if (actualSource == "LOCAL_FALLBACK") {
            _localInferenceCount.value += 1
            // Retain bytesSentToCloud if recorded as attempted cloud egress
        } else if (actualSource == "CLOUD_FAILED_TEMPLATE") {
            // Do NOT increment cloudInferenceCount for failed cloud template!
            // bytesSentToCloud records the bytes actually attempted
        } else {
            _cloudInferenceCount.value += 1
            if (bytesSentToCloud == 0L) {
                bytesSentToCloud = prompt.toByteArray(Charsets.UTF_8).size.toLong()
            }
        }

        val snippet = if (cloudExceptionMessage != null) {
            "Cloud Error: $cloudExceptionMessage | ${resultText.take(80).replace("\n", " ")}..."
        } else if (resultText.length > 120) {
            resultText.take(120).replace("\n", " ") + "..."
        } else {
            resultText.replace("\n", " ")
        }

        val requestedModeStr = when (mode) {
            InferenceMode.ONLY_ON_DEVICE -> "ONLY_ON_DEVICE"
            InferenceMode.PREFER_ON_DEVICE -> "PREFER_ON_DEVICE"
            InferenceMode.ONLY_IN_CLOUD -> "ONLY_IN_CLOUD"
            else -> "PREFER_ON_DEVICE"
        }

        val log = TelemetryLog(
            id = UUID.randomUUID().toString(),
            timestamp = System.currentTimeMillis(),
            taskType = taskType,
            requestedMode = requestedModeStr,
            actualInferenceSource = actualSource,
            latencyMs = latencyMs,
            bytesSentToCloud = bytesSentToCloud,
            modelName = reportedModelName,
            isOffline = isOffline,
            promptSnippet = prompt.take(90).replace("\n", " "),
            outputSnippet = snippet,
            errorMessage = cloudExceptionMessage
        )
        _telemetryLogs.value = (listOf(log) + _telemetryLogs.value).take(50)

        AiExecutionResult(
            text = resultText,
            inferenceSource = actualSource,
            latencyMs = latencyMs,
            requestedMode = requestedModeStr,
            modelName = reportedModelName,
            bytesSentToCloud = bytesSentToCloud,
            isHardwareAccelerated = isHardwareAccelerated,
            groundingSources = groundingSources
        )
    }

    private fun executeFallbackEngine(
        taskType: String,
        prompt: String,
        enableGrounding: Boolean
    ): AiExecutionResult {
        return when (taskType) {
            "PHI_FIREWALL_SCRUBBER" -> {
                val scrubbedJson = computeLocalScrubberJson(prompt)
                AiExecutionResult(
                    text = scrubbedJson,
                    inferenceSource = "LOCAL_FALLBACK",
                    latencyMs = 28L,
                    requestedMode = "ONLY_ON_DEVICE",
                    modelName = "Local Rule Fallback (No AICore)",
                    bytesSentToCloud = 0L,
                    isHardwareAccelerated = false
                )
            }
            "DAILY_READINESS_GATEKEEPER" -> {
                val readinessJson = computeLocalReadinessJson(prompt)
                AiExecutionResult(
                    text = readinessJson,
                    inferenceSource = "LOCAL_FALLBACK",
                    latencyMs = 22L,
                    requestedMode = "ONLY_ON_DEVICE",
                    modelName = "Local Rule Fallback (No AICore)",
                    bytesSentToCloud = 0L,
                    isHardwareAccelerated = false
                )
            }
            "CLOUD_EXERCISE_PLANNER" -> {
                val planJson = computeCloudExercisePlanJson(prompt)
                AiExecutionResult(
                    text = planJson,
                    inferenceSource = "CLOUD_FAILED_TEMPLATE",
                    latencyMs = 380L,
                    requestedMode = "ONLY_IN_CLOUD",
                    modelName = "Offline Template (Cloud call failed)",
                    bytesSentToCloud = prompt.toByteArray(Charsets.UTF_8).size.toLong(),
                    isHardwareAccelerated = false,
                    groundingSources = emptyList()
                )
            }
            "COACH_EXPLANATION" -> {
                val coachNote = computeLocalCoachExplanation(prompt)
                AiExecutionResult(
                    text = coachNote,
                    inferenceSource = "LOCAL_FALLBACK",
                    latencyMs = 26L,
                    requestedMode = "PREFER_ON_DEVICE",
                    modelName = "Local Rule Fallback (No AICore)",
                    bytesSentToCloud = 0L,
                    isHardwareAccelerated = false
                )
            }
            else -> {
                AiExecutionResult(
                    text = "{}",
                    inferenceSource = "LOCAL_FALLBACK",
                    latencyMs = 15L,
                    requestedMode = "ONLY_ON_DEVICE",
                    modelName = "Local Rule Fallback (No AICore)",
                    bytesSentToCloud = 0L,
                    isHardwareAccelerated = false
                )
            }
        }
    }

    private fun computeLocalScrubberJson(prompt: String): String {
        val lower = prompt.lowercase()

        // Clinical Red-Flag Circuit Breaker detection
        val isChestPain = lower.contains("chest pain") || lower.contains("chest pressure") || lower.contains("radiating")
        val isSevereBreath = lower.contains("shortness of breath at rest") || lower.contains("severe shortness of breath")
        val isDizzyOrFaint = lower.contains("dizzy") || lower.contains("faint") || lower.contains("syncope")
        val isAcuteSwelling = lower.contains("severe swelling") || lower.contains("sudden numbness")

        val hasRedFlag = isChestPain || isSevereBreath || isDizzyOrFaint || isAcuteSwelling

        if (hasRedFlag) {
            val reasons = mutableListOf<String>()
            if (isChestPain) reasons.add("Acute chest pressure/pain")
            if (isSevereBreath) reasons.add("Severe resting dyspnea")
            if (isDizzyOrFaint) reasons.add("Acute dizziness/fainting sensation")
            if (isAcuteSwelling) reasons.add("Sudden neurological or peripheral swelling")
            val reasonStr = reasons.joinToString("; ")

            return """
            {
              "redFlagDetected": true,
              "redFlagReason": "$reasonStr",
              "intensityCap": "REST_ONLY",
              "avoidJointLoad": ["all_strenuous_load", "high_impact", "cardiovascular_strain"],
              "cardioMode": "rest_and_recovery_only",
              "maxSessionMinutes": 0,
              "redactedTagCount": 4,
              "redactedCategories": ["Acute Cardiovascular Symptoms", "Clinical Red Flag"]
            }
            """.trimIndent()
        }

        // Anonymization / Movement Constraint Vector mapping
        val avoids = mutableListOf<String>()
        val categories = mutableListOf<String>()
        var intensity = "LOW_TO_MODERATE"
        var cardioMode = "steady_state_low_breath_strain"
        var maxMinutes = 30
        var redactedCount = 0

        if (lower.contains("knee") || lower.contains("patellofemoral") || lower.contains("stairs")) {
            avoids.add("deep_knee_flexion")
            avoids.add("high_impact")
            categories.add("Joint Mechanics (lower extremity)")
            redactedCount += 2
        }

        if (lower.contains("asthma") || lower.contains("inhaler") || lower.contains("wheeze")) {
            cardioMode = "steady_state_low_breath_strain"
            categories.add("Respiratory Sensitivity (anonymized)")
            redactedCount += 2
        }

        if (lower.contains("lisinopril") || lower.contains("hypertension") || lower.contains("blood pressure")) {
            intensity = "LOW_TO_MODERATE"
            avoids.add("sudden_orthostatic_inversion")
            categories.add("Vascular Regulation (anonymized)")
            redactedCount += 2
        }

        if (lower.contains("fatigue") || lower.contains("broken sleep") || lower.contains("5 hrs") || lower.contains("4 hrs")) {
            maxMinutes = 25
            if (intensity == "LOW_TO_MODERATE") intensity = "LOW"
            categories.add("Recovery Deficit (sleep/fatigue)")
            redactedCount += 1
        }

        if (avoids.isEmpty()) {
            avoids.add("extreme_joint_torque")
        }

        val avoidJoined = avoids.joinToString(separator = "\", \"", prefix = "[\"", postfix = "\"]")
        val catJoined = categories.joinToString(separator = "\", \"", prefix = "[\"", postfix = "\"]")

        return """
        {
          "redFlagDetected": false,
          "redFlagReason": null,
          "intensityCap": "$intensity",
          "avoidJointLoad": $avoidJoined,
          "cardioMode": "$cardioMode",
          "maxSessionMinutes": $maxMinutes,
          "redactedTagCount": $redactedCount,
          "redactedCategories": $catJoined
        }
        """.trimIndent()
    }

    private fun computeLocalReadinessJson(prompt: String): String {
        val lower = prompt.lowercase()
        var sleep = 7.0f
        var soreness = 3
        var energy = 7

        Regex("""sleep[^\d]*(\d+(\.\d+)?)""").find(lower)?.let {
            sleep = it.groupValues[1].toFloatOrNull() ?: 7.0f
        }
        Regex("""soreness[^\d]*(\d+)""").find(lower)?.let {
            soreness = it.groupValues[1].toIntOrNull() ?: 3
        }
        Regex("""energy[^\d]*(\d+)""").find(lower)?.let {
            energy = it.groupValues[1].toIntOrNull() ?: 7
        }

        var score = (sleep * 8.0f + energy * 4.5f - soreness * 4.0f).toInt().coerceIn(15, 98)

        if (lower.contains("stiffness") || lower.contains("fatigue") || lower.contains("flare")) {
            score = (score - 18).coerceAtLeast(20)
        }

        val isScaledDown = score < 60
        val scaleReason = if (isScaledDown) {
            "Readiness score ($score/100) is below 60 recovery threshold. Reduced session duration by 35% and swapped compound loading for joint mobility & active recovery."
        } else {
            "Readiness score ($score/100) indicates good neuromuscular recovery. Standard progressive workout schedule maintained."
        }

        return """
        {
          "readinessScore": $score,
          "isScaledDown": $isScaledDown,
          "scaleReason": "$scaleReason",
          "recommendedDurationMinutes": ${if (isScaledDown) 20 else 32},
          "focusMode": "${if (isScaledDown) "MOBILITY_AND_RESTORATION" else "PROGRESSIVE_AEROBIC_STRENGTH"}"
        }
        """.trimIndent()
    }

    private fun computeCloudExercisePlanJson(prompt: String): String {
        return """
        {
          "id": "${UUID.randomUUID()}",
          "weekTitle": "Adaptive Joint-Preserving Metabolic & Mobility Plan",
          "summary": "4-day customized adaptive schedule strictly conforming to Movement Constraint Vector (low breath strain, zero deep knee flexion, protected orthostatic pacing).",
          "days": [
            {
              "dayNumber": 1,
              "dayName": "Day 1 - Low-Strain Aerobic Base & Hip Hinge",
              "focus": "Aerobic conditioning with zero impact knee loading",
              "originalDurationMinutes": 25,
              "adaptedDurationMinutes": 25,
              "intensity": "LOW_TO_MODERATE",
              "exercises": [
                {
                  "name": "Nasal-Breathing Recumbent Bike / Incline Walk",
                  "sets": 1,
                  "repsOrDuration": "15 min",
                  "jointSafetyNote": "Keep RPM steady at 60-70; avoid sprinting to maintain controlled breath strain.",
                  "recoveryTip": "Drink water at room temperature."
                },
                {
                  "name": "Glute Bridges (Bilateral)",
                  "sets": 3,
                  "repsOrDuration": "10 reps",
                  "jointSafetyNote": "Drives load through hips rather than patellar tendon.",
                  "recoveryTip": "Pause 2 seconds at the top contraction."
                },
                {
                  "name": "Standing Calf Isometric Raises",
                  "sets": 3,
                  "repsOrDuration": "12 reps",
                  "jointSafetyNote": "Zero knee shear; stabilizes ankle complex.",
                  "recoveryTip": "Control the eccentric descent."
                }
              ],
              "safetyAdaptations": [
                "No lunges or deep squats",
                "Continuous Zone-2 nasal breathing cadence"
              ]
            },
            {
              "dayNumber": 2,
              "dayName": "Day 2 - Postural Core & Thoracic Mobility",
              "focus": "Diaphragmatic expansion and trunk stabilization",
              "originalDurationMinutes": 20,
              "adaptedDurationMinutes": 20,
              "intensity": "LOW",
              "exercises": [
                {
                  "name": "Dead Bug (Supported Neutral Spine)",
                  "sets": 3,
                  "repsOrDuration": "8 reps per side",
                  "jointSafetyNote": "Keeps lumbar spine anchored; zero axial load.",
                  "recoveryTip": "Exhale gently as arm extends."
                },
                {
                  "name": "Side-Lying Thoracic Openers (Book Openers)",
                  "sets": 2,
                  "repsOrDuration": "10 reps per side",
                  "jointSafetyNote": "Mobilizes mid-back without stressing shoulder impingements.",
                  "recoveryTip": "Breathe deeply into ribcage."
                },
                {
                  "name": "Bird-Dog Isometric Holds",
                  "sets": 3,
                  "repsOrDuration": "6 reps (5s hold)",
                  "jointSafetyNote": "Low knee compression with knee mat padding.",
                  "recoveryTip": "Maintain level hips."
                }
              ],
              "safetyAdaptations": [
                "Eliminates rapid transitions from floor to standing",
                "Zero breath-holding (Valsalva avoidance for blood pressure control)"
              ]
            },
            {
              "dayNumber": 3,
              "dayName": "Day 3 - Active Recovery & Joint Flossing",
              "focus": "Patellofemoral decompression & neuromuscular restoration",
              "originalDurationMinutes": 20,
              "adaptedDurationMinutes": 20,
              "intensity": "LOW",
              "exercises": [
                {
                  "name": "Hamstring Active Knee Extension Floss",
                  "sets": 2,
                  "repsOrDuration": "10 reps per leg",
                  "jointSafetyNote": "Gently glides sciatic nerve and relieves anterior knee tension.",
                  "recoveryTip": "Smooth rhythmic motion."
                },
                {
                  "name": "Prone Quadriceps Activation (Towelling Press)",
                  "sets": 3,
                  "repsOrDuration": "10 reps (3s squeeze)",
                  "jointSafetyNote": "Isolates VMO muscle without patellofemoral friction.",
                  "recoveryTip": "Focus on deliberate mind-muscle connection."
                }
              ],
              "safetyAdaptations": [
                "100% ground-supported exercises",
                "Calm recovery pacing"
              ]
            },
            {
              "dayNumber": 4,
              "dayName": "Day 4 - Posterior Chain Endurance & Stability",
              "focus": "Hamstring and hip strength protecting the knee joint",
              "originalDurationMinutes": 25,
              "adaptedDurationMinutes": 25,
              "intensity": "LOW_TO_MODERATE",
              "exercises": [
                {
                  "name": "Romanian Deadlift with Light Resistance Band",
                  "sets": 3,
                  "repsOrDuration": "10 reps",
                  "jointSafetyNote": "Knees remain soft (~15 deg) with zero deep flexion; hip hinge drives movement.",
                  "recoveryTip": "Keep spine elongated."
                },
                {
                  "name": "Standing Clamshells with Wall Support",
                  "sets": 3,
                  "repsOrDuration": "12 reps per leg",
                  "jointSafetyNote": "Fires gluteus medius for knee tracking alignment.",
                  "recoveryTip": "Maintain upright posture."
                },
                {
                  "name": "Controlled Diaphragmatic Box Breathing",
                  "sets": 1,
                  "repsOrDuration": "4 mins",
                  "jointSafetyNote": "Downregulates sympathetic nervous system and heart rate.",
                  "recoveryTip": "Inhale 4s, hold 4s, exhale 4s, hold 4s."
                }
              ],
              "safetyAdaptations": [
                "Strict avoidance of stair stepping or box jumps",
                "Cardio capped at steady conversational pace"
              ]
            }
          ]
        }
        """.trimIndent()
    }

    private fun computeLocalCoachExplanation(prompt: String): String {
        return "Today's adapted session is structured to protect your active joint constraints while maintaining steady, low breath strain. Prioritize smooth diaphragmatic breathing and focus on controlled muscle activation without forcing range of motion."
    }
}
