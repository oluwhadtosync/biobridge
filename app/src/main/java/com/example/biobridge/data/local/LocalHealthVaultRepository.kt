package com.example.biobridge.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import com.example.biobridge.data.model.DailyCheckIn
import com.example.biobridge.data.model.LocalHealthProfile
import com.example.biobridge.data.model.PendingPlanQueueItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.UUID

class LocalHealthVaultRepository(context: Context) {
    private val dbHelper = LocalHealthVaultDatabase(context)

    private val _healthProfile = MutableStateFlow(LocalHealthProfile())
    val healthProfile: StateFlow<LocalHealthProfile> = _healthProfile.asStateFlow()

    private val _latestCheckIn = MutableStateFlow<DailyCheckIn?>(null)
    val latestCheckIn: StateFlow<DailyCheckIn?> = _latestCheckIn.asStateFlow()

    private val _pendingQueue = MutableStateFlow<List<PendingPlanQueueItem>>(emptyList())
    val pendingQueue: StateFlow<List<PendingPlanQueueItem>> = _pendingQueue.asStateFlow()

    init {
        loadInitialState()
    }

    private fun loadInitialState() {
        val profile = getProfileSync()
        if (profile != null) {
            _healthProfile.value = profile
        } else {
            val defaultProfile = LocalHealthProfile(
                id = "primary_user_profile",
                rawHealthNotes = "Mild asthma, lisinopril 20mg, left knee clicks on stairs, 5 hrs sleep",
                medications = "Lisinopril 20mg",
                symptomNotes = "Knee clicking with descent",
                updatedAt = System.currentTimeMillis()
            )
            saveProfileSync(defaultProfile)
            _healthProfile.value = defaultProfile
        }

        _latestCheckIn.value = getLatestCheckInSync()
        _pendingQueue.value = getPendingItemsSync()
    }

    private fun getProfileSync(): LocalHealthProfile? {
        val db = dbHelper.readableDatabase
        val cursor: Cursor = db.query(
            LocalHealthVaultDatabase.TABLE_HEALTH_PROFILES,
            null,
            "id = ?",
            arrayOf("primary_user_profile"),
            null,
            null,
            null
        )
        return cursor.use {
            if (it.moveToFirst()) {
                LocalHealthProfile(
                    id = it.getString(it.getColumnIndexOrThrow("id")),
                    rawHealthNotes = it.getString(it.getColumnIndexOrThrow("rawHealthNotes")) ?: "",
                    medications = it.getString(it.getColumnIndexOrThrow("medications")) ?: "",
                    symptomNotes = it.getString(it.getColumnIndexOrThrow("symptomNotes")) ?: "",
                    updatedAt = it.getLong(it.getColumnIndexOrThrow("updatedAt"))
                )
            } else null
        }
    }

    private fun saveProfileSync(profile: LocalHealthProfile) {
        val db = dbHelper.writableDatabase
        val values = ContentValues().apply {
            put("id", profile.id)
            put("rawHealthNotes", profile.rawHealthNotes)
            put("medications", profile.medications)
            put("symptomNotes", profile.symptomNotes)
            put("updatedAt", profile.updatedAt)
        }
        db.insertWithOnConflict(
            LocalHealthVaultDatabase.TABLE_HEALTH_PROFILES,
            null,
            values,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    suspend fun saveHealthProfile(rawText: String, meds: String = "", symptoms: String = ""): LocalHealthProfile =
        withContext(Dispatchers.IO) {
            val profile = LocalHealthProfile(
                id = "primary_user_profile",
                rawHealthNotes = rawText,
                medications = meds,
                symptomNotes = symptoms,
                updatedAt = System.currentTimeMillis()
            )
            saveProfileSync(profile)
            _healthProfile.value = profile
            profile
        }

    private fun getLatestCheckInSync(): DailyCheckIn? {
        val db = dbHelper.readableDatabase
        val cursor = db.query(
            LocalHealthVaultDatabase.TABLE_DAILY_CHECKINS,
            null,
            null,
            null,
            null,
            null,
            "createdAt DESC",
            "1"
        )
        return cursor.use {
            if (it.moveToFirst()) {
                DailyCheckIn(
                    id = it.getString(it.getColumnIndexOrThrow("id")),
                    dateIso = it.getString(it.getColumnIndexOrThrow("dateIso")),
                    sleepHours = it.getFloat(it.getColumnIndexOrThrow("sleepHours")),
                    sorenessLevel = it.getInt(it.getColumnIndexOrThrow("sorenessLevel")),
                    energyLevel = it.getInt(it.getColumnIndexOrThrow("energyLevel")),
                    flareNote = it.getString(it.getColumnIndexOrThrow("flareNote")) ?: "",
                    readinessScore = it.getInt(it.getColumnIndexOrThrow("readinessScore")),
                    isScaledDown = it.getInt(it.getColumnIndexOrThrow("isScaledDown")) == 1,
                    scaleReason = it.getString(it.getColumnIndexOrThrow("scaleReason")) ?: "",
                    createdAt = it.getLong(it.getColumnIndexOrThrow("createdAt"))
                )
            } else null
        }
    }

    suspend fun saveCheckIn(checkIn: DailyCheckIn) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val values = ContentValues().apply {
            put("id", checkIn.id)
            put("dateIso", checkIn.dateIso)
            put("sleepHours", checkIn.sleepHours)
            put("sorenessLevel", checkIn.sorenessLevel)
            put("energyLevel", checkIn.energyLevel)
            put("flareNote", checkIn.flareNote)
            put("readinessScore", checkIn.readinessScore)
            put("isScaledDown", if (checkIn.isScaledDown) 1 else 0)
            put("scaleReason", checkIn.scaleReason)
            put("createdAt", checkIn.createdAt)
        }
        db.insertWithOnConflict(
            LocalHealthVaultDatabase.TABLE_DAILY_CHECKINS,
            null,
            values,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE
        )
        _latestCheckIn.value = checkIn
    }

    private fun getPendingItemsSync(): List<PendingPlanQueueItem> {
        val db = dbHelper.readableDatabase
        val cursor = db.query(
            LocalHealthVaultDatabase.TABLE_PENDING_QUEUE,
            null,
            "status = ?",
            arrayOf("PENDING"),
            null,
            null,
            "requestedAt ASC"
        )
        val items = mutableListOf<PendingPlanQueueItem>()
        cursor.use {
            while (it.moveToNext()) {
                items.add(
                    PendingPlanQueueItem(
                        id = it.getString(it.getColumnIndexOrThrow("id")),
                        constraintVectorJson = it.getString(it.getColumnIndexOrThrow("constraintVectorJson")),
                        requestedAt = it.getLong(it.getColumnIndexOrThrow("requestedAt")),
                        status = it.getString(it.getColumnIndexOrThrow("status")),
                        retryCount = it.getInt(it.getColumnIndexOrThrow("retryCount")),
                        errorMessage = it.getString(it.getColumnIndexOrThrow("errorMessage"))
                    )
                )
            }
        }
        return items
    }

    suspend fun enqueuePendingPlan(vectorJson: String): PendingPlanQueueItem = withContext(Dispatchers.IO) {
        val item = PendingPlanQueueItem(
            id = UUID.randomUUID().toString(),
            constraintVectorJson = vectorJson,
            requestedAt = System.currentTimeMillis(),
            status = "PENDING"
        )
        val db = dbHelper.writableDatabase
        val values = ContentValues().apply {
            put("id", item.id)
            put("constraintVectorJson", item.constraintVectorJson)
            put("requestedAt", item.requestedAt)
            put("status", item.status)
            put("retryCount", item.retryCount)
            put("errorMessage", item.errorMessage)
        }
        db.insert(LocalHealthVaultDatabase.TABLE_PENDING_QUEUE, null, values)
        _pendingQueue.value = getPendingItemsSync()
        item
    }

    suspend fun markQueueItemCompleted(id: String) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val values = ContentValues().apply {
            put("status", "COMPLETED")
        }
        db.update(LocalHealthVaultDatabase.TABLE_PENDING_QUEUE, values, "id = ?", arrayOf(id))
        _pendingQueue.value = getPendingItemsSync()
    }
}
