package com.example.data.repository

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.database.AutovexDatabase
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.MaintenanceCriterion
import com.example.domain.model.MaintenanceDomainUtils
import com.example.domain.model.TireInspectionInput
import com.example.domain.model.TireServiceInput
import com.example.domain.model.BatteryInspectionInput
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class MaintenanceRepositoryTest {

    private lateinit var database: AutovexDatabase
    private lateinit var repository: MaintenanceRepositoryImpl

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            database.vehicleDao().insertOrUpdate(
                VehicleEntity(
                    id = 1L,
                    brand = "AUTOVEX",
                    model = "GT",
                    year = 2026,
                    plate = "AVX-2026",
                    initialOdometer = 10000.0,
                    currentOdometer = 12000.0
                )
            )
        }
        repository = MaintenanceRepositoryImpl(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun ensureDefaultPlansExist_seedsFiveUnconfiguredItemsIdempotently() = runBlocking {
        repository.ensureDefaultPlansExist()
        repository.ensureDefaultPlansExist()

        val plans = database.maintenancePlanDao().getAllListSync()
        assertEquals(5, plans.size)
        assertTrue(plans.all { it.criterion == MaintenanceCriterion.NONE.id })
    }

    @Test
    fun tireServiceHistory_isPersistedAndDoesNotCreateFinancialExpense() = runBlocking {
        val id = repository.addTireServiceEntry(
            input = TireServiceInput(
                serviceTypeId = "ROTATION",
                workshop = "Auto Center",
                notes = "Padrão cruzado"
            ),
            completedDate = 1_700_000_000_000L,
            completedKm = 12500.0
        )

        val entry = database.maintenanceDao().getById(id)!!
        assertEquals("Rodízio de pneus", entry.title)
        assertEquals("AUTOVEX_TIRE_SERVICE_ROTATION", entry.planItemKey)
        assertEquals(0.0, entry.cost, 0.001)
        assertEquals(0, database.financialDao().getAllListSync().size)
    }

    @Test
    fun batteryInspection_isPersistedAndDoesNotCreateFinancialExpense() = runBlocking {
        val id = repository.addBatteryInspection(
            input = BatteryInspectionInput(
                voltage = 12.6,
                conditionId = "GOOD",
                workshop = "Auto Center",
                notes = "Teste após repouso"
            ),
            completedDate = 1_700_000_000_000L,
            completedKm = 12600.0
        )

        val entry = database.maintenanceDao().getById(id)!!
        assertEquals("Inspeção da bateria", entry.title)
        assertEquals("AUTOVEX_BATTERY_INSPECTION", entry.planItemKey)
        assertEquals(0.0, entry.cost, 0.001)
        assertEquals(0, database.financialDao().getAllListSync().size)
    }

    @Test
    fun confirmMaintenanceCompletion_recalculatesNextDueAndSyncsFinancialWithoutDoubleCounting() = runBlocking {
        val planId = repository.savePlan(
            MaintenancePlanEntity(
                vehicleId = 1L,
                itemKey = "ENGINE_OIL",
                name = "Troca de óleo do motor",
                criterion = MaintenanceCriterion.BOTH.id,
                intervalKm = 10000.0,
                intervalDays = 180,
                nextDueKm = 12500.0,
                nextDueDate = 1_700_000_000_000L
            )
        )

        val completedAt = 1_700_000_000_000L
        val entryId = repository.confirmMaintenanceCompletion(
            planId = planId,
            completedDate = completedAt,
            completedKm = 12600.0,
            paidValue = 320.0,
            workshop = "Oficina Precision",
            notes = "5W30 Sintético"
        )
        // Duplicate confirmation with same data returns same ID without duplicating financial/history
        val duplicateId = repository.confirmMaintenanceCompletion(
            planId = planId,
            completedDate = completedAt + 1000L,
            completedKm = 12600.0,
            paidValue = 320.0,
            workshop = "Oficina Precision",
            notes = "5W30 Sintético"
        )
        assertEquals(entryId, duplicateId)

        val history = database.maintenanceDao().getAllListSync()
        assertEquals(1, history.size)
        assertEquals(320.0, history.first().cost, 0.001)
        assertEquals(planId, history.first().planId)

        val finEntries = database.financialDao().getAllListSync()
        assertEquals(1, finEntries.size)
        assertEquals(320.0, finEntries.first().amount, 0.001)
        assertEquals(entryId, finEntries.first().linkedMaintenanceId)

        val updatedPlan = database.maintenancePlanDao().getById(planId)!!
        assertEquals(12600.0, updatedPlan.lastMaintenanceKm ?: 0.0, 0.001)
        assertEquals(22600.0, updatedPlan.nextDueKm ?: 0.0, 0.001)
        assertNotNull(updatedPlan.nextDueDate)
        assertEquals(
            MaintenanceDomainUtils.calculateNextDueDate(completedAt, MaintenanceCriterion.BOTH, 180),
            updatedPlan.nextDueDate
        )
        assertEquals(320.0, updatedPlan.lastPaidValue ?: 0.0, 0.001)

        // Vehicle odometer automatically advances to 12600 km
        assertEquals(12600.0, database.vehicleDao().getVehicle()?.currentOdometer ?: 0.0, 0.001)
    }

    @Test
    fun editAndDeleteMaintenanceEntry_updatesAndRemovesLinkedFinancialEntryCleanly() = runBlocking {
        val planId = repository.savePlan(
            MaintenancePlanEntity(
                vehicleId = 1L,
                itemKey = "BRAKE_FLUID",
                name = "Fluido de Freio",
                isCustom = true,
                criterion = MaintenanceCriterion.KM.id,
                intervalKm = 20000.0,
                nextDueKm = 30000.0
            )
        )

        val entryId = repository.confirmMaintenanceCompletion(
            planId = planId,
            completedDate = 1_700_000_000_000L,
            completedKm = 12200.0,
            paidValue = 180.0,
            workshop = "Auto Center",
            notes = ""
        )

        val createdEntry = database.maintenanceDao().getById(entryId)!!
        repository.updateMaintenanceEntry(createdEntry.copy(cost = 210.0, title = "Fluido de Freio DOT 4"))

        val finAfterEdit = database.financialDao().getAllListSync()
        assertEquals(1, finAfterEdit.size)
        assertEquals(210.0, finAfterEdit.first().amount, 0.001)
        assertTrue(finAfterEdit.first().description.contains("Fluido de Freio DOT 4"))

        // Delete maintenance entry -> linked financial entry is deleted too
        repository.deleteMaintenanceEntry(entryId)
        assertEquals(0, database.maintenanceDao().getAllListSync().size)
        assertEquals(0, database.financialDao().getAllListSync().size)

        // Delete custom plan succeeds, standard plan cannot be deleted
        repository.deleteCustomPlan(planId)
        assertEquals(0, database.maintenancePlanDao().getCountSync())
    }

    @Test
    fun correctiveClassification_onCompletionAdditionalEntryAndEdit_preservesFinancialTotalsAndLegacyEntries() = runBlocking {
        val planId = repository.savePlan(
            MaintenancePlanEntity(
                vehicleId = 1L,
                itemKey = "BRAKE_PADS",
                name = "Pastilhas de Freio",
                criterion = MaintenanceCriterion.KM.id,
                intervalKm = 20000.0,
                nextDueKm = 15000.0
            )
        )

        // 1. Confirmação de item do plano marcada como corretiva
        val planCompletionId = repository.confirmMaintenanceCompletion(
            planId = planId,
            completedDate = 1_700_000_000_000L,
            completedKm = 12300.0,
            paidValue = 450.0,
            workshop = "Oficina A",
            notes = "Desgaste prematuro",
            isCorrective = true
        )
        val planEntry = database.maintenanceDao().getById(planCompletionId)!!
        assertTrue(planEntry.isCorrective)

        // 2. Manutenção adicional marcada como corretiva
        val correctiveAdditionalId = repository.addAdditionalMaintenanceEntry(
            title = "Troca de Alternador",
            completedDate = 1_700_100_000_000L,
            completedKm = 12400.0,
            paidValue = 980.0,
            workshop = "Auto Elétrica",
            notes = "Queima súbita",
            isCorrective = true
        )
        val correctiveAdditional = database.maintenanceDao().getById(correctiveAdditionalId)!!
        assertTrue(correctiveAdditional.isCorrective)
        assertEquals("CORRECTIVE", correctiveAdditional.serviceType)
        assertEquals(null, correctiveAdditional.planId)

        // 3. Manutenção adicional preventiva/regular (sem marcar corretiva)
        val regularAdditionalId = repository.addAdditionalMaintenanceEntry(
            title = "Balanceamento e Geometria",
            completedDate = 1_700_200_000_000L,
            completedKm = 12500.0,
            paidValue = 160.0,
            workshop = "Pneus Center",
            notes = "",
            isCorrective = false
        )
        val regularAdditional = database.maintenanceDao().getById(regularAdditionalId)!!
        assertEquals(false, regularAdditional.isCorrective)
        assertEquals("PREVENTIVE", regularAdditional.serviceType)

        // Totais financeiros permanecem exatamente iguais aos valores lançados (450 + 980 + 160 = 1590)
        val finEntries = database.financialDao().getAllListSync()
        assertEquals(3, finEntries.size)
        assertEquals(1590.0, finEntries.sumOf { it.amount }, 0.001)

        // Alterna classificação corretiva na edição sem alterar registros anteriores
        repository.updateMaintenanceEntry(
            regularAdditional.copy(isCorrective = true, serviceType = "CORRECTIVE")
        )
        val updatedRegular = database.maintenanceDao().getById(regularAdditionalId)!!
        assertTrue(updatedRegular.isCorrective)
        assertTrue(database.maintenanceDao().getById(planCompletionId)!!.isCorrective)
        assertEquals(1590.0, database.financialDao().getAllListSync().sumOf { it.amount }, 0.001)
    }
    @Test
    fun addTireInspectionEntries_persistsEachSelectedTireWithoutCreatingFinancialExpenses() = runBlocking {
        val inputs = listOf(
            TireInspectionInput("FRONT_LEFT", "Dianteiro esquerdo", "{\"schemaVersion\":1,\"pressurePsi\":32}"),
            TireInspectionInput("FRONT_RIGHT", "Dianteiro direito", "{\"schemaVersion\":1,\"pressurePsi\":32}"),
            TireInspectionInput("REAR_LEFT", "Traseiro esquerdo", "{\"schemaVersion\":1,\"pressurePsi\":30}"),
            TireInspectionInput("REAR_RIGHT", "Traseiro direito", "{\"schemaVersion\":1,\"pressurePsi\":30}")
        )
        val saved = repository.addTireInspectionEntries(
            entries = inputs,
            completedDate = 1_700_000_000_000L,
            completedKm = 12000.0
        )

        assertEquals(4, saved)
        val history = database.maintenanceDao().getAllListSync()
        assertEquals(4, history.size)
        assertTrue(history.all { it.planItemKey?.startsWith("AUTOVEX_TIRE_") == true })
        assertTrue(history.all { it.serviceType == "INSPECTION" && it.cost == 0.0 })
        assertTrue(database.financialDao().getAllListSync().isEmpty())
    }
}
