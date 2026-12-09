package com.example.database

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.backup.BackupManager
import com.example.core.datastore.PreferencesManager
import com.example.database.entity.AlertRecordEntity
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.KmRateConfigEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.MeasurementEntity
import com.example.database.entity.RevenueEntryEntity
import com.example.database.entity.RevenuePaymentEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.database.entity.TollReimbursementHistoryEntity
import com.example.database.entity.TripEntryEntity
import com.example.database.entity.VehicleEntity
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class PreMigrationDatabaseBackupTest {

    private lateinit var context: Context
    private lateinit var dbName: String
    private lateinit var database: AutovexDatabase
    private lateinit var backupDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbName = "autovex_premig_test_${UUID.randomUUID().toString().take(8)}.db"
        backupDir = File(context.filesDir, PreMigrationDatabaseBackup.BACKUP_DIR_NAME)
        if (backupDir.exists()) backupDir.deleteRecursively()

        database = Room.databaseBuilder(context, AutovexDatabase::class.java, dbName)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        runCatching { database.close() }
        runCatching { context.deleteDatabase(dbName) }
        runCatching { backupDir.deleteRecursively() }
    }

    private suspend fun seedRepresentativeData() {
        val now = 1_760_000_000_000L
        database.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L,
                brand = "Hyundai",
                model = "Creta",
                year = 2024,
                plate = "AVX-2026",
                initialOdometer = 10000.0,
                currentOdometer = 12500.0,
                createdAt = now,
                updatedAt = now
            )
        )
        database.fuelDao().insert(
            FuelEntryEntity(
                id = 1L,
                vehicleId = 1L,
                timestamp = now,
                odometer = 12000.0,
                liters = 42.5,
                pricePerLiter = 5.89,
                totalPrice = 250.33,
                fuelType = "Gasolina Comum",
                isFullTank = true
            )
        )
        database.measurementDao().insert(
            MeasurementEntity(
                id = 1L,
                vehicleId = 1L,
                timestamp = now,
                odometer = 12000.0,
                measurementType = "TIRE_PRESSURE",
                componentId = "TIRE_FL",
                value = 33.0,
                unit = "PSI",
                status = "NORMAL"
            )
        )
        database.maintenancePlanDao().insert(
            MaintenancePlanEntity(
                id = 1L,
                vehicleId = 1L,
                itemKey = "ENGINE_OIL",
                name = "Óleo do Motor",
                criterion = "KM",
                intervalKm = 10000.0,
                createdAt = now,
                updatedAt = now
            )
        )
        val maintId = database.maintenanceDao().insert(
            MaintenanceEntryEntity(
                id = 1L,
                vehicleId = 1L,
                timestamp = now,
                odometer = 12100.0,
                title = "Troca de Óleo",
                serviceType = "PREVENTIVE",
                cost = 320.0,
                planId = 1L,
                planItemKey = "ENGINE_OIL"
            )
        )
        database.financialDao().insert(
            FinancialEntryEntity(
                id = 1L,
                vehicleId = 1L,
                timestamp = now,
                category = "MAINTENANCE",
                description = "Manutenção: Troca de Óleo",
                amount = 320.0,
                linkedMaintenanceId = maintId
            )
        )
        val tripId = database.tripDao().insert(
            TripEntryEntity(
                id = 1L,
                vehicleId = 1L,
                startTimestamp = now,
                endTimestamp = now + 3_600_000L,
                origin = "Campinas",
                destination = "São Paulo",
                startOdometer = 12100.0,
                endOdometer = 12200.0,
                purpose = "TRABALHO",
                ratePerKm = 0.99
            )
        )
        database.alertDao().insert(
            AlertRecordEntity(
                id = 1L,
                vehicleId = 1L,
                alertKey = "TEST_ALERT_1",
                category = "MAINTENANCE",
                severity = "ATTENTION",
                title = "Revisão Próxima",
                description = "Faltam 500 km",
                recommendation = "Agendar oficina",
                createdAt = now
            )
        )
        val batchId = database.tollDao().insertBatch(
            TollImportBatchEntity(
                id = 1L,
                vehicleId = 1L,
                batchCode = "VELOE-2026-W01",
                sourceFileName = "extrato_w01.pdf",
                sourceFileSha256 = "abc123",
                weekStartMs = now,
                weekEndMs = now + 86_400_000L,
                weekLabel = "Sem. 01",
                importedAt = now
            )
        )
        val tollId = database.tollDao().insertEntry(
            TollEntryEntity(
                id = 1L,
                vehicleId = 1L,
                batchId = batchId,
                batchCode = "VELOE-2026-W01",
                sourcePdfName = "extrato_w01.pdf",
                passageTimestamp = now + 1_800_000L,
                dateText = "10/10/2025",
                timeText = "10:30",
                concessionaire = "CCR AutoBAn",
                highway = "SP-348",
                municipality = "Jundiaí",
                amount = 14.20,
                tripId = tripId,
                createdAt = now,
                updatedAt = now
            )
        )
        database.tollDao().insertReimbursementHistory(
            TollReimbursementHistoryEntity(
                id = 1L,
                vehicleId = 1L,
                batchId = batchId,
                tollEntryId = tollId,
                batchCode = "VELOE-2026-W01",
                sourcePdfName = "extrato_w01.pdf",
                passageDateText = "10/10/2025",
                passageTimeText = "10:30",
                concessionaire = "CCR AutoBAn",
                amount = 14.20,
                previousReimbursed = false,
                newReimbursed = true,
                operationType = "INDIVIDUAL",
                changedAt = now + 7_200_000L
            )
        )
        val revId = database.revenueDao().insertRevenue(
            RevenueEntryEntity(
                id = 1L,
                vehicleId = 1L,
                category = "KM_REIMBURSEMENT",
                description = "Reembolso KM Campinas -> SP",
                totalAmount = 99.0,
                receivedAmount = 50.0,
                status = "PARCIALMENTE_RECEBIDA",
                referenceDate = now,
                tripId = tripId,
                createdAt = now,
                updatedAt = now
            )
        )
        database.revenueDao().insertPayment(
            RevenuePaymentEntity(
                id = 1L,
                revenueId = revId,
                amount = 50.0,
                paymentDate = now + 10_000L,
                notes = "Parcial 1"
            )
        )
        database.kmRateConfigDao().insert(
            KmRateConfigEntity(
                id = 1L,
                vehicleId = 1L,
                ratePerKm = 0.99,
                effectiveFrom = 0L,
                effectiveTo = null,
                notes = "Seed v11",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    private fun sha256OfBytes(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    // 1, 3, 4, 5, 6: Geração de backup binário, manifesto completo, SHA-256 real sobre bytes do .db,
    // recordCounts exatos do snapshot e PRAGMA integrity_check / foreign_key_check
    @Test
    fun createConsistentBackup_generatesValidBinarySnapshotWithCompleteManifestExactSha256AndCounts() = runBlocking {
        seedRepresentativeData()

        val result = PreMigrationDatabaseBackup.createConsistentBackup(
            context = context,
            database = database,
            appVersion = "2.0"
        )
        assertTrue("Backup binário deveria ter sucesso: ${result.exceptionOrNull()}", result.isSuccess)
        val created = result.getOrThrow()

        // Diretório obrigatório filesDir/autovex_premigration_backups/
        assertEquals(backupDir.absolutePath, created.backupFile.parentFile?.absolutePath)
        assertTrue(created.backupFile.exists() && created.backupFile.length() > 0L)
        assertTrue(created.manifestFile.exists() && created.manifestFile.length() > 0L)
        assertTrue(created.validation.isValid)

        // Verifica todos os 10 campos obrigatórios no JSON salvo em disco
        val manifestJson = JSONObject(created.manifestFile.readText(Charsets.UTF_8))
        val requiredFields = listOf(
            "backupId",
            "createdAt",
            "roomVersion",
            "databaseFileName",
            "databaseSizeBytes",
            "integritySha256",
            "recordCounts",
            "appVersion",
            "sqliteIntegrityCheckResult",
            "foreignKeyCheckResult"
        )
        requiredFields.forEach { field ->
            assertTrue("Campo obrigatório ausente no manifesto: $field", manifestJson.has(field))
        }

        // SHA-256 deve corresponder exatamente aos bytes reais do arquivo .db finalizado
        val expectedSha256 = sha256OfBytes(created.backupFile.readBytes())
        assertEquals(expectedSha256, created.manifest.integritySha256)
        assertEquals(expectedSha256, manifestJson.getString("integritySha256"))
        assertEquals(64, expectedSha256.length)

        // Tamanho real, versão Room v14, appVersion e checks SQLite
        assertEquals(created.backupFile.length(), created.manifest.databaseSizeBytes)
        assertEquals(created.backupFile.name, created.manifest.databaseFileName)
        assertEquals(14, created.manifest.roomVersion)
        assertEquals("2.0", created.manifest.appVersion)
        assertEquals("ok", created.manifest.sqliteIntegrityCheckResult)
        assertEquals("ok", created.manifest.foreignKeyCheckResult)

        // Contagem exata das 20 tabelas do Room v14 lidas do próprio snapshot
        val expectedTables = mapOf(
            "vehicles" to 1,
            "fuel_entries" to 1,
            "measurement_entries" to 1,
            "financial_entries" to 1,
            "maintenance_entries" to 1,
            "maintenance_plans" to 1,
            "trip_entries" to 1,
            "alert_records" to 1,
            "toll_import_batches" to 1,
            "toll_entries" to 1,
            "toll_reimbursement_history" to 1,
            "revenue_entries" to 1,
            "revenue_payments" to 1,
            "km_rate_configs" to 1,
            "adx_tx_log" to 0,
            "adx_outbox_items" to 0,
            "adx_tombstones" to 0,
            "adx_cursor_state" to 0,
            "adx_packages" to 0,
            "adx_consumed_receipts" to 0,
            "adx_pairing_keys" to 0
        )
        assertEquals(expectedTables.toSortedMap(), created.manifest.recordCounts)
        assertEquals(expectedTables.toSortedMap(), created.validation.actualRecordCounts)
    }

    // 2: Consistência SQLite com WAL ativo e transações pendentes no arquivo -wal (sem fechar banco ativo)
    @Test
    fun createConsistentBackup_withActiveUncheckpointedWalTransactions_capturesAllCommittedRowsWithoutInterruptingActiveDb() = runBlocking {
        seedRepresentativeData()

        // Desabilita autocheckpoint para forçar transações novas a permanecerem apenas no arquivo -wal
        val writableDb = database.openHelper.writableDatabase
        writableDb.query("PRAGMA journal_mode").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("wal", cursor.getString(0).lowercase())
        }
        writableDb.query("PRAGMA wal_autocheckpoint = 0").use { it.moveToFirst() }

        // Insere 3 abastecimentos adicionais que ficarão exclusivamente no WAL não checkpointado
        val baseTs = 1_760_100_000_000L
        for (i in 1..3) {
            database.fuelDao().insert(
                FuelEntryEntity(
                    vehicleId = 1L,
                    timestamp = baseTs + i * 60_000L,
                    odometer = 12500.0 + i * 100.0,
                    liters = 30.0 + i,
                    pricePerLiter = 5.99,
                    totalPrice = (30.0 + i) * 5.99,
                    fuelType = "Etanol",
                    isFullTank = true
                )
            )
        }

        val walFile = File("${context.getDatabasePath(dbName).absolutePath}-wal")
        assertTrue("Arquivo -wal deve existir e conter frames pendentes antes do backup", walFile.exists() && walFile.length() > 0L)

        // Executa backup enquanto o banco permanece aberto e em uso (sem fechar Room!)
        val result = PreMigrationDatabaseBackup.createConsistentBackup(context, database)
        assertTrue("Backup em WAL falhou: ${result.exceptionOrNull()}", result.isSuccess)
        val created = result.getOrThrow()

        // Snapshot deve conter os 4 abastecimentos (1 inicial + 3 que estavam apenas no -wal)
        assertEquals(4, created.manifest.recordCounts["fuel_entries"])
        assertEquals("ok", created.manifest.sqliteIntegrityCheckResult)
        assertEquals("ok", created.manifest.foreignKeyCheckResult)

        // Confirma leitura direta independente no snapshot (sem nenhum arquivo -wal ao lado do backup!)
        assertFalse(File("${created.backupFile.absolutePath}-wal").exists())
        SQLiteDatabase.openDatabase(created.backupFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { snapDb ->
            snapDb.rawQuery("SELECT COUNT(*) FROM fuel_entries", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(4, c.getInt(0))
            }
        }

        // Banco ativo continua 100% operacional após o backup
        database.fuelDao().insert(
            FuelEntryEntity(
                vehicleId = 1L,
                timestamp = baseTs + 999_000L,
                odometer = 13500.0,
                liters = 25.0,
                pricePerLiter = 6.0,
                totalPrice = 150.0,
                fuelType = "Gasolina Comum"
            )
        )
        assertEquals(5, database.fuelDao().getAllEntriesListSync().size)
    }

    // 7: Detecção de violação de integridade referencial (PRAGMA foreign_key_check)
    @Test
    fun validateBackup_detectsForeignKeyViolationInSnapshot() = runBlocking {
        seedRepresentativeData()
        val created = PreMigrationDatabaseBackup.createConsistentBackup(context, database).getOrThrow()

        // Cria cópia contaminada inserindo uma viagem órfã (vehicleId = 999 inexistente) com FK desligada
        val orphanDbFile = File(backupDir, "autovex_v10_orphan_fk_test.db")
        created.backupFile.copyTo(orphanDbFile, overwrite = true)
        SQLiteDatabase.openDatabase(orphanDbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("PRAGMA foreign_keys = OFF")
            db.execSQL(
                """
                INSERT INTO trip_entries (
                    vehicleId, startTimestamp, endTimestamp, origin, destination,
                    startOdometer, endOdometer, purpose, ratePerKm, tollCost, isResidence, notes
                ) VALUES (999, 1760000000000, 1760003600000, 'A', 'B', 100.0, 120.0, 'TRABALHO', 0.99, 0.0, 0, 'orphan')
                """.trimIndent()
            )
        }

        // Atualiza manifesto apontando para o arquivo contaminado (mesmo com SHA-256 "correto" e tamanho real)
        val orphanSha = PreMigrationDatabaseBackup.computeFileSha256(orphanDbFile)
        val orphanManifestFile = PreMigrationDatabaseBackup.resolveManifestFile(orphanDbFile)
        val updatedCounts = created.manifest.recordCounts.toMutableMap().apply {
            this["trip_entries"] = 2
        }
        val fakeManifest = created.manifest.copy(
            databaseFileName = orphanDbFile.name,
            databaseSizeBytes = orphanDbFile.length(),
            integritySha256 = orphanSha,
            recordCounts = updatedCounts
        )
        orphanManifestFile.writeText(fakeManifest.toJsonObject().toString(2), Charsets.UTF_8)

        val validation = PreMigrationDatabaseBackup.validateBackup(orphanDbFile, orphanManifestFile)
        assertFalse("Snapshot com violação de FK deve ser marcado como inválido", validation.isValid)
        assertEquals(1, validation.actualForeignKeyViolations)
        assertTrue(
            "Motivo de falha deve mencionar foreign_key_check: ${validation.failureReasons}",
            validation.failureReasons.any { it.contains("foreign_key_check", ignoreCase = true) }
        )

        // Também valida que createConsistentBackupFromFile recusa declarar válido um banco com FK quebrada
        val backupFromBroken = PreMigrationDatabaseBackup.createConsistentBackupFromFile(
            context = context,
            sourceDbFile = orphanDbFile
        )
        assertTrue("Geração de backup de banco com FK violada não pode ser declarada válida", backupFromBroken.isFailure)
    }

    // 8: Detecção de backup binário corrompido
    @Test
    fun validateBackup_detectsCorruptedDatabaseBytes() = runBlocking {
        seedRepresentativeData()
        val created = PreMigrationDatabaseBackup.createConsistentBackup(context, database).getOrThrow()

        // Corrompe o cabeçalho/páginas SQLite sobrescrevendo bytes no meio do arquivo
        val bytes = created.backupFile.readBytes()
        for (i in 0 until minOf(128, bytes.size)) {
            bytes[i] = (bytes[i].toInt() xor 0xFF).toByte()
        }
        created.backupFile.writeBytes(bytes)

        val validation = PreMigrationDatabaseBackup.validateBackup(created.backupFile, created.manifestFile)
        assertFalse("Arquivo corrompido deve falhar na validação", validation.isValid)
        assertTrue(
            "Deve reportar SHA-256 divergente e/ou corrupção SQLite: ${validation.failureReasons}",
            validation.failureReasons.any { it.contains("SHA-256", ignoreCase = true) } &&
                validation.failureReasons.any {
                    it.contains("SQLite", ignoreCase = true) || it.contains("integrity_check", ignoreCase = true)
                }
        )
    }

    // 9: Detecção de hash SHA-256 divergente (adulteração de manifesto)
    @Test
    fun validateBackup_detectsMismatchedSha256InManifest() = runBlocking {
        seedRepresentativeData()
        val created = PreMigrationDatabaseBackup.createConsistentBackup(context, database).getOrThrow()

        val tamperedManifestJson = JSONObject(created.manifestFile.readText(Charsets.UTF_8)).apply {
            put("integritySha256", "0".repeat(64))
        }
        created.manifestFile.writeText(tamperedManifestJson.toString(2), Charsets.UTF_8)

        val validation = PreMigrationDatabaseBackup.validateBackup(created.backupFile, created.manifestFile)
        assertFalse("Hash SHA-256 divergente deve reprovar validação", validation.isValid)
        assertTrue(
            "Motivo de falha deve mencionar SHA-256 divergente: ${validation.failureReasons}",
            validation.failureReasons.any { it.contains("SHA-256 divergente", ignoreCase = true) }
        )
    }

    // 10: Preservação de backups anteriores (nunca sobrescreve, nunca apaga automaticamente)
    @Test
    fun createConsistentBackup_preservesAllPreviousBackupsWithoutOverwritingOrDeleting() = runBlocking {
        seedRepresentativeData()

        val b1 = PreMigrationDatabaseBackup.createConsistentBackup(context, database).getOrThrow()
        val b1BytesHash = b1.manifest.integritySha256

        // Insere mais um registro e cria segundo e terceiro backups
        database.fuelDao().insert(
            FuelEntryEntity(
                vehicleId = 1L,
                timestamp = 1_760_500_000_000L,
                odometer = 13000.0,
                liters = 40.0,
                pricePerLiter = 6.10,
                totalPrice = 244.0,
                fuelType = "Gasolina Comum"
            )
        )
        val b2 = PreMigrationDatabaseBackup.createConsistentBackup(context, database).getOrThrow()
        val b3 = PreMigrationDatabaseBackup.createConsistentBackup(context, database).getOrThrow()

        assertNotEquals(b1.backupFile.name, b2.backupFile.name)
        assertNotEquals(b2.backupFile.name, b3.backupFile.name)
        assertNotEquals(b1.manifest.backupId, b2.manifest.backupId)
        assertNotEquals(b2.manifest.backupId, b3.manifest.backupId)

        val listed = PreMigrationDatabaseBackup.listPreMigrationBackups(context)
        assertEquals(3, listed.size)

        // Backup 1 permanece intacto e válido com contagem original = 1 abastecimento
        val v1 = PreMigrationDatabaseBackup.validateBackup(b1.backupFile, b1.manifestFile)
        assertTrue(v1.isValid)
        assertEquals(b1BytesHash, v1.computedSha256)
        assertEquals(1, v1.actualRecordCounts?.get("fuel_entries"))

        // Backups 2 e 3 também válidos com contagem = 2 abastecimentos
        assertTrue(PreMigrationDatabaseBackup.validateBackup(b2.backupFile, b2.manifestFile).isValid)
        assertTrue(PreMigrationDatabaseBackup.validateBackup(b3.backupFile, b3.manifestFile).isValid)
        assertEquals(2, b2.manifest.recordCounts["fuel_entries"])
    }

    // 11: Detecção de versão Room incompatível (> 14)
    @Test
    fun validateBackup_rejectsIncompatibleFutureRoomVersion() = runBlocking {
        seedRepresentativeData()
        val created = PreMigrationDatabaseBackup.createConsistentBackup(context, database).getOrThrow()

        // Cria snapshot simulando banco futuro Room v15
        val futureDbFile = File(backupDir, "autovex_v15_future_test.db")
        created.backupFile.copyTo(futureDbFile, overwrite = true)
        SQLiteDatabase.openDatabase(futureDbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("PRAGMA user_version = 15")
        }
        val futureSha = PreMigrationDatabaseBackup.computeFileSha256(futureDbFile)
        val futureManifestFile = PreMigrationDatabaseBackup.resolveManifestFile(futureDbFile)
        val futureManifest = created.manifest.copy(
            roomVersion = 15,
            databaseFileName = futureDbFile.name,
            databaseSizeBytes = futureDbFile.length(),
            integritySha256 = futureSha
        )
        futureManifestFile.writeText(futureManifest.toJsonObject().toString(2), Charsets.UTF_8)

        val validation = PreMigrationDatabaseBackup.validateBackup(
            backupFile = futureDbFile,
            manifestFile = futureManifestFile,
            maxCompatibleRoomVersion = 14
        )
        assertFalse("Versão Room v15 deve ser rejeitada enquanto limite for v14", validation.isValid)
        assertEquals(15, validation.actualRoomVersion)
        assertTrue(
            "Motivo deve indicar incompatibilidade de versão Room: ${validation.failureReasons}",
            validation.failureReasons.any { it.contains("incompatível", ignoreCase = true) }
        )
    }

    // 12: Tratamento de falha de escrita sem corromper o banco ativo
    @Test
    fun createConsistentBackup_handlesWriteFailureGracefullyWithoutCorruptingActiveDb() = runBlocking {
        seedRepresentativeData()

        // Cria um arquivo regular e tenta usá-lo como diretório de destino -> falha garantida de escrita
        val invalidDirAsRegularFile = File(context.cacheDir, "not_a_directory_${UUID.randomUUID()}.lock")
        invalidDirAsRegularFile.writeText("locked")
        try {
            val result = PreMigrationDatabaseBackup.createConsistentBackup(
                context = context,
                database = database,
                backupDirOverride = invalidDirAsRegularFile
            )
            assertTrue("Falha de escrita deve retornar Result.failure", result.isFailure)

            // Banco ativo permanece íntegro e legível
            assertEquals(1, database.fuelDao().getAllEntriesListSync().size)
            assertEquals("AVX-2026", database.vehicleDao().getVehicle()?.plate)
        } finally {
            invalidDirAsRegularFile.delete()
        }
    }

    // 13: Tratamento de interrupção / artefatos temporários (.tmp) nunca tratados como válidos
    @Test
    fun listAndValidate_ignoreAndRejectIncompleteTempFilesFromInterruptedWrite() = runBlocking {
        seedRepresentativeData()
        backupDir.mkdirs()

        val staleTmpDb = File(backupDir, ".staging_20261122_120000_000_deadbeef.db.tmp")
        staleTmpDb.writeText("partial sqlite bytes...")
        val visibleTmpDb = File(backupDir, "autovex_v10_interrupted.db.tmp")
        visibleTmpDb.writeText("partial sqlite bytes...")
        val orphanManifestTmp = File(backupDir, ".autovex_v10_interrupted.manifest.json.tmp")
        orphanManifestTmp.writeText("{incomplete json")

        // Listagem jamais deve expor arquivos .tmp ou ocultos
        val listedBefore = PreMigrationDatabaseBackup.listPreMigrationBackups(context)
        assertTrue("Arquivos .tmp não podem ser listados como backups válidos", listedBefore.isEmpty())

        // Validação explícita em arquivo .tmp deve reprovar
        val tmpValidation = PreMigrationDatabaseBackup.validateBackup(visibleTmpDb)
        assertFalse(tmpValidation.isValid)
        assertTrue(tmpValidation.failureReasons.any { it.contains("temporário", ignoreCase = true) })

        // Criar um backup válido posteriormente funciona normalmente e lista apenas o backup finalizado
        val valid = PreMigrationDatabaseBackup.createConsistentBackup(context, database).getOrThrow()
        val listedAfter = PreMigrationDatabaseBackup.listPreMigrationBackups(context)
        assertEquals(1, listedAfter.size)
        assertEquals(valid.backupFile.name, listedAfter.single().backupFile.name)
    }

    // 14: Validação pré-restauração no BackupManager sem substituir o banco ativo
    @Test
    fun backupManager_validateBinaryBackupForPreRestore_enforcesAllGuardsAndNeverReplacesActiveDb() = runBlocking {
        seedRepresentativeData()
        val preferencesManager = PreferencesManager(context)
        val backupManager = BackupManager(context, database, preferencesManager)

        // 1. Gera backup binário íntegro do estado inicial (1 abastecimento)
        val initialBackup = backupManager.createPreMigrationBinaryBackup().getOrThrow()

        // 2. Modifica o banco ativo (adiciona 2º abastecimento) para comprovar que a validação nunca o substitui
        database.fuelDao().insert(
            FuelEntryEntity(
                vehicleId = 1L,
                timestamp = 1_760_999_000_000L,
                odometer = 14000.0,
                liters = 38.0,
                pricePerLiter = 5.95,
                totalPrice = 226.10,
                fuelType = "Gasolina Comum"
            )
        )
        assertEquals(2, database.fuelDao().getAllEntriesListSync().size)

        // 3. Sem confirmação explícita do usuário -> bloqueado
        val unconfirmedReport = backupManager.validateBinaryBackupForPreRestore(
            backupFile = initialBackup.backupFile,
            manifestFile = initialBackup.manifestFile,
            userConfirmed = false,
            ensureSafetyBackupOfActiveDb = true
        ).getOrThrow()
        assertFalse("Sem confirmação explícita do usuário não pode autorizar restauração", unconfirmedReport.isReadyToRestore)
        assertTrue(unconfirmedReport.manifestValid)
        assertTrue(unconfirmedReport.sha256Valid)
        assertTrue(unconfirmedReport.sqliteIntegrityValid)
        assertTrue(unconfirmedReport.foreignKeyCheckValid)
        assertTrue(unconfirmedReport.roomVersionCompatible)
        assertFalse(unconfirmedReport.userConfirmed)
        assertFalse(unconfirmedReport.safetyBackupGuaranteed)

        // 4. Sem backup de segurança do banco ativo -> bloqueado
        val noSafetyReport = backupManager.validateBinaryBackupForPreRestore(
            backupFile = initialBackup.backupFile,
            manifestFile = initialBackup.manifestFile,
            userConfirmed = true,
            ensureSafetyBackupOfActiveDb = false
        ).getOrThrow()
        assertFalse("Sem garantia de backup de segurança do banco ativo não pode autorizar", noSafetyReport.isReadyToRestore)
        assertFalse(noSafetyReport.safetyBackupGuaranteed)

        // 5. Com confirmação explícita + garantia de backup de segurança -> aprovado e gera safety backup do estado atual (2 abastecimentos)
        val approvedReport = backupManager.validateBinaryBackupForPreRestore(
            backupFile = initialBackup.backupFile,
            manifestFile = initialBackup.manifestFile,
            userConfirmed = true,
            ensureSafetyBackupOfActiveDb = true
        ).getOrThrow()
        assertTrue("Relatório completo deveria aprovar pré-restauração: ${approvedReport.blockingReasons}", approvedReport.isReadyToRestore)
        assertTrue(approvedReport.manifestValid)
        assertTrue(approvedReport.sha256Valid)
        assertTrue(approvedReport.sqliteIntegrityValid)
        assertTrue(approvedReport.foreignKeyCheckValid)
        assertTrue(approvedReport.roomVersionCompatible)
        assertTrue(approvedReport.userConfirmed)
        assertTrue(approvedReport.safetyBackupGuaranteed)
        assertNotNull(approvedReport.safetyBackupFile)
        assertNotNull(approvedReport.safetyBackupManifestFile)

        // Safety backup gerado deve conter o estado ATUAL (2 abastecimentos) e ser totalmente válido
        val safetyValidation = PreMigrationDatabaseBackup.validateBackup(
            approvedReport.safetyBackupFile!!,
            approvedReport.safetyBackupManifestFile!!
        )
        assertTrue(safetyValidation.isValid)
        assertEquals(2, safetyValidation.actualRecordCounts?.get("fuel_entries"))

        // PROVA DEFINITIVA: o banco ativo NÃO foi substituído nem alterado (continua com os 2 abastecimentos!)
        assertEquals(2, database.fuelDao().getAllEntriesListSync().size)
        assertEquals(14000.0, database.fuelDao().getAllEntriesListSync().maxOf { it.odometer }, 0.001)
    }

    // Extra 1: valida que o snapshot oficial do Room v10 (10.json) permanece autêntico com todas as 13 entidades e sem campos v11
    @Test
    fun exportedRoomV10Schema_existsAndMatchesAll13Tables() {
        val raw = context.assets.open("com.example.database.AutovexDatabase/10.json")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        val root = JSONObject(raw)
        val dbObj = root.getJSONObject("database")
        assertEquals(10, dbObj.getInt("version"))
        assertEquals("647c14e672159edfab3559f255fcff17", dbObj.getString("identityHash"))
        assertFalse("10.json não pode conter syncUuid da v11", raw.contains("\"syncUuid\""))

        val entities = dbObj.getJSONArray("entities")
        val tableNames = buildSet {
            for (i in 0 until entities.length()) {
                add(entities.getJSONObject(i).getString("tableName"))
            }
        }
        assertEquals(
            setOf(
                "vehicles",
                "fuel_entries",
                "measurement_entries",
                "financial_entries",
                "maintenance_entries",
                "maintenance_plans",
                "trip_entries",
                "alert_records",
                "toll_import_batches",
                "toll_entries",
                "toll_reimbursement_history",
                "revenue_entries",
                "revenue_payments"
            ),
            tableNames
        )
    }

    // Extra 2: valida que o snapshot oficial do Room v11 (11.json) foi exportado autenticamente com todas as 14 entidades
    @Test
    fun exportedRoomV11Schema_existsAndMatchesAll14Tables() {
        val raw = context.assets.open("com.example.database.AutovexDatabase/11.json")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        val root = JSONObject(raw)
        val dbObj = root.getJSONObject("database")
        assertEquals(11, dbObj.getInt("version"))
        assertEquals("b094dcb3cf02ef8407777c6932cae577", dbObj.getString("identityHash"))

        val entities = dbObj.getJSONArray("entities")
        val tableNames = buildSet {
            for (i in 0 until entities.length()) {
                add(entities.getJSONObject(i).getString("tableName"))
            }
        }
        assertEquals(
            setOf(
                "vehicles",
                "fuel_entries",
                "measurement_entries",
                "financial_entries",
                "maintenance_entries",
                "maintenance_plans",
                "trip_entries",
                "alert_records",
                "toll_import_batches",
                "toll_entries",
                "toll_reimbursement_history",
                "revenue_entries",
                "revenue_payments",
                "km_rate_configs"
            ),
            tableNames
        )
    }
}
