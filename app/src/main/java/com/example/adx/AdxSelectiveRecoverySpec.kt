package com.example.adx

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/**
 * Especificação estrita e imutável da Recuperação Pontual ADX 1.0 (registros de 04/12/2026).
 *
 * Contém exclusivamente a allowlist fechada dos 8 registros autorizados para restauração
 * (2 viagens, 2 pedágios e 4 receitas de reembolso) e os 3 registros-pai já existentes que
 * devem apenas ser validados/reutilizados sem modificação ou criação de dados fictícios.
 */
object AdxSelectiveRecoverySpec {

    const val TARGET_DATE_LABEL = "04/12/2026"

    const val VEHICLE_UUID = "8fb6b361-7ae4-5d49-b13b-01e155c8129e"
    const val KM_RATE_CONFIG_UUID = "f91e222e-ff79-584e-99a5-c3e3cc628456"
    const val VELOE_BATCH_UUID = "89963687-59c6-4651-9466-c4c320ae9383"

    const val TRIP_1_UUID = "cb7178bf-e6fa-46b9-9992-e0cbd16c871d"
    const val TRIP_2_UUID = "651e7407-d04e-48e6-88a7-2ac87852241b"

    const val TOLL_1_UUID = "60f7ec29-6bdd-486f-97ab-1d664a07c6e0"
    const val TOLL_2_UUID = "9d2a120a-0789-4db7-a5f6-5b59f78b397d"

    const val REV_KM_1_UUID = "c021617b-9f54-4cbe-98dc-bbd71c851437"
    const val REV_KM_2_UUID = "00d3456f-6e24-480a-8550-ee12628c9549"
    const val REV_TOLL_1_UUID = "83f702ce-a513-4b6f-95c9-710e78e9d0a7"
    const val REV_TOLL_2_UUID = "16b8c8c2-6903-49c8-9fb2-15634f8e6ef2"

    val AUTHORIZED_TRIP_UUIDS: Set<String> = linkedSetOf(
        TRIP_1_UUID,
        TRIP_2_UUID
    )

    val AUTHORIZED_TOLL_UUIDS: Set<String> = linkedSetOf(
        TOLL_1_UUID,
        TOLL_2_UUID
    )

    val AUTHORIZED_REVENUE_UUIDS: Set<String> = linkedSetOf(
        REV_KM_1_UUID,
        REV_KM_2_UUID,
        REV_TOLL_1_UUID,
        REV_TOLL_2_UUID
    )

    val ALL_AUTHORIZED_RECORD_UUIDS: Set<String> =
        AUTHORIZED_TRIP_UUIDS + AUTHORIZED_TOLL_UUIDS + AUTHORIZED_REVENUE_UUIDS

    /**
     * Vínculo esperado entre cada pedágio autorizado e sua viagem autorizada.
     */
    val EXPECTED_TOLL_TO_TRIP_UUID: Map<String, String> = mapOf(
        TOLL_1_UUID to TRIP_1_UUID,
        TOLL_2_UUID to TRIP_2_UUID
    )

    /**
     * Vínculo esperado e categoria esperada de cada lançamento financeiro autorizado.
     */
    val EXPECTED_REVENUE_SPECS: Map<String, Pair<String, String>> = mapOf(
        REV_KM_1_UUID to (TRIP_1_UUID to "KM_REIMBURSEMENT"),
        REV_KM_2_UUID to (TRIP_2_UUID to "KM_REIMBURSEMENT"),
        REV_TOLL_1_UUID to (TRIP_1_UUID to "TOLL_REIMBURSEMENT"),
        REV_TOLL_2_UUID to (TRIP_2_UUID to "TOLL_REIMBURSEMENT")
    )

    const val MAX_ADX_ZIP_BYTES: Long = 50L * 1024L * 1024L
    const val MAX_ADX_DECOMPRESSED_BYTES: Long = 100L * 1024L * 1024L
    const val MAX_ADX_ZIP_ENTRIES: Int = 512

    fun normalizeUuid(raw: String?): String = raw?.trim()?.lowercase(Locale.US).orEmpty()

    fun centsToDouble(cents: Long): Double =
        BigDecimal.valueOf(cents).movePointLeft(2).toDouble()

    fun doubleToCents(value: Double): Long =
        BigDecimal.valueOf(value)
            .movePointRight(2)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
}

enum class AdxSelectiveRecoveryPhase(val stepNumber: Int, val label: String) {
    AWAITING_FILE(1, "Aguardando pacote ADX FULL"),
    VALIDATING(2, "Validando pacote ADX e assinaturas"),
    ANALYZING(3, "Analisando dependências e conflitos"),
    READY_FOR_CONFIRMATION(4, "Simulação concluída • Aguardando confirmação"),
    COMMITTING(5, "Aplicando restauração pontual"),
    COMPLETED(6, "Restauração pontual concluída"),
    FAILED(7, "Falha de validação ou integridade")
}

enum class SelectiveItemDisposition {
    TO_INSERT,
    ALREADY_EXISTS_IDENTICAL,
    CONFLICT,
    MISSING_DEPENDENCY
}

data class SelectiveRecoveryItemDiagnostic(
    val entityType: String,
    val syncUuid: String,
    val title: String,
    val summary: String,
    val disposition: SelectiveItemDisposition,
    val reason: String? = null
)

data class SelectivePackageMetadata(
    val sourceLabel: String,
    val packageId: String,
    val traceId: String,
    val syncType: String,
    val protocolVersion: String,
    val profile: String,
    val createdAtMillis: Long,
    val rootDigestSha256: String,
    val signerFingerprintSha256: String,
    val zipEntryCount: Int
)

data class SelectiveDependencyCheck(
    val vehiclePresent: Boolean,
    val vehicleSummary: String,
    val kmRateConfigPresent: Boolean,
    val kmRateConfigSummary: String,
    val veloeBatchPresent: Boolean,
    val veloeBatchSummary: String,
    val missingDependencies: List<String>
)

data class AdxSelectiveRecoveryPreview(
    val packageMetadata: SelectivePackageMetadata,
    val dependencyCheck: SelectiveDependencyCheck,
    val itemDiagnostics: List<SelectiveRecoveryItemDiagnostic>,
    val tripsToInsertCount: Int,
    val tollsToInsertCount: Int,
    val revenuesToInsertCount: Int,
    val ignoredExistingCount: Int,
    val conflictCount: Int,
    val totalAuthorizedTripsInPackage: Int,
    val totalAuthorizedTollsInPackage: Int,
    val totalAuthorizedRevenuesInPackage: Int,
    val ignoredUnlistedRecordsCount: Int,
    val expectedTripDistanceKm: Double,
    val expectedKmReimbursementTotal: Double,
    val expectedTollTotal: Double,
    val expectedTollReimbursementTotal: Double,
    val blockingErrors: List<String>,
    val warnings: List<String>
) {
    val totalToInsertCount: Int
        get() = tripsToInsertCount + tollsToInsertCount + revenuesToInsertCount

    val canExecute: Boolean
        get() = blockingErrors.isEmpty() &&
            conflictCount == 0 &&
            dependencyCheck.missingDependencies.isEmpty()

    val hasPendingInserts: Boolean
        get() = canExecute && totalToInsertCount > 0
}

data class AdxSelectiveRecoveryResult(
    val sourceLabel: String,
    val packageId: String,
    val rootDigestSha256: String,
    val insertedTripsCount: Int,
    val insertedTollsCount: Int,
    val insertedRevenuesCount: Int,
    val ignoredExistingCount: Int,
    val reusedDependenciesCount: Int,
    val recoveredTripDistanceKm: Double,
    val recoveredKmReimbursementTotal: Double,
    val recoveredTollTotal: Double,
    val recoveredRevenuesTotal: Double,
    val recoveredUuids: List<String>,
    val idempotentNoOp: Boolean,
    val completedAtMillis: Long
) {
    val totalInsertedCount: Int
        get() = insertedTripsCount + insertedTollsCount + insertedRevenuesCount
}
