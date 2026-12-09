package com.example.features.trips

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class TripPerformanceSummaryCodecTest {

    @Test
    fun encodeDecodePreservesTripMetricsAndTelemetrySamples() {
        val original = CompletedTripPerformanceSummary(
            tripId = 42L,
            origin = "Campinas",
            destination = "Araras",
            purpose = "PESSOAL",
            startTimestamp = 1_780_000_000_000L,
            endTimestamp = 1_780_003_600_000L,
            startOdometerKm = 100_000.0,
            endOdometerKm = 100_082.5,
            odometerDistanceKm = 82.5,
            gpsDistanceKm = 81.9,
            gpsLastFixTimestampMs = 1_780_003_590_000L,
            gpsLossDetectedAtMs = null,
            hasUnmeasuredGpsGap = false,
            distanceSource = "GPS",
            ratePerKm = 0.99,
            estimatedReimbursement = null,
            notes = "Teste de relatório",
            totalDurationMs = 3_600_000L,
            movingTimeMs = 3_000_000L,
            stoppedTimeMs = 600_000L,
            avgSpeedKmh = 82.5,
            maxSpeedKmh = 108.0,
            avgConsumptionKmL = 13.2,
            avgInstantConsumptionKmL = 12.8,
            bestInstantConsumptionKmL = 15.4,
            avgEngineLoadPct = 42.0,
            maxEngineLoadPct = 78.0,
            minEngineLoadPct = 12.0,
            engineLoadChangesCount = 5,
            engineLoadDistribution = EngineLoadDistribution(50.0, 40.0, 10.0),
            avgRpm = 2_650.0,
            maxRpm = 4_100f,
            rpmDistribution = RpmBandDistribution(35.0, 55.0, 10.0),
            maxCoolantTempC = 94,
            avgCoolantTempC = 90.5,
            tankCapacityLiters = 45.0,
            estimatedFuelLiters = 18.5,
            fuelBlocksLit = 4,
            estimatedAutonomyKm = 240.0,
            activeFuelLabel = "Gasolina",
            avgBatteryVoltageV = 14.1,
            minBatteryVoltageV = 13.7,
            maxBatteryVoltageV = 14.4,
            scoreBreakdown = TripPerformanceScoreBreakdown(
                overallScore = 86,
                ratingLabel = "MUITO BOM",
                dimensions = listOf(PerformanceDimensionMetric("speed", "Velocidade", 90, "Estável"))
            ),
            samples = listOf(
                TripTelemetrySample(
                    timestampMs = 1_780_000_001_000L,
                    elapsedSec = 1,
                    speedKmh = 75.0,
                    rpm = 2_400f,
                    engineLoadPct = 38.0,
                    coolantTempC = 89,
                    instantConsumptionKmL = 13.1,
                    batteryVoltageV = 14.2
                ),
                TripTelemetrySample(
                    timestampMs = 1_780_000_003_000L,
                    elapsedSec = 3,
                    speedKmh = 88.0,
                    rpm = 2_900f,
                    engineLoadPct = 48.0,
                    coolantTempC = 91,
                    instantConsumptionKmL = 12.5,
                    batteryVoltageV = 14.0
                )
            ),
            usedObdTelemetry = true,
            usedGpsTelemetry = true,
            vehicleDisplayName = "Renault Sandero 1.0"
        )

        val encoded = TripPerformanceSummaryCodec.encode(original)
        assertTrue(encoded.startsWith("gzip1:"))
        val decoded = TripPerformanceSummaryCodec.decode(encoded)

        assertNotNull(decoded)
        assertEquals(original.tripId, decoded!!.tripId)
        assertEquals(original.destination, decoded.destination)
        assertEquals(original.odometerDistanceKm, decoded.odometerDistanceKm, 0.001)
        assertEquals(original.distanceSource, decoded.distanceSource)
        assertEquals(original.hasUnmeasuredGpsGap, decoded.hasUnmeasuredGpsGap)
        assertEquals(original.avgBatteryVoltageV!!, decoded.avgBatteryVoltageV!!, 0.001)
        assertEquals(original.estimatedAutonomyKm!!, decoded.estimatedAutonomyKm!!, 0.001)
        assertEquals(original.minEngineLoadPct!!, decoded.minEngineLoadPct!!, 0.001)
        assertEquals(original.samples.size, decoded.samples.size)
        assertEquals(original.samples[1].batteryVoltageV!!, decoded.samples[1].batteryVoltageV!!, 0.001)
        assertEquals(original.scoreBreakdown.overallScore, decoded.scoreBreakdown.overallScore)
    }
}
