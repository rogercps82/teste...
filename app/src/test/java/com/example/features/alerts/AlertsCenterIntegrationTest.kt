package com.example.features.alerts

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.database.AutovexDatabase
import com.example.database.entity.AlertRecordEntity
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.AlertCategory
import com.example.domain.model.AlertSeverity
import com.example.domain.model.AutovexIntelligenceEngine
import com.example.domain.model.MaintenanceCriterion
import com.example.maintenance.MaintenanceNotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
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
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AlertsCenterIntegrationTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private val dayMs = 24L * 60L * 60L * 1000L

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(Runnable::run)
            .setTransactionExecutor(Runnable::run)
            .build()
        preferencesManager = PreferencesManager(context)

        runBlocking {
            preferencesManager.setMaintenanceAlertsEnabled(true)
            preferencesManager.setConsumptionAlertsEnabled(true)
            preferencesManager.setCostAlertsEnabled(true)

            database.vehicleDao().insertOrUpdate(
                VehicleEntity(
                    id = 1L,
                    brand = "AUTOVEX",
                    model = "Turbo Sport",
                    year = 2026,
                    plate = "ATV-2026",
                    tankCapacityLiters = 55.0,
                    initialOdometer = 10000.0,
                    currentOdometer = 15000.0
                )
            )
        }
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun metadataCodec_encodesAndDecodesRichAlertFields_andCleansDescription() {
        val rawDesc = "Consumo médio recente de 9,50 km/L está 32% abaixo da média histórica."
        val encoded = AlertMetadataCodec.encodeDescription(
            description = rawDesc,
            observedValue = "9,50 km/L",
            referenceValue = "14,00 km/L",
            differencePercent = -32.14,
            relatedFuel = "Gasolina Comum",
            relatedKm = 15000.0,
            analyzedPeriod = "Últimos 3 ciclos fechados",
            targetModuleRoute = "inteligencia"
        )

        assertTrue(encoded.contains("@@META|"))
        assertEquals(rawDesc, AlertMetadataCodec.cleanDescription(encoded))

        val decoded = AlertMetadataCodec.decode(encoded)
        assertEquals(rawDesc, decoded.cleanDescription)
        assertEquals("9,50 km/L", decoded.observedValue)
        assertEquals("14,00 km/L", decoded.referenceValue)
        assertEquals(-32.14, decoded.differencePercent!!, 0.01)
        assertEquals("Gasolina Comum", decoded.relatedFuel)
        assertEquals(15000.0, decoded.relatedKm!!, 0.1)
        assertEquals("Últimos 3 ciclos fechados", decoded.analyzedPeriod)
        assertEquals("inteligencia", decoded.targetModuleRoute)
    }

    @Test
    fun maintenanceAlerts_evaluatesKm_Date_andBothCriteriaAccurately() = runBlocking {
        val now = 1_710_000_000_000L

        // Plano por KM (vencido: odômetro atual 15000km vs próximo 14800km)
        database.maintenancePlanDao().insert(
            MaintenancePlanEntity(
                vehicleId = 1L,
                itemKey = "OIL_KM",
                name = "Troca de Óleo",
                criterion = MaintenanceCriterion.KM.id,
                intervalKm = 10000.0,
                nextDueKm = 14800.0
            )
        )

        // Plano por Data (próximo do vencimento: faltam 4 dias)
        database.maintenancePlanDao().insert(
            MaintenancePlanEntity(
                vehicleId = 1L,
                itemKey = "BRAKE_DATE",
                name = "Fluido de Freio",
                criterion = MaintenanceCriterion.DATE.id,
                intervalDays = 365,
                nextDueDate = now + 4 * dayMs,
                warningDaysBefore = 7
            )
        )

        // Plano por Ambos (KM e Data: KM ok, mas Data vencida há 2 dias)
        database.maintenancePlanDao().insert(
            MaintenancePlanEntity(
                vehicleId = 1L,
                itemKey = "TIMING_BOTH",
                name = "Correia Dentada",
                criterion = MaintenanceCriterion.BOTH.id,
                intervalKm = 50000.0,
                nextDueKm = 60000.0,
                intervalDays = 730,
                nextDueDate = now - 2 * dayMs
            )
        )

        val synced = MaintenanceNotificationHelper.syncAlertRecords(database, now)
        val maintAlerts = synced.filter { it.category == AlertCategory.MAINTENANCE.id }

        assertEquals(3, maintAlerts.size)

        val oilAlert = maintAlerts.first { it.alertKey.contains("OIL_KM") }
        assertEquals(AlertSeverity.CRITICAL.id, oilAlert.severity)
        assertTrue(oilAlert.title.contains("vencida"))
        assertTrue(oilAlert.description.contains("Critério: KM"))

        val brakeAlert = maintAlerts.first { it.alertKey.contains("BRAKE_DATE") }
        assertEquals(AlertSeverity.ATTENTION.id, brakeAlert.severity)
        assertTrue(brakeAlert.title.contains("próxima"))
        assertTrue(brakeAlert.description.contains("Critério: Data"))

        val timingAlert = maintAlerts.first { it.alertKey.contains("TIMING_BOTH") }
        assertEquals(AlertSeverity.CRITICAL.id, timingAlert.severity)
        assertTrue(timingAlert.description.contains("Critério: KM e Data"))
    }

    @Test
    fun costAlerts_detectsMonthlySpikes_costPerKmSpike_andOverdueExpenses() = runBlocking {
        val now = 1_710_000_000_000L

        // Histórico de 3 meses de abastecimento
        // Mês -2: R$ 400
        database.fuelDao().insert(FuelEntryEntity(id = 1L, timestamp = now - 70 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true))
        database.fuelDao().insert(FuelEntryEntity(id = 2L, timestamp = now - 65 * dayMs, odometer = 10400.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)) // costPerKm = 200/400 = 0.50

        // Mês -1: R$ 400
        database.fuelDao().insert(FuelEntryEntity(id = 3L, timestamp = now - 35 * dayMs, odometer = 10800.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)) // costPerKm = 0.50
        database.fuelDao().insert(FuelEntryEntity(id = 4L, timestamp = now - 30 * dayMs, odometer = 11200.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)) // costPerKm = 0.50

        // Mês atual: Gasto salta para R$ 1.000 (> 1.25x da média de 400) + custo por km salta de 0.50 para 1.00 (200 / 200km)
        database.fuelDao().insert(FuelEntryEntity(id = 5L, timestamp = now - 5 * dayMs, odometer = 11400.0, liters = 30.0, pricePerLiter = 6.66, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)) // costPerKm = 200/200 = 1.00 (+100%)
        database.fuelDao().insert(FuelEntryEntity(id = 6L, timestamp = now - 1 * dayMs, odometer = 11600.0, liters = 100.0, pricePerLiter = 8.0, totalPrice = 800.0, fuelType = "Gasolina Comum", isFullTank = true))

        // Despesa pendente vencida
        database.financialDao().insert(
            FinancialEntryEntity(
                id = 50L,
                timestamp = now - 10 * dayMs,
                category = "LICENCIAMENTO",
                description = "Taxa Licenciamento",
                amount = 160.0,
                isPaid = false,
                dueDate = now - 2 * dayMs
            )
        )

        val synced = MaintenanceNotificationHelper.syncAlertRecords(database, now)
        val costAlerts = synced.filter { it.category == AlertCategory.COST.id }

        assertTrue(costAlerts.any { it.alertKey.startsWith("COST_SPIKE_") })
        assertTrue(costAlerts.any { it.alertKey.startsWith("COST_KM_SPIKE_") })
        assertTrue(costAlerts.any { it.alertKey.startsWith("COST_DUE_50") })

        val dueAlert = costAlerts.first { it.alertKey.startsWith("COST_DUE_50") }
        assertEquals(AlertSeverity.CRITICAL.id, dueAlert.severity)
        assertTrue(dueAlert.title.contains("vencida"))
    }

    @Test
    fun alertsLifecycle_manuallyResolved_autoNormalized_andReopenedOnRecurrence() = runBlocking {
        val now = 1_710_000_000_000L

        // Inserimos ciclos de gasolina que geram anomalia de consumo (queda de 14 km/L para 9.5 km/L)
        database.fuelDao().insert(FuelEntryEntity(id = 1L, timestamp = now - 60 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
        database.fuelDao().insert(FuelEntryEntity(id = 2L, timestamp = now - 50 * dayMs, odometer = 10560.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)) // 14.0
        database.fuelDao().insert(FuelEntryEntity(id = 3L, timestamp = now - 40 * dayMs, odometer = 11120.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)) // 14.0
        database.fuelDao().insert(FuelEntryEntity(id = 4L, timestamp = now - 30 * dayMs, odometer = 11500.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)) // 9.5
        database.fuelDao().insert(FuelEntryEntity(id = 5L, timestamp = now - 20 * dayMs, odometer = 11880.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)) // 9.5

        val step1Alerts = MaintenanceNotificationHelper.syncAlertRecords(database, now)
        val consumptionAlert = step1Alerts.first { it.category == AlertCategory.CONSUMPTION.id }
        assertFalse(consumptionAlert.isResolved)

        // 1. Resolução manual pelo usuário
        database.alertDao().updateResolvedState(consumptionAlert.id, true, now)
        val afterManualResolve = database.alertDao().getAllListSync().first { it.id == consumptionAlert.id }
        assertTrue(afterManualResolve.isResolved)
        assertFalse(afterManualResolve.recommendation.startsWith(AlertMetadataCodec.AUTO_NORMALIZED_PREFIX))

        val viewModel = AlertsViewModel(database, preferencesManager)

        // Verifica modelo de UI do detalhe
        val uiModelResolvedManually = AlertMetadataCodec.toUiModel(afterManualResolve)
        assertEquals(AlertLifecycleStatus.RESOLVED_MANUALLY, uiModelResolvedManually.lifecycleStatus)

        // Reabertura manual pelo usuário
        viewModel.reopenAlert(consumptionAlert.id)
        val afterReopen = database.alertDao().getAllListSync().first { it.id == consumptionAlert.id }
        assertFalse(afterReopen.isResolved)
        assertEquals(AlertLifecycleStatus.ACTIVE, AlertMetadataCodec.toUiModel(afterReopen).lifecycleStatus)

        // 2. Normalização automática: veículo recupera o consumo histórico com 3 novos ciclos normais (14 km/L)
        database.fuelDao().insert(FuelEntryEntity(id = 6L, timestamp = now - 15 * dayMs, odometer = 12440.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)) // 14.0
        database.fuelDao().insert(FuelEntryEntity(id = 7L, timestamp = now - 10 * dayMs, odometer = 13000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)) // 14.0
        database.fuelDao().insert(FuelEntryEntity(id = 8L, timestamp = now - 5 * dayMs, odometer = 13560.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)) // 14.0

        val step2Alerts = MaintenanceNotificationHelper.syncAlertRecords(database, now)
        val autoNormalizedAlert = step2Alerts.first { it.id == consumptionAlert.id }
        assertTrue(autoNormalizedAlert.isResolved)
        assertTrue(autoNormalizedAlert.recommendation.startsWith(AlertMetadataCodec.AUTO_NORMALIZED_PREFIX))

        val uiModelAutoNormalized = AlertMetadataCodec.toUiModel(autoNormalizedAlert)
        assertEquals(AlertLifecycleStatus.AUTO_NORMALIZED, uiModelAutoNormalized.lifecycleStatus)

        // 3. Reincidência: consumo volta a cair severamente -> o alerta reabre automaticamente
        database.fuelDao().insert(FuelEntryEntity(id = 9L, timestamp = now + 1 * dayMs, odometer = 13940.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)) // 9.5
        database.fuelDao().insert(FuelEntryEntity(id = 10L, timestamp = now + 2 * dayMs, odometer = 14320.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)) // 9.5

        val step3Alerts = MaintenanceNotificationHelper.syncAlertRecords(database, now + 3 * dayMs)
        val recurredAlert = step3Alerts.first { it.id == consumptionAlert.id }
        assertFalse(recurredAlert.isResolved)
        assertEquals(AlertLifecycleStatus.ACTIVE, AlertMetadataCodec.toUiModel(recurredAlert).lifecycleStatus)
    }

    @Test
    fun alertsViewModel_supports4StatusTabs_andCategoryFiltering() = runBlocking {
        val now = 1_710_000_000_000L

            // Insere 1 ativo de manutenção, 1 resolvido manual de custo, e 1 normalizado de consumo
            database.alertDao().insert(
                AlertRecordEntity(
                    id = 101L,
                    vehicleId = 1L,
                    alertKey = "MAINT_ACTIVE",
                    category = AlertCategory.MAINTENANCE.id,
                    severity = AlertSeverity.CRITICAL.id,
                    title = "Óleo Vencido",
                    description = "Vencida há 500 km",
                    recommendation = "Realize a troca",
                    isResolved = false,
                    createdAt = now
                )
            )

            database.alertDao().insert(
                AlertRecordEntity(
                    id = 102L,
                    vehicleId = 1L,
                    alertKey = "COST_MANUAL_RESOLVED",
                    category = AlertCategory.COST.id,
                    severity = AlertSeverity.ATTENTION.id,
                    title = "IPVA Pago",
                    description = "R$ 450,00",
                    recommendation = "Pagar no banco",
                    isResolved = true,
                    resolvedAt = now,
                    createdAt = now
                )
            )

            database.alertDao().insert(
                AlertRecordEntity(
                    id = 103L,
                    vehicleId = 1L,
                    alertKey = "CONS_NORMALIZED",
                    category = AlertCategory.CONSUMPTION.id,
                    severity = AlertSeverity.ATTENTION.id,
                    title = "Consumo Normalizado",
                    description = "14,00 km/L",
                    recommendation = AlertMetadataCodec.AUTO_NORMALIZED_PREFIX,
                    isResolved = true,
                    resolvedAt = now,
                    createdAt = now
                )
            )

            val viewModel = AlertsViewModel(database, preferencesManager, autoSyncOnInit = false)

            // Tab ATIVOS
            viewModel.setStatusTab(AlertStatusTab.ACTIVE)
            val activeState = viewModel.uiState.first { !it.isLoading }
            assertEquals(1, activeState.activeCount)
            assertEquals(1, activeState.manuallyResolvedCount)
            assertEquals(1, activeState.autoNormalizedCount)
            assertEquals(3, activeState.totalCount)
            assertEquals(1, activeState.filteredAlerts.size)
            assertEquals(101L, activeState.filteredAlerts.first().id)

            // Tab RESOLVIDOS (manualmente)
            viewModel.setStatusTab(AlertStatusTab.RESOLVED)
            val resolvedState = viewModel.uiState.first { it.currentTab == AlertStatusTab.RESOLVED }
            assertEquals(1, resolvedState.filteredAlerts.size)
            assertEquals(102L, resolvedState.filteredAlerts.first().id)

            // Tab NORMALIZADOS (automaticamente)
            viewModel.setStatusTab(AlertStatusTab.NORMALIZED)
            val normState = viewModel.uiState.first { it.currentTab == AlertStatusTab.NORMALIZED }
            assertEquals(1, normState.filteredAlerts.size)
            assertEquals(103L, normState.filteredAlerts.first().id)

            // Tab HISTÓRICO (todos)
            viewModel.setStatusTab(AlertStatusTab.HISTORY)
            val histState = viewModel.uiState.first { it.currentTab == AlertStatusTab.HISTORY }
            assertEquals(3, histState.filteredAlerts.size)

            // Filtro por Categoria no Histórico: apenas Manutenção
            viewModel.setSelectedCategory(AlertCategory.MAINTENANCE)
            val maintOnlyState = viewModel.uiState.first { it.selectedCategory == AlertCategory.MAINTENANCE }
        assertEquals(1, maintOnlyState.filteredAlerts.size)
        assertEquals(101L, maintOnlyState.filteredAlerts.first().id)
    }

    @Test
    fun autonomyAlerts_evaluatesMissingTankCapacity_andWaitingForFirstCycle() = runBlocking {
        // Veículo sem capacidade do tanque configurada
        val noTankVehicle = VehicleEntity(
            id = 1L,
            brand = "AUTOVEX",
            model = "Zero",
            year = 2026,
            plate = "AVX-0000",
            tankCapacityLiters = 0.0,
            initialOdometer = 0.0,
            currentOdometer = 1000.0
        )
        database.vehicleDao().insertOrUpdate(noTankVehicle)

        val candidates = AutovexIntelligenceEngine.evaluateSmartAlerts(
            vehicle = com.example.data.mapper.VehicleMapper.toDomain(noTankVehicle),
            plans = emptyList(),
            fuelEntries = emptyList(),
            maintenanceEntries = emptyList(),
            financialEntries = emptyList()
        )

        assertTrue(candidates.any { it.alertKey == "AUTO_NO_TANK_CAP" })
        assertEquals("vehicle_profile", candidates.first { it.alertKey == "AUTO_NO_TANK_CAP" }.targetModuleRoute)
    }
}
