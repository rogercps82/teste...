package com.example.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Entidade para o Módulo Financeiro (impostos, seguro, multas, estacionamento, pedágio).
 */
@Entity(
    tableName = "financial_entries",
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
        Index(value = ["linkedMaintenanceId"], unique = true)
    ]
)
data class FinancialEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val vehicleId: Long = 1L,
    val timestamp: Long = System.currentTimeMillis(),
    val category: String, // IPVA, LICENSING, INSURANCE, FINE, PARKING, TOLL, ACCESSORY, MAINTENANCE
    val description: String,
    val amount: Double,
    val isPaid: Boolean = true,
    val dueDate: Long? = null,
    val notes: String = "",
    val linkedMaintenanceId: Long? = null
)
