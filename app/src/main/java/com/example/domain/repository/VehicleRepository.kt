package com.example.domain.repository

import com.example.domain.model.Vehicle
import com.example.domain.model.VehicleTelemetry
import kotlinx.coroutines.flow.Flow

interface VehicleRepository {
    fun getVehicleFlow(): Flow<Vehicle?>
    suspend fun getVehicle(): Vehicle?
    suspend fun saveVehicle(vehicle: Vehicle)
    suspend fun updateOdometer(newKm: Double)
    fun getTelemetryFlow(): Flow<VehicleTelemetry>
    fun getLastFuelEntryFlow(): Flow<com.example.database.entity.FuelEntryEntity?>
    suspend fun addFuelEntry(entry: com.example.database.entity.FuelEntryEntity)
    suspend fun getMaxHistoricalOdometer(): Double
    suspend fun ensureDefaultVehicleCreated()
}
