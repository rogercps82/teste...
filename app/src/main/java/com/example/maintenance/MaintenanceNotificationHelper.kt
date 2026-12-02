package com.example.maintenance

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.constants.AppConstants
import com.example.core.datastore.PreferencesManager
import com.example.data.mapper.VehicleMapper
import com.example.database.AutovexDatabase
import com.example.database.entity.AlertRecordEntity
import com.example.domain.model.AlertCategory
import com.example.domain.model.AlertEvaluationCandidate
import com.example.domain.model.AutovexIntelligenceEngine
import com.example.domain.model.BackupSourceCatalog
import com.example.domain.model.MaintenanceDueStatus
import com.example.domain.model.MaintenanceDomainUtils
import com.example.domain.model.MaintenancePlanStatusSnapshot
import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs

object MaintenanceNotificationHelper {

    private val syncMutex = Mutex()

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannelExists(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val existing = manager.getNotificationChannel(AppConstants.MAINTENANCE_CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                AppConstants.MAINTENANCE_CHANNEL_ID,
                "Alertas Offline AUTOVEX",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alertas offline de manutenção preventiva, consumo e custos"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun buildNotificationContent(snapshot: MaintenancePlanStatusSnapshot): Pair<String, String> {
        val title = when (snapshot.status) {
            MaintenanceDueStatus.OVERDUE -> "Manutenção Vencida: ${snapshot.plan.name}"
            MaintenanceDueStatus.UPCOMING -> "Manutenção Próxima: ${snapshot.plan.name}"
            else -> "AUTOVEX: ${snapshot.plan.name}"
        }
        val parts = mutableListOf<String>()
        snapshot.kmRemaining?.let { kmRem ->
            if (kmRem <= 0.0) {
                parts.add("KM vencida (${String.format("%.0f", -kmRem)} km além)")
            } else {
                parts.add("Faltam ${String.format("%.0f", kmRem)} km")
            }
        }
        snapshot.daysRemaining?.let { daysRem ->
            when {
                daysRem < 0 -> parts.add("Data vencida há ${-daysRem} dia(s)")
                daysRem == 0 -> parts.add("Vence hoje")
                else -> parts.add("Faltam $daysRem dia(s)")
            }
        }
        val body = if (parts.isNotEmpty()) {
            parts.joinToString(" • ")
        } else {
            snapshot.status.label
        }
        return title to body
    }

    const val AUTO_NORMALIZED_RECOMMENDATION =
        "Situação normalizada automaticamente nos ciclos mais recentes."

    suspend fun syncAlertRecords(
        database: AutovexDatabase,
        nowMillis: Long = System.currentTimeMillis(),
        preferencesManager: PreferencesManager? = null
    ): List<AlertRecordEntity> = syncAlertRecordsWithCandidates(database, nowMillis, preferencesManager).first

    private suspend fun syncAlertRecordsWithCandidates(
        database: AutovexDatabase,
        nowMillis: Long,
        preferencesManager: PreferencesManager? = null
    ): Pair<List<AlertRecordEntity>, Map<String, AlertEvaluationCandidate>> = syncMutex.withLock {
        var didCreateAlert = false
        var didUpdateAlert = false
        val result = database.withTransaction {
            val vehicleEntity = database.vehicleDao().getVehicle()
                ?: return@withTransaction emptyList<AlertRecordEntity>() to emptyMap()
            val vehicle = VehicleMapper.toDomain(vehicleEntity)
            val plans = database.maintenancePlanDao().getAllListSync()
            val fuelEntries = database.fuelDao().getAllEntriesListSync()
            val maintenanceEntries = database.maintenanceDao().getAllListSync()
            val financialEntries = database.financialDao().getAllListSync()

            val candidates = AutovexIntelligenceEngine.evaluateSmartAlerts(
                vehicle = vehicle,
                plans = plans,
                fuelEntries = fuelEntries,
                maintenanceEntries = maintenanceEntries,
                financialEntries = financialEntries,
                nowMs = nowMillis
            )

            val alertDao = database.alertDao()
            val existingByKey = alertDao.getAllListSync().associateBy { it.alertKey }
            val activeCandidateKeys = candidates.map { it.alertKey }.toSet()

            for (candidate in candidates) {
                val encodedDescription = com.example.features.alerts.AlertMetadataCodec.encodeDescription(
                    description = candidate.description,
                    observedValue = candidate.observedValue,
                    referenceValue = candidate.referenceValue,
                    differencePercent = candidate.differencePercent,
                    relatedFuel = candidate.relatedFuel,
                    relatedKm = candidate.relatedKm,
                    analyzedPeriod = candidate.analyzedPeriod,
                    targetModuleRoute = candidate.targetModuleRoute
                )

                val existing = existingByKey[candidate.alertKey]
                if (existing == null) {
                    alertDao.insert(
                        AlertRecordEntity(
                            vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                            alertKey = candidate.alertKey,
                            category = candidate.category.id,
                            severity = candidate.severity.id,
                            title = candidate.title,
                            description = encodedDescription,
                            recommendation = candidate.recommendation,
                            isResolved = false,
                            createdAt = nowMillis,
                            resolvedAt = null,
                            lastNotifiedAt = null
                        )
                    )
                    didCreateAlert = true
                } else if (existing.isResolved && existing.recommendation.startsWith(AUTO_NORMALIZED_RECOMMENDATION)) {
                    // Reincidência de condição previamente auto-normalizada: reabre o alerta preservando o histórico
                    alertDao.update(
                        existing.copy(
                            severity = candidate.severity.id,
                            title = candidate.title,
                            description = encodedDescription,
                            recommendation = candidate.recommendation,
                            isResolved = false,
                            resolvedAt = null,
                            createdAt = nowMillis,
                            lastNotifiedAt = null
                        )
                    )
                    didUpdateAlert = true
                } else if (
                    existing.description != encodedDescription ||
                    existing.severity != candidate.severity.id ||
                    existing.title != candidate.title
                ) {
                    alertDao.update(
                        existing.copy(
                            severity = candidate.severity.id,
                            title = candidate.title,
                            description = encodedDescription,
                            recommendation = candidate.recommendation
                        )
                    )
                    didUpdateAlert = true
                }
            }

            // Auto-encerra alertas de manutenção, autonomia, consumo ou custos que deixaram de existir após correção/normalização
            existingByKey.values.forEach { existing ->
                if (!existing.isResolved &&
                    (existing.category == AlertCategory.MAINTENANCE.id ||
                        existing.category == AlertCategory.AUTONOMY.id ||
                        existing.category == AlertCategory.CONSUMPTION.id ||
                        existing.category == AlertCategory.COST.id) &&
                    !activeCandidateKeys.contains(existing.alertKey)
                ) {
                    alertDao.update(
                        existing.copy(
                            isResolved = true,
                            resolvedAt = nowMillis,
                            recommendation = AUTO_NORMALIZED_RECOMMENDATION
                        )
                    )
                    didUpdateAlert = true
                }
            }

            alertDao.getAllListSync() to candidates.associateBy { it.alertKey }
        }
        if (didCreateAlert || didUpdateAlert) {
            runCatching {
                preferencesManager?.recordLocalBackupChange(
                    source = BackupSourceCatalog.SOURCE_ALERT_RECORDS,
                    operation = if (didCreateAlert) BackupSourceCatalog.OP_CREATE else BackupSourceCatalog.OP_UPDATE,
                    timestampMs = nowMillis
                )
            }
        }
        result
    }

    suspend fun evaluateAndNotify(
        context: Context,
        database: AutovexDatabase,
        nowMillis: Long = System.currentTimeMillis(),
        preferencesManager: PreferencesManager? = null,
        dispatcher: (notificationId: Int, title: String, body: String, snapshot: MaintenancePlanStatusSnapshot) -> Boolean =
            { id, title, body, _ -> showSystemNotification(context, id, title, body) },
        smartDispatcher: (notificationId: Int, title: String, body: String, candidate: AlertEvaluationCandidate) -> Boolean =
            { id, title, body, _ -> showSystemNotification(context, id, title, body) }
    ): Int {
        val vehicle = database.vehicleDao().getVehicle() ?: return 0
        val plans = database.maintenancePlanDao().getAllListSync()

        val maintEnabled = preferencesManager?.isMaintenanceAlertsEnabled?.first() ?: true
        val consumptionEnabled = preferencesManager?.isConsumptionAlertsEnabled?.first() ?: true
        val costEnabled = preferencesManager?.isCostAlertsEnabled?.first() ?: true

        var dispatchedCount = 0

        // 1. Notificações de manutenção preventiva com controle anti-duplicação por chave de status/prazo
        if (maintEnabled && plans.isNotEmpty()) {
            for (plan in plans) {
                val snapshot = MaintenanceDomainUtils.evaluatePlanStatus(
                    plan = plan,
                    currentVehicleKm = vehicle.currentOdometer,
                    nowMillis = nowMillis
                )
                val needsAlert = snapshot.status == MaintenanceDueStatus.UPCOMING ||
                    snapshot.status == MaintenanceDueStatus.OVERDUE
                if (!needsAlert) continue

                val alertKey = MaintenanceDomainUtils.buildAlertKey(snapshot)
                if (plan.lastNotifiedAlertKey == alertKey) {
                    continue
                }

                val (title, body) = buildNotificationContent(snapshot)
                val notificationId = 20_000 + plan.id.toInt()
                val sent = dispatcher(notificationId, title, body, snapshot)
                if (sent) {
                    database.maintenancePlanDao().updateLastNotifiedAlertKey(plan.id, alertKey)
                    runCatching {
                        preferencesManager?.recordLocalBackupChange(
                            source = BackupSourceCatalog.SOURCE_MAINTENANCE_PLAN_NOTIFICATIONS,
                            operation = BackupSourceCatalog.OP_UPDATE,
                            timestampMs = nowMillis
                        )
                    }
                    dispatchedCount++
                }
            }
        }

        // 2. Sincroniza Central Unificada de Alertas e dispara notificações offline de Consumo / Custo sem duplicar
        val (syncedAlerts, candidatesByKey) = syncAlertRecordsWithCandidates(database, nowMillis, preferencesManager)

        syncedAlerts.forEach { alert ->
            if (alert.isResolved || alert.lastNotifiedAt != null) return@forEach
            val candidate = candidatesByKey[alert.alertKey] ?: return@forEach
            val categoryEnabled = when (candidate.category) {
                AlertCategory.CONSUMPTION -> consumptionEnabled
                AlertCategory.COST -> costEnabled
                AlertCategory.MAINTENANCE, AlertCategory.AUTONOMY -> false // manutenção tratada acima; autonomia apenas na Central
            }
            if (!categoryEnabled) return@forEach

            val notificationId = 30_000 + abs(alert.alertKey.hashCode() % 10_000)
            val sent = smartDispatcher(notificationId, alert.title, alert.description, candidate)
            if (sent) {
                database.alertDao().updateLastNotifiedAt(alert.alertKey, nowMillis)
                runCatching {
                    preferencesManager?.recordLocalBackupChange(
                        source = BackupSourceCatalog.SOURCE_ALERT_RECORDS,
                        operation = BackupSourceCatalog.OP_UPDATE,
                        timestampMs = nowMillis
                    )
                }
                dispatchedCount++
            }
        }

        return dispatchedCount
    }

    fun showSystemNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannelExists(context)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, AppConstants.MAINTENANCE_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
