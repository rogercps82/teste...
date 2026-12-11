package com.example.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.database.SyncUuidGenerator
import com.example.database.SyncUuidStrategy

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
    indices = [
        Index(value = ["vehicleId"]),
        Index(value = ["syncUuid"], unique = true)
    ]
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
    val tollCost: Double = 0.0, // Campo legado preservado; passagens oficiais vinculadas residem em toll_entries
    val isResidence: Boolean = false,
    val notes: String = "",
    @ColumnInfo(defaultValue = "''") val syncUuid: String = SyncUuidGenerator.newUuid(),
    @ColumnInfo(defaultValue = "'HISTORICAL_UNVERIFIED_ORIGIN'")
    val syncUuidStrategy: String = SyncUuidStrategy.PERSISTED_UUID_V4,
    @ColumnInfo(defaultValue = "0") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null,
    val gpsDistanceKm: Double? = null,
    val gpsMaxSpeedKmh: Double? = null,
    val gpsMovingTimeMs: Long? = null,
    val gpsStoppedTimeMs: Long? = null,
    val odometerRecoveredDistanceKm: Double? = null,
    val gpsLastFixTimestampMs: Long? = null,
    val gpsLossDetectedAtMs: Long? = null,
    val hasUnmeasuredGpsGap: Boolean? = null,
    val distanceSource: String? = null,
    // Estimativas de combustível congeladas no encerramento do deslocamento.
    val fuelReferenceKmL: Double? = null,
    val autonomyStartKm: Double? = null,
    val autonomyEndKm: Double? = null,
    val estimatedDrivingFuelLiters: Double? = null,
    val idleTimeMs: Long? = null,
    val estimatedIdleFuelLiters: Double? = null,
    val estimatedTotalFuelLiters: Double? = null,
    val fuelTypeAtStart: String? = null,
    val fuelEstimateMethod: String? = null
)
