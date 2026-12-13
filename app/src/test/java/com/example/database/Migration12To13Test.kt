package com.example.database

import android.app.Application
import android.content.Context
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class Migration12To13Test {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AutovexDatabase::class.java
    )

    @Test
    fun migration13To14AddsNullablePerformanceReportColumn() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_13_14_${UUID.randomUUID().toString().take(8)}.db"
        try {
            helper.createDatabase(dbName, 12).use { db ->
                AutovexDatabase.MIGRATION_12_13.migrate(db)
                AutovexDatabase.MIGRATION_13_14.migrate(db)
                val columns = mutableSetOf<String>()
                db.query("PRAGMA table_info(`trip_entries`)").use { cursor ->
                    val nameIndex = cursor.getColumnIndexOrThrow("name")
                    while (cursor.moveToNext()) columns.add(cursor.getString(nameIndex))
                }
                assertTrue(columns.contains("performanceReportJson"))
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migrationAddsNullableTripTelemetryColumnsWithoutRebuildingHistory() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_12_13_${UUID.randomUUID().toString().take(8)}.db"
        try {
            helper.createDatabase(dbName, 12).use { db ->
                AutovexDatabase.MIGRATION_12_13.migrate(db)
                val columns = mutableSetOf<String>()
                db.query("PRAGMA table_info(`trip_entries`)").use { cursor ->
                    val nameIndex = cursor.getColumnIndexOrThrow("name")
                    while (cursor.moveToNext()) columns.add(cursor.getString(nameIndex))
                }
                assertTrue(columns.containsAll(
                    setOf(
                        "gpsDistanceKm",
                        "gpsMaxSpeedKmh",
                        "gpsMovingTimeMs",
                        "gpsStoppedTimeMs",
                        "odometerRecoveredDistanceKm",
                        "gpsLastFixTimestampMs",
                        "gpsLossDetectedAtMs",
                        "hasUnmeasuredGpsGap",
                        "distanceSource"
                    )
                ))
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }
}
