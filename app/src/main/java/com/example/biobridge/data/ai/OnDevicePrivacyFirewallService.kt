@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package com.example.biobridge.data.ai

import android.util.Log
import com.example.biobridge.data.model.MovementConstraintVector
import com.google.firebase.ai.InferenceMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class OnDevicePrivacyFirewallService(private val router: HybridBioBridgeRouter) {
    private val tag = "PrivacyFirewall"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = true; explicitNulls = true }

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

    /**
     * Brain 1A — On-Device PHI Privacy Firewall (ONLY_ON_DEVICE · Gemini Nano)
     * Strictly runs locally on the phone's hardware.
     * Evaluates acute red-flag symptoms (chest pain, dizziness, dyspnea) via circuit breaker.
     * Transforms raw medical/symptom notes into an anonymized MovementConstraintVector.
     */
    suspend fun scrubAndExtractConstraints(
        rawHealthText: String,
        cloudModelName: String = AiModels.DEFAULT_CLOUD_MODEL,
        isOffline: Boolean = false
    ): MovementConstraintVector {
        val prompt = """
        You are the On-Device PHI Privacy Firewall (Gemini Nano).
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
            cloudModelName = cloudModelName,
            enableGrounding = false,
            maxTokens = 512,
            isOffline = isOffline,
            fallbackInput = rawHealthText
        )

        // Defense in depth: ALWAYS run local regex red-flag detector on raw text
        val regexCheck = router.checkLocalRedFlag(rawHealthText)
        val regexRedFlag = regexCheck.first

        return try {
            val cleanJson = stripFences(result.text)
            val root = json.parseToJsonElement(cleanJson).jsonObject
            val nanoRedFlag = root["redFlagDetected"]?.jsonPrimitive?.booleanOrNull ?: false
            val nanoReason = root["redFlagReason"]?.jsonPrimitive?.contentOrNull?.takeIf { it != "null" && it.isNotBlank() }

            // Defense in depth: redFlagDetected = nanoResult || regexResult
            val finalRedFlag = nanoRedFlag || regexRedFlag
            val finalReason = if (!finalRedFlag) {
                null
            } else {
                when {
                    nanoRedFlag && regexRedFlag -> {
                        listOfNotNull(nanoReason, regexCheck.second)
                            .flatMap { it.split(";") }
                            .map { it.trim() }
                            .filter { it.isNotBlank() && it != "null" }
                            .distinct()
                            .joinToString("; ")
                            .ifBlank { "Acute symptom cues detected" }
                    }
                    regexRedFlag -> regexCheck.second
                    else -> nanoReason ?: "Acute symptom cues detected"
                }
            }

            val detectionSource = when {
                finalRedFlag && nanoRedFlag && result.inferenceSource == "ON_DEVICE" -> result.modelName
                finalRedFlag -> "On-device safety rules"
                result.inferenceSource == "ON_DEVICE" -> result.modelName
                else -> "On-device safety rules"
            }

            val intensity = if (finalRedFlag) "REST_ONLY" else (root["intensityCap"]?.jsonPrimitive?.content ?: "LOW_TO_MODERATE")
            val avoids = if (finalRedFlag) {
                listOf("all_strenuous_load", "high_impact", "cardiovascular_strain")
            } else {
                root["avoidJointLoad"]?.jsonArray?.mapNotNull { it.jsonPrimitive.content }
                    ?: listOf("deep_knee_flexion", "high_impact")
            }
            val cardio = if (finalRedFlag) "rest_and_recovery_only" else (root["cardioMode"]?.jsonPrimitive?.content ?: "steady_state_low_breath_strain")
            val maxMinutes = if (finalRedFlag) 0 else (root["maxSessionMinutes"]?.jsonPrimitive?.intOrNull ?: 30)
            val redactedCount = root["redactedTagCount"]?.jsonPrimitive?.intOrNull ?: 3
            val categories = root["redactedCategories"]?.jsonArray?.mapNotNull { it.jsonPrimitive.content }
                ?: listOf("Medication", "Joint Mechanics")

            val wordCount = rawHealthText.split("\\s+".toRegex()).filter { it.isNotBlank() }.size
            val localLatency = (System.currentTimeMillis() - startTime).coerceAtLeast(result.latencyMs)

            MovementConstraintVector(
                redFlagDetected = finalRedFlag,
                redFlagReason = finalReason,
                detectionSource = detectionSource,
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
            Log.e(tag, "Failed to parse on-device vector: ${e.message}. Using full local rule engine fallback.")
            // Log parse failure in telemetry with source "ON_DEVICE_PARSE_FAILED→LOCAL_FALLBACK"
            router.logParseFailureFallback(
                taskType = "PHI_FIREWALL_SCRUBBER",
                prompt = prompt,
                rawOutput = result.text,
                error = e.message ?: "JSON parse error"
            )

            // Never default redFlagDetected=false on parse failure! Use full local rule engine result
            val fallback = router.executeFallbackEngine("PHI_FIREWALL_SCRUBBER", rawHealthText, enableGrounding = false)
            val cleanFallback = stripFences(fallback.text)
            val root = json.parseToJsonElement(cleanFallback).jsonObject
            val fbRedFlag = root["redFlagDetected"]?.jsonPrimitive?.booleanOrNull ?: false
            val combinedRedFlag = fbRedFlag || regexRedFlag

            val fbReason = root["redFlagReason"]?.jsonPrimitive?.contentOrNull?.takeIf { it != "null" && it.isNotBlank() }
            val combinedReason = if (!combinedRedFlag) {
                null
            } else {
                when {
                    fbRedFlag && regexRedFlag -> {
                        listOfNotNull(fbReason, regexCheck.second)
                            .flatMap { it.split(";") }
                            .map { it.trim() }
                            .filter { it.isNotBlank() && it != "null" }
                            .distinct()
                            .joinToString("; ")
                            .ifBlank { "Acute symptom cues detected" }
                    }
                    regexRedFlag -> regexCheck.second
                    else -> fbReason ?: "Acute symptom cues detected"
                }
            }

            MovementConstraintVector(
                redFlagDetected = combinedRedFlag,
                redFlagReason = combinedReason,
                detectionSource = "On-device safety rules",
                intensityCap = if (combinedRedFlag) "REST_ONLY" else (root["intensityCap"]?.jsonPrimitive?.content ?: "LOW_TO_MODERATE"),
                avoidJointLoad = if (combinedRedFlag) {
                    listOf("all_strenuous_load", "high_impact", "cardiovascular_strain")
                } else {
                    root["avoidJointLoad"]?.jsonArray?.mapNotNull { it.jsonPrimitive.content } ?: listOf("deep_knee_flexion", "high_impact")
                },
                cardioMode = if (combinedRedFlag) "rest_and_recovery_only" else (root["cardioMode"]?.jsonPrimitive?.content ?: "steady_state_low_breath_strain"),
                maxSessionMinutes = if (combinedRedFlag) 0 else (root["maxSessionMinutes"]?.jsonPrimitive?.intOrNull ?: 30),
                redactedTagCount = root["redactedTagCount"]?.jsonPrimitive?.intOrNull ?: 3,
                redactedCategories = root["redactedCategories"]?.jsonArray?.mapNotNull { it.jsonPrimitive.content } ?: listOf("Medication", "Joint Mechanics"),
                rawTextWordCount = rawHealthText.split("\\s+".toRegex()).filter { it.isNotBlank() }.size,
                localLatencyMs = (System.currentTimeMillis() - startTime).coerceAtLeast(15L),
                localTimestamp = System.currentTimeMillis()
            )
        }
    }
}
