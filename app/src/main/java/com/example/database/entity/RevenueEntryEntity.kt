package com.example.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "revenue_entries",
    foreignKeys = [
        ForeignKey(
            entity = VehicleEntity::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TripEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["vehicleId"]),
        Index(value = ["tripId"]),
        Index(value = ["category"]),
        Index(value = ["status"])
    ]
)
data class RevenueEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val vehicleId: Long = 1L,
    val category: String, // "KM_REIMBURSEMENT", "TOLL_REIMBURSEMENT", "MANUAL_REVENUE"
    val description: String,
    val totalAmount: Double,
    val receivedAmount: Double = 0.0,
    val status: String = "PENDENTE", // "PENDENTE", "PARCIALMENTE_RECEBIDA", "RECEBIDA", "CANCELADA"
    val referenceDate: Long = System.currentTimeMillis(),
    val payer: String = "",
    val notes: String = "",
    val tripId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
