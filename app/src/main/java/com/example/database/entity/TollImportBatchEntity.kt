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
 * Lote semanal de importação de extrato Veloe em PDF.
 * Preserva rastreabilidade completa do arquivo de origem, período semanal e cópia privada local.
 */
@Entity(
    tableName = "toll_import_batches",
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
        Index(value = ["batchCode"], unique = true),
        Index(value = ["sourceFileSha256"]),
        Index(value = ["importedAt"]),
        Index(value = ["syncUuid"], unique = true)
    ]
)
data class TollImportBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val vehicleId: Long = AppConstants.SINGLE_VEHICLE_ID,
    val batchCode: String,
    val sourceFileName: String,
    val sourceFileSha256: String,
    val storedPdfPath: String = "",
    val weekStartMs: Long,
    val weekEndMs: Long,
    val weekLabel: String,
    val pageCount: Int = 1,
    val importedAt: Long = System.currentTimeMillis(),
    val notes: String = "",
    val reportedTotalAmount: Double? = null,
    val reportedTotalLabel: String? = null,
    val unparsedLinesCount: Int = 0,
    val duplicateWarningsCount: Int = 0,
    val importIssueNotes: String = "",
    @ColumnInfo(defaultValue = "''") val syncUuid: String = SyncUuidGenerator.newUuid(),
    @ColumnInfo(defaultValue = "'HISTORICAL_UNVERIFIED_ORIGIN'")
    val syncUuidStrategy: String = SyncUuidStrategy.PERSISTED_UUID_V4,
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)
