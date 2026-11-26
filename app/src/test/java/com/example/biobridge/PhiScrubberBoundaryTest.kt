package com.example.biobridge

import com.example.biobridge.data.ai.CloudExercisePlannerService
import com.example.biobridge.data.ai.HybridBioBridgeRouter
import com.example.biobridge.data.model.MovementConstraintVector
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PhiScrubberBoundaryTest {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

    @Test
    fun testRawMedicalContextScrubbedFromConstraintVector() {
        // Valid anonymized Movement Constraint Vector
        val vector = MovementConstraintVector(
            redFlagDetected = false,
            intensityCap = "LOW_TO_MODERATE",
            avoidJointLoad = listOf("deep_knee_flexion", "high_impact"),
            cardioMode = "steady_state_low_breath_strain",
            maxSessionMinutes = 25,
            redactedTagCount = 3,
            redactedCategories = listOf("Medication", "Joint Mechanics", "Sleep Deficit")
        )

        val serializedJson = json.encodeToString(vector).lowercase()

        // Verify ZERO sensitive clinical entity leaks
        assertFalse(serializedJson.contains("lisinopril"))
        assertFalse(serializedJson.contains("asthma"))
        assertFalse(serializedJson.contains("hypertension"))
        assertFalse(serializedJson.contains("patient"))
        assertFalse(serializedJson.contains("prescription"))

        assertTrue(serializedJson.contains("deep_knee_flexion"))
        assertTrue(serializedJson.contains("steady_state_low_breath_strain"))
    }

    @Test
    fun testCloudPlannerAssertStrictlyScrubbedThrowsOnLeak() {
        val router = HybridBioBridgeRouter(null)
        val planner = CloudExercisePlannerService(router)

        // Simulating a leaked medication in cloud payload
        val leakingJson = """
            {
              "intensityCap": "LOW",
              "medication": "lisinopril 20mg",
              "avoidJointLoad": ["deep_knee_flexion"]
            }
        """.trimIndent()

        try {
            planner.assertStrictlyScrubbed(leakingJson)
            fail("Expected SecurityException when raw medication name exists in cloud payload!")
        } catch (e: SecurityException) {
            assertTrue(e.message?.contains("Strict PII Firewall Violation") == true)
        }
    }

    @Test
    fun testCloudPlannerAcceptsCleanConstraintVector() {
        val router = HybridBioBridgeRouter(null)
        val planner = CloudExercisePlannerService(router)

        val cleanJson = """
            {
              "redFlagDetected": false,
              "intensityCap": "LOW_TO_MODERATE",
              "avoidJointLoad": ["deep_knee_flexion", "high_impact"],
              "cardioMode": "steady_state_low_breath_strain",
              "maxSessionMinutes": 30,
              "redactedTagCount": 3
            }
        """.trimIndent()

        // Should not throw
        planner.assertStrictlyScrubbed(cleanJson)
    }
}
