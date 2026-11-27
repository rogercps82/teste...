package com.example.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.database.SyncUuidGenerator
import com.example.database.SyncUuidStrategy

/**
 * Plano individual de manutenção preventiva (itens padrão e personalizados).
 * Os intervalos são configurados exclusivamente pelo usuário, sem imposição de valores fixos.
 */
@Entity(
    tableName = "maintenance_plans",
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
        Index(value = ["itemKey"], unique = true),
        Index(value = ["syncUuid"], unique = true)
    ]
)
data class MaintenancePlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val vehicleId: Long = 1L,
    val itemKey: String,
    val name: String,
    val isCustom: Boolean = false,
    val criterion: String = "NONE", // NONE, KM, DATE, BOTH
    val intervalKm: Double? = null,
    val intervalDays: Int? = null,
    val warningKmBefore: Double? = null,
    val warningDaysBefore: Int? = null,
    val lastMaintenanceDate: Long? = null,
    val lastMaintenanceKm: Double? = null,
    val nextDueDate: Long? = null,
    val nextDueKm: Double? = null,
    val lastPaidValue: Double? = null,
    val notes: String = "",
    val lastNotifiedAlertKey: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "''") val syncUuid: String = SyncUuidGenerator.newUuid(),
    @ColumnInfo(defaultValue = "'MIGRATION_ASSIGNED_V4'")
    val syncUuidStrategy: String = SyncUuidStrategy.PERSISTED_UUID_V4,
    val deletedAt: Long? = null
)
