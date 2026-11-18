package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.core.constants.AppConstants
import com.example.database.dao.AlertDao
import com.example.database.dao.FinancialDao
import com.example.database.dao.FuelDao
import com.example.database.dao.MaintenanceDao
import com.example.database.dao.MaintenancePlanDao
import com.example.database.dao.MeasurementDao
import com.example.database.dao.RevenueDao
import com.example.database.dao.TollDao
import com.example.database.dao.TripDao
import com.example.database.dao.VehicleDao
import com.example.database.entity.AlertRecordEntity
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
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
        RevenuePaymentEntity::class
    ],
    version = 10,
    exportSchema = false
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

        fun getInstance(context: Context): AutovexDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AutovexDatabase::class.java,
                    AppConstants.DATABASE_NAME
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                getInstance(context).seedInitialData()
                            }
                        }
                    })
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }

    suspend fun seedInitialData() {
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
                notes = "Veículo principal monitorado pelo AUTOVEX 2.0"
            )
            vehicleDao().insertOrUpdate(initialVehicle)
        }
        if (maintenancePlanDao().getCountSync() == 0) {
            maintenancePlanDao().insertAll(DefaultMaintenanceCatalog.createUnconfiguredDefaultPlans())
        }
    }
}
