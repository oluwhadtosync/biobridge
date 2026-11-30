@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package com.example.biobridge.data.ai

import android.content.Context
import android.util.Log
import com.example.biobridge.BuildConfig
import com.example.biobridge.data.model.GroundingSource
import com.example.biobridge.data.model.TelemetryLog
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.ai.DownloadStatus
import com.google.firebase.ai.FirebaseAI
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.OnDeviceModelOption
import com.google.firebase.ai.OnDeviceModelStatus
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FirebaseAIOnDeviceNotAvailableException
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ResponseStoppedException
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
import kotlinx.coroutines.withTimeout
import java.util.UUID

data class AiExecutionResult(
    val text: String,
    val inferenceSource: String, // "ON_DEVICE", "LOCAL_FALLBACK", "IN_CLOUD", "CLOUD_FAILED_TEMPLATE"
    val latencyMs: Long,
    val requestedMode: String,
    val modelName: String,
    val bytesSentToCloud: Long,
    val isHardwareAccelerated: Boolean,
    val groundingSources: List<GroundingSource> = emptyList(),
    val cloudErrorMessage: String? = null,
    val searchEntryPointContent: String? = null,
    val isOnDeviceDraft: Boolean = false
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

    private val _nanoModelName = MutableStateFlow<String?>(null)
    val nanoModelName: StateFlow<String?> = _nanoModelName.asStateFlow()

    var onDeviceModelOptionString: String = "STABLE"

    private val _effectiveOnDeviceOption = MutableStateFlow("STABLE")
    val effectiveOnDeviceOption: StateFlow<String> = _effectiveOnDeviceOption.asStateFlow()

    private var sessionCachedCloudModel: String? = null
    private val _resolvedCloudModel = MutableStateFlow<String>(AiModels.DEFAULT_CLOUD_MODEL)
    val resolvedCloudModel: StateFlow<String> = _resolvedCloudModel.asStateFlow()

    fun cacheResolvedCloudModel(model: String) {
        sessionCachedCloudModel = model
        _resolvedCloudModel.value = model
    }

    fun getFirebaseAi(): FirebaseAI {
        return Firebase.ai(backend = GenerativeBackend.googleAI())
    }

    suspend fun resolveActiveCloudModel(configuredModel: String? = null): String = withContext(Dispatchers.IO) {
        sessionCachedCloudModel?.let { return@withContext it }

        val candidates = AiModels.getCandidateList(configuredModel)

        val firebaseAi = try {
            getFirebaseAi()
        } catch (e: Exception) {
            null
        }

        if (firebaseAi == null) {
            val fallback = candidates.first()
            _resolvedCloudModel.value = fallback
            return@withContext fallback
        }

        var firstNonQuotaCandidate: String? = null

        for (candidate in candidates) {
            try {
                val testModel = firebaseAi.generativeModel(
                    modelName = candidate,
                    generationConfig = generationConfig {
                        maxOutputTokens = 256
                    }
                )
                val resp = testModel.generateContent("Reply with OK")
                Log.i(tag, "Successfully resolved active cloud model: $candidate")
                sessionCachedCloudModel = candidate
                _resolvedCloudModel.value = candidate
                return@withContext candidate
            } catch (stopEx: ResponseStoppedException) {
                val reason = stopEx.response.candidates.firstOrNull()?.finishReason
                if (reason == com.google.firebase.ai.type.FinishReason.MAX_TOKENS || stopEx.message?.contains("MAX_TOKENS") == true) {
                    Log.i(tag, "Resolved active cloud model ($candidate) with finishReason MAX_TOKENS")
                    sessionCachedCloudModel = candidate
                    _resolvedCloudModel.value = candidate
                    return@withContext candidate
                }
            } catch (e: Exception) {
                val rawMsg = e.message ?: ""
                val is404 = rawMsg.contains("not found", ignoreCase = true) || rawMsg.contains("404")
                val isQuota = rawMsg.contains("quota", ignoreCase = true) || rawMsg.contains("429")
                Log.w(tag, "Candidate $candidate check notice (is404=$is404, isQuota=$isQuota): ${describeError(e)}")
                if (!isQuota && !is404 && firstNonQuotaCandidate == null) {
                    firstNonQuotaCandidate = candidate
                }
            }
        }

        val fallback = firstNonQuotaCandidate ?: candidates.firstOrNull { it != "gemini-3.8-flash" } ?: candidates.first()
        _resolvedCloudModel.value = fallback
        fallback
    }

    fun invalidateCachedCloudModel(failedModel: String? = null) {
        if (failedModel == null || sessionCachedCloudModel == failedModel) {
            sessionCachedCloudModel = null
        }
    }

    fun getOnDeviceModelOption(): OnDeviceModelOption {
        return when (onDeviceModelOptionString.uppercase()) {
            "PREVIEW" -> OnDeviceModelOption.PREVIEW
            "PREVIEW_FAST" -> OnDeviceModelOption.PREVIEW_FAST
            else -> OnDeviceModelOption.STABLE
        }
    }

    fun getFormattedNanoName(): String {
        val raw = _nanoModelName.value
        return if (!raw.isNullOrBlank()) "Gemini Nano ($raw) via AICore" else "Gemini Nano via AICore"
    }

    fun stripFences(text: String): String {
        val trimmed = text.trim()
        val match = Regex("""```(?:json)?\s*([\s\S]*?)\s*```""").find(trimmed)
        if (match != null) {
            return match.groupValues[1].trim()
        }
        val firstBrace = trimmed.indexOf('{')
        val lastBrace = trimmed.lastIndexOf('}')
        if (firstBrace != -1 && lastBrace != -1 && lastBrace > firstBrace) {
            return trimmed.substring(firstBrace, lastBrace + 1).trim()
        }
        return trimmed
    }

    private val routerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    internal var downloadJob: Job? = null

    suspend fun checkOnDeviceModelReadiness(): String = withContext(Dispatchers.IO) {
        val configuredOption = getOnDeviceModelOption()
        var currentOption = configuredOption
        _effectiveOnDeviceOption.value = onDeviceModelOptionString.uppercase()

        try {
            val firebaseAi = getFirebaseAi()
            var generativeModel = firebaseAi.generativeModel(
                modelName = AiModels.DEFAULT_CLOUD_MODEL,
                onDeviceConfig = OnDeviceConfig(
                    mode = InferenceMode.PREFER_ON_DEVICE,
                    modelOption = currentOption
                )
            )
            var ext = generativeModel.onDeviceExtension
            var status = ext?.checkStatus()
            var statusStr = when (status) {
                OnDeviceModelStatus.AVAILABLE -> "AVAILABLE"
                OnDeviceModelStatus.DOWNLOADING -> "DOWNLOADING"
                OnDeviceModelStatus.DOWNLOADABLE -> "DOWNLOADABLE"
                else -> "UNAVAILABLE"
            }

            // If PREVIEW is configured and checkStatus() returns UNAVAILABLE, retry with STABLE automatically
            if (statusStr == "UNAVAILABLE" && configuredOption != OnDeviceModelOption.STABLE) {
                try {
                    val stableModel = firebaseAi.generativeModel(
                        modelName = AiModels.DEFAULT_CLOUD_MODEL,
                        onDeviceConfig = OnDeviceConfig(
                            mode = InferenceMode.PREFER_ON_DEVICE,
                            modelOption = OnDeviceModelOption.STABLE
                        )
                    )
                    val stableExt = stableModel.onDeviceExtension
                    val stableStatus = stableExt?.checkStatus()
                    val stableStatusStr = when (stableStatus) {
                        OnDeviceModelStatus.AVAILABLE -> "AVAILABLE"
                        OnDeviceModelStatus.DOWNLOADING -> "DOWNLOADING"
                        OnDeviceModelStatus.DOWNLOADABLE -> "DOWNLOADABLE"
                        else -> "UNAVAILABLE"
                    }
                    if (stableStatusStr != "UNAVAILABLE") {
                        ext = stableExt
                        statusStr = stableStatusStr
                        currentOption = OnDeviceModelOption.STABLE
                        _effectiveOnDeviceOption.value = "STABLE"
                        Log.i(tag, "Gemini Nano $configuredOption option returned UNAVAILABLE; successfully failed over to STABLE ($statusStr).")
                    }
                } catch (e: Exception) {
                    Log.d(tag, "STABLE failover check note: ${e.message}")
                }
            }

            if (ext != null) {
                try {
                    val rawName = ext.getModelName()
                    if (!rawName.isNullOrBlank()) {
                        _nanoModelName.value = rawName
                    }
                } catch (e: Exception) {
                    Log.d(tag, "getModelName note: ${e.message}")
                }
            }

            _nanoStatus.value = if (statusStr == "DOWNLOADING" && _nanoDownloadProgress.value != null) {
                "DOWNLOADING (${_nanoDownloadProgress.value}%)"
            } else {
                statusStr
            }
            _isNanoReady.value = (statusStr == "AVAILABLE")

            if (statusStr == "AVAILABLE" && ext != null) {
                try {
                    ext.warmUp()
                    Log.d(tag, "Gemini Nano warmUp executed in checkOnDeviceModelReadiness.")
                } catch (e: Exception) {
                    Log.d(tag, "warmUp note: ${e.message}")
                }
            }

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
                val firebaseAi = getFirebaseAi()
                val onDeviceConfig = OnDeviceConfig(
                    mode = InferenceMode.PREFER_ON_DEVICE,
                    modelOption = getOnDeviceModelOption()
                )
                val generativeModel = firebaseAi.generativeModel(
                    modelName = AiModels.DEFAULT_CLOUD_MODEL,
                    onDeviceConfig = onDeviceConfig
                )
                val ext = generativeModel.onDeviceExtension
                if (ext != null) {
                    try {
                        val name = ext.getModelName()
                        if (!name.isNullOrBlank()) _nanoModelName.value = name
                    } catch (e: Exception) {
                        Log.d(tag, "getModelName note: ${e.message}")
                    }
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
                                val refreshed = try {
                                    when (ext.checkStatus()) {
                                        OnDeviceModelStatus.AVAILABLE -> "AVAILABLE"
                                        OnDeviceModelStatus.DOWNLOADING -> "DOWNLOADING"
                                        OnDeviceModelStatus.DOWNLOADABLE -> "DOWNLOADABLE"
                                        else -> "UNAVAILABLE"
                                    }
                                } catch (e: Exception) {
                                    "AVAILABLE"
                                }
                                _nanoStatus.value = refreshed
                                _isNanoReady.value = (refreshed == "AVAILABLE")
                                Log.i(tag, "Gemini Nano download complete. Post-download status: $refreshed.")
                                if (refreshed == "AVAILABLE") {
                                    try {
                                        ext.warmUp()
                                        Log.i(tag, "Gemini Nano warmUp executed after download.")
                                    } catch (e: Exception) {
                                        Log.d(tag, "warmUp error: ${e.message}")
                                    }
                                }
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
        cloudModelName: String = AiModels.DEFAULT_CLOUD_MODEL,
        enableGrounding: Boolean = false,
        maxTokens: Int? = 1024,
        isOffline: Boolean = false,
        fallbackInput: String = ""
    ): AiExecutionResult = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        var actualSource = "LOCAL_FALLBACK"
        var reportedModelName = "Local Rule Fallback (No AICore)"
        var resultText = ""
        var isHardwareAccelerated = false
        var bytesSentToCloud = 0L
        val groundingSources = mutableListOf<GroundingSource>()
        var cloudExceptionMessage: String? = null
        var searchEntryPointContent: String? = null
        var isOnDeviceDraft = false

        if (mode == InferenceMode.ONLY_ON_DEVICE) {
            // Re-check status cheaply before each ONLY_ON_DEVICE call
            var freshStatus = checkOnDeviceModelReadiness()

            // If status is DOWNLOADABLE/DOWNLOADING, await the download flow (timeout ~20s)
            if (freshStatus == "DOWNLOADABLE" || freshStatus.startsWith("DOWNLOADING")) {
                try {
                    withTimeout(20_000L) {
                        val job = startOnDeviceModelDownload()
                        job?.join()
                    }
                } catch (e: Exception) {
                    Log.w(tag, "Awaiting Nano download timed out/cancelled: ${e.message}")
                }
                freshStatus = checkOnDeviceModelReadiness()
            }

            // Task requires on-device privacy (Zero Cloud Egress)
            if (freshStatus == "AVAILABLE") {
                // Real Gemini Nano hardware inference
                try {
                    val firebaseAi = getFirebaseAi()
                    val onDeviceConfig = OnDeviceConfig(
                        mode = InferenceMode.ONLY_ON_DEVICE,
                        maxOutputTokens = maxTokens,
                        modelOption = getOnDeviceModelOption()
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
                        reportedModelName = getFormattedNanoName()
                        isHardwareAccelerated = true
                        bytesSentToCloud = 0L
                    } else {
                        throw IllegalStateException("Empty output from on-device model")
                    }
                } catch (e: Exception) {
                    val errorClass = e.javaClass.simpleName
                    Log.w(tag, "On-device inference exception ($errorClass: ${e.message}). Using honest local safety rule fallback.")
                    val fallback = executeFallbackEngine(taskType, fallbackInput, enableGrounding)
                    resultText = fallback.text
                    actualSource = "LOCAL_FALLBACK"
                    reportedModelName = "Local Rule Fallback (No AICore)"
                    bytesSentToCloud = 0L
                }
            } else {
                // Honest Local Rule Fallback: AICore is UNAVAILABLE / not ready
                val fallback = executeFallbackEngine(taskType, fallbackInput, enableGrounding)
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
                val fallback = executeFallbackEngine(taskType, fallbackInput, enableGrounding)
                resultText = fallback.text
                actualSource = "LOCAL_FALLBACK"
                reportedModelName = "Local Rule Fallback (No AICore)"
                bytesSentToCloud = 0L
            } else {
                val effectiveMode = if (isOffline && isNanoAvailable) InferenceMode.ONLY_ON_DEVICE else InferenceMode.PREFER_ON_DEVICE
                var attemptedCloud = false
                val effectiveCloudModel = if (!isOffline) resolveActiveCloudModel(cloudModelName) else cloudModelName
                try {
                    val firebaseAi = getFirebaseAi()
                    val onDeviceConfig = OnDeviceConfig(
                        mode = effectiveMode,
                        maxOutputTokens = maxTokens,
                        modelOption = getOnDeviceModelOption()
                    )
                    val generativeModel = firebaseAi.generativeModel(
                        modelName = effectiveCloudModel,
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
                            reportedModelName = getFormattedNanoName()
                            isHardwareAccelerated = true
                            bytesSentToCloud = 0L
                        } else {
                            reportedModelName = effectiveCloudModel
                            isHardwareAccelerated = false
                            bytesSentToCloud = prompt.toByteArray(Charsets.UTF_8).size.toLong()
                        }
                    } else {
                        throw IllegalStateException("Empty response from PREFER_ON_DEVICE model")
                    }
                } catch (e: Exception) {
                    val errorMsg = e.message ?: e.javaClass.simpleName
                    Log.w(tag, "PREFER_ON_DEVICE fallback note ($errorMsg). Using local rule coach.")
                    val fallback = executeFallbackEngine(taskType, fallbackInput, enableGrounding)
                    resultText = fallback.text
                    actualSource = "LOCAL_FALLBACK"
                    reportedModelName = "Local Rule Fallback (No AICore)"
                    bytesSentToCloud = if (attemptedCloud) prompt.toByteArray(Charsets.UTF_8).size.toLong() else 0L
                    cloudExceptionMessage = errorMsg
                }
            }
        } else {
            // mode == PREFER_IN_CLOUD or ONLY_IN_CLOUD
            val freshStatus = try {
                withTimeout(5_000L) {
                    checkOnDeviceModelReadiness()
                }
            } catch (e: Exception) {
                Log.w(tag, "Nano availability wait exceeded/failed (max 5s): ${e.message}")
                "UNAVAILABLE"
            }
            val isNanoAvailable = (freshStatus == "AVAILABLE")

            if (isOffline) {
                // When offline, PREFER_IN_CLOUD generates an on-device draft with Nano if available, else template fallback
                if (isNanoAvailable) {
                    try {
                        val firebaseAi = getFirebaseAi()
                        val onDeviceConfig = OnDeviceConfig(
                            mode = InferenceMode.ONLY_ON_DEVICE,
                            maxOutputTokens = maxTokens ?: 4096,
                            modelOption = getOnDeviceModelOption()
                        )
                        val generativeModel = firebaseAi.generativeModel(
                            modelName = AiModels.DEFAULT_CLOUD_MODEL,
                            generationConfig = generationConfig {
                                responseMimeType = "application/json"
                            },
                            onDeviceConfig = onDeviceConfig
                        )
                        val response = generativeModel.generateContent(prompt)
                        val out = response.text
                        if (!out.isNullOrBlank()) {
                            resultText = stripFences(out)
                            actualSource = "ON_DEVICE"
                            reportedModelName = "${getFormattedNanoName()} (on-device draft)"
                            isHardwareAccelerated = true
                            bytesSentToCloud = 0L
                            isOnDeviceDraft = true
                        } else {
                            throw IllegalStateException("Empty draft plan from Nano")
                        }
                    } catch (e: Exception) {
                        Log.w(tag, "Offline on-device draft plan failed ($e). Cloud fallback unavailable offline.")
                        resultText = ""
                        actualSource = "CLOUD_FAILED"
                        reportedModelName = "Cloud Unavailable (Offline)"
                        bytesSentToCloud = 0L
                        isHardwareAccelerated = false
                        cloudExceptionMessage = "Device is offline and on-device draft failed ($e)."
                    }
                } else {
                    Log.w(tag, "Device is offline and Gemini Nano is unavailable.")
                    resultText = ""
                    actualSource = "CLOUD_FAILED"
                    reportedModelName = "Cloud Unavailable (Offline)"
                    bytesSentToCloud = 0L
                    isHardwareAccelerated = false
                    cloudExceptionMessage = "Device is offline and Gemini Nano is unavailable on this hardware."
                }
            } else {
                // Online execution: try candidate models in fallback order
                bytesSentToCloud = prompt.toByteArray(Charsets.UTF_8).size.toLong()
                val candidateModels = AiModels.getCandidateList(cloudModelName).toMutableList()
                sessionCachedCloudModel?.let { cached ->
                    if (candidateModels.contains(cached)) {
                        candidateModels.remove(cached)
                        candidateModels.add(0, cached)
                    }
                }

                val firebaseAi = try {
                    getFirebaseAi()
                } catch (e: Exception) {
                    null
                }

                var cloudSuccess = false
                var lastCloudError: String? = null

                if (firebaseAi != null) {
                    for (candidateModel in candidateModels) {
                        try {
                            // Pure Firebase AI Logic Cloud Inference (no external Google Search tool)
                            val generativeModel = firebaseAi.generativeModel(
                                modelName = candidateModel,
                                generationConfig = generationConfig {
                                    responseMimeType = "application/json"
                                    maxOutputTokens = maxTokens ?: 4096
                                }
                            )
                            val response = generativeModel.generateContent(prompt)
                            val raw = response.text ?: ""
                            if (raw.isNotBlank()) {
                                val clean = stripFences(raw)
                                if (clean.isNotBlank()) {
                                    resultText = clean
                                    actualSource = "IN_CLOUD"
                                    reportedModelName = candidateModel
                                    sessionCachedCloudModel = candidateModel
                                    _resolvedCloudModel.value = candidateModel
                                    cloudSuccess = true
                                    groundingSources.clear()
                                    searchEntryPointContent = null
                                    Log.i(tag, "Firebase AI Logic cloud inference succeeded on: $candidateModel")
                                    break
                                }
                            }
                        } catch (stopEx: ResponseStoppedException) {
                            val reason = stopEx.response.candidates.firstOrNull()?.finishReason?.name ?: "UNKNOWN"
                            Log.w(tag, "ResponseStoppedException on $candidateModel: FinishReason=$reason")
                            lastCloudError = "ResponseStopped: $reason"
                        } catch (e: Exception) {
                            val errDesc = describeError(e)
                            Log.w(tag, "Candidate $candidateModel failed in executeInference: $errDesc")
                            lastCloudError = errDesc
                            if (sessionCachedCloudModel == candidateModel) {
                                sessionCachedCloudModel = null
                            }
                        }
                    }
                }

                if (!cloudSuccess) {
                    val errorMsg = lastCloudError ?: "Cloud inference unavailable"
                    cloudExceptionMessage = errorMsg
                    Log.w(tag, "All cloud candidates failed ($errorMsg). Checking on-device draft capability.")

                    var nanoDraftSucceeded = false
                    if (isNanoAvailable && firebaseAi != null) {
                        try {
                            withTimeout(5_000L) {
                                val onDeviceConfig = OnDeviceConfig(
                                    mode = InferenceMode.ONLY_ON_DEVICE,
                                    maxOutputTokens = maxTokens ?: 4096,
                                    modelOption = getOnDeviceModelOption()
                                )
                                val generativeModel = firebaseAi.generativeModel(
                                    modelName = candidateModels.firstOrNull() ?: AiModels.DEFAULT_CLOUD_MODEL,
                                    generationConfig = generationConfig {
                                        responseMimeType = "application/json"
                                    },
                                    onDeviceConfig = onDeviceConfig
                                )
                                val response = generativeModel.generateContent(prompt)
                                val out = response.text
                                if (!out.isNullOrBlank()) {
                                    resultText = stripFences(out)
                                    actualSource = "ON_DEVICE"
                                    reportedModelName = "${getFormattedNanoName()} (on-device draft)"
                                    isHardwareAccelerated = true
                                    isOnDeviceDraft = true
                                    nanoDraftSucceeded = true
                                    Log.i(tag, "Cloud call failed; successfully drafted ungrounded plan on Gemini Nano.")
                                }
                            }
                        } catch (nanoEx: Exception) {
                            Log.w(tag, "On-device draft fallback on Nano failed: ${nanoEx.message}")
                        }
                    }

                    if (!nanoDraftSucceeded) {
                        resultText = ""
                        actualSource = "CLOUD_FAILED"
                        reportedModelName = "Cloud Unavailable"
                        bytesSentToCloud = (if (fallbackInput.isNotBlank()) fallbackInput else prompt).toByteArray(Charsets.UTF_8).size.toLong()
                        groundingSources.clear()
                        cloudExceptionMessage = errorMsg
                    }
                }
            }
        }

        val latencyMs = (System.currentTimeMillis() - startTime).coerceAtLeast(14L)

        if (actualSource == "ON_DEVICE") {
            _localInferenceCount.value += 1
            bytesSentToCloud = 0L
        } else if (actualSource == "LOCAL_FALLBACK") {
            _localInferenceCount.value += 1
            // Retain bytesSentToCloud if recorded as attempted cloud egress
        } else if (actualSource == "IN_CLOUD") {
            _cloudInferenceCount.value += 1
            if (bytesSentToCloud == 0L) {
                bytesSentToCloud = prompt.toByteArray(Charsets.UTF_8).size.toLong()
            }
        } else {
            // CLOUD_FAILED, CLOUD_FAILED_TEMPLATE, or LOCAL_UNAVAILABLE:
            // Do NOT increment cloudInferenceCount for failed cloud calls!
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
            InferenceMode.PREFER_IN_CLOUD -> "PREFER_IN_CLOUD"
            InferenceMode.ONLY_IN_CLOUD -> "ONLY_IN_CLOUD"
            else -> mode.toString()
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
            groundingSources = groundingSources,
            cloudErrorMessage = cloudExceptionMessage,
            searchEntryPointContent = searchEntryPointContent,
            isOnDeviceDraft = isOnDeviceDraft
        )
    }

    internal fun executeFallbackEngine(
        taskType: String,
        fallbackInput: String,
        enableGrounding: Boolean
    ): AiExecutionResult {
        return when (taskType) {
            "PHI_FIREWALL_SCRUBBER" -> {
                val scrubbedJson = computeLocalScrubberJson(fallbackInput)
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
                val readinessJson = computeLocalReadinessJson(fallbackInput)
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
                AiExecutionResult(
                    text = "",
                    inferenceSource = "CLOUD_FAILED",
                    latencyMs = 0L,
                    requestedMode = "ONLY_IN_CLOUD",
                    modelName = "Cloud Unavailable",
                    bytesSentToCloud = fallbackInput.toByteArray(Charsets.UTF_8).size.toLong(),
                    isHardwareAccelerated = false,
                    groundingSources = emptyList(),
                    cloudErrorMessage = "Cloud inference failed or unavailable and on-device draft is not supported on this device."
                )
            }
            "COACH_EXPLANATION" -> {
                val coachNote = computeLocalCoachExplanation(fallbackInput)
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

    private fun computeLocalScrubberJson(input: String): String {
        val lower = input.lowercase()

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

    private fun computeLocalReadinessJson(input: String): String {
        val pairs = input.split(";").mapNotNull {
            val parts = it.split("=", limit = 2)
            if (parts.size == 2) parts[0].trim().lowercase() to parts[1].trim() else null
        }.toMap()

        val sleep = pairs["sleep"]?.toFloatOrNull() ?: 7.0f
        val soreness = pairs["soreness"]?.toIntOrNull() ?: 3
        val energy = pairs["energy"]?.toIntOrNull() ?: 7
        val flare = pairs["flare"] ?: ""

        var score = (sleep * 8.0f + energy * 4.5f - soreness * 4.0f).toInt()
        val flareLower = flare.lowercase()
        if (flare.isNotBlank() && (flareLower.contains("stiffness") || flareLower.contains("fatigue") || flareLower.contains("flare"))) {
            score -= 18
        }
        score = score.coerceIn(15, 98)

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



    private fun computeLocalCoachExplanation(prompt: String): String {
        return "Today's adapted session is structured to protect your active joint constraints while maintaining steady, low breath strain. Prioritize smooth diaphragmatic breathing and focus on controlled muscle activation without forcing range of motion."
    }

    fun checkLocalRedFlag(healthText: String): Pair<Boolean, String?> {
        val lower = healthText.lowercase()
        val isChestPain = lower.contains("chest pain") || lower.contains("chest pressure") || lower.contains("radiating")
        val isSevereBreath = lower.contains("shortness of breath at rest") || lower.contains("severe shortness of breath")
        val isDizzyOrFaint = lower.contains("dizzy") || lower.contains("faint") || lower.contains("syncope")
        val isAcuteSwelling = lower.contains("severe swelling") || lower.contains("sudden numbness")

        val hasRedFlag = isChestPain || isSevereBreath || isDizzyOrFaint || isAcuteSwelling
        if (!hasRedFlag) return Pair(false, null)

        val reasons = mutableListOf<String>()
        if (isChestPain) reasons.add("Acute chest pressure/pain")
        if (isSevereBreath) reasons.add("Severe resting dyspnea")
        if (isDizzyOrFaint) reasons.add("Acute dizziness/fainting sensation")
        if (isAcuteSwelling) reasons.add("Sudden neurological or peripheral swelling")
        return Pair(true, reasons.joinToString("; "))
    }

    fun logParseFailureFallback(
        taskType: String,
        prompt: String,
        rawOutput: String,
        error: String
    ) {
        val log = TelemetryLog(
            id = UUID.randomUUID().toString(),
            timestamp = System.currentTimeMillis(),
            taskType = taskType,
            requestedMode = "ONLY_ON_DEVICE",
            actualInferenceSource = "ON_DEVICE_PARSE_FAILED→LOCAL_FALLBACK",
            latencyMs = 12L,
            bytesSentToCloud = 0L,
            modelName = "Local Rule Fallback (Parse Failed)",
            isOffline = false,
            promptSnippet = prompt.take(90).replace("\n", " "),
            outputSnippet = "Parse Error: $error | ${rawOutput.take(80).replace("\n", " ")}",
            errorMessage = "Parse failure: $error"
        )
        _telemetryLogs.value = (listOf(log) + _telemetryLogs.value).take(50)
    }
}
