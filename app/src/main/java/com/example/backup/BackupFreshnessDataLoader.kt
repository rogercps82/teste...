package com.example.backup

import com.example.core.datastore.LocalBackupTrackerState
import com.example.core.datastore.PreferencesManager
import com.example.core.datastore.RestoreBaselineState
import com.example.database.dao.AdxDao
import com.example.database.dao.AdxTxLogSummary
import com.example.domain.model.BackupFreshnessEvaluator
import com.example.domain.model.BackupFreshnessInput
import com.example.domain.model.BackupFreshnessReport
import com.example.domain.model.BackupSourceCatalog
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
 * (incluindo o rastreador local de alterações do backup e a linha de base pós-restauração)
 * com consultas somente leitura (SELECT) do [AdxDao] sobre `adx_tx_log` para alimentar
 * o [BackupFreshnessEvaluator] a partir do catálogo único [BackupSourceCatalog].
 */
object BackupFreshnessDataLoader {

    private data class CoreBackupPrefsSnapshot(
        val portableExportTs: Long,
        val autoBackupTs: Long,
        val lastChangeSeq: Long?,
        val legacyLastBackupTs: Long,
        val manualOdometerTimestamps: List<Long>
    )

    private data class TrackerBackupPrefsSnapshot(
        val lastPortableLocalChangeSeq: Long?,
        val localTracker: LocalBackupTrackerState,
        val restoreBaseline: RestoreBaselineState
    )

    private data class BackupPrefsSnapshot(
        val core: CoreBackupPrefsSnapshot,
        val tracker: TrackerBackupPrefsSnapshot
    )

    fun observe(
        preferencesManager: PreferencesManager,
        adxDao: AdxDao?,
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
        nowProvider: () -> Long = { System.currentTimeMillis() },
        outdatedAfterDays: Int = BackupFreshnessEvaluator.DEFAULT_OUTDATED_AFTER_DAYS
    ): Flow<BackupFreshnessReport> {
        val corePrefsFlow: Flow<CoreBackupPrefsSnapshot> = combine(
            preferencesManager.lastPortableExportTimestamp,
            preferencesManager.lastAutoBackupTimestamp,
            preferencesManager.lastBackupChangeSeq,
            preferencesManager.lastBackupTimestamp,
            preferencesManager.manualOdometerHistory
        ) { portableTs, autoTs, lastSeq, legacyTs, odometerHistory ->
            CoreBackupPrefsSnapshot(
                portableExportTs = portableTs,
                autoBackupTs = autoTs,
                lastChangeSeq = lastSeq,
                legacyLastBackupTs = legacyTs,
                manualOdometerTimestamps = odometerHistory.map { it.timestamp }
            )
        }

        val trackerPrefsFlow: Flow<TrackerBackupPrefsSnapshot> = combine(
            preferencesManager.lastPortableLocalChangeSeq,
            preferencesManager.localBackupTrackerState,
            preferencesManager.restoreBaselineState
        ) { lastLocalSeq, localTracker, restoreBaseline ->
            TrackerBackupPrefsSnapshot(
                lastPortableLocalChangeSeq = lastLocalSeq,
                localTracker = localTracker,
                restoreBaseline = restoreBaseline
            )
        }

        val prefsFlow: Flow<BackupPrefsSnapshot> = combine(corePrefsFlow, trackerPrefsFlow) { core, tracker ->
            BackupPrefsSnapshot(core = core, tracker = tracker)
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
        val portableTs = prefs.core.portableExportTs
        val validPortableTs = portableTs.takeIf { it > 0L }
        val restoreBaseline = prefs.tracker.restoreBaseline
        val validRestoreTs = restoreBaseline.restoreTimestampMs?.takeIf { it > 0L }

        val isRestoreBaselineActive = validRestoreTs != null &&
            restoreBaseline.restoreAdxChangeSeq != null &&
            restoreBaseline.restoreAdxChangeSeq >= 0L &&
            (validPortableTs == null || validRestoreTs >= validPortableTs)

        val baselineTs = if (isRestoreBaselineActive) validRestoreTs else validPortableTs
        val baselineAdxSeq = if (isRestoreBaselineActive) {
            restoreBaseline.restoreAdxChangeSeq
        } else {
            prefs.core.lastChangeSeq
        }
        val baselineLocalSeq = if (isRestoreBaselineActive) {
            restoreBaseline.restoreLocalChangeSeq
        } else {
            prefs.tracker.lastPortableLocalChangeSeq
        }

        val adxAfterSeqCount = if (adxAvailable && baselineTs != null && baselineAdxSeq != null && baselineAdxSeq >= 0L) {
            runCatching { adxDao!!.countTxAfterSeqSync(baselineAdxSeq) }.getOrNull()
        } else {
            null
        }

        val adxAfterTsCount = if (adxAvailable && baselineTs != null) {
            runCatching { adxDao!!.countTxAfterTimestampSync(baselineTs) }.getOrNull()
        } else {
            null
        }

        val txLogCoversExportMoment = when {
            !adxAvailable -> false
            baselineTs == null -> true
            baselineAdxSeq == null -> false
            baselineAdxSeq == 0L -> true
            txSummary!!.totalCount == 0 -> false
            txSummary.minChangeSeq != null &&
                txSummary.minChangeSeq > baselineAdxSeq &&
                txSummary.earliestTimestampMs != null &&
                txSummary.earliestTimestampMs > baselineTs + BackupFreshnessEvaluator.CLOCK_SKEW_TOLERANCE_MS -> false
            else -> true
        }

        val localTracker = prefs.tracker.localTracker
        val localTrackerCoversExportMoment = when {
            baselineTs == null -> true
            baselineLocalSeq == null -> false
            baselineLocalSeq < 0L -> false
            localTracker.currentSeq < baselineLocalSeq -> false
            else -> true
        }

        val localChangesAfterBaseline = if (baselineTs != null && baselineLocalSeq != null &&
            baselineLocalSeq >= 0L && localTracker.currentSeq >= baselineLocalSeq
        ) {
            (localTracker.currentSeq - baselineLocalSeq).toInt()
        } else {
            null
        }

        val localNonOdometerAfterBaseline = if (localChangesAfterBaseline != null && baselineLocalSeq != null) {
            val odometerEventsAfterBaseline = localTracker.recentEvents.count {
                it.seq > baselineLocalSeq && it.source == BackupSourceCatalog.SOURCE_MANUAL_ODOMETER_HISTORY
            }
            (localChangesAfterBaseline - odometerEventsAfterBaseline).coerceAtLeast(0)
        } else {
            null
        }

        val coverage = BackupSourceCatalog.buildCoverage(
            adxTxLogAvailable = adxAvailable,
            localTrackerAvailable = true,
            manualOdometerHistoryAvailable = true,
            txLogCoversExportMoment = txLogCoversExportMoment,
            localTrackerCoversExportMoment = localTrackerCoversExportMoment
        )

        return BackupFreshnessEvaluator.evaluate(
            BackupFreshnessInput(
                lastPortableExportTimestampMs = validPortableTs,
                lastAutoBackupTimestampMs = prefs.core.autoBackupTs.takeIf { it != 0L },
                legacyLastBackupTimestampMs = prefs.core.legacyLastBackupTs.takeIf { it != 0L },
                lastPortableExportChangeSeq = prefs.core.lastChangeSeq,
                currentMaxChangeSeq = txSummary?.maxChangeSeq,
                currentMinChangeSeq = txSummary?.minChangeSeq,
                totalTxLogCount = txSummary?.totalCount ?: 0,
                adxChangesAfterExportSeqCount = adxAfterSeqCount,
                adxChangesAfterExportTimestampCount = adxAfterTsCount,
                latestAdxChangeTimestampMs = txSummary?.latestTimestampMs,
                earliestAdxChangeTimestampMs = txSummary?.earliestTimestampMs,
                manualOdometerChangeTimestampsMs = prefs.core.manualOdometerTimestamps,
                coverage = coverage,
                nowMs = nowMs,
                outdatedAfterDays = outdatedAfterDays,
                lastPortableLocalChangeSeq = prefs.tracker.lastPortableLocalChangeSeq,
                currentLocalChangeSeq = localTracker.currentSeq,
                latestLocalChangeTimestampMs = localTracker.lastChangeTimestampMs,
                latestLocalChangeSource = localTracker.lastSource,
                localChangesAfterBaselineCount = localChangesAfterBaseline,
                localNonOdometerChangesAfterBaselineCount = localNonOdometerAfterBaseline,
                lastRestoreTimestampMs = validRestoreTs,
                lastRestoreAdxChangeSeq = restoreBaseline.restoreAdxChangeSeq,
                lastRestoreLocalChangeSeq = restoreBaseline.restoreLocalChangeSeq
            )
        )
    }
}
