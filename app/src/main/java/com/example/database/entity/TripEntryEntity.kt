package com.example.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Entidade para o Módulo de Viagens (Prompt 1).
 */
@Entity(
    tableName = "trip_entries",
    foreignKeys = [
        ForeignKey(
            entity = VehicleEntity::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["vehicleId"])]
)
data class TripEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val vehicleId: Long = 1L,
    val startTimestamp: Long = System.currentTimeMillis(),
    val endTimestamp: Long? = null,
    val origin: String,
    val destination: String,
    val startOdometer: Double,
    val endOdometer: Double? = null,
    val purpose: String = "TRABALHO", // "TRABALHO" (Profissional) or "PESSOAL"
    val ratePerKm: Double = 0.99, // Tarifa por km aplicável (padrão R$ 0,99)
    val tollCost: Double = 0.0,
    val isResidence: Boolean = false,
    val notes: String = ""
)
