package com.example.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Entidade para o Módulo de Medições (pressão pneus, voltagem bateria, nível óleo, etc.).
 * Estruturada para suportar identificação de componentes (TIRE_FRONT_LEFT, etc.).
 */
@Entity(
    tableName = "measurement_entries",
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
data class MeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val vehicleId: Long = 1L,
    val timestamp: Long = System.currentTimeMillis(),
    val odometer: Double,
    val measurementType: String, // TIRE_PRESSURE, BATTERY_VOLTAGE, OIL_LEVEL, COOLANT_TEMP
    val componentId: String = "GENERAL", // TIRE_FRONT_LEFT, BATTERY, etc.
    val value: Double,
    val unit: String,
    val status: String = "NORMAL", // NORMAL, WARNING, CRITICAL
    val notes: String = ""
)
