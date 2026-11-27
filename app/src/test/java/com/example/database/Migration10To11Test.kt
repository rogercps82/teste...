package com.example.database

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class Migration10To11Test {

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

    @Test
    fun migrate10To11_withMigrationTestHelper_preservesAll13TablesCreatesKmRateConfigsAndPassesIntegrityChecks() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = nextDbName("mig_10_11_full")
        val t0 = 1_760_000_000_000L

        // 1. Cria banco autêntico Room v10 a partir do snapshot 10.json e popula TODAS as 13 tabelas
        helper.createDatabase(dbName, 10).apply {
            execSQL(
                """
                INSERT INTO vehicles (id, brand, model, year, plate, vin, fuelType, tankCapacityLiters, initialOdometer, currentOdometer, notes, createdAt, updatedAt)
                VALUES (1, 'Hyundai', 'Creta', 2024, 'AVX-2026', 'VIN123', 'Flex', 50.0, 10000.0, 12500.0, 'Veículo principal', $t0, ${t0 + 1000})
                """.trimIndent()
            )
            // Viagem 100: TRABALHO com tarifa histórica personalizada 1.25 (NÃO pode ser alterada!)
            execSQL(
                """
                INSERT INTO trip_entries (id, vehicleId, startTimestamp, endTimestamp, origin, destination, startOdometer, endOdometer, purpose, ratePerKm, tollCost, isResidence, notes)
                VALUES (100, 1, $t0, ${t0 + 7_200_000L}, 'Campinas', 'São Paulo', 12000.0, 12100.0, 'TRABALHO', 1.25, 14.20, 0, 'Visita cliente')
                """.trimIndent()
            )
            // Viagem 101: PESSOAL
            execSQL(
                """
                INSERT INTO trip_entries (id, vehicleId, startTimestamp, endTimestamp, origin, destination, startOdometer, endOdometer, purpose, ratePerKm, tollCost, isResidence, notes)
                VALUES (101, 1, ${t0 + 86_400_000L}, ${t0 + 90_000_000L}, 'Casa', 'Mercado', 12100.0, 12115.0, 'PESSOAL', 0.99, 0.0, 1, 'Particular')
                """.trimIndent()
            )
            // Abastecimento 10 ocorre EXATAMENTE dentro do horário da viagem de TRABALHO 100 -> deve permanecer PERSONAL!
            execSQL(
                """
                INSERT INTO fuel_entries (id, vehicleId, timestamp, odometer, liters, pricePerLiter, totalPrice, fuelType, gasStation, isFullTank, notes)
                VALUES (10, 1, ${t0 + 1_800_000L}, 12050.0, 40.0, 5.89, 235.60, 'Gasolina Comum', 'Posto Rodovia', 1, 'Na estrada')
                """.trimIndent()
            )
            execSQL(
                """
                INSERT INTO fuel_entries (id, vehicleId, timestamp, odometer, liters, pricePerLiter, totalPrice, fuelType, gasStation, isFullTank, notes)
                VALUES (11, 1, ${t0 + 100_000_000L}, 12450.0, 35.0, 4.19, 146.65, 'Etanol', 'Posto Bairro', 0, '')
                """.trimIndent()
            )
            // Tabela excluída de sync: measurement_entries
            execSQL(
                """
                INSERT INTO measurement_entries (id, vehicleId, timestamp, odometer, measurementType, componentId, value, unit, status, notes)
                VALUES (20, 1, $t0, 12000.0, 'TIRE_PRESSURE', 'TIRE_FL', 33.0, 'PSI', 'NORMAL', 'Calibrado')
                """.trimIndent()
            )
            // Tabela excluída de sync: maintenance_plans
            execSQL(
                """
                INSERT INTO maintenance_plans (id, vehicleId, itemKey, name, isCustom, criterion, intervalKm, intervalDays, warningKmBefore, warningDaysBefore, lastMaintenanceDate, lastMaintenanceKm, nextDueDate, nextDueKm, lastPaidValue, notes, lastNotifiedAlertKey, createdAt, updatedAt)
                VALUES (30, 1, 'ENGINE_OIL', 'Troca de óleo', 0, 'KM', 10000.0, NULL, 500.0, NULL, $t0, 12000.0, NULL, 22000.0, 320.0, '', NULL, $t0, $t0)
                """.trimIndent()
            )
            // Manutenções: 1 preventiva e 1 corretiva
            execSQL(
                """
                INSERT INTO maintenance_entries (id, vehicleId, timestamp, odometer, title, serviceType, workshop, cost, nextDueKm, nextDueDate, isCompleted, notes, planId, planItemKey, isCorrective)
                VALUES (40, 1, $t0, 12000.0, 'Troca de Óleo', 'PREVENTIVE', 'Oficina Alpha', 320.0, 22000.0, NULL, 1, '', 30, 'ENGINE_OIL', 0)
                """.trimIndent()
            )
            execSQL(
                """
                INSERT INTO maintenance_entries (id, vehicleId, timestamp, odometer, title, serviceType, workshop, cost, nextDueKm, nextDueDate, isCompleted, notes, planId, planItemKey, isCorrective)
                VALUES (41, 1, ${t0 + 50_000L}, 12010.0, 'Troca de Bobina', 'CORRECTIVE', 'Oficina Beta', 480.0, NULL, NULL, 1, 'Emergencial', NULL, NULL, 1)
                """.trimIndent()
            )
            // Financeiro: 1 vinculado à manutenção + 1 IPVA
            execSQL(
                """
                INSERT INTO financial_entries (id, vehicleId, timestamp, category, description, amount, isPaid, dueDate, notes, linkedMaintenanceId)
                VALUES (50, 1, $t0, 'MAINTENANCE', 'Manutenção: Troca de Óleo', 320.0, 1, NULL, '', 40)
                """.trimIndent()
            )
            execSQL(
                """
                INSERT INTO financial_entries (id, vehicleId, timestamp, category, description, amount, isPaid, dueDate, notes, linkedMaintenanceId)
                VALUES (51, 1, ${t0 + 10_000L}, 'TAX', 'IPVA Parcela 1', 850.0, 1, NULL, '', NULL)
                """.trimIndent()
            )
            // Tabela excluída de sync: alert_records
            execSQL(
                """
                INSERT INTO alert_records (id, vehicleId, alertKey, category, severity, title, description, recommendation, isResolved, createdAt, resolvedAt, lastNotifiedAt)
                VALUES (60, 1, 'ALERT_OIL_01', 'MAINTENANCE', 'ATTENTION', 'Revisão próxima', 'Faltam 500km', 'Agendar', 0, $t0, NULL, NULL)
                """.trimIndent()
            )
            // Lote Veloe
            execSQL(
                """
                INSERT INTO toll_import_batches (id, vehicleId, batchCode, sourceFileName, sourceFileSha256, storedPdfPath, weekStartMs, weekEndMs, weekLabel, pageCount, importedAt, notes, reportedTotalAmount, reportedTotalLabel, unparsedLinesCount, duplicateWarningsCount, importIssueNotes)
                VALUES (200, 1, 'VEL-2026-W01', 'veloe_w01.pdf', 'sha_w01', '', $t0, ${t0 + 604_800_000L}, 'Sem. 01', 2, ${t0 + 1000L}, '', 42.60, 'Total', 0, 1, '')
                """.trimIndent()
            )
            // Pedágio 301: já associado à viagem 100 -> deve virar ASSOCIATED
            execSQL(
                """
                INSERT INTO toll_entries (id, vehicleId, batchId, batchCode, sourcePdfName, passageTimestamp, dateText, timeText, concessionaire, highway, municipality, amount, isPaid, isReimbursable, isReimbursed, reimbursedAt, tripId, createdAt, updatedAt, plaza, paymentMethod, entryOrigin)
                VALUES (301, 1, 200, 'VEL-2026-W01', 'veloe_w01.pdf', ${t0 + 1_200_000L}, '10/10/2025', '09:20', 'CCR AutoBAn', 'SP-348', 'Jundiaí', 14.20, 1, 1, 0, NULL, 100, $t0, $t0, 'Campo Limpo', 'VELOE', 'VELOE_IMPORT')
                """.trimIndent()
            )
            // Pedágio 302: NÃO associado (tripId NULL), mas dentro do horário da viagem 100 -> DEVE permanecer UNASSOCIATED e tripId NULL!
            execSQL(
                """
                INSERT INTO toll_entries (id, vehicleId, batchId, batchCode, sourcePdfName, passageTimestamp, dateText, timeText, concessionaire, highway, municipality, amount, isPaid, isReimbursable, isReimbursed, reimbursedAt, tripId, createdAt, updatedAt, plaza, paymentMethod, entryOrigin)
                VALUES (302, 1, 200, 'VEL-2026-W01', 'veloe_w01.pdf', ${t0 + 3_600_000L}, '10/10/2025', '10:00', 'CCR AutoBAn', 'SP-348', 'Caieiras', 14.20, 1, 1, 0, NULL, NULL, $t0, $t0, 'Caieiras', 'VELOE', 'VELOE_IMPORT')
                """.trimIndent()
            )
            // Pedágio 303: DUPLICIDADE HISTÓRICA EXATA do 302 -> DEVE ser preservada sem deleção nem merge (índice dedupKey NÃO ÚNICO)!
            execSQL(
                """
                INSERT INTO toll_entries (id, vehicleId, batchId, batchCode, sourcePdfName, passageTimestamp, dateText, timeText, concessionaire, highway, municipality, amount, isPaid, isReimbursable, isReimbursed, reimbursedAt, tripId, createdAt, updatedAt, plaza, paymentMethod, entryOrigin)
                VALUES (303, 1, 200, 'VEL-2026-W01', 'veloe_w01.pdf', ${t0 + 3_600_000L}, '10/10/2025', '10:00', 'CCR AutoBAn', 'SP-348', 'Caieiras', 14.20, 1, 1, 0, NULL, NULL, $t0, $t0, 'Caieiras', 'VELOE', 'VELOE_IMPORT')
                """.trimIndent()
            )
            // Pedágio 304: Manual com batchId NULL e tripId NULL
            execSQL(
                """
                INSERT INTO toll_entries (id, vehicleId, batchId, batchCode, sourcePdfName, passageTimestamp, dateText, timeText, concessionaire, highway, municipality, amount, isPaid, isReimbursable, isReimbursed, reimbursedAt, tripId, createdAt, updatedAt, plaza, paymentMethod, entryOrigin)
                VALUES (304, 1, NULL, '', '', ${t0 + 90_000_000L}, '11/10/2025', '14:15', 'Ecovias', 'SP-160', '', 36.80, 1, 0, 0, NULL, NULL, $t0, $t0, 'Riacho Grande', 'PIX', 'MANUAL')
                """.trimIndent()
            )
            // Tabela excluída de sync: toll_reimbursement_history
            execSQL(
                """
                INSERT INTO toll_reimbursement_history (id, vehicleId, batchId, tollEntryId, batchCode, sourcePdfName, passageDateText, passageTimeText, concessionaire, amount, previousReimbursed, newReimbursed, operationType, changedAt)
                VALUES (350, 1, 200, 301, 'VEL-2026-W01', 'veloe_w01.pdf', '10/10/2025', '09:20', 'CCR AutoBAn', 14.20, 0, 1, 'INDIVIDUAL', ${t0 + 8_000_000L})
                """.trimIndent()
            )
            // Receitas: 1 parcialmente recebida vinculada à viagem 100 + 1 pendente
            execSQL(
                """
                INSERT INTO revenue_entries (id, vehicleId, category, description, totalAmount, receivedAmount, status, referenceDate, payer, notes, tripId, createdAt, updatedAt)
                VALUES (401, 1, 'KM_REIMBURSEMENT', 'Reembolso KM Campinas -> SP', 125.0, 50.0, 'PARCIALMENTE_RECEBIDA', $t0, 'Empresa X', 'Lote Outubro', 100, $t0, ${t0 + 5000L})
                """.trimIndent()
            )
            execSQL(
                """
                INSERT INTO revenue_entries (id, vehicleId, category, description, totalAmount, receivedAmount, status, referenceDate, payer, notes, tripId, createdAt, updatedAt)
                VALUES (402, 1, 'TOLL_REIMBURSEMENT', 'Reembolso Pedágio AutoBAn', 14.20, 0.0, 'PENDENTE', $t0, 'Empresa X', '', 100, $t0, $t0)
                """.trimIndent()
            )
            // Pagamento parcial
            execSQL(
                """
                INSERT INTO revenue_payments (id, revenueId, amount, paymentDate, notes)
                VALUES (501, 401, 50.0, ${t0 + 20_000L}, 'Adiantamento 1')
                """.trimIndent()
            )
            close()
        }

        // 2. Executa MIGRATION_10_11 com validação estrita do esquema contra 11.json
        val dbV11 = helper.runMigrationsAndValidate(
            dbName,
            11,
            true,
            AutovexDatabase.MIGRATION_10_11
        )

        // 3. PRAGMA integrity_check == "ok" e PRAGMA foreign_key_check == 0 violações
        dbV11.query("PRAGMA integrity_check").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("ok", c.getString(0).lowercase())
        }
        dbV11.query("PRAGMA foreign_key_check").use { c ->
            assertEquals("Nenhuma violação de FK permitida após migração v10->v11", 0, c.count)
        }

        // 4. Todas as 14 tabelas existem e contagens exatas preservadas
        val expectedCounts = mapOf(
            "vehicles" to 1,
            "fuel_entries" to 2,
            "measurement_entries" to 1,
            "financial_entries" to 2,
            "maintenance_entries" to 2,
            "maintenance_plans" to 1,
            "trip_entries" to 2,
            "alert_records" to 1,
            "toll_import_batches" to 1,
            "toll_entries" to 4, // inclui ambas duplicidades 302 e 303!
            "toll_reimbursement_history" to 1,
            "revenue_entries" to 2,
            "revenue_payments" to 1,
            "km_rate_configs" to 1
        )
        expectedCounts.forEach { (table, expected) ->
            dbV11.query("SELECT COUNT(*) FROM `$table`").use { c ->
                assertTrue("Tabela ausente: $table", c.moveToFirst())
                assertEquals("Contagem divergente na tabela $table", expected, c.getInt(0))
            }
        }

        // 5. trip_entries.ratePerKm histórico preservado intacto (1.25)
        dbV11.query("SELECT ratePerKm, createdAt, updatedAt, syncUuid, deletedAt FROM trip_entries WHERE id = 100").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1.25, c.getDouble(0), 0.0001)
            assertEquals(t0, c.getLong(1))
            assertEquals(t0 + 7_200_000L, c.getLong(2))
            assertEquals(SyncUuidGenerator.deterministicUuidV5("trip_entries", 100L), c.getString(3))
            assertTrue(c.isNull(4))
        }

        // 6. km_rate_configs semeada com 0.99, effectiveFrom = 0, effectiveTo = NULL
        dbV11.query("SELECT vehicleId, ratePerKm, effectiveFrom, effectiveTo, syncUuid, deletedAt FROM km_rate_configs").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1L, c.getLong(0))
            assertEquals(0.99, c.getDouble(1), 0.0001)
            assertEquals(0L, c.getLong(2))
            assertTrue(c.isNull(3))
            assertEquals(SyncUuidGenerator.deterministicUuidV5("km_rate_configs", 1L, "initial_default_0.99"), c.getString(4))
            assertTrue(c.isNull(5))
        }

        // 7. expenseScope histórico = "PERSONAL" em fuel_entries, financial_entries e maintenance_entries
        listOf("fuel_entries", "financial_entries", "maintenance_entries").forEach { table ->
            dbV11.query("SELECT id, expenseScope FROM `$table`").use { c ->
                assertTrue(c.count > 0)
                while (c.moveToNext()) {
                    assertEquals(
                        "Registro histórico em $table id=${c.getLong(0)} deve ser PERSONAL",
                        ExpenseScope.PERSONAL,
                        c.getString(1)
                    )
                }
            }
        }

        // 8. Pedágios: associação estrita (sem matching automático) + dedupKey não único preservando duplicidades
        val tollsById = mutableMapOf<Long, Triple<Long?, String, Pair<String, String>>>()
        dbV11.query("SELECT id, tripId, associationStatus, dedupKey, syncUuid FROM toll_entries").use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val tripId = if (c.isNull(1)) null else c.getLong(1)
                val status = c.getString(2)
                val dedupKey = c.getString(3)
                val syncUuid = c.getString(4)
                tollsById[id] = Triple(tripId, status, dedupKey to syncUuid)
            }
        }
        assertEquals(4, tollsById.size)
        // 301 já vinculado -> ASSOCIATED
        assertEquals(100L, tollsById[301L]!!.first)
        assertEquals(TollAssociationStatus.ASSOCIATED, tollsById[301L]!!.second)
        // 302 não vinculado (mesmo dentro da viagem 100!) -> UNASSOCIATED e tripId NULL
        assertNull(tollsById[302L]!!.first)
        assertEquals(TollAssociationStatus.UNASSOCIATED, tollsById[302L]!!.second)
        // 303 duplicidade preservada -> UNASSOCIATED, mesmo dedupKey de 302, syncUuid distinto
        assertNull(tollsById[303L]!!.first)
        assertEquals(TollAssociationStatus.UNASSOCIATED, tollsById[303L]!!.second)
        assertEquals(64, tollsById[302L]!!.third.first.length)
        assertEquals(tollsById[302L]!!.third.first, tollsById[303L]!!.third.first)
        assertNotEquals(tollsById[302L]!!.third.second, tollsById[303L]!!.third.second)
        // 304 manual -> UNASSOCIATED
        assertNull(tollsById[304L]!!.first)
        assertEquals(TollAssociationStatus.UNASSOCIATED, tollsById[304L]!!.second)

        // Verifica índice dedupKey NÃO ÚNICO e índice syncUuid ÚNICO via PRAGMA index_list
        var dedupIndexFound = false
        var dedupIndexUnique = -1
        var syncIndexFound = false
        var syncIndexUnique = -1
        dbV11.query("PRAGMA index_list('toll_entries')").use { c ->
            val nameIdx = c.getColumnIndexOrThrow("name")
            val uniqueIdx = c.getColumnIndexOrThrow("unique")
            while (c.moveToNext()) {
                when (c.getString(nameIdx)) {
                    "index_toll_entries_dedupKey" -> {
                        dedupIndexFound = true
                        dedupIndexUnique = c.getInt(uniqueIdx)
                    }
                    "index_toll_entries_syncUuid" -> {
                        syncIndexFound = true
                        syncIndexUnique = c.getInt(uniqueIdx)
                    }
                }
            }
        }
        assertTrue("index_toll_entries_dedupKey deve existir", dedupIndexFound)
        assertEquals("index_toll_entries_dedupKey deve ser NÃO ÚNICO (0) na v11", 0, dedupIndexUnique)
        assertTrue("index_toll_entries_syncUuid deve existir", syncIndexFound)
        assertEquals("index_toll_entries_syncUuid deve ser ÚNICO (1)", 1, syncIndexUnique)

        // 9. Receitas preservam status, totalAmount, receivedAmount e novos campos de solicitação ficam NULL
        dbV11.query("SELECT status, totalAmount, receivedAmount, requestedAt, requestedAmount, requestBatchCode FROM revenue_entries WHERE id = 401").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("PARCIALMENTE_RECEBIDA", c.getString(0))
            assertEquals(125.0, c.getDouble(1), 0.001)
            assertEquals(50.0, c.getDouble(2), 0.001)
            assertTrue(c.isNull(3))
            assertTrue(c.isNull(4))
            assertTrue(c.isNull(5))
        }

        // 10. Todos os syncUuid nas 10 tabelas com syncUuid são UUID v5 RFC 4122 válidos, não vazios e sem colisão
        val allUuids = mutableSetOf<String>()
        var totalUuidRows = 0
        val tablesWithUuid = listOf(
            "vehicles",
            "trip_entries",
            "toll_import_batches",
            "toll_entries",
            "revenue_entries",
            "revenue_payments",
            "fuel_entries",
            "financial_entries",
            "maintenance_entries",
            "km_rate_configs"
        )
        tablesWithUuid.forEach { table ->
            dbV11.query("SELECT syncUuid FROM `$table`").use { c ->
                while (c.moveToNext()) {
                    val raw = c.getString(0)
                    assertTrue("syncUuid vazio em $table", raw.isNotBlank())
                    val parsed = UUID.fromString(raw)
                    assertEquals("UUID em $table deve ser v5 (RFC 4122)", 5, parsed.version())
                    assertEquals("UUID em $table deve ter variante RFC 4122 (2)", 2, parsed.variant())
                    assertTrue("Colisão de syncUuid detectada: $raw", allUuids.add(raw))
                    totalUuidRows++
                }
            }
        }
        assertEquals(18, totalUuidRows)

        // 11. As 4 tabelas excluídas NÃO receberam syncUuid nem deletedAt
        val excludedTables = listOf(
            "measurement_entries",
            "maintenance_plans",
            "alert_records",
            "toll_reimbursement_history"
        )
        excludedTables.forEach { table ->
            val columns = mutableSetOf<String>()
            dbV11.query("PRAGMA table_info(`$table`)").use { c ->
                val nameIdx = c.getColumnIndexOrThrow("name")
                while (c.moveToNext()) {
                    columns.add(c.getString(nameIdx))
                }
            }
            assertFalse("$table NÃO deve conter syncUuid", columns.contains("syncUuid"))
            assertFalse("$table NÃO deve conter deletedAt", columns.contains("deletedAt"))
            assertFalse("$table NÃO deve conter expenseScope", columns.contains("expenseScope"))
        }

        dbV11.close()

        // 12. Reabre via Room runtime (aplicando MIGRATION_11_12 automaticamente) e valida leitura pelos DAOs
        val roomDb = Room.databaseBuilder(context, AutovexDatabase::class.java, dbName)
            .addMigrations(AutovexDatabase.MIGRATION_10_11, AutovexDatabase.MIGRATION_11_12)
            .allowMainThreadQueries()
            .build()
        try {
            val vehicle = roomDb.vehicleDao().getVehicle()
            assertNotNull(vehicle)
            assertEquals("AVX-2026", vehicle?.plate)
            assertEquals(SyncUuidGenerator.deterministicUuidV5("vehicles", 1L), vehicle?.syncUuid)

            val activeRate = roomDb.kmRateConfigDao().getEffectiveRateForTimestamp(1L, t0)
            assertNotNull(activeRate)
            assertEquals(0.99, activeRate!!.ratePerKm, 0.0001)
            assertNull(activeRate.effectiveTo)

            val trips = roomDb.tripDao().getAllListSync()
            assertEquals(2, trips.size)
            assertEquals(1.25, trips.first { it.id == 100L }.ratePerKm, 0.0001)

            val tolls = roomDb.tollDao().getAllEntriesListSync()
            assertEquals(4, tolls.size)
            assertEquals(1, tolls.count { it.associationStatus == TollAssociationStatus.ASSOCIATED })
            assertEquals(3, tolls.count { it.associationStatus == TollAssociationStatus.UNASSOCIATED })
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun syncUuidGenerator_v5IsRfc4122DeterministicStableAndCollisionFreeAcrossEntities() {
        val entities = listOf(
            "vehicles",
            "trip_entries",
            "toll_import_batches",
            "toll_entries",
            "revenue_entries",
            "revenue_payments",
            "fuel_entries",
            "financial_entries",
            "maintenance_entries",
            "km_rate_configs"
        )
        val generated = mutableSetOf<String>()

        for (entity in entities) {
            for (localId in 1L..50L) {
                val first = SyncUuidGenerator.deterministicUuidV5(entity, localId)
                val second = SyncUuidGenerator.deterministicUuidV5(entity.uppercase(), localId)
                assertTrue(first.isNotBlank())
                assertEquals("UUID v5 deve ser 100% determinístico e insensível a caixa do tipo", first, second)

                val parsed = UUID.fromString(first)
                assertEquals("Versão RFC 4122 deve ser 5", 5, parsed.version())
                assertEquals("Variante RFC 4122 deve ser 2", 2, parsed.variant())
                assertTrue("Zero colisões permitidas entre entidades e IDs", generated.add(first))
            }
        }
        assertEquals(entities.size * 50, generated.size)

        // ensureUuid preserva UUID pré-existente intacto
        val existing = "11111111-2222-4333-8444-555555555555"
        assertEquals(existing, SyncUuidGenerator.ensureUuid(existing, "vehicles", 1L))
        // ensureUuid com vazio e localId positivo gera v5 determinístico
        assertEquals(
            SyncUuidGenerator.deterministicUuidV5("vehicles", 1L),
            SyncUuidGenerator.ensureUuid("", "vehicles", 1L)
        )
        // ensureUuid com vazio e localId 0 gera UUID v4 válido
        val v4 = UUID.fromString(SyncUuidGenerator.ensureUuid("", "vehicles", 0L))
        assertEquals(4, v4.version())
    }

    @Test
    fun tollDedupKeyGenerator_isDeterministicAndNormalizesWhitespaceAndCasing() {
        val keyA = TollDedupKeyGenerator.buildDedupKey(
            vehicleId = 1L,
            entryOrigin = "veloe_import",
            dateText = "10/10/2025",
            timeText = "09:20",
            concessionaire = "  CCR   AutoBAn  ",
            highway = "sp-348",
            amount = 14.20
        )
        val keyB = TollDedupKeyGenerator.buildDedupKey(
            vehicleId = 1L,
            entryOrigin = "VELOE_IMPORT",
            dateText = "10/10/2025",
            timeText = "09:20",
            concessionaire = "ccr autoban",
            highway = "SP-348",
            amount = 14.2000001
        )
        val keyDifferentAmount = TollDedupKeyGenerator.buildDedupKey(
            vehicleId = 1L,
            entryOrigin = "VELOE_IMPORT",
            dateText = "10/10/2025",
            timeText = "09:20",
            concessionaire = "CCR AutoBAn",
            highway = "SP-348",
            amount = 14.21
        )

        assertEquals(64, keyA.length)
        assertEquals(keyA, keyB)
        assertNotEquals(keyA, keyDifferentAmount)
    }

    @Test
    fun preMigrationAutoBackup_createsValidWalSafeV10SnapshotBeforeOpeningRoomV11() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = nextDbName("premig_auto_v10_to_v11")
        val backupDir = File(context.cacheDir, "premig_auto_test_${UUID.randomUUID().toString().take(8)}")
        createdDirs.add(backupDir)
        val t0 = 1_760_000_000_000L

        // Cria banco físico v10 em disco
        helper.createDatabase(dbName, 10).apply {
            execSQL(
                """
                INSERT INTO vehicles (id, brand, model, year, plate, vin, fuelType, tankCapacityLiters, initialOdometer, currentOdometer, notes, createdAt, updatedAt)
                VALUES (1, 'Hyundai', 'Creta', 2024, 'AVX-V10', '', 'Flex', 50.0, 10000.0, 11000.0, '', $t0, $t0)
                """.trimIndent()
            )
            execSQL(
                """
                INSERT INTO trip_entries (id, vehicleId, startTimestamp, endTimestamp, origin, destination, startOdometer, endOdometer, purpose, ratePerKm, tollCost, isResidence, notes)
                VALUES (1, 1, $t0, ${t0 + 3_600_000L}, 'A', 'B', 10000.0, 10100.0, 'TRABALHO', 1.15, 0.0, 0, 'Pre-mig')
                """.trimIndent()
            )
            close()
        }

        // Hook automático detecta v10 < 11 e gera backup binário pré-migração imutável com manifesto SHA-256
        val preBackupResult = PreMigrationDatabaseBackup.createBackupIfUpgradingFromLowerVersion(
            context = context,
            databaseName = dbName,
            targetVersion = 11,
            appVersion = "2.0",
            backupDirOverride = backupDir
        )
        assertTrue("Backup pré-migração automático falhou: ${preBackupResult.exceptionOrNull()}", preBackupResult.isSuccess)
        val preBackup = preBackupResult.getOrNull()
        assertNotNull("Deveria ter gerado backup binário para banco v10", preBackup)
        assertEquals(10, preBackup!!.manifest.roomVersion)
        assertEquals("ok", preBackup.manifest.sqliteIntegrityCheckResult)
        assertEquals("ok", preBackup.manifest.foreignKeyCheckResult)
        assertEquals(1, preBackup.manifest.recordCounts["vehicles"])
        assertEquals(1, preBackup.manifest.recordCounts["trip_entries"])
        assertFalse(preBackup.manifest.recordCounts.containsKey("km_rate_configs"))

        // Aplica MIGRATION_10_11 validada contra 11.json para levar o arquivo físico à v11
        val migratedV11 = helper.runMigrationsAndValidate(
            dbName,
            11,
            true,
            AutovexDatabase.MIGRATION_10_11
        )
        migratedV11.close()

        // Snapshot v10 pré-migração permanece 100% íntegro e validado após o upgrade para v11
        val postValidation = PreMigrationDatabaseBackup.validateBackup(
            backupFile = preBackup.backupFile,
            manifestFile = preBackup.manifestFile,
            maxCompatibleRoomVersion = 11
        )
        assertTrue("Snapshot v10 deve permanecer válido após migração", postValidation.isValid)
        assertEquals(10, postValidation.actualRoomVersion)

        // Chamada subsequente no banco já em v11 para targetVersion = 11 não gera backup duplicado (retorna null)
        val secondCall = PreMigrationDatabaseBackup.createBackupIfUpgradingFromLowerVersion(
            context = context,
            databaseName = dbName,
            targetVersion = 11,
            appVersion = "2.0",
            backupDirOverride = backupDir
        )
        assertTrue(secondCall.isSuccess)
        assertNull("Banco já na v11 não deve disparar novo backup pré-migração", secondCall.getOrNull())

        // Abre via Room runtime (subindo v11 -> v12) e valida os dados pelos DAOs
        val roomDb = Room.databaseBuilder(context, AutovexDatabase::class.java, dbName)
            .addMigrations(AutovexDatabase.MIGRATION_10_11, AutovexDatabase.MIGRATION_11_12)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals("AVX-V10", roomDb.vehicleDao().getVehicle()?.plate)
            assertEquals(1.15, roomDb.tripDao().getAllListSync().single().ratePerKm, 0.0001)
            assertEquals(0.99, roomDb.kmRateConfigDao().getAllListSync().single().ratePerKm, 0.0001)
        } finally {
            roomDb.close()
        }
    }
}
