package com.example.biobridge.data.ai

import android.util.Log
import com.example.biobridge.data.local.LocalHealthVaultRepository
import com.example.biobridge.data.model.MovementConstraintVector
import com.example.biobridge.data.network.ConnectivityObserver
import com.example.biobridge.data.remote.FirestorePlanRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

class PendingPlanQueueCoordinator(
    private val localVault: LocalHealthVaultRepository,
    private val cloudPlanner: CloudExercisePlannerService,
    private val firestorePlanRepo: FirestorePlanRepository,
    private val connectivityObserver: ConnectivityObserver,
    private val scope: CoroutineScope
) {
    private val tag = "QueueCoordinator"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun startObserving() {
        scope.launch(Dispatchers.IO) {
            connectivityObserver.isOnlineEffective.collect { isOnline ->
                if (isOnline) {
                    processPendingQueue()
                }
            }
        }
    }

    suspend fun processPendingQueue() {
        val pendingItems = localVault.pendingQueue.value
        if (pendingItems.isEmpty()) return

        Log.d(tag, "Processing ${pendingItems.size} pending plan requests...")
        for (item in pendingItems) {
            try {
                val vector = json.decodeFromString<MovementConstraintVector>(item.constraintVectorJson)
                if (vector.redFlagDetected) {
                    localVault.markQueueItemCompleted(item.id)
                    continue
                }

                val plan = cloudPlanner.generateGroundedPlan(
                    vector = vector,
                    isOffline = false
                )
                firestorePlanRepo.saveWorkoutPlan(plan)
                if (!plan.isOnDeviceDraft && !plan.isTemplateFallback) {
                    localVault.markQueueItemCompleted(item.id)
                    Log.d(tag, "Successfully synced pending plan ${item.id} -> ${plan.id}")
                }
            } catch (e: Exception) {
                Log.e(tag, "Error processing queued item ${item.id}: ${e.message}")
            }
        }
    }
}
