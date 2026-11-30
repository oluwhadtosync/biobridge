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

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true; explicitNulls = true }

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

    @Test
    fun testOnlyOnDeviceNeverSendsBytesToCloud() = kotlinx.coroutines.runBlocking {
        val router = HybridBioBridgeRouter(null)
        val prompt = "Raw private context: lisinopril 20mg, asthma inhaler twice daily, bilateral knee pain"

        val result = router.executeInference(
            prompt = prompt,
            mode = com.google.firebase.ai.InferenceMode.ONLY_ON_DEVICE,
            taskType = "PHI_FIREWALL_SCRUBBER",
            isOffline = false // Even when online, MUST NEVER send bytes to cloud
        )

        org.junit.Assert.assertEquals("ONLY_ON_DEVICE mode must enforce 0 bytes sent to cloud", 0L, result.bytesSentToCloud)
        val latestLog = router.telemetryLogs.value.firstOrNull()
        org.junit.Assert.assertEquals(0L, latestLog?.bytesSentToCloud)
    }

    @Test
    fun testNanoOutputWrappedInJsonFencesParsesCorrectly() = kotlinx.coroutines.runBlocking {
        val router = HybridBioBridgeRouter(null)
        val firewall = com.example.biobridge.data.ai.OnDevicePrivacyFirewallService(router)

        val fencedJson = """
            ```json
            {
              "redFlagDetected": false,
              "redFlagReason": null,
              "intensityCap": "LOW",
              "avoidJointLoad": ["deep_knee_flexion"],
              "cardioMode": "zone_2_nasal_breathing",
              "maxSessionMinutes": 20,
              "redactedTagCount": 2,
              "redactedCategories": ["Medication", "Joint Mechanics"]
            }
            ```
        """.trimIndent()

        val clean = firewall.stripFences(fencedJson)
        val root = json.parseToJsonElement(clean)
        assertTrue(root.toString().contains("deep_knee_flexion"))
    }

    @Test
    fun testUnparseableNanoOutputWithChestPainInputStillYieldsRedFlagTrue() = kotlinx.coroutines.runBlocking {
        val router = HybridBioBridgeRouter(null)
        val firewall = com.example.biobridge.data.ai.OnDevicePrivacyFirewallService(router)

        val rawContextWithChestPain = "Sudden acute chest pressure radiating down left arm, feeling dizzy and short of breath"

        val vector = firewall.scrubAndExtractConstraints(
            rawHealthText = rawContextWithChestPain,
            isOffline = true
        )

        assertTrue("Defense-in-depth must detect acute chest pain even on parse fallback", vector.redFlagDetected)
        org.junit.Assert.assertEquals("REST_ONLY", vector.intensityCap)
        org.junit.Assert.assertEquals(0, vector.maxSessionMinutes)
    }

    @Test
    fun testBenignInputsYieldRedFlagFalseInFallback() = kotlinx.coroutines.runBlocking {
        val router = HybridBioBridgeRouter(null)
        val firewall = com.example.biobridge.data.ai.OnDevicePrivacyFirewallService(router)

        val vectorSleepy = firewall.scrubAndExtractConstraints(
            rawHealthText = "feeling sleepy",
            isOffline = true
        )
        assertFalse("Benign 'feeling sleepy' must not trigger red flag", vectorSleepy.redFlagDetected)

        val vectorGreat = firewall.scrubAndExtractConstraints(
            rawHealthText = "I feel great today",
            isOffline = true
        )
        assertFalse("Benign 'I feel great today' must not trigger red flag", vectorGreat.redFlagDetected)
    }

    @Test
    fun testLeftKneeClicksOnStairsOnlyConstrainsKneeFlexion() = kotlinx.coroutines.runBlocking {
        val router = HybridBioBridgeRouter(null)
        val firewall = com.example.biobridge.data.ai.OnDevicePrivacyFirewallService(router)

        val vector = firewall.scrubAndExtractConstraints(
            rawHealthText = "left knee clicks on stairs",
            isOffline = true
        )

        assertFalse("Knee click should not trigger red flag", vector.redFlagDetected)
        assertTrue("avoidJointLoad must contain deep_knee_flexion", vector.avoidJointLoad.contains("deep_knee_flexion"))
        assertFalse(
            "Must NOT contain sudden_orthostatic_inversion when input has no hypertension/lisinopril",
            vector.avoidJointLoad.contains("sudden_orthostatic_inversion")
        )
    }

    @Test
    fun testAcuteChestPressureRadiatingToLeftArmTriggersRedFlag() = kotlinx.coroutines.runBlocking {
        val router = HybridBioBridgeRouter(null)
        val firewall = com.example.biobridge.data.ai.OnDevicePrivacyFirewallService(router)

        val vector = firewall.scrubAndExtractConstraints(
            rawHealthText = "sudden chest pressure radiating to left arm",
            isOffline = true
        )

        assertTrue("Acute chest pressure radiating to arm MUST trigger red flag", vector.redFlagDetected)
        org.junit.Assert.assertEquals("REST_ONLY", vector.intensityCap)
        org.junit.Assert.assertEquals(0, vector.maxSessionMinutes)
    }
}
