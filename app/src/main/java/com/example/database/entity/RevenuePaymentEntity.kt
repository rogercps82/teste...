package com.example.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "revenue_payments",
    foreignKeys = [
        ForeignKey(
            entity = RevenueEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["revenueId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["revenueId"]),
        Index(value = ["paymentDate"])
    ]
)
data class RevenuePaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val revenueId: Long,
    val amount: Double,
    val paymentDate: Long = System.currentTimeMillis(),
    val notes: String = ""
)
