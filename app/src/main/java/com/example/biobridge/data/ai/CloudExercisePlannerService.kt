@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package com.example.biobridge.data.ai

import android.util.Log
import com.example.biobridge.data.model.ExerciseItem
import com.example.biobridge.data.model.GroundingSource
import com.example.biobridge.data.model.MovementConstraintVector
import com.example.biobridge.data.model.WorkoutDay
import com.example.biobridge.data.model.WorkoutPlan
import com.google.firebase.ai.InferenceMode
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID

class CloudExercisePlannerService(private val router: HybridBioBridgeRouter) {
    private val tag = "CloudExercisePlanner"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; prettyPrint = true; encodeDefaults = true; explicitNulls = true }

    /**
     * Strict PII Scrubbing Guardrail:
     * Inspects the outgoing payload before dispatching to Cloud Gemini.
     * Throws an SecurityException if ANY banned raw clinical keywords or medication names are found.
     */
    fun assertStrictlyScrubbed(vectorJson: String) {
        val lower = vectorJson.lowercase()
        val bannedKeywords = listOf(
            "lisinopril", "albuterol", "metformin", "amlodipine", "atorvastatin",
            "asthma", "hypertension", "diabetes", "arthritis", "diagnosis",
            "prescription", "patient", "medical history", "ssn", "dr."
        )

        for (banned in bannedKeywords) {
            if (lower.contains(banned)) {
                throw SecurityException("Strict PII Firewall Violation: Raw medical identifier '$banned' detected in cloud payload!")
            }
        }
    }

    /**
     * Brain 2 — Clinical Exercise-Science Planner (PREFER_IN_CLOUD · Cloud Gemini via Firebase AI Logic)
     * Fires ONLY when online (or falls back to on-device draft via Gemini Nano).
     * Receives ONLY the scrubbed MovementConstraintVector (never raw notes).
     */
    suspend fun generateGroundedPlan(
        vector: MovementConstraintVector,
        cloudModelName: String = AiModels.DEFAULT_CLOUD_MODEL,
        enableGrounding: Boolean = false,
        isOffline: Boolean = false
    ): WorkoutPlan {
        if (vector.redFlagDetected) {
            throw IllegalStateException("Clinical Red Flag is active. Cloud workout generation is strictly blocked by circuit breaker.")
        }

        val scrubbedPayload = json.encodeToString(vector)
        assertStrictlyScrubbed(scrubbedPayload)

        val prompt = """
        You are the Clinical Exercise-Science Planner (Cloud Gemini via Firebase AI Logic).
        You receive an anonymized, privacy-scrubbed Movement Constraint Vector:
        
        $scrubbedPayload
        
        TASK:
        Formulate a 4-day adaptive joint-preserving workout and mobility plan.
        - Strictly enforce intensityCap: "${vector.intensityCap}".
        - Strictly avoid joints/movements in avoidJointLoad: ${vector.avoidJointLoad}.
        - Adhere to cardioMode: "${vector.cardioMode}".
        - Keep sessions under ${vector.maxSessionMinutes} minutes.
        - Base recommendations on clinical exercise guidelines from the American Heart Association (AHA) and CDC physical activity standards.
        
        Return STRICT JSON format:
        {
          "weekTitle": "4-Day Adaptive Movement & Conditioning Plan",
          "summary": "4-day adaptive plan tailored to constraint vector.",
          "days": [
            {
              "dayNumber": 1,
              "dayName": "Day 1 - Low-Strain Aerobic Base & Hip Hinge",
              "focus": "Aerobic conditioning with zero knee shear",
              "originalDurationMinutes": 25,
              "adaptedDurationMinutes": 25,
              "intensity": "LOW_TO_MODERATE",
              "exercises": [
                {
                  "name": "Nasal-Breathing Recumbent Bike / Incline Walk",
                  "sets": 1,
                  "repsOrDuration": "15 min",
                  "jointSafetyNote": "Keep steady cadence; avoid sprinting.",
                  "recoveryTip": "Drink water."
                },
                {
                  "name": "Glute Bridges (Bilateral)",
                  "sets": 3,
                  "repsOrDuration": "10 reps",
                  "jointSafetyNote": "Drives load through hips rather than patellar tendon.",
                  "recoveryTip": "Pause 2s at top."
                }
              ],
              "safetyAdaptations": [
                "Zero lunges or deep squats",
                "Conversational breathing pace"
              ]
            }
          ]
        }
        """.trimIndent()

        val result = try {
            withTimeout(45_000L) {
                router.executeInference(
                    prompt = prompt,
                    mode = InferenceMode.PREFER_IN_CLOUD,
                    taskType = "CLOUD_EXERCISE_PLANNER",
                    cloudModelName = cloudModelName,
                    enableGrounding = enableGrounding,
                    maxTokens = 4096,
                    isOffline = isOffline,
                    fallbackInput = scrubbedPayload
                )
            }
        } catch (te: kotlinx.coroutines.TimeoutCancellationException) {
            throw IllegalStateException("Plan generation timed out after 45s. Please retry.")
        }

        if (result.inferenceSource == "CLOUD_FAILED" || result.text.isBlank()) {
            val err = result.cloudErrorMessage ?: "Cloud workout plan generation failed. Please check your internet connection and retry."
            throw IllegalStateException(err)
        }

        val isDraft = result.isOnDeviceDraft

        val cleanText = router.stripFences(result.text)
        val root = try {
            json.parseToJsonElement(cleanText).jsonObject
        } catch (e: Exception) {
            throw IllegalStateException("Failed to parse AI plan output as JSON: ${e.message}")
        }

        val title = root["weekTitle"]?.jsonPrimitive?.content
            ?: root["title"]?.jsonPrimitive?.content
            ?: "4-Day Adaptive Movement & Conditioning Plan"
        val summary = root["summary"]?.jsonPrimitive?.content
            ?: "4-day customized adaptive schedule conforming to Movement Constraint Vector."

        val daysArray = root["days"]?.jsonArray
            ?: root["plan"]?.jsonArray
            ?: root["schedule"]?.jsonArray
            ?: root["workoutDays"]?.jsonArray

        val parsedDays = daysArray?.mapNotNull { dayEl ->
            val dayObj = try { dayEl.jsonObject } catch (e: Exception) { null } ?: return@mapNotNull null
            val num = dayObj["dayNumber"]?.jsonPrimitive?.intOrNull
                ?: dayObj["day"]?.jsonPrimitive?.intOrNull ?: 1
            val name = dayObj["dayName"]?.jsonPrimitive?.content
                ?: dayObj["title"]?.jsonPrimitive?.content ?: "Day $num Routine"
            val focus = dayObj["focus"]?.jsonPrimitive?.content ?: "General conditioning"
            val origDur = dayObj["originalDurationMinutes"]?.jsonPrimitive?.intOrNull
                ?: dayObj["durationMinutes"]?.jsonPrimitive?.intOrNull ?: vector.maxSessionMinutes
            val adaptDur = dayObj["adaptedDurationMinutes"]?.jsonPrimitive?.intOrNull ?: origDur
            val intens = dayObj["intensity"]?.jsonPrimitive?.content ?: vector.intensityCap

            val exercises = dayObj["exercises"]?.jsonArray?.mapNotNull { exEl ->
                val exObj = try { exEl.jsonObject } catch (e: Exception) { null }
                if (exObj != null) {
                    val exName = exObj["name"]?.jsonPrimitive?.content ?: "Movement"
                    val sets = exObj["sets"]?.jsonPrimitive?.intOrNull ?: 3
                    val reps = exObj["repsOrDuration"]?.jsonPrimitive?.content
                        ?: exObj["reps"]?.jsonPrimitive?.content ?: "10 reps"
                    val note = exObj["jointSafetyNote"]?.jsonPrimitive?.content ?: "Safe joint positioning."
                    val tip = exObj["recoveryTip"]?.jsonPrimitive?.content ?: "Rest 60s."
                    ExerciseItem(exName, sets, reps, note, tip)
                } else {
                    val text = try { exEl.jsonPrimitive.content } catch (e: Exception) { null }
                    if (!text.isNullOrBlank()) {
                        ExerciseItem(text, 3, "10 reps", "Safe joint positioning.", "Rest 60s.")
                    } else null
                }
            } ?: emptyList()

            val adapts = dayObj["safetyAdaptations"]?.jsonArray?.mapNotNull {
                try { it.jsonPrimitive.content } catch (e: Exception) { null }
            } ?: emptyList()

            WorkoutDay(num, name, focus, origDur, adaptDur, intens, exercises, adapts)
        } ?: emptyList()

        if (parsedDays.isEmpty()) {
            throw IllegalStateException("AI generated plan did not contain valid workout days. Please retry.")
        }

        val sources = result.groundingSources
        val isUngrounded = isDraft

        return WorkoutPlan(
            id = UUID.randomUUID().toString(),
            weekTitle = title,
            summary = summary,
            days = parsedDays,
            groundingSources = sources,
            cloudModelUsed = result.modelName,
            latencyMs = result.latencyMs,
            isOfflineCached = false,
            isTemplateFallback = false,
            isUngrounded = isUngrounded,
            isOnDeviceDraft = isDraft,
            cloudErrorMessage = result.cloudErrorMessage,
            searchEntryPointContent = result.searchEntryPointContent,
            createdAt = System.currentTimeMillis()
        )
    }
}
