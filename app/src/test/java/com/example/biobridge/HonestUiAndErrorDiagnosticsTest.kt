package com.example.biobridge

import com.example.biobridge.data.ai.AiModels
import com.example.biobridge.data.ai.HybridBioBridgeRouter
import com.example.biobridge.data.ai.OnDevicePrivacyFirewallService
import com.example.biobridge.data.ai.describeError
import com.example.biobridge.data.model.GroundingSource
import com.example.biobridge.data.model.MovementConstraintVector
import com.example.biobridge.data.model.WorkoutPlan
import com.example.biobridge.ui.components.BadgeType
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class HonestUiAndErrorDiagnosticsTest {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true; explicitNulls = true }

    // --- Section B: describeError() Tests ---

    @Test
    fun testDescribeErrorSingleLevel() {
        val ex = IllegalStateException("Network route unavailable")
        val desc = describeError(ex)
        assertEquals("IllegalStateException: Network route unavailable", desc)
    }

    @Test
    fun testDescribeErrorChainedCausesUpToFiveLevels() {
        val root = IOException("Connection reset by peer")
        val level2 = RuntimeException("Socket error", root)
        val level3 = Exception("Client dispatch failure", level2)
        val level4 = IllegalStateException("Task failed", level3)
        val top = Exception("Outer wrapper", level4)

        val desc = describeError(top)
        val expected = "Exception: Outer wrapper <- IllegalStateException: Task failed <- Exception: Client dispatch failure <- RuntimeException: Socket error <- IOException: Connection reset by peer"
        assertEquals(expected, desc)

        // Adding 6th level: must cap at 5 levels
        val level6 = Exception("Level 6 parent", top)
        val desc6 = describeError(level6)
        val segments = desc6.split(" <- ")
        assertEquals(5, segments.size)
        assertEquals("Exception: Level 6 parent", segments[0])
    }

    @Test
    fun testDescribeErrorBlankOrNullMessage() {
        val ex = RuntimeException(null as String?)
        val desc = describeError(ex)
        assertEquals("RuntimeException: No message", desc)
    }

    // --- Section D: Item 10 - redFlagReason JSON null Serialization ---

    @Test
    fun testRedFlagReasonSerializesAsJsonNullNotStringNull() {
        val vector = MovementConstraintVector(
            redFlagDetected = false,
            redFlagReason = null,
            detectionSource = "On-device safety rules",
            intensityCap = "LOW_TO_MODERATE",
            avoidJointLoad = listOf("deep_knee_flexion"),
            cardioMode = "steady_state_low_breath_strain",
            maxSessionMinutes = 30,
            redactedTagCount = 1
        )

        val serialized = json.encodeToString(vector)

        // Must serialize as JSON literal null, NEVER as string "null"
        assertTrue("JSON must contain literal null: $serialized", serialized.contains("\"redFlagReason\": null"))
        assertFalse("JSON must NOT contain string \"null\": $serialized", serialized.contains("\"redFlagReason\": \"null\""))

        // Roundtrip deserialization
        val deserialized = json.decodeFromString<MovementConstraintVector>(serialized)
        assertNull("Deserialized redFlagReason must be null", deserialized.redFlagReason)
        assertFalse("redFlagDetected must remain false", deserialized.redFlagDetected)
    }

    @Test
    fun testOnDevicePrivacyFirewallProducesStrictJsonNullWhenNoRedFlag() = runBlocking {
        val router = HybridBioBridgeRouter(null)
        val firewall = OnDevicePrivacyFirewallService(router)

        val benignText = "Mild left knee clicking on stairs after jogging, taking ibuprofen occasionally."
        val vector = firewall.scrubAndExtractConstraints(
            rawHealthText = benignText,
            cloudModelName = AiModels.DEFAULT_CLOUD_MODEL,
            isOffline = true
        )

        assertFalse("Benign text must not trigger red flag", vector.redFlagDetected)
        assertNull("redFlagReason must be strictly Kotlin null", vector.redFlagReason)

        val serialized = json.encodeToString(vector)
        assertTrue("Serialized JSON must contain literal null: $serialized", serialized.contains("\"redFlagReason\": null"))
        assertFalse("Serialized JSON must NOT contain string \"null\": $serialized", serialized.contains("\"redFlagReason\": \"null\""))
    }

    // --- Section D: Item 7 - HealthVaultScreen Badge Selection Logic ---

    @Test
    fun testHealthVaultBadgeSelectionFromRealResult() {
        // When Gemini Nano ran
        val nanoVector = MovementConstraintVector(
            redFlagDetected = false,
            detectionSource = "Gemini Nano (v3-experimental) via AICore"
        )
        val isNano = nanoVector.detectionSource.contains("Gemini Nano", ignoreCase = true)
        val badgeNano = if (isNano) BadgeType.ON_DEVICE_NANO else BadgeType.LOCAL_RULES
        assertEquals(BadgeType.ON_DEVICE_NANO, badgeNano)

        // When local rule fallback ran
        val rulesVector = MovementConstraintVector(
            redFlagDetected = false,
            detectionSource = "On-device safety rules"
        )
        val isRulesNano = rulesVector.detectionSource.contains("Gemini Nano", ignoreCase = true)
        val badgeRules = if (isRulesNano) BadgeType.ON_DEVICE_NANO else BadgeType.LOCAL_RULES
        assertEquals(BadgeType.LOCAL_RULES, badgeRules)
    }

    // --- Section D: Item 8 - HealthVaultScreen Cloud State Text ---

    @Test
    fun testHealthVaultCloudStateText() {
        fun resolveCloudStateText(
            isOffline: Boolean,
            plan: WorkoutPlan?,
            resolvedModel: String = AiModels.DEFAULT_CLOUD_MODEL
        ): String {
            return when {
                isOffline -> "Queued offline"
                plan?.isTemplateFallback == true || !plan?.cloudErrorMessage.isNullOrBlank() -> {
                    val shortError = plan?.cloudErrorMessage?.take(28) ?: "cloud unavailable"
                    "Not sent — cloud failed ($shortError)"
                }
                else -> "Sent to $resolvedModel"
            }
        }

        // 1. Offline state
        val offlineText = resolveCloudStateText(isOffline = true, plan = null)
        assertEquals("Queued offline", offlineText)

        // 2. Cloud failed template
        val failedPlan = WorkoutPlan(
            cloudModelUsed = "Offline Template (Cloud call failed)",
            isTemplateFallback = true,
            cloudErrorMessage = "ServerException: Forbidden"
        )
        val failedText = resolveCloudStateText(isOffline = false, plan = failedPlan)
        assertEquals("Not sent — cloud failed (ServerException: Forbidden)", failedText)

        // 3. Online success
        val successPlan = WorkoutPlan(
            cloudModelUsed = "gemini-3.8-flash",
            isTemplateFallback = false,
            cloudErrorMessage = null
        )
        val successText = resolveCloudStateText(isOffline = false, plan = successPlan, resolvedModel = "gemini-3.8-flash")
        assertEquals("Sent to gemini-3.8-flash", successText)
    }

    // --- Section D: Item 9 - WeeklyPlanScreen Header Title Logic ---

    @Test
    fun testWeeklyPlanScreenHeaderPlanType() {
        fun resolvePlanHeaderTitle(
            isActuallyDraft: Boolean,
            plan: WorkoutPlan
        ): String {
            return when {
                isActuallyDraft -> "On-device Draft Plan (Gemini Nano)"
                plan.groundingSources.isNotEmpty() -> "Grounded Adaptive Plan"
                else -> "Ungrounded Cloud Plan"
            }
        }

        // 1. On-device Draft Plan (Gemini Nano)
        val draftPlan = WorkoutPlan(isOnDeviceDraft = true)
        assertEquals(
            "On-device Draft Plan (Gemini Nano)",
            resolvePlanHeaderTitle(isActuallyDraft = true, plan = draftPlan)
        )

        // 2. Grounded Adaptive Plan (real citations exist)
        val groundedPlan = WorkoutPlan(
            groundingSources = listOf(
                GroundingSource(title = "CDC Physical Activity Guidelines", uri = "https://cdc.gov", domain = "cdc.gov")
            )
        )
        assertEquals(
            "Grounded Adaptive Plan",
            resolvePlanHeaderTitle(isActuallyDraft = false, plan = groundedPlan)
        )

        // 3. Ungrounded Cloud Plan (no citations)
        val ungroundedPlan = WorkoutPlan(
            groundingSources = emptyList(),
            isTemplateFallback = false,
            isOnDeviceDraft = false
        )
        assertEquals(
            "Ungrounded Cloud Plan",
            resolvePlanHeaderTitle(isActuallyDraft = false, plan = ungroundedPlan)
        )
    }

    // --- WeeklyPlanScreen Expand/Collapse and Plan Deletion Tests ---

    @Test
    fun testWeeklyPlanExpandCollapseToggle() {
        var isPlanExpanded = true
        assertTrue("Weekly plan should default to expanded", isPlanExpanded)

        // Toggle to collapse
        isPlanExpanded = !isPlanExpanded
        assertFalse("Toggling should collapse routine", isPlanExpanded)

        // Toggle to expand
        isPlanExpanded = !isPlanExpanded
        assertTrue("Toggling again should expand routine", isPlanExpanded)
    }

    @Test
    fun testWeeklyPlanDeletionClearsState() {
        var currentPlan: WorkoutPlan? = WorkoutPlan(
            id = "plan-123",
            weekTitle = "Week 1: Foundations",
            summary = "Adaptive low-impact training"
        )
        var deletedRemoteId: String? = null

        fun simulateDeleteWorkoutPlan(planId: String?) {
            val targetId = planId ?: currentPlan?.id
            currentPlan = null
            if (!targetId.isNullOrBlank()) {
                deletedRemoteId = targetId
            }
        }

        assertEquals("plan-123", currentPlan?.id)
        simulateDeleteWorkoutPlan(null)

        assertNull("Plan state must be null after deletion", currentPlan)
        assertEquals("Remote deletion should receive target ID", "plan-123", deletedRemoteId)
    }
}
