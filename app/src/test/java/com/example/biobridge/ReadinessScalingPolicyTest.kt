package com.example.biobridge

import com.example.biobridge.data.ai.HybridBioBridgeRouter
import com.example.biobridge.data.ai.MorningReadinessGatekeeperService
import com.example.biobridge.data.model.DailyCheckIn
import com.example.biobridge.data.model.ExerciseItem
import com.example.biobridge.data.model.WorkoutDay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadinessScalingPolicyTest {

    @Test
    fun testLowReadinessScoreTriggersScalingDown() = runBlocking {
        val router = HybridBioBridgeRouter(null)
        val gatekeeper = MorningReadinessGatekeeperService(router)

        // 4 hours sleep, high soreness (8/10), low energy (3/10)
        val checkIn = gatekeeper.evaluateDailyReadiness(
            sleepHours = 4.0f,
            sorenessLevel = 8,
            energyLevel = 3,
            flareNote = "Full body stiffness and fatigue",
            threshold = 60L,
            isOffline = true
        )

        assertTrue(checkIn.readinessScore < 60)
        assertTrue(checkIn.isScaledDown)
        assertTrue(checkIn.scaleReason.isNotBlank())
    }

    @Test
    fun testWorkoutDayAdaptedCorrectlyOnLowReadiness() {
        val router = HybridBioBridgeRouter(null)
        val gatekeeper = MorningReadinessGatekeeperService(router)

        val standardDay = WorkoutDay(
            dayNumber = 1,
            dayName = "Day 1 - Aerobic & Strength",
            focus = "Compound strength and conditioning",
            originalDurationMinutes = 35,
            adaptedDurationMinutes = 35,
            intensity = "MODERATE",
            exercises = listOf(
                ExerciseItem(
                    name = "Romanian Deadlift",
                    sets = 3,
                    repsOrDuration = "10 reps",
                    jointSafetyNote = "Hips back",
                    recoveryTip = "Rest 60s"
                ),
                ExerciseItem(
                    name = "Goblet Squat to Bench",
                    sets = 3,
                    repsOrDuration = "8 reps",
                    jointSafetyNote = "Knee tracking",
                    recoveryTip = "Rest 60s"
                )
            ),
            safetyAdaptations = listOf("Standard warm-up")
        )

        val lowReadinessCheckIn = DailyCheckIn(
            id = "checkin_1",
            dateIso = "2026-11-23",
            sleepHours = 4.5f,
            sorenessLevel = 8,
            energyLevel = 3,
            readinessScore = 42,
            isScaledDown = true,
            scaleReason = "High fatigue detected."
        )

        val adaptedDay = gatekeeper.adaptWorkoutDay(standardDay, lowReadinessCheckIn)

        // Duration should be reduced from 35 min to ~22 min
        assertTrue(adaptedDay.adaptedDurationMinutes < 35)
        assertEquals("LOW", adaptedDay.intensity)

        // High load compound lifts should be swapped for isometric restorative holds
        val hasIsometricSwap = adaptedDay.exercises.any { it.name.contains("Isometric", ignoreCase = true) }
        assertTrue("Compound exercises must be swapped for gentle mobility/isometrics", hasIsometricSwap)

        // Adaptations list should include Gatekeeper scaling note
        val hasGatekeeperNote = adaptedDay.safetyAdaptations.any { it.contains("Gatekeeper") }
        assertTrue(hasGatekeeperNote)
    }

    @Test
    fun testHighReadinessPreservesOriginalWorkout() {
        val router = HybridBioBridgeRouter(null)
        val gatekeeper = MorningReadinessGatekeeperService(router)

        val standardDay = WorkoutDay(
            dayNumber = 1,
            dayName = "Day 1 - Aerobic Foundation",
            focus = "Aerobic base",
            originalDurationMinutes = 30,
            adaptedDurationMinutes = 30,
            intensity = "LOW_TO_MODERATE",
            exercises = emptyList()
        )

        val highReadinessCheckIn = DailyCheckIn(
            id = "checkin_2",
            dateIso = "2026-11-23",
            sleepHours = 8.0f,
            sorenessLevel = 2,
            energyLevel = 8,
            readinessScore = 88,
            isScaledDown = false,
            scaleReason = "Optimal readiness."
        )

        val resultDay = gatekeeper.adaptWorkoutDay(standardDay, highReadinessCheckIn)

        assertEquals(30, resultDay.adaptedDurationMinutes)
        assertFalse(highReadinessCheckIn.isScaledDown)
    }

    @Test
    fun testReadinessParseFailureLabelledAsFallbackNotOnDevice() = runBlocking {
        val router = HybridBioBridgeRouter(null)
        // Simulate parse failure logging when Nano returns non-JSON or malformed output
        router.logParseFailureFallback(
            taskType = "DAILY_READINESS_GATEKEEPER",
            prompt = "Evaluate morning athlete check-in locally",
            rawOutput = "Unparseable conversational text from Nano without JSON",
            error = "Unexpected JSON token"
        )

        val latestLog = router.telemetryLogs.value.firstOrNull()
        org.junit.Assert.assertNotNull(latestLog)
        org.junit.Assert.assertNotEquals("ON_DEVICE", latestLog?.actualInferenceSource)
        org.junit.Assert.assertEquals("ON_DEVICE_PARSE_FAILED→LOCAL_FALLBACK", latestLog?.actualInferenceSource)
        org.junit.Assert.assertEquals(0L, latestLog?.bytesSentToCloud)
    }

    @Test
    fun testReadinessStripFencesHandlesMarkdownFencesAndProse() {
        val router = HybridBioBridgeRouter(null)
        val gatekeeper = MorningReadinessGatekeeperService(router)

        val fenced = "```json\n{\"readinessScore\": 75, \"isScaledDown\": false}\n```"
        assertEquals("{\"readinessScore\": 75, \"isScaledDown\": false}", gatekeeper.stripFences(fenced))

        val prose = "Here is the response: {\"readinessScore\": 50, \"isScaledDown\": true} Hope this helps!"
        assertEquals("{\"readinessScore\": 50, \"isScaledDown\": true}", gatekeeper.stripFences(prose))
    }

    @Test
    fun testReadinessHighRecoveryEndToEndInFallback() = runBlocking {
        val router = HybridBioBridgeRouter(null)
        val gatekeeper = MorningReadinessGatekeeperService(router)

        // readiness(8h, soreness 1, energy 9, flare "") -> score >= 90, not scaled down
        val checkIn = gatekeeper.evaluateDailyReadiness(
            sleepHours = 8.0f,
            sorenessLevel = 1,
            energyLevel = 9,
            flareNote = "",
            threshold = 60L,
            isOffline = true
        )

        assertTrue("Optimal checkin must produce score >= 90 (was ${checkIn.readinessScore})", checkIn.readinessScore >= 90)
        assertFalse("Optimal checkin must not be scaled down", checkIn.isScaledDown)
    }

    @Test
    fun testReadinessLowRecoveryWithStiffnessEndToEndInFallback() = runBlocking {
        val router = HybridBioBridgeRouter(null)
        val gatekeeper = MorningReadinessGatekeeperService(router)

        // readiness(4h, soreness 8, energy 3, flare "stiffness") -> scaled down
        val checkIn = gatekeeper.evaluateDailyReadiness(
            sleepHours = 4.0f,
            sorenessLevel = 8,
            energyLevel = 3,
            flareNote = "stiffness",
            threshold = 60L,
            isOffline = true
        )

        assertTrue("Fatigued checkin must be scaled down", checkIn.isScaledDown)
        assertTrue("Fatigued checkin score must be below 60 threshold (was ${checkIn.readinessScore})", checkIn.readinessScore < 60)
    }
}
