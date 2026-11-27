package com.example.data.mapper

import com.example.database.SyncUuidGenerator
import com.example.database.SyncUuidStrategy
import com.example.database.entity.VehicleEntity
import com.example.domain.model.Vehicle

object VehicleMapper {

    fun toDomain(entity: VehicleEntity?): Vehicle? {
        if (entity == null) return null
        return Vehicle(
            id = entity.id,
            brand = entity.brand,
            model = entity.model,
            year = entity.year,
            plate = entity.plate,
            vin = entity.vin,
            fuelType = entity.fuelType,
            tankCapacityLiters = entity.tankCapacityLiters,
            initialOdometer = entity.initialOdometer,
            currentOdometer = entity.currentOdometer,
            notes = entity.notes,
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt,
            syncUuid = entity.syncUuid,
            syncUuidStrategy = entity.syncUuidStrategy
        )
    }

    fun toEntity(domain: Vehicle): VehicleEntity {
        val resolvedUuid = SyncUuidGenerator.ensureUuid(domain.syncUuid, "vehicles", domain.id)
        val resolvedStrategy = domain.syncUuidStrategy.trim().takeIf { SyncUuidStrategy.isValid(it) }
            ?: if (domain.syncUuid.isBlank()) SyncUuidStrategy.PERSISTED_UUID_V4 else SyncUuidStrategy.HISTORICAL_UNVERIFIED_ORIGIN
        return VehicleEntity(
            id = domain.id,
            brand = domain.brand,
            model = domain.model,
            year = domain.year,
            plate = domain.plate,
            vin = domain.vin,
            fuelType = domain.fuelType,
            tankCapacityLiters = domain.tankCapacityLiters,
            initialOdometer = domain.initialOdometer,
            currentOdometer = domain.currentOdometer,
            notes = domain.notes,
            createdAt = domain.createdAt,
            updatedAt = System.currentTimeMillis(),
            syncUuid = resolvedUuid,
            syncUuidStrategy = resolvedStrategy
        )
    }
}
