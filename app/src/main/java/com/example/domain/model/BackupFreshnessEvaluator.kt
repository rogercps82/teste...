package com.example.domain.model

import com.example.core.util.Formatters

enum class BackupFreshnessStatus(val label: String) {
    UP_TO_DATE("Atualizado"),
    OUTDATED_BY_CHANGES("Desatualizado por alterações"),
    OUTDATED_BY_TIME("Desatualizado pelo tempo"),
    NEVER_EXPORTED("Nunca exportado (portátil)"),
    UNKNOWN("Situação inconclusiva")
}

/**
 * Declaração explícita e verificável das fontes de dados cobertas e não cobertas
 * pelo monitoramento de alterações entre exportações portáteis.
 */
data class BackupMonitoringCoverage(
    val coveredSources: List<String> = BackupFreshnessEvaluator.DEFAULT_MONITORED_SOURCES,
    val uncoveredSources: List<String> = BackupFreshnessEvaluator.DEFAULT_UNCOVERED_SOURCES,
    val adxTxLogAvailable: Boolean = true,
    val manualOdometerHistoryAvailable: Boolean = true,
    val txLogCoversExportMoment: Boolean = true,
    val localTrackerAvailable: Boolean = true,
    val localTrackerCoversExportMoment: Boolean = true,
    val adxMonitoredCount: Int = 0,
    val localTrackerMonitoredCount: Int = 0,
    val excludedFromBackupSources: List<String> = emptyList()
) {
    val hasCompleteCoverage: Boolean
        get() = adxTxLogAvailable &&
            localTrackerAvailable &&
            manualOdometerHistoryAvailable &&
            txLogCoversExportMoment &&
            localTrackerCoversExportMoment &&
            uncoveredSources.isEmpty()
}

data class BackupFreshnessInput(
    val lastPortableExportTimestampMs: Long? = null,
    val lastAutoBackupTimestampMs: Long? = null,
    val legacyLastBackupTimestampMs: Long? = null,
    val lastPortableExportChangeSeq: Long? = null,
    val currentMaxChangeSeq: Long? = null,
    val currentMinChangeSeq: Long? = null,
    val totalTxLogCount: Int = 0,
    val adxChangesAfterExportSeqCount: Int? = null,
    val adxChangesAfterExportTimestampCount: Int? = null,
    val latestAdxChangeTimestampMs: Long? = null,
    val earliestAdxChangeTimestampMs: Long? = null,
    val manualOdometerChangeTimestampsMs: List<Long> = emptyList(),
    val coverage: BackupMonitoringCoverage = BackupMonitoringCoverage(),
    val nowMs: Long = System.currentTimeMillis(),
    val outdatedAfterDays: Int = BackupFreshnessEvaluator.DEFAULT_OUTDATED_AFTER_DAYS,
    val lastPortableLocalChangeSeq: Long? = null,
    val currentLocalChangeSeq: Long = 0L,
    val latestLocalChangeTimestampMs: Long? = null,
    val latestLocalChangeSource: String? = null,
    val localChangesAfterBaselineCount: Int? = null,
    val localNonOdometerChangesAfterBaselineCount: Int? = null,
    val lastRestoreTimestampMs: Long? = null,
    val lastRestoreAdxChangeSeq: Long? = null,
    val lastRestoreLocalChangeSeq: Long? = null
)

data class BackupFreshnessReport(
    val status: BackupFreshnessStatus = BackupFreshnessStatus.UNKNOWN,
    val title: String = "Situação da exportação portátil inconclusiva",
    val reason: String = "Aguardando leitura das fontes de monitoramento.",
    val guidance: String = "Realize uma nova exportação portátil (PORTABLE_SAF) para garantir uma cópia externa atualizada.",
    val lastPortableExportTimestampMs: Long? = null,
    val lastAutoBackupTimestampMs: Long? = null,
    val hasAutoBackupOnly: Boolean = false,
    val daysSincePortableExport: Int? = null,
    val provenChangesCount: Int? = null,
    val adxChangesAfterExportCount: Int = 0,
    val manualOdometerChangesAfterExportCount: Int = 0,
    val latestKnownChangeTimestampMs: Long? = null,
    val hasCompleteMonitoringCoverage: Boolean = false,
    val monitoredSources: List<String> = BackupFreshnessEvaluator.DEFAULT_MONITORED_SOURCES,
    val uncoveredSources: List<String> = BackupFreshnessEvaluator.DEFAULT_UNCOVERED_SOURCES,
    val coverageNote: String = "",
    val needsUserAttention: Boolean = true,
    val localChangesAfterExportCount: Int = 0,
    val adxMonitoredCount: Int = 0,
    val localTrackerMonitoredCount: Int = 0,
    val excludedFromBackupSources: List<String> = emptyList(),
    val lastRestoreTimestampMs: Long? = null,
    val isAlignedFromRestore: Boolean = false
)

/**
 * Motor puro, determinístico e 100% offline de avaliação de atualização de backup portátil
 * (AUTOVEX 2.0 — Etapa 2-H e Catálogo Unificado de Cobertura).
 *
 * Regras rigorosas:
 * - Distingue estritamente exportação portátil externa (PORTABLE_SAF) de backup automático/local.
 * - Backup automático/local NUNCA é tratado como exportação portátil.
 * - Restauração válida alinha a linha de base de monitoramento sem falsificar exportação portátil.
 * - Falhas ou preferências corrompidas/inconsistentes resultam em UNKNOWN (inconclusivo).
 * - Nunca declara UP_TO_DATE quando existem fontes relevantes do backup sem cobertura comprovada
 *   de monitoramento ou quando há inconsistência de sequência no adx_tx_log ou no rastreador local.
 */
object BackupFreshnessEvaluator {

    const val DEFAULT_OUTDATED_AFTER_DAYS: Int = 7
    const val DAY_MS: Long = 24L * 60L * 60L * 1000L
    const val CLOCK_SKEW_TOLERANCE_MS: Long = 5L * 60L * 1000L

    // Limites determinísticos para rejeitar datas corrompidas (antes de 01/01/2000 ou após 01/01/2100)
    const val MIN_VALID_TIMESTAMP_MS: Long = 946_684_800_000L
    const val MAX_VALID_TIMESTAMP_MS: Long = 4_102_444_800_000L

    val DEFAULT_MONITORED_SOURCES: List<String> = listOf(
        "Veículo, Abastecimentos, Manutenções e Planos (adx_tx_log)",
        "Despesas Financeiras, Viagens, Pedágios e Receitas (adx_tx_log)",
        "Histórico manual de odômetro (PreferencesManager)"
    )

    val DEFAULT_UNCOVERED_SOURCES: List<String> = listOf(
        "Medições de telemetria (measurement_entries)",
        "Alertas salvos (alert_records)",
        "Tarifas versionadas por km (km_rate_configs)",
        "Preferências e limites exportados (endereço residencial, dias fechados, limites de telemetria e atribuições manuais de pedágio)"
    )

    fun isValidTimestamp(timestampMs: Long?): Boolean {
        return timestampMs != null && timestampMs in MIN_VALID_TIMESTAMP_MS..MAX_VALID_TIMESTAMP_MS
    }

    fun evaluate(input: BackupFreshnessInput): BackupFreshnessReport {
        val coverage = input.coverage
        val monitored = coverage.coveredSources
        val uncovered = coverage.uncoveredSources
        val thresholdDays = input.outdatedAfterDays.takeIf { it > 0 } ?: DEFAULT_OUTDATED_AFTER_DAYS

        // 1. Validação do relógio de referência
        if (!isValidTimestamp(input.nowMs)) {
            return BackupFreshnessReport(
                status = BackupFreshnessStatus.UNKNOWN,
                title = "Avaliação indisponível",
                reason = "Data/hora atual do dispositivo inválida para calcular a atualização do backup.",
                guidance = "Verifique a data e hora do sistema e realize uma exportação portátil manual se necessário.",
                hasCompleteMonitoringCoverage = false,
                monitoredSources = monitored,
                uncoveredSources = uncovered,
                coverageNote = buildCoverageNote(coverage),
                needsUserAttention = true,
                adxMonitoredCount = coverage.adxMonitoredCount,
                localTrackerMonitoredCount = coverage.localTrackerMonitoredCount,
                excludedFromBackupSources = coverage.excludedFromBackupSources
            )
        }

        val nowMs = input.nowMs
        val validAutoBackupTs = input.lastAutoBackupTimestampMs
            ?.takeIf { it > 0L && isValidTimestamp(it) && it <= nowMs + CLOCK_SKEW_TOLERANCE_MS }
        val validRestoreTs = input.lastRestoreTimestampMs
            ?.takeIf { it > 0L && isValidTimestamp(it) && it <= nowMs + CLOCK_SKEW_TOLERANCE_MS }

        // 2. Validação do registro de exportação portátil
        val rawPortableTs = input.lastPortableExportTimestampMs
        if (rawPortableTs != null && rawPortableTs < 0L) {
            return buildUnknownReport(
                title = "Registro de exportação inválido",
                reason = "A data registrada da última exportação portátil está negativa ou corrompida.",
                guidance = "Realize uma nova exportação portátil (PORTABLE_SAF) para restabelecer uma referência confiável.",
                portableTs = null,
                autoTs = validAutoBackupTs,
                restoreTs = validRestoreTs,
                coverage = coverage
            )
        }

        if (rawPortableTs != null && rawPortableTs > 0L &&
            (!isValidTimestamp(rawPortableTs) || rawPortableTs > nowMs + CLOCK_SKEW_TOLERANCE_MS)
        ) {
            return buildUnknownReport(
                title = "Data da exportação portátil inconsistente",
                reason = "A data registrada da última exportação portátil é inválida ou posterior ao relógio atual do dispositivo.",
                guidance = "Verifique o relógio do aparelho e gere uma nova exportação portátil (PORTABLE_SAF).",
                portableTs = null,
                autoTs = validAutoBackupTs,
                restoreTs = validRestoreTs,
                coverage = coverage
            )
        }

        val validPortableTs = rawPortableTs?.takeIf { it > 0L }

        // Linha de base ativa de restauração: aplica quando existe restauração válida mais recente
        // (ou igual) que a última exportação portátil e com sequência ADX registrada.
        val isRestoreBaselineActive = validRestoreTs != null &&
            input.lastRestoreAdxChangeSeq != null &&
            input.lastRestoreAdxChangeSeq >= 0L &&
            (validPortableTs == null || validRestoreTs >= validPortableTs)

        // 3. Caso nunca tenha havido exportação portátil nem restauração alinhada
        if (validPortableTs == null && !isRestoreBaselineActive) {
            // Inconsistência: existe sequência gravada sem timestamp de exportação portátil
            if (input.lastPortableExportChangeSeq != null && input.lastPortableExportChangeSeq > 0L) {
                return buildUnknownReport(
                    title = "Preferências de backup inconsistentes",
                    reason = "Existe uma sequência de alterações salva sem data correspondente de exportação portátil.",
                    guidance = "Realize uma nova exportação portátil (PORTABLE_SAF) para sincronizar os metadados locais.",
                    portableTs = null,
                    autoTs = validAutoBackupTs,
                    restoreTs = validRestoreTs,
                    coverage = coverage
                )
            }

            // Compatibilidade com preferência legada compartilhada (antes da separação da Etapa 2-H)
            val legacyTs = input.legacyLastBackupTimestampMs
                ?.takeIf { it > 0L && isValidTimestamp(it) && it <= nowMs + CLOCK_SKEW_TOLERANCE_MS }
            if (legacyTs != null && validAutoBackupTs == null) {
                return buildUnknownReport(
                    title = "Origem do registro anterior inconclusiva",
                    reason = "Foi encontrado apenas um registro de data legado (${Formatters.formatDate(legacyTs)}) anterior à separação entre backup automático e exportação portátil. Não é possível comprovar se houve exportação externa PORTABLE_SAF.",
                    guidance = "Realize uma exportação portátil (PORTABLE_SAF) para estabelecer um marco externo comprovado.",
                    portableTs = null,
                    autoTs = null,
                    restoreTs = validRestoreTs,
                    coverage = coverage
                )
            }

            val hasAutoOnly = validAutoBackupTs != null
            val reason = if (hasAutoOnly) {
                "Há backup automático/local registrado em ${Formatters.formatDate(validAutoBackupTs!!)}, porém ele fica no armazenamento interno do aplicativo e não substitui uma exportação portátil externa (PORTABLE_SAF)."
            } else {
                "Nenhuma exportação portátil externa (PORTABLE_SAF) foi realizada até o momento."
            }

            return BackupFreshnessReport(
                status = BackupFreshnessStatus.NEVER_EXPORTED,
                title = "Nunca exportado em formato portátil",
                reason = reason,
                guidance = "Exporte seus dados em formato portátil (JSON / PORTABLE_SAF) para manter uma cópia segura fora do armazenamento interno do aplicativo.",
                lastPortableExportTimestampMs = null,
                lastAutoBackupTimestampMs = validAutoBackupTs,
                hasAutoBackupOnly = hasAutoOnly,
                daysSincePortableExport = null,
                provenChangesCount = null,
                adxChangesAfterExportCount = 0,
                manualOdometerChangesAfterExportCount = 0,
                latestKnownChangeTimestampMs = null,
                hasCompleteMonitoringCoverage = coverage.hasCompleteCoverage,
                monitoredSources = monitored,
                uncoveredSources = uncovered,
                coverageNote = buildCoverageNote(coverage),
                needsUserAttention = true,
                localChangesAfterExportCount = 0,
                adxMonitoredCount = coverage.adxMonitoredCount,
                localTrackerMonitoredCount = coverage.localTrackerMonitoredCount,
                excludedFromBackupSources = coverage.excludedFromBackupSources,
                lastRestoreTimestampMs = validRestoreTs,
                isAlignedFromRestore = false
            )
        }

        // A partir daqui temos uma linha de base válida (exportação portátil ou restauração recente)
        val baselineTs = if (isRestoreBaselineActive) validRestoreTs!! else validPortableTs!!
        val baselineAdxSeq = if (isRestoreBaselineActive) {
            input.lastRestoreAdxChangeSeq
        } else {
            input.lastPortableExportChangeSeq
        }
        val baselineLocalSeq = if (isRestoreBaselineActive) {
            input.lastRestoreLocalChangeSeq
        } else {
            input.lastPortableLocalChangeSeq
        }
        val elapsedMs = (nowMs - baselineTs).coerceAtLeast(0L)
        val daysSinceBaseline = (elapsedMs / DAY_MS).toInt()
        val daysSincePortableExport = validPortableTs?.let { ((nowMs - it).coerceAtLeast(0L) / DAY_MS).toInt() }
            ?: daysSinceBaseline

        // 4. Validação de preferências e sequências (adx_tx_log e rastreador local)
        if (baselineAdxSeq != null && baselineAdxSeq < 0L) {
            return buildUnknownReport(
                title = "Sequência base de backup inválida",
                reason = "A sequência de alterações registrada na última exportação portátil está negativa ou corrompida.",
                guidance = "Faça uma nova exportação portátil (PORTABLE_SAF) para gravar uma nova referência de sequência.",
                portableTs = validPortableTs,
                autoTs = validAutoBackupTs,
                restoreTs = validRestoreTs,
                daysSinceExport = daysSincePortableExport,
                coverage = coverage
            )
        }

        if (input.currentMaxChangeSeq != null && input.currentMaxChangeSeq < 0L) {
            return buildUnknownReport(
                title = "Log de alterações inconsistente",
                reason = "O maior identificador de sequência do adx_tx_log retornou valor negativo inválido.",
                guidance = "Exporte um novo backup portátil (PORTABLE_SAF) para garantir cópia íntegra dos dados atuais.",
                portableTs = validPortableTs,
                autoTs = validAutoBackupTs,
                restoreTs = validRestoreTs,
                daysSinceExport = daysSincePortableExport,
                coverage = coverage
            )
        }

        if ((baselineLocalSeq != null && baselineLocalSeq < 0L) || input.currentLocalChangeSeq < 0L) {
            return buildUnknownReport(
                title = "Sequência do rastreador local inválida",
                reason = "A sequência do rastreador local de alterações do backup está negativa ou corrompida.",
                guidance = "Realize uma nova exportação portátil (PORTABLE_SAF) para restabelecer a linha de base.",
                portableTs = validPortableTs,
                autoTs = validAutoBackupTs,
                restoreTs = validRestoreTs,
                daysSinceExport = daysSincePortableExport,
                coverage = coverage
            )
        }

        val totalTxCount = input.totalTxLogCount
        val currentMaxSeq = input.currentMaxChangeSeq
        val effectiveMaxSeq = currentMaxSeq ?: 0L
        val latestAdxTs = input.latestAdxChangeTimestampMs?.takeIf { isValidTimestamp(it) }
        val earliestAdxTs = input.earliestAdxChangeTimestampMs?.takeIf { isValidTimestamp(it) }
        val latestLocalTs = input.latestLocalChangeTimestampMs?.takeIf { isValidTimestamp(it) }

        val sequenceInconsistencyReason: String? = when {
            totalTxCount < 0 ->
                "A contagem de registros do adx_tx_log está inválida."
            totalTxCount > 0 && currentMaxSeq == null ->
                "Existem registros no adx_tx_log sem maior sequência (changeSeq) identificável."
            input.adxChangesAfterExportSeqCount != null && input.adxChangesAfterExportSeqCount < 0 ->
                "A contagem de alterações posteriores no adx_tx_log é inválida."
            input.localChangesAfterBaselineCount != null && input.localChangesAfterBaselineCount < 0 ->
                "A contagem de alterações posteriores no rastreador local é inválida."
            latestAdxTs != null && earliestAdxTs != null && latestAdxTs < earliestAdxTs ->
                "Os timestamps mínimo e máximo do adx_tx_log estão fora de ordem."
            baselineAdxSeq != null && effectiveMaxSeq < baselineAdxSeq ->
                "A sequência atual do adx_tx_log ($effectiveMaxSeq) é menor que a sequência salva na última exportação portátil ($baselineAdxSeq), situação típica após restauração ou reinicialização do log."
            baselineLocalSeq != null && input.currentLocalChangeSeq < baselineLocalSeq ->
                "A sequência atual do rastreador local (${input.currentLocalChangeSeq}) é menor que a sequência salva na linha de base ($baselineLocalSeq)."
            baselineAdxSeq != null && input.adxChangesAfterExportSeqCount != null &&
                input.adxChangesAfterExportSeqCount > 0 && effectiveMaxSeq <= baselineAdxSeq ->
                "Foram contadas alterações posteriores sem avanço correspondente no maior changeSeq do adx_tx_log."
            baselineAdxSeq != null && input.adxChangesAfterExportSeqCount != null &&
                input.adxChangesAfterExportSeqCount == 0 && effectiveMaxSeq > baselineAdxSeq ->
                "O maior changeSeq do adx_tx_log ($effectiveMaxSeq) avançou além da exportação ($baselineAdxSeq), mas nenhuma alteração posterior foi contabilizada."
            baselineAdxSeq != null && effectiveMaxSeq == baselineAdxSeq &&
                latestAdxTs != null && latestAdxTs > baselineTs + CLOCK_SKEW_TOLERANCE_MS ->
                "O adx_tx_log indica alteração mais recente que a linha de base sem avanço de changeSeq."
            else -> null
        }

        if (sequenceInconsistencyReason != null) {
            return buildUnknownReport(
                title = "Sequência de alterações inconsistente",
                reason = sequenceInconsistencyReason,
                guidance = "Como a sequência de monitoramento ficou inconsistente, realize uma nova exportação portátil (PORTABLE_SAF) para restabelecer a linha de base.",
                portableTs = validPortableTs,
                autoTs = validAutoBackupTs,
                restoreTs = validRestoreTs,
                daysSinceExport = daysSincePortableExport,
                coverage = coverage
            )
        }

        // 5. Apuração de alterações comprovadas em fontes monitoradas (ADX + odômetro manual + rastreador local)
        val validManualAfterTs = if (coverage.manualOdometerHistoryAvailable) {
            input.manualOdometerChangeTimestampsMs.filter {
                isValidTimestamp(it) && it <= nowMs + CLOCK_SKEW_TOLERANCE_MS && it > baselineTs
            }
        } else {
            emptyList()
        }
        val manualChangesAfter = validManualAfterTs.size
        val latestManualAfterTs = validManualAfterTs.maxOrNull()

        val adxChangesAfter = if (coverage.adxTxLogAvailable) {
            val bySeq = if (baselineAdxSeq != null) {
                input.adxChangesAfterExportSeqCount
                    ?: (effectiveMaxSeq - baselineAdxSeq).coerceAtLeast(0L).toInt()
            } else {
                0
            }
            val byTs = input.adxChangesAfterExportTimestampCount?.coerceAtLeast(0)
                ?: if (latestAdxTs != null && latestAdxTs > baselineTs) 1 else 0
            maxOf(bySeq, byTs)
        } else {
            0
        }

        val localTotalAfter = if (coverage.localTrackerAvailable) {
            val byLocalSeq = input.localChangesAfterBaselineCount
                ?: if (baselineLocalSeq != null) {
                    (input.currentLocalChangeSeq - baselineLocalSeq).coerceAtLeast(0L).toInt()
                } else {
                    0
                }
            val byLocalTs = if (baselineLocalSeq == null && latestLocalTs != null && latestLocalTs > baselineTs) {
                1
            } else {
                0
            }
            maxOf(byLocalSeq, byLocalTs)
        } else {
            0
        }

        // Evita contagem dupla entre manualOdometerHistory e o evento correspondente no rastreador local
        val localNonOdometerAfter = if (input.localNonOdometerChangesAfterBaselineCount != null) {
            val explicitNonOdo = input.localNonOdometerChangesAfterBaselineCount.coerceAtLeast(0)
            if (manualChangesAfter == 0 && localTotalAfter > explicitNonOdo) {
                // Caso um ajuste de odômetro ocorra no mesmo milissegundo da linha de base
                localTotalAfter
            } else {
                explicitNonOdo
            }
        } else {
            (localTotalAfter - manualChangesAfter).coerceAtLeast(0)
        }

        val latestKnownChangeTs = listOfNotNull(
            latestAdxTs?.takeIf { it > baselineTs },
            latestManualAfterTs,
            latestLocalTs?.takeIf { it > baselineTs || localNonOdometerAfter > 0 }
        ).maxOrNull()

        val totalProvenChanges = adxChangesAfter + manualChangesAfter + localNonOdometerAfter

        // 6. Alterações comprovadas após a linha de base -> OUTDATED_BY_CHANGES
        if (totalProvenChanges > 0) {
            val detailParts = mutableListOf<String>()
            if (adxChangesAfter > 0) {
                detailParts.add("$adxChangesAfter alteração(ões) no log transacional (adx_tx_log)")
            }
            if (localNonOdometerAfter > 0) {
                detailParts.add("$localNonOdometerAfter alteração(ões) no rastreador local de backup")
            }
            if (manualChangesAfter > 0) {
                detailParts.add("$manualChangesAfter ajuste(s) manual(is) de odômetro")
            }
            val baselineLabel = if (isRestoreBaselineActive) {
                "a restauração de ${Formatters.formatDate(baselineTs)}"
            } else {
                "a exportação portátil de ${Formatters.formatDate(baselineTs)}"
            }
            val reason = buildString {
                append("Foram comprovadas ${detailParts.joinToString(", ")} após $baselineLabel.")
                if (latestKnownChangeTs != null) {
                    append(" Última alteração detectada em ${Formatters.formatDate(latestKnownChangeTs)}.")
                }
            }
            return BackupFreshnessReport(
                status = BackupFreshnessStatus.OUTDATED_BY_CHANGES,
                title = "Exportação portátil desatualizada",
                reason = reason,
                guidance = "Realize uma nova exportação portátil (PORTABLE_SAF) para incluir as alterações recentes fora do aplicativo.",
                lastPortableExportTimestampMs = validPortableTs,
                lastAutoBackupTimestampMs = validAutoBackupTs,
                hasAutoBackupOnly = validPortableTs == null && validAutoBackupTs != null,
                daysSincePortableExport = daysSincePortableExport,
                provenChangesCount = totalProvenChanges,
                adxChangesAfterExportCount = adxChangesAfter,
                manualOdometerChangesAfterExportCount = manualChangesAfter,
                latestKnownChangeTimestampMs = latestKnownChangeTs,
                hasCompleteMonitoringCoverage = coverage.hasCompleteCoverage,
                monitoredSources = monitored,
                uncoveredSources = uncovered,
                coverageNote = buildCoverageNote(coverage),
                needsUserAttention = true,
                localChangesAfterExportCount = localNonOdometerAfter,
                adxMonitoredCount = coverage.adxMonitoredCount,
                localTrackerMonitoredCount = coverage.localTrackerMonitoredCount,
                excludedFromBackupSources = coverage.excludedFromBackupSources,
                lastRestoreTimestampMs = validRestoreTs,
                isAlignedFromRestore = false
            )
        }

        // 7. Exportação ou restauração antiga pelo tempo decorrido -> OUTDATED_BY_TIME
        if (daysSinceBaseline >= thresholdDays) {
            val missingSeqBaseline = baselineAdxSeq == null ||
                (coverage.localTrackerMonitoredCount > 0 && baselineLocalSeq == null)
            val hasFullVerification = coverage.hasCompleteCoverage && !missingSeqBaseline
            val reason = buildString {
                if (isRestoreBaselineActive) {
                    append("Já se passaram $daysSinceBaseline dia(s) desde a restauração de ${Formatters.formatDate(baselineTs)}, acima do intervalo recomendado de $thresholdDays dias.")
                } else {
                    append("Já se passaram $daysSinceBaseline dia(s) desde a última exportação portátil (${Formatters.formatDate(baselineTs)}), acima do intervalo recomendado de $thresholdDays dias.")
                }
                if (!hasFullVerification) {
                    append(" Nenhuma alteração foi detectada nas fontes monitoradas, mas há limitações de cobertura.")
                }
            }
            return BackupFreshnessReport(
                status = BackupFreshnessStatus.OUTDATED_BY_TIME,
                title = "Exportação portátil antiga ($daysSinceBaseline dias)",
                reason = reason,
                guidance = "Recomenda-se gerar uma nova exportação portátil (PORTABLE_SAF) periodicamente para manter uma cópia externa recente.",
                lastPortableExportTimestampMs = validPortableTs,
                lastAutoBackupTimestampMs = validAutoBackupTs,
                hasAutoBackupOnly = validPortableTs == null && validAutoBackupTs != null,
                daysSincePortableExport = daysSincePortableExport,
                provenChangesCount = if (hasFullVerification) 0 else null,
                adxChangesAfterExportCount = 0,
                manualOdometerChangesAfterExportCount = 0,
                latestKnownChangeTimestampMs = listOfNotNull(latestAdxTs, latestLocalTs).maxOrNull(),
                hasCompleteMonitoringCoverage = coverage.hasCompleteCoverage,
                monitoredSources = monitored,
                uncoveredSources = uncovered,
                coverageNote = buildCoverageNote(coverage),
                needsUserAttention = true,
                localChangesAfterExportCount = 0,
                adxMonitoredCount = coverage.adxMonitoredCount,
                localTrackerMonitoredCount = coverage.localTrackerMonitoredCount,
                excludedFromBackupSources = coverage.excludedFromBackupSources,
                lastRestoreTimestampMs = validRestoreTs,
                isAlignedFromRestore = isRestoreBaselineActive
            )
        }

        // 8. Sem alterações detectadas e dentro do prazo: só declara UP_TO_DATE com linha de base e cobertura comprovadas!
        if (baselineAdxSeq == null) {
            return buildUnknownReport(
                title = "Situação inconclusiva (sequência ausente)",
                reason = "Não há registro da sequência base de alterações (changeSeq) da última exportação portátil. Não é possível comprovar ausência de modificações posteriores.",
                guidance = "Realize uma nova exportação portátil (PORTABLE_SAF) para registrar a sequência base completa.",
                portableTs = validPortableTs,
                autoTs = validAutoBackupTs,
                restoreTs = validRestoreTs,
                daysSinceExport = daysSincePortableExport,
                coverage = coverage
            )
        }

        if (coverage.localTrackerMonitoredCount > 0 && baselineLocalSeq == null) {
            return buildUnknownReport(
                title = "Situação inconclusiva (linha de base local ausente)",
                reason = "A exportação portátil anterior foi criada antes da ativação do rastreador local de alterações. Gere uma nova exportação portátil para alinhar a cobertura integral.",
                guidance = "Realize uma nova exportação portátil (PORTABLE_SAF) para estabelecer a linha de base integral de todas as fontes.",
                portableTs = validPortableTs,
                autoTs = validAutoBackupTs,
                restoreTs = validRestoreTs,
                daysSinceExport = daysSincePortableExport,
                coverage = coverage
            )
        }

        // Verifica cobertura temporal do log
        val temporalCoverageGap = !coverage.txLogCoversExportMoment ||
            (baselineAdxSeq > 0L && totalTxCount == 0)
        val localCoverageGap = !coverage.localTrackerAvailable || !coverage.localTrackerCoversExportMoment

        if (!coverage.adxTxLogAvailable || !coverage.manualOdometerHistoryAvailable ||
            temporalCoverageGap || localCoverageGap || uncovered.isNotEmpty()
        ) {
            val gaps = mutableListOf<String>()
            if (!coverage.adxTxLogAvailable) {
                gaps.add("o log transacional (adx_tx_log) não está acessível")
            }
            if (!coverage.localTrackerAvailable) {
                gaps.add("o rastreador local de alterações não está acessível")
            }
            if (!coverage.manualOdometerHistoryAvailable) {
                gaps.add("o histórico manual de odômetro não está acessível")
            }
            if (temporalCoverageGap) {
                gaps.add("a cobertura temporal do adx_tx_log não abrange o momento da última exportação")
            }
            if (!coverage.localTrackerCoversExportMoment) {
                gaps.add("o rastreador local ainda não possui linha de base registrada para esta exportação")
            }
            if (uncovered.isNotEmpty()) {
                gaps.add("existem fontes do backup portátil sem log de alterações (${uncovered.size} fonte(s) não monitorada(s))")
            }
            val reason = "Nenhuma alteração foi detectada nas fontes monitoradas após ${Formatters.formatDate(baselineTs)}, porém ${gaps.joinToString("; ")}. Por confiabilidade, o sistema não declara atualização completa sem cobertura integral."
            return buildUnknownReport(
                title = "Situação inconclusiva (cobertura parcial)",
                reason = reason,
                guidance = "Realize uma nova exportação portátil (PORTABLE_SAF) para garantir uma cópia externa com linha de base completa.",
                portableTs = validPortableTs,
                autoTs = validAutoBackupTs,
                restoreTs = validRestoreTs,
                daysSinceExport = daysSincePortableExport,
                coverage = coverage
            )
        }

        // 9. Cobertura completa comprovada + 0 alterações + dentro do prazo -> UP_TO_DATE
        val upToDateTitle = if (isRestoreBaselineActive) {
            "Dados alinhados à restauração"
        } else {
            "Exportação portátil atualizada"
        }
        val upToDateReason = if (isRestoreBaselineActive) {
            "Nenhuma alteração registrada após a restauração de ${Formatters.formatDate(baselineTs)}, com cobertura integral verificada em todas as fontes exportadas do backup."
        } else {
            "Nenhuma alteração registrada após a exportação portátil de ${Formatters.formatDate(baselineTs)}, com cobertura integral verificada em todas as fontes exportadas do backup."
        }
        val upToDateGuidance = if (isRestoreBaselineActive) {
            "A base atual corresponde ao backup restaurado. A data de exportação portátil não foi alterada; novas edições marcarão o backup como desatualizado automaticamente."
        } else {
            "Seus dados exportados estão alinhados ao estado atual monitorado."
        }

        return BackupFreshnessReport(
            status = BackupFreshnessStatus.UP_TO_DATE,
            title = upToDateTitle,
            reason = upToDateReason,
            guidance = upToDateGuidance,
            lastPortableExportTimestampMs = validPortableTs,
            lastAutoBackupTimestampMs = validAutoBackupTs,
            hasAutoBackupOnly = validPortableTs == null && validAutoBackupTs != null,
            daysSincePortableExport = daysSincePortableExport,
            provenChangesCount = 0,
            adxChangesAfterExportCount = 0,
            manualOdometerChangesAfterExportCount = 0,
            latestKnownChangeTimestampMs = listOfNotNull(latestAdxTs, latestLocalTs).maxOrNull(),
            hasCompleteMonitoringCoverage = true,
            monitoredSources = monitored,
            uncoveredSources = emptyList(),
            coverageNote = buildCoverageNote(coverage),
            needsUserAttention = false,
            localChangesAfterExportCount = 0,
            adxMonitoredCount = coverage.adxMonitoredCount,
            localTrackerMonitoredCount = coverage.localTrackerMonitoredCount,
            excludedFromBackupSources = coverage.excludedFromBackupSources,
            lastRestoreTimestampMs = validRestoreTs,
            isAlignedFromRestore = isRestoreBaselineActive
        )
    }

    private fun buildUnknownReport(
        title: String,
        reason: String,
        guidance: String,
        portableTs: Long?,
        autoTs: Long?,
        restoreTs: Long? = null,
        daysSinceExport: Int? = null,
        coverage: BackupMonitoringCoverage
    ): BackupFreshnessReport {
        return BackupFreshnessReport(
            status = BackupFreshnessStatus.UNKNOWN,
            title = title,
            reason = reason,
            guidance = guidance,
            lastPortableExportTimestampMs = portableTs,
            lastAutoBackupTimestampMs = autoTs,
            hasAutoBackupOnly = portableTs == null && autoTs != null,
            daysSincePortableExport = daysSinceExport,
            provenChangesCount = null,
            adxChangesAfterExportCount = 0,
            manualOdometerChangesAfterExportCount = 0,
            latestKnownChangeTimestampMs = null,
            hasCompleteMonitoringCoverage = coverage.hasCompleteCoverage,
            monitoredSources = coverage.coveredSources,
            uncoveredSources = coverage.uncoveredSources,
            coverageNote = buildCoverageNote(coverage),
            needsUserAttention = true,
            localChangesAfterExportCount = 0,
            adxMonitoredCount = coverage.adxMonitoredCount,
            localTrackerMonitoredCount = coverage.localTrackerMonitoredCount,
            excludedFromBackupSources = coverage.excludedFromBackupSources,
            lastRestoreTimestampMs = restoreTs,
            isAlignedFromRestore = false
        )
    }

    private fun buildCoverageNote(coverage: BackupMonitoringCoverage): String {
        return if (coverage.hasCompleteCoverage) {
            if (coverage.adxMonitoredCount > 0 || coverage.localTrackerMonitoredCount > 0) {
                "Cobertura integral comprovada: ${coverage.adxMonitoredCount} fontes via ADX 1.0 e ${coverage.localTrackerMonitoredCount} fontes via rastreador local."
            } else {
                "Cobertura comprovada sobre ${coverage.coveredSources.size} grupo(s) de fontes monitoradas."
            }
        } else {
            val parts = mutableListOf<String>()
            if (coverage.coveredSources.isNotEmpty()) {
                parts.add("Monitoradas: ${coverage.coveredSources.size}")
            }
            if (coverage.uncoveredSources.isNotEmpty()) {
                parts.add("Sem log de alterações: ${coverage.uncoveredSources.joinToString("; ")}")
            }
            if (!coverage.adxTxLogAvailable) {
                parts.add("adx_tx_log indisponível")
            }
            if (!coverage.localTrackerAvailable) {
                parts.add("rastreador local indisponível")
            }
            if (!coverage.manualOdometerHistoryAvailable) {
                parts.add("manualOdometerHistory indisponível")
            }
            if (!coverage.txLogCoversExportMoment) {
                parts.add("cobertura temporal do adx_tx_log incompleta")
            }
            if (!coverage.localTrackerCoversExportMoment) {
                parts.add("linha de base do rastreador local pendente")
            }
            parts.joinToString(". ")
        }
    }
}
