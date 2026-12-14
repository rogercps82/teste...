package com.example.domain.model

import com.example.database.entity.FuelEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FuelCalculationUtilsTest {

    @Test
    fun fuelTypeCatalog_blocksLegacyEngineSpecsAndResolvesPresetsCorrectly() {
        assertTrue(FuelTypeCatalog.selectorOptions.contains("Gasolina Comum"))
        assertTrue(FuelTypeCatalog.selectorOptions.contains("Gasolina Aditivada"))
        assertTrue(FuelTypeCatalog.selectorOptions.contains("Etanol"))
        assertTrue(FuelTypeCatalog.selectorOptions.contains("Diesel S10"))
        assertTrue(FuelTypeCatalog.selectorOptions.contains("Diesel S500"))
        assertTrue(FuelTypeCatalog.selectorOptions.contains("GNV"))
        assertTrue(FuelTypeCatalog.selectorOptions.contains("Outros"))
        assertFalse(FuelTypeCatalog.selectorOptions.any { it.contains("1.0", ignoreCase = true) })

        assertEquals(FuelTypeCatalog.GASOLINA_COMUM, FuelTypeCatalog.resolveFormDefault("1.0 Flex"))
        assertEquals(FuelTypeCatalog.GASOLINA_COMUM, FuelTypeCatalog.resolveFormDefault("Flex"))
        assertEquals(FuelTypeCatalog.GASOLINA_COMUM, FuelTypeCatalog.resolveFormDefault("Gasolina"))
        assertEquals(FuelTypeCatalog.DIESEL_S10, FuelTypeCatalog.resolveFormDefault("Diesel"))
        assertEquals(FuelTypeCatalog.DIESEL_S500, FuelTypeCatalog.resolveFormDefault("Diesel S500"))
        assertEquals(FuelTypeCatalog.ETANOL, FuelTypeCatalog.resolveFormDefault("Etanol"))
    }

    @Test
    fun calculateCycleKmLMap_consecutiveFullTanks_computesCorrectKmL() {
        val entry1 = FuelEntryEntity(id = 1L, odometer = 10000.0, liters = 45.0, pricePerLiter = 5.0, totalPrice = 225.0, fuelType = "Gasolina Comum", isFullTank = true)
        val entry2 = FuelEntryEntity(id = 2L, odometer = 10500.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)

        val resultMap = FuelCalculationUtils.calculateCycleKmLMap(listOf(entry1, entry2))

        assertNull(resultMap[1L])
        assertEquals(12.5, resultMap[2L]!!, 0.001)
    }

    @Test
    fun analyzeConsumptionCycles_partialFillsAccumulateUntilNextFullTankAndAutoStartNextCycle() {
        val e1 = FuelEntryEntity(id = 1L, timestamp = 1000L, odometer = 10000.0, liters = 45.0, pricePerLiter = 5.0, totalPrice = 225.0, fuelType = "Etanol", isFullTank = true)
        val e2 = FuelEntryEntity(id = 2L, timestamp = 2000L, odometer = 10250.0, liters = 15.0, pricePerLiter = 5.0, totalPrice = 75.0, fuelType = "Etanol", isFullTank = false)
        val e3 = FuelEntryEntity(id = 3L, timestamp = 3000L, odometer = 10600.0, liters = 35.0, pricePerLiter = 5.0, totalPrice = 175.0, fuelType = "Etanol", isFullTank = true)
        val e4 = FuelEntryEntity(id = 4L, timestamp = 4000L, odometer = 10800.0, liters = 10.0, pricePerLiter = 6.0, totalPrice = 60.0, fuelType = "Gasolina Comum", isFullTank = false)

        val analysis = FuelCalculationUtils.analyzeConsumptionCycles(listOf(e1, e2, e3, e4))

        // Partial e2 should not close cycle; full tank e3 closes Cycle #1 (600km / 50L = 12.0 km/L, R$250 total)
        assertEquals(1, analysis.completedCycles.size)
        val cycle1 = analysis.completedCycles.first()
        assertEquals(1, cycle1.cycleNumber)
        assertEquals(1L, cycle1.startEntry.id)
        assertEquals(3L, cycle1.endEntry.id)
        assertEquals(listOf(2L), cycle1.partialEntries.map { it.id })
        assertEquals(600.0, cycle1.distanceKm, 0.001)
        assertEquals(50.0, cycle1.totalLiters, 0.001)
        assertEquals(12.0, cycle1.kmPerLiter, 0.001)
        assertEquals(250.0, cycle1.totalCost, 0.001)
        assertEquals(250.0 / 600.0, cycle1.costPerKm, 0.001)

        // Closing full tank e3 automatically started Active Cycle 2, and e4 accumulated as partial
        assertNotNull(analysis.activeCycle)
        assertEquals(3L, analysis.activeCycle!!.referenceFullTank.id)
        assertEquals(1, analysis.activeCycle!!.partialEntries.size)
        assertEquals(10.0, analysis.activeCycle!!.accumulatedPartialLiters, 0.001)
        assertEquals(60.0, analysis.activeCycle!!.accumulatedPartialCost, 0.001)
    }

    @Test
    fun analyzeConsumptionCycles_multipleCompletedCycles_preservesPreviousCyclesAndOverallAverage() {
        val e1 = FuelEntryEntity(id = 1L, timestamp = 1000L, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)
        val e2 = FuelEntryEntity(id = 2L, timestamp = 2000L, odometer = 10400.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)
        val e3 = FuelEntryEntity(id = 3L, timestamp = 3000L, odometer = 11000.0, liters = 50.0, pricePerLiter = 6.0, totalPrice = 300.0, fuelType = "Gasolina Comum", isFullTank = true)

        val analysis = FuelCalculationUtils.analyzeConsumptionCycles(listOf(e1, e2, e3))

        assertEquals(2, analysis.completedCycles.size)
        assertEquals(10.0, analysis.completedCycles[0].kmPerLiter, 0.001)
        assertEquals(12.0, analysis.completedCycles[1].kmPerLiter, 0.001)
        // Overall: (400 + 600) / (40 + 50) = 1000 / 90 = 11.111...
        assertEquals(1000.0 / 90.0, analysis.overallRealKmL!!, 0.001)
        // Overall cost/km: (200 + 300) / 1000 = 0.50
        assertEquals(0.50, analysis.overallCycleCostPerKm!!, 0.001)
    }

    @Test
    fun calculateOverallRealKmL_withInsufficientData_returnsNull() {
        val singleEntry = FuelEntryEntity(id = 1L, odometer = 10000.0, liters = 45.0, pricePerLiter = 5.0, totalPrice = 225.0, fuelType = "Gasolina Comum", isFullTank = true)
        val overall = FuelCalculationUtils.calculateOverallRealKmL(listOf(singleEntry))
        assertNull(overall)
    }

    @Test
    fun filterByFuelType_outrosReturnsCustomFuelTypesOnly() {
        val standard = FuelEntryEntity(id = 1L, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)
        val custom = FuelEntryEntity(id = 2L, odometer = 10400.0, liters = 35.0, pricePerLiter = 7.0, totalPrice = 245.0, fuelType = "Gasolina Podium", isFullTank = true)

        val outrosFiltered = FuelCalculationUtils.filterByFuelType(listOf(standard, custom), FuelTypeCatalog.OUTROS)
        assertEquals(listOf(2L), outrosFiltered.map { it.id })
    }

    @Test
    fun calculateCostPerKm_computesCorrectly() {
        val costPerKm = FuelCalculationUtils.calculateCostPerKm(totalSpent = 500.0, totalDistanceKm = 500.0)
        assertEquals(1.0, costPerKm!!, 0.001)
    }

    @Test
    fun calculateAveragePricePerLiter_weightedByVolume() {
        val entry1 = FuelEntryEntity(id = 1L, odometer = 10000.0, liters = 10.0, pricePerLiter = 4.0, totalPrice = 40.0, fuelType = "Etanol", isFullTank = true)
        val entry2 = FuelEntryEntity(id = 2L, odometer = 10500.0, liters = 30.0, pricePerLiter = 6.0, totalPrice = 180.0, fuelType = "Etanol", isFullTank = true)

        val avgPrice = FuelCalculationUtils.calculateAveragePricePerLiter(listOf(entry1, entry2))
        assertEquals(5.5, avgPrice!!, 0.001)
    }

    @Test
    fun validateFuelEntry_invalidInputs_returnsErrors() {
        val invalidFuel = FuelCalculationUtils.validateFuelEntry(
            odometer = 10500.0, liters = 20.0, pricePerLiter = 5.0, totalPrice = 100.0, fuelType = "1.0 Flex", lastKnownOdometer = 10000.0
        )
        assertTrue(invalidFuel is FuelCalculationUtils.ValidationResult.Error)

        val blankFuel = FuelCalculationUtils.validateFuelEntry(
            odometer = 10500.0, liters = 20.0, pricePerLiter = 5.0, totalPrice = 100.0, fuelType = "   ", lastKnownOdometer = 10000.0
        )
        assertTrue(blankFuel is FuelCalculationUtils.ValidationResult.Error)

        val invalidLiters = FuelCalculationUtils.validateFuelEntry(
            odometer = 10000.0, liters = 0.0, pricePerLiter = 5.0, totalPrice = 100.0
        )
        assertTrue(invalidLiters is FuelCalculationUtils.ValidationResult.Error)

        val invalidOdometer = FuelCalculationUtils.validateFuelEntry(
            odometer = 9000.0, liters = 20.0, pricePerLiter = 5.0, totalPrice = 100.0, lastKnownOdometer = 10000.0, isEditMode = false
        )
        assertTrue(invalidOdometer is FuelCalculationUtils.ValidationResult.Error)

        val validCustomFuel = FuelCalculationUtils.validateFuelEntry(
            odometer = 10500.0, liters = 20.0, pricePerLiter = 5.0, totalPrice = 100.0, fuelType = "Gasolina Podium", lastKnownOdometer = 10000.0, isEditMode = false, tankCapacityLiters = 50.0
        )
        assertTrue(validCustomFuel is FuelCalculationUtils.ValidationResult.Success)

        val exactTankLimit = FuelCalculationUtils.validateFuelEntry(
            odometer = 10500.0, liters = 50.0, pricePerLiter = 5.0, totalPrice = 250.0, fuelType = "Gasolina Comum", lastKnownOdometer = 10000.0, isEditMode = false, tankCapacityLiters = 50.0
        )
        assertTrue(exactTankLimit is FuelCalculationUtils.ValidationResult.Success)

        val exceededTankLimit = FuelCalculationUtils.validateFuelEntry(
            odometer = 10500.0, liters = 50.01, pricePerLiter = 5.0, totalPrice = 250.05, fuelType = "Gasolina Comum", lastKnownOdometer = 10000.0, isEditMode = false, tankCapacityLiters = 50.0
        )
        assertTrue(exceededTankLimit is FuelCalculationUtils.ValidationResult.Error)
        assertEquals(FuelCalculationUtils.TANK_CAPACITY_EXCEEDED_ERROR, (exceededTankLimit as FuelCalculationUtils.ValidationResult.Error).message)

        val missingCapacity = FuelCalculationUtils.validateFuelEntry(
            odometer = 10500.0, liters = 20.0, pricePerLiter = 5.0, totalPrice = 100.0, fuelType = "Gasolina Comum", lastKnownOdometer = 10000.0, isEditMode = false, tankCapacityLiters = 0.0
        )
        assertTrue(missingCapacity is FuelCalculationUtils.ValidationResult.Error)
        assertEquals(FuelCalculationUtils.TANK_CAPACITY_MISSING_ERROR, (missingCapacity as FuelCalculationUtils.ValidationResult.Error).message)
    }

    @Test
    fun buildAutomaticMeasurementStatus_reflectsWaitingAndActiveStatesFromEntries() {
        val partialBeforeFull = FuelEntryEntity(id = 1L, timestamp = 1000L, odometer = 9800.0, liters = 15.0, pricePerLiter = 5.0, totalPrice = 75.0, fuelType = "Gasolina Comum", isFullTank = false)
        val waitingStatus = FuelCalculationUtils.buildAutomaticMeasurementStatus(listOf(partialBeforeFull), 9800.0)
        assertFalse(waitingStatus.isActive)
        assertEquals(AutomaticMeasurementStatus.STATUS_WAITING, waitingStatus.statusBadgeText)
        assertEquals(1, waitingStatus.preReferenceEntriesCount)

        val firstFull = FuelEntryEntity(id = 2L, timestamp = 2000L, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)
        val activePartial = FuelEntryEntity(id = 3L, timestamp = 3000L, odometer = 10200.0, liters = 10.0, pricePerLiter = 5.0, totalPrice = 50.0, fuelType = "Gasolina Comum", isFullTank = false)
        val activeStatus = FuelCalculationUtils.buildAutomaticMeasurementStatus(listOf(partialBeforeFull, firstFull, activePartial), 10350.0)
        assertTrue(activeStatus.isActive)
        assertEquals(AutomaticMeasurementStatus.STATUS_ACTIVE, activeStatus.statusBadgeText)
        assertEquals(10000.0, activeStatus.referenceStartOdometer!!, 0.001)
        assertEquals(350.0, activeStatus.currentCalculableDistanceKm, 0.001)
        assertEquals(1, activeStatus.partialFillsCount)
        assertEquals(10.0, activeStatus.accumulatedPartialLiters, 0.001)
    }

    @Test
    fun analyzeConsumptionCycles_ignoresSoftDeletedRefuelsAndDeletedOdometerCannotInflateActiveDistance() {
        val deletedHighOdometer = FuelEntryEntity(
            id = 1L, timestamp = 500L, odometer = 50000.0, liters = 45.0,
            pricePerLiter = 5.0, totalPrice = 225.0, fuelType = "Gasolina Comum",
            isFullTank = true, deletedAt = 600L
        )
        val firstActiveFull = FuelEntryEntity(
            id = 2L, timestamp = 1000L, odometer = 10000.0, liters = 40.0,
            pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum",
            isFullTank = true
        )
        val secondActiveFull = FuelEntryEntity(
            id = 3L, timestamp = 2000L, odometer = 10500.0, liters = 40.0,
            pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum",
            isFullTank = true
        )

        val analysis = FuelCalculationUtils.analyzeConsumptionCycles(
            listOf(deletedHighOdometer, firstActiveFull, secondActiveFull)
        )

        assertEquals(1, analysis.completedCycles.size)
        assertEquals(2L, analysis.completedCycles.single().startEntry.id)
        assertEquals(3L, analysis.completedCycles.single().endEntry.id)
        assertFalse(analysis.cycleKmLByEntryId.containsKey(1L))

        val activeStatus = FuelCalculationUtils.buildAutomaticMeasurementStatus(
            entries = listOf(firstActiveFull, deletedHighOdometer),
            currentVehicleOdometer = 10200.0
        )
        assertEquals(200.0, activeStatus.currentCalculableDistanceKm, 0.001)
    }


    @Test
    fun publicFuelHelpers_excludeSoftDeletedAndNonFiniteRecords() {
        val active = FuelEntryEntity(
            id = 1L, timestamp = 1000L, odometer = 10000.0, liters = 20.0,
            pricePerLiter = 5.0, totalPrice = 100.0, fuelType = "Gasolina Comum",
            isFullTank = true
        )
        val deleted = active.copy(
            id = 2L, timestamp = 2000L, odometer = 11000.0, totalPrice = 900.0,
            pricePerLiter = 45.0, deletedAt = 3000L
        )
        val invalid = active.copy(
            id = 3L, timestamp = 2500L, odometer = Double.NaN, liters = Double.POSITIVE_INFINITY
        )

        assertEquals(5.0, FuelCalculationUtils.calculateAveragePricePerLiter(listOf(active, deleted, invalid))!!, 0.001)
        assertEquals(listOf(1L), FuelCalculationUtils.filterByPeriod(listOf(active, deleted), FuelPeriodFilter.ALL).map { it.id })
        assertEquals(listOf(1L), FuelCalculationUtils.filterByFuelType(listOf(active, deleted), "TODOS").map { it.id })
        assertEquals(listOf(1L), FuelCalculationUtils.filterByFuelType(listOf(active, deleted), "Gasolina Comum").map { it.id })

        val analysis = FuelCalculationUtils.analyzeConsumptionCycles(
            listOf(
                active,
                active.copy(id = 4L, odometer = 10400.0, liters = 20.0, totalPrice = 100.0),
                invalid.copy(id = 5L, isFullTank = true)
            )
        )
        assertEquals(1, analysis.completedCycles.size)
        assertEquals(20.0, analysis.completedCycles.single().kmPerLiter, 0.001)
    }

    @Test
    fun calculateCostPerKm_rejectsNonFiniteInputs() {
        assertNull(FuelCalculationUtils.calculateCostPerKm(Double.NaN, 100.0))
        assertNull(FuelCalculationUtils.calculateCostPerKm(100.0, Double.POSITIVE_INFINITY))
    }

    @Test
    fun buildAutomaticMeasurementStatus_ignoresNonFiniteCurrentVehicleOdometer() {
        val full = FuelEntryEntity(
            id = 1L, timestamp = 1000L, odometer = 10000.0, liters = 40.0,
            pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum",
            isFullTank = true
        )
        val status = FuelCalculationUtils.buildAutomaticMeasurementStatus(
            entries = listOf(full),
            currentVehicleOdometer = Double.NaN
        )
        assertEquals(0.0, status.currentCalculableDistanceKm, 0.001)
    }

    @Test
    fun calculateAveragePricePerLiter_usesValidUnitPriceWhenStoredTotalIsZero() {
        val inconsistent = FuelEntryEntity(
            id = 1L, timestamp = 1000L, odometer = 10000.0, liters = 20.0,
            pricePerLiter = 6.0, totalPrice = 0.0, fuelType = "Gasolina Comum",
            isFullTank = true
        )
        assertEquals(6.0, FuelCalculationUtils.calculateAveragePricePerLiter(listOf(inconsistent))!!, 0.001)
    }

    @Test
    fun analyzeConsumptionCycles_rejectsOverflowedLitersAggregate() {
        val firstFull = FuelEntryEntity(
            id = 1L, timestamp = 1000L, odometer = 10000.0, liters = 1.0,
            pricePerLiter = 5.0, totalPrice = 5.0, fuelType = "Gasolina Comum",
            isFullTank = true
        )
        val partial = FuelEntryEntity(
            id = 2L, timestamp = 2000L, odometer = 10100.0, liters = Double.MAX_VALUE,
            pricePerLiter = 1.0, totalPrice = 1.0, fuelType = "Gasolina Comum",
            isFullTank = false
        )
        val closingFull = FuelEntryEntity(
            id = 3L, timestamp = 3000L, odometer = 10200.0, liters = Double.MAX_VALUE,
            pricePerLiter = 1.0, totalPrice = 1.0, fuelType = "Gasolina Comum",
            isFullTank = true
        )
        val analysis = FuelCalculationUtils.analyzeConsumptionCycles(listOf(firstFull, partial, closingFull))
        assertTrue(analysis.completedCycles.isEmpty())
        assertNull(analysis.cycleKmLByEntryId[3L])
    }

}
