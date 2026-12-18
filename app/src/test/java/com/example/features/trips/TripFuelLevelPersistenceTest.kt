package com.example.features.trips

import com.example.database.entity.FuelEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TripFuelLevelPersistenceTest {

    private fun refuel(
        id: Long,
        odometer: Double,
        liters: Double,
        full: Boolean,
        timestamp: Long = id * 1_000L,
        fuel: String = "Gasolina"
    ) = FuelEntryEntity(
        id = id,
        timestamp = timestamp,
        odometer = odometer,
        liters = liters,
        pricePerLiter = 5.0,
        totalPrice = liters * 5.0,
        fuelType = fuel,
        isFullTank = full
    )

    @Test
    fun manualFuelReferenceCountsAutomaticPersonalAndWorkMileageWithoutTripEntries() {
        // Sem TripEntry iniciada: o avanço do hodômetro já representa o percurso PESSOAL automático.
        assertEquals(
            125.0,
            Sandero10TelemetryPhysics.distanceSinceOdometerReference(2_000.0, 2_125.0)!!,
            0.001
        )
        assertNull(Sandero10TelemetryPhysics.distanceSinceOdometerReference(2_125.0, 2_000.0))
    }

    @Test
    fun reconstructsTankLevelFromLastFullFillAndLaterPartialFills() {
        val result = Sandero10TelemetryPhysics.estimateRemainingFuelLitersFromRefuels(
            fuelEntries = listOf(
                refuel(1, 1_000.0, 45.0, full = true),
                refuel(2, 1_100.0, 10.0, full = false)
            ),
            currentOdometerKm = 1_200.0,
            tankCapacityLiters = 45.0,
            historicalKmL = 10.0,
            fuelType = "Gasolina"
        )

        // 45 L - 10 L consumidos + 10 L abastecidos - 10 L consumidos.
        assertEquals(35.0, result!!, 0.001)
    }

    @Test
    fun aNewFullFillResetsTheReconstructedTankToCapacity() {
        val result = Sandero10TelemetryPhysics.estimateRemainingFuelLitersFromRefuels(
            fuelEntries = listOf(
                refuel(1, 1_000.0, 45.0, full = true),
                refuel(2, 1_100.0, 8.0, full = false),
                refuel(3, 1_150.0, 42.0, full = true)
            ),
            currentOdometerKm = 1_250.0,
            tankCapacityLiters = 45.0,
            historicalKmL = 10.0,
            fuelType = "Gasolina"
        )

        assertEquals(35.0, result!!, 0.001)
    }

    @Test
    fun doesNotUseAnotherFuelTypeOrInventLevelWithoutFullTankAnchor() {
        val result = Sandero10TelemetryPhysics.estimateRemainingFuelLitersFromRefuels(
            fuelEntries = listOf(refuel(1, 1_000.0, 45.0, full = true, fuel = "Etanol")),
            currentOdometerKm = 1_100.0,
            tankCapacityLiters = 45.0,
            historicalKmL = 10.0,
            fuelType = "Gasolina"
        )

        assertNull(result)
    }

    @Test
    fun partialRefuelDuringTripAddsFuelAndKeepsConsumptionProgressive() {
        val result = Sandero10TelemetryPhysics.applyTripRefuelsToRemainingLiters(
            openingLiters = 20.0,
            tripStartOdometerKm = 1_000.0,
            currentOdometerKm = 1_100.0,
            tripStartTimestampMs = 10_000L,
            fuelEntries = listOf(refuel(1, 1_050.0, 5.0, full = false, timestamp = 20_000L)),
            tankCapacityLiters = 45.0,
            historicalKmL = 10.0,
            fuelType = "Gasolina"
        )

        assertEquals(15.0, result!!, 0.001)
    }

    @Test
    fun fullRefuelDuringTripRestoresCapacityBeforeRemainingDistanceIsConsumed() {
        val result = Sandero10TelemetryPhysics.applyTripRefuelsToRemainingLiters(
            openingLiters = 20.0,
            tripStartOdometerKm = 1_000.0,
            currentOdometerKm = 1_100.0,
            tripStartTimestampMs = 10_000L,
            fuelEntries = listOf(refuel(1, 1_050.0, 40.0, full = true, timestamp = 20_000L)),
            tankCapacityLiters = 45.0,
            historicalKmL = 10.0,
            fuelType = "Gasolina"
        )

        assertEquals(40.0, result!!, 0.001)
    }

    @Test
    fun tripFuelProjectionUsesHistoricalDistanceWhenNoRefuelOccurs() {
        val result = Sandero10TelemetryPhysics.applyTripRefuelsToRemainingLiters(
            openingLiters = 20.0,
            tripStartOdometerKm = 1_000.0,
            currentOdometerKm = 1_100.0,
            tripStartTimestampMs = 10_000L,
            fuelEntries = emptyList(),
            tankCapacityLiters = 45.0,
            historicalKmL = 10.0,
            fuelType = "Gasolina"
        )

        // 100 km / 10 km/L = 10 L consumidos. A barra não deve usar a estimativa OBD/ralenti
        // mais alta que é exibida separadamente no monitor de combustível da viagem.
        assertEquals(10.0, result!!, 0.001)
    }
}
