package com.example.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.constants.AppConstants
import com.example.database.SyncUuidGenerator
import com.example.database.SyncUuidStrategy

/**
 * Histórico versionado de tarifas de reembolso por quilômetro (R$/km).
 *
 * Armazena a vigência histórica de tarifas sem alterar `trip_entries.ratePerKm` nem
 * recalcular reembolsos de viagens já registradas.
 */
@Entity(
    tableName = "km_rate_configs",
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
        Index(value = ["effectiveFrom"]),
        Index(value = ["syncUuid"], unique = true)
    ]
)
data class KmRateConfigEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val vehicleId: Long = AppConstants.SINGLE_VEHICLE_ID,
    @ColumnInfo(defaultValue = "''") val syncUuid: String = SyncUuidGenerator.newUuid(),
    @ColumnInfo(defaultValue = "'HISTORICAL_UNVERIFIED_ORIGIN'")
    val syncUuidStrategy: String = SyncUuidStrategy.PERSISTED_UUID_V4,
    val ratePerKm: Double,
    val effectiveFrom: Long,
    val effectiveTo: Long? = null,
    @ColumnInfo(defaultValue = "''") val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)
