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
    val txLogCoversExportMoment: Boolean = true
) {
    val hasCompleteCoverage: Boolean
        get() = adxTxLogAvailable &&
            manualOdometerHistoryAvailable &&
            txLogCoversExportMoment &&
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
    val outdatedAfterDays: Int = BackupFreshnessEvaluator.DEFAULT_OUTDATED_AFTER_DAYS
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
    val needsUserAttention: Boolean = true
)

/**
 * Motor puro, determinístico e 100% offline de avaliação de atualização de backup portátil
 * (AUTOVEX 2.0 — Etapa 2-H).
 *
 * Regras rigorosas:
 * - Distingue estritamente exportação portátil externa (PORTABLE_SAF) de backup automático/local.
 * - Backup automático/local NUNCA é tratado como exportação portátil.
 * - Falhas ou preferências corrompidas/inconsistentes resultam em UNKNOWN (inconclusivo).
 * - Nunca declara UP_TO_DATE quando existem fontes relevantes do backup sem cobertura comprovada
 *   de monitoramento ou quando há inconsistência de sequência no adx_tx_log.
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
                needsUserAttention = true
            )
        }

        val nowMs = input.nowMs
        val validAutoBackupTs = input.lastAutoBackupTimestampMs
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
                coverage = coverage
            )
        }

        // 3. Caso nunca tenha havido exportação portátil
        if (rawPortableTs == null || rawPortableTs == 0L) {
            // Inconsistência: existe sequência gravada sem timestamp de exportação portátil
            if (input.lastPortableExportChangeSeq != null && input.lastPortableExportChangeSeq > 0L) {
                return buildUnknownReport(
                    title = "Preferências de backup inconsistentes",
                    reason = "Existe uma sequência de alterações salva sem data correspondente de exportação portátil.",
                    guidance = "Realize uma nova exportação portátil (PORTABLE_SAF) para sincronizar os metadados locais.",
                    portableTs = null,
                    autoTs = validAutoBackupTs,
                    coverage = coverage
                )
            }

            // Compatibilidade com preferência legada compartilhada (antes da separação da Etapa 2-H):
            // Se houver apenas KEY_LAST_BACKUP_TIMESTAMP legado e nenhum backup automático separado,
            // não podemos comprovar se o registro legado foi exportação portátil ou cópia local/importação.
            val legacyTs = input.legacyLastBackupTimestampMs
                ?.takeIf { it > 0L && isValidTimestamp(it) && it <= nowMs + CLOCK_SKEW_TOLERANCE_MS }
            if (legacyTs != null && validAutoBackupTs == null) {
                return buildUnknownReport(
                    title = "Origem do registro anterior inconclusiva",
                    reason = "Foi encontrado apenas um registro de data legado (${Formatters.formatDate(legacyTs)}) anterior à separação entre backup automático e exportação portátil. Não é possível comprovar se houve exportação externa PORTABLE_SAF.",
                    guidance = "Realize uma exportação portátil (PORTABLE_SAF) para estabelecer um marco externo comprovado.",
                    portableTs = null,
                    autoTs = null,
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
                needsUserAttention = true
            )
        }

        // A partir daqui temos uma exportação portátil com timestamp válido
        val portableExportTs = rawPortableTs
        val elapsedMs = (nowMs - portableExportTs).coerceAtLeast(0L)
        val daysSinceExport = (elapsedMs / DAY_MS).toInt()

        // 4. Validação de preferências e sequência do adx_tx_log
        val lastExportSeq = input.lastPortableExportChangeSeq
        if (lastExportSeq != null && lastExportSeq < 0L) {
            return buildUnknownReport(
                title = "Sequência base de backup inválida",
                reason = "A sequência de alterações registrada na última exportação portátil está negativa ou corrompida.",
                guidance = "Faça uma nova exportação portátil (PORTABLE_SAF) para gravar uma nova referência de sequência.",
                portableTs = portableExportTs,
                autoTs = validAutoBackupTs,
                daysSinceExport = daysSinceExport,
                coverage = coverage
            )
        }

        if (input.currentMaxChangeSeq != null && input.currentMaxChangeSeq < 0L) {
            return buildUnknownReport(
                title = "Log de alterações inconsistente",
                reason = "O maior identificador de sequência do adx_tx_log retornou valor negativo inválido.",
                guidance = "Exporte um novo backup portátil (PORTABLE_SAF) para garantir cópia íntegra dos dados atuais.",
                portableTs = portableExportTs,
                autoTs = validAutoBackupTs,
                daysSinceExport = daysSinceExport,
                coverage = coverage
            )
        }

        val totalTxCount = input.totalTxLogCount
        val currentMaxSeq = input.currentMaxChangeSeq
        val effectiveMaxSeq = currentMaxSeq ?: 0L
        val latestAdxTs = input.latestAdxChangeTimestampMs?.takeIf { isValidTimestamp(it) }
        val earliestAdxTs = input.earliestAdxChangeTimestampMs?.takeIf { isValidTimestamp(it) }

        val sequenceInconsistencyReason: String? = when {
            totalTxCount < 0 ->
                "A contagem de registros do adx_tx_log está inválida."
            totalTxCount > 0 && currentMaxSeq == null ->
                "Existem registros no adx_tx_log sem maior sequência (changeSeq) identificável."
            input.adxChangesAfterExportSeqCount != null && input.adxChangesAfterExportSeqCount < 0 ->
                "A contagem de alterações posteriores no adx_tx_log é inválida."
            latestAdxTs != null && earliestAdxTs != null && latestAdxTs < earliestAdxTs ->
                "Os timestamps mínimo e máximo do adx_tx_log estão fora de ordem."
            lastExportSeq != null && effectiveMaxSeq < lastExportSeq ->
                "A sequência atual do adx_tx_log ($effectiveMaxSeq) é menor que a sequência salva na última exportação portátil ($lastExportSeq), situação típica após restauração ou reinicialização do log."
            lastExportSeq != null && input.adxChangesAfterExportSeqCount != null &&
                input.adxChangesAfterExportSeqCount > 0 && effectiveMaxSeq <= lastExportSeq ->
                "Foram contadas alterações posteriores sem avanço correspondente no maior changeSeq do adx_tx_log."
            lastExportSeq != null && input.adxChangesAfterExportSeqCount != null &&
                input.adxChangesAfterExportSeqCount == 0 && effectiveMaxSeq > lastExportSeq ->
                "O maior changeSeq do adx_tx_log ($effectiveMaxSeq) avançou além da exportação ($lastExportSeq), mas nenhuma alteração posterior foi contabilizada."
            lastExportSeq != null && effectiveMaxSeq == lastExportSeq &&
                latestAdxTs != null && latestAdxTs > portableExportTs + CLOCK_SKEW_TOLERANCE_MS ->
                "O adx_tx_log indica alteração mais recente que a exportação portátil sem avanço de changeSeq."
            else -> null
        }

        if (sequenceInconsistencyReason != null) {
            return buildUnknownReport(
                title = "Sequência de alterações inconsistente",
                reason = sequenceInconsistencyReason,
                guidance = "Como a sequência de monitoramento ficou inconsistente, realize uma nova exportação portátil (PORTABLE_SAF) para restabelecer a linha de base.",
                portableTs = portableExportTs,
                autoTs = validAutoBackupTs,
                daysSinceExport = daysSinceExport,
                coverage = coverage
            )
        }

        // 5. Apuração de alterações comprovadas em fontes monitoradas
        val validManualAfterTs = if (coverage.manualOdometerHistoryAvailable) {
            input.manualOdometerChangeTimestampsMs.filter {
                isValidTimestamp(it) && it <= nowMs + CLOCK_SKEW_TOLERANCE_MS && it > portableExportTs
            }
        } else {
            emptyList()
        }
        val manualChangesAfter = validManualAfterTs.size
        val latestManualAfterTs = validManualAfterTs.maxOrNull()

        val adxChangesAfter = if (coverage.adxTxLogAvailable) {
            val bySeq = if (lastExportSeq != null) {
                input.adxChangesAfterExportSeqCount
                    ?: (effectiveMaxSeq - lastExportSeq).coerceAtLeast(0L).toInt()
            } else {
                0
            }
            val byTs = input.adxChangesAfterExportTimestampCount?.coerceAtLeast(0)
                ?: if (latestAdxTs != null && latestAdxTs > portableExportTs) 1 else 0
            maxOf(bySeq, byTs)
        } else {
            0
        }

        val latestKnownChangeTs = listOfNotNull(
            latestAdxTs?.takeIf { it > portableExportTs },
            latestManualAfterTs
        ).maxOrNull()

        val totalProvenChanges = adxChangesAfter + manualChangesAfter

        // 6. Alterações comprovadas após a última exportação portátil -> OUTDATED_BY_CHANGES
        if (totalProvenChanges > 0) {
            val detailParts = mutableListOf<String>()
            if (adxChangesAfter > 0) {
                detailParts.add("$adxChangesAfter alteração(ões) registrada(s) no log transacional (adx_tx_log)")
            }
            if (manualChangesAfter > 0) {
                detailParts.add("$manualChangesAfter ajuste(s) manual(is) de odômetro")
            }
            val reason = buildString {
                append("Foram comprovadas ${detailParts.joinToString(" e ")} após a exportação portátil de ${Formatters.formatDate(portableExportTs)}.")
                if (latestKnownChangeTs != null) {
                    append(" Última alteração detectada em ${Formatters.formatDate(latestKnownChangeTs)}.")
                }
            }
            return BackupFreshnessReport(
                status = BackupFreshnessStatus.OUTDATED_BY_CHANGES,
                title = "Exportação portátil desatualizada",
                reason = reason,
                guidance = "Realize uma nova exportação portátil (PORTABLE_SAF) para incluir as alterações recentes fora do aplicativo.",
                lastPortableExportTimestampMs = portableExportTs,
                lastAutoBackupTimestampMs = validAutoBackupTs,
                hasAutoBackupOnly = false,
                daysSincePortableExport = daysSinceExport,
                provenChangesCount = totalProvenChanges,
                adxChangesAfterExportCount = adxChangesAfter,
                manualOdometerChangesAfterExportCount = manualChangesAfter,
                latestKnownChangeTimestampMs = latestKnownChangeTs,
                hasCompleteMonitoringCoverage = coverage.hasCompleteCoverage,
                monitoredSources = monitored,
                uncoveredSources = uncovered,
                coverageNote = buildCoverageNote(coverage),
                needsUserAttention = true
            )
        }

        // 7. Exportação antiga pelo tempo decorrido -> OUTDATED_BY_TIME
        if (daysSinceExport >= thresholdDays) {
            val missingSeqBaseline = lastExportSeq == null
            val hasFullVerification = coverage.hasCompleteCoverage && !missingSeqBaseline
            val reason = buildString {
                append("Já se passaram $daysSinceExport dia(s) desde a última exportação portátil (${Formatters.formatDate(portableExportTs)}), acima do intervalo recomendado de $thresholdDays dias.")
                if (!hasFullVerification) {
                    append(" Nenhuma alteração foi detectada nas fontes monitoradas, mas há limitações de cobertura.")
                }
            }
            return BackupFreshnessReport(
                status = BackupFreshnessStatus.OUTDATED_BY_TIME,
                title = "Exportação portátil antiga ($daysSinceExport dias)",
                reason = reason,
                guidance = "Recomenda-se gerar uma nova exportação portátil (PORTABLE_SAF) periodicamente para manter uma cópia externa recente.",
                lastPortableExportTimestampMs = portableExportTs,
                lastAutoBackupTimestampMs = validAutoBackupTs,
                hasAutoBackupOnly = false,
                daysSincePortableExport = daysSinceExport,
                provenChangesCount = if (hasFullVerification) 0 else null,
                adxChangesAfterExportCount = 0,
                manualOdometerChangesAfterExportCount = 0,
                latestKnownChangeTimestampMs = latestAdxTs,
                hasCompleteMonitoringCoverage = coverage.hasCompleteCoverage,
                monitoredSources = monitored,
                uncoveredSources = uncovered,
                coverageNote = buildCoverageNote(coverage),
                needsUserAttention = true
            )
        }

        // 8. Sem alterações detectadas e dentro do prazo: só declara UP_TO_DATE com linha de base e cobertura comprovadas!
        if (lastExportSeq == null) {
            return buildUnknownReport(
                title = "Situação inconclusiva (sequência ausente)",
                reason = "Não há registro da sequência base de alterações (changeSeq) da última exportação portátil. Não é possível comprovar ausência de modificações posteriores.",
                guidance = "Realize uma nova exportação portátil (PORTABLE_SAF) para registrar a sequência base completa.",
                portableTs = portableExportTs,
                autoTs = validAutoBackupTs,
                daysSinceExport = daysSinceExport,
                coverage = coverage
            )
        }

        // Verifica cobertura temporal do log: se o log só tem registros mais novos que a exportação e não tem nada anterior quando havia sequência > 0
        val temporalCoverageGap = !coverage.txLogCoversExportMoment ||
            (lastExportSeq > 0L && totalTxCount == 0)

        if (!coverage.adxTxLogAvailable || !coverage.manualOdometerHistoryAvailable || temporalCoverageGap || uncovered.isNotEmpty()) {
            val gaps = mutableListOf<String>()
            if (!coverage.adxTxLogAvailable) {
                gaps.add("o log transacional (adx_tx_log) não está acessível")
            }
            if (!coverage.manualOdometerHistoryAvailable) {
                gaps.add("o histórico manual de odômetro não está acessível")
            }
            if (temporalCoverageGap) {
                gaps.add("a cobertura temporal do adx_tx_log não abrange o momento da última exportação")
            }
            if (uncovered.isNotEmpty()) {
                gaps.add("existem fontes do backup portátil sem log de alterações (${uncovered.size} fonte(s) não monitorada(s))")
            }
            val reason = "Nenhuma alteração foi detectada nas fontes monitoradas após ${Formatters.formatDate(portableExportTs)}, porém ${gaps.joinToString("; ")}. Por confiabilidade, o sistema não declara atualização completa sem cobertura integral."
            return buildUnknownReport(
                title = "Situação inconclusiva (cobertura parcial)",
                reason = reason,
                guidance = "Se você alterou medições, alertas, tarifas por km ou preferências recentemente, faça uma nova exportação portátil (PORTABLE_SAF).",
                portableTs = portableExportTs,
                autoTs = validAutoBackupTs,
                daysSinceExport = daysSinceExport,
                coverage = coverage
            )
        }

        // 9. Cobertura completa comprovada + 0 alterações + dentro do prazo -> UP_TO_DATE
        return BackupFreshnessReport(
            status = BackupFreshnessStatus.UP_TO_DATE,
            title = "Exportação portátil atualizada",
            reason = "Nenhuma alteração registrada após a exportação portátil de ${Formatters.formatDate(portableExportTs)}, com cobertura verificada em todas as fontes monitoradas.",
            guidance = "Seus dados exportados estão alinhados ao estado atual monitorado.",
            lastPortableExportTimestampMs = portableExportTs,
            lastAutoBackupTimestampMs = validAutoBackupTs,
            hasAutoBackupOnly = false,
            daysSincePortableExport = daysSinceExport,
            provenChangesCount = 0,
            adxChangesAfterExportCount = 0,
            manualOdometerChangesAfterExportCount = 0,
            latestKnownChangeTimestampMs = latestAdxTs,
            hasCompleteMonitoringCoverage = true,
            monitoredSources = monitored,
            uncoveredSources = emptyList(),
            coverageNote = buildCoverageNote(coverage),
            needsUserAttention = false
        )
    }

    private fun buildUnknownReport(
        title: String,
        reason: String,
        guidance: String,
        portableTs: Long?,
        autoTs: Long?,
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
            needsUserAttention = true
        )
    }

    private fun buildCoverageNote(coverage: BackupMonitoringCoverage): String {
        return if (coverage.hasCompleteCoverage) {
            "Cobertura comprovada sobre ${coverage.coveredSources.size} grupo(s) de fontes monitoradas."
        } else {
            val parts = mutableListOf<String>()
            if (coverage.coveredSources.isNotEmpty()) {
                parts.add("Monitoradas: ${coverage.coveredSources.joinToString("; ")}")
            }
            if (coverage.uncoveredSources.isNotEmpty()) {
                parts.add("Sem log de alterações: ${coverage.uncoveredSources.joinToString("; ")}")
            }
            if (!coverage.adxTxLogAvailable) {
                parts.add("adx_tx_log indisponível")
            }
            if (!coverage.manualOdometerHistoryAvailable) {
                parts.add("manualOdometerHistory indisponível")
            }
            if (!coverage.txLogCoversExportMoment) {
                parts.add("cobertura temporal do log incompleta")
            }
            parts.joinToString(". ")
        }
    }
}
