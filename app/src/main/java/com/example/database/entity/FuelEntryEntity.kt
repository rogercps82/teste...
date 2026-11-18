package com.example.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Entidade para o Módulo de Combustível (preparada para expansão).
 */
@Entity(
    tableName = "fuel_entries",
    foreignKeys = [
        ForeignKey(
            entity = VehicleEntity::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["vehicleId"]), Index(value = ["odometer"])]
)
data class FuelEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val vehicleId: Long = 1L,
    val timestamp: Long = System.currentTimeMillis(),
    val odometer: Double,
    val liters: Double,
    val pricePerLiter: Double,
    val totalPrice: Double,
    val fuelType: String,
    val gasStation: String = "",
    val isFullTank: Boolean = true,
    val notes: String = ""
)
