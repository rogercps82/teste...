package com.example.data.repository

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.backup.BackupManager
import com.example.core.datastore.PreferencesManager
import com.example.database.AutovexDatabase
import com.example.database.entity.MeasurementEntity
import com.example.database.entity.VehicleEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class MeasurementRepositoryTest {

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var repository: MeasurementRepositoryImpl

    @Before
    fun createDb() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = MeasurementRepositoryImpl(database)

        database.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L,
                brand = "AUTOVEX",
                model = "GT",
                year = 2026,
                plate = "AVX-2026",
                initialOdometer = 10000.0,
                currentOdometer = 10000.0
            )
        )
    }

    @After
    fun closeDb() {
        database.close()
    }

    @Test
    fun addAndRetrieveMeasurement_withComponentAssociation_success() = runBlocking {
        val entry = MeasurementEntity(
            vehicleId = 1L,
            timestamp = 1700000000000L,
            odometer = 10100.0,
            measurementType = "TIRE_PRESSURE",
            componentId = "TIRE_SPARE",
            value = 36.0,
            unit = "PSI",
            status = "NORMAL",
            notes = "Estepe calibrado"
        )

        val id = repository.addMeasurement(entry)
        val retrieved = repository.getMeasurementById(id)

        assertNotNull(retrieved)
        assertEquals("TIRE_SPARE", retrieved?.componentId)
        assertEquals("TIRE_PRESSURE", retrieved?.measurementType)
        assertEquals(36.0, retrieved?.value ?: 0.0, 0.001)
        assertEquals("Estepe calibrado", retrieved?.notes)

        val all = repository.getAllMeasurements().first()
        assertEquals(1, all.size)
    }

    @Test
    fun getAllMeasurements_ordersByTimestampDescending() = runBlocking {
        repository.addMeasurement(
            MeasurementEntity(
                vehicleId = 1L,
                timestamp = 1000L,
                odometer = 10000.0,
                measurementType = "TIRE_PRESSURE",
                componentId = "TIRE_FRONT_LEFT",
                value = 32.0,
                unit = "PSI"
            )
        )
        repository.addMeasurement(
            MeasurementEntity(
                vehicleId = 1L,
                timestamp = 3000L,
                odometer = 10200.0,
                measurementType = "OIL_LEVEL",
                componentId = "OIL_LEVEL",
                value = 95.0,
                unit = "%"
            )
        )
        repository.addMeasurement(
            MeasurementEntity(
                vehicleId = 1L,
                timestamp = 2000L,
                odometer = 10100.0,
                measurementType = "BATTERY_VOLTAGE",
                componentId = "BATTERY",
                value = 12.6,
                unit = "V"
            )
        )

        val ordered = repository.getAllMeasurements().first()
        assertEquals(listOf(3000L, 2000L, 1000L), ordered.map { it.timestamp })
    }

    @Test
    fun updateMeasurement_updatesFieldsAndPreservesId() = runBlocking {
        val entry = MeasurementEntity(
            vehicleId = 1L,
            timestamp = 1700000000000L,
            odometer = 10100.0,
            measurementType = "BATTERY_VOLTAGE",
            componentId = "BATTERY",
            value = 12.2,
            unit = "V",
            status = "NORMAL",
            notes = "Motor desligado"
        )

        val id = repository.addMeasurement(entry)
        val inserted = repository.getMeasurementById(id)!!

        val updated = inserted.copy(
            value = 14.1,
            timestamp = 1700003600000L,
            odometer = 10150.0,
            notes = "Alternador em carga"
        )
        repository.updateMeasurement(updated)

        val retrieved = repository.getMeasurementById(id)
        assertEquals(14.1, retrieved?.value ?: 0.0, 0.001)
        assertEquals(1700003600000L, retrieved?.timestamp)
        assertEquals(10150.0, retrieved?.odometer ?: 0.0, 0.001)
        assertEquals("Alternador em carga", retrieved?.notes)
    }

    @Test
    fun deleteMeasurement_removesRecordFromDatabase() = runBlocking {
        val entry = MeasurementEntity(
            vehicleId = 1L,
            odometer = 10100.0,
            measurementType = "COOLANT_TEMP",
            componentId = "ENGINE",
            value = 90.0,
            unit = "°C",
            status = "NORMAL"
        )

        val id = repository.addMeasurement(entry)
        assertEquals(1, repository.getAllMeasurements().first().size)

        repository.deleteMeasurement(id)
        assertNull(repository.getMeasurementById(id))
        assertEquals(0, repository.getAllMeasurements().first().size)
    }

    @Test
    fun persistenceAcrossDatabaseReopen_preservesMeasurementsAndComponents(): Unit = runBlocking {
        val dbName = "autovex_reopen_measurement_test.db"
        context.deleteDatabase(dbName)

        var fileDb = Room.databaseBuilder(context, AutovexDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        fileDb.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L,
                brand = "AUTOVEX",
                model = "GT",
                year = 2026,
                plate = "AVX-2026",
                initialOdometer = 5000.0,
                currentOdometer = 5100.0
            )
        )
        val repo1 = MeasurementRepositoryImpl(fileDb)
        val savedId = repo1.addMeasurement(
            MeasurementEntity(
                vehicleId = 1L,
                timestamp = 1710000000000L,
                odometer = 5100.0,
                measurementType = "OIL_LEVEL",
                componentId = "OIL_LEVEL",
                value = 4.2,
                unit = "L",
                notes = "Persistência local"
            )
        )
        fileDb.close()

        // Reopen database from disk
        fileDb = Room.databaseBuilder(context, AutovexDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        val repo2 = MeasurementRepositoryImpl(fileDb)
        val persisted = repo2.getMeasurementById(savedId)

        assertNotNull(persisted)
        assertEquals("OIL_LEVEL", persisted?.componentId)
        assertEquals(4.2, persisted?.value ?: 0.0, 0.001)
        assertEquals("L", persisted?.unit)
        assertEquals("Persistência local", persisted?.notes)

        fileDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun backupExportAndRestore_preservesStructuredMeasurementsAndSupportsLegacyV2Json(): Unit = runBlocking {
        val prefs = PreferencesManager(context)
        val backupManager = BackupManager(context, database, prefs)

        repository.addMeasurement(
            MeasurementEntity(
                vehicleId = 1L,
                timestamp = 1715000000000L,
                odometer = 12345.0,
                measurementType = "TIRE_PRESSURE",
                componentId = "TIRE_REAR_LEFT",
                value = 2.3,
                unit = "bar",
                notes = "Backup estruturado"
            )
        )

        val backupResult = backupManager.createManualBackup()
        assertTrue(backupResult.isSuccess)
        val backupFile = backupResult.getOrThrow()

        // Wipe measurements then restore from generated V2 backup
        database.measurementDao().clearAll()
        assertEquals(0, repository.getAllMeasurements().first().size)

        val restoreResult = backupManager.restoreBackup(backupFile)
        assertTrue(restoreResult.isSuccess)

        val restoredList = repository.getAllMeasurements().first()
        assertEquals(1, restoredList.size)
        assertEquals("TIRE_REAR_LEFT", restoredList[0].componentId)
        assertEquals(2.3, restoredList[0].value, 0.001)
        assertEquals("bar", restoredList[0].unit)
        assertEquals("Backup estruturado", restoredList[0].notes)

        // Verify compatibility with legacy V2 JSON without componentId field
        val legacyJsonFile = File(context.filesDir, "legacy_v2_test.json")
        legacyJsonFile.writeText(
            """
            {
              "app": "AUTOVEX 2.0",
              "schema_version": 2,
              "timestamp": 1700000000000,
              "vehicle": {
                "id": 1,
                "brand": "AUTOVEX",
                "model": "GT",
                "year": 2026,
                "plate": "AVX-2026",
                "initialOdometer": 10000.0,
                "currentOdometer": 10000.0
              },
              "measurement_entries": [
                {
                  "id": 99,
                  "vehicleId": 1,
                  "timestamp": 1699999000000,
                  "odometer": 10050.0,
                  "measurementType": "PRESSÃO PNEUS",
                  "value": 32.0,
                  "unit": "PSI",
                  "status": "NORMAL",
                  "notes": "Legado V2"
                }
              ]
            }
            """.trimIndent()
        )
        val legacyRestore = backupManager.restoreBackup(legacyJsonFile)
        assertTrue(legacyRestore.isSuccess)
        val legacyEntries = repository.getAllMeasurements().first()
        assertEquals(1, legacyEntries.size)
        assertEquals("GENERAL", legacyEntries[0].componentId)
        assertEquals("PRESSÃO PNEUS", legacyEntries[0].measurementType)

        backupFile.delete()
        legacyJsonFile.delete()
    }
}
