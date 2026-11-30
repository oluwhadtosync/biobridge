package com.example.biobridge.ui.viewmodel

import android.app.Activity
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.biobridge.BioBridgeApp
import com.example.biobridge.data.model.DailyCheckIn
import com.example.biobridge.data.model.JudgePreset
import com.example.biobridge.data.model.LocalHealthProfile
import com.example.biobridge.data.model.MovementConstraintVector
import com.example.biobridge.data.model.WorkoutDay
import com.example.biobridge.data.model.WorkoutPlan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class BioBridgeViewModel(
    private val app: BioBridgeApp = BioBridgeApp.instance
) : ViewModel() {
    private val tag = "BioBridgeViewModel"
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true; explicitNulls = true }

    val healthProfile: StateFlow<LocalHealthProfile> = app.localVaultRepository.healthProfile
    val latestCheckIn: StateFlow<DailyCheckIn?> = app.localVaultRepository.latestCheckIn
    val pendingQueue = app.localVaultRepository.pendingQueue

    val isOffline: StateFlow<Boolean> = app.connectivityObserver.isOfflineEffective
        .stateIn(viewModelScope, SharingStarted.Eagerly, app.connectivityObserver.isCurrentlyOfflineEffective())

    val isSimulatedOffline: StateFlow<Boolean> = app.connectivityObserver.isSimulatedOffline
    val remoteConfig = app.remoteConfigManager.configState
    val currentUser = app.authRepository.currentUser

    val telemetryLogs = app.hybridRouter.telemetryLogs
    val localInferenceCount = app.hybridRouter.localInferenceCount
    val cloudInferenceCount = app.hybridRouter.cloudInferenceCount
    val nanoStatus = app.hybridRouter.nanoStatus
    val nanoDownloadProgress = app.hybridRouter.nanoDownloadProgress
    val nanoModelName = app.hybridRouter.nanoModelName

    private val _diagnosticResults = MutableStateFlow<List<com.example.biobridge.data.ai.DiagnosticItem>>(emptyList())
    val diagnosticResults: StateFlow<List<com.example.biobridge.data.ai.DiagnosticItem>> = _diagnosticResults.asStateFlow()

    val resolvedCloudModel: StateFlow<String> = app.hybridRouter.resolvedCloudModel

    private val _isRunningDiagnostics = MutableStateFlow(false)
    val isRunningDiagnostics: StateFlow<Boolean> = _isRunningDiagnostics.asStateFlow()

    fun runDiagnostics() {
        viewModelScope.launch {
            _isRunningDiagnostics.value = true
            try {
                val config = app.remoteConfigManager.configState.value
                val results = app.diagnosticsService.runDiagnostics(config.cloudModelName)
                _diagnosticResults.value = results
            } catch (e: Exception) {
                Log.e(tag, "Diagnostics run error: ${e.message}")
            } finally {
                _isRunningDiagnostics.value = false
            }
        }
    }

    fun retryOrDownloadNano() {
        app.hybridRouter.startOnDeviceModelDownload()
    }

    private val _coachExplanation = MutableStateFlow<String?>(null)
    val coachExplanation: StateFlow<String?> = _coachExplanation.asStateFlow()

    private val _isGeneratingCoachExplanation = MutableStateFlow(false)
    val isGeneratingCoachExplanation: StateFlow<Boolean> = _isGeneratingCoachExplanation.asStateFlow()

    fun generateCoachExplanation() {
        viewModelScope.launch {
            _isGeneratingCoachExplanation.value = true
            try {
                val day = todayAdaptedDay.value ?: seedDefaultWorkoutDay()
                val config = remoteConfig.value

                val prompt = """
                You are BioBridge Coach. Provide a friendly, motivating 2-sentence explanation of today's adapted workout routine.
                Workout focus: ${day.focus}
                Duration: ${day.adaptedDurationMinutes} minutes (intensity: ${day.intensity})
                Movement adaptations: ${day.safetyAdaptations.joinToString("; ")}
                Key exercises: ${day.exercises.take(3).joinToString(", ") { it.name }}

                Keep your response to exactly 2 sentences. Explain why these movements are safe and how they protect recovery today. Do NOT mention any clinical diagnoses or medication names.
                """.trimIndent()

                val result = app.hybridRouter.executeInference(
                    prompt = prompt,
                    mode = com.google.firebase.ai.InferenceMode.PREFER_ON_DEVICE,
                    taskType = "COACH_EXPLANATION",
                    cloudModelName = config.cloudModelName,
                    enableGrounding = false,
                    isOffline = isOffline.value,
                    fallbackInput = "${day.dayName} intensity:${day.intensity} duration:${day.adaptedDurationMinutes}m"
                )
                _coachExplanation.value = result.text.trim()
            } catch (e: Exception) {
                Log.e(tag, "Failed to generate coach explanation: ${e.message}")
            } finally {
                _isGeneratingCoachExplanation.value = false
            }
        }
    }

    private val _activeVector = MutableStateFlow<MovementConstraintVector?>(null)
    val activeVector: StateFlow<MovementConstraintVector?> = _activeVector.asStateFlow()

    private val _workoutPlan = MutableStateFlow<WorkoutPlan?>(null)
    val workoutPlan: StateFlow<WorkoutPlan?> = _workoutPlan.asStateFlow()

    private val _planGenerationError = MutableStateFlow<String?>(null)
    val planGenerationError: StateFlow<String?> = _planGenerationError.asStateFlow()

    private val _isScrubbing = MutableStateFlow(false)
    val isScrubbing: StateFlow<Boolean> = _isScrubbing.asStateFlow()

    private val _isGeneratingPlan = MutableStateFlow(false)
    val isGeneratingPlan: StateFlow<Boolean> = _isGeneratingPlan.asStateFlow()

    private val _isEvaluatingReadiness = MutableStateFlow(false)
    val isEvaluatingReadiness: StateFlow<Boolean> = _isEvaluatingReadiness.asStateFlow()

    private val _authLoading = MutableStateFlow(false)
    val authLoading: StateFlow<Boolean> = _authLoading.asStateFlow()

    private val _authErrorMessage = MutableStateFlow<String?>(null)
    val authErrorMessage: StateFlow<String?> = _authErrorMessage.asStateFlow()

    // Dynamically scaled Today's Workout (combines 1st day of plan with latest readiness check-in)
    val todayAdaptedDay: StateFlow<WorkoutDay?> = combine(_workoutPlan, latestCheckIn) { plan, checkIn ->
        val baseDay = plan?.days?.firstOrNull() ?: seedDefaultWorkoutDay()
        if (checkIn != null) {
            app.readinessGatekeeperService.adaptWorkoutDay(baseDay, checkIn)
        } else {
            baseDay
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, seedDefaultWorkoutDay())

    init {
        viewModelScope.launch {
            app.remoteConfigManager.forceFetchAndActivate()
            app.hybridRouter.checkOnDeviceModelReadiness()
            // Observe remote workout plan updates (ignoring and cleaning any stale fallback templates)
            app.firestorePlanRepository.observeLatestWorkoutPlan().collect { plan ->
                if (plan != null) {
                    val isStaleTemplate = plan.isTemplateFallback ||
                        plan.cloudModelUsed.contains("Template", ignoreCase = true) ||
                        plan.weekTitle.contains("Adaptive Joint-Preserving Metabolic & Mobility Plan", ignoreCase = true)
                    if (isStaleTemplate) {
                        Log.w(tag, "Ignoring and removing obsolete fallback template plan from Firestore: ${plan.id}")
                        app.firestorePlanRepository.deleteWorkoutPlan(plan.id)
                        _workoutPlan.value = null
                    } else {
                        _workoutPlan.value = plan
                    }
                }
            }
        }
    }

    private fun seedDefaultWorkoutDay(): WorkoutDay {
        return WorkoutDay(
            dayNumber = 1,
            dayName = "Day 1 - Aerobic Foundation & Low Joint Load",
            focus = "Nasal breathing base & patellofemoral stability",
            originalDurationMinutes = 25,
            adaptedDurationMinutes = 25,
            intensity = "LOW_TO_MODERATE",
            exercises = listOf(
                com.example.biobridge.data.model.ExerciseItem(
                    name = "Zone-2 Nasal Incline Walk / Recumbent Cycle",
                    sets = 1,
                    repsOrDuration = "15 min",
                    jointSafetyNote = "Low patellar shear; controlled rhythmic breathing.",
                    recoveryTip = "Maintain conversational pace throughout."
                ),
                com.example.biobridge.data.model.ExerciseItem(
                    name = "Bilateral Supported Glute Bridges",
                    sets = 3,
                    repsOrDuration = "10 reps",
                    jointSafetyNote = "Posterior chain recruitment protecting anterior knee.",
                    recoveryTip = "Pause for 2 seconds at peak contraction."
                ),
                com.example.biobridge.data.model.ExerciseItem(
                    name = "Wall Isometric Calf Raises",
                    sets = 3,
                    repsOrDuration = "12 reps",
                    jointSafetyNote = "Stabilizes ankle joint without compressive knee torque.",
                    recoveryTip = "Control the lowering phase."
                )
            ),
            safetyAdaptations = listOf(
                "Zero deep knee flexion / squats avoided",
                "Continuous Zone-2 respiratory rate"
            )
        )
    }

    fun onHealthNotesChanged(newText: String) {
        // Immediate clean state transition: clear stale red-flag alert whenever notes change
        _activeVector.value = null
    }

    fun applyJudgePreset(preset: JudgePreset) {
        viewModelScope.launch {
            // Immediate clean state transition: clear stale red-flag alert when non-red-flag preset selected
            if (preset.title != "Acute Red-Flag Stop") {
                _activeVector.value = null
            }
            app.localVaultRepository.saveHealthProfile(preset.rawText)
            scrubAndBuildPlan(preset.rawText)
        }
    }

    fun submitDailyCheckIn(sleepHours: Float, sorenessLevel: Int, energyLevel: Int, flareNote: String) {
        viewModelScope.launch {
            _isEvaluatingReadiness.value = true
            try {
                val config = app.remoteConfigManager.configState.value
                val checkIn = app.readinessGatekeeperService.evaluateDailyReadiness(
                    sleepHours = sleepHours,
                    sorenessLevel = sorenessLevel,
                    energyLevel = energyLevel,
                    flareNote = flareNote,
                    threshold = config.readinessScaleDownThreshold,
                    cloudModelName = config.cloudModelName,
                    isOffline = isOffline.value
                )
                app.localVaultRepository.saveCheckIn(checkIn)
                generateCoachExplanation()
            } catch (e: Exception) {
                Log.e(tag, "Check-in failed: ${e.message}")
            } finally {
                _isEvaluatingReadiness.value = false
            }
        }
    }

    fun scrubAndBuildPlan(rawText: String) {
        viewModelScope.launch {
            _isScrubbing.value = true
            try {
                // Clear any prior red flag if input is being scrubbed anew
                if (_activeVector.value?.redFlagDetected == true) {
                    _activeVector.value = null
                }

                // Save locally first (never leaves device SQLite)
                app.localVaultRepository.saveHealthProfile(rawText)

                val config = app.remoteConfigManager.configState.value

                // 1. Brain 1A — On-Device PHI Privacy Firewall (ONLY_ON_DEVICE · Gemini Nano)
                val vector = app.privacyFirewallService.scrubAndExtractConstraints(
                    rawHealthText = rawText,
                    cloudModelName = config.cloudModelName,
                    isOffline = isOffline.value
                )
                _activeVector.value = vector
                app.firestorePlanRepository.recordLocalScan(
                    redactedCount = vector.redactedTagCount,
                    rawCharsEstimate = rawText.length.toLong()
                )

                // 2. On-Device Clinical Red-Flag Circuit Breaker Check
                if (vector.redFlagDetected) {
                    Log.w(tag, "Clinical Red-Flag Circuit Breaker Triggered: ${vector.redFlagReason}. Cloud call blocked locally (0B sent).")
                    _isScrubbing.value = false
                    return@launch
                }

                // 3. Save scrubbed vector to Firestore
                val vectorId = UUID.randomUUID().toString()
                app.firestorePlanRepository.saveConstraintVector(vectorId, vector)

                // 4. Brain 2 — Grounded Exercise-Science Planner (PREFER_IN_CLOUD) or Offline Draft / Queue
                val offlineEffective = isOffline.value
                _isGeneratingPlan.value = true
                _planGenerationError.value = null

                try {
                    val plan = app.cloudPlannerService.generateGroundedPlan(
                        vector = vector,
                        cloudModelName = config.cloudModelName,
                        isOffline = offlineEffective
                    )
                    _workoutPlan.value = plan
                    _planGenerationError.value = null
                    app.firestorePlanRepository.saveWorkoutPlan(plan)
                    generateCoachExplanation()

                    // Keep pending queue if offline or on-device draft so it syncs cloud plan online
                    if (offlineEffective || plan.isOnDeviceDraft) {
                        val vectorJson = json.encodeToString(vector)
                        app.localVaultRepository.enqueuePendingPlan(vectorJson)
                        Log.d(tag, "Enqueued plan request to pending queue for online sync (isOffline=$offlineEffective, isDraft=${plan.isOnDeviceDraft}).")
                    }
                } catch (planEx: Exception) {
                    val errorDesc = com.example.biobridge.data.ai.describeError(planEx)
                    Log.e(tag, "Plan generation failed: $errorDesc")
                    _planGenerationError.value = errorDesc
                    _workoutPlan.value = null
                }
            } catch (e: Exception) {
                val errorDesc = com.example.biobridge.data.ai.describeError(e)
                Log.e(tag, "Scrub and build plan failed: $errorDesc")
                _planGenerationError.value = errorDesc
                _workoutPlan.value = null
            } finally {
                _isScrubbing.value = false
                _isGeneratingPlan.value = false
            }
        }
    }

    fun retryGeneratePlan() {
        val vector = _activeVector.value
        viewModelScope.launch {
            if (vector != null) {
                _isGeneratingPlan.value = true
                _planGenerationError.value = null
                try {
                    val config = app.remoteConfigManager.configState.value
                    val plan = app.cloudPlannerService.generateGroundedPlan(
                        vector = vector,
                        cloudModelName = config.cloudModelName,
                        isOffline = isOffline.value
                    )
                    _workoutPlan.value = plan
                    _planGenerationError.value = null
                    app.firestorePlanRepository.saveWorkoutPlan(plan)
                    generateCoachExplanation()
                } catch (e: Exception) {
                    val errorDesc = com.example.biobridge.data.ai.describeError(e)
                    Log.e(tag, "Retry plan generation failed: $errorDesc")
                    _planGenerationError.value = errorDesc
                    _workoutPlan.value = null
                } finally {
                    _isGeneratingPlan.value = false
                }
            } else {
                val profileNotes = app.localVaultRepository.healthProfile.value.rawHealthNotes
                if (profileNotes.isNotBlank()) {
                    scrubAndBuildPlan(profileNotes)
                } else {
                    _planGenerationError.value = "No active health profile or constraint vector found. Please complete your health profile first."
                }
            }
        }
    }

    fun deleteWorkoutPlan(planId: String? = null) {
        viewModelScope.launch {
            val targetId = planId ?: _workoutPlan.value?.id
            _workoutPlan.value = null
            _planGenerationError.value = null
            if (!targetId.isNullOrBlank()) {
                app.firestorePlanRepository.deleteWorkoutPlan(targetId)
            }
        }
    }

    fun toggleSimulateOffline(simulate: Boolean) {
        app.connectivityObserver.setSimulateAirplaneMode(simulate)
    }

    fun syncRemoteConfig() {
        viewModelScope.launch {
            app.remoteConfigManager.forceFetchAndActivate()
        }
    }

    fun signInWithGoogle(activity: Activity) {
        viewModelScope.launch {
            _authLoading.value = true
            _authErrorMessage.value = null
            val result = app.authRepository.signInWithGoogle(activity)
            result.onFailure {
                _authErrorMessage.value = it.message ?: "Google Sign-In failed"
            }
            _authLoading.value = false
        }
    }

    fun createAccountWithEmail(email: String, pass: String) {
        viewModelScope.launch {
            _authLoading.value = true
            _authErrorMessage.value = null
            val result = app.authRepository.createAccountWithEmail(email, pass)
            result.onFailure {
                _authErrorMessage.value = it.message ?: "Failed to create account"
            }
            _authLoading.value = false
        }
    }

    fun signInWithEmail(email: String, pass: String) {
        viewModelScope.launch {
            _authLoading.value = true
            _authErrorMessage.value = null
            val result = app.authRepository.signInWithEmail(email, pass)
            result.onFailure {
                _authErrorMessage.value = it.message ?: "Failed to log in"
            }
            _authLoading.value = false
        }
    }

    fun signOut() {
        viewModelScope.launch {
            app.authRepository.signOut()
        }
    }
}
