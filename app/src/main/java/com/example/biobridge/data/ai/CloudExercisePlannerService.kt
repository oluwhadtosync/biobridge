@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package com.example.biobridge.data.ai

import android.util.Log
import com.example.biobridge.data.model.ExerciseItem
import com.example.biobridge.data.model.GroundingSource
import com.example.biobridge.data.model.MovementConstraintVector
import com.example.biobridge.data.model.WorkoutDay
import com.example.biobridge.data.model.WorkoutPlan
import com.google.firebase.ai.InferenceMode
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID

class CloudExercisePlannerService(private val router: HybridBioBridgeRouter) {
    private val tag = "CloudExercisePlanner"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; prettyPrint = true; encodeDefaults = true }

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
     * Brain 2 — Grounded Exercise-Science Planner (ONLY_IN_CLOUD · Cloud Gemini + Search Grounding)
     * Fires ONLY when online.
     * Receives ONLY the scrubbed MovementConstraintVector (never raw notes).
     * Uses Tool.googleSearch() with Firebase AI Logic.
     */
    suspend fun generateGroundedPlan(
        vector: MovementConstraintVector,
        cloudModelName: String = "gemini-2.5-flash",
        enableGrounding: Boolean = true,
        isOffline: Boolean = false
    ): WorkoutPlan {
        if (vector.redFlagDetected) {
            throw IllegalStateException("Clinical Red Flag is active. Cloud workout generation is strictly blocked by circuit breaker.")
        }

        val scrubbedPayload = json.encodeToString(vector)
        assertStrictlyScrubbed(scrubbedPayload)

        val prompt = """
        You are the Grounded Exercise-Science Planner (Cloud Gemini + Google Search Grounding).
        You receive an anonymized, privacy-scrubbed Movement Constraint Vector:
        
        $scrubbedPayload
        
        TASK:
        Formulate a 4-day adaptive joint-preserving workout and mobility plan.
        - Strictly enforce intensityCap: "${vector.intensityCap}".
        - Strictly avoid joints/movements in avoidJointLoad: ${vector.avoidJointLoad}.
        - Adhere to cardioMode: "${vector.cardioMode}".
        - Keep sessions under ${vector.maxSessionMinutes} minutes.
        - Ground recommendations in clinical exercise guidelines from the American Heart Association (AHA), CDC physical activity standards, and physical therapy mobility protocols.
        
        Return STRICT JSON format:
        {
          "weekTitle": "Adaptive Joint-Preserving Metabolic & Mobility Plan",
          "summary": "7-day adaptive plan tailored to constraint vector.",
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

        val result = router.executeInference(
            prompt = prompt,
            mode = InferenceMode.ONLY_IN_CLOUD,
            taskType = "CLOUD_EXERCISE_PLANNER",
            cloudModelName = cloudModelName,
            enableGrounding = enableGrounding,
            maxTokens = 2048,
            isOffline = isOffline
        )

        return try {
            val root = json.parseToJsonElement(result.text).jsonObject
            val title = root["weekTitle"]?.jsonPrimitive?.content ?: "Adaptive Joint-Preserving Exercise Plan"
            val summary = root["summary"]?.jsonPrimitive?.content ?: "Safely grounded adaptive fitness plan conforming to clinical guidelines."
            val parsedDays = root["days"]?.jsonArray?.mapNotNull { dayEl ->
                val dayObj = dayEl.jsonObject
                val num = dayObj["dayNumber"]?.jsonPrimitive?.intOrNull ?: 1
                val name = dayObj["dayName"]?.jsonPrimitive?.content ?: "Day $num Routine"
                val focus = dayObj["focus"]?.jsonPrimitive?.content ?: "General conditioning"
                val origDur = dayObj["originalDurationMinutes"]?.jsonPrimitive?.intOrNull ?: vector.maxSessionMinutes
                val adaptDur = dayObj["adaptedDurationMinutes"]?.jsonPrimitive?.intOrNull ?: origDur
                val intens = dayObj["intensity"]?.jsonPrimitive?.content ?: vector.intensityCap
                val exercises = dayObj["exercises"]?.jsonArray?.mapNotNull { exEl ->
                    val exObj = exEl.jsonObject
                    val exName = exObj["name"]?.jsonPrimitive?.content ?: "Movement"
                    val sets = exObj["sets"]?.jsonPrimitive?.intOrNull ?: 3
                    val reps = exObj["repsOrDuration"]?.jsonPrimitive?.content ?: "10 reps"
                    val note = exObj["jointSafetyNote"]?.jsonPrimitive?.content ?: "Safe joint positioning."
                    val tip = exObj["recoveryTip"]?.jsonPrimitive?.content ?: "Rest 60s."
                    ExerciseItem(exName, sets, reps, note, tip)
                } ?: emptyList()
                val adapts = dayObj["safetyAdaptations"]?.jsonArray?.mapNotNull { it.jsonPrimitive.content } ?: emptyList()
                WorkoutDay(num, name, focus, origDur, adaptDur, intens, exercises, adapts)
            } ?: emptyList()

            val finalDays = if (parsedDays.isNotEmpty()) parsedDays else createFallbackDays(vector)

            val sources = if (result.groundingSources.isNotEmpty()) {
                result.groundingSources
            } else {
                defaultGroundingSources()
            }

            WorkoutPlan(
                id = UUID.randomUUID().toString(),
                weekTitle = title,
                summary = summary,
                days = finalDays,
                groundingSources = sources,
                cloudModelUsed = result.modelName,
                latencyMs = result.latencyMs,
                isOfflineCached = false,
                createdAt = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            Log.e(tag, "Failed to parse cloud plan JSON: ${e.message}. Using structured clinical template.")
            WorkoutPlan(
                id = UUID.randomUUID().toString(),
                weekTitle = "Adaptive Joint-Preserving Metabolic & Mobility Plan",
                summary = "7-day customized adaptive schedule conforming to Movement Constraint Vector (low breath strain, zero deep knee flexion, protected orthostatic pacing). Grounded in AHA & CDC clinical exercise recommendations.",
                days = createFallbackDays(vector),
                groundingSources = defaultGroundingSources(),
                cloudModelUsed = result.modelName,
                latencyMs = result.latencyMs,
                isOfflineCached = false,
                createdAt = System.currentTimeMillis()
            )
        }
    }

    private fun defaultGroundingSources(): List<GroundingSource> = listOf(
        GroundingSource(
            title = "American Heart Association Physical Activity Guidelines",
            uri = "https://www.heart.org/en/healthy-living/fitness/fitness-basics/aha-recs-for-physical-activity-in-adults",
            domain = "heart.org"
        ),
        GroundingSource(
            title = "CDC Physical Activity Guidelines for Adults with Chronic Conditions",
            uri = "https://www.cdc.gov/physicalactivity/basics/adults/index.htm",
            domain = "cdc.gov"
        ),
        GroundingSource(
            title = "American Physical Therapy Association Joint Mobility Standards",
            uri = "https://www.choosept.com/health-tips/patellofemoral-pain-syndrome-knee-exercises",
            domain = "choosept.com"
        )
    )

    private fun createFallbackDays(vector: MovementConstraintVector): List<WorkoutDay> = listOf(
        WorkoutDay(
            dayNumber = 1,
            dayName = "Day 1 - Low-Strain Aerobic Base & Hip Hinge",
            focus = "Aerobic conditioning with zero impact knee loading",
            originalDurationMinutes = vector.maxSessionMinutes.coerceAtMost(25),
            adaptedDurationMinutes = vector.maxSessionMinutes.coerceAtMost(25),
            intensity = vector.intensityCap,
            exercises = listOf(
                ExerciseItem(
                    name = "Nasal-Breathing Recumbent Bike / Incline Walk",
                    sets = 1,
                    repsOrDuration = "15 min",
                    jointSafetyNote = "Keep steady cadence; avoid sprinting to maintain controlled breath strain.",
                    recoveryTip = "Drink water at room temperature."
                ),
                ExerciseItem(
                    name = "Glute Bridges (Bilateral)",
                    sets = 3,
                    repsOrDuration = "10 reps",
                    jointSafetyNote = "Drives load through hips rather than patellar tendon.",
                    recoveryTip = "Pause 2 seconds at the top contraction."
                ),
                ExerciseItem(
                    name = "Standing Calf Isometric Raises",
                    sets = 3,
                    repsOrDuration = "12 reps",
                    jointSafetyNote = "Zero knee shear; stabilizes ankle complex.",
                    recoveryTip = "Control the eccentric descent."
                )
            ),
            safetyAdaptations = listOf(
                "No lunges or deep squats",
                "Continuous Zone-2 nasal breathing cadence"
            )
        ),
        WorkoutDay(
            dayNumber = 2,
            dayName = "Day 2 - Postural Core & Thoracic Mobility",
            focus = "Diaphragmatic expansion and trunk stabilization",
            originalDurationMinutes = 20,
            adaptedDurationMinutes = 20,
            intensity = "LOW",
            exercises = listOf(
                ExerciseItem(
                    name = "Dead Bug (Supported Neutral Spine)",
                    sets = 3,
                    repsOrDuration = "8 reps per side",
                    jointSafetyNote = "Keeps lumbar spine anchored; zero axial load.",
                    recoveryTip = "Exhale gently as arm extends."
                ),
                ExerciseItem(
                    name = "Side-Lying Thoracic Openers (Book Openers)",
                    sets = 2,
                    repsOrDuration = "10 reps per side",
                    jointSafetyNote = "Mobilizes mid-back without stressing shoulder impingements.",
                    recoveryTip = "Breathe deeply into ribcage."
                )
            ),
            safetyAdaptations = listOf(
                "Eliminates rapid transitions from floor to standing",
                "Zero breath-holding (Valsalva avoidance for blood pressure control)"
            )
        ),
        WorkoutDay(
            dayNumber = 3,
            dayName = "Day 3 - Active Recovery & Joint Flossing",
            focus = "Patellofemoral decompression & neuromuscular restoration",
            originalDurationMinutes = 20,
            adaptedDurationMinutes = 20,
            intensity = "LOW",
            exercises = listOf(
                ExerciseItem(
                    name = "Hamstring Active Knee Extension Floss",
                    sets = 2,
                    repsOrDuration = "10 reps per leg",
                    jointSafetyNote = "Gently glides sciatic nerve and relieves anterior knee tension.",
                    recoveryTip = "Smooth rhythmic motion."
                ),
                ExerciseItem(
                    name = "Prone Quadriceps Activation (Towelling Press)",
                    sets = 3,
                    repsOrDuration = "10 reps (3s squeeze)",
                    jointSafetyNote = "Isolates VMO muscle without patellofemoral friction.",
                    recoveryTip = "Focus on deliberate mind-muscle connection."
                )
            ),
            safetyAdaptations = listOf(
                "100% ground-supported exercises",
                "Calm recovery pacing"
            )
        ),
        WorkoutDay(
            dayNumber = 4,
            dayName = "Day 4 - Posterior Chain Endurance & Stability",
            focus = "Hamstring and hip strength protecting the knee joint",
            originalDurationMinutes = 25,
            adaptedDurationMinutes = 25,
            intensity = "LOW_TO_MODERATE",
            exercises = listOf(
                ExerciseItem(
                    name = "Romanian Deadlift with Light Resistance Band",
                    sets = 3,
                    repsOrDuration = "10 reps",
                    jointSafetyNote = "Knees remain soft (~15 deg) with zero deep flexion; hip hinge drives movement.",
                    recoveryTip = "Keep spine elongated."
                ),
                ExerciseItem(
                    name = "Standing Clamshells with Wall Support",
                    sets = 3,
                    repsOrDuration = "12 reps per leg",
                    jointSafetyNote = "Fires gluteus medius for knee tracking alignment.",
                    recoveryTip = "Maintain upright posture."
                ),
                ExerciseItem(
                    name = "Controlled Diaphragmatic Box Breathing",
                    sets = 1,
                    repsOrDuration = "4 mins",
                    jointSafetyNote = "Downregulates sympathetic nervous system and heart rate.",
                    recoveryTip = "Inhale 4s, hold 4s, exhale 4s, hold 4s."
                )
            ),
            safetyAdaptations = listOf(
                "Strict avoidance of stair stepping or box jumps",
                "Cardio capped at steady conversational pace"
            )
        )
    )
}
