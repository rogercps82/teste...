package com.example.features.trips

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.TripRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.TripHistoryTelemetry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TripHistoryTelemetryPersistenceTest {
    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var tripRepository: TripRepositoryImpl

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val preferences = PreferencesManager(context)
        VehicleRepositoryImpl(database, preferences).ensureDefaultVehicleCreated()
        tripRepository = TripRepositoryImpl(database, preferences)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun finishTrip_persistsGpsAndOdometerRecoveryMetrics() = runBlocking {
        val start = 1_780_000_000_000L
        val tripId = tripRepository.startTrip(
            origin = "Campinas",
            destination = "Leme",
            startOdometer = 100_000.0,
            purpose = "PESSOAL",
            ratePerKm = 0.99,
            notes = "",
            startTimestamp = start
        ).getOrThrow()

        val telemetry = TripHistoryTelemetry(
            gpsDistanceKm = 175.4,
            gpsMaxSpeedKmh = 92.0,
            gpsMovingTimeMs = 7_200_000L,
            gpsStoppedTimeMs = 1_200_000L,
            odometerRecoveredDistanceKm = 16.8,
            gpsLastFixTimestampMs = start + 7_000_000L,
            gpsLossDetectedAtMs = start + 7_900_000L,
            hasUnmeasuredGpsGap = true,
            distanceSource = "GPS_PLUS_ODOMETER_RECOVERY",
            fuelReferenceKmL = 12.4,
            autonomyStartKm = 310.0,
            autonomyEndKm = 118.0,
            estimatedDrivingFuelLiters = 14.2,
            idleTimeMs = 420_000L,
            estimatedIdleFuelLiters = 0.09,
            estimatedTotalFuelLiters = 14.29,
            fuelTypeAtStart = "Gasolina Comum",
            fuelEstimateMethod = "HISTORICAL_CYCLE_PLUS_RPM_IDLE_MODEL"
        )

        tripRepository.finishTripWithTelemetry(
            tripId = tripId,
            endOdometer = 100_192.2,
            endTimestamp = start + 8_400_000L,
            telemetry = telemetry
        ).getOrThrow()

        val saved = tripRepository.getById(tripId)
        assertNotNull(saved)
        assertEquals(175.4, saved!!.gpsDistanceKm!!, 0.001)
        assertEquals(92.0, saved.gpsMaxSpeedKmh!!, 0.001)
        assertEquals(7_200_000L, saved.gpsMovingTimeMs)
        assertEquals(1_200_000L, saved.gpsStoppedTimeMs)
        assertEquals(16.8, saved.odometerRecoveredDistanceKm!!, 0.001)
        assertEquals(start + 7_000_000L, saved.gpsLastFixTimestampMs)
        assertEquals(start + 7_900_000L, saved.gpsLossDetectedAtMs)
        assertEquals(true, saved.hasUnmeasuredGpsGap)
        assertEquals("GPS_PLUS_ODOMETER_RECOVERY", saved.distanceSource)
        assertEquals(12.4, saved.fuelReferenceKmL!!, 0.001)
        assertEquals(310.0, saved.autonomyStartKm!!, 0.001)
        assertEquals(118.0, saved.autonomyEndKm!!, 0.001)
        assertEquals(14.2, saved.estimatedDrivingFuelLiters!!, 0.001)
        assertEquals(420_000L, saved.idleTimeMs)
        assertEquals(0.09, saved.estimatedIdleFuelLiters!!, 0.001)
        assertEquals(14.29, saved.estimatedTotalFuelLiters!!, 0.001)
        assertEquals("Gasolina Comum", saved.fuelTypeAtStart)
        assertEquals("HISTORICAL_CYCLE_PLUS_RPM_IDLE_MODEL", saved.fuelEstimateMethod)
    }
}
