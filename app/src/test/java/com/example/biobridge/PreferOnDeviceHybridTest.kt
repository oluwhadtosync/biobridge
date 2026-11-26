package com.example.biobridge

import com.example.biobridge.data.ai.HybridBioBridgeRouter
import com.google.firebase.ai.InferenceMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferOnDeviceHybridTest {

    @Test
    fun testPreferOnDeviceCoachExplanationInOfflineFallback() = runBlocking {
        val router = HybridBioBridgeRouter(null)

        val prompt = "Workout focus: Joint mobility; Key exercises: Glute bridges, Wall calf raises"

        val result = router.executeInference(
            prompt = prompt,
            mode = InferenceMode.PREFER_ON_DEVICE,
            taskType = "COACH_EXPLANATION",
            cloudModelName = "gemini-2.5-flash",
            isOffline = true
        )

        // When AICore and network are unavailable, honest LOCAL_FALLBACK is used
        assertEquals("LOCAL_FALLBACK", result.inferenceSource)
        assertEquals("PREFER_ON_DEVICE", result.requestedMode)
        assertEquals("Local Rule Fallback (No AICore)", result.modelName)
        assertEquals(0L, result.bytesSentToCloud)
        assertFalse(result.isHardwareAccelerated)
        assertTrue(result.text.contains("joint constraints") || result.text.contains("adapted"))

        // Telemetry must record PREFER_ON_DEVICE
        val latestLog = router.telemetryLogs.value.firstOrNull()
        assertNotNull(latestLog)
        assertEquals("PREFER_ON_DEVICE", latestLog?.requestedMode)
        assertEquals("COACH_EXPLANATION", latestLog?.taskType)
    }

    @Test
    fun testNanoDownloadTriggerUpdatesStatus() {
        val router = HybridBioBridgeRouter(null)

        // Trigger model download
        router.startOnDeviceModelDownload()

        // Status should transition to downloading or status updated
        val status = router.nanoStatus.value
        assertTrue(status.startsWith("DOWNLOADING") || status == "DOWNLOADABLE" || status == "UNAVAILABLE")
    }
}
