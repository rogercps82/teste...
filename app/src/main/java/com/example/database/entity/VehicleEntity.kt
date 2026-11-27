package com.example.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.database.SyncUuidGenerator
import com.example.database.SyncUuidStrategy

/**
 * Entidade do Veículo único cadastrado no AUTOVEX 2.0.
 * Apenas um registro existe (id = 1).
 */
@Entity(
    tableName = "vehicles",
    indices = [
        Index(value = ["syncUuid"], unique = true)
    ]
)
data class VehicleEntity(
    @PrimaryKey val id: Long = 1L,
    val brand: String,
    val model: String,
    val year: Int,
    val plate: String,
    val vin: String = "",
    val fuelType: String = "FLEX",
    val tankCapacityLiters: Double = 50.0,
    val initialOdometer: Double = 0.0,
    val currentOdometer: Double = 0.0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "''") val syncUuid: String = SyncUuidGenerator.newUuid(),
    @ColumnInfo(defaultValue = "'HISTORICAL_UNVERIFIED_ORIGIN'")
    val syncUuidStrategy: String = SyncUuidStrategy.PERSISTED_UUID_V4,
    val deletedAt: Long? = null
)
