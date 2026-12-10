package com.example.database

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.core.constants.AppConstants
import com.example.database.dao.AdxDao
import com.example.database.dao.AlertDao
import com.example.database.dao.FinancialDao
import com.example.database.dao.FuelDao
import com.example.database.dao.KmRateConfigDao
import com.example.database.dao.MaintenanceDao
import com.example.database.dao.MaintenancePlanDao
import com.example.database.dao.MeasurementDao
import com.example.database.dao.RevenueDao
import com.example.database.dao.TollDao
import com.example.database.dao.TripDao
import com.example.database.dao.VehicleDao
import com.example.database.entity.AdxConsumedReceiptEntity
import com.example.database.entity.AdxCursorStateEntity
import com.example.database.entity.AdxOutboxItemEntity
import com.example.database.entity.AdxPackageHistoryEntity
import com.example.database.entity.AdxPairingKeyEntity
import com.example.database.entity.AdxTombstoneEntity
import com.example.database.entity.AdxTxLogEntity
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
import com.example.domain.model.DefaultMaintenanceCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Database(
    entities = [
        VehicleEntity::class,
        FuelEntryEntity::class,
        MeasurementEntity::class,
        FinancialEntryEntity::class,
        MaintenanceEntryEntity::class,
        MaintenancePlanEntity::class,
        TripEntryEntity::class,
        AlertRecordEntity::class,
        TollImportBatchEntity::class,
        TollEntryEntity::class,
        TollReimbursementHistoryEntity::class,
        RevenueEntryEntity::class,
        RevenuePaymentEntity::class,
        KmRateConfigEntity::class,
        AdxTxLogEntity::class,
        AdxOutboxItemEntity::class,
        AdxTombstoneEntity::class,
        AdxCursorStateEntity::class,
        AdxPackageHistoryEntity::class,
        AdxConsumedReceiptEntity::class,
        AdxPairingKeyEntity::class
    ],
    version = 14,
    exportSchema = true
)
abstract class AutovexDatabase : RoomDatabase() {

    abstract fun vehicleDao(): VehicleDao
    abstract fun fuelDao(): FuelDao
    abstract fun measurementDao(): MeasurementDao
    abstract fun financialDao(): FinancialDao
    abstract fun maintenanceDao(): MaintenanceDao
    abstract fun maintenancePlanDao(): MaintenancePlanDao
    abstract fun tripDao(): TripDao
    abstract fun alertDao(): AlertDao
    abstract fun tollDao(): TollDao
    abstract fun revenueDao(): RevenueDao
    abstract fun kmRateConfigDao(): KmRateConfigDao
    abstract fun adxDao(): AdxDao

    companion object {
        @Volatile
        private var INSTANCE: AutovexDatabase? = null

        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE measurement_entries ADD COLUMN componentId TEXT NOT NULL DEFAULT 'GENERAL'")
            }
        }

        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS maintenance_plans (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        itemKey TEXT NOT NULL,
                        name TEXT NOT NULL,
                        isCustom INTEGER NOT NULL,
                        criterion TEXT NOT NULL,
                        intervalKm REAL,
                        intervalDays INTEGER,
                        warningKmBefore REAL,
                        warningDaysBefore INTEGER,
                        lastMaintenanceDate INTEGER,
                        lastMaintenanceKm REAL,
                        nextDueDate INTEGER,
                        nextDueKm REAL,
                        lastPaidValue REAL,
                        notes TEXT NOT NULL,
                        lastNotifiedAlertKey TEXT,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        FOREIGN KEY(vehicleId) REFERENCES vehicles(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_maintenance_plans_vehicleId ON maintenance_plans(vehicleId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_maintenance_plans_itemKey ON maintenance_plans(itemKey)")

                db.execSQL("ALTER TABLE maintenance_entries ADD COLUMN planId INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE maintenance_entries ADD COLUMN planItemKey TEXT DEFAULT NULL")

                db.execSQL("ALTER TABLE financial_entries ADD COLUMN linkedMaintenanceId INTEGER DEFAULT NULL")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_financial_entries_linkedMaintenanceId ON financial_entries(linkedMaintenanceId)")
            }
        }

        val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS alert_records (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        alertKey TEXT NOT NULL,
                        category TEXT NOT NULL,
                        severity TEXT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL,
                        recommendation TEXT NOT NULL,
                        isResolved INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        resolvedAt INTEGER,
                        lastNotifiedAt INTEGER,
                        FOREIGN KEY(vehicleId) REFERENCES vehicles(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_alert_records_vehicleId ON alert_records(vehicleId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_alert_records_alertKey ON alert_records(alertKey)")
            }
        }

        val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS toll_import_batches (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        batchCode TEXT NOT NULL,
                        sourceFileName TEXT NOT NULL,
                        sourceFileSha256 TEXT NOT NULL,
                        storedPdfPath TEXT NOT NULL,
                        weekStartMs INTEGER NOT NULL,
                        weekEndMs INTEGER NOT NULL,
                        weekLabel TEXT NOT NULL,
                        pageCount INTEGER NOT NULL,
                        importedAt INTEGER NOT NULL,
                        notes TEXT NOT NULL,
                        FOREIGN KEY(vehicleId) REFERENCES vehicles(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_import_batches_vehicleId ON toll_import_batches(vehicleId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_toll_import_batches_batchCode ON toll_import_batches(batchCode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_import_batches_sourceFileSha256 ON toll_import_batches(sourceFileSha256)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_import_batches_importedAt ON toll_import_batches(importedAt)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS toll_entries (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        batchId INTEGER NOT NULL,
                        batchCode TEXT NOT NULL,
                        sourcePdfName TEXT NOT NULL,
                        passageTimestamp INTEGER NOT NULL,
                        dateText TEXT NOT NULL,
                        timeText TEXT NOT NULL,
                        concessionaire TEXT NOT NULL,
                        highway TEXT NOT NULL,
                        municipality TEXT NOT NULL,
                        amount REAL NOT NULL,
                        isPaid INTEGER NOT NULL,
                        isReimbursable INTEGER NOT NULL,
                        isReimbursed INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        FOREIGN KEY(vehicleId) REFERENCES vehicles(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(batchId) REFERENCES toll_import_batches(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_entries_vehicleId ON toll_entries(vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_entries_batchId ON toll_entries(batchId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_entries_passageTimestamp ON toll_entries(passageTimestamp)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_entries_concessionaire ON toll_entries(concessionaire)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_entries_municipality ON toll_entries(municipality)")
            }
        }

        val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE toll_import_batches ADD COLUMN reportedTotalAmount REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE toll_import_batches ADD COLUMN reportedTotalLabel TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE toll_import_batches ADD COLUMN unparsedLinesCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE toll_import_batches ADD COLUMN duplicateWarningsCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE toll_import_batches ADD COLUMN importIssueNotes TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE toll_entries ADD COLUMN reimbursedAt INTEGER DEFAULT NULL")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS toll_reimbursement_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        batchId INTEGER NOT NULL,
                        tollEntryId INTEGER NOT NULL,
                        batchCode TEXT NOT NULL,
                        sourcePdfName TEXT NOT NULL,
                        passageDateText TEXT NOT NULL,
                        passageTimeText TEXT NOT NULL,
                        concessionaire TEXT NOT NULL,
                        amount REAL NOT NULL,
                        previousReimbursed INTEGER NOT NULL,
                        newReimbursed INTEGER NOT NULL,
                        operationType TEXT NOT NULL,
                        changedAt INTEGER NOT NULL,
                        FOREIGN KEY(vehicleId) REFERENCES vehicles(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(batchId) REFERENCES toll_import_batches(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(tollEntryId) REFERENCES toll_entries(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_reimbursement_history_vehicleId ON toll_reimbursement_history(vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_reimbursement_history_batchId ON toll_reimbursement_history(batchId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_reimbursement_history_tollEntryId ON toll_reimbursement_history(tollEntryId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_reimbursement_history_changedAt ON toll_reimbursement_history(changedAt)")
            }
        }

        val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN ratePerKm REAL NOT NULL DEFAULT 0.99")
            }
        }

        val MIGRATION_7_8 = object : androidx.room.migration.Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE toll_entries ADD COLUMN tripId INTEGER DEFAULT NULL")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS revenue_entries (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        category TEXT NOT NULL,
                        description TEXT NOT NULL,
                        totalAmount REAL NOT NULL,
                        receivedAmount REAL NOT NULL DEFAULT 0.0,
                        status TEXT NOT NULL DEFAULT 'PENDENTE',
                        referenceDate INTEGER NOT NULL,
                        payer TEXT NOT NULL DEFAULT '',
                        notes TEXT NOT NULL DEFAULT '',
                        tripId INTEGER DEFAULT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        FOREIGN KEY(vehicleId) REFERENCES vehicles(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(tripId) REFERENCES trip_entries(id) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_revenue_entries_vehicleId ON revenue_entries(vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_revenue_entries_tripId ON revenue_entries(tripId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_revenue_entries_category ON revenue_entries(category)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_revenue_entries_status ON revenue_entries(status)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS revenue_payments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        revenueId INTEGER NOT NULL,
                        amount REAL NOT NULL,
                        paymentDate INTEGER NOT NULL,
                        notes TEXT NOT NULL DEFAULT '',
                        FOREIGN KEY(revenueId) REFERENCES revenue_entries(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_revenue_payments_revenueId ON revenue_payments(revenueId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_revenue_payments_paymentDate ON revenue_payments(paymentDate)")
            }
        }

        val MIGRATION_8_9 = object : androidx.room.migration.Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN isResidence INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_9_10 = object : androidx.room.migration.Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Classificação corretiva opcional em manutenções (legacy = 0, sem auto-classificação)
                db.execSQL("ALTER TABLE maintenance_entries ADD COLUMN isCorrective INTEGER NOT NULL DEFAULT 0")

                // 2. Passagens de pedágio: suportar lançamentos manuais sem lote Veloe + praça + pagamento + origem
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS toll_entries_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        batchId INTEGER,
                        batchCode TEXT NOT NULL,
                        sourcePdfName TEXT NOT NULL,
                        passageTimestamp INTEGER NOT NULL,
                        dateText TEXT NOT NULL,
                        timeText TEXT NOT NULL,
                        concessionaire TEXT NOT NULL,
                        highway TEXT NOT NULL,
                        municipality TEXT NOT NULL,
                        amount REAL NOT NULL,
                        isPaid INTEGER NOT NULL,
                        isReimbursable INTEGER NOT NULL,
                        isReimbursed INTEGER NOT NULL,
                        reimbursedAt INTEGER,
                        tripId INTEGER,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        plaza TEXT NOT NULL DEFAULT '',
                        paymentMethod TEXT NOT NULL DEFAULT '',
                        entryOrigin TEXT NOT NULL DEFAULT 'VELOE_IMPORT',
                        FOREIGN KEY(vehicleId) REFERENCES vehicles(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(batchId) REFERENCES toll_import_batches(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(tripId) REFERENCES trip_entries(id) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO toll_entries_new (
                        id, vehicleId, batchId, batchCode, sourcePdfName,
                        passageTimestamp, dateText, timeText, concessionaire, highway, municipality,
                        amount, isPaid, isReimbursable, isReimbursed, reimbursedAt, tripId,
                        createdAt, updatedAt, plaza, paymentMethod, entryOrigin
                    )
                    SELECT
                        id, vehicleId, batchId, batchCode, sourcePdfName,
                        passageTimestamp, dateText, timeText, concessionaire, highway, municipality,
                        amount, isPaid, isReimbursable, isReimbursed, reimbursedAt, tripId,
                        createdAt, updatedAt, '', '', 'VELOE_IMPORT'
                    FROM toll_entries
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE toll_entries")
                db.execSQL("ALTER TABLE toll_entries_new RENAME TO toll_entries")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_entries_vehicleId ON toll_entries(vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_entries_batchId ON toll_entries(batchId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_entries_tripId ON toll_entries(tripId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_entries_passageTimestamp ON toll_entries(passageTimestamp)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_entries_concessionaire ON toll_entries(concessionaire)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_entries_municipality ON toll_entries(municipality)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_entries_entryOrigin ON toll_entries(entryOrigin)")

                // 3. Histórico de reembolso com batchId opcional (passagens manuais)
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS toll_reimbursement_history_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        batchId INTEGER,
                        tollEntryId INTEGER NOT NULL,
                        batchCode TEXT NOT NULL,
                        sourcePdfName TEXT NOT NULL,
                        passageDateText TEXT NOT NULL,
                        passageTimeText TEXT NOT NULL,
                        concessionaire TEXT NOT NULL,
                        amount REAL NOT NULL,
                        previousReimbursed INTEGER NOT NULL,
                        newReimbursed INTEGER NOT NULL,
                        operationType TEXT NOT NULL,
                        changedAt INTEGER NOT NULL,
                        FOREIGN KEY(vehicleId) REFERENCES vehicles(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(batchId) REFERENCES toll_import_batches(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(tollEntryId) REFERENCES toll_entries(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO toll_reimbursement_history_new (
                        id, vehicleId, batchId, tollEntryId, batchCode, sourcePdfName,
                        passageDateText, passageTimeText, concessionaire, amount,
                        previousReimbursed, newReimbursed, operationType, changedAt
                    )
                    SELECT
                        id, vehicleId, batchId, tollEntryId, batchCode, sourcePdfName,
                        passageDateText, passageTimeText, concessionaire, amount,
                        previousReimbursed, newReimbursed, operationType, changedAt
                    FROM toll_reimbursement_history
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE toll_reimbursement_history")
                db.execSQL("ALTER TABLE toll_reimbursement_history_new RENAME TO toll_reimbursement_history")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_reimbursement_history_vehicleId ON toll_reimbursement_history(vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_reimbursement_history_batchId ON toll_reimbursement_history(batchId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_reimbursement_history_tollEntryId ON toll_reimbursement_history(tollEntryId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_reimbursement_history_changedAt ON toll_reimbursement_history(changedAt)")
            }
        }

        /**
         * Migração estritamente aditiva Room v10 -> v11 (Etapa 2 da preparação de integração financeira).
         *
         * Garantias:
         * - Sem DROP TABLE, sem recriação de tabelas existentes e sem perda de registros ou IDs locais.
         * - Metadados de sincronização (`syncUuid` UUID v5 determinístico, timestamps e `deletedAt`)
         *   aplicados apenas às 9 entidades elegíveis; `measurement_entries`, `maintenance_plans`,
         *   `alert_records` e `toll_reimbursement_history` permanecem intactas.
         * - `expenseScope` histórico sempre 'PERSONAL' (sem inferência automática).
         * - `toll_entries.dedupKey` com índice NÃO ÚNICO (duplicidades históricas preservadas).
         * - `toll_entries.associationStatus` derivado estritamente de `tripId` válido existente.
         * - `km_rate_configs` criada com seed inicial de R$ 0,99/km (`effectiveFrom = 0`, `effectiveTo = NULL`)
         *   sem alterar `trip_entries.ratePerKm` nem recalcular reembolsos históricos.
         */
        val MIGRATION_10_11 = object : androidx.room.migration.Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. vehicles (já possui createdAt e updatedAt)
                db.execSQL("ALTER TABLE vehicles ADD COLUMN syncUuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN deletedAt INTEGER DEFAULT NULL")
                backfillDeterministicUuidV5(db, "vehicles")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_vehicles_syncUuid ON vehicles(syncUuid)")

                // 2. trip_entries (não altera ratePerKm nem cálculos históricos)
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN syncUuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN deletedAt INTEGER DEFAULT NULL")
                db.execSQL(
                    """
                    UPDATE trip_entries
                    SET createdAt = startTimestamp,
                        updatedAt = COALESCE(endTimestamp, startTimestamp)
                    """.trimIndent()
                )
                backfillDeterministicUuidV5(db, "trip_entries")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_trip_entries_syncUuid ON trip_entries(syncUuid)")

                // 3. toll_import_batches (já possui importedAt)
                db.execSQL("ALTER TABLE toll_import_batches ADD COLUMN syncUuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE toll_import_batches ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE toll_import_batches ADD COLUMN deletedAt INTEGER DEFAULT NULL")
                db.execSQL("UPDATE toll_import_batches SET updatedAt = importedAt")
                backfillDeterministicUuidV5(db, "toll_import_batches")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_toll_import_batches_syncUuid ON toll_import_batches(syncUuid)")

                // 4. toll_entries (já possui createdAt e updatedAt; NÃO associa viagens nem altera duplicidades)
                db.execSQL("ALTER TABLE toll_entries ADD COLUMN syncUuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE toll_entries ADD COLUMN dedupKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE toll_entries ADD COLUMN associationStatus TEXT NOT NULL DEFAULT 'UNASSOCIATED'")
                db.execSQL("ALTER TABLE toll_entries ADD COLUMN deletedAt INTEGER DEFAULT NULL")
                db.execSQL(
                    """
                    UPDATE toll_entries
                    SET associationStatus = CASE
                        WHEN tripId IS NOT NULL AND EXISTS (SELECT 1 FROM trip_entries t WHERE t.id = toll_entries.tripId) THEN 'ASSOCIATED'
                        ELSE 'UNASSOCIATED'
                    END
                    """.trimIndent()
                )
                backfillTollEntriesSyncAndDedupKey(db)
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_toll_entries_syncUuid ON toll_entries(syncUuid)")
                // Índice intencionalmente NÃO ÚNICO na v11 para não quebrar duplicidades históricas
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_entries_dedupKey ON toll_entries(dedupKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_toll_entries_associationStatus ON toll_entries(associationStatus)")

                // 5. revenue_entries (já possui createdAt e updatedAt; preserva status, totalAmount e receivedAmount)
                db.execSQL("ALTER TABLE revenue_entries ADD COLUMN syncUuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE revenue_entries ADD COLUMN requestedAt INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE revenue_entries ADD COLUMN requestedAmount REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE revenue_entries ADD COLUMN requestBatchCode TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE revenue_entries ADD COLUMN deletedAt INTEGER DEFAULT NULL")
                backfillDeterministicUuidV5(db, "revenue_entries")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_revenue_entries_syncUuid ON revenue_entries(syncUuid)")

                // 6. revenue_payments
                db.execSQL("ALTER TABLE revenue_payments ADD COLUMN syncUuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE revenue_payments ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE revenue_payments ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE revenue_payments ADD COLUMN deletedAt INTEGER DEFAULT NULL")
                db.execSQL("UPDATE revenue_payments SET createdAt = paymentDate, updatedAt = paymentDate")
                backfillDeterministicUuidV5(db, "revenue_payments")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_revenue_payments_syncUuid ON revenue_payments(syncUuid)")

                // 7. fuel_entries (expenseScope histórico estritamente 'PERSONAL')
                db.execSQL("ALTER TABLE fuel_entries ADD COLUMN syncUuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE fuel_entries ADD COLUMN expenseScope TEXT NOT NULL DEFAULT 'PERSONAL'")
                db.execSQL("ALTER TABLE fuel_entries ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE fuel_entries ADD COLUMN deletedAt INTEGER DEFAULT NULL")
                db.execSQL("UPDATE fuel_entries SET updatedAt = timestamp, expenseScope = 'PERSONAL'")
                backfillDeterministicUuidV5(db, "fuel_entries")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_fuel_entries_syncUuid ON fuel_entries(syncUuid)")

                // 8. financial_entries (expenseScope histórico estritamente 'PERSONAL')
                db.execSQL("ALTER TABLE financial_entries ADD COLUMN syncUuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE financial_entries ADD COLUMN expenseScope TEXT NOT NULL DEFAULT 'PERSONAL'")
                db.execSQL("ALTER TABLE financial_entries ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE financial_entries ADD COLUMN deletedAt INTEGER DEFAULT NULL")
                db.execSQL("UPDATE financial_entries SET updatedAt = timestamp, expenseScope = 'PERSONAL'")
                backfillDeterministicUuidV5(db, "financial_entries")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_financial_entries_syncUuid ON financial_entries(syncUuid)")

                // 9. maintenance_entries (expenseScope histórico estritamente 'PERSONAL')
                db.execSQL("ALTER TABLE maintenance_entries ADD COLUMN syncUuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE maintenance_entries ADD COLUMN expenseScope TEXT NOT NULL DEFAULT 'PERSONAL'")
                db.execSQL("ALTER TABLE maintenance_entries ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE maintenance_entries ADD COLUMN deletedAt INTEGER DEFAULT NULL")
                db.execSQL("UPDATE maintenance_entries SET updatedAt = timestamp, expenseScope = 'PERSONAL'")
                backfillDeterministicUuidV5(db, "maintenance_entries")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_maintenance_entries_syncUuid ON maintenance_entries(syncUuid)")

                // 10. Nova tabela km_rate_configs + seed inicial histórico de R$ 0,99/km
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS km_rate_configs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        syncUuid TEXT NOT NULL DEFAULT '',
                        ratePerKm REAL NOT NULL,
                        effectiveFrom INTEGER NOT NULL,
                        effectiveTo INTEGER,
                        notes TEXT NOT NULL DEFAULT '',
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        deletedAt INTEGER,
                        FOREIGN KEY(vehicleId) REFERENCES vehicles(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_km_rate_configs_vehicleId ON km_rate_configs(vehicleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_km_rate_configs_effectiveFrom ON km_rate_configs(effectiveFrom)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_km_rate_configs_syncUuid ON km_rate_configs(syncUuid)")
                seedInitialKmRateConfigs(db)
            }
        }

        private fun backfillDeterministicUuidV5(db: SupportSQLiteDatabase, tableName: String) {
            val ids = mutableListOf<Long>()
            db.query("SELECT id FROM $tableName ORDER BY id ASC").use { cursor ->
                while (cursor.moveToNext()) {
                    ids.add(cursor.getLong(0))
                }
            }
            for (id in ids) {
                val uuid = SyncUuidGenerator.deterministicUuidV5(entityType = tableName, localId = id)
                db.execSQL(
                    "UPDATE $tableName SET syncUuid = ? WHERE id = ?",
                    arrayOf<Any>(uuid, id)
                )
            }
        }

        private fun backfillTollEntriesSyncAndDedupKey(db: SupportSQLiteDatabase) {
            data class TollRow(
                val id: Long,
                val vehicleId: Long,
                val entryOrigin: String,
                val dateText: String,
                val timeText: String,
                val concessionaire: String,
                val highway: String,
                val amount: Double
            )
            val rows = mutableListOf<TollRow>()
            db.query(
                """
                SELECT id, vehicleId, entryOrigin, dateText, timeText, concessionaire, highway, amount
                FROM toll_entries
                ORDER BY id ASC
                """.trimIndent()
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    rows.add(
                        TollRow(
                            id = cursor.getLong(0),
                            vehicleId = cursor.getLong(1),
                            entryOrigin = cursor.getString(2) ?: "VELOE_IMPORT",
                            dateText = cursor.getString(3) ?: "",
                            timeText = cursor.getString(4) ?: "",
                            concessionaire = cursor.getString(5) ?: "",
                            highway = cursor.getString(6) ?: "",
                            amount = cursor.getDouble(7)
                        )
                    )
                }
            }
            for (row in rows) {
                val uuid = SyncUuidGenerator.deterministicUuidV5(entityType = "toll_entries", localId = row.id)
                val dedupKey = TollDedupKeyGenerator.buildDedupKey(
                    vehicleId = row.vehicleId,
                    entryOrigin = row.entryOrigin,
                    dateText = row.dateText,
                    timeText = row.timeText,
                    concessionaire = row.concessionaire,
                    highway = row.highway,
                    amount = row.amount
                )
                db.execSQL(
                    "UPDATE toll_entries SET syncUuid = ?, dedupKey = ? WHERE id = ?",
                    arrayOf<Any>(uuid, dedupKey, row.id)
                )
            }
        }

        private fun seedInitialKmRateConfigs(db: SupportSQLiteDatabase) {
            val vehicleRows = mutableListOf<Pair<Long, Long>>()
            val fallbackNow = System.currentTimeMillis()
            db.query("SELECT id, createdAt FROM vehicles ORDER BY id ASC").use { cursor ->
                while (cursor.moveToNext()) {
                    val vehicleId = cursor.getLong(0)
                    val createdAt = if (!cursor.isNull(1) && cursor.getLong(1) > 0L) cursor.getLong(1) else fallbackNow
                    vehicleRows.add(vehicleId to createdAt)
                }
            }
            for ((vehicleId, createdAt) in vehicleRows) {
                val syncUuid = SyncUuidGenerator.deterministicUuidV5(
                    entityType = "km_rate_configs",
                    localId = vehicleId,
                    extraOrigin = "initial_default_0.99"
                )
                db.execSQL(
                    """
                    INSERT INTO km_rate_configs (
                        vehicleId, syncUuid, ratePerKm, effectiveFrom, effectiveTo, notes, createdAt, updatedAt, deletedAt
                    ) VALUES (?, ?, ?, ?, NULL, ?, ?, ?, NULL)
                    """.trimIndent(),
                    arrayOf<Any>(
                        vehicleId,
                        syncUuid,
                        0.99,
                        0L,
                        "Tarifa padrão histórica inicial (R$ 0,99/km)",
                        createdAt,
                        createdAt
                    )
                )
            }
        }

        /**
         * Migração oficial Room v11 -> v12 (Etapa 13-A do protocolo ADX 1.0).
         *
         * Garantias:
         * - Preserva byte a byte os `syncUuid` históricos das 10 tabelas FINANCIAL_CORE da v11,
         *   rotulando `syncUuidStrategy = 'HISTORICAL_UNVERIFIED_ORIGIN'`.
         * - Inclui metadados de sincronização em `maintenance_plans` e `toll_reimbursement_history`,
         *   atribuindo UUID v4 verificado contra colisões (`MIGRATION_ASSIGNED_V4`) + `UNIQUE INDEX`.
         * - Mantém `measurement_entries` e `alert_records` 100% intactas.
         * - Provisiona as 6 tabelas ADX 1.0 e inicializa o singleton `adx_cursor_state` (id = 1)
         *   sem gerar `adx_outbox_items` sintéticos para dados históricos.
         */
        val MIGRATION_12_13 = object : androidx.room.migration.Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN gpsDistanceKm REAL")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN gpsMaxSpeedKmh REAL")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN gpsMovingTimeMs INTEGER")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN gpsStoppedTimeMs INTEGER")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN odometerRecoveredDistanceKm REAL")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN gpsLastFixTimestampMs INTEGER")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN gpsLossDetectedAtMs INTEGER")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN hasUnmeasuredGpsGap INTEGER")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN distanceSource TEXT")
            }
        }

        val MIGRATION_13_14 = object : androidx.room.migration.Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN fuelReferenceKmL REAL")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN autonomyStartKm REAL")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN autonomyEndKm REAL")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN estimatedDrivingFuelLiters REAL")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN idleTimeMs INTEGER")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN estimatedIdleFuelLiters REAL")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN estimatedTotalFuelLiters REAL")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN fuelTypeAtStart TEXT")
                db.execSQL("ALTER TABLE trip_entries ADD COLUMN fuelEstimateMethod TEXT")
            }
        }

        val MIGRATION_11_12 = object : androidx.room.migration.Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                migrate11To12(db)
            }
        }

        private val FINANCIAL_CORE_V11_SYNCED_TABLES = listOf(
            "vehicles",
            "fuel_entries",
            "financial_entries",
            "maintenance_entries",
            "trip_entries",
            "toll_import_batches",
            "toll_entries",
            "revenue_entries",
            "revenue_payments",
            "km_rate_configs"
        )

        internal fun migrate11To12(
            db: SupportSQLiteDatabase,
            uuidSupplier: () -> String = { SyncUuidGenerator.newUuid() }
        ) {
            // 1. Adiciona syncUuidStrategy às 10 entidades FINANCIAL_CORE existentes sem recalcular syncUuid
            FINANCIAL_CORE_V11_SYNCED_TABLES.forEach { tableName ->
                db.execSQL(
                    "ALTER TABLE `$tableName` ADD COLUMN syncUuidStrategy TEXT NOT NULL DEFAULT '${SyncUuidStrategy.HISTORICAL_UNVERIFIED_ORIGIN}'"
                )
            }

            // 2. Evolui maintenance_plans (2 novas colunas de sync + deletedAt)
            db.execSQL("ALTER TABLE maintenance_plans ADD COLUMN syncUuid TEXT NOT NULL DEFAULT ''")
            db.execSQL(
                "ALTER TABLE maintenance_plans ADD COLUMN syncUuidStrategy TEXT NOT NULL DEFAULT '${SyncUuidStrategy.MIGRATION_ASSIGNED_V4}'"
            )
            db.execSQL("ALTER TABLE maintenance_plans ADD COLUMN deletedAt INTEGER DEFAULT NULL")

            // 3. Evolui toll_reimbursement_history (syncUuid, syncUuidStrategy, updatedAt, deletedAt)
            db.execSQL("ALTER TABLE toll_reimbursement_history ADD COLUMN syncUuid TEXT NOT NULL DEFAULT ''")
            db.execSQL(
                "ALTER TABLE toll_reimbursement_history ADD COLUMN syncUuidStrategy TEXT NOT NULL DEFAULT '${SyncUuidStrategy.MIGRATION_ASSIGNED_V4}'"
            )
            db.execSQL("ALTER TABLE toll_reimbursement_history ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE toll_reimbursement_history ADD COLUMN deletedAt INTEGER DEFAULT NULL")
            db.execSQL("UPDATE toll_reimbursement_history SET updatedAt = changedAt")

            // 4. Carrega todos os syncUuids existentes para prevenção global de colisão na atribuição v4
            val usedUuids = collectAllExistingSyncUuids(db)
            backfillMigrationAssignedUuidV4(db, "maintenance_plans", usedUuids, uuidSupplier)
            backfillMigrationAssignedUuidV4(db, "toll_reimbursement_history", usedUuids, uuidSupplier)

            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_maintenance_plans_syncUuid ON maintenance_plans(syncUuid)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_toll_reimbursement_history_syncUuid ON toll_reimbursement_history(syncUuid)")

            // 5. Cria as 6 novas tabelas estruturais do protocolo ADX 1.0
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `adx_tx_log` (
                    `changeSeq` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `txOrigin` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `txStatus` TEXT NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_adx_tx_log_txStatus` ON `adx_tx_log` (`txStatus`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_adx_tx_log_createdAt` ON `adx_tx_log` (`createdAt`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `adx_outbox_items` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `changeId` TEXT NOT NULL,
                    `changeSeq` INTEGER NOT NULL,
                    `entityType` TEXT NOT NULL,
                    `entitySyncUuid` TEXT NOT NULL,
                    `operation` TEXT NOT NULL,
                    `recordVersion` INTEGER NOT NULL DEFAULT 1,
                    `itemDigestSha256` TEXT NOT NULL,
                    `payloadCanonicalJson` TEXT,
                    `changedAt` INTEGER NOT NULL DEFAULT 0,
                    `ackStatus` TEXT NOT NULL DEFAULT 'PENDING',
                    `ackCode` TEXT,
                    `ackMessage` TEXT,
                    `ackedAt` INTEGER,
                    `packageIdLastSent` TEXT,
                    FOREIGN KEY(`changeSeq`) REFERENCES `adx_tx_log`(`changeSeq`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_adx_outbox_items_changeId` ON `adx_outbox_items` (`changeId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_adx_outbox_items_changeSeq` ON `adx_outbox_items` (`changeSeq`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_adx_outbox_items_entityType_entitySyncUuid` ON `adx_outbox_items` (`entityType`, `entitySyncUuid`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_adx_outbox_items_ackStatus` ON `adx_outbox_items` (`ackStatus`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_adx_outbox_items_packageIdLastSent` ON `adx_outbox_items` (`packageIdLastSent`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `adx_tombstones` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `changeId` TEXT NOT NULL,
                    `changeSeq` INTEGER NOT NULL,
                    `entityType` TEXT NOT NULL,
                    `entitySyncUuid` TEXT NOT NULL,
                    `parentEntityType` TEXT,
                    `parentSyncUuid` TEXT,
                    `cascadeDepth` INTEGER NOT NULL DEFAULT 0,
                    `deletedAt` INTEGER NOT NULL,
                    `itemDigestSha256` TEXT NOT NULL,
                    FOREIGN KEY(`changeSeq`) REFERENCES `adx_tx_log`(`changeSeq`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_adx_tombstones_changeSeq_entityType_entitySyncUuid` ON `adx_tombstones` (`changeSeq`, `entityType`, `entitySyncUuid`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_adx_tombstones_entityType_entitySyncUuid` ON `adx_tombstones` (`entityType`, `entitySyncUuid`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_adx_tombstones_changeId` ON `adx_tombstones` (`changeId`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `adx_cursor_state` (
                    `id` INTEGER NOT NULL,
                    `deviceInstanceUuid` TEXT NOT NULL,
                    `syncEpochUuid` TEXT NOT NULL,
                    `lastConfirmedChangeSeq` INTEGER NOT NULL DEFAULT 0,
                    `lastExportedChangeSeq` INTEGER NOT NULL DEFAULT 0,
                    `lastFullExportAt` INTEGER,
                    `lastIncrementalExportAt` INTEGER,
                    `lastReceiptAt` INTEGER,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `adx_packages` (
                    `packageId` TEXT NOT NULL,
                    `traceId` TEXT NOT NULL,
                    `syncType` TEXT NOT NULL,
                    `protocolVersion` TEXT NOT NULL,
                    `profile` TEXT NOT NULL,
                    `syncEpochUuid` TEXT NOT NULL,
                    `rootDigest` TEXT NOT NULL,
                    `zipFileSha256` TEXT NOT NULL,
                    `fileName` TEXT NOT NULL,
                    `filePath` TEXT NOT NULL,
                    `cursorStart` INTEGER NOT NULL,
                    `cursorEnd` INTEGER NOT NULL,
                    `itemCount` INTEGER NOT NULL,
                    `tombstoneCount` INTEGER NOT NULL,
                    `status` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `sharedAt` INTEGER,
                    `validatedAt` INTEGER,
                    `diagnosticMessage` TEXT,
                    PRIMARY KEY(`packageId`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_adx_packages_traceId` ON `adx_packages` (`traceId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_adx_packages_createdAt` ON `adx_packages` (`createdAt`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_adx_packages_status` ON `adx_packages` (`status`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `adx_consumed_receipts` (
                    `receiptId` TEXT NOT NULL,
                    `packageId` TEXT NOT NULL,
                    `traceId` TEXT NOT NULL DEFAULT '',
                    `peerDeviceUuid` TEXT NOT NULL,
                    `peerKeyFingerprint` TEXT NOT NULL,
                    `receiptRootSha256` TEXT NOT NULL,
                    `overallStatus` TEXT NOT NULL DEFAULT 'CONFIRMED',
                    `confirmedCursor` INTEGER NOT NULL DEFAULT 0,
                    `acceptedCount` INTEGER NOT NULL DEFAULT 0,
                    `duplicateCount` INTEGER NOT NULL DEFAULT 0,
                    `supersededCount` INTEGER NOT NULL DEFAULT 0,
                    `rejectedCount` INTEGER NOT NULL DEFAULT 0,
                    `conflictCount` INTEGER NOT NULL DEFAULT 0,
                    `diagnosticSummary` TEXT NOT NULL DEFAULT '',
                    `consumedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`receiptId`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_adx_consumed_receipts_packageId` ON `adx_consumed_receipts` (`packageId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_adx_consumed_receipts_consumedAt` ON `adx_consumed_receipts` (`consumedAt`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `adx_pairing_keys` (
                    `keyId` TEXT NOT NULL,
                    `role` TEXT NOT NULL,
                    `peerAppName` TEXT NOT NULL DEFAULT '',
                    `algorithm` TEXT NOT NULL,
                    `publicKeySpkiBase64` TEXT NOT NULL,
                    `fingerprintSha256` TEXT NOT NULL,
                    `keystoreAlias` TEXT,
                    `pairedAt` INTEGER NOT NULL,
                    `revokedAt` INTEGER,
                    PRIMARY KEY(`keyId`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_adx_pairing_keys_fingerprintSha256` ON `adx_pairing_keys` (`fingerprintSha256`)")

            // 6. Inicializa singleton adx_cursor_state (id = 1) com UUIDs v4 novos e cursores em 0
            val deviceInstanceUuid = SyncUuidGenerator.generateUniqueUuidV4(usedUuids, uuidSupplier = uuidSupplier)
            val syncEpochUuid = SyncUuidGenerator.generateUniqueUuidV4(usedUuids, uuidSupplier = uuidSupplier)
            db.execSQL(
                """
                INSERT OR IGNORE INTO adx_cursor_state (
                    id, deviceInstanceUuid, syncEpochUuid, lastConfirmedChangeSeq,
                    lastExportedChangeSeq, lastFullExportAt, lastIncrementalExportAt, lastReceiptAt
                ) VALUES (1, ?, ?, 0, 0, NULL, NULL, NULL)
                """.trimIndent(),
                arrayOf<Any>(deviceInstanceUuid, syncEpochUuid)
            )
        }

        private fun collectAllExistingSyncUuids(db: SupportSQLiteDatabase): MutableSet<String> {
            val collected = mutableSetOf<String>()
            FINANCIAL_CORE_V11_SYNCED_TABLES.forEach { tableName ->
                db.query("SELECT syncUuid FROM `$tableName`").use { cursor ->
                    while (cursor.moveToNext()) {
                        val raw = if (!cursor.isNull(0)) cursor.getString(0)?.trim().orEmpty() else ""
                        if (raw.isNotEmpty()) {
                            collected.add(raw.lowercase(Locale.US))
                        }
                    }
                }
            }
            return collected
        }

        private fun backfillMigrationAssignedUuidV4(
            db: SupportSQLiteDatabase,
            tableName: String,
            usedUuids: MutableSet<String>,
            uuidSupplier: () -> String
        ) {
            val ids = mutableListOf<Long>()
            db.query("SELECT id FROM `$tableName` ORDER BY id ASC").use { cursor ->
                while (cursor.moveToNext()) {
                    ids.add(cursor.getLong(0))
                }
            }
            for (id in ids) {
                val uuidV4 = SyncUuidGenerator.generateUniqueUuidV4(
                    existingUuids = usedUuids,
                    uuidSupplier = uuidSupplier
                )
                db.execSQL(
                    "UPDATE `$tableName` SET syncUuid = ?, syncUuidStrategy = ? WHERE id = ?",
                    arrayOf<Any>(uuidV4, SyncUuidStrategy.MIGRATION_ASSIGNED_V4, id)
                )
            }
            db.query("SELECT COUNT(*) FROM `$tableName` WHERE syncUuid IS NULL OR TRIM(syncUuid) = ''").use { cursor ->
                if (!cursor.moveToFirst() || cursor.getInt(0) != 0) {
                    throw IllegalStateException("Falha na verificação pós-backfill de syncUuid em $tableName.")
                }
            }
        }

        fun getInstance(context: Context): AutovexDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val instance = openOrMigrateDatabase(
                        context = context.applicationContext,
                        databaseName = AppConstants.DATABASE_NAME
                    )
                    INSTANCE = instance
                    instance
                }
            }
        }

        internal fun openOrMigrateDatabase(
            context: Context,
            databaseName: String,
            backupDirOverride: File? = null,
            allowMainThreadQueries: Boolean = false
        ): AutovexDatabase {
            val appContext = context.applicationContext
            // Bloqueio estrito pré-migração: se existir banco v1..v11 e o backup binário falhar,
            // a abertura/migração para Room v14 não é iniciada.
            val preBackupResult = PreMigrationDatabaseBackup.createBackupIfUpgradingFromLowerVersion(
                context = appContext,
                databaseName = databaseName,
                targetVersion = 14,
                backupDirOverride = backupDirOverride
            )
            if (preBackupResult.isFailure) {
                val cause = preBackupResult.exceptionOrNull()
                Log.e(
                    "AutovexDatabase",
                    "Backup binário pré-migração obrigatório falhou; migração para v14 bloqueada.",
                    cause
                )
                throw IllegalStateException(
                    "Backup binário pré-migração obrigatório falhou antes da migração para Room v14: ${cause?.message ?: "erro desconhecido"}",
                    cause
                )
            }

            val builder = Room.databaseBuilder(
                appContext,
                AutovexDatabase::class.java,
                databaseName
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            INSTANCE?.let { dbInstance ->
                                if (dbInstance.openHelper.databaseName == databaseName) {
                                    dbInstance.seedInitialData()
                                }
                            }
                        }
                    }
                })
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                    MIGRATION_9_10,
                    MIGRATION_10_11,
                    MIGRATION_11_12,
                    MIGRATION_12_13,
                    MIGRATION_13_14
                )
            if (allowMainThreadQueries) {
                builder.allowMainThreadQueries()
            }
            return builder.build()
        }
    }

    suspend fun seedInitialData() {
        val now = System.currentTimeMillis()
        if (vehicleDao().getVehicleCount() == 0) {
            val initialVehicle = VehicleEntity(
                id = AppConstants.SINGLE_VEHICLE_ID,
                brand = AppConstants.DEFAULT_VEHICLE_BRAND,
                model = AppConstants.DEFAULT_VEHICLE_MODEL,
                year = AppConstants.DEFAULT_VEHICLE_YEAR,
                plate = AppConstants.DEFAULT_VEHICLE_PLATE,
                vin = "",
                fuelType = AppConstants.DEFAULT_VEHICLE_FUEL_TYPE,
                tankCapacityLiters = AppConstants.DEFAULT_VEHICLE_TANK_CAPACITY,
                initialOdometer = AppConstants.DEFAULT_VEHICLE_INITIAL_KM,
                currentOdometer = AppConstants.DEFAULT_VEHICLE_INITIAL_KM,
                notes = "Veículo principal monitorado pelo AUTOVEX 2.0",
                createdAt = now,
                updatedAt = now,
                syncUuid = SyncUuidGenerator.deterministicUuidV5("vehicles", AppConstants.SINGLE_VEHICLE_ID),
                syncUuidStrategy = SyncUuidStrategy.LEGACY_DETERMINISTIC_V5
            )
            vehicleDao().insertOrUpdate(initialVehicle)
        }
        if (maintenancePlanDao().getCountSync() == 0) {
            maintenancePlanDao().insertAll(DefaultMaintenanceCatalog.createUnconfiguredDefaultPlans())
        }
        if (kmRateConfigDao().getCountSync() == 0) {
            kmRateConfigDao().insert(
                KmRateConfigEntity(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    syncUuid = SyncUuidGenerator.deterministicUuidV5(
                        entityType = "km_rate_configs",
                        localId = AppConstants.SINGLE_VEHICLE_ID,
                        extraOrigin = "initial_default_0.99"
                    ),
                    syncUuidStrategy = SyncUuidStrategy.LEGACY_DETERMINISTIC_V5,
                    ratePerKm = 0.99,
                    effectiveFrom = 0L,
                    effectiveTo = null,
                    notes = "Tarifa padrão histórica inicial (R$ 0,99/km)",
                    createdAt = now,
                    updatedAt = now,
                    deletedAt = null
                )
            )
        }
        if (adxDao().getCursorState() == null) {
            val deviceUuid = SyncUuidGenerator.newUuid()
            var epochUuid = SyncUuidGenerator.newUuid()
            while (epochUuid == deviceUuid) {
                epochUuid = SyncUuidGenerator.newUuid()
            }
            adxDao().insertCursorStateIfAbsent(
                AdxCursorStateEntity(
                    id = 1,
                    deviceInstanceUuid = deviceUuid,
                    syncEpochUuid = epochUuid,
                    lastConfirmedChangeSeq = 0L,
                    lastExportedChangeSeq = 0L,
                    lastFullExportAt = null,
                    lastIncrementalExportAt = null,
                    lastReceiptAt = null
                )
            )
        }
    }
}
