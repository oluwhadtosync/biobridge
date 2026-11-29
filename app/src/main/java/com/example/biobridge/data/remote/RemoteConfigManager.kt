package com.example.biobridge.data.remote

import android.util.Log
import com.example.biobridge.R
import com.example.biobridge.data.ai.AiModels
import com.google.firebase.Firebase
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

data class BioBridgeConfigValues(
    val readinessScaleDownThreshold: Long = 60L,
    val cloudModelName: String = AiModels.DEFAULT_CLOUD_MODEL,
    val enableSearchGrounding: Boolean = true,
    val onDeviceModelOption: String = "STABLE",
    val defaultWeeklyDays: Long = 4L,
    val lastSyncTimestamp: Long = System.currentTimeMillis()
)

class RemoteConfigManager {
    private val tag = "RemoteConfigManager"
    private val remoteConfig: FirebaseRemoteConfig = Firebase.remoteConfig

    private val _configState = MutableStateFlow(BioBridgeConfigValues())
    val configState: StateFlow<BioBridgeConfigValues> = _configState.asStateFlow()

    init {
        try {
            val configSettings = remoteConfigSettings {
                minimumFetchIntervalInSeconds = 0
            }
            remoteConfig.setConfigSettingsAsync(configSettings)
            remoteConfig.setDefaultsAsync(R.xml.remote_config_defaults)
            readCurrentValues()
        } catch (e: Exception) {
            Log.w(tag, "Remote Config init: ${e.message}")
        }
    }

    suspend fun forceFetchAndActivate(): Result<BioBridgeConfigValues> {
        return try {
            val updated = remoteConfig.fetchAndActivate().await()
            val newValues = readCurrentValues()
            Log.d(tag, "Remote Config fetched & activated (updated=$updated)")
            Result.success(newValues)
        } catch (e: Exception) {
            Log.e(tag, "Remote Config fetch failed: ${e.message}")
            Result.failure(e)
        }
    }

    fun readCurrentValues(): BioBridgeConfigValues {
        val threshold = remoteConfig.getLong("readiness_scale_down_threshold").let {
            if (it <= 0) 60L else it
        }
        val rawModel = remoteConfig.getString("cloud_model_name").ifBlank { AiModels.DEFAULT_CLOUD_MODEL }
        val model = if (rawModel == "gemini-2.0-flash" || rawModel == "gemini-2.5-flash") AiModels.DEFAULT_CLOUD_MODEL else rawModel
        val grounding = remoteConfig.getBoolean("enable_search_grounding")
        val modelOption = remoteConfig.getString("on_device_model_option").ifBlank { "STABLE" }
        val days = remoteConfig.getLong("default_weekly_days").let {
            if (it <= 0) 4L else it
        }

        val values = BioBridgeConfigValues(
            readinessScaleDownThreshold = threshold,
            cloudModelName = model,
            enableSearchGrounding = grounding,
            onDeviceModelOption = modelOption,
            defaultWeeklyDays = days,
            lastSyncTimestamp = System.currentTimeMillis()
        )
        _configState.value = values
        return values
    }
}
