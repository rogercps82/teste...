package com.example.domain.model

import com.example.core.datastore.ManualOdometerChangeRecord
import com.example.core.util.Formatters
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.database.entity.TollReimbursementHistoryEntity
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

enum class SmartTimelineSortOrder(val label: String) {
    NEWEST_FIRST("Mais recentes primeiro"),
    OLDEST_FIRST("Mais antigos primeiro")
}

enum class SmartTimelineFilterType(val label: String) {
    FUEL("Abastecimentos"),
    CYCLES("Ciclos"),
    MAINTENANCE("Manutenções"),
    ODOMETER("Odômetro"),
    FINANCIAL("Financeiro"),
    TOLLS("Pedágios"),
    REIMBURSEMENTS("Reembolsos")
}

enum class SmartTimelineSentiment {
    POSITIVE,
    ATTENTION,
    WARNING,
    NEUTRAL
}

data class SmartTimelineDetailRow(
    val label: String,
    val value: String
)

data class SmartTimelineEvent(
    val id: String,
    val timestamp: Long,
    val isDateUnknown: Boolean = false,
    val displayDateText: String,
    val filterType: SmartTimelineFilterType,
    val badgeText: String,
    val title: String,
    val subtitle: String,
    val metricValue: String,
    val secondaryMetric: String? = null,
    val odometerKm: Double? = null,
    val sentiment: SmartTimelineSentiment = SmartTimelineSentiment.NEUTRAL,
    val fuelKey: String? = null,
    val financialCategoryId: String? = null,
    val originRoute: String,
    val originButtonLabel: String,
    val detailRows: List<SmartTimelineDetailRow> = emptyList(),
    val searchableNormalized: String
)

data class SmartTimelineQuery(
    val sortOrder: SmartTimelineSortOrder = SmartTimelineSortOrder.NEWEST_FIRST,
    val selectedTypes: Set<SmartTimelineFilterType> = emptySet(),
    val periodFilter: RealCostPeriodFilter = RealCostPeriodFilter.ALL,
    val customStartMs: Long? = null,
    val customEndMs: Long? = null,
    val fuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val financialCategoryFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val searchQuery: String = ""
)

data class SmartTimelineReport(
    val totalRawEventsCount: Int = 0,
    val filteredEvents: List<SmartTimelineEvent> = emptyList(),
    val countsByType: Map<SmartTimelineFilterType, Int> = emptyMap(),
    val availableFuels: List<String> = emptyList(),
    val availableFinancialCategories: List<FinancialExpenseCategory> = emptyList(),
    val unknownReimbursementDatesCount: Int = 0,
    val hasManualOdometerHistory: Boolean = false,
    val periodLabel: String = RealCostPeriodFilter.ALL.label
)

/**
 * Motor determinístico da Linha do Tempo Inteligente (Módulo 1).
 *
 * Regras estruturais:
 * - Consolida eventos reais em ordem cronológica sem duplicar espelhos financeiros de manutenção
 *   (`linkedMaintenanceId != null`) nem categorias legadas de pedágio (`TOLL`/`PEDAGIO`).
 * - Pedágios utilizam estritamente `passageTimestamp` (jamais data de importação do PDF).
 * - Reembolsos respeitam auditoria (`changedAt`) e `reimbursedAt`; registros antigos sem data exibem
 *   `"Data não registrada"` sem fabricação de datas.
 * - Funciona 100% offline com busca normalizada local e filtros combináveis.
 */
object SmartTimelineEngine {

    private val localeBr = Locale.forLanguageTag("pt-BR")

    fun build(
        fuelEntries: List<FuelEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity>,
        financialEntries: List<FinancialEntryEntity>,
        tollEntries: List<TollEntryEntity>,
        tollBatches: List<TollImportBatchEntity>,
        tollReimbursementHistory: List<TollReimbursementHistoryEntity>,
        manualOdometerHistory: List<ManualOdometerChangeRecord>,
        query: SmartTimelineQuery = SmartTimelineQuery(),
        nowMs: Long = System.currentTimeMillis()
    ): SmartTimelineReport {
        val allEvents = mutableListOf<SmartTimelineEvent>()
        val batchesById = tollBatches.associateBy { it.id }

        // 1. Abastecimentos individuais
        fuelEntries.forEach { entry ->
            val normFuel = ChartsAdvancedAnalytics.normalizeFuelName(entry.fuelType)
            val fuelKey = ChartsAdvancedAnalytics.fuelKey(normFuel)
            val stationLabel = entry.gasStation.trim().ifBlank { "Posto não informado" }
            val tankLabel = if (entry.isFullTank) "Tanque cheio" else "Parcial"
            val dateText = Formatters.formatDate(entry.timestamp)

            val detailRows = buildList {
                add(SmartTimelineDetailRow("Data e hora", dateText))
                add(SmartTimelineDetailRow("Combustível", normFuel))
                add(SmartTimelineDetailRow("Posto", stationLabel))
                add(SmartTimelineDetailRow("Odômetro", Formatters.formatKm(entry.odometer)))
                add(SmartTimelineDetailRow("Volume", Formatters.formatLiters(entry.liters)))
                add(SmartTimelineDetailRow("Preço por litro", "R$ ${Formatters.formatNumber(entry.pricePerLiter, 2)}/L"))
                add(SmartTimelineDetailRow("Valor total", Formatters.formatCurrency(entry.totalPrice)))
                add(SmartTimelineDetailRow("Tipo de enchimento", tankLabel))
                if (entry.notes.isNotBlank()) {
                    add(SmartTimelineDetailRow("Observações", entry.notes.trim()))
                }
            }

            val rawSearch = listOf(
                "abastecimento",
                normFuel,
                stationLabel,
                tankLabel,
                entry.notes,
                dateText
            ).joinToString(" ")

            allEvents.add(
                SmartTimelineEvent(
                    id = "st_fuel_${entry.id}",
                    timestamp = entry.timestamp,
                    displayDateText = dateText,
                    filterType = SmartTimelineFilterType.FUEL,
                    badgeText = if (entry.isFullTank) "TANQUE CHEIO" else "PARCIAL",
                    title = "Abastecimento • $normFuel",
                    subtitle = "$stationLabel • ${Formatters.formatLiters(entry.liters)}",
                    metricValue = Formatters.formatCurrency(entry.totalPrice),
                    secondaryMetric = "${Formatters.formatNumber(entry.odometer, 0)} km",
                    odometerKm = entry.odometer.takeIf { it.isFinite() && it >= 0.0 },
                    sentiment = SmartTimelineSentiment.NEUTRAL,
                    fuelKey = fuelKey,
                    originRoute = "abastecer",
                    originButtonLabel = "Abrir em Abastecimento",
                    detailRows = detailRows,
                    searchableNormalized = normalizeSearch(rawSearch)
                )
            )
        }

        // 2. Ciclos concluídos de consumo
        val cycleAnalysis = FuelCalculationUtils.analyzeConsumptionCycles(fuelEntries)
        cycleAnalysis.completedCycles.forEach { cycle ->
            val attr = ChartsAdvancedAnalytics.attributeCycle(cycle)
            val dateText = Formatters.formatDate(cycle.endEntry.timestamp)
            val purityBadge = if (attr.isMixedFuel) "CICLO MISTO" else "CICLO PURO"
            val stationInfo = if (attr.isMixedStations) {
                "Postos variados"
            } else {
                attr.stationName
            }

            val detailRows = buildList {
                add(SmartTimelineDetailRow("Ciclo", "#${cycle.cycleNumber}"))
                add(SmartTimelineDetailRow("Combustível", attr.fuelDisplayLabel))
                add(SmartTimelineDetailRow("Classificação", if (attr.isMixedFuel) "Misto (excluído das médias puras)" else "Homogêneo"))
                add(SmartTimelineDetailRow("Período do ciclo", "${Formatters.formatShortDate(cycle.startEntry.timestamp)} a ${Formatters.formatShortDate(cycle.endEntry.timestamp)}"))
                add(SmartTimelineDetailRow("Odômetro", "${Formatters.formatNumber(cycle.startEntry.odometer, 0)} → ${Formatters.formatNumber(cycle.endEntry.odometer, 0)} km"))
                add(SmartTimelineDetailRow("Distância percorrida", "${Formatters.formatNumber(cycle.distanceKm, 1)} km"))
                add(SmartTimelineDetailRow("Litros consumidos", Formatters.formatLiters(cycle.totalLiters)))
                add(SmartTimelineDetailRow("Consumo médio", "${Formatters.formatNumber(cycle.kmPerLiter, 2)} km/L"))
                add(SmartTimelineDetailRow("Custo combustível/km", "R$ ${Formatters.formatNumber(cycle.costPerKm, 2)}/km"))
                add(SmartTimelineDetailRow("Valor total do ciclo", Formatters.formatCurrency(cycle.totalCost)))
                add(SmartTimelineDetailRow("Posto", stationInfo))
            }

            val rawSearch = listOf(
                "ciclo",
                "#${cycle.cycleNumber}",
                attr.fuelDisplayLabel,
                stationInfo,
                purityBadge,
                dateText
            ).joinToString(" ")

            allEvents.add(
                SmartTimelineEvent(
                    id = "st_cycle_${cycle.cycleNumber}_${cycle.endEntry.id}",
                    timestamp = cycle.endEntry.timestamp,
                    displayDateText = dateText,
                    filterType = SmartTimelineFilterType.CYCLES,
                    badgeText = purityBadge,
                    title = "Ciclo #${cycle.cycleNumber} concluído • ${attr.fuelDisplayLabel}",
                    subtitle = "${Formatters.formatNumber(cycle.distanceKm, 0)} km • ${Formatters.formatLiters(cycle.totalLiters)} • $stationInfo",
                    metricValue = "${Formatters.formatNumber(cycle.kmPerLiter, 2)} km/L",
                    secondaryMetric = "R$ ${Formatters.formatNumber(cycle.costPerKm, 2)}/km",
                    odometerKm = cycle.endEntry.odometer,
                    sentiment = if (attr.isMixedFuel) SmartTimelineSentiment.ATTENTION else SmartTimelineSentiment.POSITIVE,
                    fuelKey = if (attr.isMixedFuel) null else attr.fuelKey,
                    originRoute = "abastecer",
                    originButtonLabel = "Abrir Ciclos no Combustível",
                    detailRows = detailRows,
                    searchableNormalized = normalizeSearch(rawSearch)
                )
            )
        }

        // 3. Manutenções preventivas, corretivas e outros serviços
        maintenanceEntries.forEach { maint ->
            val dateText = Formatters.formatDate(maint.timestamp)
            val upperType = maint.serviceType.trim().uppercase(Locale.ROOT)
            val isCorr = maint.isCorrective || upperType == "CORRECTIVE"
            val typeLabel = when {
                isCorr -> "Manutenção Corretiva"
                upperType == "PREVENTIVE" -> "Manutenção Preventiva"
                upperType == "INSPECTION" -> "Inspeção"
                upperType == "UPGRADE" -> "Upgrade / Melhoria"
                else -> "Serviço de Manutenção"
            }
            val statusText = if (maint.isCompleted) "Concluída" else "Em aberto / Agendada"
            val workshopLabel = maint.workshop.trim().ifBlank { "Oficina não informada" }

            val detailRows = buildList {
                add(SmartTimelineDetailRow("Data", dateText))
                add(SmartTimelineDetailRow("Serviço", maint.title))
                add(SmartTimelineDetailRow("Categoria", typeLabel))
                add(SmartTimelineDetailRow("Situação", statusText))
                if (maint.odometer.isFinite() && maint.odometer > 0.0) {
                    add(SmartTimelineDetailRow("Odômetro", Formatters.formatKm(maint.odometer)))
                }
                add(SmartTimelineDetailRow("Oficina", workshopLabel))
                add(SmartTimelineDetailRow("Valor", Formatters.formatCurrency(maint.cost)))
                maint.nextDueKm?.let { add(SmartTimelineDetailRow("Próxima prevista (km)", Formatters.formatKm(it))) }
                maint.nextDueDate?.let { add(SmartTimelineDetailRow("Próxima prevista (data)", Formatters.formatShortDate(it))) }
                if (maint.notes.isNotBlank()) {
                    add(SmartTimelineDetailRow("Observações", maint.notes.trim()))
                }
            }

            val rawSearch = listOf(
                "manutencao",
                typeLabel,
                if (isCorr) "corretiva" else "",
                maint.title,
                workshopLabel,
                statusText,
                maint.notes,
                dateText
            ).joinToString(" ")

            allEvents.add(
                SmartTimelineEvent(
                    id = "st_maint_${maint.id}",
                    timestamp = maint.timestamp,
                    displayDateText = dateText,
                    filterType = SmartTimelineFilterType.MAINTENANCE,
                    badgeText = if (maint.isCompleted) {
                        when {
                            isCorr -> "CORRETIVA"
                            upperType == "PREVENTIVE" -> "PREVENTIVA"
                            else -> "SERVIÇO"
                        }
                    } else {
                        "PENDENTE"
                    },
                    title = "$typeLabel: ${maint.title}",
                    subtitle = "$statusText • $workshopLabel",
                    metricValue = Formatters.formatCurrency(maint.cost),
                    secondaryMetric = maint.odometer.takeIf { it.isFinite() && it > 0.0 }?.let { "${Formatters.formatNumber(it, 0)} km" },
                    odometerKm = maint.odometer.takeIf { it.isFinite() && it > 0.0 },
                    sentiment = when {
                        !maint.isCompleted -> SmartTimelineSentiment.ATTENTION
                        isCorr -> SmartTimelineSentiment.WARNING
                        else -> SmartTimelineSentiment.NEUTRAL
                    },
                    originRoute = "manutencao",
                    originButtonLabel = "Abrir em Manutenção",
                    detailRows = detailRows,
                    searchableNormalized = normalizeSearch(rawSearch)
                )
            )
        }

        // 4. Alterações manuais confirmadas de odômetro
        manualOdometerHistory.forEach { rec ->
            val dateText = Formatters.formatDate(rec.timestamp)
            val delta = rec.newKm - rec.previousKm
            val deltaText = "${if (delta >= 0.0) "+" else ""}${Formatters.formatNumber(delta, 0)} km"
            val sourceLabel = when (rec.source) {
                "COCKPIT" -> "Atualização rápida no Cockpit"
                "PERFIL_VEICULO_CONFIRMADA" -> "Correção confirmada no Perfil do Veículo"
                else -> "Perfil do Veículo"
            }

            val detailRows = listOf(
                SmartTimelineDetailRow("Data e hora", dateText),
                SmartTimelineDetailRow("Odômetro anterior", Formatters.formatKm(rec.previousKm)),
                SmartTimelineDetailRow("Novo odômetro", Formatters.formatKm(rec.newKm)),
                SmartTimelineDetailRow("Variação", deltaText),
                SmartTimelineDetailRow("Origem da alteração", sourceLabel)
            )

            val rawSearch = listOf(
                "odometro",
                "quilometragem",
                sourceLabel,
                Formatters.formatNumber(rec.previousKm, 0),
                Formatters.formatNumber(rec.newKm, 0),
                dateText
            ).joinToString(" ")

            allEvents.add(
                SmartTimelineEvent(
                    id = "st_${rec.id}",
                    timestamp = rec.timestamp,
                    displayDateText = dateText,
                    filterType = SmartTimelineFilterType.ODOMETER,
                    badgeText = "ODÔMETRO MANUAL",
                    title = "Odômetro alterado manualmente",
                    subtitle = "${Formatters.formatNumber(rec.previousKm, 0)} km → ${Formatters.formatNumber(rec.newKm, 0)} km ($sourceLabel)",
                    metricValue = "${Formatters.formatNumber(rec.newKm, 0)} km",
                    secondaryMetric = deltaText,
                    odometerKm = rec.newKm,
                    sentiment = if (delta < 0.0) SmartTimelineSentiment.ATTENTION else SmartTimelineSentiment.NEUTRAL,
                    originRoute = "vehicle_profile",
                    originButtonLabel = "Abrir Perfil do Veículo",
                    detailRows = detailRows,
                    searchableNormalized = normalizeSearch(rawSearch)
                )
            )
        }

        // 5. Despesas financeiras operacionais (exclui espelhos linkedMaintenanceId != null e pedágios legados)
        financialEntries
            .filter {
                it.linkedMaintenanceId == null &&
                    !it.category.equals("TOLL", ignoreCase = true) &&
                    !it.category.equals("PEDAGIO", ignoreCase = true)
            }
            .forEach { fin ->
                val cat = FinancialExpenseCategory.fromId(fin.category)
                val dateText = Formatters.formatDate(fin.timestamp)
                val paidLabel = if (fin.isPaid) "Pago" else "Pendente"

                val detailRows = buildList {
                    add(SmartTimelineDetailRow("Data do registro", dateText))
                    add(SmartTimelineDetailRow("Categoria", cat.label))
                    add(SmartTimelineDetailRow("Descrição", fin.description.ifBlank { cat.label }))
                    add(SmartTimelineDetailRow("Valor", Formatters.formatCurrency(fin.amount)))
                    add(SmartTimelineDetailRow("Status de pagamento", paidLabel))
                    fin.dueDate?.let { add(SmartTimelineDetailRow("Vencimento", Formatters.formatShortDate(it))) }
                    if (fin.notes.isNotBlank()) {
                        add(SmartTimelineDetailRow("Observações", fin.notes.trim()))
                    }
                }

                val rawSearch = listOf(
                    "despesa",
                    "financeiro",
                    cat.label,
                    fin.description,
                    paidLabel,
                    fin.notes,
                    dateText
                ).joinToString(" ")

                allEvents.add(
                    SmartTimelineEvent(
                        id = "st_fin_${fin.id}",
                        timestamp = fin.timestamp,
                        displayDateText = dateText,
                        filterType = SmartTimelineFilterType.FINANCIAL,
                        badgeText = if (fin.isPaid) cat.label.uppercase(localeBr) else "PENDENTE",
                        title = "${cat.label}: ${fin.description.ifBlank { "Despesa registrada" }}",
                        subtitle = "$paidLabel • ${cat.label}",
                        metricValue = Formatters.formatCurrency(fin.amount),
                        secondaryMetric = fin.dueDate?.takeIf { !fin.isPaid }?.let { "Venc. ${Formatters.formatShortDate(it)}" },
                        sentiment = if (fin.isPaid) SmartTimelineSentiment.NEUTRAL else SmartTimelineSentiment.ATTENTION,
                        financialCategoryId = cat.id,
                        originRoute = "financeiro",
                        originButtonLabel = "Abrir em Financeiro",
                        detailRows = detailRows,
                        searchableNormalized = normalizeSearch(rawSearch)
                    )
                )
            }

        // 6. Passagens individuais de pedágio (data cronológica = estritamente passageTimestamp)
        tollEntries.forEach { toll ->
            val batch = toll.batchId?.let { batchesById[it] }
            val isManual = toll.entryOrigin == "MANUAL"
            val dateText = if (toll.dateText.isNotBlank() && toll.timeText.isNotBlank()) {
                "${toll.dateText} ${toll.timeText}"
            } else {
                Formatters.formatDate(toll.passageTimestamp)
            }
            val reimbStatus = when {
                !toll.isReimbursable -> "Não reembolsável"
                toll.isReimbursed -> "Reembolsado"
                else -> "Aguardando reembolso"
            }

            val detailRows = buildList {
                add(SmartTimelineDetailRow("Data real da passagem", dateText))
                add(SmartTimelineDetailRow("Concessionária", toll.concessionaire))
                if (toll.highway.isNotBlank() && toll.highway != "Não informada") {
                    add(SmartTimelineDetailRow("Rodovia", toll.highway))
                }
                if (toll.plaza.isNotBlank()) {
                    add(SmartTimelineDetailRow("Praça de pedágio", toll.plaza))
                }
                if (toll.municipality.isNotBlank() && toll.municipality != "Não informado") {
                    add(SmartTimelineDetailRow("Município", toll.municipality))
                }
                if (isManual && toll.paymentMethod.isNotBlank()) {
                    add(SmartTimelineDetailRow("Forma de pagamento", toll.paymentMethod))
                }
                add(SmartTimelineDetailRow("Valor", Formatters.formatCurrency(toll.amount)))
                add(SmartTimelineDetailRow("Situação pagamento", if (toll.isPaid) "Pago" else "Em aberto"))
                add(SmartTimelineDetailRow("Reembolso", reimbStatus))
                toll.reimbursedAt?.let { add(SmartTimelineDetailRow("Data do reembolso", Formatters.formatDate(it))) }
                if (isManual) {
                    add(SmartTimelineDetailRow("Origem", "Lançamento manual"))
                    add(SmartTimelineDetailRow("Registrado em", Formatters.formatDate(toll.createdAt)))
                } else {
                    add(SmartTimelineDetailRow("Lote de origem", batch?.batchCode ?: toll.batchCode))
                    add(SmartTimelineDetailRow("PDF de origem", batch?.sourceFileName ?: toll.sourcePdfName))
                    batch?.let {
                        add(SmartTimelineDetailRow("Importado em", Formatters.formatDate(it.importedAt)))
                    }
                }
            }

            val rawSearch = listOf(
                "pedagio",
                "passagem",
                if (isManual) "manual" else "veloe",
                toll.concessionaire,
                toll.highway,
                toll.plaza,
                toll.paymentMethod,
                toll.municipality,
                toll.batchCode,
                toll.sourcePdfName,
                reimbStatus,
                dateText
            ).joinToString(" ")

            val subtitleText = listOfNotNull(
                toll.highway.takeIf { it.isNotBlank() && it != "Não informada" },
                toll.plaza.takeIf { it.isNotBlank() },
                toll.municipality.takeIf { it.isNotBlank() && it != "Não informado" },
                if (isManual) "Manual" else null
            ).joinToString(" • ").ifBlank { toll.concessionaire }

            allEvents.add(
                SmartTimelineEvent(
                    id = "st_toll_${toll.id}",
                    timestamp = toll.passageTimestamp,
                    displayDateText = dateText,
                    filterType = SmartTimelineFilterType.TOLLS,
                    badgeText = when {
                        !toll.isReimbursable -> "PEDÁGIO"
                        toll.isReimbursed -> "REEMBOLSADO"
                        else -> "REEMBOLSÁVEL"
                    },
                    title = "Pedágio • ${toll.concessionaire}",
                    subtitle = subtitleText,
                    metricValue = Formatters.formatCurrency(toll.amount),
                    secondaryMetric = reimbStatus,
                    sentiment = when {
                        toll.isReimbursable && !toll.isReimbursed -> SmartTimelineSentiment.ATTENTION
                        toll.isReimbursed -> SmartTimelineSentiment.POSITIVE
                        else -> SmartTimelineSentiment.NEUTRAL
                    },
                    originRoute = "gestao_pedagios",
                    originButtonLabel = "Abrir em Gestão de Pedágios",
                    detailRows = detailRows,
                    searchableNormalized = normalizeSearch(rawSearch)
                )
            )
        }

        // 7. Reembolsos individuais e em lote (usando auditoria real + reimbursedAt, sem inventar datas)
        val trackedEntryIds = mutableSetOf<Long>()
        val batchAuditGroups = mutableMapOf<Triple<Long?, Long, Boolean>, MutableList<TollReimbursementHistoryEntity>>()
        val individualAuditItems = mutableListOf<TollReimbursementHistoryEntity>()

        tollReimbursementHistory.forEach { hist ->
            trackedEntryIds.add(hist.tollEntryId)
            if (hist.operationType.equals("BATCH", ignoreCase = true)) {
                val key = Triple(hist.batchId, hist.changedAt, hist.newReimbursed)
                batchAuditGroups.getOrPut(key) { mutableListOf() }.add(hist)
            } else {
                individualAuditItems.add(hist)
            }
        }

        // 7a. Lotes de reembolso auditados
        batchAuditGroups.forEach { (key, group) ->
            val (batchId, changedAt, newReimbursed) = key
            val first = group.first()
            val batch = batchesById[batchId]
            val totalAmount = TollAnalyticsEngine.sumMoney(group.map { it.amount })
            val dateText = Formatters.formatDate(changedAt)
            val actionTitle = if (newReimbursed) {
                "Reembolso em lote • ${first.batchCode}"
            } else {
                "Reversão em lote • ${first.batchCode}"
            }

            val detailRows = buildList {
                add(SmartTimelineDetailRow("Data do reembolso", dateText))
                add(SmartTimelineDetailRow("Tipo de operação", "Lote (${group.size} passagem(ns))"))
                add(SmartTimelineDetailRow("Lote", batch?.batchCode ?: first.batchCode))
                add(SmartTimelineDetailRow("PDF de origem", batch?.sourceFileName ?: first.sourcePdfName))
                add(SmartTimelineDetailRow("Valor consolidado", Formatters.formatCurrency(totalAmount)))
                add(SmartTimelineDetailRow("Novo status", if (newReimbursed) "Reembolsado" else "Pendente de reembolso"))
            }

            val rawSearch = listOf(
                "reembolso",
                "lote",
                first.batchCode,
                first.sourcePdfName,
                group.joinToString(" ") { it.concessionaire },
                dateText
            ).joinToString(" ")

            allEvents.add(
                SmartTimelineEvent(
                    id = "st_reimb_batch_${batchId}_${changedAt}_$newReimbursed",
                    timestamp = changedAt,
                    displayDateText = dateText,
                    filterType = SmartTimelineFilterType.REIMBURSEMENTS,
                    badgeText = if (newReimbursed) "REEMBOLSO LOTE" else "REVERSÃO LOTE",
                    title = actionTitle,
                    subtitle = "${group.size} passagem(ns) • ${batch?.sourceFileName ?: first.sourcePdfName}",
                    metricValue = Formatters.formatCurrency(totalAmount),
                    secondaryMetric = batch?.weekLabel,
                    sentiment = if (newReimbursed) SmartTimelineSentiment.POSITIVE else SmartTimelineSentiment.ATTENTION,
                    originRoute = "gestao_pedagios",
                    originButtonLabel = "Abrir Lote em Pedágios",
                    detailRows = detailRows,
                    searchableNormalized = normalizeSearch(rawSearch)
                )
            )
        }

        // 7b. Reembolsos individuais auditados
        individualAuditItems.forEach { hist ->
            val dateText = Formatters.formatDate(hist.changedAt)
            val actionTitle = if (hist.newReimbursed) {
                "Reembolso individual • ${hist.concessionaire}"
            } else {
                "Reembolso revertido • ${hist.concessionaire}"
            }
            val detailRows = listOf(
                SmartTimelineDetailRow("Data da alteração", dateText),
                SmartTimelineDetailRow("Operação", "Individual"),
                SmartTimelineDetailRow("Concessionária", hist.concessionaire),
                SmartTimelineDetailRow("Passagem original", "${hist.passageDateText} ${hist.passageTimeText}"),
                SmartTimelineDetailRow("Valor", Formatters.formatCurrency(hist.amount)),
                SmartTimelineDetailRow("Status", if (hist.previousReimbursed) "Reembolsado → " else "Pendente → " + if (hist.newReimbursed) "Reembolsado" else "Pendente"),
                SmartTimelineDetailRow("Lote / PDF", "${hist.batchCode} • ${hist.sourcePdfName}")
            )
            val rawSearch = listOf(
                "reembolso",
                "individual",
                hist.concessionaire,
                hist.batchCode,
                hist.sourcePdfName,
                hist.passageDateText,
                dateText
            ).joinToString(" ")

            allEvents.add(
                SmartTimelineEvent(
                    id = "st_reimb_ind_${hist.id}",
                    timestamp = hist.changedAt,
                    displayDateText = dateText,
                    filterType = SmartTimelineFilterType.REIMBURSEMENTS,
                    badgeText = if (hist.newReimbursed) "REEMBOLSO IND." else "REVERTIDO",
                    title = actionTitle,
                    subtitle = "Passagem de ${hist.passageDateText} ${hist.passageTimeText} • Lote ${hist.batchCode}",
                    metricValue = Formatters.formatCurrency(hist.amount),
                    sentiment = if (hist.newReimbursed) SmartTimelineSentiment.POSITIVE else SmartTimelineSentiment.ATTENTION,
                    originRoute = "gestao_pedagios",
                    originButtonLabel = "Abrir em Gestão de Pedágios",
                    detailRows = detailRows,
                    searchableNormalized = normalizeSearch(rawSearch)
                )
            )
        }

        // 7c. Reembolsos pré-existentes sem registro na tabela de auditoria
        var unknownReimbursementDatesCount = 0
        tollEntries
            .filter { it.isReimbursable && it.isReimbursed && it.id !in trackedEntryIds }
            .forEach { toll ->
                val batch = batchesById[toll.batchId]
                val knownTs = toll.reimbursedAt?.takeIf { it > 0L }
                if (knownTs == null) {
                    unknownReimbursementDatesCount++
                }
                val dateText = knownTs?.let { Formatters.formatDate(it) } ?: "Data não registrada"
                val detailRows = listOf(
                    SmartTimelineDetailRow("Data do reembolso", dateText),
                    SmartTimelineDetailRow("Concessionária", toll.concessionaire),
                    SmartTimelineDetailRow("Rodovia / Município", "${toll.highway} • ${toll.municipality}"),
                    SmartTimelineDetailRow("Data da passagem", "${toll.dateText} ${toll.timeText}"),
                    SmartTimelineDetailRow("Valor", Formatters.formatCurrency(toll.amount)),
                    SmartTimelineDetailRow("Lote / PDF", "${batch?.batchCode ?: toll.batchCode} • ${batch?.sourceFileName ?: toll.sourcePdfName}")
                )
                val rawSearch = listOf(
                    "reembolso",
                    toll.concessionaire,
                    toll.highway,
                    toll.municipality,
                    toll.batchCode,
                    toll.sourcePdfName,
                    dateText
                ).joinToString(" ")

                allEvents.add(
                    SmartTimelineEvent(
                        id = "st_reimb_entry_${toll.id}",
                        timestamp = knownTs ?: 0L,
                        isDateUnknown = knownTs == null,
                        displayDateText = dateText,
                        filterType = SmartTimelineFilterType.REIMBURSEMENTS,
                        badgeText = if (knownTs != null) "REEMBOLSADO" else "DATA NÃO REGISTRADA",
                        title = "Reembolso registrado • ${toll.concessionaire}",
                        subtitle = "Passagem de ${toll.dateText} ${toll.timeText} • ${toll.highway}",
                        metricValue = Formatters.formatCurrency(toll.amount),
                        sentiment = if (knownTs != null) SmartTimelineSentiment.POSITIVE else SmartTimelineSentiment.NEUTRAL,
                        originRoute = "gestao_pedagios",
                        originButtonLabel = "Abrir em Gestão de Pedágios",
                        detailRows = detailRows,
                        searchableNormalized = normalizeSearch(rawSearch)
                    )
                )
            }

        // Opções dinâmicas de filtro
        val availableFuels = ChartsAdvancedAnalytics.extractFilterOptions(fuelEntries).fuelsWithData
        val availableFinCategories = financialEntries
            .filter {
                it.linkedMaintenanceId == null &&
                    !it.category.equals("TOLL", ignoreCase = true) &&
                    !it.category.equals("PEDAGIO", ignoreCase = true)
            }
            .map { FinancialExpenseCategory.fromId(it.category) }
            .distinct()
            .sortedBy { it.label }

        // Aplicação dos filtros combináveis
        val resolvedRange = RealVehicleCostEngine.resolveRange(
            filter = query.periodFilter,
            customStartMs = query.customStartMs,
            customEndMs = query.customEndMs,
            nowMs = nowMs
        )
        val periodLabel = if (resolvedRange != null) {
            "${query.periodFilter.label} (${Formatters.formatShortDate(resolvedRange.startMs)} a ${Formatters.formatShortDate(resolvedRange.endMs)})"
        } else {
            query.periodFilter.label
        }

        val isAllFuel = ChartsAdvancedAnalytics.isAllFilter(query.fuelFilter)
        val targetFuelKey = if (isAllFuel) null else ChartsAdvancedAnalytics.fuelKey(query.fuelFilter)
        val isAllFinCategory = ChartsAdvancedAnalytics.isAllFilter(query.financialCategoryFilter)
        val targetFinCategory = if (isAllFinCategory) null else query.financialCategoryFilter
        val normQuery = normalizeSearch(query.searchQuery)

        // Contagens por tipo (considerando período + busca + combustível + categoria antes do filtro de tipo)
        val contextFiltered = allEvents.filter { ev ->
            val periodOk = if (resolvedRange == null) {
                true
            } else {
                !ev.isDateUnknown && ev.timestamp in resolvedRange.startMs..resolvedRange.endMs
            }
            val fuelOk = targetFuelKey == null || ev.fuelKey == targetFuelKey
            val finCatOk = targetFinCategory == null || ev.financialCategoryId == targetFinCategory
            val searchOk = normQuery.isEmpty() || ev.searchableNormalized.contains(normQuery)
            periodOk && fuelOk && finCatOk && searchOk
        }

        val countsByType = SmartTimelineFilterType.entries.associateWith { type ->
            contextFiltered.count { it.filterType == type }
        }

        val typeFiltered = if (query.selectedTypes.isEmpty()) {
            contextFiltered
        } else {
            contextFiltered.filter { it.filterType in query.selectedTypes }
        }

        val sorted = when (query.sortOrder) {
            SmartTimelineSortOrder.NEWEST_FIRST -> typeFiltered.sortedWith(
                compareBy<SmartTimelineEvent> { it.isDateUnknown }
                    .thenByDescending { it.timestamp }
                    .thenByDescending { it.odometerKm ?: -1.0 }
                    .thenBy { it.id }
            )
            SmartTimelineSortOrder.OLDEST_FIRST -> typeFiltered.sortedWith(
                compareBy<SmartTimelineEvent> { it.isDateUnknown }
                    .thenBy { it.timestamp }
                    .thenBy { it.odometerKm ?: Double.MAX_VALUE }
                    .thenBy { it.id }
            )
        }

        return SmartTimelineReport(
            totalRawEventsCount = allEvents.size,
            filteredEvents = sorted,
            countsByType = countsByType,
            availableFuels = availableFuels,
            availableFinancialCategories = availableFinCategories,
            unknownReimbursementDatesCount = unknownReimbursementDatesCount,
            hasManualOdometerHistory = manualOdometerHistory.isNotEmpty(),
            periodLabel = periodLabel
        )
    }

    private fun normalizeSearch(raw: String): String {
        val decomposed = Normalizer.normalize(raw.trim().lowercase(localeBr), Normalizer.Form.NFD)
        return decomposed.replace(Regex("""\p{InCombiningDiacriticalMarks}+"""), "")
    }
}
