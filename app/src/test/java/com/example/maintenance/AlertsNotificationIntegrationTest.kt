package com.example.maintenance

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.database.AutovexDatabase
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.AlertCategory
import com.example.domain.model.MaintenanceCriterion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AlertsNotificationIntegrationTest {

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private val dayMs = 24L * 60L * 60L * 1000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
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
                    model = "GT",
                    year = 2026,
                    plate = "AVX-2026",
                    tankCapacityLiters = 50.0,
                    initialOdometer = 10000.0,
                    currentOdometer = 15000.0
                )
            )
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun evaluateAndNotify_dispatchesConsumptionAndCostAlertsWithoutDuplicates_andSyncPreservesResolvedState() = runBlocking {
        val now = 1_710_000_000_000L

        // Plano vencido
        val planId = database.maintenancePlanDao().insert(
            MaintenancePlanEntity(
                vehicleId = 1L,
                itemKey = "ENGINE_OIL",
                name = "Troca de óleo",
                criterion = MaintenanceCriterion.KM.id,
                intervalKm = 10000.0,
                nextDueKm = 14800.0
            )
        )

        // Ciclos com queda severa de consumo
        database.fuelDao().insert(FuelEntryEntity(id = 1L, timestamp = now - 40 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
        database.fuelDao().insert(FuelEntryEntity(id = 2L, timestamp = now - 30 * dayMs, odometer = 10560.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
        database.fuelDao().insert(FuelEntryEntity(id = 3L, timestamp = now - 20 * dayMs, odometer = 11120.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
        database.fuelDao().insert(FuelEntryEntity(id = 4L, timestamp = now - 10 * dayMs, odometer = 11520.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
        database.fuelDao().insert(FuelEntryEntity(id = 5L, timestamp = now - 2 * dayMs, odometer = 11900.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))

        // Despesa financeira vencida (valor mantido abaixo do limiar de pico mensal para isolar 1 alerta de vencimento)
        database.financialDao().insert(
            FinancialEntryEntity(
                id = 10L,
                timestamp = now - 5 * dayMs,
                category = "IPVA",
                description = "Cota IPVA",
                amount = 250.0,
                isPaid = false,
                dueDate = now - 1 * dayMs
            )
        )

        val maintSent = mutableListOf<String>()
        val smartSent = mutableListOf<Pair<AlertCategory, String>>()

        val count1 = MaintenanceNotificationHelper.evaluateAndNotify(
            context = context,
            database = database,
            nowMillis = now,
            preferencesManager = preferencesManager,
            dispatcher = { _, title, _, _ -> maintSent.add(title); true },
            smartDispatcher = { _, title, _, candidate -> smartSent.add(candidate.category to title); true }
        )

        assertEquals(3, count1) // 1 manutenção + 1 consumo + 1 custo vencido
        assertEquals(1, maintSent.size)
        assertTrue(smartSent.any { it.first == AlertCategory.CONSUMPTION })
        assertTrue(smartSent.any { it.first == AlertCategory.COST })

        // Reexecução sem alteração -> zero notificações duplicadas
        maintSent.clear()
        smartSent.clear()
        val count2 = MaintenanceNotificationHelper.evaluateAndNotify(
            context = context,
            database = database,
            nowMillis = now,
            preferencesManager = preferencesManager,
            dispatcher = { _, title, _, _ -> maintSent.add(title); true },
            smartDispatcher = { _, title, _, candidate -> smartSent.add(candidate.category to title); true }
        )
        assertEquals(0, count2)

        // Verifica persistência na Central de Alertas e preservação de estado RESOLVIDO
        val costAlert = database.alertDao().getAllListSync().first { it.category == AlertCategory.COST.id }
        database.alertDao().updateResolvedState(costAlert.id, true, now)
        val afterSync = MaintenanceNotificationHelper.syncAlertRecords(database, now)
        val updatedCostAlert = afterSync.first { it.id == costAlert.id }
        assertTrue(updatedCostAlert.isResolved)

        // Quando preferência de consumo é desligada, novos alertas de consumo não disparam notificação
        database.alertDao().clearAll()
        database.maintenancePlanDao().updateLastNotifiedAlertKey(planId, null)
        preferencesManager.setConsumptionAlertsEnabled(false)

        val smartSentAfterToggle = mutableListOf<AlertCategory>()
        MaintenanceNotificationHelper.evaluateAndNotify(
            context = context,
            database = database,
            nowMillis = now,
            preferencesManager = preferencesManager,
            dispatcher = { _, _, _, _ -> false },
            smartDispatcher = { _, _, _, candidate -> smartSentAfterToggle.add(candidate.category); true }
        )
        assertTrue(smartSentAfterToggle.none { it == AlertCategory.CONSUMPTION })
        assertTrue(smartSentAfterToggle.any { it == AlertCategory.COST })
    }

    @Test
    fun consumptionAlertLifecycle_updatesInPlaceWithoutDuplicates_normalizesWhenRecovered_andSeparatesByFuel() = runBlocking {
        val now = 1_710_000_000_000L

        // Base Gasolina: 14.0, 14.0 -> Queda: 10.0, 9.5 km/L (ALERTA)
        database.fuelDao().insert(FuelEntryEntity(id = 1L, timestamp = now - 60 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
        database.fuelDao().insert(FuelEntryEntity(id = 2L, timestamp = now - 50 * dayMs, odometer = 10560.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
        database.fuelDao().insert(FuelEntryEntity(id = 3L, timestamp = now - 40 * dayMs, odometer = 11120.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
        database.fuelDao().insert(FuelEntryEntity(id = 4L, timestamp = now - 30 * dayMs, odometer = 11520.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
        database.fuelDao().insert(FuelEntryEntity(id = 5L, timestamp = now - 25 * dayMs, odometer = 11900.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))

        val firstNotifs = mutableListOf<String>()
        MaintenanceNotificationHelper.evaluateAndNotify(
            context = context,
            database = database,
            nowMillis = now - 24 * dayMs,
            preferencesManager = preferencesManager,
            dispatcher = { _, _, _, _ -> false },
            smartDispatcher = { _, title, _, candidate ->
                if (candidate.category == AlertCategory.CONSUMPTION) firstNotifs.add(title)
                true
            }
        )
        assertEquals(1, firstNotifs.size)
        val initialConsumptionAlerts = database.alertDao().getAllListSync()
            .filter { it.category == AlertCategory.CONSUMPTION.id }
        assertEquals(1, initialConsumptionAlerts.size)
        assertTrue(!initialConsumptionAlerts.first().isResolved)

        // Fecha mais 1 ciclo degradado (9.0 km/L) -> mesma condição continua -> NÃO deve criar alerta duplicado nem disparar nova notificação!
        database.fuelDao().insert(FuelEntryEntity(id = 6L, timestamp = now - 20 * dayMs, odometer = 12260.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
        val secondNotifs = mutableListOf<String>()
        MaintenanceNotificationHelper.evaluateAndNotify(
            context = context,
            database = database,
            nowMillis = now - 19 * dayMs,
            preferencesManager = preferencesManager,
            dispatcher = { _, _, _, _ -> false },
            smartDispatcher = { _, title, _, candidate ->
                if (candidate.category == AlertCategory.CONSUMPTION) secondNotifs.add(title)
                true
            }
        )
        assertEquals(0, secondNotifs.size)
        val afterNewCycleAlerts = database.alertDao().getAllListSync()
            .filter { it.category == AlertCategory.CONSUMPTION.id }
        assertEquals(1, afterNewCycleAlerts.size)

        // Recuperação com novos ciclos normais (14.0 km/L x 3 ciclos) -> alerta de consumo anterior é encerrado/normalizado automaticamente!
        database.fuelDao().insert(FuelEntryEntity(id = 7L, timestamp = now - 15 * dayMs, odometer = 12820.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
        database.fuelDao().insert(FuelEntryEntity(id = 8L, timestamp = now - 10 * dayMs, odometer = 13380.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
        database.fuelDao().insert(FuelEntryEntity(id = 9L, timestamp = now - 5 * dayMs, odometer = 13940.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))

        val syncedAfterRecovery = MaintenanceNotificationHelper.syncAlertRecords(database, now)
        val consumptionAfterRecovery = syncedAfterRecovery.filter { it.category == AlertCategory.CONSUMPTION.id }
        assertTrue(consumptionAfterRecovery.isNotEmpty())
        assertTrue(consumptionAfterRecovery.all { it.isResolved })

        // Separação por combustível: Etanol com queda própria gera alerta exclusivo sem afetar Gasolina já normalizada
        database.fuelDao().insert(FuelEntryEntity(id = 10L, timestamp = now - 4 * dayMs, odometer = 14300.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol Comum", isFullTank = true)) // ciclo misto -> excluído
        database.fuelDao().insert(FuelEntryEntity(id = 11L, timestamp = now - 3 * dayMs, odometer = 14680.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol Comum", isFullTank = true)) // 9.5
        database.fuelDao().insert(FuelEntryEntity(id = 12L, timestamp = now - 2 * dayMs, odometer = 15020.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol Comum", isFullTank = true)) // 8.5
        database.fuelDao().insert(FuelEntryEntity(id = 13L, timestamp = now - 1 * dayMs, odometer = 15320.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol Comum", isFullTank = true)) // 7.5 (queda progressiva!)

        val afterEthanolAlerts = MaintenanceNotificationHelper.syncAlertRecords(database, now)
            .filter { it.category == AlertCategory.CONSUMPTION.id }
        val ethanolActive = afterEthanolAlerts.filter { !it.isResolved && it.alertKey.contains("etanol_comum") }
        val gasolineResolved = afterEthanolAlerts.filter { it.alertKey.contains("gasolina_comum") }
        assertEquals(1, ethanolActive.size)
        assertTrue(gasolineResolved.all { it.isResolved })

        // Reincidência: se Gasolina voltar a cair progressivamente depois de normalizada, o alerta reabre automaticamente
        database.fuelDao().insert(FuelEntryEntity(id = 14L, timestamp = now + 1 * dayMs, odometer = 15880.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)) // ciclo misto -> excluído
        database.fuelDao().insert(FuelEntryEntity(id = 15L, timestamp = now + 2 * dayMs, odometer = 16440.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)) // 14.0
        database.fuelDao().insert(FuelEntryEntity(id = 16L, timestamp = now + 3 * dayMs, odometer = 16840.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)) // 10.0
        database.fuelDao().insert(FuelEntryEntity(id = 17L, timestamp = now + 4 * dayMs, odometer = 17200.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)) // 9.0

        val afterRecurrence = MaintenanceNotificationHelper.syncAlertRecords(database, now + 4 * dayMs)
            .filter { it.category == AlertCategory.CONSUMPTION.id }
        assertTrue(afterRecurrence.any { !it.isResolved && it.alertKey.contains("gasolina_comum") })
    }

    @Test
    fun concurrentAlertSyncAndEvaluate_doesNotDuplicateOrInterfereWithMaintenanceOrManualResolution() = runBlocking {
        val now = 1_710_000_000_000L

        database.maintenancePlanDao().insert(
            MaintenancePlanEntity(
                vehicleId = 1L,
                itemKey = "BRAKE_FLUID",
                name = "Fluido de freio",
                criterion = MaintenanceCriterion.KM.id,
                intervalKm = 10000.0,
                nextDueKm = 14900.0
            )
        )
        database.fuelDao().insert(FuelEntryEntity(id = 1L, timestamp = now - 40 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
        database.fuelDao().insert(FuelEntryEntity(id = 2L, timestamp = now - 30 * dayMs, odometer = 10560.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
        database.fuelDao().insert(FuelEntryEntity(id = 3L, timestamp = now - 20 * dayMs, odometer = 11120.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
        database.fuelDao().insert(FuelEntryEntity(id = 4L, timestamp = now - 10 * dayMs, odometer = 11500.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
        database.fuelDao().insert(FuelEntryEntity(id = 5L, timestamp = now - 2 * dayMs, odometer = 11880.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))

        // Execuções concorrentes de syncAlertRecords e evaluateAndNotify não devem duplicar alertas
        val jobs = (1..4).map { idx ->
            async(Dispatchers.Default) {
                if (idx % 2 == 0) {
                    MaintenanceNotificationHelper.syncAlertRecords(database, now)
                } else {
                    MaintenanceNotificationHelper.evaluateAndNotify(
                        context = context,
                        database = database,
                        nowMillis = now,
                        preferencesManager = preferencesManager,
                        dispatcher = { _, _, _, _ -> true },
                        smartDispatcher = { _, _, _, _ -> true }
                    )
                }
            }
        }
        jobs.awaitAll()

        val alerts = database.alertDao().getAllListSync()
        val consumptionAlerts = alerts.filter { it.category == AlertCategory.CONSUMPTION.id }
        assertEquals(1, consumptionAlerts.size)
        assertEquals(alerts.map { it.alertKey }.distinct().size, alerts.size)

        // Resolução manual permanece intacta mesmo após novo sync
        val target = consumptionAlerts.first()
        database.alertDao().updateResolvedState(target.id, true, now)
        val afterManualResolve = MaintenanceNotificationHelper.syncAlertRecords(database, now)
        assertTrue(afterManualResolve.first { it.id == target.id }.isResolved)
        assertTrue(database.maintenanceDao().getAllListSync().isEmpty())
    }
}
