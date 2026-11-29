@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package com.example.biobridge.data.ai

import android.util.Log
import com.example.biobridge.data.model.DailyCheckIn
import com.example.biobridge.data.model.ExerciseItem
import com.example.biobridge.data.model.WorkoutDay
import com.google.firebase.ai.InferenceMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID

class MorningReadinessGatekeeperService(private val router: HybridBioBridgeRouter) {
    private val tag = "ReadinessGatekeeper"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = true }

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

    fun scrubFlareNote(note: String): String {
        if (note.isBlank()) return ""
        var scrubbed = note

        // 1. Strip dosages with units (e.g. 50mg, 100 mg, 10mcg)
        val dosageRegex = Regex("""\b\d+(\.\d+)?\s*(mg|mcg|g|milligrams?|milligram)\b""", RegexOption.IGNORE_CASE)
        scrubbed = dosageRegex.replace(scrubbed, "[DOSAGE_REDACTED]")

        // 2. Strip specific medication brand and generic names
        val medicationRegex = Regex(
            """\b(lisinopril|albuterol|metformin|amlodipine|atorvastatin|ibuprofen|tylenol|aspirin|prednisone|advil|aleve|naproxen|gabapentin|omeprazole|losartan|hydrochlorothiazide)\b""",
            RegexOption.IGNORE_CASE
        )
        scrubbed = medicationRegex.replace(scrubbed, "[MEDICATION_REDACTED]")

        // 3. Strip clinical diagnoses
        val diagnosisRegex = Regex(
            """\b(asthma|hypertension|arthritis|diabetes|copd|cardiovascular|bronchitis|heart disease|arrhythmia|neuropathy)\b""",
            RegexOption.IGNORE_CASE
        )
        scrubbed = diagnosisRegex.replace(scrubbed, "[DIAGNOSIS_REDACTED]")

        // 4. Strip clinician & personal names
        val nameRegex = Regex("""\b(dr\.?|doctor|nurse|patient)\s+[A-Z][a-zA-Z]+\b""", RegexOption.IGNORE_CASE)
        scrubbed = nameRegex.replace(scrubbed, "[NAME_REDACTED]")

        return scrubbed.trim()
    }

    /**
     * Brain 1B — Morning Readiness Gatekeeper (PREFER_ON_DEVICE · Hybrid Allocation)
     * Evaluates daily check-in (sleep, soreness, energy, scrubbed flare note).
     * The flare note is strictly scrubbed of medication, diagnosis, and personal identifiers before dispatch.
     * Computes readiness score (0-100) and dynamically adapts today's workout.
     */
    suspend fun evaluateDailyReadiness(
        sleepHours: Float,
        sorenessLevel: Int,
        energyLevel: Int,
        flareNote: String,
        threshold: Long = 60L,
        cloudModelName: String = AiModels.DEFAULT_CLOUD_MODEL,
        isOffline: Boolean = false
    ): DailyCheckIn {
        val scrubbedFlare = scrubFlareNote(flareNote)
        val prompt = """
        You are the Morning Readiness Gatekeeper.
        Evaluate morning athlete check-in:
        - Sleep: $sleepHours hours
        - Soreness: $sorenessLevel / 10
        - Energy: $energyLevel / 10
        - Flare note: "$scrubbedFlare"
        
        Readiness scale down threshold: $threshold
        
        Task:
        1. Calculate readiness score (0 to 100).
        2. If score < $threshold, set "isScaledDown": true, and provide adaptive recovery guidance.
        3. If score >= $threshold, maintain regular schedule.
        
        Return STRICT JSON format:
        {
          "readinessScore": 72,
          "isScaledDown": false,
          "scaleReason": "Good sleep and recovery balance. Ready for scheduled routine."
        }
        """.trimIndent()

        val fallbackData = "sleep=$sleepHours;soreness=$sorenessLevel;energy=$energyLevel;flare=$scrubbedFlare"

        val result = router.executeInference(
            prompt = prompt,
            mode = InferenceMode.PREFER_ON_DEVICE,
            taskType = "DAILY_READINESS_GATEKEEPER",
            cloudModelName = cloudModelName,
            enableGrounding = false,
            maxTokens = 256,
            isOffline = isOffline,
            fallbackInput = fallbackData
        )

        return try {
            val cleanJson = stripFences(result.text)
            val root = json.parseToJsonElement(cleanJson).jsonObject
            val score = root["readinessScore"]?.jsonPrimitive?.intOrNull ?: 70
            val isScaledDown = root["isScaledDown"]?.jsonPrimitive?.booleanOrNull ?: (score < threshold)
            val reason = root["scaleReason"]?.jsonPrimitive?.content
                ?: if (isScaledDown) "Recovery deficit detected; workout scaled down." else "Optimal readiness; workout maintained."

            DailyCheckIn(
                id = UUID.randomUUID().toString(),
                dateIso = java.time.LocalDate.now().toString(),
                sleepHours = sleepHours,
                sorenessLevel = sorenessLevel,
                energyLevel = energyLevel,
                flareNote = flareNote,
                readinessScore = score,
                isScaledDown = isScaledDown,
                scaleReason = reason,
                createdAt = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            Log.e(tag, "Readiness evaluation error: ${e.message}. Using honest fallback.")
            router.logParseFailureFallback(
                taskType = "DAILY_READINESS_GATEKEEPER",
                prompt = prompt,
                rawOutput = result.text,
                error = e.message ?: "JSON parse error"
            )
            val fallbackScore = (sleepHours * 8f + energyLevel * 4.5f - sorenessLevel * 4f).toInt().let { base ->
                if (flareNote.isNotBlank() && (flareNote.contains("stiffness", ignoreCase = true) || flareNote.contains("fatigue", ignoreCase = true) || flareNote.contains("flare", ignoreCase = true))) {
                    base - 18
                } else base
            }.coerceIn(15, 98)
            val isScaled = fallbackScore < threshold
            DailyCheckIn(
                id = UUID.randomUUID().toString(),
                dateIso = java.time.LocalDate.now().toString(),
                sleepHours = sleepHours,
                sorenessLevel = sorenessLevel,
                energyLevel = energyLevel,
                flareNote = flareNote,
                readinessScore = fallbackScore,
                isScaledDown = isScaled,
                scaleReason = if (isScaled) "Score below $threshold recovery line. Scaled down duration & joint load." else "Optimal recovery.",
                createdAt = System.currentTimeMillis()
            )
        }
    }

    /**
     * Dynamically scales today's cached workout day based on morning readiness.
     * Zero cloud calls; strictly runs in memory on the device.
     */
    fun adaptWorkoutDay(day: WorkoutDay, checkIn: DailyCheckIn): WorkoutDay {
        if (!checkIn.isScaledDown) {
            return day.copy(adaptedDurationMinutes = day.originalDurationMinutes)
        }

        // Scale duration down by ~35%
        val adaptedDuration = (day.originalDurationMinutes * 0.65f).toInt().coerceAtLeast(15)

        // Swap high-load moves to joint mobility / isometric recovery
        val adaptedExercises = day.exercises.map { exercise ->
            if (exercise.name.contains("Deadlift", ignoreCase = true) || exercise.name.contains("Squat", ignoreCase = true)) {
                ExerciseItem(
                    name = "Gentle Supported Glute Isometric Holds",
                    sets = 2,
                    repsOrDuration = "8 reps (3s pause)",
                    jointSafetyNote = "Low tension isometric recruitment replacing dynamic compound loading.",
                    recoveryTip = "Maintain calm diaphragmatic breathing.",
                    isAdaptedForRecovery = true
                )
            } else {
                exercise.copy(
                    sets = (exercise.sets - 1).coerceAtLeast(1),
                    isAdaptedForRecovery = true
                )
            }
        }

        val adaptations = day.safetyAdaptations + listOf(
            "Auto-scaled down by Gatekeeper (Score: ${checkIn.readinessScore}/100)",
            "Duration shortened to ${adaptedDuration}m",
            "Swapped compound loading for restorative joint mobility"
        )

        return day.copy(
            adaptedDurationMinutes = adaptedDuration,
            intensity = "LOW",
            exercises = adaptedExercises,
            safetyAdaptations = adaptations
        )
    }
}
