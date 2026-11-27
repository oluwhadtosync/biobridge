package com.example.biobridge

import com.example.biobridge.data.ai.AiModels
import com.example.biobridge.data.ai.HybridBioBridgeRouter
import com.google.firebase.ai.InferenceMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
            cloudModelName = AiModels.DEFAULT_CLOUD_MODEL,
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
    fun testPreferOnDeviceWithOfflineNeverAttemptsCloud() = runBlocking {
        val router = HybridBioBridgeRouter(null)
        val prompt = "Prompt testing airplane mode offline zero-egress guarantee"

        val result = router.executeInference(
            prompt = prompt,
            mode = InferenceMode.PREFER_ON_DEVICE,
            taskType = "COACH_EXPLANATION",
            cloudModelName = AiModels.DEFAULT_CLOUD_MODEL,
            isOffline = true
        )

        assertEquals("LOCAL_FALLBACK", result.inferenceSource)
        assertEquals(0L, result.bytesSentToCloud)
        assertEquals("PREFER_ON_DEVICE", result.requestedMode)
        assertEquals("Local Rule Fallback (No AICore)", result.modelName)
        assertFalse(result.isHardwareAccelerated)
        assertTrue(result.text.isNotBlank())

        val latestLog = router.telemetryLogs.value.firstOrNull()
        assertNotNull(latestLog)
        assertEquals(0L, latestLog?.bytesSentToCloud)
        assertEquals("LOCAL_FALLBACK", latestLog?.actualInferenceSource)
        assertTrue(latestLog?.isOffline == true)
    }

    @Test
    fun testNanoDownloadTriggerUpdatesStatus() = runBlocking {
        val router = HybridBioBridgeRouter(null)

        // Trigger model download and join the underlying job
        val job = router.startOnDeviceModelDownload()
        job?.join()

        // In JVM test environment without initialized FirebaseApp, download job completes with UNAVAILABLE or DOWNLOADABLE
        val status = router.nanoStatus.value
        assertTrue("Expected status UNAVAILABLE or DOWNLOADABLE but was: $status",
            status == "UNAVAILABLE" || status == "DOWNLOADABLE")
        assertNull("Expected nanoDownloadProgress to be null after completion", router.nanoDownloadProgress.value)
    }
}
