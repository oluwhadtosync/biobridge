package com.example.biobridge

import com.example.biobridge.data.ai.AiModels
import com.example.biobridge.data.ai.CloudExercisePlannerService
import com.example.biobridge.data.ai.HybridBioBridgeRouter
import com.example.biobridge.data.model.MovementConstraintVector
import com.google.firebase.ai.InferenceMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudInferenceHonestyTest {

    @Test
    fun testCloudExceptionYieldsTemplateSourceAndEmptyGroundingSources() = runBlocking {
        val router = HybridBioBridgeRouter(null)
        val initialCloudCount = router.cloudInferenceCount.value

        // In a JVM unit test without FirebaseApp initialized, Firebase.ai will throw an Exception.
        // HybridBioBridgeRouter must catch this and return honest CLOUD_FAILED_TEMPLATE.
        val testPrompt = "Test prompt for grounded exercise planner"
        val expectedAttemptedBytes = testPrompt.toByteArray(Charsets.UTF_8).size.toLong()

        val result = router.executeInference(
            prompt = testPrompt,
            mode = InferenceMode.ONLY_IN_CLOUD,
            taskType = "CLOUD_EXERCISE_PLANNER",
            cloudModelName = AiModels.DEFAULT_CLOUD_MODEL,
            enableGrounding = true,
            isOffline = false
        )

        // 1. Source must NEVER be falsified as IN_CLOUD
        assertNotEquals("IN_CLOUD", result.inferenceSource)
        assertEquals("CLOUD_FAILED_TEMPLATE", result.inferenceSource)
        assertEquals("Offline Template (Cloud call failed)", result.modelName)
        assertFalse("Fallback must not claim hardware acceleration", result.isHardwareAccelerated)

        // 2. Grounding sources must be EMPTY (no fabricated AHA/CDC/APTA citations)
        assertTrue("Grounding sources must be empty when cloud call fails", result.groundingSources.isEmpty())

        // 3. Egress bytes attempted must be recorded, but cloud inference count must NOT be incremented
        assertEquals(expectedAttemptedBytes, result.bytesSentToCloud)
        assertEquals("Cloud inference count must NOT increment on failure", initialCloudCount, router.cloudInferenceCount.value)

        // 4. Telemetry log must record the failure honestly
        val latestLog = router.telemetryLogs.value.firstOrNull()
        assertTrue("Telemetry log must be recorded", latestLog != null)
        assertEquals("CLOUD_FAILED_TEMPLATE", latestLog?.actualInferenceSource)
        assertTrue("Telemetry snippet must log cloud error", latestLog?.outputSnippet?.contains("Cloud Error") == true)
    }

    @Test
    fun testCloudPlannerProducesTemplateFallbackPlanWithEmptySourcesOnException() = runBlocking {
        val router = HybridBioBridgeRouter(null)
        val planner = CloudExercisePlannerService(router)

        val vector = MovementConstraintVector(
            redFlagDetected = false,
            intensityCap = "LOW_TO_MODERATE",
            avoidJointLoad = listOf("deep_knee_flexion"),
            cardioMode = "steady_state_low_breath_strain",
            maxSessionMinutes = 25,
            redactedTagCount = 2
        )

        val plan = planner.generateGroundedPlan(
            vector = vector,
            cloudModelName = AiModels.DEFAULT_CLOUD_MODEL,
            enableGrounding = true,
            isOffline = false
        )

        // Must be marked as template fallback
        assertTrue("Plan must be flagged as template fallback", plan.isTemplateFallback)

        // Must NOT attach fabricated grounding citations
        assertTrue("Grounding sources must be empty on cloud failure", plan.groundingSources.isEmpty())

        // Model name must honestly indicate cloud call failed
        assertEquals("Offline Template (Cloud call failed)", plan.cloudModelUsed)

        // Must produce consistent 4-day schedule
        assertEquals(4, plan.days.size)
        assertTrue(plan.summary.contains("4-day"))
    }
}
