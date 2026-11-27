package com.example.database

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.repository.VehicleRepositoryImpl
import com.example.core.datastore.PreferencesManager
import com.example.domain.model.Vehicle
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class Migration11To12Test {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AutovexDatabase::class.java
    )

    private val createdDbNames = mutableListOf<String>()
    private val createdDirs = mutableListOf<File>()

    @After
    fun tearDown() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        createdDbNames.forEach { runCatching { context.deleteDatabase(it) } }
        createdDirs.forEach { runCatching { it.deleteRecursively() } }
    }

    private fun nextDbName(prefix: String): String {
        val name = "${prefix}_${UUID.randomUUID().toString().take(8)}.db"
        createdDbNames.add(name)
        return name
    }

    private fun seedV11RepresentativeData(
        db: androidx.sqlite.db.SupportSQLiteDatabase,
        t0: Long = 1_770_000_000_000L
    ): Map<String, String> {
        val uuids = mapOf(
            "vehicles" to SyncUuidGenerator.deterministicUuidV5("vehicles", 1L),
            "fuel_entries" to SyncUuidGenerator.deterministicUuidV5("fuel_entries", 10L),
            "financial_entries" to SyncUuidGenerator.deterministicUuidV5("financial_entries", 50L),
            "maintenance_entries" to SyncUuidGenerator.deterministicUuidV5("maintenance_entries", 40L),
            "trip_entries" to SyncUuidGenerator.deterministicUuidV5("trip_entries", 100L),
            "toll_import_batches" to SyncUuidGenerator.deterministicUuidV5("toll_import_batches", 200L),
            "toll_entries" to SyncUuidGenerator.deterministicUuidV5("toll_entries", 301L),
            "revenue_entries" to SyncUuidGenerator.deterministicUuidV5("revenue_entries", 401L),
            "revenue_payments" to SyncUuidGenerator.deterministicUuidV5("revenue_payments", 501L),
            "km_rate_configs" to SyncUuidGenerator.deterministicUuidV5("km_rate_configs", 1L, "initial_default_0.99")
        )

        db.execSQL(
            """
            INSERT INTO vehicles (id, brand, model, year, plate, vin, fuelType, tankCapacityLiters, initialOdometer, currentOdometer, notes, createdAt, updatedAt, syncUuid, deletedAt)
            VALUES (1, 'Hyundai', 'Creta', 2025, 'AVX-1112', 'VIN12', 'Flex', 50.0, 10000.0, 15000.0, 'Veículo principal', $t0, ${t0 + 100}, '${uuids["vehicles"]}', NULL)
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO fuel_entries (id, vehicleId, timestamp, odometer, liters, pricePerLiter, totalPrice, fuelType, gasStation, isFullTank, notes, syncUuid, expenseScope, updatedAt, deletedAt)
            VALUES (10, 1, $t0, 15000.0, 42.0, 5.89, 247.38, 'Gasolina Comum', 'Posto V11', 1, 'Abastecimento', '${uuids["fuel_entries"]}', 'WORK', ${t0 + 50}, NULL)
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO measurement_entries (id, vehicleId, timestamp, odometer, measurementType, componentId, value, unit, status, notes)
            VALUES (20, 1, $t0, 15000.0, 'TIRE_PRESSURE', 'TIRE_FL', 33.0, 'PSI', 'NORMAL', 'Intacto')
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO maintenance_plans (id, vehicleId, itemKey, name, isCustom, criterion, intervalKm, intervalDays, warningKmBefore, warningDaysBefore, lastMaintenanceDate, lastMaintenanceKm, nextDueDate, nextDueKm, lastPaidValue, notes, lastNotifiedAlertKey, createdAt, updatedAt)
            VALUES (30, 1, 'ENGINE_OIL', 'Troca de óleo', 0, 'KM', 10000.0, NULL, 500.0, NULL, $t0, 10000.0, NULL, 20000.0, 350.0, '', NULL, $t0, $t0)
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO maintenance_plans (id, vehicleId, itemKey, name, isCustom, criterion, intervalKm, intervalDays, warningKmBefore, warningDaysBefore, lastMaintenanceDate, lastMaintenanceKm, nextDueDate, nextDueKm, lastPaidValue, notes, lastNotifiedAlertKey, createdAt, updatedAt)
            VALUES (31, 1, 'AIR_FILTER', 'Filtro de ar', 0, 'NONE', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, '', NULL, $t0, $t0)
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO maintenance_entries (id, vehicleId, timestamp, odometer, title, serviceType, workshop, cost, nextDueKm, nextDueDate, isCompleted, notes, planId, planItemKey, isCorrective, syncUuid, expenseScope, updatedAt, deletedAt)
            VALUES (40, 1, $t0, 10000.0, 'Troca de Óleo', 'PREVENTIVE', 'Oficina A', 350.0, 20000.0, NULL, 1, '', 30, 'ENGINE_OIL', 0, '${uuids["maintenance_entries"]}', 'PERSONAL', $t0, NULL)
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO financial_entries (id, vehicleId, timestamp, category, description, amount, isPaid, dueDate, notes, linkedMaintenanceId, syncUuid, expenseScope, updatedAt, deletedAt)
            VALUES (50, 1, $t0, 'MAINTENANCE', 'Manutenção: Troca de Óleo', 350.0, 1, NULL, '', 40, '${uuids["financial_entries"]}', 'PERSONAL', $t0, NULL)
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO alert_records (id, vehicleId, alertKey, category, severity, title, description, recommendation, isResolved, createdAt, resolvedAt, lastNotifiedAt)
            VALUES (60, 1, 'ALERT_V11', 'MAINTENANCE', 'ATTENTION', 'Alerta intacto', 'Desc', 'Rec', 0, $t0, NULL, NULL)
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO trip_entries (id, vehicleId, startTimestamp, endTimestamp, origin, destination, startOdometer, endOdometer, purpose, ratePerKm, tollCost, isResidence, notes, syncUuid, createdAt, updatedAt, deletedAt)
            VALUES (100, 1, $t0, ${t0 + 3_600_000L}, 'Campinas', 'SP', 14900.0, 15000.0, 'TRABALHO', 1.25, 14.20, 0, 'Viagem V11', '${uuids["trip_entries"]}', $t0, ${t0 + 3_600_000L}, NULL)
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO toll_import_batches (id, vehicleId, batchCode, sourceFileName, sourceFileSha256, storedPdfPath, weekStartMs, weekEndMs, weekLabel, pageCount, importedAt, notes, reportedTotalAmount, reportedTotalLabel, unparsedLinesCount, duplicateWarningsCount, importIssueNotes, syncUuid, updatedAt, deletedAt)
            VALUES (200, 1, 'VEL-V11-01', 'vel.pdf', 'sha_vel', '', $t0, ${t0 + 604_800_000L}, 'Sem V11', 1, $t0, '', 14.20, 'Total', 0, 0, '', '${uuids["toll_import_batches"]}', $t0, NULL)
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO toll_entries (id, vehicleId, batchId, batchCode, sourcePdfName, passageTimestamp, dateText, timeText, concessionaire, highway, municipality, amount, isPaid, isReimbursable, isReimbursed, reimbursedAt, tripId, createdAt, updatedAt, plaza, paymentMethod, entryOrigin, syncUuid, dedupKey, associationStatus, deletedAt)
            VALUES (301, 1, 200, 'VEL-V11-01', 'vel.pdf', ${t0 + 1000L}, '10/01/2026', '08:00', 'CCR', 'SP-348', 'Jundiaí', 14.20, 1, 1, 1, ${t0 + 2000L}, 100, $t0, ${t0 + 2000L}, 'Campo Limpo', 'VELOE', 'VELOE_IMPORT', '${uuids["toll_entries"]}', '${"a".repeat(64)}', 'ASSOCIATED', NULL)
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO toll_reimbursement_history (id, vehicleId, batchId, tollEntryId, batchCode, sourcePdfName, passageDateText, passageTimeText, concessionaire, amount, previousReimbursed, newReimbursed, operationType, changedAt)
            VALUES (350, 1, 200, 301, 'VEL-V11-01', 'vel.pdf', '10/01/2026', '08:00', 'CCR', 14.20, 0, 1, 'INDIVIDUAL', ${t0 + 7_000L})
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO toll_reimbursement_history (id, vehicleId, batchId, tollEntryId, batchCode, sourcePdfName, passageDateText, passageTimeText, concessionaire, amount, previousReimbursed, newReimbursed, operationType, changedAt)
            VALUES (351, 1, NULL, 301, 'VEL-V11-01', 'vel.pdf', '10/01/2026', '08:00', 'CCR', 14.20, 1, 0, 'REVERT', ${t0 + 9_000L})
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO revenue_entries (id, vehicleId, category, description, totalAmount, receivedAmount, status, referenceDate, payer, notes, tripId, createdAt, updatedAt, syncUuid, requestedAt, requestedAmount, requestBatchCode, deletedAt)
            VALUES (401, 1, 'KM_REIMBURSEMENT', 'Reembolso V11', 125.0, 50.0, 'PARCIALMENTE_RECEBIDA', $t0, 'Empresa', '', 100, $t0, $t0, '${uuids["revenue_entries"]}', NULL, NULL, NULL, NULL)
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO revenue_payments (id, revenueId, amount, paymentDate, notes, syncUuid, createdAt, updatedAt, deletedAt)
            VALUES (501, 401, 50.0, ${t0 + 5000L}, 'Adiantamento', '${uuids["revenue_payments"]}', ${t0 + 5000L}, ${t0 + 5000L}, NULL)
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO km_rate_configs (id, vehicleId, syncUuid, ratePerKm, effectiveFrom, effectiveTo, notes, createdAt, updatedAt, deletedAt)
            VALUES (1, 1, '${uuids["km_rate_configs"]}', 0.99, 0, NULL, 'Seed', $t0, $t0, NULL)
            """.trimIndent()
        )

        return uuids
    }

    @Test
    fun migrate11To12_withMigrationTestHelper_preservesHistoricalUuidsBackfillsPlansAndHistoryCreatesAdxTablesAndPassesIntegrity() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = nextDbName("mig_11_12_full")
        val t0 = 1_770_000_000_000L

        val historicalUuids: Map<String, String>
        helper.createDatabase(dbName, 11).apply {
            historicalUuids = seedV11RepresentativeData(this, t0)
            close()
        }

        val dbV12 = helper.runMigrationsAndValidate(
            dbName,
            12,
            true,
            AutovexDatabase.MIGRATION_11_12
        )

        dbV12.query("PRAGMA integrity_check").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("ok", c.getString(0).lowercase())
        }
        dbV12.query("PRAGMA foreign_key_check").use { c ->
            assertEquals("Zero violações de FK esperadas após v11->v12", 0, c.count)
        }

        // Todas as 10 entidades já sincronizadas na v11 preservam syncUuid byte a byte e recebem HISTORICAL_UNVERIFIED_ORIGIN
        val globalUuids = mutableSetOf<String>()
        historicalUuids.forEach { (tableName, expectedUuid) ->
            dbV12.query("SELECT syncUuid, syncUuidStrategy FROM `$tableName`").use { c ->
                assertTrue("Registro ausente em $tableName", c.moveToFirst())
                assertEquals("syncUuid alterado em $tableName", expectedUuid, c.getString(0))
                assertEquals(SyncUuidStrategy.HISTORICAL_UNVERIFIED_ORIGIN, c.getString(1))
                assertTrue("Colisão encontrada para $expectedUuid", globalUuids.add(expectedUuid))
            }
        }

        // maintenance_plans recebe UUID v4 + MIGRATION_ASSIGNED_V4 + UNIQUE INDEX
        dbV12.query("SELECT id, syncUuid, syncUuidStrategy, deletedAt FROM maintenance_plans ORDER BY id ASC").use { c ->
            assertEquals(2, c.count)
            while (c.moveToNext()) {
                val uuid = c.getString(1)
                assertTrue("maintenance_plans uuid inválido: $uuid", SyncUuidGenerator.isValidUuidV4(uuid))
                assertEquals(SyncUuidStrategy.MIGRATION_ASSIGNED_V4, c.getString(2))
                assertTrue(c.isNull(3))
                assertTrue("Colisão em maintenance_plans: $uuid", globalUuids.add(uuid))
            }
        }

        // toll_reimbursement_history recebe UUID v4 + MIGRATION_ASSIGNED_V4 + updatedAt = changedAt + deletedAt NULL
        dbV12.query("SELECT id, syncUuid, syncUuidStrategy, changedAt, updatedAt, deletedAt FROM toll_reimbursement_history ORDER BY id ASC").use { c ->
            assertEquals(2, c.count)
            while (c.moveToNext()) {
                val uuid = c.getString(1)
                assertTrue("toll_reimbursement_history uuid inválido: $uuid", SyncUuidGenerator.isValidUuidV4(uuid))
                assertEquals(SyncUuidStrategy.MIGRATION_ASSIGNED_V4, c.getString(2))
                assertEquals(c.getLong(3), c.getLong(4))
                assertTrue(c.isNull(5))
                assertTrue("Colisão em toll_reimbursement_history: $uuid", globalUuids.add(uuid))
            }
        }

        // Verifica índices únicos de syncUuid em ambas tabelas novas
        listOf("maintenance_plans", "toll_reimbursement_history").forEach { table ->
            var uniqueIdxFound = false
            dbV12.query("PRAGMA index_list(`$table`)").use { c ->
                val nameCol = c.getColumnIndexOrThrow("name")
                val uniqueCol = c.getColumnIndexOrThrow("unique")
                while (c.moveToNext()) {
                    if (c.getString(nameCol) == "index_${table}_syncUuid") {
                        uniqueIdxFound = c.getInt(uniqueCol) == 1
                    }
                }
            }
            assertTrue("UNIQUE INDEX ausente em $table.syncUuid", uniqueIdxFound)
        }

        // measurement_entries e alert_records 100% intactas (sem syncUuid/syncUuidStrategy/deletedAt)
        listOf("measurement_entries", "alert_records").forEach { untouched ->
            val cols = mutableSetOf<String>()
            dbV12.query("PRAGMA table_info(`$untouched`)").use { c ->
                val idx = c.getColumnIndexOrThrow("name")
                while (c.moveToNext()) cols.add(c.getString(idx))
            }
            assertFalse("$untouched não pode conter syncUuid", cols.contains("syncUuid"))
            assertFalse("$untouched não pode conter syncUuidStrategy", cols.contains("syncUuidStrategy"))
            assertFalse("$untouched não pode conter deletedAt", cols.contains("deletedAt"))
        }

        // Verifica as 6 novas tabelas ADX, singleton adx_cursor_state e zero outbox sintético
        dbV12.query("SELECT id, deviceInstanceUuid, syncEpochUuid, lastConfirmedChangeSeq, lastExportedChangeSeq, lastFullExportAt, lastIncrementalExportAt, lastReceiptAt FROM adx_cursor_state").use { c ->
            assertEquals(1, c.count)
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
            val devUuid = c.getString(1)
            val epochUuid = c.getString(2)
            assertTrue(SyncUuidGenerator.isValidUuidV4(devUuid))
            assertTrue(SyncUuidGenerator.isValidUuidV4(epochUuid))
            assertNotEquals(devUuid, epochUuid)
            assertEquals(0L, c.getLong(3))
            assertEquals(0L, c.getLong(4))
            assertTrue(c.isNull(5))
            assertTrue(c.isNull(6))
            assertTrue(c.isNull(7))
        }
        listOf("adx_tx_log", "adx_outbox_items", "adx_tombstones", "adx_packages", "adx_consumed_receipts", "adx_pairing_keys").forEach { adxTable ->
            dbV12.query("SELECT COUNT(*) FROM `$adxTable`").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Nenhum item sintético permitido em $adxTable na migração", 0, c.getInt(0))
            }
        }
        dbV12.close()

        // Reabre via Room runtime v12 e valida leitura pelos DAOs + edição de veículo preservando estratégia
        val roomDb = Room.databaseBuilder(context, AutovexDatabase::class.java, dbName)
            .addMigrations(AutovexDatabase.MIGRATION_11_12)
            .allowMainThreadQueries()
            .build()
        try {
            val vehicleRepo = VehicleRepositoryImpl(roomDb, PreferencesManager(context))
            val existingVehicle = vehicleRepo.getVehicle()!!
            assertEquals(historicalUuids["vehicles"], existingVehicle.syncUuid)
            assertEquals(SyncUuidStrategy.HISTORICAL_UNVERIFIED_ORIGIN, existingVehicle.syncUuidStrategy)

            vehicleRepo.saveVehicle(
                Vehicle(
                    id = existingVehicle.id,
                    brand = existingVehicle.brand,
                    model = existingVehicle.model,
                    year = existingVehicle.year,
                    plate = "UPD-1212",
                    vin = existingVehicle.vin,
                    fuelType = existingVehicle.fuelType,
                    tankCapacityLiters = existingVehicle.tankCapacityLiters,
                    initialOdometer = existingVehicle.initialOdometer,
                    currentOdometer = existingVehicle.currentOdometer,
                    notes = existingVehicle.notes
                )
            )
            val updatedVehicleEntity = roomDb.vehicleDao().getVehicle()!!
            assertEquals("UPD-1212", updatedVehicleEntity.plate)
            assertEquals(historicalUuids["vehicles"], updatedVehicleEntity.syncUuid)
            assertEquals(SyncUuidStrategy.HISTORICAL_UNVERIFIED_ORIGIN, updatedVehicleEntity.syncUuidStrategy)

            assertEquals(1, roomDb.measurementDao().getAllListSync().size)
            assertEquals(1, roomDb.alertDao().getAllListSync().size)
            assertNotNull(roomDb.adxDao().getCursorState())
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun migrate11To12_retriesOnUuidCollisionAndRollsBackTransactionAtomicallyOnPersistentFailure() = runBlocking {
        val dbNameRetry = nextDbName("mig_11_12_retry")
        val historicalUuids: Map<String, String>
        helper.createDatabase(dbNameRetry, 11).apply {
            historicalUuids = seedV11RepresentativeData(this)
            close()
        }

        val freshV4a = SyncUuidGenerator.newUuid()
        val freshV4b = SyncUuidGenerator.newUuid()
        val freshV4c = SyncUuidGenerator.newUuid()
        val freshV4d = SyncUuidGenerator.newUuid()
        val freshV4e = SyncUuidGenerator.newUuid()
        val freshV4f = SyncUuidGenerator.newUuid()
        // Primeiro retorna uma colisão explícita contra `vehicles`, depois valores únicos v4 válidos
        val scriptedSupply = ArrayDeque(
            listOf(
                historicalUuids.getValue("vehicles"),
                freshV4a,
                freshV4b,
                freshV4a, // colisão intra-migração com maintenance_plans!
                freshV4c,
                freshV4d,
                freshV4e,
                freshV4f
            )
        )

        // Executa via MigrationTestHelper custom Migration que injeta uuidSupplier com colisão
        val collisionRecoverMigration = object : androidx.room.migration.Migration(11, 12) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                AutovexDatabase.migrate11To12(db) {
                    if (scriptedSupply.isNotEmpty()) scriptedSupply.removeFirst() else SyncUuidGenerator.newUuid()
                }
            }
        }
        val migratedDb = helper.runMigrationsAndValidate(dbNameRetry, 12, true, collisionRecoverMigration)
        migratedDb.query("SELECT syncUuid FROM maintenance_plans ORDER BY id ASC").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(freshV4a, c.getString(0))
            assertTrue(c.moveToNext())
            assertEquals(freshV4b, c.getString(0))
        }
        migratedDb.query("SELECT syncUuid FROM toll_reimbursement_history ORDER BY id ASC").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(freshV4c, c.getString(0))
            assertTrue(c.moveToNext())
            assertEquals(freshV4d, c.getString(0))
        }
        migratedDb.close()

        // Caso 2: colisão persistente estoura maxAttempts e faz rollback transacional completo (banco fica intacto na v11)
        val dbNameRollback = nextDbName("mig_11_12_rollback")
        val rollbackUuids: Map<String, String>
        helper.createDatabase(dbNameRollback, 11).apply {
            rollbackUuids = seedV11RepresentativeData(this)
            close()
        }
        val alwaysCollidingUuid = rollbackUuids.getValue("vehicles")
        val failingMigration = object : androidx.room.migration.Migration(11, 12) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                AutovexDatabase.migrate11To12(db) { alwaysCollidingUuid }
            }
        }
        var threw = false
        try {
            helper.runMigrationsAndValidate(dbNameRollback, 12, true, failingMigration)
            fail("Colisão persistente de UUID deveria falhar e realizar rollback")
        } catch (_: Exception) {
            threw = true
        }
        assertTrue(threw)

        // Confirma rollback atômico na v11 sem colunas parciais deixadas para trás
        val rollbackPath = ApplicationProvider.getApplicationContext<Context>().getDatabasePath(dbNameRollback).absolutePath
        SQLiteDatabase.openDatabase(rollbackPath, null, SQLiteDatabase.OPEN_READONLY).use { sqliteDb ->
            sqliteDb.rawQuery("PRAGMA user_version", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(11, c.getInt(0))
            }
            val planCols = mutableSetOf<String>()
            sqliteDb.rawQuery("PRAGMA table_info('maintenance_plans')", null).use { c ->
                val idx = c.getColumnIndexOrThrow("name")
                while (c.moveToNext()) planCols.add(c.getString(idx))
            }
            assertFalse("Rollback deve remover coluna syncUuid parcial", planCols.contains("syncUuid"))
            sqliteDb.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name='adx_cursor_state'", null).use { c ->
                assertEquals("Rollback não deve deixar tabelas adx_* criadas", 0, c.count)
            }
        }
    }

    @Test
    fun openOrMigrateDatabase_createsWalSafeV11BackupBeforeUpgradingToV12AndBlocksUpgradeWhenBackupFails() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Cenário A: backup falha (diretório inválido como arquivo regular) -> bloqueia upgrade antes de abrir Room
        val blockedDbName = nextDbName("premig_v11_blocked")
        val historicalUuids: Map<String, String>
        helper.createDatabase(blockedDbName, 11).apply {
            historicalUuids = seedV11RepresentativeData(this)
            close()
        }

        val regularFileNotDir = File(context.cacheDir, "blocking_dir_${UUID.randomUUID()}.lock").apply {
            writeText("not a directory")
        }
        try {
            var blocked = false
            try {
                AutovexDatabase.openOrMigrateDatabase(
                    context = context,
                    databaseName = blockedDbName,
                    backupDirOverride = regularFileNotDir,
                    allowMainThreadQueries = true
                )
            } catch (_: IllegalStateException) {
                blocked = true
            }
            assertTrue("Falha do backup pré-migração deve bloquear início da migração v11->v12", blocked)

            // Banco em disco continua intocado na Room v11
            SQLiteDatabase.openDatabase(
                context.getDatabasePath(blockedDbName).absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY
            ).use { db ->
                db.rawQuery("PRAGMA user_version", null).use { c ->
                    assertTrue(c.moveToFirst())
                    assertEquals(11, c.getInt(0))
                }
                db.rawQuery("SELECT syncUuid FROM vehicles WHERE id = 1", null).use { c ->
                    assertTrue(c.moveToFirst())
                    assertEquals(historicalUuids["vehicles"], c.getString(0))
                }
            }
        } finally {
            regularFileNotDir.delete()
        }

        // Cenário B: backup WAL-safe bem-sucedido desbloqueia abertura e upgrade v11 -> v12 preservando dados do WAL
        val allowedDbName = nextDbName("premig_v11_allowed")
        val backupDir = File(context.cacheDir, "premig_v11_dir_${UUID.randomUUID().toString().take(8)}")
        createdDirs.add(backupDir)

        helper.createDatabase(allowedDbName, 11).apply {
            seedV11RepresentativeData(this)
            close()
        }
        // Abre em WAL com autocheckpoint desativado para deixar inserção v11 pendente no -wal
        val allowedPath = context.getDatabasePath(allowedDbName).absolutePath
        SQLiteDatabase.openDatabase(allowedPath, null, SQLiteDatabase.OPEN_READWRITE).use { raw ->
            raw.enableWriteAheadLogging()
            raw.rawQuery("PRAGMA wal_autocheckpoint = 0", null).use { it.moveToFirst() }
            raw.execSQL(
                """
                INSERT INTO fuel_entries (id, vehicleId, timestamp, odometer, liters, pricePerLiter, totalPrice, fuelType, gasStation, isFullTank, notes, syncUuid, expenseScope, updatedAt, deletedAt)
                VALUES (11, 1, 1770005000000, 15200.0, 30.0, 6.0, 180.0, 'Etanol', 'Posto WAL', 0, '', '${SyncUuidGenerator.deterministicUuidV5("fuel_entries", 11L)}', 'PERSONAL', 1770005000000, NULL)
                """.trimIndent()
            )
            // Fecha via release sem checkpoint manual ou checa snapshot antes do close:
        }

        val upgradedDb = AutovexDatabase.openOrMigrateDatabase(
            context = context,
            databaseName = allowedDbName,
            backupDirOverride = backupDir,
            allowMainThreadQueries = true
        )
        try {
            // Força abertura real para disparar MIGRATION_11_12
            val fuels = upgradedDb.fuelDao().getAllEntriesListSync()
            assertEquals(2, fuels.size)
            assertEquals(1, upgradedDb.adxDao().getCursorState()?.id)
        } finally {
            upgradedDb.close()
        }

        val backups = PreMigrationDatabaseBackup.listPreMigrationBackups(context, backupDirOverride = backupDir)
        assertEquals(1, backups.size)
        val validation = PreMigrationDatabaseBackup.validateBackup(
            backups.single().backupFile,
            backups.single().manifestFile
        )
        assertTrue(validation.isValid)
        val snapshotManifest = validation.manifest!!
        assertEquals(11, snapshotManifest.roomVersion)
        assertEquals("ok", snapshotManifest.sqliteIntegrityCheckResult)
        assertEquals("ok", snapshotManifest.foreignKeyCheckResult)
        assertEquals(2, snapshotManifest.recordCounts["fuel_entries"])
    }

    @Test
    fun exportedRoomV12Schema_existsAndPreservesFrozenV10AndV11SchemasAndUntouchedTables() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val rawV10 = context.assets.open("com.example.database.AutovexDatabase/10.json").bufferedReader().use { it.readText() }
        val rawV11 = context.assets.open("com.example.database.AutovexDatabase/11.json").bufferedReader().use { it.readText() }
        val rawV12 = context.assets.open("com.example.database.AutovexDatabase/12.json").bufferedReader().use { it.readText() }

        assertEquals("647c14e672159edfab3559f255fcff17", JSONObject(rawV10).getJSONObject("database").getString("identityHash"))
        assertEquals("b094dcb3cf02ef8407777c6932cae577", JSONObject(rawV11).getJSONObject("database").getString("identityHash"))

        val dbV11 = JSONObject(rawV11).getJSONObject("database")
        val dbV12 = JSONObject(rawV12).getJSONObject("database")
        assertEquals(12, dbV12.getInt("version"))

        val v11EntitiesByName = buildMap {
            val arr = dbV11.getJSONArray("entities")
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                put(obj.getString("tableName"), obj.toString())
            }
        }
        val v12EntitiesByName = buildMap {
            val arr = dbV12.getJSONArray("entities")
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                put(obj.getString("tableName"), obj.toString())
            }
        }

        assertEquals(21, v12EntitiesByName.size)
        listOf(
            "adx_tx_log",
            "adx_outbox_items",
            "adx_tombstones",
            "adx_cursor_state",
            "adx_packages",
            "adx_consumed_receipts",
            "adx_pairing_keys"
        ).forEach { adxTable ->
            assertTrue("Tabela ADX ausente em 12.json: $adxTable", v12EntitiesByName.containsKey(adxTable))
        }

        assertEquals(v11EntitiesByName["measurement_entries"], v12EntitiesByName["measurement_entries"])
        assertEquals(v11EntitiesByName["alert_records"], v12EntitiesByName["alert_records"])
    }
}
