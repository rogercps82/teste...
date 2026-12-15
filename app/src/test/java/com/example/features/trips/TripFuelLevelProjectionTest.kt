package com.example.features.trips

import com.example.domain.model.BarLevelCalibration
import com.example.domain.model.CalibrationConfidenceStatus
import com.example.domain.model.FuelCalibrationSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class TripFuelLevelProjectionTest {

    private fun calibrationWithOnlyFourthBarMeasured(): FuelCalibrationSummary =
        FuelCalibrationSummary(
            fuelName = "Gasolina Comum",
            fuelKey = "GASOLINA",
            tankCapacityLiters = 45.0,
            confidenceStatus = CalibrationConfidenceStatus.EM_APRENDIZADO,
            totalValidObservations = 1,
            calibratedLevelsCount = 1,
            levels = (1..9).map { level ->
                val calibrated = level == 4
                BarLevelCalibration(
                    barLevel = level,
                    initialEstimatedLiters = level * 5.0,
                    learnedLiters = if (calibrated) 21.0 else null,
                    deltaFromInitialLiters = if (calibrated) 1.0 else null,
                    validObservationsCount = if (calibrated) 1 else 0,
                    outlierCount = 0,
                    spreadLiters = if (calibrated) 0.0 else null,
                    isConsolidated = calibrated,
                    isCalibrated = calibrated
                )
            },
            statusExplanation = "Calibração parcial"
        )

    @Test
    fun calibratedBarOverridesFallbackAndUncalibratedBarsUseFiveLiter1Point0Constant() {
        val calibration = calibrationWithOnlyFourthBarMeasured()

        assertEquals(15.0, Sandero10TelemetryPhysics.litersAtBarLevel(3, 45.0, calibration), 0.001)
        assertEquals(21.0, Sandero10TelemetryPhysics.litersAtBarLevel(4, 45.0, calibration), 0.001)
        assertEquals(25.0, Sandero10TelemetryPhysics.litersAtBarLevel(5, 45.0, calibration), 0.001)
        assertEquals(45.0, Sandero10TelemetryPhysics.litersAtBarLevel(9, 45.0, calibration), 0.001)
    }

    @Test
    fun fractionalGaugeInterpolatesBetweenCalibratedAndFallbackLevels() {
        val progress = Sandero10TelemetryPhysics.progressiveBarLevel(
            litersRemaining = 18.0,
            tankCapacityLiters = 45.0,
            calibration = calibrationWithOnlyFourthBarMeasured()
        )

        assertEquals(3.5, progress, 0.001)
    }

    @Test
    fun calibratedAnchorIsNeverOverriddenByHigherFallbackVolume() {
        val original = calibrationWithOnlyFourthBarMeasured()
        val calibration = original.copy(
            levels = original.levels.map { level ->
                if (level.barLevel == 4) level.copy(learnedLiters = 12.0) else level
            }
        )

        assertEquals(12.0, Sandero10TelemetryPhysics.litersAtBarLevel(4, 45.0, calibration), 0.001)
        assertTrue(Sandero10TelemetryPhysics.litersAtBarLevel(3, 45.0, calibration) < 12.0)
        assertEquals(
            4.0,
            Sandero10TelemetryPhysics.progressiveBarLevel(12.0, 45.0, calibration),
            0.001
        )
    }

    @Test
    fun tripFuelLevelUsesDistanceAndHistoricalAverageWithoutAddingIdleEstimateAgain() {
        assertEquals(
            2.0,
            Sandero10TelemetryPhysics.estimateFuelConsumedLiters(
                distanceKm = 24.0,
                historicalKmL = 12.0
            )!!,
            0.001
        )
        assertEquals(
            3,
            Sandero10TelemetryPhysics.progressiveBarLevel(
                litersRemaining = 14.0,
                tankCapacityLiters = 45.0,
                calibration = calibrationWithOnlyFourthBarMeasured()
            ).roundToInt()
        )
    }

    @Test
    fun fallbackScalesToRegisteredTankCapacity() {
        assertEquals(
            20.0,
            Sandero10TelemetryPhysics.litersAtBarLevel(4, 40.0, null),
            0.001
        )
    }
}
