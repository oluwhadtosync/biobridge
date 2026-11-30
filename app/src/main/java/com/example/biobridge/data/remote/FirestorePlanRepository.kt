package com.example.biobridge.data.remote

import android.util.Log
import com.example.biobridge.data.model.MovementConstraintVector
import com.example.biobridge.data.model.TelemetryLog
import com.example.biobridge.data.model.WorkoutPlan
import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.tasks.await

class FirestorePlanRepository(private val authRepository: AuthRepository) {
    private val tag = "FirestorePlanRepo"
    private val firestore: FirebaseFirestore = Firebase.firestore

    init {
        try {
            val settings = firestoreSettings {
                setLocalCacheSettings(persistentCacheSettings {})
            }
            firestore.firestoreSettings = settings
            Log.d(tag, "Firestore offline persistence configured successfully.")
        } catch (e: Exception) {
            Log.w(tag, "Firestore persistence note: ${e.message}")
        }
    }

    private val userDocRef
        get() = firestore.collection("users").document(authRepository.currentUid)

    suspend fun recordLocalScan(redactedCount: Int, rawCharsEstimate: Long) {
        try {
            val uid = authRepository.currentUid
            firestore.collection("users").document(uid).set(
                mapOf(
                    "platform" to "ANDROID",
                    "totalLocalScans" to com.google.firebase.firestore.FieldValue.increment(1),
                    "bytesRedactedEstimate" to com.google.firebase.firestore.FieldValue.increment(rawCharsEstimate),
                    "updatedAt" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            ).await()
        } catch (e: Exception) {
            Log.w(tag, "Failed to record local scan: ${e.message}")
        }
    }

    suspend fun recordCloudPlanGenerated() {
        try {
            val uid = authRepository.currentUid
            firestore.collection("users").document(uid).set(
                mapOf(
                    "platform" to "ANDROID",
                    "totalCloudPlans" to com.google.firebase.firestore.FieldValue.increment(1),
                    "updatedAt" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            ).await()
        } catch (e: Exception) {
            Log.w(tag, "Failed to record cloud plan count: ${e.message}")
        }
    }

    suspend fun saveConstraintVector(vectorId: String, vector: MovementConstraintVector) {
        try {
            val data = hashMapOf<String, Any>(
                "vectorId" to vectorId,
                "redFlagDetected" to vector.redFlagDetected,
                "intensityCap" to vector.intensityCap,
                "avoidJointLoad" to vector.avoidJointLoad,
                "cardioMode" to vector.cardioMode,
                "maxSessionMinutes" to vector.maxSessionMinutes,
                "redactedFieldCount" to vector.redactedTagCount,
                "localLatencyMs" to vector.localLatencyMs,
                "createdAt" to System.currentTimeMillis()
            )
            userDocRef.collection("constraintVectors").document(vectorId).set(data).await()
            Log.d(tag, "Scrubbed constraint vector saved: $vectorId")
        } catch (e: Exception) {
            Log.w(tag, "Failed to save constraint vector: ${e.message}")
        }
    }

    suspend fun saveWorkoutPlan(plan: WorkoutPlan) {
        try {
            userDocRef.collection("workoutPlans").document(plan.id).set(plan).await()
            if (!plan.isTemplateFallback) {
                recordCloudPlanGenerated()
            }
            Log.d(tag, "Workout plan saved to Firestore (isTemplateFallback=${plan.isTemplateFallback}): ${plan.id}")
        } catch (e: Exception) {
            Log.w(tag, "Failed to save workout plan: ${e.message}")
        }
    }

    suspend fun deleteWorkoutPlan(planId: String) {
        try {
            userDocRef.collection("workoutPlans").document(planId).delete().await()
            Log.d(tag, "Workout plan deleted from Firestore: $planId")
        } catch (e: Exception) {
            Log.w(tag, "Failed to delete workout plan from Firestore: ${e.message}")
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeLatestWorkoutPlan(): Flow<WorkoutPlan?> =
        authRepository.currentUser.flatMapLatest { user ->
            val uid = user?.uid ?: authRepository.currentUid
            callbackFlow {
                val listener = firestore.collection("users").document(uid)
                    .collection("workoutPlans")
                    .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
                    .limit(1)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            Log.w(tag, "Workout plan snapshot error: ${error.message}")
                            trySend(null)
                            return@addSnapshotListener
                        }
                        try {
                            val plan = snapshot?.documents?.firstOrNull()?.toObject(WorkoutPlan::class.java)
                            trySend(plan)
                        } catch (e: Exception) {
                            Log.e(tag, "Failed to deserialize workout plan from Firestore: ${e.message}", e)
                            trySend(null)
                        }
                    }
                awaitClose { listener.remove() }
            }
        }
}
