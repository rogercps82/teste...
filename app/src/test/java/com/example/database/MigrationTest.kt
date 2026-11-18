package com.example.database

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class MigrationTest {

    @Test
    fun testMigration1To2To3_preservesAllExistingDataAndCreatesMaintenancePlansSchema() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("manual_migration_v3.db")
        if (dbFile.exists()) dbFile.delete()

        // 1. Create v1 SQLite database manually with data across tables
        val sqliteDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS vehicles (id INTEGER PRIMARY KEY NOT NULL, brand TEXT NOT NULL, model TEXT NOT NULL, year INTEGER NOT NULL, plate TEXT NOT NULL, vin TEXT NOT NULL, fuelType TEXT NOT NULL, tankCapacityLiters REAL NOT NULL, initialOdometer REAL NOT NULL, currentOdometer REAL NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
        sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS fuel_entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, vehicleId INTEGER NOT NULL, timestamp INTEGER NOT NULL, odometer REAL NOT NULL, liters REAL NOT NULL, pricePerLiter REAL NOT NULL, totalPrice REAL NOT NULL, fuelType TEXT NOT NULL, gasStation TEXT NOT NULL, isFullTank INTEGER NOT NULL, notes TEXT NOT NULL)")
        sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS measurement_entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, vehicleId INTEGER NOT NULL, timestamp INTEGER NOT NULL, odometer REAL NOT NULL, measurementType TEXT NOT NULL, value REAL NOT NULL, unit TEXT NOT NULL, status TEXT NOT NULL, notes TEXT NOT NULL)")
        sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS financial_entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, vehicleId INTEGER NOT NULL, timestamp INTEGER NOT NULL, category TEXT NOT NULL, description TEXT NOT NULL, amount REAL NOT NULL, isPaid INTEGER NOT NULL, dueDate INTEGER, notes TEXT NOT NULL)")
        sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS maintenance_entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, vehicleId INTEGER NOT NULL, timestamp INTEGER NOT NULL, odometer REAL NOT NULL, title TEXT NOT NULL, serviceType TEXT NOT NULL, workshop TEXT NOT NULL, cost REAL NOT NULL, nextDueKm REAL, nextDueDate INTEGER, isCompleted INTEGER NOT NULL, notes TEXT NOT NULL)")
        sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS trip_entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, vehicleId INTEGER NOT NULL, startTimestamp INTEGER NOT NULL, endTimestamp INTEGER, origin TEXT NOT NULL, destination TEXT NOT NULL, startOdometer REAL NOT NULL, endOdometer REAL, purpose TEXT NOT NULL, tollCost REAL NOT NULL, notes TEXT NOT NULL)")

        sqliteDb.execSQL("INSERT INTO vehicles (id, brand, model, year, plate, vin, fuelType, tankCapacityLiters, initialOdometer, currentOdometer, notes, createdAt, updatedAt) VALUES (1, 'AUTOVEX', 'GT', 2026, 'AVX-001', '', 'Flex', 50.0, 10000.0, 10500.0, '', 0, 0)")
        sqliteDb.execSQL("INSERT INTO fuel_entries (id, vehicleId, timestamp, odometer, liters, pricePerLiter, totalPrice, fuelType, gasStation, isFullTank, notes) VALUES (10, 1, 1000, 10500.0, 40.0, 5.5, 220.0, 'Gasolina Comum', 'Posto A', 1, 'Cheio')")
        sqliteDb.execSQL("INSERT INTO measurement_entries (id, vehicleId, timestamp, odometer, measurementType, value, unit, status, notes) VALUES (100, 1, 1000, 10500.0, 'TIRE_PRESSURE', 32.0, 'PSI', 'NORMAL', 'Antiga')")
        sqliteDb.execSQL("INSERT INTO maintenance_entries (id, vehicleId, timestamp, odometer, title, serviceType, workshop, cost, nextDueKm, nextDueDate, isCompleted, notes) VALUES (20, 1, 1500, 10200.0, 'Troca de Óleo', 'PREVENTIVE', 'Oficina X', 180.0, NULL, NULL, 1, '')")
        sqliteDb.execSQL("INSERT INTO financial_entries (id, vehicleId, timestamp, category, description, amount, isPaid, dueDate, notes) VALUES (30, 1, 1500, 'INSURANCE', 'Seguro', 1200.0, 1, NULL, '')")
        sqliteDb.close()

        // 2. Run actual AutovexDatabase.MIGRATION_1_2, MIGRATION_2_3 and MIGRATION_3_4
        val supportDb = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                    override fun onCreate(db: SupportSQLiteDatabase) {}
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        ).writableDatabase

        AutovexDatabase.MIGRATION_1_2.migrate(supportDb)
        AutovexDatabase.MIGRATION_2_3.migrate(supportDb)
        AutovexDatabase.MIGRATION_3_4.migrate(supportDb)

        // 3. Verify legacy records were preserved intact and v3 + v4 schema columns/tables exist
        val measCursor = supportDb.query("SELECT componentId, measurementType FROM measurement_entries WHERE id = 100")
        assertTrue(measCursor.moveToFirst())
        assertEquals("GENERAL", measCursor.getString(0))
        assertEquals("TIRE_PRESSURE", measCursor.getString(1))
        measCursor.close()

        val fuelCursor = supportDb.query("SELECT liters, fuelType FROM fuel_entries WHERE id = 10")
        assertTrue(fuelCursor.moveToFirst())
        assertEquals(40.0, fuelCursor.getDouble(0), 0.001)
        assertEquals("Gasolina Comum", fuelCursor.getString(1))
        fuelCursor.close()

        val maintCursor = supportDb.query("SELECT title, planId, planItemKey FROM maintenance_entries WHERE id = 20")
        assertTrue(maintCursor.moveToFirst())
        assertEquals("Troca de Óleo", maintCursor.getString(0))
        assertTrue(maintCursor.isNull(1))
        assertTrue(maintCursor.isNull(2))
        maintCursor.close()

        val finCursor = supportDb.query("SELECT description, linkedMaintenanceId FROM financial_entries WHERE id = 30")
        assertTrue(finCursor.moveToFirst())
        assertEquals("Seguro", finCursor.getString(0))
        assertTrue(finCursor.isNull(1))
        finCursor.close()

        val plansCheck = supportDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='maintenance_plans'")
        assertTrue(plansCheck.moveToFirst())
        plansCheck.close()

        val alertsCheck = supportDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='alert_records'")
        assertTrue(alertsCheck.moveToFirst())
        alertsCheck.close()

        val alertsIdxCheck = supportDb.query("SELECT name FROM sqlite_master WHERE type='index' AND name='index_alert_records_alertKey'")
        assertTrue(alertsIdxCheck.moveToFirst())
        alertsIdxCheck.close()

        // Migrate v4 -> v5 -> v6 and verify toll tables & legacy rows remain preserved
        AutovexDatabase.MIGRATION_4_5.migrate(supportDb)
        AutovexDatabase.MIGRATION_5_6.migrate(supportDb)

        val tollBatchesTable = supportDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='toll_import_batches'")
        assertTrue(tollBatchesTable.moveToFirst())
        tollBatchesTable.close()

        val tollEntriesTable = supportDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='toll_entries'")
        assertTrue(tollEntriesTable.moveToFirst())
        tollEntriesTable.close()

        val tollHistoryTable = supportDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='toll_reimbursement_history'")
        assertTrue(tollHistoryTable.moveToFirst())
        tollHistoryTable.close()

        val vehiclePostV6 = supportDb.query("SELECT plate, currentOdometer FROM vehicles WHERE id = 1")
        assertTrue(vehiclePostV6.moveToFirst())
        assertEquals("AVX-001", vehiclePostV6.getString(0))
        assertEquals(10500.0, vehiclePostV6.getDouble(1), 0.001)
        vehiclePostV6.close()

        supportDb.close()
        if (dbFile.exists()) dbFile.delete()
    }

    @Test
    fun testMigration4To5_createsTollSchemaAndAllowsBatchAndPassageInsertion() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("manual_migration_v4_to_v5.db")
        if (dbFile.exists()) dbFile.delete()

        val sqliteDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS vehicles (id INTEGER PRIMARY KEY NOT NULL, brand TEXT NOT NULL, model TEXT NOT NULL, year INTEGER NOT NULL, plate TEXT NOT NULL, vin TEXT NOT NULL, fuelType TEXT NOT NULL, tankCapacityLiters REAL NOT NULL, initialOdometer REAL NOT NULL, currentOdometer REAL NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
        sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS financial_entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, vehicleId INTEGER NOT NULL, timestamp INTEGER NOT NULL, category TEXT NOT NULL, description TEXT NOT NULL, amount REAL NOT NULL, isPaid INTEGER NOT NULL, dueDate INTEGER, notes TEXT NOT NULL, linkedMaintenanceId INTEGER)")
        sqliteDb.execSQL("INSERT INTO vehicles (id, brand, model, year, plate, vin, fuelType, tankCapacityLiters, initialOdometer, currentOdometer, notes, createdAt, updatedAt) VALUES (1, 'AUTOVEX', 'GT', 2026, 'AVX-001', '', 'Flex', 50.0, 10000.0, 10500.0, '', 0, 0)")
        sqliteDb.execSQL("INSERT INTO financial_entries (id, vehicleId, timestamp, category, description, amount, isPaid, dueDate, notes, linkedMaintenanceId) VALUES (1, 1, 1700000000000, 'INSURANCE', 'Seguro Anual', 2400.0, 1, NULL, '', NULL)")
        sqliteDb.close()

        val supportDb = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) {}
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        ).writableDatabase

        AutovexDatabase.MIGRATION_4_5.migrate(supportDb)

        val expectedIndices = listOf(
            "index_toll_import_batches_vehicleId",
            "index_toll_import_batches_batchCode",
            "index_toll_import_batches_sourceFileSha256",
            "index_toll_import_batches_importedAt",
            "index_toll_entries_vehicleId",
            "index_toll_entries_batchId",
            "index_toll_entries_passageTimestamp",
            "index_toll_entries_concessionaire",
            "index_toll_entries_municipality"
        )
        expectedIndices.forEach { idxName ->
            val idxCursor = supportDb.query("SELECT name FROM sqlite_master WHERE type='index' AND name=?", arrayOf(idxName))
            assertTrue("Missing index $idxName", idxCursor.moveToFirst())
            idxCursor.close()
        }

        supportDb.execSQL(
            """
            INSERT INTO toll_import_batches (id, vehicleId, batchCode, sourceFileName, sourceFileSha256, storedPdfPath, weekStartMs, weekEndMs, weekLabel, pageCount, importedAt, notes)
            VALUES (1, 1, 'VEL-202604-001', 'extrato.pdf', 'abc123', '/tmp/extrato.pdf', 1700000000000, 1700500000000, '01/04/2026 a 07/04/2026', 2, 1700600000000, '')
            """.trimIndent()
        )
        supportDb.execSQL(
            """
            INSERT INTO toll_entries (id, vehicleId, batchId, batchCode, sourcePdfName, passageTimestamp, dateText, timeText, concessionaire, highway, municipality, amount, isPaid, isReimbursable, isReimbursed, createdAt, updatedAt)
            VALUES (1, 1, 1, 'VEL-202604-001', 'extrato.pdf', 1700100000000, '02/04/2026', '08:15', 'CCR AutoBAn S.A.', 'SP-348', 'Jundiaí', 13.40, 1, 1, 1, 1700600000000, 1700600000000)
            """.trimIndent()
        )

        // Executa MIGRATION_5_6 sobre dados já existentes
        AutovexDatabase.MIGRATION_5_6.migrate(supportDb)

        val batchV6Cursor = supportDb.query("SELECT reportedTotalAmount, reportedTotalLabel, unparsedLinesCount, duplicateWarningsCount, importIssueNotes FROM toll_import_batches WHERE id = 1")
        assertTrue(batchV6Cursor.moveToFirst())
        assertTrue(batchV6Cursor.isNull(0))
        assertTrue(batchV6Cursor.isNull(1))
        assertEquals(0, batchV6Cursor.getInt(2))
        assertEquals(0, batchV6Cursor.getInt(3))
        assertEquals("", batchV6Cursor.getString(4))
        batchV6Cursor.close()

        // Registro já reembolsado antes da v6 preserva reimbursedAt = NULL sem inventar data nem histórico sintético
        val tollCursor = supportDb.query("SELECT concessionaire, amount, isReimbursed, reimbursedAt FROM toll_entries WHERE id = 1")
        assertTrue(tollCursor.moveToFirst())
        assertEquals("CCR AutoBAn S.A.", tollCursor.getString(0))
        assertEquals(13.40, tollCursor.getDouble(1), 0.001)
        assertEquals(1, tollCursor.getInt(2))
        assertTrue(tollCursor.isNull(3))
        tollCursor.close()

        val historyCountCursor = supportDb.query("SELECT COUNT(*) FROM toll_reimbursement_history")
        assertTrue(historyCountCursor.moveToFirst())
        assertEquals(0, historyCountCursor.getInt(0))
        historyCountCursor.close()

        listOf(
            "index_toll_reimbursement_history_vehicleId",
            "index_toll_reimbursement_history_batchId",
            "index_toll_reimbursement_history_tollEntryId",
            "index_toll_reimbursement_history_changedAt"
        ).forEach { idxName ->
            val idxCursor = supportDb.query("SELECT name FROM sqlite_master WHERE type='index' AND name=?", arrayOf(idxName))
            assertTrue("Missing index $idxName", idxCursor.moveToFirst())
            idxCursor.close()
        }

        val finCursor = supportDb.query("SELECT description, amount FROM financial_entries WHERE id = 1")
        assertTrue(finCursor.moveToFirst())
        assertEquals("Seguro Anual", finCursor.getString(0))
        assertEquals(2400.0, finCursor.getDouble(1), 0.001)
        finCursor.close()

        supportDb.close()
        if (dbFile.exists()) dbFile.delete()
    }

    @Test
    fun roomDatabase_v3SeedsSingleVehicleAndFiveUnconfiguredDefaultPlans() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        db.seedInitialData()

        val vehicle = db.vehicleDao().getVehicle()
        assertEquals("Flex", vehicle?.fuelType)
        assertNull(db.fuelDao().getLatestEntry())

        val plans = db.maintenancePlanDao().getAllListSync()
        assertEquals(5, plans.size)
        assertTrue(plans.all { it.criterion == "NONE" && it.nextDueKm == null && it.nextDueDate == null })

        db.close()
    }

    @Test
    fun testMigration8To9To10_preservesLegacyMaintenanceAndTollsAndAllowsManualTollWithoutBatch() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("manual_migration_v8_to_v10.db")
        if (dbFile.exists()) dbFile.delete()

        val sqliteDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS vehicles (id INTEGER PRIMARY KEY NOT NULL, brand TEXT NOT NULL, model TEXT NOT NULL, year INTEGER NOT NULL, plate TEXT NOT NULL, vin TEXT NOT NULL, fuelType TEXT NOT NULL, tankCapacityLiters REAL NOT NULL, initialOdometer REAL NOT NULL, currentOdometer REAL NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
        sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS maintenance_entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, vehicleId INTEGER NOT NULL, timestamp INTEGER NOT NULL, odometer REAL NOT NULL, title TEXT NOT NULL, serviceType TEXT NOT NULL, workshop TEXT NOT NULL, cost REAL NOT NULL, nextDueKm REAL, nextDueDate INTEGER, isCompleted INTEGER NOT NULL, notes TEXT NOT NULL, planId INTEGER, planItemKey TEXT)")
        sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS trip_entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, vehicleId INTEGER NOT NULL, startTimestamp INTEGER NOT NULL, endTimestamp INTEGER, origin TEXT NOT NULL, destination TEXT NOT NULL, startOdometer REAL NOT NULL, endOdometer REAL, purpose TEXT NOT NULL, ratePerKm REAL NOT NULL DEFAULT 0.99, tollCost REAL NOT NULL, isResidence INTEGER NOT NULL DEFAULT 0, notes TEXT NOT NULL)")
        sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS toll_import_batches (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, vehicleId INTEGER NOT NULL, batchCode TEXT NOT NULL, sourceFileName TEXT NOT NULL, sourceFileSha256 TEXT NOT NULL, storedPdfPath TEXT NOT NULL, weekStartMs INTEGER NOT NULL, weekEndMs INTEGER NOT NULL, weekLabel TEXT NOT NULL, pageCount INTEGER NOT NULL, importedAt INTEGER NOT NULL, notes TEXT NOT NULL, reportedTotalAmount REAL, reportedTotalLabel TEXT, unparsedLinesCount INTEGER NOT NULL DEFAULT 0, duplicateWarningsCount INTEGER NOT NULL DEFAULT 0, importIssueNotes TEXT NOT NULL DEFAULT '')")
        sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS toll_entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, vehicleId INTEGER NOT NULL, batchId INTEGER NOT NULL, batchCode TEXT NOT NULL, sourcePdfName TEXT NOT NULL, passageTimestamp INTEGER NOT NULL, dateText TEXT NOT NULL, timeText TEXT NOT NULL, concessionaire TEXT NOT NULL, highway TEXT NOT NULL, municipality TEXT NOT NULL, amount REAL NOT NULL, isPaid INTEGER NOT NULL, isReimbursable INTEGER NOT NULL, isReimbursed INTEGER NOT NULL, reimbursedAt INTEGER, tripId INTEGER, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
        sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS toll_reimbursement_history (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, vehicleId INTEGER NOT NULL, batchId INTEGER NOT NULL, tollEntryId INTEGER NOT NULL, batchCode TEXT NOT NULL, sourcePdfName TEXT NOT NULL, passageDateText TEXT NOT NULL, passageTimeText TEXT NOT NULL, concessionaire TEXT NOT NULL, amount REAL NOT NULL, previousReimbursed INTEGER NOT NULL, newReimbursed INTEGER NOT NULL, operationType TEXT NOT NULL, changedAt INTEGER NOT NULL)")

        sqliteDb.execSQL("INSERT INTO vehicles (id, brand, model, year, plate, vin, fuelType, tankCapacityLiters, initialOdometer, currentOdometer, notes, createdAt, updatedAt) VALUES (1, 'AUTOVEX', 'GT', 2026, 'AVX-810', '', 'Flex', 50.0, 10000.0, 12000.0, '', 0, 0)")
        sqliteDb.execSQL("INSERT INTO maintenance_entries (id, vehicleId, timestamp, odometer, title, serviceType, workshop, cost, nextDueKm, nextDueDate, isCompleted, notes, planId, planItemKey) VALUES (10, 1, 1700000000000, 11000.0, 'Revisão Legada', 'PREVENTIVE', 'Oficina A', 350.0, NULL, NULL, 1, '', NULL, NULL)")
        sqliteDb.execSQL("INSERT INTO toll_import_batches (id, vehicleId, batchCode, sourceFileName, sourceFileSha256, storedPdfPath, weekStartMs, weekEndMs, weekLabel, pageCount, importedAt, notes) VALUES (5, 1, 'VEL-LEG', 'veloe_legado.pdf', 'sha', '', 1700000000000, 1700500000000, 'Semana Legada', 1, 1700500000000, '')")
        sqliteDb.execSQL("INSERT INTO toll_entries (id, vehicleId, batchId, batchCode, sourcePdfName, passageTimestamp, dateText, timeText, concessionaire, highway, municipality, amount, isPaid, isReimbursable, isReimbursed, reimbursedAt, tripId, createdAt, updatedAt) VALUES (50, 1, 5, 'VEL-LEG', 'veloe_legado.pdf', 1700100000000, '01/04/2026', '08:00', 'CCR AutoBAn', 'SP-348', 'Jundiaí', 13.40, 1, 1, 0, NULL, NULL, 1700100000000, 1700100000000)")
        sqliteDb.execSQL("INSERT INTO toll_reimbursement_history (id, vehicleId, batchId, tollEntryId, batchCode, sourcePdfName, passageDateText, passageTimeText, concessionaire, amount, previousReimbursed, newReimbursed, operationType, changedAt) VALUES (70, 1, 5, 50, 'VEL-LEG', 'veloe_legado.pdf', '01/04/2026', '08:00', 'CCR AutoBAn', 13.40, 0, 1, 'INDIVIDUAL', 1700200000000)")
        sqliteDb.close()

        val supportDb = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(10) {
                    override fun onCreate(db: SupportSQLiteDatabase) {}
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        ).writableDatabase

        AutovexDatabase.MIGRATION_8_9.migrate(supportDb)
        AutovexDatabase.MIGRATION_9_10.migrate(supportDb)

        val maintCursor = supportDb.query("SELECT title, isCorrective FROM maintenance_entries WHERE id = 10")
        assertTrue(maintCursor.moveToFirst())
        assertEquals("Revisão Legada", maintCursor.getString(0))
        assertEquals(0, maintCursor.getInt(1))
        maintCursor.close()

        val legacyTollCursor = supportDb.query("SELECT batchId, entryOrigin, plaza, paymentMethod FROM toll_entries WHERE id = 50")
        assertTrue(legacyTollCursor.moveToFirst())
        assertEquals(5L, legacyTollCursor.getLong(0))
        assertEquals("VELOE_IMPORT", legacyTollCursor.getString(1))
        assertEquals("", legacyTollCursor.getString(2))
        assertEquals("", legacyTollCursor.getString(3))
        legacyTollCursor.close()

        // Deve aceitar inserção manual com batchId NULL após migração v10
        supportDb.execSQL(
            """
            INSERT INTO toll_entries (id, vehicleId, batchId, batchCode, sourcePdfName, passageTimestamp, dateText, timeText, concessionaire, highway, municipality, plaza, paymentMethod, entryOrigin, amount, isPaid, isReimbursable, isReimbursed, reimbursedAt, tripId, createdAt, updatedAt)
            VALUES (51, 1, NULL, '', '', 1700200000000, '02/04/2026', '09:30', 'Ecovias', 'SP-160', '', 'Riacho Grande', 'PIX', 'MANUAL', 36.80, 1, 1, 0, NULL, NULL, 1700200000000, 1700200000000)
            """.trimIndent()
        )
        val manualCursor = supportDb.query("SELECT batchId, entryOrigin, plaza, paymentMethod, amount FROM toll_entries WHERE id = 51")
        assertTrue(manualCursor.moveToFirst())
        assertTrue(manualCursor.isNull(0))
        assertEquals("MANUAL", manualCursor.getString(1))
        assertEquals("Riacho Grande", manualCursor.getString(2))
        assertEquals("PIX", manualCursor.getString(3))
        assertEquals(36.80, manualCursor.getDouble(4), 0.001)
        manualCursor.close()

        supportDb.close()
        if (dbFile.exists()) dbFile.delete()
    }
}
