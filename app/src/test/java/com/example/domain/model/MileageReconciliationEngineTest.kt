package com.example.domain.model

import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.TripEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class MileageReconciliationEngineTest {

    private companion object {
        const val DELTA = 1e-6
        const val DAY_MS = 24L * 60L * 60L * 1000L
        const val BASE_TS = 1_780_000_000_000L
    }

    private fun vehicle(
        initialOdometer: Double = 0.0,
        currentOdometer: Double = 0.0
    ) = Vehicle(
        id = 1L,
        brand = "Toyota",
        model = "Corolla",
        year = 2024,
        plate = "ABC1D23",
        initialOdometer = initialOdometer,
        currentOdometer = currentOdometer,
        createdAt = BASE_TS,
        updatedAt = BASE_TS + 10 * DAY_MS
    )

    private fun fuel(
        id: Long,
        odometer: Double,
        dayOffset: Int,
        isFullTank: Boolean = true,
        liters: Double = 30.0,
        deletedAt: Long? = null
    ): FuelEntryEntity {
        val ts = BASE_TS + dayOffset * DAY_MS
        val price = 6.0
        return FuelEntryEntity(
            id = id,
            vehicleId = 1L,
            timestamp = ts,
            odometer = odometer,
            liters = liters,
            pricePerLiter = price,
            totalPrice = liters * price,
            fuelType = "Gasolina",
            isFullTank = isFullTank,
            updatedAt = ts,
            deletedAt = deletedAt
        )
    }

    private fun trip(
        id: Long,
        startOdo: Double,
        endOdo: Double?,
        startDayOffset: Int,
        endDayOffset: Int? = startDayOffset,
        purpose: String = "TRABALHO",
        ratePerKm: Double = 0.99,
        deletedAt: Long? = null
    ): TripEntryEntity {
        val startTs = BASE_TS + startDayOffset * DAY_MS + 3_600_000L
        val endTs = endDayOffset?.let { BASE_TS + it * DAY_MS + 7_200_000L }
        return TripEntryEntity(
            id = id,
            vehicleId = 1L,
            startTimestamp = startTs,
            endTimestamp = endTs,
            origin = "Base",
            destination = "Cliente $id",
            startOdometer = startOdo,
            endOdometer = endOdo,
            purpose = purpose,
            ratePerKm = ratePerKm,
            createdAt = startTs,
            updatedAt = endTs ?: startTs,
            deletedAt = deletedAt
        )
    }

    private fun assertMathematicalInvariants(result: MileageReconciliationResult) {
        assertTrue("workKm deve ser >= 0", result.workKm >= 0.0)
        assertTrue("personalKm deve ser >= 0", result.personalKm >= 0.0)
        assertTrue("workKm deve ser <= totalKm", result.workKm <= result.totalKm + DELTA)
        assertEquals("workKm + personalKm deve ser igual a totalKm", result.totalKm, result.workKm + result.personalKm, DELTA)
        assertEquals(
            "Soma dos intervalos deve igualar totalKm",
            result.totalKm,
            result.intervals.sumOf { it.totalKm },
            DELTA
        )

        result.intervals.forEach { interval ->
            assertTrue("Intervalo #${interval.index}: totalKm >= 0", interval.totalKm >= 0.0)
            assertTrue("Intervalo #${interval.index}: workKm >= 0", interval.workKm >= 0.0)
            assertTrue("Intervalo #${interval.index}: personalKm >= 0", interval.personalKm >= 0.0)
            assertTrue("Intervalo #${interval.index}: workKm <= totalKm", interval.workKm <= interval.totalKm + DELTA)
            assertEquals(
                "Intervalo #${interval.index}: workKm + personalKm == totalKm",
                interval.totalKm,
                interval.workKm + interval.personalKm,
                DELTA
            )
        }
    }

    @Test
    fun test01_exampleScenario_200000To200180_with60KmWork_returns60WorkAnd120Personal() {
        val v = vehicle(initialOdometer = 200_000.0, currentOdometer = 200_180.0)
        val fuels = listOf(
            fuel(1L, odometer = 200_000.0, dayOffset = 1, isFullTank = true),
            fuel(2L, odometer = 200_180.0, dayOffset = 4, isFullTank = true)
        )
        val trips = listOf(
            trip(10L, startOdo = 200_020.0, endOdo = 200_080.0, startDayOffset = 2, purpose = "TRABALHO")
        )

        val result = MileageReconciliationEngine.reconcile(v, fuels, trips)

        assertTrue(result.hasReliableBaseline)
        assertEquals(180.0, result.totalKm, DELTA)
        assertEquals(60.0, result.workKm, DELTA)
        assertEquals(120.0, result.personalKm, DELTA)
        assertEquals(1, result.validWorkTripsCount)
        assertFalse(result.hasAnomalies)
        assertMathematicalInvariants(result)
    }

    @Test
    fun test02_intervalWithoutTrips_classifies100PercentAsPersonal() {
        val v = vehicle(initialOdometer = 10_000.0, currentOdometer = 10_250.0)
        val fuels = listOf(
            fuel(1L, odometer = 10_000.0, dayOffset = 1, isFullTank = true),
            fuel(2L, odometer = 10_250.0, dayOffset = 5, isFullTank = true)
        )

        val result = MileageReconciliationEngine.reconcile(v, fuels, emptyList())

        assertTrue(result.hasReliableBaseline)
        assertEquals(250.0, result.totalKm, DELTA)
        assertEquals(0.0, result.workKm, DELTA)
        assertEquals(250.0, result.personalKm, DELTA)
        assertEquals(0, result.validWorkTripsCount)
        assertMathematicalInvariants(result)
    }

    @Test
    fun test03_intermediatePartialRefuel_reconcilesSubintervalsWithoutBreakingConsumptionCycle() {
        val v = vehicle(initialOdometer = 1_000.0, currentOdometer = 1_250.0)
        val fuels = listOf(
            fuel(1L, odometer = 1_000.0, dayOffset = 1, isFullTank = true, liters = 35.0),
            fuel(2L, odometer = 1_100.0, dayOffset = 3, isFullTank = false, liters = 10.0),
            fuel(3L, odometer = 1_250.0, dayOffset = 6, isFullTank = true, liters = 15.0)
        )
        val trips = listOf(
            trip(1L, startOdo = 1_020.0, endOdo = 1_070.0, startDayOffset = 2, purpose = "TRABALHO")
        )

        // Preserva o ciclo Tanque Cheio -> Tanque Cheio do FuelCalculationUtils intacto
        val cycles = FuelCalculationUtils.analyzeConsumptionCycles(fuels)
        assertEquals(1, cycles.completedCycles.size)
        assertEquals(250.0, cycles.completedCycles.first().distanceKm, DELTA)
        assertEquals(25.0, cycles.completedCycles.first().totalLiters, DELTA)

        // Reconciliador utiliza o marco parcial como checkpoint sem alterar os ciclos
        val result = MileageReconciliationEngine.reconcile(v, fuels, trips)

        assertEquals(2, result.intervals.size)
        assertEquals(100.0, result.intervals[0].totalKm, DELTA)
        assertEquals(50.0, result.intervals[0].workKm, DELTA)
        assertEquals(50.0, result.intervals[0].personalKm, DELTA)

        assertEquals(150.0, result.intervals[1].totalKm, DELTA)
        assertEquals(0.0, result.intervals[1].workKm, DELTA)
        assertEquals(150.0, result.intervals[1].personalKm, DELTA)

        assertEquals(250.0, result.totalKm, DELTA)
        assertEquals(50.0, result.workKm, DELTA)
        assertEquals(200.0, result.personalKm, DELTA)
        assertMathematicalInvariants(result)
    }

    @Test
    fun test04_workTripCrossingPartialCheckpoint_clipsExactlyAcrossBothIntervals() {
        val v = vehicle(initialOdometer = 200_000.0, currentOdometer = 200_250.0)
        val fuels = listOf(
            fuel(1L, odometer = 200_000.0, dayOffset = 1, isFullTank = true),
            fuel(2L, odometer = 200_100.0, dayOffset = 3, isFullTank = false),
            fuel(3L, odometer = 200_250.0, dayOffset = 6, isFullTank = true)
        )
        val trips = listOf(
            // Cruzando o abastecimento parcial de 200.100 km: 50 km antes + 100 km depois
            trip(1L, startOdo = 200_050.0, endOdo = 200_200.0, startDayOffset = 2, endDayOffset = 4, purpose = "TRABALHO")
        )

        val result = MileageReconciliationEngine.reconcile(v, fuels, trips)

        assertEquals(2, result.intervals.size)
        assertEquals(50.0, result.intervals[0].workKm, DELTA)
        assertEquals(50.0, result.intervals[0].personalKm, DELTA)
        assertEquals(100.0, result.intervals[1].workKm, DELTA)
        assertEquals(50.0, result.intervals[1].personalKm, DELTA)

        assertEquals(250.0, result.totalKm, DELTA)
        assertEquals(150.0, result.workKm, DELTA)
        assertEquals(100.0, result.personalKm, DELTA)
        assertMathematicalInvariants(result)
    }

    @Test
    fun test05_multipleDisjointWorkTrips_sumsAllValidWorkSegments() {
        val v = vehicle(initialOdometer = 5_000.0, currentOdometer = 5_120.0)
        val fuels = listOf(
            fuel(1L, odometer = 5_000.0, dayOffset = 1),
            fuel(2L, odometer = 5_120.0, dayOffset = 6)
        )
        val trips = listOf(
            trip(1L, startOdo = 5_005.0, endOdo = 5_015.0, startDayOffset = 2, purpose = "TRABALHO"), // 10 km
            trip(2L, startOdo = 5_030.0, endOdo = 5_055.0, startDayOffset = 3, purpose = "TRABALHO"), // 25 km
            trip(3L, startOdo = 5_080.0, endOdo = 5_095.0, startDayOffset = 4, purpose = "TRABALHO")  // 15 km
        )

        val result = MileageReconciliationEngine.reconcile(v, fuels, trips)

        assertEquals(120.0, result.totalKm, DELTA)
        assertEquals(50.0, result.workKm, DELTA)
        assertEquals(70.0, result.personalKm, DELTA)
        assertEquals(3, result.validWorkTripsCount)
        assertFalse(result.hasAnomalies)
        assertMathematicalInvariants(result)
    }

    @Test
    fun test06_explicitPersonalTrip_doesNotDoubleCountPersonalMileageAndPreservesRate() {
        val v = vehicle(initialOdometer = 5_000.0, currentOdometer = 5_100.0)
        val fuels = listOf(
            fuel(1L, odometer = 5_000.0, dayOffset = 1),
            fuel(2L, odometer = 5_100.0, dayOffset = 5)
        )
        val originalPersonalTrip = trip(
            id = 1L,
            startOdo = 5_020.0,
            endOdo = 5_060.0,
            startDayOffset = 3,
            purpose = "PESSOAL",
            ratePerKm = 1.25
        )

        val result = MileageReconciliationEngine.reconcile(v, fuels, listOf(originalPersonalTrip))

        assertEquals(100.0, result.totalKm, DELTA)
        assertEquals(0.0, result.workKm, DELTA)
        assertEquals(100.0, result.personalKm, DELTA) // Não soma 100 + 40 = 140
        assertEquals(1, result.explicitPersonalTripsCount)
        assertEquals(40.0, result.explicitPersonalTripsKm, DELTA)
        assertEquals(1.25, originalPersonalTrip.ratePerKm, DELTA)
        assertMathematicalInvariants(result)
    }

    @Test
    fun test07_inProgressWorkTrip_isNotCountedAsDefinitiveWorkAndFlagsAnomaly() {
        val v = vehicle(initialOdometer = 5_000.0, currentOdometer = 5_080.0)
        val fuels = listOf(
            fuel(1L, odometer = 5_000.0, dayOffset = 1),
            fuel(2L, odometer = 5_080.0, dayOffset = 3)
        )
        val activeTrip = trip(
            id = 99L,
            startOdo = 5_000.0,
            endOdo = null,
            startDayOffset = 2,
            endDayOffset = null,
            purpose = "TRABALHO"
        )

        val result = MileageReconciliationEngine.reconcile(v, fuels, listOf(activeTrip))

        assertEquals(80.0, result.totalKm, DELTA)
        assertEquals(0.0, result.workKm, DELTA)
        assertEquals(80.0, result.personalKm, DELTA)
        assertEquals(0, result.validWorkTripsCount)
        assertEquals(1, result.inProgressTripsCount)
        assertTrue(result.anomalies.any { it.type == MileageAnomalyType.TRIP_IN_PROGRESS && 99L in it.tripIds })
        assertMathematicalInvariants(result)
    }

    @Test
    fun test08_subsequentFinalizationOfActiveTrip_recalculatesCorrectlyAndClearsInProgressAnomaly() {
        val v = vehicle(initialOdometer = 5_000.0, currentOdometer = 5_080.0)
        val fuels = listOf(
            fuel(1L, odometer = 5_000.0, dayOffset = 1),
            fuel(2L, odometer = 5_080.0, dayOffset = 3)
        )
        val activeTrip = trip(
            id = 99L,
            startOdo = 5_000.0,
            endOdo = null,
            startDayOffset = 2,
            endDayOffset = null,
            purpose = "TRABALHO"
        )

        val beforeFinish = MileageReconciliationEngine.reconcile(v, fuels, listOf(activeTrip))
        assertEquals(0.0, beforeFinish.workKm, DELTA)
        assertEquals(80.0, beforeFinish.personalKm, DELTA)

        val finishedTrip = activeTrip.copy(
            endOdometer = 5_050.0,
            endTimestamp = activeTrip.startTimestamp + 3_600_000L
        )
        val afterFinish = MileageReconciliationEngine.reconcile(v, fuels, listOf(finishedTrip))

        assertEquals(80.0, afterFinish.totalKm, DELTA)
        assertEquals(50.0, afterFinish.workKm, DELTA)
        assertEquals(30.0, afterFinish.personalKm, DELTA)
        assertEquals(0, afterFinish.inProgressTripsCount)
        assertFalse(afterFinish.anomalies.any { it.type == MileageAnomalyType.TRIP_IN_PROGRESS })
        assertMathematicalInvariants(afterFinish)
    }

    @Test
    fun test09_overlappingWorkTrips_mergesIntervalsToAvoidDoubleCountingAndKeepsAnomalyVisible() {
        val v = vehicle(initialOdometer = 100.0, currentOdometer = 200.0)
        val fuels = listOf(
            fuel(1L, odometer = 100.0, dayOffset = 1),
            fuel(2L, odometer = 200.0, dayOffset = 5)
        )
        val trips = listOf(
            // [100..150] (50 km) e [130..170] (40 km) -> união matemática = [100..170] = 70 km
            trip(1L, startOdo = 100.0, endOdo = 150.0, startDayOffset = 2, purpose = "TRABALHO"),
            trip(2L, startOdo = 130.0, endOdo = 170.0, startDayOffset = 3, purpose = "TRABALHO")
        )

        val result = MileageReconciliationEngine.reconcile(v, fuels, trips)

        assertEquals(100.0, result.totalKm, DELTA)
        assertEquals(70.0, result.workKm, DELTA)
        assertEquals(30.0, result.personalKm, DELTA)
        assertTrue(result.anomalies.any { it.type == MileageAnomalyType.OVERLAPPING_TRIPS })
        assertMathematicalInvariants(result)
    }

    @Test
    fun test10_duplicateTrips_mergesWithoutDoubleCountingAndFlagsDuplicateAnomaly() {
        val v = vehicle(initialOdometer = 1_000.0, currentOdometer = 1_150.0)
        val fuels = listOf(
            fuel(1L, odometer = 1_000.0, dayOffset = 1),
            fuel(2L, odometer = 1_150.0, dayOffset = 5)
        )
        val trips = listOf(
            trip(1L, startOdo = 1_010.0, endOdo = 1_050.0, startDayOffset = 2, purpose = "TRABALHO"),
            trip(2L, startOdo = 1_010.0, endOdo = 1_050.0, startDayOffset = 2, purpose = "TRABALHO")
        )

        val result = MileageReconciliationEngine.reconcile(v, fuels, trips)

        assertEquals(150.0, result.totalKm, DELTA)
        assertEquals(40.0, result.workKm, DELTA)
        assertEquals(110.0, result.personalKm, DELTA)
        assertTrue(result.anomalies.any { it.type == MileageAnomalyType.DUPLICATE_TRIP })
        assertMathematicalInvariants(result)
    }

    @Test
    fun test11_invalidOdometerTrips_and_missingBaseline_emitAnomaliesAndDoNotFabricateMileage() {
        // Caso A: ausência de baseline confiável (0.0 inicial e apenas 1 abastecimento)
        val vNoBaseline = vehicle(initialOdometer = 0.0, currentOdometer = 200_000.0)
        val singleFuel = listOf(fuel(1L, odometer = 200_000.0, dayOffset = 1))
        val orphanTrip = trip(1L, startOdo = 200_010.0, endOdo = 200_050.0, startDayOffset = 2, purpose = "TRABALHO")

        val noBaselineResult = MileageReconciliationEngine.reconcile(vNoBaseline, singleFuel, listOf(orphanTrip))
        assertFalse(noBaselineResult.hasReliableBaseline)
        assertEquals(0.0, noBaselineResult.totalKm, DELTA)
        assertEquals(0.0, noBaselineResult.workKm, DELTA)
        assertEquals(0.0, noBaselineResult.personalKm, DELTA)
        assertTrue(noBaselineResult.anomalies.any { it.type == MileageAnomalyType.NO_RELIABLE_BASELINE })
        assertMathematicalInvariants(noBaselineResult)

        // Caso B: odômetro final < inicial, data final < inicial, odômetro inválido em abastecimento e viagem fora da faixa
        val v = vehicle(initialOdometer = 10_000.0, currentOdometer = 10_200.0)
        val fuels = listOf(
            fuel(1L, odometer = 10_000.0, dayOffset = 1),
            fuel(2L, odometer = -50.0, dayOffset = 2), // odômetro inválido
            fuel(3L, odometer = 10_200.0, dayOffset = 4)
        )
        val invertedOdoTrip = trip(10L, startOdo = 10_150.0, endOdo = 10_100.0, startDayOffset = 2, purpose = "TRABALHO")
        val invertedDateTrip = trip(11L, startOdo = 10_010.0, endOdo = 10_040.0, startDayOffset = 3, endDayOffset = 2, purpose = "TRABALHO")
        val outOfRangeTrip = trip(12L, startOdo = 10_180.0, endOdo = 10_250.0, startDayOffset = 3, purpose = "TRABALHO")

        val invalidResult = MileageReconciliationEngine.reconcile(
            vehicle = v,
            fuelEntries = fuels,
            tripEntries = listOf(invertedOdoTrip, invertedDateTrip, outOfRangeTrip)
        )

        assertTrue(invalidResult.hasReliableBaseline)
        assertEquals(200.0, invalidResult.totalKm, DELTA)
        // Apenas o trecho recortado [10_180..10_200] (20 km) do outOfRangeTrip está dentro da faixa; inválidos são excluídos
        assertEquals(20.0, invalidResult.workKm, DELTA)
        assertEquals(180.0, invalidResult.personalKm, DELTA)
        assertEquals(2, invalidResult.ignoredInvalidTripsCount)
        assertTrue(invalidResult.anomalies.any { it.type == MileageAnomalyType.INVALID_ODOMETER })
        assertTrue(invalidResult.anomalies.any { it.type == MileageAnomalyType.INVALID_TRIP_ODOMETER })
        assertTrue(invalidResult.anomalies.any { it.type == MileageAnomalyType.INVALID_TRIP_TIMESTAMP })
        assertTrue(invalidResult.anomalies.any { it.type == MileageAnomalyType.OUT_OF_RANGE_TRIP })
        assertMathematicalInvariants(invalidResult)
    }

    @Test
    fun test12_softDeletedRecords_areExcludedFromCheckpointsTripsAndAnomalies() {
        val nowDeleted = BASE_TS + 9 * DAY_MS
        val v = vehicle(initialOdometer = 20_000.0, currentOdometer = 20_100.0)
        val fuels = listOf(
            fuel(1L, odometer = 20_000.0, dayOffset = 1),
            fuel(2L, odometer = 20_050.0, dayOffset = 2, deletedAt = nowDeleted), // excluído logicamente
            fuel(3L, odometer = 20_100.0, dayOffset = 4)
        )
        val trips = listOf(
            trip(1L, startOdo = 20_010.0, endOdo = 20_030.0, startDayOffset = 2, purpose = "TRABALHO"), // 20 km válidos
            trip(2L, startOdo = 20_040.0, endOdo = 20_090.0, startDayOffset = 3, purpose = "TRABALHO", deletedAt = nowDeleted),
            trip(3L, startOdo = 20_060.0, endOdo = null, startDayOffset = 3, endDayOffset = null, purpose = "TRABALHO", deletedAt = nowDeleted)
        )

        val result = MileageReconciliationEngine.reconcile(v, fuels, trips)

        assertEquals(1, result.intervals.size) // 20.000 -> 20.100 direto, sem o fuel #2 deletado
        assertEquals(100.0, result.totalKm, DELTA)
        assertEquals(20.0, result.workKm, DELTA)
        assertEquals(80.0, result.personalKm, DELTA)
        assertEquals(1, result.validWorkTripsCount)
        assertEquals(0, result.inProgressTripsCount)
        assertFalse(result.hasAnomalies)
        assertMathematicalInvariants(result)
    }

    @Test
    fun test13_mathematicalInvariants_holdAcrossOpenIntervalMaintenanceValidationAndDecimals() {
        val v = vehicle(initialOdometer = 1_000.0, currentOdometer = 1_195.4)
        val fuels = listOf(
            fuel(1L, odometer = 1_000.0, dayOffset = 1, isFullTank = true),
            fuel(2L, odometer = 1_120.3, dayOffset = 3, isFullTank = false)
        )
        val maintenances = listOf(
            MaintenanceEntryEntity(
                id = 1L,
                vehicleId = 1L,
                timestamp = BASE_TS + 2 * DAY_MS,
                odometer = 1_150.0, // > fuel(day 3 = 1120.3) -> deve sinalizar inconsistência de validação
                title = "Troca de óleo",
                serviceType = "PREVENTIVE",
                isCompleted = true
            )
        )
        val trips = listOf(
            trip(1L, startOdo = 1_010.2, endOdo = 1_060.5, startDayOffset = 2, purpose = "TRABALHO"),
            trip(2L, startOdo = 1_110.0, endOdo = 1_160.1, startDayOffset = 3, endDayOffset = 4, purpose = "TRABALHO")
        )

        val result = MileageReconciliationEngine.reconcile(
            vehicle = v,
            fuelEntries = fuels,
            tripEntries = trips,
            maintenanceEntries = maintenances
        )

        assertTrue(result.hasReliableBaseline)
        assertEquals(2, result.intervals.size) // [1000..1120.3] e [1120.3..1195.4 (VEHICLE_CURRENT)]
        assertTrue(result.intervals.last().isOpenCurrentInterval)
        assertEquals(195.4, result.totalKm, DELTA)
        assertTrue(abs((result.workKm + result.personalKm) - result.totalKm) <= DELTA)
        assertTrue(result.anomalies.any { it.type == MileageAnomalyType.INCONSISTENT_INTERVAL })
        assertMathematicalInvariants(result)
    }
}
