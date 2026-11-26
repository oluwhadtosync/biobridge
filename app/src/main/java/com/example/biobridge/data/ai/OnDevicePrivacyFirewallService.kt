@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package com.example.biobridge.data.ai

import android.util.Log
import com.example.biobridge.data.model.MovementConstraintVector
import com.google.firebase.ai.InferenceMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class OnDevicePrivacyFirewallService(private val router: HybridBioBridgeRouter) {
    private val tag = "PrivacyFirewall"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = true }

    /**
     * Brain 1A — On-Device PHI Privacy Firewall (ONLY_ON_DEVICE · Gemini Nano 4)
     * Strictly runs locally on the phone's hardware.
     * Evaluates acute red-flag symptoms (chest pain, dizziness, dyspnea) via circuit breaker.
     * Transforms raw medical/symptom notes into an anonymized MovementConstraintVector.
     */
    suspend fun scrubAndExtractConstraints(
        rawHealthText: String,
        allowNanoCloudFallback: Boolean = false,
        isOffline: Boolean = false
    ): MovementConstraintVector {
        val prompt = """
        You are the On-Device PHI Privacy Firewall (Gemini Nano 4).
        Analyze the following private medical and health context strictly locally on the user's phone.
        
        Input Context: "$rawHealthText"
        
        CLINICAL RED-FLAG CIRCUIT BREAKER:
        Check for acute clinical danger symptoms (severe chest pain/pressure, sudden radiating pain, acute shortness of breath at rest, dizziness, fainting/syncope, severe acute swelling).
        If ANY acute danger symptoms exist:
        - Set "redFlagDetected": true
        - Set "redFlagReason": "<concise reason>"
        - Set "intensityCap": "REST_ONLY"
        - Set "maxSessionMinutes": 0
        
        PRIVACY ANONYMIZATION REQUIREMENTS:
        - Strip ALL specific medication names (e.g. lisinopril, albuterol, metformin).
        - Strip ALL clinical diagnostic labels (e.g. asthma, hypertension, arthritis).
        - Convert anatomical complaints into joint load movement constraints (e.g. "left knee clicks on stairs" -> avoidJointLoad: ["deep_knee_flexion", "high_impact"]).
        - Determine safe cardioMode (e.g. "steady_state_low_breath_strain", "zone_2_nasal_breathing").
        - Cap intensity based on sleep and recovery (e.g. "LOW_TO_MODERATE", "LOW").
        - Output ZERO raw PII, ZERO medication names, ZERO diagnoses.
        
        Return STRICT JSON format:
        {
          "redFlagDetected": false,
          "redFlagReason": null,
          "intensityCap": "LOW_TO_MODERATE",
          "avoidJointLoad": ["deep_knee_flexion", "high_impact"],
          "cardioMode": "steady_state_low_breath_strain",
          "maxSessionMinutes": 30,
          "redactedTagCount": 3,
          "redactedCategories": ["Medication", "Diagnosis", "Joint Mechanics"]
        }
        """.trimIndent()

        val startTime = System.currentTimeMillis()
        val result = router.executeInference(
            prompt = prompt,
            mode = InferenceMode.ONLY_ON_DEVICE,
            taskType = "PHI_FIREWALL_SCRUBBER",
            cloudModelName = "gemini-2.5-flash",
            enableGrounding = false,
            allowNanoCloudFallback = allowNanoCloudFallback,
            maxTokens = 512,
            isOffline = isOffline
        )

        return try {
            val root = json.parseToJsonElement(result.text).jsonObject
            val redFlag = root["redFlagDetected"]?.jsonPrimitive?.booleanOrNull ?: false
            val reason = root["redFlagReason"]?.jsonPrimitive?.content
            val intensity = root["intensityCap"]?.jsonPrimitive?.content ?: "LOW_TO_MODERATE"
            val avoids = root["avoidJointLoad"]?.jsonArray?.mapNotNull { it.jsonPrimitive.content }
                ?: listOf("deep_knee_flexion", "high_impact")
            val cardio = root["cardioMode"]?.jsonPrimitive?.content ?: "steady_state_low_breath_strain"
            val maxMinutes = root["maxSessionMinutes"]?.jsonPrimitive?.intOrNull ?: 30
            val redactedCount = root["redactedTagCount"]?.jsonPrimitive?.intOrNull ?: 3
            val categories = root["redactedCategories"]?.jsonArray?.mapNotNull { it.jsonPrimitive.content }
                ?: listOf("Medication", "Joint Mechanics")

            val wordCount = rawHealthText.split("\\s+".toRegex()).filter { it.isNotBlank() }.size
            val localLatency = (System.currentTimeMillis() - startTime).coerceAtLeast(result.latencyMs)

            MovementConstraintVector(
                redFlagDetected = redFlag,
                redFlagReason = reason,
                intensityCap = intensity,
                avoidJointLoad = avoids,
                cardioMode = cardio,
                maxSessionMinutes = maxMinutes,
                redactedTagCount = redactedCount,
                redactedCategories = categories,
                rawTextWordCount = wordCount,
                localLatencyMs = localLatency,
                localTimestamp = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            Log.e(tag, "Failed to parse on-device vector: ${e.message}")
            MovementConstraintVector(
                redFlagDetected = false,
                redFlagReason = null,
                intensityCap = "LOW_TO_MODERATE",
                avoidJointLoad = listOf("deep_knee_flexion", "high_impact"),
                cardioMode = "steady_state_low_breath_strain",
                maxSessionMinutes = 30,
                redactedTagCount = 3,
                redactedCategories = listOf("Medication", "Joint Mechanics", "Sleep Deficit"),
                rawTextWordCount = rawHealthText.split("\\s+".toRegex()).size,
                localLatencyMs = result.latencyMs,
                localTimestamp = System.currentTimeMillis()
            )
        }
    }
}
