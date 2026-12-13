package com.example.domain.model

import com.example.adx.AdxProtocol

/**
 * Modo de monitoramento de uma fonte de dados no ecossistema de backup PORTABLE_SAF.
 */
enum class BackupSourceMonitoringMode(val label: String) {
    /** Monitorada transacionalmente pelo log do protocolo ADX 1.0 (adx_tx_log — FINANCIAL_CORE). */
    ADX_TRANSACTION_LOG("ADX 1.0 (adx_tx_log)"),

    /** Monitorada pelo rastreador local de alterações do backup (independente do ADX). */
    LOCAL_BACKUP_TRACKER("Rastreador local de backup"),

    /** Exportada no PORTABLE_SAF, porém sem monitoramento comprovado de alterações. */
    EXPORTED_UNMONITORED("Exportada sem monitoramento"),

    /** Não faz parte do backup portátil PORTABLE_SAF (estado transitório/visual/transporte). */
    NOT_IN_BACKUP("Fora do backup portátil")
}

/**
 * Descritor canônico de uma fonte de dados no catálogo único de cobertura do AUTOVEX 2.0.
 */
data class BackupSourceDescriptor(
    val id: String,
    val label: String,
    val jsonSectionKey: String?,
    val exportedInPortableSaf: Boolean,
    val monitoringMode: BackupSourceMonitoringMode,
    val adxEntityName: String? = null
)

/**
 * Catálogo único e coerente de todas as fontes de dados do AUTOVEX 2.0.
 *
 * Fonte única de verdade usada pelo [com.example.backup.BackupFreshnessDataLoader],
 * [BackupFreshnessEvaluator] e testes de integridade para garantir alinhamento real
 * entre o inventário exportado em [com.example.backup.BackupManager] e a cobertura declarada.
 */
object BackupSourceCatalog {

    // IDs das fontes rastreadas pelo rastreador local de backup (fora do ADX FINANCIAL_CORE)
    const val SOURCE_MEASUREMENT_ENTRIES = "measurement_entries"
    const val SOURCE_ALERT_RECORDS = "alert_records"
    const val SOURCE_MAINTENANCE_PLAN_NOTIFICATIONS = "maintenance_plan_notifications"
    const val SOURCE_MANUAL_ODOMETER_HISTORY = "manual_odometer_history"
    const val SOURCE_TELEMETRY_LIMITS = "telemetry_limits"
    const val SOURCE_BAR_SIMULATOR_CALIBRATION = "bar_simulator_calibration"
    const val SOURCE_EXPORTED_PREFERENCES = "exported_preferences"
    const val SOURCE_PRETRIP_CHECKLIST = "PRETRIP_CHECKLIST"
    const val SOURCE_TRIP_GPS_ROUTE_HISTORY = "TRIP_GPS_ROUTE_HISTORY"

    // Operações registradas pelo rastreador local
    const val OP_CREATE = "CREATE"
    const val OP_UPDATE = "UPDATE"
    const val OP_DELETE = "DELETE"

    val entries: List<BackupSourceDescriptor> = listOf(
        // 1. Fontes monitoradas pelo ADX 1.0 (12 entidades FINANCIAL_CORE)
        BackupSourceDescriptor(
            id = "vehicles",
            label = "Veículo (vehicles)",
            jsonSectionKey = "vehicle",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.ADX_TRANSACTION_LOG,
            adxEntityName = AdxProtocol.ENTITY_VEHICLES
        ),
        BackupSourceDescriptor(
            id = "fuel_entries",
            label = "Abastecimentos (fuel_entries)",
            jsonSectionKey = "fuel_entries",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.ADX_TRANSACTION_LOG,
            adxEntityName = AdxProtocol.ENTITY_FUEL_ENTRIES
        ),
        BackupSourceDescriptor(
            id = "maintenance_entries",
            label = "Histórico de manutenções (maintenance_entries)",
            jsonSectionKey = "maintenance_entries",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.ADX_TRANSACTION_LOG,
            adxEntityName = AdxProtocol.ENTITY_MAINTENANCE_ENTRIES
        ),
        BackupSourceDescriptor(
            id = "maintenance_plans",
            label = "Planos de manutenção (maintenance_plans)",
            jsonSectionKey = "maintenance_plans",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.ADX_TRANSACTION_LOG,
            adxEntityName = AdxProtocol.ENTITY_MAINTENANCE_PLANS
        ),
        BackupSourceDescriptor(
            id = "financial_entries",
            label = "Despesas financeiras (financial_entries)",
            jsonSectionKey = "financial_entries",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.ADX_TRANSACTION_LOG,
            adxEntityName = AdxProtocol.ENTITY_FINANCIAL_ENTRIES
        ),
        BackupSourceDescriptor(
            id = "trip_entries",
            label = "Deslocamentos e viagens (trip_entries)",
            jsonSectionKey = "trip_entries",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.ADX_TRANSACTION_LOG,
            adxEntityName = AdxProtocol.ENTITY_TRIP_ENTRIES
        ),
        BackupSourceDescriptor(
            id = "toll_import_batches",
            label = "Lotes de pedágio (toll_import_batches)",
            jsonSectionKey = "toll_import_batches",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.ADX_TRANSACTION_LOG,
            adxEntityName = AdxProtocol.ENTITY_TOLL_IMPORT_BATCHES
        ),
        BackupSourceDescriptor(
            id = "toll_entries",
            label = "Passagens de pedágio (toll_entries)",
            jsonSectionKey = "toll_entries",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.ADX_TRANSACTION_LOG,
            adxEntityName = AdxProtocol.ENTITY_TOLL_ENTRIES
        ),
        BackupSourceDescriptor(
            id = "toll_reimbursement_history",
            label = "Histórico de reembolso de pedágio (toll_reimbursement_history)",
            jsonSectionKey = "toll_reimbursement_history",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.ADX_TRANSACTION_LOG,
            adxEntityName = AdxProtocol.ENTITY_TOLL_REIMBURSEMENT_HISTORY
        ),
        BackupSourceDescriptor(
            id = "revenue_entries",
            label = "Receitas e reembolsos (revenue_entries)",
            jsonSectionKey = "revenue_entries",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.ADX_TRANSACTION_LOG,
            adxEntityName = AdxProtocol.ENTITY_REVENUE_ENTRIES
        ),
        BackupSourceDescriptor(
            id = "revenue_payments",
            label = "Pagamentos de receitas (revenue_payments)",
            jsonSectionKey = "revenue_payments",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.ADX_TRANSACTION_LOG,
            adxEntityName = AdxProtocol.ENTITY_REVENUE_PAYMENTS
        ),
        BackupSourceDescriptor(
            id = "km_rate_configs",
            label = "Tarifas versionadas por km (km_rate_configs)",
            jsonSectionKey = "km_rate_configs",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.ADX_TRANSACTION_LOG,
            adxEntityName = AdxProtocol.ENTITY_KM_RATE_CONFIGS
        ),

        // 2. Fontes monitoradas pelo rastreador local de alterações do backup (independente do ADX)
        BackupSourceDescriptor(
            id = SOURCE_MEASUREMENT_ENTRIES,
            label = "Medições de telemetria (measurement_entries)",
            jsonSectionKey = "measurement_entries",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.LOCAL_BACKUP_TRACKER
        ),
        BackupSourceDescriptor(
            id = SOURCE_ALERT_RECORDS,
            label = "Alertas salvos (alert_records)",
            jsonSectionKey = "alert_records",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.LOCAL_BACKUP_TRACKER
        ),
        BackupSourceDescriptor(
            id = SOURCE_MAINTENANCE_PLAN_NOTIFICATIONS,
            label = "Estado de notificações de planos (lastNotifiedAlertKey)",
            jsonSectionKey = "maintenance_plans",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.LOCAL_BACKUP_TRACKER
        ),
        BackupSourceDescriptor(
            id = SOURCE_MANUAL_ODOMETER_HISTORY,
            label = "Histórico manual de odômetro (odometer_change_history_json)",
            jsonSectionKey = "preferences.odometer_change_history_json",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.LOCAL_BACKUP_TRACKER
        ),
        BackupSourceDescriptor(
            id = SOURCE_TELEMETRY_LIMITS,
            label = "Limites de telemetria (telemetry_limits)",
            jsonSectionKey = "telemetry_limits",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.LOCAL_BACKUP_TRACKER
        ),
        BackupSourceDescriptor(
            id = SOURCE_BAR_SIMULATOR_CALIBRATION,
            label = "Calibração das 9 barras (bar_simulator_*)",
            jsonSectionKey = "preferences.bar_simulator_*",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.LOCAL_BACKUP_TRACKER
        ),
        BackupSourceDescriptor(
            id = SOURCE_EXPORTED_PREFERENCES,
            label = "Preferências operacionais exportadas (auto_backup, alertas, endereço, dias fechados e pedágios manuais)",
            jsonSectionKey = "preferences",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.LOCAL_BACKUP_TRACKER
        ),
        BackupSourceDescriptor(
            id = SOURCE_PRETRIP_CHECKLIST,
            label = "Checklist diário pré-viagem (pretrip_checklist_json)",
            jsonSectionKey = "preferences.pretrip_checklist_json",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.LOCAL_BACKUP_TRACKER
        ),
        BackupSourceDescriptor(
            id = SOURCE_TRIP_GPS_ROUTE_HISTORY,
            label = "Rotas GPS de viagens concluídas (trip_gps_route_history_json)",
            jsonSectionKey = "preferences.trip_gps_route_history_json",
            exportedInPortableSaf = true,
            monitoringMode = BackupSourceMonitoringMode.LOCAL_BACKUP_TRACKER
        ),

        // 3. Fontes que NÃO fazem parte do backup portátil PORTABLE_SAF
        BackupSourceDescriptor(
            id = "ui_visual_preferences",
            label = "Preferências visuais locais (cor de destaque, animações, alertas reconhecidos)",
            jsonSectionKey = null,
            exportedInPortableSaf = false,
            monitoringMode = BackupSourceMonitoringMode.NOT_IN_BACKUP
        ),
        BackupSourceDescriptor(
            id = "tracking_session_transient",
            label = "Sessão transitória de rastreamento em andamento",
            jsonSectionKey = null,
            exportedInPortableSaf = false,
            monitoringMode = BackupSourceMonitoringMode.NOT_IN_BACKUP
        ),
        BackupSourceDescriptor(
            id = "adx_transport_state",
            label = "Estado local de transporte/pareamento ADX (adx_*)",
            jsonSectionKey = null,
            exportedInPortableSaf = false,
            monitoringMode = BackupSourceMonitoringMode.NOT_IN_BACKUP
        )
    )

    val adxMonitoredSources: List<BackupSourceDescriptor>
        get() = entries.filter {
            it.exportedInPortableSaf && it.monitoringMode == BackupSourceMonitoringMode.ADX_TRANSACTION_LOG
        }

    val localTrackerMonitoredSources: List<BackupSourceDescriptor>
        get() = entries.filter {
            it.exportedInPortableSaf && it.monitoringMode == BackupSourceMonitoringMode.LOCAL_BACKUP_TRACKER
        }

    val exportedUnmonitoredSources: List<BackupSourceDescriptor>
        get() = entries.filter {
            it.exportedInPortableSaf && it.monitoringMode == BackupSourceMonitoringMode.EXPORTED_UNMONITORED
        }

    val excludedFromBackupSources: List<BackupSourceDescriptor>
        get() = entries.filter {
            !it.exportedInPortableSaf || it.monitoringMode == BackupSourceMonitoringMode.NOT_IN_BACKUP
        }

    val allExportedSources: List<BackupSourceDescriptor>
        get() = entries.filter { it.exportedInPortableSaf }

    val exportedJsonTopLevelSections: Set<String>
        get() = allExportedSources
            .mapNotNull { it.jsonSectionKey?.substringBefore('.') }
            .toSet()

    /**
     * Constrói [BackupMonitoringCoverage] real a partir do catálogo e da disponibilidade efetiva
     * de cada mecanismo de rastreamento em tempo de execução.
     */
    fun buildCoverage(
        adxTxLogAvailable: Boolean,
        localTrackerAvailable: Boolean,
        manualOdometerHistoryAvailable: Boolean,
        txLogCoversExportMoment: Boolean,
        localTrackerCoversExportMoment: Boolean = true
    ): BackupMonitoringCoverage {
        val covered = mutableListOf<String>()
        val uncovered = mutableListOf<String>()

        adxMonitoredSources.forEach { source ->
            if (adxTxLogAvailable) {
                covered.add("${source.label} [${source.monitoringMode.label}]")
            } else {
                uncovered.add("${source.label} (adx_tx_log indisponível)")
            }
        }

        localTrackerMonitoredSources.forEach { source ->
            val sourceAvailable = when (source.id) {
                SOURCE_MANUAL_ODOMETER_HISTORY -> localTrackerAvailable && manualOdometerHistoryAvailable
                else -> localTrackerAvailable
            }
            if (sourceAvailable) {
                covered.add("${source.label} [${source.monitoringMode.label}]")
            } else {
                uncovered.add("${source.label} (rastreador local indisponível)")
            }
        }

        exportedUnmonitoredSources.forEach { source ->
            uncovered.add(source.label)
        }

        return BackupMonitoringCoverage(
            coveredSources = covered,
            uncoveredSources = uncovered,
            adxTxLogAvailable = adxTxLogAvailable,
            localTrackerAvailable = localTrackerAvailable,
            manualOdometerHistoryAvailable = manualOdometerHistoryAvailable,
            txLogCoversExportMoment = txLogCoversExportMoment,
            localTrackerCoversExportMoment = localTrackerCoversExportMoment,
            adxMonitoredCount = if (adxTxLogAvailable) adxMonitoredSources.size else 0,
            localTrackerMonitoredCount = localTrackerMonitoredSources.count { source ->
                when (source.id) {
                    SOURCE_MANUAL_ODOMETER_HISTORY -> localTrackerAvailable && manualOdometerHistoryAvailable
                    else -> localTrackerAvailable
                }
            },
            excludedFromBackupSources = excludedFromBackupSources.map { it.label }
        )
    }
}
