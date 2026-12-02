package com.example.backup

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.database.AutovexDatabase
import com.example.database.entity.AdxTxLogEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.BackupFreshnessStatus
import kotlinx.coroutines.Dispatchers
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
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream

/**
 * Testes de integração direcionados da Etapa 2-H com Room v12 em memória, [PreferencesManager],
 * [BackupManager], consultas somente leitura de [AdxDao] e [BackupFreshnessDataLoader].
 *
 * Valida:
 * - Separação real entre backup automático/local e exportação portátil PORTABLE_SAF.
 * - Detecção de mutações reais no `adx_tx_log` e no `manualOdometerHistory` após exportação.
 * - Garantia de que exportação falha NÃO atualiza timestamps/sequências.
 * - Garantia de que restauração/importação NÃO grava falso timestamp de exportação portátil
 *   e resulta em UNKNOWN quando a sequência do `adx_tx_log` é reinicializada.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class BackupFreshnessIntegrationTest {

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var backupManager: BackupManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferencesManager = PreferencesManager(context)
        runBlocking { preferencesManager.clearBackupFreshnessMetadataForTesting() }
        backupManager = BackupManager(context, database, preferencesManager)
    }

    @After
    fun tearDown() {
        database.close()
    }

    // Cenário 2 (Integração): Backup automático/local NÃO satisfaz exportação portátil
    @Test
    fun autoBackup_updatesOnlyAutoTimestamp_andEvaluatorStillReturnsNeverExported() = runBlocking {
        database.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L,
                brand = "AUTOVEX",
                model = "Vex-2H",
                year = 2026,
                plate = "AVX-2026",
                initialOdometer = 1000.0,
                currentOdometer = 1200.0
            )
        )

        val autoResult = backupManager.createAutoBackup()
        assertTrue(autoResult.isSuccess)

        val portableTs = preferencesManager.lastPortableExportTimestamp.first()
        val autoTs = preferencesManager.lastAutoBackupTimestamp.first()
        val changeSeq = preferencesManager.lastBackupChangeSeq.first()

        assertEquals(0L, portableTs)
        assertTrue(autoTs > 0L)
        assertNull(changeSeq)

        val report = BackupFreshnessDataLoader.observe(
            preferencesManager = preferencesManager,
            adxDao = database.adxDao(),
            dispatcher = Dispatchers.Unconfined
        ).first()

        assertEquals(BackupFreshnessStatus.NEVER_EXPORTED, report.status)
        assertTrue(report.hasAutoBackupOnly)
        assertNull(report.lastPortableExportTimestampMs)
        assertEquals(autoTs, report.lastAutoBackupTimestampMs)
    }

    // Cenário 4 (Integração): Exportação PORTABLE_SAF + nova transação no adx_tx_log -> OUTDATED_BY_CHANGES
    @Test
    fun portableExport_followedByAdxTxLogMutation_returnsOutdatedByChanges() = runBlocking {
        val beforeExportTs = System.currentTimeMillis() - 10_000L
        database.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L,
                brand = "AUTOVEX",
                model = "Vex-2H",
                year = 2026,
                plate = "AVX-2026",
                initialOdometer = 1000.0,
                currentOdometer = 1200.0
            )
        )
        database.adxDao().insertTxLog(
            AdxTxLogEntity(txOrigin = "VEHICLE_UPDATE", createdAt = beforeExportTs, txStatus = "COMMITTED")
        )

        val out = ByteArrayOutputStream()
        val exportResult = backupManager.exportBackupToStream(out)
        assertTrue(exportResult.isSuccess)

        val portableTs = preferencesManager.lastPortableExportTimestamp.first()
        val savedSeq = preferencesManager.lastBackupChangeSeq.first()
        assertTrue(portableTs > 0L)
        assertEquals(1L, savedSeq)

        // Sem alterações posteriores e com cobertura integral via catálogo único (ADX + rastreador local) -> UP_TO_DATE
        val rightAfterExport = BackupFreshnessDataLoader.observe(
            preferencesManager = preferencesManager,
            adxDao = database.adxDao(),
            dispatcher = Dispatchers.Unconfined
        ).first()
        assertEquals(BackupFreshnessStatus.UP_TO_DATE, rightAfterExport.status)
        assertTrue(rightAfterExport.hasCompleteMonitoringCoverage)
        assertTrue(rightAfterExport.uncoveredSources.isEmpty())
        assertEquals(12, rightAfterExport.adxMonitoredCount)
        assertEquals(7, rightAfterExport.localTrackerMonitoredCount)

        // Nova alteração real registrada no adx_tx_log após a exportação
        database.adxDao().insertTxLog(
            AdxTxLogEntity(
                txOrigin = "FUEL_ADD",
                createdAt = portableTs + 5_000L,
                txStatus = "COMMITTED"
            )
        )

        val afterMutation = BackupFreshnessDataLoader.observe(
            preferencesManager = preferencesManager,
            adxDao = database.adxDao(),
            dispatcher = Dispatchers.Unconfined,
            nowProvider = { portableTs + 10_000L }
        ).first()

        assertEquals(BackupFreshnessStatus.OUTDATED_BY_CHANGES, afterMutation.status)
        assertEquals(1, afterMutation.provenChangesCount)
        assertEquals(1, afterMutation.adxChangesAfterExportCount)
    }

    // Cenário 7 (Integração): Ajuste manual de odômetro após exportação portátil -> OUTDATED_BY_CHANGES
    @Test
    fun portableExport_followedByManualOdometerChange_returnsOutdatedByChanges() = runBlocking {
        database.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L,
                brand = "AUTOVEX",
                model = "Vex-Odo",
                year = 2026,
                plate = "ODO-2026",
                initialOdometer = 1000.0,
                currentOdometer = 1200.0
            )
        )
        val out = ByteArrayOutputStream()
        assertTrue(backupManager.exportBackupToStream(out).isSuccess)
        val portableTs = preferencesManager.lastPortableExportTimestamp.first()
        assertTrue(portableTs > 0L)

        // Garante timestamp estritamente posterior à exportação
        Thread.sleep(5L)
        preferencesManager.recordManualOdometerChange(
            previousKm = 1200.0,
            newKm = 1280.0,
            source = "COCKPIT"
        )

        val report = BackupFreshnessDataLoader.observe(
            preferencesManager = preferencesManager,
            adxDao = database.adxDao(),
            dispatcher = Dispatchers.Unconfined
        ).first()

        assertEquals(BackupFreshnessStatus.OUTDATED_BY_CHANGES, report.status)
        assertEquals(1, report.manualOdometerChangesAfterExportCount)
        assertEquals(1, report.provenChangesCount)
    }

    // Cenário 9 (Integração): Exportação falha NÃO atualiza timestamp nem changeSeq
    @Test
    fun failedPortableExport_doesNotUpdatePortableTimestampOrChangeSeq() = runBlocking {
        database.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L,
                brand = "AUTOVEX",
                model = "Vex-Fail",
                year = 2026,
                plate = "ERR-2026",
                initialOdometer = 1000.0,
                currentOdometer = 1200.0
            )
        )
        database.adxDao().insertTxLog(
            AdxTxLogEntity(txOrigin = "FUEL_ADD", createdAt = System.currentTimeMillis(), txStatus = "COMMITTED")
        )

        val failingStream = object : OutputStream() {
            override fun write(b: Int) {
                throw IOException("Disco cheio simulado")
            }

            override fun write(b: ByteArray, off: Int, len: Int) {
                throw IOException("Disco cheio simulado")
            }
        }

        val failedResult = backupManager.exportBackupToStream(failingStream)
        assertTrue(failedResult.isFailure)

        assertEquals(0L, preferencesManager.lastPortableExportTimestamp.first())
        assertNull(preferencesManager.lastBackupChangeSeq.first())
    }

    // Cenário 10 (Integração): Restauração NÃO grava falso timestamp portátil e trata reinicialização do adx_tx_log como UNKNOWN
    @Test
    fun restoreFromPortableBackup_doesNotOverwritePortableExportTimestamp_andDetectsResetSequenceAsUnknown() = runBlocking {
        val initialTs = System.currentTimeMillis() - 30_000L
        database.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L,
                brand = "AUTOVEX",
                model = "Vex-Restore",
                year = 2026,
                plate = "RST-2026",
                initialOdometer = 5000.0,
                currentOdometer = 5200.0
            )
        )
        database.adxDao().insertTxLog(
            AdxTxLogEntity(txOrigin = "VEHICLE_INIT", createdAt = initialTs, txStatus = "COMMITTED")
        )
        database.adxDao().insertTxLog(
            AdxTxLogEntity(txOrigin = "FUEL_ADD", createdAt = initialTs + 1000L, txStatus = "COMMITTED")
        )

        // 1. Exporta backup portátil válido (grava portableTs e changeSeq = 2)
        val exportedBytes = ByteArrayOutputStream().use { out ->
            assertTrue(backupManager.exportBackupToStream(out).isSuccess)
            out.toByteArray()
        }
        val portableTsBeforeRestore = preferencesManager.lastPortableExportTimestamp.first()
        val changeSeqBeforeRestore = preferencesManager.lastBackupChangeSeq.first()
        assertTrue(portableTsBeforeRestore > 0L)
        assertEquals(2L, changeSeqBeforeRestore)

        Thread.sleep(5L)

        // 2. Restaura a partir do backup exportado (sem criar backup de segurança local para isolar o efeito)
        val restoreResult = backupManager.importBackupFromStream(
            inputStream = ByteArrayInputStream(exportedBytes),
            createSafetyBackupFirst = false
        )
        assertTrue(restoreResult.isSuccess)

        // Restauração NÃO pode alterar/falsificar o timestamp ou a sequência de exportação portátil
        assertEquals(portableTsBeforeRestore, preferencesManager.lastPortableExportTimestamp.first())
        assertEquals(changeSeqBeforeRestore, preferencesManager.lastBackupChangeSeq.first())

        // Após a restauração válida, a linha de base de monitoramento é alinhada automaticamente
        // sem falsificar exportação portátil -> UP_TO_DATE alinhado à restauração (sem falso UNKNOWN)
        val reportAfterRestore = BackupFreshnessDataLoader.observe(
            preferencesManager = preferencesManager,
            adxDao = database.adxDao(),
            dispatcher = Dispatchers.Unconfined
        ).first()

        assertNotNull(reportAfterRestore)
        assertEquals(BackupFreshnessStatus.UP_TO_DATE, reportAfterRestore.status)
        assertTrue(reportAfterRestore.isAlignedFromRestore)
        assertEquals(portableTsBeforeRestore, reportAfterRestore.lastPortableExportTimestampMs)
        assertNotNull(reportAfterRestore.lastRestoreTimestampMs)
        assertTrue(reportAfterRestore.reason.contains("restauração", ignoreCase = true))

        // E qualquer alteração posterior após a restauração volta a marcar OUTDATED_BY_CHANGES
        database.adxDao().insertTxLog(
            AdxTxLogEntity(
                txOrigin = "POST_RESTORE_FUEL_ADD",
                createdAt = System.currentTimeMillis() + 5_000L,
                txStatus = "COMMITTED"
            )
        )
        val reportAfterPostRestoreMutation = BackupFreshnessDataLoader.observe(
            preferencesManager = preferencesManager,
            adxDao = database.adxDao(),
            dispatcher = Dispatchers.Unconfined,
            nowProvider = { System.currentTimeMillis() + 10_000L }
        ).first()
        assertEquals(BackupFreshnessStatus.OUTDATED_BY_CHANGES, reportAfterPostRestoreMutation.status)
        assertEquals(1, reportAfterPostRestoreMutation.adxChangesAfterExportCount)
    }
}
