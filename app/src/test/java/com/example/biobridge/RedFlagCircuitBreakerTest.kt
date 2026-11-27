package com.example.biobridge

import com.example.biobridge.data.ai.AiModels
import com.example.biobridge.data.ai.CloudExercisePlannerService
import com.example.biobridge.data.ai.HybridBioBridgeRouter
import com.example.biobridge.data.ai.OnDevicePrivacyFirewallService
import com.example.biobridge.data.model.MovementConstraintVector
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class RedFlagCircuitBreakerTest {

    @Test
    fun testAcuteChestPainAndShortnessOfBreathTriggersCircuitBreaker() = runBlocking {
        val router = HybridBioBridgeRouter(null)
        val firewall = OnDevicePrivacyFirewallService(router)

        val acuteSymptomNote = "Sudden acute chest pressure radiating to left arm, severe shortness of breath at rest, feeling faint/dizzy"

        val vector = firewall.scrubAndExtractConstraints(
            rawHealthText = acuteSymptomNote,
            isOffline = true
        )

        assertTrue("Clinical red-flag must be detected on acute cardiac/respiratory symptoms", vector.redFlagDetected)
        assertEquals("REST_ONLY", vector.intensityCap)
        assertEquals(0, vector.maxSessionMinutes)
        assertTrue(vector.redFlagReason?.isNotBlank() == true)
    }

    @Test
    fun testCloudPlannerBlocksWorkoutGenerationWhenRedFlagActive() = runBlocking {
        val router = HybridBioBridgeRouter(null)
        val planner = CloudExercisePlannerService(router)

        val redFlagVector = MovementConstraintVector(
            redFlagDetected = true,
            redFlagReason = "Acute chest pressure radiating to left arm",
            intensityCap = "REST_ONLY",
            avoidJointLoad = listOf("all_strenuous_load"),
            cardioMode = "rest_and_recovery_only",
            maxSessionMinutes = 0
        )

        try {
            planner.generateGroundedPlan(
                vector = redFlagVector,
                cloudModelName = AiModels.DEFAULT_CLOUD_MODEL,
                isOffline = false
            )
            fail("Expected IllegalStateException when generating cloud workout with active red-flag!")
        } catch (e: IllegalStateException) {
            assertTrue(e.message?.contains("Clinical Red Flag is active") == true)
        }
    }
}
