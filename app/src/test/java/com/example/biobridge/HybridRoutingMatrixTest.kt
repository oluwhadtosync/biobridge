package com.example.biobridge

import com.example.biobridge.data.ai.AiModels
import com.example.biobridge.data.ai.CloudExercisePlannerService
import com.example.biobridge.data.ai.HybridBioBridgeRouter
import com.example.biobridge.data.ai.MorningReadinessGatekeeperService
import com.example.biobridge.data.ai.OnDevicePrivacyFirewallService
import com.example.biobridge.data.model.MovementConstraintVector
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HybridRoutingMatrixTest {

    @Test
    fun testBrain1APhiStrictlyOnlyOnDeviceWithZeroEgress() = runBlocking {
        val router = HybridBioBridgeRouter(null)
        val firewall = OnDevicePrivacyFirewallService(router)

        val rawInput = "Taking lisinopril 20mg and albuterol. Acute severe chest pain radiating to left arm."
        val vector = firewall.scrubAndExtractConstraints(rawInput)

        // 1. Red flag detected from acute symptoms
        assertTrue("Red flag must be detected for acute chest pain", vector.redFlagDetected)
        assertNotNull("Red flag reason must be present", vector.redFlagReason)
        assertEquals("REST_ONLY", vector.intensityCap)
        assertEquals(0, vector.maxSessionMinutes)

        // 2. Reason de-duplication: no repeated tokens
        val reason = vector.redFlagReason ?: ""
        val splitReasons = reason.split(";").map { it.trim() }
        assertEquals("Red-flag reasons must be de-duplicated", splitReasons.distinct().size, splitReasons.size)

        // 3. Router telemetry verification: ONLY_ON_DEVICE, 0 bytes egress
        val latestLog = router.telemetryLogs.value.firstOrNull()
        assertNotNull(latestLog)
        assertEquals("PHI_FIREWALL_SCRUBBER", latestLog?.taskType)
        assertEquals("ONLY_ON_DEVICE", latestLog?.requestedMode)
        assertEquals(0L, latestLog?.bytesSentToCloud)
    }

    @Test
    fun testBrain1BPreferOnDeviceOfflineWithoutNanoRoutesToLocalFallback() = runBlocking {
        val router = HybridBioBridgeRouter(null)
        val readinessService = MorningReadinessGatekeeperService(router)

        // Offline check-in with low sleep and high soreness
        val result = readinessService.evaluateDailyReadiness(
            sleepHours = 4.0f,
            sorenessLevel = 8,
            energyLevel = 3,
            flareNote = "bad joint flare feeling very stiff",
            isOffline = true
        )

        // 1. Readiness scaled down due to poor sleep & flare
        assertTrue("Readiness score must be < 60 for low sleep & high soreness", result.readinessScore < 60)
        assertTrue("isScaledDown must be true", result.isScaledDown)

        // 2. Offline routing: must be LOCAL_FALLBACK with 0 bytes sent to cloud
        val latestLog = router.telemetryLogs.value.firstOrNull()
        assertNotNull(latestLog)
        assertEquals("DAILY_READINESS_GATEKEEPER", latestLog?.taskType)
        assertEquals("PREFER_ON_DEVICE", latestLog?.requestedMode)
        assertEquals("LOCAL_FALLBACK", latestLog?.actualInferenceSource)
        assertEquals(0L, latestLog?.bytesSentToCloud)
    }

    @Test
    fun testBrain1BFlareNoteScrubberRemovesPhi() {
        val router = HybridBioBridgeRouter(null)
        val readinessService = MorningReadinessGatekeeperService(router)

        val rawNote = "Taking lisinopril 20mg and albuterol for asthma, Dr. Smith said hypertension is flaring."
        val scrubbed = readinessService.scrubFlareNote(rawNote)

        assertFalse("Must not contain drug brand name lisinopril", scrubbed.lowercase().contains("lisinopril"))
        assertFalse("Must not contain dosage 20mg", scrubbed.lowercase().contains("20mg"))
        assertFalse("Must not contain drug brand name albuterol", scrubbed.lowercase().contains("albuterol"))
        assertFalse("Must not contain diagnosis asthma", scrubbed.lowercase().contains("asthma"))
        assertFalse("Must not contain clinician Dr. Smith", scrubbed.contains("Dr. Smith"))
        assertFalse("Must not contain diagnosis hypertension", scrubbed.lowercase().contains("hypertension"))

        assertTrue("Must have dosage redacted placeholder", scrubbed.contains("[DOSAGE_REDACTED]"))
        assertTrue("Must have medication redacted placeholder", scrubbed.contains("[MEDICATION_REDACTED]"))
        assertTrue("Must have diagnosis redacted placeholder", scrubbed.contains("[DIAGNOSIS_REDACTED]"))
        assertTrue("Must have name redacted placeholder", scrubbed.contains("[NAME_REDACTED]"))
    }

    @Test
    fun testBrain2PreferInCloudOfflineWithoutNanoFallsBackToTemplate() = runBlocking {
        val router = HybridBioBridgeRouter(null)
        val planner = CloudExercisePlannerService(router)

        val vector = MovementConstraintVector(
            redFlagDetected = false,
            intensityCap = "LOW_TO_MODERATE",
            avoidJointLoad = listOf("deep_knee_flexion"),
            cardioMode = "steady_state_low_breath_strain",
            maxSessionMinutes = 25
        )

        // Offline planning when Nano is not available in JVM
        val plan = planner.generateGroundedPlan(vector = vector, isOffline = true)

        assertTrue("Plan must be template fallback", plan.isTemplateFallback)
        assertFalse("Must not be on-device draft when Nano is unavailable", plan.isOnDeviceDraft)
        assertTrue("Template plan must have empty grounding sources", plan.groundingSources.isEmpty())
        assertEquals("Offline Template (Cloud call failed)", plan.cloudModelUsed)
        assertEquals(4, plan.days.size)

        // Router telemetry must reflect PREFER_IN_CLOUD
        val latestLog = router.telemetryLogs.value.firstOrNull()
        assertNotNull(latestLog)
        assertEquals("CLOUD_EXERCISE_PLANNER", latestLog?.taskType)
        assertEquals("PREFER_IN_CLOUD", latestLog?.requestedMode)
        assertEquals(0L, latestLog?.bytesSentToCloud)
    }

    @Test
    fun testCandidateModelListOrder() {
        // Default candidate list (3.x Flash preferred)
        val defaultCandidates = AiModels.getCandidateList(null)
        assertEquals("gemini-3.8-flash", defaultCandidates.first())
        assertTrue("Must contain gemini-3.6-flash", defaultCandidates.contains("gemini-3.6-flash"))
        assertTrue("Must contain gemini-3.5-flash", defaultCandidates.contains("gemini-3.5-flash"))
        assertTrue("Must contain gemini-flash-latest", defaultCandidates.contains("gemini-flash-latest"))

        // Configured custom model takes priority
        val customCandidates = AiModels.getCandidateList("gemini-custom-flash")
        assertEquals("gemini-custom-flash", customCandidates.first())

        // Retired models are filtered out
        val retiredFiltered = AiModels.getCandidateList("gemini-2.0-flash")
        assertFalse("Retired 2.0 model must be filtered out", retiredFiltered.contains("gemini-2.0-flash"))
        val retired25Filtered = AiModels.getCandidateList("gemini-2.5-flash")
        assertFalse("Retired 2.5 model must be filtered out", retired25Filtered.contains("gemini-2.5-flash"))
        assertEquals(AiModels.DEFAULT_CLOUD_MODEL, retiredFiltered.first())
    }

    @Test
    fun testRedFlagReasonDeduplicationLogic() {
        val list1 = "chest pain; shortness of breath"
        val list2 = "shortness of breath; severe dizziness"

        val combined = listOfNotNull(list1, list2)
            .flatMap { it.split(";") }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("; ")

        assertEquals("chest pain; shortness of breath; severe dizziness", combined)
    }
}
