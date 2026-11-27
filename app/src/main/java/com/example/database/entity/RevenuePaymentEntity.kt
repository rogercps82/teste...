package com.example.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.database.SyncUuidGenerator
import com.example.database.SyncUuidStrategy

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
        Index(value = ["paymentDate"]),
        Index(value = ["syncUuid"], unique = true)
    ]
)
data class RevenuePaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val revenueId: Long,
    val amount: Double,
    val paymentDate: Long = System.currentTimeMillis(),
    val notes: String = "",
    @ColumnInfo(defaultValue = "''")
    val syncUuid: String = SyncUuidGenerator.newUuid(),
    @ColumnInfo(defaultValue = "'HISTORICAL_UNVERIFIED_ORIGIN'")
    val syncUuidStrategy: String = SyncUuidStrategy.PERSISTED_UUID_V4,
    @ColumnInfo(defaultValue = "0")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0")
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)
