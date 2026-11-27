package com.example.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Testes unitários puros do motor determinístico [BackupFreshnessEvaluator] (AUTOVEX 2.0 — Etapa 2-H).
 * Cobre todos os estados, invariantes de separação, cobertura parcial/integral, consistência de
 * sequência e proteção contra datas/preferências inválidas.
 */
class BackupFreshnessEvaluatorTest {

    private val baseNowMs = 1_760_000_000_000L // Outubro de 2025 (timestamp válido)
    private val oneDayMs = BackupFreshnessEvaluator.DAY_MS

    private fun fullCoverage() = BackupMonitoringCoverage(
        coveredSources = listOf("adx_tx_log", "manualOdometerHistory"),
        uncoveredSources = emptyList(),
        adxTxLogAvailable = true,
        manualOdometerHistoryAvailable = true,
        txLogCoversExportMoment = true
    )

    private fun partialCoverage() = BackupMonitoringCoverage(
        coveredSources = BackupFreshnessEvaluator.DEFAULT_MONITORED_SOURCES,
        uncoveredSources = BackupFreshnessEvaluator.DEFAULT_UNCOVERED_SOURCES,
        adxTxLogAvailable = true,
        manualOdometerHistoryAvailable = true,
        txLogCoversExportMoment = true
    )

    // Cenário 1: Nunca exportado em formato portátil
    @Test
    fun evaluate_neverExported_withoutAutoBackup_returnsNeverExported() {
        val report = BackupFreshnessEvaluator.evaluate(
            BackupFreshnessInput(
                lastPortableExportTimestampMs = null,
                lastAutoBackupTimestampMs = null,
                legacyLastBackupTimestampMs = null,
                lastPortableExportChangeSeq = null,
                coverage = partialCoverage(),
                nowMs = baseNowMs
            )
        )

        assertEquals(BackupFreshnessStatus.NEVER_EXPORTED, report.status)
        assertFalse(report.hasAutoBackupOnly)
        assertNull(report.lastPortableExportTimestampMs)
        assertNull(report.lastAutoBackupTimestampMs)
        assertTrue(report.needsUserAttention)
    }

    // Cenário 2: Apenas backup automático/local existente -> nunca tratado como exportação portátil
    @Test
    fun evaluate_onlyAutoBackupExists_returnsNeverExportedWithAutoOnlyFlag() {
        val autoTs = baseNowMs - oneDayMs
        val report = BackupFreshnessEvaluator.evaluate(
            BackupFreshnessInput(
                lastPortableExportTimestampMs = 0L,
                lastAutoBackupTimestampMs = autoTs,
                legacyLastBackupTimestampMs = autoTs,
                lastPortableExportChangeSeq = null,
                coverage = partialCoverage(),
                nowMs = baseNowMs
            )
        )

        assertEquals(BackupFreshnessStatus.NEVER_EXPORTED, report.status)
        assertTrue(report.hasAutoBackupOnly)
        assertNull(report.lastPortableExportTimestampMs)
        assertEquals(autoTs, report.lastAutoBackupTimestampMs)
        assertTrue(report.reason.contains("PORTABLE_SAF"))
        assertTrue(report.needsUserAttention)
    }

    // Cenário 3: Exportação portátil recente, sem alterações, com cobertura completa comprovada -> UP_TO_DATE
    @Test
    fun evaluate_recentPortableExport_noChanges_fullCoverage_returnsUpToDate() {
        val exportTs = baseNowMs - (2L * oneDayMs)
        val report = BackupFreshnessEvaluator.evaluate(
            BackupFreshnessInput(
                lastPortableExportTimestampMs = exportTs,
                lastAutoBackupTimestampMs = baseNowMs - oneDayMs,
                lastPortableExportChangeSeq = 12L,
                currentMaxChangeSeq = 12L,
                currentMinChangeSeq = 1L,
                totalTxLogCount = 12,
                adxChangesAfterExportSeqCount = 0,
                adxChangesAfterExportTimestampCount = 0,
                latestAdxChangeTimestampMs = exportTs - 60_000L,
                earliestAdxChangeTimestampMs = exportTs - (5L * oneDayMs),
                manualOdometerChangeTimestampsMs = listOf(exportTs - 10_000L),
                coverage = fullCoverage(),
                nowMs = baseNowMs
            )
        )

        assertEquals(BackupFreshnessStatus.UP_TO_DATE, report.status)
        assertEquals(0, report.provenChangesCount)
        assertEquals(2, report.daysSincePortableExport)
        assertTrue(report.hasCompleteMonitoringCoverage)
        assertFalse(report.needsUserAttention)
    }

    // Cenário 4: Alteração posterior registrada no adx_tx_log -> OUTDATED_BY_CHANGES
    @Test
    fun evaluate_adxTxLogChangesAfterPortableExport_returnsOutdatedByChanges() {
        val exportTs = baseNowMs - oneDayMs
        val changeTs = exportTs + 3_600_000L
        val report = BackupFreshnessEvaluator.evaluate(
            BackupFreshnessInput(
                lastPortableExportTimestampMs = exportTs,
                lastPortableExportChangeSeq = 10L,
                currentMaxChangeSeq = 13L,
                currentMinChangeSeq = 1L,
                totalTxLogCount = 13,
                adxChangesAfterExportSeqCount = 3,
                adxChangesAfterExportTimestampCount = 3,
                latestAdxChangeTimestampMs = changeTs,
                earliestAdxChangeTimestampMs = exportTs - (10L * oneDayMs),
                coverage = partialCoverage(),
                nowMs = baseNowMs
            )
        )

        assertEquals(BackupFreshnessStatus.OUTDATED_BY_CHANGES, report.status)
        assertEquals(3, report.provenChangesCount)
        assertEquals(3, report.adxChangesAfterExportCount)
        assertEquals(0, report.manualOdometerChangesAfterExportCount)
        assertEquals(changeTs, report.latestKnownChangeTimestampMs)
        assertTrue(report.needsUserAttention)
    }

    // Cenário 5: Tempo decorrido >= limite padrão (7 dias) sem alterações detectadas -> OUTDATED_BY_TIME
    @Test
    fun evaluate_elapsedTimeMeetsThreshold_noChanges_returnsOutdatedByTime() {
        val exportTs = baseNowMs - (9L * oneDayMs)
        val report = BackupFreshnessEvaluator.evaluate(
            BackupFreshnessInput(
                lastPortableExportTimestampMs = exportTs,
                lastPortableExportChangeSeq = 5L,
                currentMaxChangeSeq = 5L,
                currentMinChangeSeq = 1L,
                totalTxLogCount = 5,
                adxChangesAfterExportSeqCount = 0,
                adxChangesAfterExportTimestampCount = 0,
                latestAdxChangeTimestampMs = exportTs - 120_000L,
                earliestAdxChangeTimestampMs = exportTs - (20L * oneDayMs),
                coverage = partialCoverage(),
                nowMs = baseNowMs
            )
        )

        assertEquals(BackupFreshnessStatus.OUTDATED_BY_TIME, report.status)
        assertEquals(9, report.daysSincePortableExport)
        assertNull(report.provenChangesCount) // Cobertura parcial -> não afirma "0" absoluto
        assertTrue(report.needsUserAttention)
    }

    // Cenário 6: Sem alterações detectadas dentro do prazo, mas com fontes sem cobertura -> UNKNOWN (nunca falso UP_TO_DATE)
    @Test
    fun evaluate_noChangesWithinThreshold_withUncoveredSources_returnsUnknownNeverFalseUpToDate() {
        val exportTs = baseNowMs - (2L * oneDayMs)
        val report = BackupFreshnessEvaluator.evaluate(
            BackupFreshnessInput(
                lastPortableExportTimestampMs = exportTs,
                lastPortableExportChangeSeq = 8L,
                currentMaxChangeSeq = 8L,
                currentMinChangeSeq = 1L,
                totalTxLogCount = 8,
                adxChangesAfterExportSeqCount = 0,
                adxChangesAfterExportTimestampCount = 0,
                latestAdxChangeTimestampMs = exportTs - 5_000L,
                earliestAdxChangeTimestampMs = exportTs - (10L * oneDayMs),
                coverage = partialCoverage(),
                nowMs = baseNowMs
            )
        )

        assertEquals(BackupFreshnessStatus.UNKNOWN, report.status)
        assertFalse(report.hasCompleteMonitoringCoverage)
        assertTrue(report.uncoveredSources.isNotEmpty())
        assertTrue(report.reason.contains("cobertura", ignoreCase = true))
        assertTrue(report.needsUserAttention)
    }

    // Cenário 7: Alteração manual de odômetro registrada após a exportação portátil -> OUTDATED_BY_CHANGES
    @Test
    fun evaluate_manualOdometerChangeAfterPortableExport_returnsOutdatedByChanges() {
        val exportTs = baseNowMs - oneDayMs
        val odoChangeTs = exportTs + 900_000L
        val report = BackupFreshnessEvaluator.evaluate(
            BackupFreshnessInput(
                lastPortableExportTimestampMs = exportTs,
                lastPortableExportChangeSeq = 4L,
                currentMaxChangeSeq = 4L,
                currentMinChangeSeq = 1L,
                totalTxLogCount = 4,
                adxChangesAfterExportSeqCount = 0,
                adxChangesAfterExportTimestampCount = 0,
                latestAdxChangeTimestampMs = exportTs - 10_000L,
                earliestAdxChangeTimestampMs = exportTs - (3L * oneDayMs),
                manualOdometerChangeTimestampsMs = listOf(exportTs - 5_000L, odoChangeTs),
                coverage = partialCoverage(),
                nowMs = baseNowMs
            )
        )

        assertEquals(BackupFreshnessStatus.OUTDATED_BY_CHANGES, report.status)
        assertEquals(1, report.provenChangesCount)
        assertEquals(0, report.adxChangesAfterExportCount)
        assertEquals(1, report.manualOdometerChangesAfterExportCount)
        assertEquals(odoChangeTs, report.latestKnownChangeTimestampMs)
    }

    // Cenário 8: Datas corrompidas / futuras / negativas ou preferências inválidas -> UNKNOWN
    @Test
    fun evaluate_corruptedFutureOrNegativeTimestamps_returnsUnknown() {
        val futureReport = BackupFreshnessEvaluator.evaluate(
            BackupFreshnessInput(
                lastPortableExportTimestampMs = baseNowMs + (2L * oneDayMs),
                lastPortableExportChangeSeq = 1L,
                coverage = fullCoverage(),
                nowMs = baseNowMs
            )
        )
        assertEquals(BackupFreshnessStatus.UNKNOWN, futureReport.status)

        val negativeReport = BackupFreshnessEvaluator.evaluate(
            BackupFreshnessInput(
                lastPortableExportTimestampMs = -100L,
                coverage = fullCoverage(),
                nowMs = baseNowMs
            )
        )
        assertEquals(BackupFreshnessStatus.UNKNOWN, negativeReport.status)

        val negativeSeqReport = BackupFreshnessEvaluator.evaluate(
            BackupFreshnessInput(
                lastPortableExportTimestampMs = baseNowMs - oneDayMs,
                lastPortableExportChangeSeq = -3L,
                coverage = fullCoverage(),
                nowMs = baseNowMs
            )
        )
        assertEquals(BackupFreshnessStatus.UNKNOWN, negativeSeqReport.status)

        val seqWithoutTimestampReport = BackupFreshnessEvaluator.evaluate(
            BackupFreshnessInput(
                lastPortableExportTimestampMs = 0L,
                lastPortableExportChangeSeq = 7L,
                coverage = fullCoverage(),
                nowMs = baseNowMs
            )
        )
        assertEquals(BackupFreshnessStatus.UNKNOWN, seqWithoutTimestampReport.status)
    }

    // Cenário 11: Preferência legada compartilhada sem registros separados -> UNKNOWN
    @Test
    fun evaluate_legacySharedTimestampOnly_returnsUnknown() {
        val legacyTs = baseNowMs - (2L * oneDayMs)
        val report = BackupFreshnessEvaluator.evaluate(
            BackupFreshnessInput(
                lastPortableExportTimestampMs = 0L,
                lastAutoBackupTimestampMs = 0L,
                legacyLastBackupTimestampMs = legacyTs,
                lastPortableExportChangeSeq = null,
                coverage = partialCoverage(),
                nowMs = baseNowMs
            )
        )

        assertEquals(BackupFreshnessStatus.UNKNOWN, report.status)
        assertTrue(report.reason.contains("legado", ignoreCase = true))
        assertNull(report.lastPortableExportTimestampMs)
    }

    // Cenário 12: Inconsistência de sequência no adx_tx_log (ex.: pós-restauração ou log truncado) -> UNKNOWN
    @Test
    fun evaluate_sequenceInconsistencyOrMissingBaseline_returnsUnknown() {
        val exportTs = baseNowMs - oneDayMs

        // Caso A: maxChangeSeq menor que o salvo na última exportação (típico pós-restauração)
        val resetSeqReport = BackupFreshnessEvaluator.evaluate(
            BackupFreshnessInput(
                lastPortableExportTimestampMs = exportTs,
                lastPortableExportChangeSeq = 20L,
                currentMaxChangeSeq = 0L,
                totalTxLogCount = 0,
                adxChangesAfterExportSeqCount = 0,
                coverage = fullCoverage(),
                nowMs = baseNowMs
            )
        )
        assertEquals(BackupFreshnessStatus.UNKNOWN, resetSeqReport.status)
        assertTrue(resetSeqReport.reason.contains("menor", ignoreCase = true))

        // Caso B: linha de base changeSeq ausente
        val missingSeqReport = BackupFreshnessEvaluator.evaluate(
            BackupFreshnessInput(
                lastPortableExportTimestampMs = exportTs,
                lastPortableExportChangeSeq = null,
                currentMaxChangeSeq = 5L,
                totalTxLogCount = 5,
                coverage = fullCoverage(),
                nowMs = baseNowMs
            )
        )
        assertEquals(BackupFreshnessStatus.UNKNOWN, missingSeqReport.status)

        // Caso C: cobertura temporal do log incompleta
        val temporalGapReport = BackupFreshnessEvaluator.evaluate(
            BackupFreshnessInput(
                lastPortableExportTimestampMs = exportTs,
                lastPortableExportChangeSeq = 5L,
                currentMaxChangeSeq = 5L,
                totalTxLogCount = 5,
                adxChangesAfterExportSeqCount = 0,
                coverage = fullCoverage().copy(txLogCoversExportMoment = false),
                nowMs = baseNowMs
            )
        )
        assertEquals(BackupFreshnessStatus.UNKNOWN, temporalGapReport.status)

        // Caso D: timestamp no log posterior à exportação sem avanço de changeSeq
        val tsWithoutSeqAdvance = BackupFreshnessEvaluator.evaluate(
            BackupFreshnessInput(
                lastPortableExportTimestampMs = exportTs,
                lastPortableExportChangeSeq = 5L,
                currentMaxChangeSeq = 5L,
                totalTxLogCount = 5,
                adxChangesAfterExportSeqCount = 0,
                latestAdxChangeTimestampMs = exportTs + (15L * 60L * 1000L),
                coverage = fullCoverage(),
                nowMs = baseNowMs
            )
        )
        assertEquals(BackupFreshnessStatus.UNKNOWN, tsWithoutSeqAdvance.status)
    }
}
