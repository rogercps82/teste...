package com.example.domain.repository

import com.example.database.entity.TripEntryEntity
import com.example.database.entity.TripHistoryTelemetry
import kotlinx.coroutines.flow.Flow

interface TripRepository {
    fun getAllTrips(): Flow<List<TripEntryEntity>>
    fun getActiveTrip(): Flow<TripEntryEntity?>
    suspend fun getActiveTripSync(): TripEntryEntity?
    suspend fun getLastTrip(): TripEntryEntity?
    suspend fun getById(id: Long): TripEntryEntity?
    suspend fun startTrip(
        origin: String,
        destination: String,
        startOdometer: Double,
        purpose: String,
        ratePerKm: Double,
        notes: String,
        startTimestamp: Long
    ): Result<Long>
    suspend fun finishTrip(
        tripId: Long,
        endOdometer: Double,
        endTimestamp: Long
    ): Result<Unit>
    suspend fun finishTripWithTelemetry(
        tripId: Long,
        endOdometer: Double,
        endTimestamp: Long,
        telemetry: TripHistoryTelemetry?
    ): Result<Unit> = finishTrip(tripId, endOdometer, endTimestamp)
    suspend fun updateTrip(trip: TripEntryEntity): Result<Unit>
    suspend fun deleteTrip(id: Long): Result<Unit>
    suspend fun reassociateTollsRetroactively(): Result<Int>
    suspend fun assignTollToTripManually(tollId: Long, tripId: Long?): Result<Unit>
    suspend fun getCurrentRatePerKm(vehicleId: Long = 1L, timestamp: Long = System.currentTimeMillis()): Double
}
