package com.example.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.constants.AppConstants
import com.example.domain.model.BarAutonomyCalibrationEngine
import com.example.domain.model.BarAutonomySimulationRecord
import com.example.domain.model.ComponentThresholdConfig
import com.example.domain.model.MonitoredTelemetryComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import kotlin.math.abs

private val Context.dataStore by preferencesDataStore(name = AppConstants.DATASTORE_NAME)

data class TrackingSessionState(
    val isActive: Boolean = false,
    val startTimestamp: Long = 0L,
    val startOdometer: Double = 0.0,
    val sessionFuelCount: Int = 0,
    val sessionLiters: Double = 0.0
)

data class ManualOdometerChangeRecord(
    val id: String,
    val timestamp: Long,
    val previousKm: Double,
    val newKm: Double,
    val source: String
)

open class PreferencesManager(private val context: Context) {

    companion object {
        val KEY_LAST_BACKUP_TIMESTAMP = longPreferencesKey("key_last_backup_timestamp")
        val KEY_LAST_PORTABLE_EXPORT_TS = longPreferencesKey("key_last_portable_export_ts")
        val KEY_LAST_AUTO_BACKUP_TS = longPreferencesKey("key_last_auto_backup_ts")
        val KEY_LAST_BACKUP_CHANGE_SEQ = longPreferencesKey("key_last_backup_change_seq")
        val KEY_AUTO_BACKUP_ENABLED = booleanPreferencesKey("key_auto_backup_enabled")
        val KEY_THEME_MODE = stringPreferencesKey("key_theme_mode")
        val KEY_SYSTEM_METRICS_ENABLED = booleanPreferencesKey("key_system_metrics_enabled")
        val KEY_TELEMETRY_LIMITS_JSON = stringPreferencesKey("key_telemetry_limits_json")
        val KEY_ACKNOWLEDGED_ALERTS = stringSetPreferencesKey("key_acknowledged_telemetry_alerts")
        val KEY_SESSION_ACTIVE = booleanPreferencesKey("key_tracking_session_active")
        val KEY_SESSION_START_TS = longPreferencesKey("key_tracking_session_start_ts")
        val KEY_SESSION_START_KM = doublePreferencesKey("key_tracking_session_start_km")
        val KEY_SESSION_FUEL_COUNT = intPreferencesKey("key_tracking_session_fuel_count")
        val KEY_SESSION_LITERS = doublePreferencesKey("key_tracking_session_liters")
        val KEY_MAINTENANCE_ALERTS_ENABLED = booleanPreferencesKey("key_maintenance_alerts_enabled")
        val KEY_CONSUMPTION_ALERTS_ENABLED = booleanPreferencesKey("key_consumption_alerts_enabled")
        val KEY_COST_ALERTS_ENABLED = booleanPreferencesKey("key_cost_alerts_enabled")
        val KEY_VEHICLE_ACCENT_COLOR = stringPreferencesKey("key_vehicle_accent_color")
        val KEY_CARD_BORDER_ANIMATION_ENABLED = booleanPreferencesKey("key_card_border_animation_enabled")
        val KEY_ODOMETER_CHANGE_HISTORY_JSON = stringPreferencesKey("key_odometer_change_history_json")
        val KEY_HOME_ADDRESS = stringPreferencesKey("key_home_address")
        val KEY_CLOSED_DAYS = stringSetPreferencesKey("key_closed_days")
        val KEY_MANUAL_TOLL_ASSIGNMENTS = stringSetPreferencesKey("key_manual_toll_assignments")
        val KEY_BAR_SIMULATOR_HISTORY_JSON = stringPreferencesKey("key_bar_simulator_history_json")
        val KEY_BAR_SIMULATOR_LAST_BARS = intPreferencesKey("key_bar_simulator_last_bars")
        val KEY_BAR_SIMULATOR_LAST_FUEL = stringPreferencesKey("key_bar_simulator_last_fuel")
    }

    val vehicleAccentColor: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_VEHICLE_ACCENT_COLOR] ?: "ORANGE"
    }

    val cardBorderAnimationEnabled: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_CARD_BORDER_ANIMATION_ENABLED] ?: true
    }

    val lastBackupTimestamp: Flow<Long> = context.dataStore.data.map { preferences ->
        preferences[KEY_LAST_BACKUP_TIMESTAMP] ?: 0L
    }

    val lastPortableExportTimestamp: Flow<Long> = context.dataStore.data.map { preferences ->
        preferences[KEY_LAST_PORTABLE_EXPORT_TS] ?: 0L
    }

    val lastAutoBackupTimestamp: Flow<Long> = context.dataStore.data.map { preferences ->
        preferences[KEY_LAST_AUTO_BACKUP_TS] ?: 0L
    }

    val lastBackupChangeSeq: Flow<Long?> = context.dataStore.data.map { preferences ->
        preferences[KEY_LAST_BACKUP_CHANGE_SEQ]
    }

    val isAutoBackupEnabled: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_AUTO_BACKUP_ENABLED] ?: true
    }

    val isMaintenanceAlertsEnabled: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_MAINTENANCE_ALERTS_ENABLED] ?: true
    }

    val isConsumptionAlertsEnabled: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_CONSUMPTION_ALERTS_ENABLED] ?: true
    }

    val isCostAlertsEnabled: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_COST_ALERTS_ENABLED] ?: true
    }

    val trackingSession: Flow<TrackingSessionState> = context.dataStore.data.map { preferences ->
        TrackingSessionState(
            isActive = preferences[KEY_SESSION_ACTIVE] ?: false,
            startTimestamp = preferences[KEY_SESSION_START_TS] ?: 0L,
            startOdometer = preferences[KEY_SESSION_START_KM] ?: 0.0,
            sessionFuelCount = preferences[KEY_SESSION_FUEL_COUNT] ?: 0,
            sessionLiters = preferences[KEY_SESSION_LITERS] ?: 0.0
        )
    }

    val telemetryLimits: Flow<Map<String, ComponentThresholdConfig>> = context.dataStore.data.map { preferences ->
        parseLimitsJson(preferences[KEY_TELEMETRY_LIMITS_JSON])
    }

    val acknowledgedAlertKeys: Flow<Set<String>> = context.dataStore.data.map { preferences ->
        preferences[KEY_ACKNOWLEDGED_ALERTS] ?: emptySet()
    }

    val manualOdometerHistory: Flow<List<ManualOdometerChangeRecord>> = context.dataStore.data.map { preferences ->
        parseOdometerHistoryJson(preferences[KEY_ODOMETER_CHANGE_HISTORY_JSON])
    }

    val homeAddress: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_HOME_ADDRESS] ?: ""
    }

    val closedDays: Flow<Set<String>> = context.dataStore.data.map { preferences ->
        preferences[KEY_CLOSED_DAYS] ?: emptySet()
    }

    val manuallyAssignedTollIds: Flow<Set<Long>> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            (preferences[KEY_MANUAL_TOLL_ASSIGNMENTS] ?: emptySet())
                .mapNotNull { it.toLongOrNull() }
                .filter { it > 0L }
                .toSet()
        }

    open val barAutonomySimulations: Flow<List<BarAutonomySimulationRecord>> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            BarAutonomyCalibrationEngine.decodeRecordsFromJson(preferences[KEY_BAR_SIMULATOR_HISTORY_JSON])
        }

    open val barAutonomyLastSelection: Flow<Pair<Int?, String?>> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val bars = preferences[KEY_BAR_SIMULATOR_LAST_BARS]
            val fuel = preferences[KEY_BAR_SIMULATOR_LAST_FUEL]
            bars to fuel
        }

    data class BarAutonomyBackupSnapshot(
        val rawHistoryJson: String?,
        val records: List<BarAutonomySimulationRecord>,
        val lastBars: Int?,
        val lastFuel: String?
    )

    open suspend fun readBarAutonomySnapshotStrict(): BarAutonomyBackupSnapshot {
        val prefs = context.dataStore.data.first()
        val rawJson = prefs[KEY_BAR_SIMULATOR_HISTORY_JSON]
        val records = BarAutonomyCalibrationEngine.decodeRecordsFromJsonStrict(rawJson)
            .getOrElse { throw IllegalStateException("Erro ao ler histórico do simulador de 9 barras no DataStore: ${it.message}", it) }
        val bars = prefs[KEY_BAR_SIMULATOR_LAST_BARS]?.coerceIn(0, BarAutonomyCalibrationEngine.TOTAL_BARS)
        val fuel = prefs[KEY_BAR_SIMULATOR_LAST_FUEL]?.trim()?.takeIf { it.isNotEmpty() }
        return BarAutonomyBackupSnapshot(
            rawHistoryJson = rawJson,
            records = records,
            lastBars = bars,
            lastFuel = fuel
        )
    }

    open suspend fun saveBarAutonomySimulations(records: List<BarAutonomySimulationRecord>) {
        val encoded = BarAutonomyCalibrationEngine.encodeRecordsToJson(records)
        context.dataStore.edit { preferences ->
            preferences[KEY_BAR_SIMULATOR_HISTORY_JSON] = encoded
        }
    }

    open suspend fun saveBarAutonomyLastSelection(bars: Int, fuelName: String) {
        val safeBars = bars.coerceIn(0, BarAutonomyCalibrationEngine.TOTAL_BARS)
        val safeFuel = fuelName.trim()
        context.dataStore.edit { preferences ->
            preferences[KEY_BAR_SIMULATOR_LAST_BARS] = safeBars
            if (safeFuel.isNotEmpty()) {
                preferences[KEY_BAR_SIMULATOR_LAST_FUEL] = safeFuel
            }
        }
    }

    open suspend fun clearBarAutonomyLastSelection() {
        context.dataStore.edit { preferences ->
            preferences.remove(KEY_BAR_SIMULATOR_LAST_BARS)
            preferences.remove(KEY_BAR_SIMULATOR_LAST_FUEL)
        }
    }

    open suspend fun saveBarAutonomyLastFuelOnly(fuelName: String) {
        val safeFuel = fuelName.trim()
        context.dataStore.edit { preferences ->
            preferences.remove(KEY_BAR_SIMULATOR_LAST_BARS)
            if (safeFuel.isNotEmpty()) {
                preferences[KEY_BAR_SIMULATOR_LAST_FUEL] = safeFuel
            } else {
                preferences.remove(KEY_BAR_SIMULATOR_LAST_FUEL)
            }
        }
    }

    internal suspend fun writeRawBarAutonomyHistoryForTesting(rawJson: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_BAR_SIMULATOR_HISTORY_JSON] = rawJson
        }
    }

    open suspend fun clearBarAutonomySimulationsForTesting() {
        context.dataStore.edit { preferences ->
            preferences.remove(KEY_BAR_SIMULATOR_HISTORY_JSON)
            preferences.remove(KEY_BAR_SIMULATOR_LAST_BARS)
            preferences.remove(KEY_BAR_SIMULATOR_LAST_FUEL)
        }
    }

    open suspend fun getManuallyAssignedTollIdsSync(): Set<Long> {
        return try {
            manuallyAssignedTollIds.first()
        } catch (_: Exception) {
            emptySet()
        }
    }

    open suspend fun setTollManuallyAssigned(tollId: Long, isManual: Boolean): Boolean {
        if (tollId <= 0L) return false
        return try {
            val idStr = tollId.toString()
            context.dataStore.edit { preferences ->
                val current = preferences[KEY_MANUAL_TOLL_ASSIGNMENTS] ?: emptySet()
                if (isManual) {
                    if (idStr !in current) {
                        preferences[KEY_MANUAL_TOLL_ASSIGNMENTS] = current + idStr
                    }
                } else {
                    if (idStr in current) {
                        preferences[KEY_MANUAL_TOLL_ASSIGNMENTS] = current - idStr
                    }
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    open suspend fun removeManuallyAssignedTolls(tollIds: Collection<Long>): Boolean {
        if (tollIds.isEmpty()) return true
        return try {
            val idsToRemove = tollIds.filter { it > 0L }.map { it.toString() }.toSet()
            if (idsToRemove.isEmpty()) return true
            context.dataStore.edit { preferences ->
                val current = preferences[KEY_MANUAL_TOLL_ASSIGNMENTS] ?: emptySet()
                if (current.any { it in idsToRemove }) {
                    preferences[KEY_MANUAL_TOLL_ASSIGNMENTS] = current - idsToRemove
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun setHomeAddress(address: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_HOME_ADDRESS] = address.trim()
        }
    }

    suspend fun markDayClosed(dateString: String) {
        context.dataStore.edit { preferences ->
            val current = (preferences[KEY_CLOSED_DAYS] ?: emptySet()).toMutableSet()
            current.add(dateString)
            preferences[KEY_CLOSED_DAYS] = current
        }
    }

    suspend fun unmarkDayClosed(dateString: String) {
        context.dataStore.edit { preferences ->
            val current = (preferences[KEY_CLOSED_DAYS] ?: emptySet()).toMutableSet()
            current.remove(dateString)
            preferences[KEY_CLOSED_DAYS] = current
        }
    }

    suspend fun restoreTripPreferences(homeAddress: String, closedDays: Set<String>) {
        context.dataStore.edit { preferences ->
            preferences[KEY_HOME_ADDRESS] = homeAddress.trim()
            preferences[KEY_CLOSED_DAYS] = closedDays.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        }
    }

    open suspend fun restoreManualTollAssignments(tollIds: Set<Long>) {
        context.dataStore.edit { preferences ->
            preferences[KEY_MANUAL_TOLL_ASSIGNMENTS] = tollIds
                .filter { it > 0L }
                .map { it.toString() }
                .toSet()
        }
    }

    suspend fun setLastBackupTimestamp(timestamp: Long) {
        context.dataStore.edit { preferences ->
            preferences[KEY_LAST_BACKUP_TIMESTAMP] = timestamp
        }
    }

    /**
     * Atualiza exclusivamente o marco de exportação portátil externa (PORTABLE_SAF)
     * e a sequência de alterações do adx_tx_log capturada no momento da exportação.
     * Também sincroniza a chave legada para compatibilidade com leitores antigos.
     */
    open suspend fun recordPortableExportSuccess(timestamp: Long, changeSeq: Long) {
        if (timestamp <= 0L || changeSeq < 0L) return
        context.dataStore.edit { preferences ->
            preferences[KEY_LAST_PORTABLE_EXPORT_TS] = timestamp
            preferences[KEY_LAST_BACKUP_CHANGE_SEQ] = changeSeq
            preferences[KEY_LAST_BACKUP_TIMESTAMP] = timestamp
        }
    }

    /**
     * Atualiza exclusivamente o marco de backup automático/local interno.
     * Nunca altera KEY_LAST_PORTABLE_EXPORT_TS nem KEY_LAST_BACKUP_CHANGE_SEQ.
     */
    open suspend fun recordAutoBackupSuccess(timestamp: Long) {
        if (timestamp <= 0L) return
        context.dataStore.edit { preferences ->
            preferences[KEY_LAST_AUTO_BACKUP_TS] = timestamp
            preferences[KEY_LAST_BACKUP_TIMESTAMP] = timestamp
        }
    }

    internal suspend fun clearBackupFreshnessMetadataForTesting() {
        context.dataStore.edit { preferences ->
            preferences.remove(KEY_LAST_PORTABLE_EXPORT_TS)
            preferences.remove(KEY_LAST_AUTO_BACKUP_TS)
            preferences.remove(KEY_LAST_BACKUP_CHANGE_SEQ)
            preferences.remove(KEY_LAST_BACKUP_TIMESTAMP)
            preferences.remove(KEY_ODOMETER_CHANGE_HISTORY_JSON)
        }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_AUTO_BACKUP_ENABLED] = enabled
        }
    }

    suspend fun setMaintenanceAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_MAINTENANCE_ALERTS_ENABLED] = enabled
        }
    }

    suspend fun setConsumptionAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_CONSUMPTION_ALERTS_ENABLED] = enabled
        }
    }

    suspend fun setCostAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_COST_ALERTS_ENABLED] = enabled
        }
    }

    suspend fun setVehicleAccentColor(colorId: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_VEHICLE_ACCENT_COLOR] = colorId
        }
    }

    suspend fun setCardBorderAnimationEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_CARD_BORDER_ANIMATION_ENABLED] = enabled
        }
    }

    suspend fun startTrackingSession(startOdometer: Double, startTimestamp: Long = System.currentTimeMillis()): Boolean {
        var started = false
        context.dataStore.edit { preferences ->
            val alreadyActive = preferences[KEY_SESSION_ACTIVE] ?: false
            if (!alreadyActive) {
                preferences[KEY_SESSION_ACTIVE] = true
                preferences[KEY_SESSION_START_TS] = startTimestamp
                preferences[KEY_SESSION_START_KM] = startOdometer
                preferences[KEY_SESSION_FUEL_COUNT] = 0
                preferences[KEY_SESSION_LITERS] = 0.0
                started = true
            }
        }
        return started
    }

    suspend fun recordFuelInActiveSession(liters: Double) {
        if (liters <= 0.0 || !liters.isFinite()) return
        context.dataStore.edit { preferences ->
            if (preferences[KEY_SESSION_ACTIVE] == true) {
                val currentCount = preferences[KEY_SESSION_FUEL_COUNT] ?: 0
                val currentLiters = preferences[KEY_SESSION_LITERS] ?: 0.0
                preferences[KEY_SESSION_FUEL_COUNT] = currentCount + 1
                preferences[KEY_SESSION_LITERS] = currentLiters + liters
            }
        }
    }

    suspend fun finalizeTrackingSession(): TrackingSessionState? {
        var finalized: TrackingSessionState? = null
        context.dataStore.edit { preferences ->
            val active = preferences[KEY_SESSION_ACTIVE] ?: false
            val count = preferences[KEY_SESSION_FUEL_COUNT] ?: 0
            val liters = preferences[KEY_SESSION_LITERS] ?: 0.0
            if (active && count > 0 && liters > 0.0) {
                finalized = TrackingSessionState(
                    isActive = true,
                    startTimestamp = preferences[KEY_SESSION_START_TS] ?: 0L,
                    startOdometer = preferences[KEY_SESSION_START_KM] ?: 0.0,
                    sessionFuelCount = count,
                    sessionLiters = liters
                )
                preferences[KEY_SESSION_ACTIVE] = false
                preferences[KEY_SESSION_START_TS] = 0L
                preferences[KEY_SESSION_START_KM] = 0.0
                preferences[KEY_SESSION_FUEL_COUNT] = 0
                preferences[KEY_SESSION_LITERS] = 0.0
            }
        }
        return finalized
    }

    suspend fun cancelTrackingSession() {
        context.dataStore.edit { preferences ->
            preferences[KEY_SESSION_ACTIVE] = false
            preferences[KEY_SESSION_START_TS] = 0L
            preferences[KEY_SESSION_START_KM] = 0.0
            preferences[KEY_SESSION_FUEL_COUNT] = 0
            preferences[KEY_SESSION_LITERS] = 0.0
        }
    }

    suspend fun saveComponentLimit(config: ComponentThresholdConfig) {
        context.dataStore.edit { preferences ->
            val current = parseLimitsJson(preferences[KEY_TELEMETRY_LIMITS_JSON]).toMutableMap()
            if (config.hasAnyLimit()) {
                current[config.componentId] = config
            } else {
                current.remove(config.componentId)
            }
            preferences[KEY_TELEMETRY_LIMITS_JSON] = encodeLimitsJson(current)
        }
    }

    suspend fun clearComponentLimit(componentId: String) {
        context.dataStore.edit { preferences ->
            val current = parseLimitsJson(preferences[KEY_TELEMETRY_LIMITS_JSON]).toMutableMap()
            current.remove(componentId)
            preferences[KEY_TELEMETRY_LIMITS_JSON] = encodeLimitsJson(current)
        }
    }

    suspend fun saveAllLimits(limits: Map<String, ComponentThresholdConfig>) {
        context.dataStore.edit { preferences ->
            val filtered = limits.filterValues { it.hasAnyLimit() }
            preferences[KEY_TELEMETRY_LIMITS_JSON] = encodeLimitsJson(filtered)
        }
    }

    suspend fun acknowledgeAlert(alertKey: String) {
        context.dataStore.edit { preferences ->
            val current = (preferences[KEY_ACKNOWLEDGED_ALERTS] ?: emptySet()).toMutableSet()
            current.add(alertKey)
            // Mantém conjunto enxuto para dispositivos de 2 GB de RAM
            val trimmed = if (current.size > 200) {
                current.toList().takeLast(200).toSet()
            } else {
                current
            }
            preferences[KEY_ACKNOWLEDGED_ALERTS] = trimmed
        }
    }

    suspend fun acknowledgeAllAlerts(alertKeys: Collection<String>) {
        if (alertKeys.isEmpty()) return
        context.dataStore.edit { preferences ->
            val current = (preferences[KEY_ACKNOWLEDGED_ALERTS] ?: emptySet()).toMutableSet()
            current.addAll(alertKeys)
            val trimmed = if (current.size > 200) {
                current.toList().takeLast(200).toSet()
            } else {
                current
            }
            preferences[KEY_ACKNOWLEDGED_ALERTS] = trimmed
        }
    }

    fun exportLimitsToJsonObject(limits: Map<String, ComponentThresholdConfig>): JSONObject {
        val root = JSONObject()
        limits.forEach { (componentId, cfg) ->
            if (cfg.hasAnyLimit()) {
                val obj = JSONObject().apply {
                    put("componentId", cfg.componentId)
                    put("unit", cfg.unit)
                    cfg.criticalMin?.let { put("criticalMin", it) }
                    cfg.attentionMin?.let { put("attentionMin", it) }
                    cfg.attentionMax?.let { put("attentionMax", it) }
                    cfg.criticalMax?.let { put("criticalMax", it) }
                }
                root.put(componentId, obj)
            }
        }
        return root
    }

    fun parseLimitsFromJsonObject(root: JSONObject?): Map<String, ComponentThresholdConfig> {
        if (root == null) return emptyMap()
        val result = linkedMapOf<String, ComponentThresholdConfig>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val obj = root.optJSONObject(key) ?: continue
            val defaultUnit = MonitoredTelemetryComponent.fromComponentId(key)?.defaultUnit ?: ""
            val unit = obj.optString("unit", defaultUnit).ifBlank { defaultUnit }
            val cfg = ComponentThresholdConfig(
                componentId = obj.optString("componentId", key),
                unit = unit,
                criticalMin = if (!obj.isNull("criticalMin")) obj.optDouble("criticalMin") else null,
                attentionMin = if (!obj.isNull("attentionMin")) obj.optDouble("attentionMin") else null,
                attentionMax = if (!obj.isNull("attentionMax")) obj.optDouble("attentionMax") else null,
                criticalMax = if (!obj.isNull("criticalMax")) obj.optDouble("criticalMax") else null
            )
            if (cfg.hasAnyLimit()) {
                result[cfg.componentId] = cfg
            }
        }
        return result
    }

    suspend fun recordManualOdometerChange(
        previousKm: Double,
        newKm: Double,
        source: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        if (!previousKm.isFinite() || !newKm.isFinite() || abs(newKm - previousKm) <= 0.001) return
        context.dataStore.edit { preferences ->
            val current = parseOdometerHistoryJson(preferences[KEY_ODOMETER_CHANGE_HISTORY_JSON]).toMutableList()
            val entry = ManualOdometerChangeRecord(
                id = "odo_${timestamp}_${current.size}",
                timestamp = timestamp,
                previousKm = previousKm,
                newKm = newKm,
                source = source
            )
            current.add(entry)
            val trimmed = if (current.size > 100) current.takeLast(100) else current
            preferences[KEY_ODOMETER_CHANGE_HISTORY_JSON] = encodeOdometerHistoryJson(trimmed)
        }
    }

    private fun parseOdometerHistoryJson(raw: String?): List<ManualOdometerChangeRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<ManualOdometerChangeRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "")
                val ts = obj.optLong("timestamp", 0L)
                val prevKm = obj.optDouble("previousKm", Double.NaN)
                val newKm = obj.optDouble("newKm", Double.NaN)
                val source = obj.optString("source", "COCKPIT")
                if (id.isNotBlank() && ts > 0L && prevKm.isFinite() && newKm.isFinite()) {
                    list.add(
                        ManualOdometerChangeRecord(
                            id = id,
                            timestamp = ts,
                            previousKm = prevKm,
                            newKm = newKm,
                            source = source
                        )
                    )
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeOdometerHistoryJson(records: List<ManualOdometerChangeRecord>): String {
        val arr = JSONArray()
        records.forEach { rec ->
            arr.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("timestamp", rec.timestamp)
                    put("previousKm", rec.previousKm)
                    put("newKm", rec.newKm)
                    put("source", rec.source)
                }
            )
        }
        return arr.toString()
    }

    private fun parseLimitsJson(raw: String?): Map<String, ComponentThresholdConfig> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            parseLimitsFromJsonObject(JSONObject(raw))
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun encodeLimitsJson(limits: Map<String, ComponentThresholdConfig>): String {
        return exportLimitsToJsonObject(limits).toString()
    }
}
