package com.example.domain.model

import com.example.core.util.Formatters
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.MeasurementEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import java.util.Locale
import kotlin.math.abs

enum class IntegrityStatus(val label: String) {
    ALL_GOOD("Tudo certo"),
    ATTENTION("Atenção"),
    NEEDS_REVIEW("Necessita revisão"),
    INSUFFICIENT_DATA("Dados insuficientes")
}

enum class IntegrityCategory(val label: String) {
    FUEL("Abastecimentos"),
    CYCLES("Ciclos"),
    ODOMETER("Odômetro"),
    FINANCIAL("Financeiro")
}

enum class IntegrityTargetModule(val route: String, val label: String) {
    FUEL("abastecer", "Módulo Combustível"),
    VEHICLE("vehicle_profile", "Perfil do Veículo"),
    MAINTENANCE("manutencao", "Módulo Manutenção"),
    FINANCIAL("financeiro", "Módulo Financeiro"),
    TOLLS("gestao_pedagios", "Gestão de Pedágios")
}

data class IntegrityFinding(
    val id: String,
    val category: IntegrityCategory,
    val status: IntegrityStatus,
    val title: String,
    val explanation: String,
    val guidance: String,
    val relatedRecordLabel: String? = null,
    val relatedRecordId: Long? = null,
    val relatedTimestampMs: Long? = null,
    val relatedOdometerKm: Double? = null,
    val relatedAmount: Double? = null,
    val recordSnapshotLines: List<String> = emptyList(),
    val targetModule: IntegrityTargetModule? = null
)

data class IntegrityCategorySummary(
    val category: IntegrityCategory,
    val status: IntegrityStatus,
    val checksPerformed: Int,
    val cleanCount: Int,
    val attentionCount: Int,
    val needsReviewCount: Int,
    val insufficientCount: Int,
    val summaryMessage: String
)

data class DataIntegrityReport(
    val evaluatedAtMs: Long = System.currentTimeMillis(),
    val overallStatus: IntegrityStatus = IntegrityStatus.INSUFFICIENT_DATA,
    val totalChecksCount: Int = 0,
    val cleanRecordsCount: Int = 0,
    val attentionCount: Int = 0,
    val needsReviewCount: Int = 0,
    val insufficientDataCount: Int = 0,
    val categorySummaries: List<IntegrityCategorySummary> = emptyList(),
    val findings: List<IntegrityFinding> = emptyList(),
    val completedCyclesCount: Int = 0,
    val mixedCyclesCount: Int = 0,
    val hasActiveCycle: Boolean = false,
    val reimbursableTollsCount: Int = 0
)

/**
 * Motor diagnóstico 100% offline da Central de Integridade dos Dados.
 *
 * Regras absolutas:
 * - Opera em modo exclusivamente de leitura/diagnóstico.
 * - Jamais exclui, altera, corrige ou reescreve registros ou backups.
 * - Reaproveita FuelCalculationUtils, ChartsAdvancedAnalytics e RealVehicleCostEngine.
 */
object DataIntegrityEngine {

    private const val DUPLICATE_TIME_WINDOW_MS = 5 * 60 * 1000L
    private const val PRICE_TOTAL_TOLERANCE = 0.50
    private const val MIN_PLAUSIBLE_KML = 1.5
    private const val MAX_PLAUSIBLE_KML = 45.0
    private val localeBr = Locale.forLanguageTag("pt-BR")

    fun evaluate(
        vehicle: Vehicle?,
        fuelEntries: List<FuelEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity>,
        maintenancePlans: List<MaintenancePlanEntity>,
        financialEntries: List<FinancialEntryEntity>,
        measurements: List<MeasurementEntity>,
        tollBatches: List<TollImportBatchEntity>,
        tollEntries: List<TollEntryEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): DataIntegrityReport {
        val findings = mutableListOf<IntegrityFinding>()

        // 1. Verificação de Abastecimentos
        val fuelStats = auditFuelEntries(vehicle, fuelEntries, findings)

        // 2. Verificação de Ciclos
        val cyclesAnalysis = FuelCalculationUtils.analyzeConsumptionCycles(fuelEntries)
        val cycleStats = auditCycles(fuelEntries, cyclesAnalysis, findings)

        // 3. Verificação de Odômetro
        val odometerStats = auditOdometer(vehicle, fuelEntries, maintenanceEntries, measurements, findings)

        // 4. Verificação Financeira e Pedágios
        val financialStats = auditFinancial(
            maintenanceEntries = maintenanceEntries,
            financialEntries = financialEntries,
            tollBatches = tollBatches,
            tollEntries = tollEntries,
            findings = findings
        )

        val categorySummaries = listOf(fuelStats, cycleStats, odometerStats, financialStats)
        val totalChecks = categorySummaries.sumOf { it.checksPerformed }
        val cleanCount = categorySummaries.sumOf { it.cleanCount }
        val attentionCount = findings.count { it.status == IntegrityStatus.ATTENTION }
        val needsReviewCount = findings.count { it.status == IntegrityStatus.NEEDS_REVIEW }
        val insufficientCount = findings.count { it.status == IntegrityStatus.INSUFFICIENT_DATA }

        val overallStatus = when {
            needsReviewCount > 0 -> IntegrityStatus.NEEDS_REVIEW
            attentionCount > 0 -> IntegrityStatus.ATTENTION
            totalChecks == 0 || (fuelEntries.isEmpty() && maintenanceEntries.isEmpty() && financialEntries.isEmpty() && tollEntries.isEmpty()) ->
                IntegrityStatus.INSUFFICIENT_DATA
            else -> IntegrityStatus.ALL_GOOD
        }

        val sortedFindings = findings.sortedWith(
            compareBy<IntegrityFinding>(
                { statusRank(it.status) },
                { it.category.ordinal },
                { -(it.relatedTimestampMs ?: 0L) }
            )
        )

        val mixedCyclesCount = cyclesAnalysis.completedCycles.count {
            ChartsAdvancedAnalytics.attributeCycle(it).isMixedFuel
        }

        return DataIntegrityReport(
            evaluatedAtMs = nowMs,
            overallStatus = overallStatus,
            totalChecksCount = totalChecks,
            cleanRecordsCount = cleanCount,
            attentionCount = attentionCount,
            needsReviewCount = needsReviewCount,
            insufficientDataCount = insufficientCount,
            categorySummaries = categorySummaries,
            findings = sortedFindings,
            completedCyclesCount = cyclesAnalysis.completedCycles.size,
            mixedCyclesCount = mixedCyclesCount,
            hasActiveCycle = cyclesAnalysis.activeCycle != null,
            reimbursableTollsCount = tollEntries.count { it.isReimbursable }
        )
    }

    private fun auditFuelEntries(
        vehicle: Vehicle?,
        fuelEntries: List<FuelEntryEntity>,
        findings: MutableList<IntegrityFinding>
    ): IntegrityCategorySummary {
        if (fuelEntries.isEmpty()) {
            findings.add(
                IntegrityFinding(
                    id = "fuel_insufficient_empty",
                    category = IntegrityCategory.FUEL,
                    status = IntegrityStatus.INSUFFICIENT_DATA,
                    title = "Sem abastecimentos para verificar",
                    explanation = "Ainda não existem abastecimentos registrados para validar litros, preços ou sequência.",
                    guidance = "Registre abastecimentos reais na aba Abastecer para habilitar as verificações automáticas.",
                    targetModule = IntegrityTargetModule.FUEL
                )
            )
            return IntegrityCategorySummary(
                category = IntegrityCategory.FUEL,
                status = IntegrityStatus.INSUFFICIENT_DATA,
                checksPerformed = 1,
                cleanCount = 0,
                attentionCount = 0,
                needsReviewCount = 0,
                insufficientCount = 1,
                summaryMessage = "Nenhum abastecimento registrado ainda."
            )
        }

        var checks = 0
        var cleanEntries = 0
        val tankCapacity = vehicle?.tankCapacityLiters?.takeIf { it.isFinite() && it > 0.0 }
        val initialKm = vehicle?.initialOdometer?.takeIf { it.isFinite() && it >= 0.0 }
        val sortedByTime = fuelEntries.sortedWith(compareBy<FuelEntryEntity>({ it.timestamp }, { it.id }))
        val flaggedEntryIds = mutableSetOf<Long>()

        sortedByTime.forEachIndexed { index, entry ->
            var entryHasIssue = false
            val snapshot = buildFuelSnapshot(entry)

            // Obrigatoriedade e validade básica
            checks++
            if (entry.fuelType.isBlank() || entry.timestamp <= 0L) {
                entryHasIssue = true
                flaggedEntryIds.add(entry.id)
                findings.add(
                    IntegrityFinding(
                        id = "fuel_missing_${entry.id}",
                        category = IntegrityCategory.FUEL,
                        status = IntegrityStatus.NEEDS_REVIEW,
                        title = "Abastecimento com dados obrigatórios ausentes",
                        explanation = "O registro #${entry.id} possui tipo de combustível em branco ou data inválida.",
                        guidance = "Abra Combustível > Histórico e edite o registro #${entry.id} para preencher combustível e data válidos.",
                        relatedRecordLabel = "Abastecimento #${entry.id}",
                        relatedRecordId = entry.id,
                        relatedTimestampMs = entry.timestamp,
                        relatedOdometerKm = entry.odometer,
                        relatedAmount = entry.totalPrice,
                        recordSnapshotLines = snapshot,
                        targetModule = IntegrityTargetModule.FUEL
                    )
                )
            }

            // Litros, preços e multiplicação matemática
            checks++
            val invalidValues = !entry.liters.isFinite() || entry.liters <= 0.0 ||
                !entry.pricePerLiter.isFinite() || entry.pricePerLiter <= 0.0 ||
                !entry.totalPrice.isFinite() || entry.totalPrice <= 0.0
            if (invalidValues) {
                entryHasIssue = true
                flaggedEntryIds.add(entry.id)
                findings.add(
                    IntegrityFinding(
                        id = "fuel_invalid_values_${entry.id}",
                        category = IntegrityCategory.FUEL,
                        status = IntegrityStatus.NEEDS_REVIEW,
                        title = "Litros ou valores financeiros inválidos",
                        explanation = "O abastecimento #${entry.id} apresenta litros, preço por litro ou total menor ou igual a zero.",
                        guidance = "Revise os valores de litros e preço em Combustível > Histórico antes de considerá-lo nos relatórios.",
                        relatedRecordLabel = "Abastecimento #${entry.id}",
                        relatedRecordId = entry.id,
                        relatedTimestampMs = entry.timestamp,
                        relatedOdometerKm = entry.odometer,
                        relatedAmount = entry.totalPrice,
                        recordSnapshotLines = snapshot,
                        targetModule = IntegrityTargetModule.FUEL
                    )
                )
            } else {
                val expectedTotal = entry.liters * entry.pricePerLiter
                if (abs(expectedTotal - entry.totalPrice) > PRICE_TOTAL_TOLERANCE) {
                    entryHasIssue = true
                    flaggedEntryIds.add(entry.id)
                    findings.add(
                        IntegrityFinding(
                            id = "fuel_total_mismatch_${entry.id}",
                            category = IntegrityCategory.FUEL,
                            status = IntegrityStatus.ATTENTION,
                            title = "Divergência entre litros × preço/L e valor total",
                            explanation = "Litros × preço (${Formatters.formatCurrency(expectedTotal)}) difere do total registrado (${Formatters.formatCurrency(entry.totalPrice)}).",
                            guidance = "Confira o comprovante da bomba em Combustível > Histórico caso não tenha havido desconto ou taxa.",
                            relatedRecordLabel = "Abastecimento #${entry.id}",
                            relatedRecordId = entry.id,
                            relatedTimestampMs = entry.timestamp,
                            relatedOdometerKm = entry.odometer,
                            relatedAmount = entry.totalPrice,
                            recordSnapshotLines = snapshot,
                            targetModule = IntegrityTargetModule.FUEL
                        )
                    )
                }
            }

            // Capacidade do tanque
            checks++
            if (tankCapacity != null && entry.liters.isFinite() && entry.liters > tankCapacity + 0.01) {
                entryHasIssue = true
                flaggedEntryIds.add(entry.id)
                findings.add(
                    IntegrityFinding(
                        id = "fuel_over_capacity_${entry.id}",
                        category = IntegrityCategory.FUEL,
                        status = IntegrityStatus.NEEDS_REVIEW,
                        title = "Volume superior à capacidade configurada do tanque",
                        explanation = "Foram registrados ${Formatters.formatLiters(entry.liters)}, acima da capacidade de ${Formatters.formatLiters(tankCapacity)} definida no veículo.",
                        guidance = "Verifique se os litros estão corretos no Histórico ou ajuste a capacidade real do tanque na aba Veículo.",
                        relatedRecordLabel = "Abastecimento #${entry.id}",
                        relatedRecordId = entry.id,
                        relatedTimestampMs = entry.timestamp,
                        relatedOdometerKm = entry.odometer,
                        relatedAmount = entry.totalPrice,
                        recordSnapshotLines = snapshot,
                        targetModule = IntegrityTargetModule.FUEL
                    )
                )
            }

            // Odômetro compatível com inicial e sequência cronológica
            checks++
            if (!entry.odometer.isFinite() || entry.odometer <= 0.0 ||
                (initialKm != null && entry.odometer < initialKm)
            ) {
                entryHasIssue = true
                flaggedEntryIds.add(entry.id)
                findings.add(
                    IntegrityFinding(
                        id = "fuel_odo_invalid_${entry.id}",
                        category = IntegrityCategory.FUEL,
                        status = IntegrityStatus.NEEDS_REVIEW,
                        title = "Quilometragem incompatível com o veículo",
                        explanation = "O abastecimento #${entry.id} registra ${Formatters.formatNumber(entry.odometer, 0)} km, valor inválido ou inferior ao odômetro inicial (${Formatters.formatNumber(initialKm ?: 0.0, 0)} km).",
                        guidance = "Revise manualmente o odômetro deste lançamento em Combustível > Histórico ou no Perfil do Veículo.",
                        relatedRecordLabel = "Abastecimento #${entry.id}",
                        relatedRecordId = entry.id,
                        relatedTimestampMs = entry.timestamp,
                        relatedOdometerKm = entry.odometer,
                        relatedAmount = entry.totalPrice,
                        recordSnapshotLines = snapshot,
                        targetModule = IntegrityTargetModule.FUEL
                    )
                )
            } else if (index > 0) {
                val prev = sortedByTime[index - 1]
                if (prev.odometer.isFinite() && entry.odometer < prev.odometer) {
                    entryHasIssue = true
                    flaggedEntryIds.add(entry.id)
                    findings.add(
                        IntegrityFinding(
                            id = "fuel_odo_sequence_${entry.id}",
                            category = IntegrityCategory.FUEL,
                            status = IntegrityStatus.NEEDS_REVIEW,
                            title = "Sequência de odômetro invertida entre abastecimentos",
                            explanation = "Em ${Formatters.formatDate(entry.timestamp)}, o odômetro (${Formatters.formatNumber(entry.odometer, 0)} km) é menor que o registro anterior (${Formatters.formatNumber(prev.odometer, 0)} km em ${Formatters.formatDate(prev.timestamp)}).",
                            guidance = "Confira a data, hora e quilometragem de ambos os registros para evitar distorção na formação automática de ciclos.",
                            relatedRecordLabel = "Abastecimentos #${prev.id} e #${entry.id}",
                            relatedRecordId = entry.id,
                            relatedTimestampMs = entry.timestamp,
                            relatedOdometerKm = entry.odometer,
                            relatedAmount = entry.totalPrice,
                            recordSnapshotLines = snapshot,
                            targetModule = IntegrityTargetModule.FUEL
                        )
                    )
                }
            }

            // Possível duplicidade
            checks++
            if (index > 0) {
                val prev = sortedByTime[index - 1]
                val closeTime = abs(entry.timestamp - prev.timestamp) <= DUPLICATE_TIME_WINDOW_MS
                val sameOdometer = abs(entry.odometer - prev.odometer) < 0.01
                val sameLiters = abs(entry.liters - prev.liters) < 0.01
                val sameFuel = ChartsAdvancedAnalytics.fuelKey(entry.fuelType) == ChartsAdvancedAnalytics.fuelKey(prev.fuelType)
                if ((closeTime && sameOdometer && sameLiters && sameFuel) ||
                    (sameOdometer && sameLiters && sameFuel && entry.isFullTank == prev.isFullTank)
                ) {
                    entryHasIssue = true
                    flaggedEntryIds.add(entry.id)
                    findings.add(
                        IntegrityFinding(
                            id = "fuel_duplicate_${prev.id}_${entry.id}",
                            category = IntegrityCategory.FUEL,
                            status = IntegrityStatus.ATTENTION,
                            title = "Possível abastecimento duplicado",
                            explanation = "Os registros #${prev.id} e #${entry.id} compartilham odômetro (${Formatters.formatNumber(entry.odometer, 0)} km), volume (${Formatters.formatLiters(entry.liters)}) e combustível (${entry.fuelType}).",
                            guidance = "Verifique em Combustível > Histórico se houve lançamento repetido; nenhuma exclusão automática foi realizada.",
                            relatedRecordLabel = "Abastecimentos #${prev.id} / #${entry.id}",
                            relatedRecordId = entry.id,
                            relatedTimestampMs = entry.timestamp,
                            relatedOdometerKm = entry.odometer,
                            relatedAmount = entry.totalPrice,
                            recordSnapshotLines = snapshot,
                            targetModule = IntegrityTargetModule.FUEL
                        )
                    )
                }
            }

            if (!entryHasIssue) cleanEntries++
        }

        val catFindings = findings.filter { it.category == IntegrityCategory.FUEL }
        val needsReview = catFindings.count { it.status == IntegrityStatus.NEEDS_REVIEW }
        val attention = catFindings.count { it.status == IntegrityStatus.ATTENTION }
        val status = when {
            needsReview > 0 -> IntegrityStatus.NEEDS_REVIEW
            attention > 0 -> IntegrityStatus.ATTENTION
            else -> IntegrityStatus.ALL_GOOD
        }

        return IntegrityCategorySummary(
            category = IntegrityCategory.FUEL,
            status = status,
            checksPerformed = checks,
            cleanCount = cleanEntries,
            attentionCount = attention,
            needsReviewCount = needsReview,
            insufficientCount = 0,
            summaryMessage = if (catFindings.isEmpty()) {
                "${fuelEntries.size} abastecimento(s) validado(s) sem inconsistências."
            } else {
                "${catFindings.size} ocorrência(s) identificada(s) em ${fuelEntries.size} abastecimento(s)."
            }
        )
    }

    private fun auditCycles(
        fuelEntries: List<FuelEntryEntity>,
        analysis: FuelCyclesAnalysis,
        findings: MutableList<IntegrityFinding>
    ): IntegrityCategorySummary {
        if (fuelEntries.isEmpty()) {
            return IntegrityCategorySummary(
                category = IntegrityCategory.CYCLES,
                status = IntegrityStatus.INSUFFICIENT_DATA,
                checksPerformed = 1,
                cleanCount = 0,
                attentionCount = 0,
                needsReviewCount = 0,
                insufficientCount = 1,
                summaryMessage = "Nenhum ciclo formado até o momento."
            )
        }

        var checks = 0
        var cleanCycles = 0

        // Verificar transições Tanque Cheio que não geram ciclo válido (ex.: distância <= 0 entre dois tanques cheios)
        val sortedForCycles = fuelEntries.sortedWith(
            compareBy<FuelEntryEntity>({ it.odometer }, { it.timestamp }, { it.id })
        )
        var prevFull: FuelEntryEntity? = null
        sortedForCycles.filter { it.isFullTank }.forEach { full ->
            checks++
            val prev = prevFull
            if (prev != null && full.odometer <= prev.odometer) {
                findings.add(
                    IntegrityFinding(
                        id = "cycle_zero_dist_${prev.id}_${full.id}",
                        category = IntegrityCategory.CYCLES,
                        status = IntegrityStatus.NEEDS_REVIEW,
                        title = "Tanque cheio sem avanço de odômetro",
                        explanation = "Dois abastecimentos marcados como Tanque Cheio (#${prev.id} e #${full.id}) possuem a mesma quilometragem (${Formatters.formatNumber(full.odometer, 0)} km), impedindo o fechamento válido do ciclo.",
                        guidance = "Revise em Combustível > Histórico se um dos lançamentos foi parcial ou teve odômetro digitado incorretamente.",
                        relatedRecordLabel = "Tanque cheio #${full.id}",
                        relatedRecordId = full.id,
                        relatedTimestampMs = full.timestamp,
                        relatedOdometerKm = full.odometer,
                        relatedAmount = full.totalPrice,
                        recordSnapshotLines = buildFuelSnapshot(full),
                        targetModule = IntegrityTargetModule.FUEL
                    )
                )
            }
            prevFull = full
        }

        // Verificar registros pré-referência (parciais antes do primeiro Tanque Cheio)
        checks++
        if (analysis.preReferenceEntriesCount > 0) {
            findings.add(
                IntegrityFinding(
                    id = "cycle_pre_ref",
                    category = IntegrityCategory.CYCLES,
                    status = IntegrityStatus.ATTENTION,
                    title = "${analysis.preReferenceEntriesCount} abastecimento(s) anterior(es) ao 1º Tanque Cheio",
                    explanation = "Abastecimentos parciais registrados antes do primeiro Tanque Cheio não pertencem a nenhum ciclo e ficam fora da média histórica de km/L.",
                    guidance = "Comportamento esperado do cálculo automático; mantenha lançamentos de Tanque Cheio para fechar ciclos completos.",
                    targetModule = IntegrityTargetModule.FUEL
                )
            )
        }

        // Auditar cada ciclo completo
        analysis.completedCycles.forEach { cycle ->
            checks++
            val attr = ChartsAdvancedAnalytics.attributeCycle(cycle)
            val extremeKmL = !cycle.kmPerLiter.isFinite() ||
                cycle.kmPerLiter < MIN_PLAUSIBLE_KML ||
                cycle.kmPerLiter > MAX_PLAUSIBLE_KML

            when {
                attr.isMixedFuel -> {
                    findings.add(
                        IntegrityFinding(
                            id = "cycle_mixed_${cycle.cycleNumber}",
                            category = IntegrityCategory.CYCLES,
                            status = IntegrityStatus.ATTENTION,
                            title = "Ciclo #${cycle.cycleNumber} com mistura de combustíveis",
                            explanation = "O ciclo #${cycle.cycleNumber} (${Formatters.formatNumber(cycle.distanceKm, 0)} km) combinou combustíveis distintos e é excluído automaticamente das médias puras por combustível.",
                            guidance = "Nenhuma correção obrigatória; evite misturar combustíveis dentro do mesmo ciclo quando quiser medir a média isolada.",
                            relatedRecordLabel = "Ciclo #${cycle.cycleNumber}",
                            relatedRecordId = cycle.endEntry.id,
                            relatedTimestampMs = cycle.endEntry.timestamp,
                            relatedOdometerKm = cycle.endEntry.odometer,
                            relatedAmount = cycle.totalCost,
                            recordSnapshotLines = listOf(
                                "Início: ${Formatters.formatDate(cycle.startEntry.timestamp)} (${Formatters.formatNumber(cycle.startEntry.odometer, 0)} km)",
                                "Fim: ${Formatters.formatDate(cycle.endEntry.timestamp)} (${Formatters.formatNumber(cycle.endEntry.odometer, 0)} km)",
                                "Total: ${Formatters.formatLiters(cycle.totalLiters)} • ${Formatters.formatNumber(cycle.kmPerLiter, 2)} km/L"
                            ),
                            targetModule = IntegrityTargetModule.FUEL
                        )
                    )
                }
                extremeKmL -> {
                    findings.add(
                        IntegrityFinding(
                            id = "cycle_extreme_kml_${cycle.cycleNumber}",
                            category = IntegrityCategory.CYCLES,
                            status = IntegrityStatus.NEEDS_REVIEW,
                            title = "Consumo atípico no ciclo #${cycle.cycleNumber} (${Formatters.formatNumber(cycle.kmPerLiter, 2)} km/L)",
                            explanation = "O ciclo #${cycle.cycleNumber} (${attr.fuelName}) apurou ${Formatters.formatNumber(cycle.kmPerLiter, 2)} km/L, fora da faixa usual (${MIN_PLAUSIBLE_KML} a ${MAX_PLAUSIBLE_KML} km/L). Pode indicar parcial não lançado ou tanque não completado.",
                            guidance = "Revise os abastecimentos de abertura e fechamento do ciclo #${cycle.cycleNumber} no Histórico de Combustível.",
                            relatedRecordLabel = "Ciclo #${cycle.cycleNumber} (${attr.fuelName})",
                            relatedRecordId = cycle.endEntry.id,
                            relatedTimestampMs = cycle.endEntry.timestamp,
                            relatedOdometerKm = cycle.endEntry.odometer,
                            relatedAmount = cycle.totalCost,
                            recordSnapshotLines = listOf(
                                "Distância: ${Formatters.formatNumber(cycle.distanceKm, 0)} km",
                                "Litros totais: ${Formatters.formatLiters(cycle.totalLiters)}",
                                "Média apurada: ${Formatters.formatNumber(cycle.kmPerLiter, 2)} km/L"
                            ),
                            targetModule = IntegrityTargetModule.FUEL
                        )
                    )
                }
                else -> cleanCycles++
            }
        }

        // Suficiência por combustível
        val pureCountsByFuel = analysis.completedCycles
            .map { ChartsAdvancedAnalytics.attributeCycle(it) }
            .filter { !it.isMixedFuel }
            .groupingBy { it.fuelName }
            .eachCount()

        checks++
        if (analysis.completedCycles.isEmpty()) {
            findings.add(
                IntegrityFinding(
                    id = "cycle_insufficient_none",
                    category = IntegrityCategory.CYCLES,
                    status = IntegrityStatus.INSUFFICIENT_DATA,
                    title = "Nenhum ciclo completo fechado",
                    explanation = "Ainda não há ciclos completos (Tanque Cheio → Tanque Cheio) para calcular médias históricas reais.",
                    guidance = "Registre ao menos dois abastecimentos marcados como Tanque Cheio com avanço de odômetro.",
                    targetModule = IntegrityTargetModule.FUEL
                )
            )
        } else {
            pureCountsByFuel.forEach { (fuelName, count) ->
                if (count < AutovexIntelligenceEngine.MIN_CYCLES_FOR_DIAGNOSTIC) {
                    findings.add(
                        IntegrityFinding(
                            id = "cycle_insufficient_${ChartsUiSectionTagHelper.slug(fuelName)}",
                            category = IntegrityCategory.CYCLES,
                            status = IntegrityStatus.INSUFFICIENT_DATA,
                            title = "Amostra reduzida para $fuelName ($count/${AutovexIntelligenceEngine.MIN_CYCLES_FOR_DIAGNOSTIC} ciclos)",
                            explanation = "$fuelName possui $count ciclo(s) completo(s) exclusivo(s). Diagnósticos e avaliações avançadas exigem ao menos ${AutovexIntelligenceEngine.MIN_CYCLES_FOR_DIAGNOSTIC} ciclos puros.",
                            guidance = "Continue registrando ciclos completos com $fuelName para atingir base estatística confiável.",
                            targetModule = IntegrityTargetModule.FUEL
                        )
                    )
                }
            }
        }

        val catFindings = findings.filter { it.category == IntegrityCategory.CYCLES }
        val needsReview = catFindings.count { it.status == IntegrityStatus.NEEDS_REVIEW }
        val attention = catFindings.count { it.status == IntegrityStatus.ATTENTION }
        val insufficient = catFindings.count { it.status == IntegrityStatus.INSUFFICIENT_DATA }
        val status = when {
            needsReview > 0 -> IntegrityStatus.NEEDS_REVIEW
            attention > 0 -> IntegrityStatus.ATTENTION
            insufficient > 0 && cleanCycles == 0 -> IntegrityStatus.INSUFFICIENT_DATA
            else -> IntegrityStatus.ALL_GOOD
        }

        return IntegrityCategorySummary(
            category = IntegrityCategory.CYCLES,
            status = status,
            checksPerformed = checks,
            cleanCount = cleanCycles,
            attentionCount = attention,
            needsReviewCount = needsReview,
            insufficientCount = insufficient,
            summaryMessage = "${analysis.completedCycles.size} ciclo(s) completo(s) auditado(s)" +
                if (analysis.activeCycle != null) " • 1 ciclo ativo em medição." else "."
        )
    }

    private fun auditOdometer(
        vehicle: Vehicle?,
        fuelEntries: List<FuelEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity>,
        measurements: List<MeasurementEntity>,
        findings: MutableList<IntegrityFinding>
    ): IntegrityCategorySummary {
        var checks = 0
        var cleanPoints = 0

        if (vehicle == null) {
            findings.add(
                IntegrityFinding(
                    id = "odo_no_vehicle",
                    category = IntegrityCategory.ODOMETER,
                    status = IntegrityStatus.INSUFFICIENT_DATA,
                    title = "Veículo principal não encontrado",
                    explanation = "Não foi possível ler o odômetro configurado do veículo.",
                    guidance = "Acesse a aba Veículo e salve os dados principais do automóvel.",
                    targetModule = IntegrityTargetModule.VEHICLE
                )
            )
            return IntegrityCategorySummary(
                category = IntegrityCategory.ODOMETER,
                status = IntegrityStatus.INSUFFICIENT_DATA,
                checksPerformed = 1,
                cleanCount = 0,
                attentionCount = 0,
                needsReviewCount = 0,
                insufficientCount = 1,
                summaryMessage = "Veículo não configurado."
            )
        }

        checks++
        if (!vehicle.currentOdometer.isFinite() || vehicle.currentOdometer < 0.0 ||
            !vehicle.initialOdometer.isFinite() || vehicle.initialOdometer < 0.0 ||
            vehicle.currentOdometer < vehicle.initialOdometer
        ) {
            findings.add(
                IntegrityFinding(
                    id = "odo_vehicle_initial_mismatch",
                    category = IntegrityCategory.ODOMETER,
                    status = IntegrityStatus.NEEDS_REVIEW,
                    title = "Odômetro atual menor que o odômetro inicial do veículo",
                    explanation = "O odômetro atual (${Formatters.formatNumber(vehicle.currentOdometer, 0)} km) está abaixo do inicial (${Formatters.formatNumber(vehicle.initialOdometer, 0)} km), afetando distância percorrida e custo por km.",
                    guidance = "Verifique ambos os campos na aba Veículo.",
                    relatedRecordLabel = vehicle.displayName,
                    relatedOdometerKm = vehicle.currentOdometer,
                    targetModule = IntegrityTargetModule.VEHICLE
                )
            )
        } else {
            cleanPoints++
        }

        data class OdoEvent(
            val id: Long,
            val source: String,
            val timestamp: Long,
            val odometer: Double,
            val module: IntegrityTargetModule
        )

        val events = buildList {
            fuelEntries.forEach {
                add(OdoEvent(it.id, "Abastecimento #${it.id}", it.timestamp, it.odometer, IntegrityTargetModule.FUEL))
            }
            maintenanceEntries.forEach {
                add(OdoEvent(it.id, "Manutenção: ${it.title}", it.timestamp, it.odometer, IntegrityTargetModule.MAINTENANCE))
            }
            measurements.forEach {
                add(OdoEvent(it.id, "Medição (${it.measurementType})", it.timestamp, it.odometer, IntegrityTargetModule.VEHICLE))
            }
        }.filter { it.timestamp > 0L && it.odometer.isFinite() && it.odometer > 0.0 }
            .sortedWith(compareBy<OdoEvent>({ it.timestamp }, { it.odometer }, { it.id }))

        val maxEventKm = events.maxOfOrNull { it.odometer }
        checks++
        if (maxEventKm != null && vehicle.currentOdometer + 0.01 < maxEventKm) {
            findings.add(
                IntegrityFinding(
                    id = "odo_vehicle_below_history",
                    category = IntegrityCategory.ODOMETER,
                    status = IntegrityStatus.ATTENTION,
                    title = "Odômetro atual inferior ao maior registro histórico",
                    explanation = "O odômetro atual do veículo (${Formatters.formatNumber(vehicle.currentOdometer, 0)} km) é menor que o maior histórico gravado (${Formatters.formatNumber(maxEventKm, 0)} km), sugerindo alteração manual ou correção pendente.",
                    guidance = "Se não foi uma correção intencional, ajuste o odômetro atual no Cockpit ou na aba Veículo.",
                    relatedRecordLabel = "Odômetro do veículo",
                    relatedOdometerKm = vehicle.currentOdometer,
                    targetModule = IntegrityTargetModule.VEHICLE
                )
            )
        } else if (maxEventKm != null) {
            cleanPoints++
        }

        events.forEachIndexed { idx, event ->
            checks++
            if (idx > 0) {
                val prev = events[idx - 1]
                if (event.odometer < prev.odometer) {
                    findings.add(
                        IntegrityFinding(
                            id = "odo_cross_inversion_${event.source}_${event.id}_${prev.id}",
                            category = IntegrityCategory.ODOMETER,
                            status = IntegrityStatus.NEEDS_REVIEW,
                            title = "Divergência cronológica de odômetro (${event.source})",
                            explanation = "${event.source} (${Formatters.formatNumber(event.odometer, 0)} km em ${Formatters.formatDate(event.timestamp)}) é inferior a ${prev.source} (${Formatters.formatNumber(prev.odometer, 0)} km em ${Formatters.formatDate(prev.timestamp)}).",
                            guidance = "Verifique se a data ou a quilometragem de um dos dois eventos precisa de revisão manual.",
                            relatedRecordLabel = event.source,
                            relatedRecordId = event.id,
                            relatedTimestampMs = event.timestamp,
                            relatedOdometerKm = event.odometer,
                            targetModule = event.module
                        )
                    )
                } else {
                    cleanPoints++
                }
            } else {
                cleanPoints++
            }
        }

        val catFindings = findings.filter { it.category == IntegrityCategory.ODOMETER }
        val needsReview = catFindings.count { it.status == IntegrityStatus.NEEDS_REVIEW }
        val attention = catFindings.count { it.status == IntegrityStatus.ATTENTION }
        val status = when {
            needsReview > 0 -> IntegrityStatus.NEEDS_REVIEW
            attention > 0 -> IntegrityStatus.ATTENTION
            events.isEmpty() -> IntegrityStatus.ALL_GOOD
            else -> IntegrityStatus.ALL_GOOD
        }

        return IntegrityCategorySummary(
            category = IntegrityCategory.ODOMETER,
            status = status,
            checksPerformed = checks,
            cleanCount = cleanPoints,
            attentionCount = attention,
            needsReviewCount = needsReview,
            insufficientCount = 0,
            summaryMessage = "${events.size} leitura(s) cronológica(s) e perfil do veículo verificado(s)."
        )
    }

    private fun auditFinancial(
        maintenanceEntries: List<MaintenanceEntryEntity>,
        financialEntries: List<FinancialEntryEntity>,
        tollBatches: List<TollImportBatchEntity>,
        tollEntries: List<TollEntryEntity>,
        findings: MutableList<IntegrityFinding>
    ): IntegrityCategorySummary {
        var checks = 0
        var cleanCount = 0

        if (financialEntries.isEmpty() && maintenanceEntries.isEmpty() && tollEntries.isEmpty()) {
            findings.add(
                IntegrityFinding(
                    id = "fin_insufficient_empty",
                    category = IntegrityCategory.FINANCIAL,
                    status = IntegrityStatus.INSUFFICIENT_DATA,
                    title = "Sem lançamentos financeiros ou pedágios para auditar",
                    explanation = "Nenhum lançamento financeiro, manutenção paga ou pedágio importado encontrado até o momento.",
                    guidance = "Registre despesas no módulo Financeiro ou importe extratos em Gestão de Pedágios.",
                    targetModule = IntegrityTargetModule.FINANCIAL
                )
            )
            return IntegrityCategorySummary(
                category = IntegrityCategory.FINANCIAL,
                status = IntegrityStatus.INSUFFICIENT_DATA,
                checksPerformed = 1,
                cleanCount = 0,
                attentionCount = 0,
                needsReviewCount = 0,
                insufficientCount = 1,
                summaryMessage = "Sem lançamentos financeiros cadastrados."
            )
        }

        val maintenanceById = maintenanceEntries.associateBy { it.id }

        // 1. Verificar integridade de lançamentos financeiros e espelhos de manutenção
        val manualExpenses = mutableListOf<FinancialEntryEntity>()
        financialEntries.forEach { entry ->
            checks++
            var hasIssue = false
            val snapshot = listOf(
                "Categoria: ${FinancialExpenseCategory.fromId(entry.category).label}",
                "Descrição: ${entry.description}",
                "Valor: ${Formatters.formatCurrency(entry.amount)}",
                "Data: ${Formatters.formatDate(entry.timestamp)}",
                "Status: ${if (entry.isPaid) "Pago" else "Pendente"}"
            )

            if (!entry.amount.isFinite() || entry.amount <= 0.0 || entry.description.isBlank()) {
                hasIssue = true
                findings.add(
                    IntegrityFinding(
                        id = "fin_invalid_${entry.id}",
                        category = IntegrityCategory.FINANCIAL,
                        status = IntegrityStatus.NEEDS_REVIEW,
                        title = "Lançamento financeiro com valor ou descrição inválida",
                        explanation = "A despesa #${entry.id} possui valor inválido (${entry.amount}) ou descrição em branco.",
                        guidance = "Edite ou remova manualmente o lançamento #${entry.id} no módulo Financeiro.",
                        relatedRecordLabel = "Despesa #${entry.id}",
                        relatedRecordId = entry.id,
                        relatedTimestampMs = entry.timestamp,
                        relatedAmount = entry.amount,
                        recordSnapshotLines = snapshot,
                        targetModule = IntegrityTargetModule.FINANCIAL
                    )
                )
            }

            if (entry.linkedMaintenanceId != null) {
                val linked = maintenanceById[entry.linkedMaintenanceId]
                if (linked == null) {
                    hasIssue = true
                    findings.add(
                        IntegrityFinding(
                            id = "fin_orphan_mirror_${entry.id}",
                            category = IntegrityCategory.FINANCIAL,
                            status = IntegrityStatus.NEEDS_REVIEW,
                            title = "Espelho financeiro de manutenção sem serviço vinculado",
                            explanation = "A despesa #${entry.id} referencia a manutenção #${entry.linkedMaintenanceId}, que não existe mais no histórico de manutenção.",
                            guidance = "Verifique a manutenção correspondente ou revise os lançamentos para evitar divergência financeira.",
                            relatedRecordLabel = "Espelho #${entry.id} → Manut. #${entry.linkedMaintenanceId}",
                            relatedRecordId = entry.id,
                            relatedTimestampMs = entry.timestamp,
                            relatedAmount = entry.amount,
                            recordSnapshotLines = snapshot,
                            targetModule = IntegrityTargetModule.MAINTENANCE
                        )
                    )
                } else if (abs(linked.cost - entry.amount) > 0.05) {
                    hasIssue = true
                    findings.add(
                        IntegrityFinding(
                            id = "fin_mirror_amount_mismatch_${entry.id}",
                            category = IntegrityCategory.FINANCIAL,
                            status = IntegrityStatus.ATTENTION,
                            title = "Diferença entre manutenção e lançamento espelho",
                            explanation = "A manutenção \"${linked.title}\" registra ${Formatters.formatCurrency(linked.cost)}, enquanto o espelho financeiro #${entry.id} registra ${Formatters.formatCurrency(entry.amount)}.",
                            guidance = "Edite a manutenção no módulo Manutenção para manter ambos os registros sincronizados.",
                            relatedRecordLabel = linked.title,
                            relatedRecordId = linked.id,
                            relatedTimestampMs = linked.timestamp,
                            relatedAmount = linked.cost,
                            recordSnapshotLines = snapshot,
                            targetModule = IntegrityTargetModule.MAINTENANCE
                        )
                    )
                }
            } else {
                manualExpenses.add(entry)
                val catUpper = entry.category.trim().uppercase(localeBr)
                if ((catUpper == "TOLL" || catUpper == "PEDAGIO") && tollEntries.isNotEmpty()) {
                    hasIssue = true
                    findings.add(
                        IntegrityFinding(
                            id = "fin_legacy_toll_entry_${entry.id}",
                            category = IntegrityCategory.FINANCIAL,
                            status = IntegrityStatus.ATTENTION,
                            title = "Lançamento manual legado de pedágio em Financeiro",
                            explanation = "A despesa #${entry.id} (${entry.description}) usa categoria legada de pedágio. O AUTOVEX já a exclui do Custo Real/km para não duplicar com a Gestão de Pedágios.",
                            guidance = "Confira se o registro já está representado nos lotes importados em Gestão de Pedágios.",
                            relatedRecordLabel = entry.description,
                            relatedRecordId = entry.id,
                            relatedTimestampMs = entry.timestamp,
                            relatedAmount = entry.amount,
                            recordSnapshotLines = snapshot,
                            targetModule = IntegrityTargetModule.TOLLS
                        )
                    )
                }
            }

            if (!hasIssue) cleanCount++
        }

        // 2. Verificar possíveis despesas manuais duplicadas no mesmo dia
        val groupedManual = manualExpenses.groupBy {
            listOf(
                it.category.trim().uppercase(localeBr),
                it.description.trim().lowercase(localeBr),
                Formatters.formatShortDate(it.timestamp),
                Formatters.formatNumber(it.amount, 2)
            ).joinToString("|")
        }
        groupedManual.values.filter { it.size > 1 }.forEach { dupGroup ->
            checks++
            val first = dupGroup.first()
            findings.add(
                IntegrityFinding(
                    id = "fin_dup_${first.id}",
                    category = IntegrityCategory.FINANCIAL,
                    status = IntegrityStatus.ATTENTION,
                    title = "Possível despesa manual duplicada (${dupGroup.size}x)",
                    explanation = "\"${first.description}\" (${Formatters.formatCurrency(first.amount)}) aparece ${dupGroup.size} vezes na mesma data (${Formatters.formatShortDate(first.timestamp)}).",
                    guidance = "Confira no módulo Financeiro se houve dois lançamentos reais ou repetição acidental.",
                    relatedRecordLabel = "${first.description} (${dupGroup.size} registros)",
                    relatedRecordId = first.id,
                    relatedTimestampMs = first.timestamp,
                    relatedAmount = first.amount,
                    targetModule = IntegrityTargetModule.FINANCIAL
                )
            )
        }

        // 3. Verificar lotes de pedágios vs passagens e garantia de exclusão dos reembolsáveis
        val entriesByBatch = tollEntries.groupBy { it.batchId }
        tollBatches.forEach { batch ->
            checks++
            val batchEntries = entriesByBatch[batch.id].orEmpty()
            val expectedTotal = batch.reportedTotalAmount
            if (batchEntries.isEmpty()) {
                findings.add(
                    IntegrityFinding(
                        id = "toll_empty_batch_${batch.id}",
                        category = IntegrityCategory.FINANCIAL,
                        status = IntegrityStatus.ATTENTION,
                        title = "Lote de pedágio sem passagens vinculadas (${batch.batchCode})",
                        explanation = "O lote ${batch.batchCode} (${batch.sourceFileName}) não possui passagens gravadas.",
                        guidance = "Verifique o histórico de importações em Gestão de Pedágios.",
                        relatedRecordLabel = batch.batchCode,
                        relatedRecordId = batch.id,
                        relatedTimestampMs = batch.importedAt,
                        targetModule = IntegrityTargetModule.TOLLS
                    )
                )
            } else if (expectedTotal != null && expectedTotal.isFinite() && expectedTotal > 0.0) {
                val sumEntries = batchEntries.sumOf { it.amount }
                if (abs(sumEntries - expectedTotal) > 0.10) {
                    findings.add(
                        IntegrityFinding(
                            id = "toll_batch_diff_${batch.id}",
                            category = IntegrityCategory.FINANCIAL,
                            status = IntegrityStatus.ATTENTION,
                            title = "Divergência entre total do PDF e passagens salvas (${batch.batchCode})",
                            explanation = "O extrato ${batch.sourceFileName} reportou ${Formatters.formatCurrency(expectedTotal)}, mas as ${batchEntries.size} passagens salvas somam ${Formatters.formatCurrency(sumEntries)}.",
                            guidance = "Confira as passagens ou linhas pendentes desse lote em Gestão de Pedágios.",
                            relatedRecordLabel = "${batch.batchCode} (${batch.sourceFileName})",
                            relatedRecordId = batch.id,
                            relatedTimestampMs = batch.importedAt,
                            relatedAmount = sumEntries,
                            targetModule = IntegrityTargetModule.TOLLS
                        )
                    )
                } else {
                    cleanCount++
                }
            } else {
                cleanCount++
            }
        }

        val catFindings = findings.filter { it.category == IntegrityCategory.FINANCIAL }
        val needsReview = catFindings.count { it.status == IntegrityStatus.NEEDS_REVIEW }
        val attention = catFindings.count { it.status == IntegrityStatus.ATTENTION }
        val status = when {
            needsReview > 0 -> IntegrityStatus.NEEDS_REVIEW
            attention > 0 -> IntegrityStatus.ATTENTION
            else -> IntegrityStatus.ALL_GOOD
        }

        val reimbursableCount = tollEntries.count { it.isReimbursable }
        return IntegrityCategorySummary(
            category = IntegrityCategory.FINANCIAL,
            status = status,
            checksPerformed = checks,
            cleanCount = cleanCount,
            attentionCount = attention,
            needsReviewCount = needsReview,
            insufficientCount = 0,
            summaryMessage = "${financialEntries.size} lançamento(s) financeiro(s), ${maintenanceEntries.size} manutenção(ões) e ${tollEntries.size} pedágio(s) ($reimbursableCount reembolsável(is) isolado(s) do Custo Real/km)."
        )
    }

    private fun buildFuelSnapshot(entry: FuelEntryEntity): List<String> = listOf(
        "Combustível: ${entry.fuelType.ifBlank { "Não informado" }}",
        "Data/Hora: ${Formatters.formatDate(entry.timestamp)}",
        "Odômetro: ${Formatters.formatNumber(entry.odometer, 0)} km",
        "Volume: ${Formatters.formatLiters(entry.liters)} (${if (entry.isFullTank) "Tanque Cheio" else "Parcial"})",
        "Preço/L: ${Formatters.formatCurrency(entry.pricePerLiter)} • Total: ${Formatters.formatCurrency(entry.totalPrice)}"
    )

    private fun statusRank(status: IntegrityStatus): Int = when (status) {
        IntegrityStatus.NEEDS_REVIEW -> 0
        IntegrityStatus.ATTENTION -> 1
        IntegrityStatus.INSUFFICIENT_DATA -> 2
        IntegrityStatus.ALL_GOOD -> 3
    }
}
