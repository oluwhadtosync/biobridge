package com.example.biobridge.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.biobridge.data.model.DailyCheckIn
import com.example.biobridge.data.model.LocalHealthProfile
import com.example.biobridge.data.model.PendingPlanQueueItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocalHealthVaultDatabase(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        const val DATABASE_NAME = "biobridge_local_vault.db"
        const val DATABASE_VERSION = 1

        const val TABLE_HEALTH_PROFILES = "local_health_profiles"
        const val TABLE_DAILY_CHECKINS = "local_daily_checkins"
        const val TABLE_PENDING_QUEUE = "pending_plan_queue"
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_HEALTH_PROFILES (
                id TEXT PRIMARY KEY,
                rawHealthNotes TEXT,
                medications TEXT,
                symptomNotes TEXT,
                updatedAt INTEGER
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_DAILY_CHECKINS (
                id TEXT PRIMARY KEY,
                dateIso TEXT,
                sleepHours REAL,
                sorenessLevel INTEGER,
                energyLevel INTEGER,
                flareNote TEXT,
                readinessScore INTEGER,
                isScaledDown INTEGER,
                scaleReason TEXT,
                createdAt INTEGER
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_PENDING_QUEUE (
                id TEXT PRIMARY KEY,
                constraintVectorJson TEXT,
                requestedAt INTEGER,
                status TEXT,
                retryCount INTEGER,
                errorMessage TEXT
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_HEALTH_PROFILES")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_DAILY_CHECKINS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_PENDING_QUEUE")
        onCreate(db)
    }
}
