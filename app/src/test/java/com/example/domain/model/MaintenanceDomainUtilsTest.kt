package com.example.domain.model

import com.example.database.entity.MaintenancePlanEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MaintenanceDomainUtilsTest {

    @Test
    fun defaultCatalog_createsFiveUnconfiguredItemsWithoutFakeData() {
        val plans = DefaultMaintenanceCatalog.createUnconfiguredDefaultPlans(nowMillis = 1234L)
        assertEquals(5, plans.size)
        assertEquals(
            listOf("ENGINE_OIL", "OIL_FILTER", "AIR_FILTER", "FUEL_FILTER", "AC_FILTER"),
            plans.map { it.itemKey }
        )
        assertTrue(plans.all {
            it.criterion == MaintenanceCriterion.NONE.id &&
                it.intervalKm == null &&
                it.intervalDays == null &&
                it.nextDueKm == null &&
                it.nextDueDate == null &&
                it.lastMaintenanceKm == null &&
                it.lastMaintenanceDate == null &&
                it.lastPaidValue == null
        })
    }

    @Test
    fun evaluatePlanStatus_kmCriterion_distinguishesUpToDateUpcomingAndOverdue() {
        val plan = MaintenancePlanEntity(
            id = 1L,
            itemKey = "ENGINE_OIL",
            name = "Troca de óleo do motor",
            criterion = MaintenanceCriterion.KM.id,
            intervalKm = 10000.0,
            warningKmBefore = 500.0,
            lastMaintenanceKm = 10000.0,
            nextDueKm = 20000.0
        )

        val upToDate = MaintenanceDomainUtils.evaluatePlanStatus(plan, currentVehicleKm = 19000.0)
        assertEquals(MaintenanceDueStatus.UP_TO_DATE, upToDate.status)
        assertEquals(1000.0, upToDate.kmRemaining!!, 0.001)

        val upcoming = MaintenanceDomainUtils.evaluatePlanStatus(plan, currentVehicleKm = 19600.0)
        assertEquals(MaintenanceDueStatus.UPCOMING, upcoming.status)
        assertEquals(400.0, upcoming.kmRemaining!!, 0.001)

        val overdue = MaintenanceDomainUtils.evaluatePlanStatus(plan, currentVehicleKm = 20150.0)
        assertEquals(MaintenanceDueStatus.OVERDUE, overdue.status)
        assertEquals(-150.0, overdue.kmRemaining!!, 0.001)
    }

    @Test
    fun evaluatePlanStatus_dateCriterion_distinguishesUpToDateUpcomingAndOverdue() {
        val now = 1_700_000_000_000L
        val dayMs = MaintenanceDomainUtils.DAY_MS
        val plan = MaintenancePlanEntity(
            id = 2L,
            itemKey = "AC_FILTER",
            name = "Filtro de ar-condicionado",
            criterion = MaintenanceCriterion.DATE.id,
            intervalDays = 180,
            warningDaysBefore = 10,
            lastMaintenanceDate = now - 160 * dayMs,
            nextDueDate = now + 20 * dayMs
        )

        val upToDate = MaintenanceDomainUtils.evaluatePlanStatus(plan, currentVehicleKm = 10000.0, nowMillis = now)
        assertEquals(MaintenanceDueStatus.UP_TO_DATE, upToDate.status)

        val upcoming = MaintenanceDomainUtils.evaluatePlanStatus(plan, currentVehicleKm = 10000.0, nowMillis = now + 15 * dayMs)
        assertEquals(MaintenanceDueStatus.UPCOMING, upcoming.status)
        assertEquals(5, upcoming.daysRemaining)

        val overdue = MaintenanceDomainUtils.evaluatePlanStatus(plan, currentVehicleKm = 10000.0, nowMillis = now + 22 * dayMs)
        assertEquals(MaintenanceDueStatus.OVERDUE, overdue.status)
        assertTrue(overdue.daysRemaining!! < 0)
    }

    @Test
    fun evaluatePlanStatus_bothCriteria_triggersWhicheverComesFirst() {
        val now = 1_700_000_000_000L
        val dayMs = MaintenanceDomainUtils.DAY_MS
        val plan = MaintenancePlanEntity(
            id = 3L,
            itemKey = "OIL_FILTER",
            name = "Filtro de óleo",
            criterion = MaintenanceCriterion.BOTH.id,
            intervalKm = 10000.0,
            intervalDays = 180,
            warningKmBefore = 500.0,
            warningDaysBefore = 10,
            nextDueKm = 20000.0,
            nextDueDate = now + 60 * dayMs
        )

        // Date is still far (60 days left), but KM is already overdue (20050 >= 20000) -> OVERDUE
        val kmOverdue = MaintenanceDomainUtils.evaluatePlanStatus(plan, currentVehicleKm = 20050.0, nowMillis = now)
        assertEquals(MaintenanceDueStatus.OVERDUE, kmOverdue.status)

        // KM is far (15000 < 20000), but Date is upcoming (5 days left <= 10) -> UPCOMING
        val dateUpcoming = MaintenanceDomainUtils.evaluatePlanStatus(plan, currentVehicleKm = 15000.0, nowMillis = now + 55 * dayMs)
        assertEquals(MaintenanceDueStatus.UPCOMING, dateUpcoming.status)
    }

    @Test
    fun validatePlanInput_validatesRequiredCriterionFields() {
        val missingKm = MaintenanceDomainUtils.validatePlanInput(
            name = "Troca de óleo",
            criterion = MaintenanceCriterion.KM,
            intervalKm = null,
            intervalDays = null,
            lastKm = 10000.0,
            nextDueKm = null,
            lastDate = null,
            nextDueDate = null
        )
        assertTrue(missingKm is MaintenanceDomainUtils.ValidationResult.Error)

        val validBoth = MaintenanceDomainUtils.validatePlanInput(
            name = "Troca de óleo",
            criterion = MaintenanceCriterion.BOTH,
            intervalKm = 10000.0,
            intervalDays = 180,
            lastKm = 10000.0,
            nextDueKm = 20000.0,
            lastDate = 1_000_000L,
            nextDueDate = 1_000_000L + 180L * MaintenanceDomainUtils.DAY_MS
        )
        assertTrue(validBoth is MaintenanceDomainUtils.ValidationResult.Success)
        assertNull(
            MaintenanceDomainUtils.calculateNextDueKm(10000.0, MaintenanceCriterion.DATE, 10000.0)
        )
    }
}
