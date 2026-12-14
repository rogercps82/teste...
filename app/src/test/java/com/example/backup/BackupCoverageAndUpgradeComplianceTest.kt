package com.example.backup

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.adx.AdxProtocol
import com.example.core.constants.AppConstants
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.KmRateConfigRepositoryImpl
import com.example.data.repository.MaintenanceRepositoryImpl
import com.example.data.repository.MeasurementRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.SyncUuidGenerator
import com.example.database.entity.AlertRecordEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.KmRateConfigEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.MeasurementEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.BackupFreshnessStatus
import com.example.domain.model.BackupSourceCatalog
import com.example.domain.model.BarAutonomyCalibrationEngine
import com.example.domain.model.BarAutonomySimulationRecord
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.ComponentThresholdConfig
import com.example.domain.model.SimulationCalibrationStatus
import com.example.features.alerts.AlertsViewModel
import com.example.maintenance.MaintenanceNotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/**
 * Suíte obrigatória A, B, C, D e E de conformidade de cobertura de backup, rastreador local,
 * isolamento do protocolo ADX 1.0 e compatibilidade de atualização por cima (in-place upgrade).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class BackupCoverageAndUpgradeComplianceTest {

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
        runBlocking {
            preferencesManager.clearBackupFreshnessMetadataForTesting()
            preferencesManager.clearBarAutonomySimulationsForTesting()
            preferencesManager.withLocalTrackingSuppressed {
                preferencesManager.saveAllLimits(emptyMap(), recordChange = false)
                preferencesManager.setAutoBackupEnabled(true, recordChange = false)
                preferencesManager.setMaintenanceAlertsEnabled(true, recordChange = false)
                preferencesManager.setConsumptionAlertsEnabled(true, recordChange = false)
                preferencesManager.setCostAlertsEnabled(true, recordChange = false)
                preferencesManager.restoreTripPreferences("", emptySet())
                preferencesManager.restoreManualTollAssignments(emptySet())
                preferencesManager.restoreManualOdometerHistory(emptyList())
            }
            preferencesManager.clearBackupFreshnessMetadataForTesting()
        }
        backupManager = BackupManager(context, database, preferencesManager)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun seedVehicleAndFuel(): Pair<VehicleEntity, FuelEntryEntity> {
        val now = System.currentTimeMillis() - 60_000L
        val vehicle = VehicleEntity(
            id = AppConstants.SINGLE_VEHICLE_ID,
            brand = "AUTOVEX",
            model = "Commander",
            year = 2026,
            plate = "AVX-2026",
            tankCapacityLiters = 52.0,
            initialOdometer = 10_000.0,
            currentOdometer = 12_500.0,
            createdAt = now - 86_400_000L,
            updatedAt = now
        )
        database.vehicleDao().insertOrUpdate(vehicle)

        val fuelUuid = SyncUuidGenerator.newUuid()
        val fuel = FuelEntryEntity(
            id = 10L,
            vehicleId = AppConstants.SINGLE_VEHICLE_ID,
            timestamp = now,
            odometer = 12_500.0,
            liters = 26.0,
            pricePerLiter = 5.89,
            totalPrice = 153.14,
            fuelType = "Gasolina Comum",
            gasStation = "Posto Central",
            isFullTank = true,
            syncUuid = fuelUuid,
            updatedAt = now
        )
        database.fuelDao().insertAll(listOf(fuel))
        return vehicle to fuel
    }

    private suspend fun exportPortableAndAssertUpToDate(): ByteArray {
        val out = ByteArrayOutputStream()
        val result = backupManager.exportBackupToStream(out)
        assertTrue("Exportação portátil falhou: ${result.exceptionOrNull()}", result.isSuccess)
        val report = BackupFreshnessDataLoader.observe(
            preferencesManager = preferencesManager,
            adxDao = database.adxDao(),
            dispatcher = Dispatchers.Unconfined
        ).first()
        assertEquals(BackupFreshnessStatus.UP_TO_DATE, report.status)
        assertTrue(report.hasCompleteMonitoringCoverage)
        assertTrue(report.uncoveredSources.isEmpty())
        assertEquals(12, report.adxMonitoredCount)
        assertEquals(7, report.localTrackerMonitoredCount)
        return out.toByteArray()
    }

    // ============================================================================================
    // TESTE A — Preservação de identidade, DataStore, 9 barras e compatibilidade in-place
    // ============================================================================================
    @Test
    fun testA_inPlaceUpgradePreservesDataStoreCalibrationOdometerAndGracefullyUpgradesBaseline(): Unit = runBlocking {
        // 1. Invariantes de identidade e contratos preservados
        assertEquals("autovex_preferences", AppConstants.DATASTORE_NAME)
        assertEquals(10, BackupManager.CURRENT_SCHEMA_VERSION)
        assertEquals(12, BackupManager.SUPPORTED_ROOM_VERSION)

        val (_, fuel) = seedVehicleAndFuel()
        val now = System.currentTimeMillis() - 10_000L
        val fuelKey = ChartsAdvancedAnalytics.fuelKey("Gasolina Comum")
        val barRecord = BarAutonomySimulationRecord(
            id = "bar_sim_in_place_1",
            timestampMs = now - 5_000L,
            selectedBars = 4,
            fuelName = "Gasolina Comum",
            fuelKey = fuelKey,
            initialEstimatedLiters = 23.1,
            estimatedAutonomyKm = 277.2,
            avgConsumptionKmPerLiter = 12.0,
            tankCapacityLiters = 52.0,
            associatedRefuelId = fuel.id,
            associatedRefuelSyncUuid = fuel.syncUuid,
            observedLiters = 26.0,
            status = SimulationCalibrationStatus.CALIBRADA
        )

        preferencesManager.saveBarAutonomySimulations(listOf(barRecord))
        preferencesManager.saveBarAutonomyLastSelection(4, "Gasolina Comum")
        preferencesManager.recordManualOdometerChange(12_400.0, 12_500.0, "COCKPIT", timestamp = now)
        preferencesManager.saveComponentLimit(
            ComponentThresholdConfig(
                componentId = "TIRE_FL",
                unit = "PSI",
                criticalMin = 26.0,
                attentionMin = 30.0,
                attentionMax = 36.0,
                criticalMax = 40.0
            )
        )
        preferencesManager.setHomeAddress("Rua das Palmeiras, 120")
        preferencesManager.markDayClosed("2026-11-28")
        preferencesManager.setTollManuallyAssigned(77L, true)

        // Simula reabertura do app após atualização por cima (nova instância do PreferencesManager no mesmo DataStore)
        val reopenedPrefs = PreferencesManager(context)
        val barSnapshot = reopenedPrefs.readBarAutonomySnapshotStrict()
        assertEquals(1, barSnapshot.records.size)
        assertEquals("bar_sim_in_place_1", barSnapshot.records.first().id)
        assertEquals(fuel.syncUuid, barSnapshot.records.first().associatedRefuelSyncUuid)
        assertEquals(4, barSnapshot.lastBars)
        assertEquals("Gasolina Comum", barSnapshot.lastFuel)
        assertEquals(1, reopenedPrefs.manualOdometerHistory.first().size)
        assertTrue(reopenedPrefs.telemetryLimits.first().containsKey("TIRE_FL"))
        assertEquals("Rua das Palmeiras, 120", reopenedPrefs.homeAddress.first())
        assertTrue("2026-11-28" in reopenedPrefs.closedDays.first())
        assertTrue(77L in reopenedPrefs.getManuallyAssignedTollIdsSync())

        // Simula exportação legada feita antes da ativação do rastreador local e valida nova exportação integral
        reopenedPrefs.clearBackupFreshnessMetadataForTesting()
        reopenedPrefs.recordPortableExportSuccess(timestamp = now, changeSeq = 0L, localChangeSeq = 0L)
        val exported = exportPortableAndAssertUpToDate()
        assertTrue(exported.isNotEmpty())
    }

    // ============================================================================================
    // TESTE B — Exportação e restauração completa + telemetry_limits vazio + retrocompatibilidade
    // ============================================================================================
    @Test
    fun testB_fullExportRestore_emptyTelemetryLimitsClearsStale_andBackwardCompatibility() = runBlocking {
        val (_, fuel) = seedVehicleAndFuel()
        val now = System.currentTimeMillis() - 5_000L

        val measRepo = MeasurementRepositoryImpl(database, preferencesManager)
        val kmRateRepo = KmRateConfigRepositoryImpl(database)

        measRepo.addMeasurement(
            MeasurementEntity(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                timestamp = now,
                odometer = 12_500.0,
                measurementType = "PRESSÃO PNEUS",
                componentId = "TIRE_FL",
                value = 32.0,
                unit = "PSI",
                status = "NORMAL",
                notes = "Calibrado frio"
            )
        )
        kmRateRepo.saveRateConfig(
            KmRateConfigEntity(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                ratePerKm = 1.25,
                effectiveFrom = now - 86_400_000L,
                notes = "Tarifa corporativa 2026"
            )
        )
        database.alertDao().insert(
            AlertRecordEntity(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                alertKey = "MAINT_OIL_DUE",
                category = "MAINTENANCE",
                severity = "ATTENTION",
                title = "Troca de óleo próxima",
                description = "Faltam 400 km",
                recommendation = "Agendar oficina",
                isResolved = false,
                createdAt = now
            )
        )
        val fuelKey = ChartsAdvancedAnalytics.fuelKey("Gasolina Comum")
        preferencesManager.saveBarAutonomySimulations(
            listOf(
                BarAutonomySimulationRecord(
                    id = "bar_rec_1",
                    timestampMs = now - 2_000L,
                    selectedBars = 5,
                    fuelName = "Gasolina Comum",
                    fuelKey = fuelKey,
                    initialEstimatedLiters = 28.8,
                    estimatedAutonomyKm = 345.6,
                    avgConsumptionKmPerLiter = 12.0,
                    tankCapacityLiters = 52.0,
                    associatedRefuelId = fuel.id,
                    associatedRefuelSyncUuid = fuel.syncUuid,
                    observedLiters = 26.0,
                    status = SimulationCalibrationStatus.CALIBRADA
                )
            )
        )
        preferencesManager.saveBarAutonomyLastSelection(5, "Gasolina Comum")
        preferencesManager.recordManualOdometerChange(12_300.0, 12_500.0, "COCKPIT", timestamp = now)
        preferencesManager.saveComponentLimit(
            ComponentThresholdConfig(
                componentId = "BATTERY",
                unit = "V",
                criticalMin = 11.8,
                attentionMin = 12.2,
                attentionMax = 14.6,
                criticalMax = 15.0
            )
        )

        // 1. Exporta backup completo e valida estrutura JSON + preview
        val exportedBytes = exportPortableAndAssertUpToDate()
        val exportedJson = JSONObject(String(exportedBytes, Charsets.UTF_8))
        assertTrue(exportedJson.has("telemetry_limits"))
        assertTrue(exportedJson.getJSONObject("telemetry_limits").has("BATTERY"))
        val prefsJson = exportedJson.getJSONObject("preferences")
        assertTrue(prefsJson.has("odometer_change_history_json"))
        assertEquals(1, prefsJson.getJSONArray("odometer_change_history_json").length())
        assertEquals(1, exportedJson.getJSONObject("record_counts").getInt("odometer_history_records"))
        assertEquals(1, exportedJson.getJSONObject("record_counts").getInt("measurement_entries"))

        val summary = backupManager.readBackupSummaryFromStream(ByteArrayInputStream(exportedBytes)).getOrThrow()
        assertTrue(summary.integrityVerified)
        assertEquals(1, summary.measurementsCount)
        assertEquals(1, summary.odometerHistoryCount)
        assertEquals(1, summary.barSimulatorRecordsCount)
        assertEquals(1, summary.kmRateConfigsCount)
        assertEquals(1, summary.alertsCount)

        // 2. Restaura em banco limpo e confirma recuperação integral
        val cleanDb = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            preferencesManager.withLocalTrackingSuppressed {
                preferencesManager.saveAllLimits(emptyMap(), recordChange = false)
                preferencesManager.restoreManualOdometerHistory(emptyList())
                preferencesManager.clearBarAutonomySimulationsForTesting()
            }
            val cleanBackupManager = BackupManager(context, cleanDb, preferencesManager)
            assertTrue(
                cleanBackupManager.importBackupFromStream(ByteArrayInputStream(exportedBytes)).isSuccess
            )
            assertEquals(1, cleanDb.measurementDao().getAllListSync().size)
            assertEquals(1, cleanDb.alertDao().getAllListSync().size)
            assertEquals(1, cleanDb.kmRateConfigDao().getAllListSync().size)
            assertEquals(1, preferencesManager.manualOdometerHistory.first().size)
            assertTrue(preferencesManager.telemetryLimits.first().containsKey("BATTERY"))
            val restoredBar = preferencesManager.readBarAutonomySnapshotStrict()
            assertEquals(1, restoredBar.records.size)
            assertEquals(5, restoredBar.lastBars)
            assertEquals("Gasolina Comum", restoredBar.lastFuel)

            // 3. Backup com telemetry_limits vazio emite {} e limpa limites antigos locais ao restaurar
            preferencesManager.saveAllLimits(emptyMap())
            val emptyLimitsBytes = ByteArrayOutputStream().use { out ->
                assertTrue(cleanBackupManager.exportBackupToStream(out).isSuccess)
                out.toByteArray()
            }
            val emptyLimitsJson = JSONObject(String(emptyLimitsBytes, Charsets.UTF_8))
            assertTrue(emptyLimitsJson.has("telemetry_limits"))
            assertEquals(0, emptyLimitsJson.getJSONObject("telemetry_limits").length())

            // Coloca limite residual local e restaura o backup sem limites
            preferencesManager.saveComponentLimit(
                ComponentThresholdConfig(componentId = "STALE_SENSOR", unit = "PSI", criticalMin = 20.0)
            )
            assertTrue(preferencesManager.telemetryLimits.first().containsKey("STALE_SENSOR"))
            assertTrue(
                cleanBackupManager.importBackupFromStream(ByteArrayInputStream(emptyLimitsBytes)).isSuccess
            )
            assertTrue(
                "Limites locais residuais deveriam ter sido limpos ao restaurar telemetry_limits vazio",
                preferencesManager.telemetryLimits.first().isEmpty()
            )

            // 4. Retrocompatibilidade com backup v10 antigo sem odometer_change_history_json, odometer_history_records e telemetry_limits
            val legacyV10 = JSONObject(String(exportedBytes, Charsets.UTF_8))
            legacyV10.remove("telemetry_limits")
            legacyV10.getJSONObject("preferences").remove("odometer_change_history_json")
            legacyV10.getJSONObject("record_counts").remove("odometer_history_records")
            legacyV10.put("integrity_sha256", BackupManager.computePayloadIntegritySha256(legacyV10))

            preferencesManager.saveComponentLimit(
                ComponentThresholdConfig(componentId = "STALE_LEGACY", unit = "V", criticalMin = 10.0)
            )
            val legacyRestoreResult = cleanBackupManager.restoreFromJsonString(legacyV10.toString())
            assertTrue(
                "Restauração retrocompatível v10 falhou: ${legacyRestoreResult.exceptionOrNull()}",
                legacyRestoreResult.isSuccess
            )
            assertTrue(
                "Ausência de telemetry_limits em schema v4+ deveria limpar limites residuais",
                preferencesManager.telemetryLimits.first().isEmpty()
            )
        } finally {
            cleanDb.close()
        }
    }

    // ============================================================================================
    // TESTE C — Detecção real de alterações em todas as fontes monitoradas (e exclusão das não-backup)
    // ============================================================================================
    @Test
    fun testC_allMonitoredSourcesTriggerOutdated_andExcludedSourcesDoNot() = runBlocking {
        seedVehicleAndFuel()

        val measRepo = MeasurementRepositoryImpl(database, preferencesManager)
        val maintRepo = MaintenanceRepositoryImpl(database, preferencesManager)
        val kmRateRepo = KmRateConfigRepositoryImpl(database)

        // Prepara plano de manutenção para testar markPlanNotified
        val planId = maintRepo.savePlan(
            MaintenancePlanEntity(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                itemKey = "OIL_CHANGE",
                name = "Troca de Óleo",
                criterion = "KM",
                intervalKm = 10_000.0,
                nextDueKm = 12_000.0
            )
        )

        suspend fun assertOutdatedAfter(label: String, action: suspend () -> Unit) {
            exportPortableAndAssertUpToDate()
            Thread.sleep(5L)
            action()
            val report = BackupFreshnessDataLoader.observe(
                preferencesManager = preferencesManager,
                adxDao = database.adxDao(),
                dispatcher = Dispatchers.Unconfined
            ).first()
            assertEquals("Fonte '$label' deveria marcar OUTDATED_BY_CHANGES", BackupFreshnessStatus.OUTDATED_BY_CHANGES, report.status)
            assertTrue("Fonte '$label' deveria ter provenChangesCount >= 1", (report.provenChangesCount ?: 0) >= 1)
        }

        // 1. measurement_entries (CREATE, UPDATE, DELETE)
        var measId = 0L
        assertOutdatedAfter("measurement_entries.CREATE") {
            measId = measRepo.addMeasurement(
                MeasurementEntity(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    timestamp = System.currentTimeMillis(),
                    odometer = 12_510.0,
                    measurementType = "PRESSÃO PNEUS",
                    componentId = "TIRE_FR",
                    value = 33.0,
                    unit = "PSI",
                    status = "NORMAL"
                )
            )
        }
        assertOutdatedAfter("measurement_entries.UPDATE") {
            val existing = measRepo.getMeasurementById(measId)!!
            measRepo.updateMeasurement(existing.copy(value = 34.0))
        }
        assertOutdatedAfter("measurement_entries.DELETE") {
            measRepo.deleteMeasurement(measId)
        }

        // 2. alert_records (syncAlertRecords + AlertsViewModel markResolved / reopenAlert)
        assertOutdatedAfter("alert_records.SYNC_INSERT") {
            MaintenanceNotificationHelper.syncAlertRecords(
                database = database,
                preferencesManager = preferencesManager
            )
        }
        val syncedAlerts = database.alertDao().getAllListSync()
        assertTrue("Deveria existir ao menos 1 alerta sincronizado", syncedAlerts.isNotEmpty())
        val alertId = syncedAlerts.first().id

        val alertsVm = AlertsViewModel(database, preferencesManager, autoSyncOnInit = false)
        assertOutdatedAfter("alert_records.RESOLVE") {
            val seqBefore = preferencesManager.getCurrentLocalBackupChangeSeqSync()
            alertsVm.markResolved(alertId)
            withTimeout(3_000L) {
                while (preferencesManager.getCurrentLocalBackupChangeSeqSync() <= seqBefore) {
                    Shadows.shadowOf(Looper.getMainLooper()).idle()
                    delay(20L)
                }
            }
        }
        assertOutdatedAfter("alert_records.REOPEN") {
            val seqBefore = preferencesManager.getCurrentLocalBackupChangeSeqSync()
            alertsVm.reopenAlert(alertId)
            withTimeout(3_000L) {
                while (preferencesManager.getCurrentLocalBackupChangeSeqSync() <= seqBefore) {
                    Shadows.shadowOf(Looper.getMainLooper()).idle()
                    delay(20L)
                }
            }
        }

        // 3. km_rate_configs (CREATE, UPDATE, soft-DELETE via ADX)
        var rateId = 0L
        assertOutdatedAfter("km_rate_configs.CREATE") {
            rateId = kmRateRepo.saveRateConfig(
                KmRateConfigEntity(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    ratePerKm = 1.15,
                    effectiveFrom = System.currentTimeMillis()
                )
            )
        }
        assertOutdatedAfter("km_rate_configs.UPDATE") {
            val saved = database.kmRateConfigDao().getById(rateId)!!
            kmRateRepo.saveRateConfig(saved.copy(ratePerKm = 1.20))
        }
        assertOutdatedAfter("km_rate_configs.DELETE") {
            assertTrue(kmRateRepo.deleteRateConfig(rateId))
        }

        // 4. maintenance_plans.lastNotifiedAlertKey
        assertOutdatedAfter("maintenance_plans.lastNotifiedAlertKey") {
            maintRepo.markPlanNotified(planId, "OVERDUE_KEY_1")
        }

        // 5. manual_odometer_history (verifica contagem exata = 1, sem contagem dupla!)
        exportPortableAndAssertUpToDate()
        Thread.sleep(5L)
        preferencesManager.recordManualOdometerChange(12_500.0, 12_550.0, "COCKPIT")
        val odoReport = BackupFreshnessDataLoader.observe(
            preferencesManager = preferencesManager,
            adxDao = database.adxDao(),
            dispatcher = Dispatchers.Unconfined
        ).first()
        assertEquals(BackupFreshnessStatus.OUTDATED_BY_CHANGES, odoReport.status)
        assertEquals(1, odoReport.manualOdometerChangesAfterExportCount)
        assertEquals(1, odoReport.provenChangesCount)

        // 6. telemetry_limits
        assertOutdatedAfter("telemetry_limits.SAVE") {
            preferencesManager.saveComponentLimit(
                ComponentThresholdConfig(componentId = "TIRE_RL", unit = "PSI", criticalMin = 28.0)
            )
        }
        assertOutdatedAfter("telemetry_limits.CLEAR") {
            preferencesManager.clearComponentLimit("TIRE_RL")
        }

        // 7. bar_simulator_*
        assertOutdatedAfter("bar_simulator.SELECTION") {
            preferencesManager.saveBarAutonomyLastSelection(6, "Etanol")
        }
        assertOutdatedAfter("bar_simulator.HISTORY") {
            preferencesManager.saveBarAutonomySimulations(
                listOf(
                    BarAutonomySimulationRecord(
                        id = "bar_c_1",
                        timestampMs = System.currentTimeMillis(),
                        selectedBars = 6,
                        fuelName = "Etanol",
                        fuelKey = ChartsAdvancedAnalytics.fuelKey("Etanol"),
                        initialEstimatedLiters = 34.0,
                        estimatedAutonomyKm = 306.0,
                        avgConsumptionKmPerLiter = 9.0,
                        tankCapacityLiters = 52.0
                    )
                )
            )
        }

        // 8. Checklist pré-viagem: deve marcar backup desatualizado e sobreviver ao ciclo exportar/restaurar.
        assertOutdatedAfter("PRETRIP_CHECKLIST") {
            preferencesManager.savePreTripChecklist(setOf("TIRES", "BRAKES"))
        }
        val checklistBytes = exportPortableAndAssertUpToDate()
        preferencesManager.savePreTripChecklist(setOf("LIGHTS"))
        assertTrue(backupManager.importBackupFromStream(ByteArrayInputStream(checklistBytes)).isSuccess)
        assertEquals(setOf("TIRES", "BRAKES"), preferencesManager.preTripChecklist.first())

        // 8. Preferências operacionais exportadas
        assertOutdatedAfter("prefs.auto_backup_enabled") {
            preferencesManager.setAutoBackupEnabled(false)
        }
        assertOutdatedAfter("prefs.maintenance_alerts_enabled") {
            preferencesManager.setMaintenanceAlertsEnabled(false)
        }
        assertOutdatedAfter("prefs.consumption_alerts_enabled") {
            preferencesManager.setConsumptionAlertsEnabled(false)
        }
        assertOutdatedAfter("prefs.cost_alerts_enabled") {
            preferencesManager.setCostAlertsEnabled(false)
        }
        assertOutdatedAfter("prefs.home_address") {
            preferencesManager.setHomeAddress("Av. Paulista, 1000")
        }
        assertOutdatedAfter("prefs.closed_days.ADD") {
            preferencesManager.markDayClosed("2026-12-01")
        }
        assertOutdatedAfter("prefs.closed_days.REMOVE") {
            preferencesManager.unmarkDayClosed("2026-12-01")
        }
        assertOutdatedAfter("prefs.manual_toll_assignments.ADD") {
            preferencesManager.setTollManuallyAssigned(99L, true)
        }
        assertOutdatedAfter("prefs.manual_toll_assignments.REMOVE") {
            preferencesManager.removeManuallyAssignedTolls(listOf(99L))
        }

        // 9. Itens fora do backup portátil NÃO devem alterar status nem incrementar rastreador local
        exportPortableAndAssertUpToDate()
        val localSeqBeforeUiChanges = preferencesManager.getCurrentLocalBackupChangeSeqSync()
        preferencesManager.setVehicleAccentColor("CYAN")
        preferencesManager.setCardBorderAnimationEnabled(false)
        preferencesManager.acknowledgeAlert("UI_ACK_ONLY")
        preferencesManager.startTrackingSession(12_550.0)
        preferencesManager.cancelTrackingSession()

        assertEquals(localSeqBeforeUiChanges, preferencesManager.getCurrentLocalBackupChangeSeqSync())
        val afterExcludedReport = BackupFreshnessDataLoader.observe(
            preferencesManager = preferencesManager,
            adxDao = database.adxDao(),
            dispatcher = Dispatchers.Unconfined
        ).first()
        assertEquals(BackupFreshnessStatus.UP_TO_DATE, afterExcludedReport.status)
    }

    // ============================================================================================
    // TESTE D — Alinhamento pós-restauração sem falsificar timestamp de exportação portátil
    // ============================================================================================
    @Test
    fun testD_postRestoreBaselineAlignmentWithoutFalsifyingPortableExportTimestamp() = runBlocking {
        seedVehicleAndFuel()
        val kmRateRepo = KmRateConfigRepositoryImpl(database)
        kmRateRepo.saveRateConfig(
            KmRateConfigEntity(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                ratePerKm = 1.10,
                effectiveFrom = System.currentTimeMillis() - 10_000L
            )
        )

        // Caso D1: exporta portátil em T1, restaura em T2 -> portableTs permanece T1, status UP_TO_DATE alinhado
        val exportedBytes = exportPortableAndAssertUpToDate()
        val portableTsBeforeRestore = preferencesManager.lastPortableExportTimestamp.first()
        assertTrue(portableTsBeforeRestore > 0L)

        Thread.sleep(10L)
        assertTrue(backupManager.importBackupFromStream(ByteArrayInputStream(exportedBytes)).isSuccess)

        assertEquals(portableTsBeforeRestore, preferencesManager.lastPortableExportTimestamp.first())
        val reportD1 = BackupFreshnessDataLoader.observe(
            preferencesManager = preferencesManager,
            adxDao = database.adxDao(),
            dispatcher = Dispatchers.Unconfined
        ).first()
        assertEquals(BackupFreshnessStatus.UP_TO_DATE, reportD1.status)
        assertTrue(reportD1.isAlignedFromRestore)
        assertEquals(portableTsBeforeRestore, reportD1.lastPortableExportTimestampMs)
        assertNotNull(reportD1.lastRestoreTimestampMs)

        // Mutação após restauração -> OUTDATED_BY_CHANGES
        MeasurementRepositoryImpl(database, preferencesManager).addMeasurement(
            MeasurementEntity(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                timestamp = System.currentTimeMillis() + 1_000L,
                odometer = 12_510.0,
                measurementType = "BATERIA",
                componentId = "BATTERY",
                value = 12.6,
                unit = "V",
                status = "NORMAL"
            )
        )
        val afterMutD1 = BackupFreshnessDataLoader.observe(
            preferencesManager = preferencesManager,
            adxDao = database.adxDao(),
            dispatcher = Dispatchers.Unconfined,
            nowProvider = { System.currentTimeMillis() + 2_000L }
        ).first()
        assertEquals(BackupFreshnessStatus.OUTDATED_BY_CHANGES, afterMutD1.status)

        // Caso D2: instalação limpa (nunca exportou portátil) importa backup -> portableTs continua null (não falsifica!)
        preferencesManager.clearBackupFreshnessMetadataForTesting()
        assertEquals(0L, preferencesManager.lastPortableExportTimestamp.first())

        assertTrue(backupManager.importBackupFromStream(ByteArrayInputStream(exportedBytes)).isSuccess)
        assertEquals(0L, preferencesManager.lastPortableExportTimestamp.first())

        val reportD2 = BackupFreshnessDataLoader.observe(
            preferencesManager = preferencesManager,
            adxDao = database.adxDao(),
            dispatcher = Dispatchers.Unconfined
        ).first()
        assertEquals(BackupFreshnessStatus.UP_TO_DATE, reportD2.status)
        assertTrue(reportD2.isAlignedFromRestore)
        assertNull(reportD2.lastPortableExportTimestampMs)
        assertNotNull(reportD2.lastRestoreTimestampMs)
    }

    @Test
    fun completedGpsRouteArchive_isIncludedInPortableBackupAndRestored() = runBlocking {
        seedVehicleAndFuel()
        val completedAt = System.currentTimeMillis()
        val snapshot = JSONObject()
            .put("tripId", 404L)
            .put("routePoints", org.json.JSONArray()
                .put(JSONObject().put("lat", -23.5505).put("lon", -46.6333).put("ts", completedAt - 10_000L))
                .put(JSONObject().put("lat", -23.5510).put("lon", -46.6340).put("ts", completedAt - 5_000L))
            )
            .toString()

        assertTrue(
            preferencesManager.saveCompletedTripGpsRouteSnapshot(
                tripId = 404L,
                snapshotJson = snapshot,
                completedAtMs = completedAt
            )
        )

        val out = ByteArrayOutputStream()
        assertTrue(backupManager.exportBackupToStream(out).isSuccess)
        val backupJson = JSONObject(out.toString(Charsets.UTF_8.name()))
        val exportedRoutes = backupJson.getJSONObject("preferences")
            .getString("trip_gps_route_history_json")
        assertTrue(exportedRoutes.contains("\"tripId\":404"))

        preferencesManager.restoreCompletedTripGpsRoutesJson(null)
        assertNull(preferencesManager.exportCompletedTripGpsRoutesJson())

        assertTrue(
            backupManager.importBackupFromStream(ByteArrayInputStream(out.toByteArray())).isSuccess
        )
        val restored = preferencesManager.exportCompletedTripGpsRoutesJson()
        assertNotNull(restored)
        assertTrue(restored!!.contains("\"tripId\":404"))
        assertTrue(restored.contains("\"routePoints\""))
    }

    @Test
    fun completedGpsRouteArchive_boundsOversizedSnapshotsTo500AndKeepsRouteEnd() = runBlocking {
        val completedAt = System.currentTimeMillis()
        val points = org.json.JSONArray()
        repeat(520) { index ->
            points.put(
                JSONObject()
                    .put("lat", -23.0 - (index / 100_000.0))
                    .put("lon", -46.0 - (index / 100_000.0))
                    .put("ts", completedAt - (520L - index) * 1_000L)
            )
        }
        val snapshot = JSONObject()
            .put("tripId", 405L)
            .put("routePoints", points)
            .toString()

        assertTrue(
            preferencesManager.saveCompletedTripGpsRouteSnapshot(
                tripId = 405L,
                snapshotJson = snapshot,
                completedAtMs = completedAt
            )
        )

        val archived = JSONObject(preferencesManager.exportCompletedTripGpsRoutesJson()!!)
            .getJSONArray("routes")
            .getJSONObject(0)
            .getJSONArray("routePoints")
        assertEquals(500, archived.length())
        assertEquals(-23.0, archived.getJSONObject(0).getDouble("lat"), 0.000001)
        assertEquals(-23.00519, archived.getJSONObject(499).getDouble("lat"), 0.000001)
    }

    // ============================================================================================
    // TESTE E — Isolamento total do ADX 1.0 e coerência do catálogo único
    // ============================================================================================
    @Test
    fun testE_adxIsolationAndUnifiedCatalogCoherence() = runBlocking {
        // 1. Catálogo único alinhado 1:1 com AdxProtocol.FINANCIAL_CORE_ENTITIES
        val catalogAdxEntities = BackupSourceCatalog.adxMonitoredSources
            .mapNotNull { it.adxEntityName }
            .toSet()
        assertEquals(AdxProtocol.FINANCIAL_CORE_ENTITIES.toSet(), catalogAdxEntities)
        assertEquals(12, BackupSourceCatalog.adxMonitoredSources.size)
        assertEquals(8, BackupSourceCatalog.localTrackerMonitoredSources.size)
        assertTrue(BackupSourceCatalog.exportedUnmonitoredSources.isEmpty())
        assertEquals(3, BackupSourceCatalog.excludedFromBackupSources.size)

        // 2. Todas as 7 fontes do rastreador local NUNCA gravam em adx_tx_log nem em adx_outbox_items
        seedVehicleAndFuel()
        // Garante ADX inicialmente vazio
        assertEquals(0, database.adxDao().getTxLogCountSync())
        assertTrue(database.adxDao().getAllOutboxItemsSync().isEmpty())

        val measRepo = MeasurementRepositoryImpl(database, preferencesManager)
        val maintRepo = MaintenanceRepositoryImpl(database, preferencesManager)

        measRepo.addMeasurement(
            MeasurementEntity(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                timestamp = System.currentTimeMillis(),
                odometer = 12_520.0,
                measurementType = "PRESSÃO PNEUS",
                componentId = "TIRE_FL",
                value = 32.5,
                unit = "PSI",
                status = "NORMAL"
            )
        )
        // Insere plano direto no DAO (sem passar pelo ADX) para testar apenas markPlanNotified
        val rawPlanId = database.maintenancePlanDao().insert(
            MaintenancePlanEntity(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                itemKey = "AIR_FILTER",
                name = "Filtro de Ar",
                criterion = "KM",
                intervalKm = 15_000.0,
                nextDueKm = 12_000.0
            )
        )
        maintRepo.markPlanNotified(rawPlanId, "ALERT_KEY_ISO")
        MaintenanceNotificationHelper.syncAlertRecords(
            database = database,
            preferencesManager = preferencesManager
        )
        preferencesManager.recordManualOdometerChange(12_500.0, 12_520.0, "COCKPIT")
        preferencesManager.saveComponentLimit(
            ComponentThresholdConfig(componentId = "TIRE_FL", unit = "PSI", criticalMin = 26.0)
        )
        preferencesManager.saveBarAutonomyLastSelection(3, "Gasolina Comum")
        preferencesManager.setHomeAddress("Rua Isolada, 42")

        // Verifica que rastreador local registrou as 7 fontes, enquanto ADX permanece 100% intocado!
        assertTrue(preferencesManager.getCurrentLocalBackupChangeSeqSync() >= 7L)
        assertEquals(0, database.adxDao().getTxLogCountSync())
        assertTrue(database.adxDao().getAllOutboxItemsSync().isEmpty())

        // 3. Apenas entidade FINANCIAL_CORE (km_rate_configs) grava no ADX 1.0
        val kmRateRepo = KmRateConfigRepositoryImpl(database)
        kmRateRepo.saveRateConfig(
            KmRateConfigEntity(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                ratePerKm = 1.35,
                effectiveFrom = System.currentTimeMillis()
            )
        )
        assertEquals(1, database.adxDao().getTxLogCountSync())
        val outboxItems = database.adxDao().getAllOutboxItemsSync()
        assertEquals(1, outboxItems.size)
        assertEquals(AdxProtocol.ENTITY_KM_RATE_CONFIGS, outboxItems.first().entityType)
        assertEquals(AdxProtocol.OP_CREATE, outboxItems.first().operation)
    }
}
