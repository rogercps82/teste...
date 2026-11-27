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
 * Registro de auditoria local das alterações de status de reembolso de pedágios.
 * Armazena alterações individuais ou em lote (incluindo reversões), sem gerar dados
 * sintéticos para passagens antigas criadas antes da v6.
 */
@Entity(
    tableName = "toll_reimbursement_history",
    foreignKeys = [
        ForeignKey(
            entity = VehicleEntity::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TollImportBatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["batchId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TollEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["tollEntryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["vehicleId"]),
        Index(value = ["batchId"]),
        Index(value = ["tollEntryId"]),
        Index(value = ["changedAt"]),
        Index(value = ["syncUuid"], unique = true)
    ]
)
data class TollReimbursementHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val vehicleId: Long = AppConstants.SINGLE_VEHICLE_ID,
    val batchId: Long? = null,
    val tollEntryId: Long,
    val batchCode: String,
    val sourcePdfName: String,
    val passageDateText: String,
    val passageTimeText: String,
    val concessionaire: String,
    val amount: Double,
    val previousReimbursed: Boolean,
    val newReimbursed: Boolean,
    val operationType: String,
    val changedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "''") val syncUuid: String = SyncUuidGenerator.newUuid(),
    @ColumnInfo(defaultValue = "'MIGRATION_ASSIGNED_V4'")
    val syncUuidStrategy: String = SyncUuidStrategy.PERSISTED_UUID_V4,
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)
