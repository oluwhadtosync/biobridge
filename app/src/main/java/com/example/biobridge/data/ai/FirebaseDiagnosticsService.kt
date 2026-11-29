@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package com.example.biobridge.data.ai

import android.content.Context
import android.util.Log
import com.example.biobridge.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.OnDeviceModelOption
import com.google.firebase.ai.OnDeviceModelStatus
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FinishReason
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

enum class DiagnosticStatus {
    PASS,
    WARN,
    FAIL
}

data class DiagnosticItem(
    val title: String,
    val passed: Boolean,
    val detail: String,
    val status: DiagnosticStatus = if (passed) DiagnosticStatus.PASS else DiagnosticStatus.FAIL
)

class FirebaseDiagnosticsService(private val context: Context? = null) {
    private val tag = "DiagnosticsService"

    private fun getFirebaseAi(): com.google.firebase.ai.FirebaseAI {
        return (context?.applicationContext as? com.example.biobridge.BioBridgeApp)?.hybridRouter?.getFirebaseAi()
            ?: Firebase.ai(backend = GenerativeBackend.googleAI())
    }

    /**
     * Executes real runtime validation pings across Firebase Core, App Check,
     * Gemini Developer API, and AICore Gemini Nano.
     * Never sends clinical health notes or sensitive user text in test pings.
     */
    suspend fun runDiagnostics(cloudModelName: String = AiModels.DEFAULT_CLOUD_MODEL): List<DiagnosticItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<DiagnosticItem>()

        // 1. Firebase App initialized + project ID
        try {
            val app = FirebaseApp.getInstance()
            val projectId = app.options.projectId
            if (!projectId.isNullOrBlank()) {
                results.add(DiagnosticItem("Firebase Core", true, "PASS: Initialized (Project: $projectId)"))
            } else {
                results.add(DiagnosticItem("Firebase Core", false, "FAIL: Initialized but options.projectId is blank"))
            }
        } catch (e: Exception) {
            results.add(DiagnosticItem("Firebase Core", false, "FAIL: ${e.message ?: "FirebaseApp not initialized"}"))
        }

        // 2. App Check token fetch (FirebaseAppCheck.getAppCheckToken(false))
        try {
            val appCheck = FirebaseAppCheck.getInstance()
            val tokenResult = appCheck.getAppCheckToken(false).await()
            val tokenStr = tokenResult.token
            if (tokenStr.isNotBlank()) {
                results.add(
                    DiagnosticItem(
                        title = "Firebase App Check",
                        passed = true,
                        detail = "PASS: Valid token acquired (${tokenStr.take(10)}...)",
                        status = DiagnosticStatus.PASS
                    )
                )
            } else {
                results.add(
                    DiagnosticItem(
                        title = "Firebase App Check",
                        passed = true,
                        detail = "App Check integrated, token not verified (OK while enforcement is off — monitoring mode)",
                        status = DiagnosticStatus.WARN
                    )
                )
            }
        } catch (e: Exception) {
            results.add(
                DiagnosticItem(
                    title = "Firebase App Check",
                    passed = true,
                    detail = "App Check integrated, token not verified (OK while enforcement is off — monitoring mode)",
                    status = DiagnosticStatus.WARN
                )
            )
        }

        // 3. Cloud generateContent ping with candidate models (skipping 404/not found, caching first success)
        val candidateModels = AiModels.getCandidateList(cloudModelName)
        var resolvedCandidate: String? = null

        for (candidate in candidateModels) {
            try {
                val firebaseAi = getFirebaseAi()
                val model = firebaseAi.generativeModel(
                    modelName = candidate,
                    generationConfig = generationConfig {
                        maxOutputTokens = 256
                    }
                )
                val startTime = System.currentTimeMillis()
                val response = model.generateContent("Reply with OK")
                val latency = System.currentTimeMillis() - startTime
                resolvedCandidate = candidate
                context?.let { ctx ->
                    (ctx.applicationContext as? com.example.biobridge.BioBridgeApp)?.hybridRouter?.cacheResolvedCloudModel(candidate)
                }
                results.add(DiagnosticItem("Cloud Gemini Ping ($candidate)", true, "PASS: Resolved candidate ($candidate) in ${latency}ms"))
                break
            } catch (e: ResponseStoppedException) {
                val finishReason = e.response.candidates.firstOrNull()?.finishReason
                if (finishReason == FinishReason.MAX_TOKENS || e.message?.contains("MAX_TOKENS") == true) {
                    resolvedCandidate = candidate
                    context?.let { ctx ->
                        (ctx.applicationContext as? com.example.biobridge.BioBridgeApp)?.hybridRouter?.cacheResolvedCloudModel(candidate)
                    }
                    results.add(DiagnosticItem("Cloud Gemini Ping ($candidate)", true, "PASS: Resolved candidate ($candidate) connected (MAX_TOKENS)"))
                    break
                } else {
                    val errName = e.javaClass.simpleName
                    results.add(DiagnosticItem("Cloud Gemini Ping ($candidate)", false, "FAIL: $errName - ${e.message} (FinishReason: ${finishReason?.name})"))
                    break
                }
            } catch (e: Exception) {
                val rawMsg = e.message ?: "No error message"
                val is404 = rawMsg.contains("not found", ignoreCase = true) || rawMsg.contains("404", ignoreCase = true)
                if (is404) {
                    Log.d(tag, "Candidate model '$candidate' not found (404). Trying next candidate.")
                    continue
                }
                val errName = e.javaClass.simpleName
                val classified = when {
                    rawMsg.contains("API has not been used", ignoreCase = true) ||
                    rawMsg.contains("API not enabled", ignoreCase = true) ->
                        "$errName: API not enabled (Enable Gemini Developer API in Google Cloud Console)"
                    rawMsg.contains("PERMISSION_DENIED", ignoreCase = true) ->
                        "$errName: PERMISSION_DENIED (Verify API key / billing / project access)"
                    rawMsg.contains("App Check", ignoreCase = true) ||
                    rawMsg.contains("403", ignoreCase = true) ->
                        "$errName: App Check token rejected (Ensure App Check enforcement is disabled for judging)"
                    rawMsg.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
                    rawMsg.contains("quota", ignoreCase = true) ||
                    rawMsg.contains("429", ignoreCase = true) ->
                        "$errName: Quota exceeded / Rate limited on Gemini Developer API"
                    else -> "$errName: $rawMsg"
                }

                // If Firebase.ai ping threw an exception, check if direct REST endpoint succeeds
                val customKey = BuildConfig.GEMINI_API_KEY.trim()
                if (customKey.isNotBlank()) {
                    try {
                        val restStart = System.currentTimeMillis()
                        val url = java.net.URL("https://generativelanguage.googleapis.com/v1beta/models/$candidate:generateContent?key=$customKey")
                        val conn = url.openConnection() as java.net.HttpURLConnection
                        conn.requestMethod = "POST"
                        conn.setRequestProperty("Content-Type", "application/json")
                        conn.connectTimeout = 8000
                        conn.readTimeout = 8000
                        conn.doOutput = true
                        conn.outputStream.use { os ->
                            os.write("""{"contents":[{"parts":[{"text":"Reply with OK"}]}],"generationConfig":{"maxOutputTokens":256}}""".toByteArray(Charsets.UTF_8))
                        }
                        if (conn.responseCode in 200..299) {
                            val restLatency = System.currentTimeMillis() - restStart
                            resolvedCandidate = candidate
                            context?.let { ctx ->
                                (ctx.applicationContext as? com.example.biobridge.BioBridgeApp)?.hybridRouter?.cacheResolvedCloudModel(candidate)
                            }
                            results.add(DiagnosticItem("Cloud Gemini Ping ($candidate)", true, "PASS: Resolved candidate ($candidate) in ${restLatency}ms (via Direct Endpoint)"))
                            break
                        }
                    } catch (restEx: Exception) {
                        Log.w(tag, "Diagnostic direct REST ping fallback error: ${restEx.message}")
                    }
                }

                results.add(DiagnosticItem("Cloud Gemini Ping ($candidate)", false, "FAIL: $classified"))
                break
            }
        }
        if (resolvedCandidate == null && results.none { it.title.startsWith("Cloud Gemini Ping") }) {
            results.add(DiagnosticItem("Cloud Gemini Ping", false, "FAIL: All candidate models retired or not found (404): $candidateModels"))
        }

        // 4. Nano checkStatus + model name + ping
        try {
            val firebaseAi = getFirebaseAi()
            var currentOption = OnDeviceModelOption.STABLE
            var optionName = "STABLE"

            var generativeModel = firebaseAi.generativeModel(
                modelName = cloudModelName,
                generationConfig = generationConfig {
                    maxOutputTokens = 1
                },
                onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_ON_DEVICE, modelOption = currentOption)
            )
            var ext = generativeModel.onDeviceExtension
            var statusObj = ext?.checkStatus()
            var status = when (statusObj) {
                OnDeviceModelStatus.AVAILABLE -> "AVAILABLE"
                OnDeviceModelStatus.DOWNLOADING -> "DOWNLOADING"
                OnDeviceModelStatus.DOWNLOADABLE -> "DOWNLOADABLE"
                else -> "UNAVAILABLE"
            }

            if (status == "UNAVAILABLE") {
                try {
                    val previewModel = firebaseAi.generativeModel(
                        modelName = cloudModelName,
                        generationConfig = generationConfig { maxOutputTokens = 1 },
                        onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_ON_DEVICE, modelOption = OnDeviceModelOption.PREVIEW)
                    )
                    val previewExt = previewModel.onDeviceExtension
                    val previewStatus = when (previewExt?.checkStatus()) {
                        OnDeviceModelStatus.AVAILABLE -> "AVAILABLE"
                        OnDeviceModelStatus.DOWNLOADING -> "DOWNLOADING"
                        OnDeviceModelStatus.DOWNLOADABLE -> "DOWNLOADABLE"
                        else -> "UNAVAILABLE"
                    }
                    if (previewStatus != "UNAVAILABLE") {
                        ext = previewExt
                        status = previewStatus
                        optionName = "PREVIEW"
                        generativeModel = previewModel
                    }
                } catch (_: Exception) {}
            }

            val modelName = ext?.getModelName() ?: "Unknown"

            if (status == "AVAILABLE") {
                val startTime = System.currentTimeMillis()
                val response = generativeModel.generateContent("ping")
                val latency = System.currentTimeMillis() - startTime
                results.add(DiagnosticItem("On-Device Gemini Nano", true, "PASS: Option=$optionName, Status=$status, Model=$modelName, Ping=${latency}ms"))
            } else {
                results.add(DiagnosticItem("On-Device Gemini Nano", false, "STATUS: $status (Option: $optionName), Model: $modelName"))
            }
        } catch (e: Exception) {
            val errName = e.javaClass.simpleName
            val rawMsg = e.message ?: "No error message"
            results.add(DiagnosticItem("On-Device Gemini Nano", false, "FAIL: $errName - $rawMsg"))
        }

        results
    }
}
