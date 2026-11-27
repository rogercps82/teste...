package com.example.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.constants.AppConstants
import com.example.database.SyncUuidGenerator
import com.example.database.SyncUuidStrategy
import com.example.database.TollAssociationStatus

/**
 * Passagem individual de pedágio importada de extrato Veloe (PDF) ou lançada manualmente.
 * Registra estritamente: data, horário, concessionária, rodovia, município,
 * valor, identificação do PDF de origem, identificação do lote e status financeiro de reembolso.
 */
@Entity(
    tableName = "toll_entries",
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
            entity = TripEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["vehicleId"]),
        Index(value = ["batchId"]),
        Index(value = ["tripId"]),
        Index(value = ["passageTimestamp"]),
        Index(value = ["concessionaire"]),
        Index(value = ["municipality"]),
        Index(value = ["entryOrigin"]),
        Index(value = ["syncUuid"], unique = true),
        Index(value = ["dedupKey"]), // Intencionalmente NÃO ÚNICO na v11
        Index(value = ["associationStatus"])
    ]
)
data class TollEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val vehicleId: Long = AppConstants.SINGLE_VEHICLE_ID,
    val batchId: Long? = null,
    val batchCode: String = "",
    val sourcePdfName: String = "",
    val passageTimestamp: Long,
    val dateText: String,
    val timeText: String,
    val concessionaire: String,
    val highway: String,
    val municipality: String,
    val amount: Double,
    val isPaid: Boolean = true,
    val isReimbursable: Boolean = true,
    val isReimbursed: Boolean = false,
    val reimbursedAt: Long? = null,
    val tripId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val plaza: String = "",
    val paymentMethod: String = "",
    val entryOrigin: String = "VELOE_IMPORT",
    @ColumnInfo(defaultValue = "''") val syncUuid: String = SyncUuidGenerator.newUuid(),
    @ColumnInfo(defaultValue = "'HISTORICAL_UNVERIFIED_ORIGIN'")
    val syncUuidStrategy: String = SyncUuidStrategy.PERSISTED_UUID_V4,
    @ColumnInfo(defaultValue = "''") val dedupKey: String = "",
    @ColumnInfo(defaultValue = "'UNASSOCIATED'") val associationStatus: String = TollAssociationStatus.UNASSOCIATED,
    val deletedAt: Long? = null
)
