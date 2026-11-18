package com.example.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "alert_records",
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
        Index(value = ["alertKey"], unique = true)
    ]
)
data class AlertRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val vehicleId: Long = 1L,
    val alertKey: String,
    val category: String, // MAINTENANCE, CONSUMPTION, COST, AUTONOMY
    val severity: String, // INFO, ATTENTION, CRITICAL
    val title: String,
    val description: String,
    val recommendation: String,
    val isResolved: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val resolvedAt: Long? = null,
    val lastNotifiedAt: Long? = null
)
