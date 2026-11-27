@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package com.example.biobridge.data.ai

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.OnDeviceModelStatus
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class DiagnosticItem(
    val title: String,
    val passed: Boolean,
    val detail: String
)

class FirebaseDiagnosticsService(private val context: Context? = null) {
    private val tag = "DiagnosticsService"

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
                results.add(DiagnosticItem("Firebase App Check", true, "PASS: Valid token acquired (${tokenStr.take(10)}...)"))
            } else {
                results.add(DiagnosticItem("Firebase App Check", false, "FAIL: Empty token returned. Register debug secret in Firebase Console."))
            }
        } catch (e: Exception) {
            val msg = e.message ?: e.javaClass.simpleName
            results.add(DiagnosticItem("Firebase App Check", false, "FAIL: $msg (Ensure debug token is registered under App Check in Firebase Console)"))
        }

        // 3. 1-token cloud generateContent ping with configured cloud model
        try {
            val firebaseAi = Firebase.ai(backend = GenerativeBackend.googleAI())
            val model = firebaseAi.generativeModel(
                modelName = cloudModelName,
                generationConfig = generationConfig {
                    maxOutputTokens = 1
                }
            )
            val startTime = System.currentTimeMillis()
            val response = model.generateContent("ping")
            val latency = System.currentTimeMillis() - startTime
            results.add(DiagnosticItem("Cloud Gemini Ping ($cloudModelName)", true, "PASS: 1-token ping succeeded in ${latency}ms"))
        } catch (e: Exception) {
            val rawMsg = e.message ?: e.javaClass.simpleName
            val classified = when {
                rawMsg.contains("API has not been used", ignoreCase = true) ||
                rawMsg.contains("API not enabled", ignoreCase = true) ->
                    "API not enabled (Enable Gemini Developer API in Google Cloud Console)"
                rawMsg.contains("PERMISSION_DENIED", ignoreCase = true) ->
                    "PERMISSION_DENIED (Verify API key / billing / project access)"
                rawMsg.contains("App Check", ignoreCase = true) ||
                rawMsg.contains("403", ignoreCase = true) ->
                    "App Check failed (Register debug secret in Firebase Console > App Check > Debug tokens)"
                rawMsg.contains("not found", ignoreCase = true) ||
                rawMsg.contains("404", ignoreCase = true) ->
                    "Model not found (Check cloud_model_name: $cloudModelName)"
                rawMsg.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
                rawMsg.contains("quota", ignoreCase = true) ||
                rawMsg.contains("429", ignoreCase = true) ->
                    "Quota exceeded / Rate limited on Gemini Developer API"
                else -> rawMsg
            }
            results.add(DiagnosticItem("Cloud Gemini Ping ($cloudModelName)", false, "FAIL: $classified"))
        }

        // 4. Nano checkStatus + model name + tiny ONLY_ON_DEVICE ping
        try {
            val firebaseAi = Firebase.ai(backend = GenerativeBackend.googleAI())
            val onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_ON_DEVICE)
            val generativeModel = firebaseAi.generativeModel(
                modelName = cloudModelName,
                generationConfig = generationConfig {
                    maxOutputTokens = 1
                },
                onDeviceConfig = onDeviceConfig
            )
            val ext = generativeModel.onDeviceExtension
            val statusObj = ext?.checkStatus()
            val status = when (statusObj) {
                OnDeviceModelStatus.AVAILABLE -> "AVAILABLE"
                OnDeviceModelStatus.DOWNLOADING -> "DOWNLOADING"
                OnDeviceModelStatus.DOWNLOADABLE -> "DOWNLOADABLE"
                OnDeviceModelStatus.UNAVAILABLE -> "UNAVAILABLE"
                else -> "UNAVAILABLE"
            }
            val modelName = ext?.getModelName() ?: "Unknown"

            if (status == "AVAILABLE") {
                val startTime = System.currentTimeMillis()
                val response = generativeModel.generateContent("ping")
                val latency = System.currentTimeMillis() - startTime
                results.add(DiagnosticItem("On-Device Gemini Nano", true, "PASS: Status=$status, Model=$modelName, Ping=${latency}ms"))
            } else {
                results.add(DiagnosticItem("On-Device Gemini Nano", false, "STATUS: $status, Model: $modelName (Hardware AICore not available on this device)"))
            }
        } catch (e: Exception) {
            val rawMsg = e.message ?: e.javaClass.simpleName
            results.add(DiagnosticItem("On-Device Gemini Nano", false, "FAIL: $rawMsg (AICore on-device acceleration not available)"))
        }

        results
    }
}
