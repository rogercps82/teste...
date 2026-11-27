package com.example.backup

import com.example.core.datastore.PreferencesManager
import com.example.database.dao.AdxDao
import com.example.database.dao.AdxTxLogSummary
import com.example.domain.model.BackupFreshnessEvaluator
import com.example.domain.model.BackupFreshnessInput
import com.example.domain.model.BackupFreshnessReport
import com.example.domain.model.BackupMonitoringCoverage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * Carregador reativo 100% offline que combina metadados do [PreferencesManager]
 * com consultas somente leitura (SELECT) do [AdxDao] sobre `adx_tx_log` para alimentar
 * o [BackupFreshnessEvaluator].
 */
object BackupFreshnessDataLoader {

    private data class BackupPrefsSnapshot(
        val portableExportTs: Long,
        val autoBackupTs: Long,
        val lastChangeSeq: Long?,
        val legacyLastBackupTs: Long,
        val manualOdometerTimestamps: List<Long>
    )

    fun observe(
        preferencesManager: PreferencesManager,
        adxDao: AdxDao?,
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
        nowProvider: () -> Long = { System.currentTimeMillis() },
        outdatedAfterDays: Int = BackupFreshnessEvaluator.DEFAULT_OUTDATED_AFTER_DAYS
    ): Flow<BackupFreshnessReport> {
        val prefsFlow: Flow<BackupPrefsSnapshot> = combine(
            preferencesManager.lastPortableExportTimestamp,
            preferencesManager.lastAutoBackupTimestamp,
            preferencesManager.lastBackupChangeSeq,
            preferencesManager.lastBackupTimestamp,
            preferencesManager.manualOdometerHistory
        ) { portableTs, autoTs, lastSeq, legacyTs, odometerHistory ->
            BackupPrefsSnapshot(
                portableExportTs = portableTs,
                autoBackupTs = autoTs,
                lastChangeSeq = lastSeq,
                legacyLastBackupTs = legacyTs,
                manualOdometerTimestamps = odometerHistory.map { it.timestamp }
            )
        }

        val txSummaryFlow: Flow<AdxTxLogSummary?> = adxDao
            ?.observeTxLogSummary()
            ?.map<AdxTxLogSummary, AdxTxLogSummary?> { it }
            ?.catch { emit(null) }
            ?: flowOf(null)

        return combine(prefsFlow, txSummaryFlow) { prefs, txSummary ->
            evaluateSnapshot(
                prefs = prefs,
                txSummary = txSummary,
                adxDao = adxDao,
                nowMs = nowProvider(),
                outdatedAfterDays = outdatedAfterDays
            )
        }.flowOn(dispatcher)
    }

    private suspend fun evaluateSnapshot(
        prefs: BackupPrefsSnapshot,
        txSummary: AdxTxLogSummary?,
        adxDao: AdxDao?,
        nowMs: Long,
        outdatedAfterDays: Int
    ): BackupFreshnessReport {
        val adxAvailable = adxDao != null && txSummary != null
        val portableTs = prefs.portableExportTs
        val lastSeq = prefs.lastChangeSeq

        val adxAfterSeqCount = if (adxAvailable && portableTs > 0L && lastSeq != null && lastSeq >= 0L) {
            runCatching { adxDao!!.countTxAfterSeqSync(lastSeq) }.getOrNull()
        } else {
            null
        }

        val adxAfterTsCount = if (adxAvailable && portableTs > 0L) {
            runCatching { adxDao!!.countTxAfterTimestampSync(portableTs) }.getOrNull()
        } else {
            null
        }

        val txLogCoversExportMoment = when {
            !adxAvailable -> false
            lastSeq == null -> false
            lastSeq == 0L -> true
            txSummary!!.totalCount == 0 -> false
            txSummary.minChangeSeq != null &&
                txSummary.minChangeSeq > lastSeq &&
                txSummary.earliestTimestampMs != null &&
                txSummary.earliestTimestampMs > portableTs + BackupFreshnessEvaluator.CLOCK_SKEW_TOLERANCE_MS -> false
            else -> true
        }

        val coverage = BackupMonitoringCoverage(
            coveredSources = BackupFreshnessEvaluator.DEFAULT_MONITORED_SOURCES,
            uncoveredSources = BackupFreshnessEvaluator.DEFAULT_UNCOVERED_SOURCES,
            adxTxLogAvailable = adxAvailable,
            manualOdometerHistoryAvailable = true,
            txLogCoversExportMoment = txLogCoversExportMoment
        )

        return BackupFreshnessEvaluator.evaluate(
            BackupFreshnessInput(
                lastPortableExportTimestampMs = portableTs.takeIf { it != 0L },
                lastAutoBackupTimestampMs = prefs.autoBackupTs.takeIf { it != 0L },
                legacyLastBackupTimestampMs = prefs.legacyLastBackupTs.takeIf { it != 0L },
                lastPortableExportChangeSeq = lastSeq,
                currentMaxChangeSeq = txSummary?.maxChangeSeq,
                currentMinChangeSeq = txSummary?.minChangeSeq,
                totalTxLogCount = txSummary?.totalCount ?: 0,
                adxChangesAfterExportSeqCount = adxAfterSeqCount,
                adxChangesAfterExportTimestampCount = adxAfterTsCount,
                latestAdxChangeTimestampMs = txSummary?.latestTimestampMs,
                earliestAdxChangeTimestampMs = txSummary?.earliestTimestampMs,
                manualOdometerChangeTimestampsMs = prefs.manualOdometerTimestamps,
                coverage = coverage,
                nowMs = nowMs,
                outdatedAfterDays = outdatedAfterDays
            )
        )
    }
}
