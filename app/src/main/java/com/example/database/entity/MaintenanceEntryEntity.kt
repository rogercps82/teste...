package com.example.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.database.ExpenseScope
import com.example.database.SyncUuidGenerator
import com.example.database.SyncUuidStrategy

/**
 * Entidade para o Módulo de Manutenção (preventiva, corretiva, revisões).
 */
@Entity(
    tableName = "maintenance_entries",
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
data class MaintenanceEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val vehicleId: Long = 1L,
    val timestamp: Long = System.currentTimeMillis(),
    val odometer: Double,
    val title: String,
    val serviceType: String, // PREVENTIVE, CORRECTIVE, INSPECTION, UPGRADE
    val workshop: String = "",
    val cost: Double = 0.0,
    val nextDueKm: Double? = null,
    val nextDueDate: Long? = null,
    val isCompleted: Boolean = true,
    val notes: String = "",
    val planId: Long? = null,
    val planItemKey: String? = null,
    val isCorrective: Boolean = false,
    @ColumnInfo(defaultValue = "''")
    val syncUuid: String = SyncUuidGenerator.newUuid(),
    @ColumnInfo(defaultValue = "'HISTORICAL_UNVERIFIED_ORIGIN'")
    val syncUuidStrategy: String = SyncUuidStrategy.PERSISTED_UUID_V4,
    @ColumnInfo(defaultValue = "'PERSONAL'")
    val expenseScope: String = ExpenseScope.PERSONAL,
    @ColumnInfo(defaultValue = "0")
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)
