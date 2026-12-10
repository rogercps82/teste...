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
class Migration13To14Test {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AutovexDatabase::class.java
    )

    @Test
    fun migrationAddsNullableFuelAndIdleColumnsToExistingTripHistory() {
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
                assertTrue(
                    columns.containsAll(
                        setOf(
                            "fuelReferenceKmL",
                            "autonomyStartKm",
                            "autonomyEndKm",
                            "estimatedDrivingFuelLiters",
                            "idleTimeMs",
                            "estimatedIdleFuelLiters",
                            "estimatedTotalFuelLiters",
                            "fuelTypeAtStart",
                            "fuelEstimateMethod"
                        )
                    )
                )
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }
}
