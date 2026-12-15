package com.example.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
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
import com.example.domain.model.BackupSourceCatalog
import com.example.domain.model.BarAutonomyCalibrationEngine
import com.example.domain.model.BarAutonomySimulationRecord
import com.example.domain.model.ComponentThresholdConfig
import com.example.domain.model.MonitoredTelemetryComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate
import kotlin.math.abs

private val Context.dataStore by preferencesDataStore(name = AppConstants.DATASTORE_NAME)

data class LocalBackupChangeRecord(
    val seq: Long,
    val source: String,
    val operation: String,
    val timestampMs: Long
)

data class LocalBackupTrackerState(
    val currentSeq: Long = 0L,
    val lastChangeTimestampMs: Long? = null,
    val lastSource: String? = null,
    val lastOperation: String? = null,
    val recentEvents: List<LocalBackupChangeRecord> = emptyList()
)

data class RestoreBaselineState(
    val restoreTimestampMs: Long? = null,
    val restoreAdxChangeSeq: Long? = null,
    val restoreLocalChangeSeq: Long? = null
)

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

data class CompletedTripGpsRoutePoint(
    val latitude: Double,
    val longitude: Double,
    val timestampMs: Long,
    val hasGapBefore: Boolean = false
)

data class CompletedTripGpsRoute(
    val tripId: Long,
    val completedAtMs: Long,
    val routePoints: List<CompletedTripGpsRoutePoint>
)

data class TripFuelLevelReference(
    val bars: Int,
    val fuelName: String?,
    val odometerKm: Double?,
    val timestampMs: Long
)

open class PreferencesManager(private val context: Context) {

    /** Snapshot imutável para compensar falhas em restaurações coordenadas com o Room. */
    suspend fun captureRestorePreferencesSnapshot(): Preferences = context.dataStore.data.first()

    suspend fun restoreRestorePreferencesSnapshot(snapshot: Preferences) {
        context.dataStore.updateData { snapshot }
    }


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
        // Referência manual do nível real do tanque, separada da calibração do simulador.
        val KEY_TRIP_FUEL_REFERENCE_BARS = intPreferencesKey("key_trip_fuel_reference_bars")
        val KEY_TRIP_FUEL_REFERENCE_FUEL = stringPreferencesKey("key_trip_fuel_reference_fuel")
        val KEY_TRIP_FUEL_REFERENCE_ODOMETER = doublePreferencesKey("key_trip_fuel_reference_odometer")
        val KEY_TRIP_FUEL_REFERENCE_TIMESTAMP = longPreferencesKey("key_trip_fuel_reference_timestamp")
        // Rastreador local de alterações do backup (independente do ADX 1.0 FINANCIAL_CORE)
        val KEY_LOCAL_BACKUP_CHANGE_SEQ = longPreferencesKey("key_local_backup_change_seq")
        val KEY_LOCAL_BACKUP_LAST_CHANGE_TS = longPreferencesKey("key_local_backup_last_change_ts")
        val KEY_LOCAL_BACKUP_LAST_SOURCE = stringPreferencesKey("key_local_backup_last_source")
        val KEY_LOCAL_BACKUP_LAST_OP = stringPreferencesKey("key_local_backup_last_op")
        val KEY_LOCAL_BACKUP_EVENT_LOG_JSON = stringPreferencesKey("key_local_backup_event_log_json")
        val KEY_LAST_PORTABLE_LOCAL_CHANGE_SEQ = longPreferencesKey("key_last_portable_local_change_seq")
        val KEY_LAST_RESTORE_TIMESTAMP = longPreferencesKey("key_last_restore_timestamp")
        val KEY_LAST_RESTORE_ADX_SEQ = longPreferencesKey("key_last_restore_adx_seq")
        val KEY_LAST_RESTORE_LOCAL_CHANGE_SEQ = longPreferencesKey("key_last_restore_local_change_seq")
        val KEY_ACTIVE_TRIP_GPS_STATE_JSON = stringPreferencesKey("key_active_trip_gps_state_json")
        val KEY_OBD_LAST_DEVICE_NAME = stringPreferencesKey("key_obd_last_device_name")
        val KEY_OBD_LAST_DEVICE_ADDRESS = stringPreferencesKey("key_obd_last_device_address")
        val KEY_PRETRIP_CHECKLIST_JSON = stringPreferencesKey("key_pretrip_checklist_json")
        val KEY_COMPLETED_TRIP_GPS_ROUTES_JSON = stringPreferencesKey("key_completed_trip_gps_routes_json")
        private const val MAX_LOCAL_BACKUP_LOG_EVENTS = 100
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

    val lastPortableLocalChangeSeq: Flow<Long?> = context.dataStore.data.map { preferences ->
        preferences[KEY_LAST_PORTABLE_LOCAL_CHANGE_SEQ]
    }

    val localBackupTrackerState: Flow<LocalBackupTrackerState> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            LocalBackupTrackerState(
                currentSeq = preferences[KEY_LOCAL_BACKUP_CHANGE_SEQ] ?: 0L,
                lastChangeTimestampMs = preferences[KEY_LOCAL_BACKUP_LAST_CHANGE_TS],
                lastSource = preferences[KEY_LOCAL_BACKUP_LAST_SOURCE],
                lastOperation = preferences[KEY_LOCAL_BACKUP_LAST_OP],
                recentEvents = parseLocalBackupEventsJson(preferences[KEY_LOCAL_BACKUP_EVENT_LOG_JSON])
            )
        }

    val restoreBaselineState: Flow<RestoreBaselineState> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            RestoreBaselineState(
                restoreTimestampMs = preferences[KEY_LAST_RESTORE_TIMESTAMP],
                restoreAdxChangeSeq = preferences[KEY_LAST_RESTORE_ADX_SEQ],
                restoreLocalChangeSeq = preferences[KEY_LAST_RESTORE_LOCAL_CHANGE_SEQ]
            )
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
    }.distinctUntilChanged()

    val acknowledgedAlertKeys: Flow<Set<String>> = context.dataStore.data.map { preferences ->
        preferences[KEY_ACKNOWLEDGED_ALERTS] ?: emptySet()
    }.distinctUntilChanged()

    val manualOdometerHistory: Flow<List<ManualOdometerChangeRecord>> = context.dataStore.data.map { preferences ->
        parseOdometerHistoryJson(preferences[KEY_ODOMETER_CHANGE_HISTORY_JSON])
    }.distinctUntilChanged()

    val homeAddress: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_HOME_ADDRESS] ?: ""
    }.distinctUntilChanged()

    val closedDays: Flow<Set<String>> = context.dataStore.data.map { preferences ->
        preferences[KEY_CLOSED_DAYS] ?: emptySet()
    }.distinctUntilChanged()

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
        .distinctUntilChanged()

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
        .distinctUntilChanged()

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
        .distinctUntilChanged()

    /** Checklist persists across screen recreation, but its marks are scoped to the local calendar day. */
    val preTripChecklist: Flow<Set<String>> = context.dataStore.data
        .map { preferences ->
            val raw = preferences[KEY_PRETRIP_CHECKLIST_JSON] ?: return@map emptySet()
            runCatching {
                val root = JSONObject(raw)
                if (root.optString("date") != LocalDate.now().toString()) return@runCatching emptySet()
                val items = root.optJSONArray("checked") ?: return@runCatching emptySet()
                buildSet { for (index in 0 until items.length()) items.optString(index).takeIf { it.isNotBlank() }?.let(::add) }
            }.getOrDefault(emptySet())
        }
        .distinctUntilChanged()

    open suspend fun savePreTripChecklist(checkedIds: Set<String>, timestampMs: Long = System.currentTimeMillis()) {
        val allowed = setOf("TIRES", "LIGHTS", "BRAKES", "FLUIDS", "WIPERS", "SAFETY", "BATTERY")
        val safeIds = checkedIds.intersect(allowed)
        context.dataStore.edit { preferences ->
            val items = JSONArray().apply { safeIds.sorted().forEach { put(it) } }
            preferences[KEY_PRETRIP_CHECKLIST_JSON] = JSONObject()
                .put("schemaVersion", 1)
                .put("date", LocalDate.now().toString())
                .put("checked", items)
                .toString()
            preferences.appendLocalBackupChangeLocked(
                source = "PRETRIP_CHECKLIST",
                operation = BackupSourceCatalog.OP_UPDATE,
                timestampMs = timestampMs
            )
        }
    }

    open suspend fun resetPreTripChecklist(timestampMs: Long = System.currentTimeMillis()) {
        savePreTripChecklist(emptySet(), timestampMs)
    }

    /** Raw, versioned checklist snapshot for PORTABLE_SAF export. */
    suspend fun exportPreTripChecklistJson(): String? =
        context.dataStore.data.first()[KEY_PRETRIP_CHECKLIST_JSON]

    /** Restores only a validated checklist snapshot; null clears it for legacy backups. */
    open suspend fun restorePreTripChecklistJson(raw: String?) {
        val validated = raw?.let { value ->
            runCatching {
                val root = JSONObject(value)
                require(root.optInt("schemaVersion", 0) == 1)
                val date = root.optString("date")
                require(runCatching { LocalDate.parse(date) }.isSuccess)
                val items = root.optJSONArray("checked") ?: JSONArray()
                val allowed = setOf("TIRES", "LIGHTS", "BRAKES", "FLUIDS", "WIPERS", "SAFETY", "BATTERY")
                val safeItems = JSONArray()
                for (index in 0 until items.length()) {
                    val id = items.optString(index)
                    if (id in allowed) safeItems.put(id)
                }
                JSONObject().put("schemaVersion", 1).put("date", date).put("checked", safeItems).toString()
            }.getOrNull()
        }
        context.dataStore.edit { preferences ->
            if (validated == null) preferences.remove(KEY_PRETRIP_CHECKLIST_JSON)
            else preferences[KEY_PRETRIP_CHECKLIST_JSON] = validated
        }
    }

    /** Read-only, validated archive exposed to the trip UI; storage and PORTABLE_SAF format stay unchanged. */
    val completedTripGpsRoutes: Flow<List<CompletedTripGpsRoute>> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            runCatching {
                val root = JSONObject(preferences[KEY_COMPLETED_TRIP_GPS_ROUTES_JSON] ?: return@runCatching emptyList())
                if (root.optInt("schemaVersion", 0) != 1) return@runCatching emptyList()
                val source = root.optJSONArray("routes") ?: return@runCatching emptyList()
                buildList {
                    for (index in 0 until source.length()) {
                        val item = source.optJSONObject(index) ?: continue
                        val tripId = item.optLong("tripId", -1L)
                        val completedAt = item.optLong("completedAtMs", -1L)
                        if (tripId <= 0L || completedAt <= 0L) continue
                        val rawPoints = item.optJSONArray("routePoints") ?: continue
                        val points = buildList {
                            for (pointIndex in 0 until rawPoints.length()) {
                                val point = rawPoints.optJSONObject(pointIndex) ?: continue
                                val lat = point.optDouble("lat", Double.NaN)
                                val lon = point.optDouble("lon", Double.NaN)
                                val ts = point.optLong("ts", -1L)
                                if (lat.isFinite() && lat in -90.0..90.0 && lon.isFinite() && lon in -180.0..180.0 && ts > 0L && size < 500) {
                                    add(CompletedTripGpsRoutePoint(lat, lon, ts, point.optBoolean("gapBefore", false)))
                                }
                            }
                        }
                        if (points.size >= 2) add(CompletedTripGpsRoute(tripId, completedAt, points))
                    }
                }.sortedByDescending { it.completedAtMs }.take(40)
            }.getOrDefault(emptyList())
        }
        .distinctUntilChanged()

    val tripFuelLevelReference: Flow<TripFuelLevelReference?> = context.dataStore.data
        .map { preferences ->
            val bars = preferences[KEY_TRIP_FUEL_REFERENCE_BARS] ?: return@map null
            TripFuelLevelReference(
                bars = bars.coerceIn(0, BarAutonomyCalibrationEngine.TOTAL_BARS),
                fuelName = preferences[KEY_TRIP_FUEL_REFERENCE_FUEL],
                odometerKm = preferences[KEY_TRIP_FUEL_REFERENCE_ODOMETER]
                    ?.takeIf { it.isFinite() && it >= 0.0 },
                timestampMs = preferences[KEY_TRIP_FUEL_REFERENCE_TIMESTAMP] ?: 0L
            )
        }
        .distinctUntilChanged()

    open suspend fun saveTripFuelLevelReference(
        bars: Int,
        fuelName: String?,
        odometerKm: Double?,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        context.dataStore.edit { preferences ->
            preferences[KEY_TRIP_FUEL_REFERENCE_BARS] =
                bars.coerceIn(0, BarAutonomyCalibrationEngine.TOTAL_BARS)
            fuelName?.trim()?.takeIf { it.isNotEmpty() }?.let {
                preferences[KEY_TRIP_FUEL_REFERENCE_FUEL] = it
            } ?: preferences.remove(KEY_TRIP_FUEL_REFERENCE_FUEL)
            odometerKm?.takeIf { it.isFinite() && it >= 0.0 }?.let {
                preferences[KEY_TRIP_FUEL_REFERENCE_ODOMETER] = it
            } ?: preferences.remove(KEY_TRIP_FUEL_REFERENCE_ODOMETER)
            preferences[KEY_TRIP_FUEL_REFERENCE_TIMESTAMP] = timestampMs
            preferences.appendLocalBackupChangeLocked(
                source = "TRIP_FUEL_LEVEL_REFERENCE",
                operation = BackupSourceCatalog.OP_UPDATE,
                timestampMs = timestampMs
            )
        }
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

    open suspend fun getCurrentLocalBackupChangeSeqSync(): Long {
        return try {
            context.dataStore.data.first()[KEY_LOCAL_BACKUP_CHANGE_SEQ] ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    open suspend fun recordLocalBackupChange(
        source: String,
        operation: String,
        timestampMs: Long = System.currentTimeMillis()
    ): Long {
        val cleanSource = source.trim().ifEmpty { BackupSourceCatalog.SOURCE_EXPORTED_PREFERENCES }
        val cleanOp = operation.trim().uppercase().ifEmpty { BackupSourceCatalog.OP_UPDATE }
        var assignedSeq = 0L
        context.dataStore.edit { preferences ->
            assignedSeq = preferences.appendLocalBackupChangeLocked(
                source = cleanSource,
                operation = cleanOp,
                timestampMs = timestampMs
            )
        }
        return assignedSeq
    }

    @Volatile
    private var suppressLocalTrackingForRestore: Boolean = false

    internal suspend fun <T> withLocalTrackingSuppressed(block: suspend () -> T): T {
        suppressLocalTrackingForRestore = true
        return try {
            block()
        } finally {
            suppressLocalTrackingForRestore = false
        }
    }

    private fun MutablePreferences.appendLocalBackupChangeLocked(
        source: String,
        operation: String,
        timestampMs: Long = System.currentTimeMillis()
    ): Long {
        if (suppressLocalTrackingForRestore) {
            return this[KEY_LOCAL_BACKUP_CHANGE_SEQ] ?: 0L
        }
        val nextSeq = (this[KEY_LOCAL_BACKUP_CHANGE_SEQ] ?: 0L) + 1L
        val safeTs = if (timestampMs > 0L) timestampMs else System.currentTimeMillis()
        this[KEY_LOCAL_BACKUP_CHANGE_SEQ] = nextSeq
        this[KEY_LOCAL_BACKUP_LAST_CHANGE_TS] = safeTs
        this[KEY_LOCAL_BACKUP_LAST_SOURCE] = source
        this[KEY_LOCAL_BACKUP_LAST_OP] = operation
        val currentEvents = parseLocalBackupEventsJson(this[KEY_LOCAL_BACKUP_EVENT_LOG_JSON]).toMutableList()
        currentEvents.add(
            LocalBackupChangeRecord(
                seq = nextSeq,
                source = source,
                operation = operation,
                timestampMs = safeTs
            )
        )
        val trimmed = if (currentEvents.size > MAX_LOCAL_BACKUP_LOG_EVENTS) {
            currentEvents.takeLast(MAX_LOCAL_BACKUP_LOG_EVENTS)
        } else {
            currentEvents
        }
        this[KEY_LOCAL_BACKUP_EVENT_LOG_JSON] = encodeLocalBackupEventsJson(trimmed)
        return nextSeq
    }

    open suspend fun saveBarAutonomySimulations(records: List<BarAutonomySimulationRecord>) {
        val encoded = BarAutonomyCalibrationEngine.encodeRecordsToJson(records)
        context.dataStore.edit { preferences ->
            val previous = preferences[KEY_BAR_SIMULATOR_HISTORY_JSON]
            preferences[KEY_BAR_SIMULATOR_HISTORY_JSON] = encoded
            if (previous != encoded) {
                val op = when {
                    previous.isNullOrBlank() && records.isNotEmpty() -> BackupSourceCatalog.OP_CREATE
                    records.isEmpty() -> BackupSourceCatalog.OP_DELETE
                    else -> BackupSourceCatalog.OP_UPDATE
                }
                preferences.appendLocalBackupChangeLocked(
                    source = BackupSourceCatalog.SOURCE_BAR_SIMULATOR_CALIBRATION,
                    operation = op
                )
            }
        }
    }

    open suspend fun saveBarAutonomyLastSelection(bars: Int, fuelName: String) {
        val safeBars = bars.coerceIn(0, BarAutonomyCalibrationEngine.TOTAL_BARS)
        val safeFuel = fuelName.trim()
        context.dataStore.edit { preferences ->
            val prevBars = preferences[KEY_BAR_SIMULATOR_LAST_BARS]
            val prevFuel = preferences[KEY_BAR_SIMULATOR_LAST_FUEL]
            preferences[KEY_BAR_SIMULATOR_LAST_BARS] = safeBars
            if (safeFuel.isNotEmpty()) {
                preferences[KEY_BAR_SIMULATOR_LAST_FUEL] = safeFuel
            }
            val changed = prevBars != safeBars || (safeFuel.isNotEmpty() && prevFuel != safeFuel)
            if (changed) {
                preferences.appendLocalBackupChangeLocked(
                    source = BackupSourceCatalog.SOURCE_BAR_SIMULATOR_CALIBRATION,
                    operation = BackupSourceCatalog.OP_UPDATE
                )
            }
        }
    }

    open suspend fun clearBarAutonomyLastSelection() {
        context.dataStore.edit { preferences ->
            val hadSelection = preferences[KEY_BAR_SIMULATOR_LAST_BARS] != null ||
                preferences[KEY_BAR_SIMULATOR_LAST_FUEL] != null
            preferences.remove(KEY_BAR_SIMULATOR_LAST_BARS)
            preferences.remove(KEY_BAR_SIMULATOR_LAST_FUEL)
            if (hadSelection) {
                preferences.appendLocalBackupChangeLocked(
                    source = BackupSourceCatalog.SOURCE_BAR_SIMULATOR_CALIBRATION,
                    operation = BackupSourceCatalog.OP_DELETE
                )
            }
        }
    }

    open suspend fun saveBarAutonomyLastFuelOnly(fuelName: String) {
        val safeFuel = fuelName.trim()
        context.dataStore.edit { preferences ->
            val prevBars = preferences[KEY_BAR_SIMULATOR_LAST_BARS]
            val prevFuel = preferences[KEY_BAR_SIMULATOR_LAST_FUEL]
            preferences.remove(KEY_BAR_SIMULATOR_LAST_BARS)
            if (safeFuel.isNotEmpty()) {
                preferences[KEY_BAR_SIMULATOR_LAST_FUEL] = safeFuel
            } else {
                preferences.remove(KEY_BAR_SIMULATOR_LAST_FUEL)
            }
            val newFuel = if (safeFuel.isNotEmpty()) safeFuel else null
            if (prevBars != null || prevFuel != newFuel) {
                preferences.appendLocalBackupChangeLocked(
                    source = BackupSourceCatalog.SOURCE_BAR_SIMULATOR_CALIBRATION,
                    operation = if (newFuel == null) BackupSourceCatalog.OP_DELETE else BackupSourceCatalog.OP_UPDATE
                )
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
                        preferences.appendLocalBackupChangeLocked(
                            source = BackupSourceCatalog.SOURCE_EXPORTED_PREFERENCES,
                            operation = BackupSourceCatalog.OP_CREATE
                        )
                    }
                } else {
                    if (idStr in current) {
                        preferences[KEY_MANUAL_TOLL_ASSIGNMENTS] = current - idStr
                        preferences.appendLocalBackupChangeLocked(
                            source = BackupSourceCatalog.SOURCE_EXPORTED_PREFERENCES,
                            operation = BackupSourceCatalog.OP_DELETE
                        )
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
                    preferences.appendLocalBackupChangeLocked(
                        source = BackupSourceCatalog.SOURCE_EXPORTED_PREFERENCES,
                        operation = BackupSourceCatalog.OP_DELETE
                    )
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun setHomeAddress(address: String, recordChange: Boolean = true) {
        val clean = address.trim()
        context.dataStore.edit { preferences ->
            val previous = preferences[KEY_HOME_ADDRESS] ?: ""
            preferences[KEY_HOME_ADDRESS] = clean
            if (recordChange && previous != clean) {
                preferences.appendLocalBackupChangeLocked(
                    source = BackupSourceCatalog.SOURCE_EXPORTED_PREFERENCES,
                    operation = if (clean.isEmpty()) BackupSourceCatalog.OP_DELETE else BackupSourceCatalog.OP_UPDATE
                )
            }
        }
    }

    suspend fun markDayClosed(dateString: String, recordChange: Boolean = true) {
        context.dataStore.edit { preferences ->
            val current = (preferences[KEY_CLOSED_DAYS] ?: emptySet()).toMutableSet()
            val added = current.add(dateString)
            preferences[KEY_CLOSED_DAYS] = current
            if (recordChange && added) {
                preferences.appendLocalBackupChangeLocked(
                    source = BackupSourceCatalog.SOURCE_EXPORTED_PREFERENCES,
                    operation = BackupSourceCatalog.OP_CREATE
                )
            }
        }
    }

    suspend fun unmarkDayClosed(dateString: String, recordChange: Boolean = true) {
        context.dataStore.edit { preferences ->
            val current = (preferences[KEY_CLOSED_DAYS] ?: emptySet()).toMutableSet()
            val removed = current.remove(dateString)
            preferences[KEY_CLOSED_DAYS] = current
            if (recordChange && removed) {
                preferences.appendLocalBackupChangeLocked(
                    source = BackupSourceCatalog.SOURCE_EXPORTED_PREFERENCES,
                    operation = BackupSourceCatalog.OP_DELETE
                )
            }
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

    open suspend fun restoreManualOdometerHistory(records: List<ManualOdometerChangeRecord>) {
        val sanitized = records
            .filter { it.id.isNotBlank() && it.timestamp > 0L && it.previousKm.isFinite() && it.newKm.isFinite() }
            .sortedBy { it.timestamp }
            .takeLast(100)
        context.dataStore.edit { preferences ->
            if (sanitized.isEmpty()) {
                preferences.remove(KEY_ODOMETER_CHANGE_HISTORY_JSON)
            } else {
                preferences[KEY_ODOMETER_CHANGE_HISTORY_JSON] = encodeOdometerHistoryJson(sanitized)
            }
        }
    }

    suspend fun setLastBackupTimestamp(timestamp: Long) {
        context.dataStore.edit { preferences ->
            preferences[KEY_LAST_BACKUP_TIMESTAMP] = timestamp
        }
    }

    /**
     * Atualiza exclusivamente o marco de exportação portátil externa (PORTABLE_SAF),
     * a sequência de alterações do adx_tx_log e a sequência do rastreador local capturadas
     * no momento da exportação.
     * Também sincroniza a chave legada para compatibilidade com leitores antigos.
     */
    open suspend fun recordPortableExportSuccess(
        timestamp: Long,
        changeSeq: Long,
        localChangeSeq: Long? = null
    ) {
        if (timestamp <= 0L || changeSeq < 0L) return
        context.dataStore.edit { preferences ->
            val resolvedLocalSeq = (localChangeSeq ?: (preferences[KEY_LOCAL_BACKUP_CHANGE_SEQ] ?: 0L))
                .coerceAtLeast(0L)
            preferences[KEY_LAST_PORTABLE_EXPORT_TS] = timestamp
            preferences[KEY_LAST_BACKUP_CHANGE_SEQ] = changeSeq
            preferences[KEY_LAST_PORTABLE_LOCAL_CHANGE_SEQ] = resolvedLocalSeq
            preferences[KEY_LAST_BACKUP_TIMESTAMP] = timestamp
            // Nova exportação portátil substitui qualquer linha de base ativa de restauração anterior
            preferences.remove(KEY_LAST_RESTORE_ADX_SEQ)
            preferences.remove(KEY_LAST_RESTORE_LOCAL_CHANGE_SEQ)
        }
    }

    /**
     * Registra a linha de base de uma restauração válida sem falsificar uma exportação portátil.
     * Alinha o estado pós-reset de `adx_tx_log` e a sequência atual do rastreador local para
     * que o monitoramento reconheça corretamente o novo estado restaurado sem acusar
     * inconsistência de sequência nem alterações antigas como se fossem novas.
     */
    open suspend fun recordRestoreBaseline(
        restoreTimestamp: Long,
        adxChangeSeq: Long = 0L,
        localChangeSeq: Long? = null
    ) {
        if (restoreTimestamp <= 0L || adxChangeSeq < 0L) return
        context.dataStore.edit { preferences ->
            val resolvedLocalSeq = (localChangeSeq ?: (preferences[KEY_LOCAL_BACKUP_CHANGE_SEQ] ?: 0L))
                .coerceAtLeast(0L)
            preferences[KEY_LAST_RESTORE_TIMESTAMP] = restoreTimestamp
            preferences[KEY_LAST_RESTORE_ADX_SEQ] = adxChangeSeq
            preferences[KEY_LAST_RESTORE_LOCAL_CHANGE_SEQ] = resolvedLocalSeq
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
            preferences.remove(KEY_LAST_PORTABLE_LOCAL_CHANGE_SEQ)
            preferences.remove(KEY_LAST_BACKUP_TIMESTAMP)
            preferences.remove(KEY_ODOMETER_CHANGE_HISTORY_JSON)
            preferences.remove(KEY_LOCAL_BACKUP_CHANGE_SEQ)
            preferences.remove(KEY_LOCAL_BACKUP_LAST_CHANGE_TS)
            preferences.remove(KEY_LOCAL_BACKUP_LAST_SOURCE)
            preferences.remove(KEY_LOCAL_BACKUP_LAST_OP)
            preferences.remove(KEY_LOCAL_BACKUP_EVENT_LOG_JSON)
            preferences.remove(KEY_LAST_RESTORE_TIMESTAMP)
            preferences.remove(KEY_LAST_RESTORE_ADX_SEQ)
            preferences.remove(KEY_LAST_RESTORE_LOCAL_CHANGE_SEQ)
        }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean, recordChange: Boolean = true) {
        context.dataStore.edit { preferences ->
            val previous = preferences[KEY_AUTO_BACKUP_ENABLED] ?: true
            preferences[KEY_AUTO_BACKUP_ENABLED] = enabled
            if (recordChange && previous != enabled) {
                preferences.appendLocalBackupChangeLocked(
                    source = BackupSourceCatalog.SOURCE_EXPORTED_PREFERENCES,
                    operation = BackupSourceCatalog.OP_UPDATE
                )
            }
        }
    }

    suspend fun setMaintenanceAlertsEnabled(enabled: Boolean, recordChange: Boolean = true) {
        context.dataStore.edit { preferences ->
            val previous = preferences[KEY_MAINTENANCE_ALERTS_ENABLED] ?: true
            preferences[KEY_MAINTENANCE_ALERTS_ENABLED] = enabled
            if (recordChange && previous != enabled) {
                preferences.appendLocalBackupChangeLocked(
                    source = BackupSourceCatalog.SOURCE_EXPORTED_PREFERENCES,
                    operation = BackupSourceCatalog.OP_UPDATE
                )
            }
        }
    }

    suspend fun setConsumptionAlertsEnabled(enabled: Boolean, recordChange: Boolean = true) {
        context.dataStore.edit { preferences ->
            val previous = preferences[KEY_CONSUMPTION_ALERTS_ENABLED] ?: true
            preferences[KEY_CONSUMPTION_ALERTS_ENABLED] = enabled
            if (recordChange && previous != enabled) {
                preferences.appendLocalBackupChangeLocked(
                    source = BackupSourceCatalog.SOURCE_EXPORTED_PREFERENCES,
                    operation = BackupSourceCatalog.OP_UPDATE
                )
            }
        }
    }

    suspend fun setCostAlertsEnabled(enabled: Boolean, recordChange: Boolean = true) {
        context.dataStore.edit { preferences ->
            val previous = preferences[KEY_COST_ALERTS_ENABLED] ?: true
            preferences[KEY_COST_ALERTS_ENABLED] = enabled
            if (recordChange && previous != enabled) {
                preferences.appendLocalBackupChangeLocked(
                    source = BackupSourceCatalog.SOURCE_EXPORTED_PREFERENCES,
                    operation = BackupSourceCatalog.OP_UPDATE
                )
            }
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

    /** Stores a bounded archive of completed GPS routes without changing the Room schema. */
    open suspend fun saveCompletedTripGpsRouteSnapshot(
        tripId: Long,
        snapshotJson: String,
        completedAtMs: Long
    ): Boolean {
        if (tripId <= 0L || completedAtMs <= 0L) return false
        val incoming = runCatching {
            val snapshot = JSONObject(snapshotJson)
            require(snapshot.optLong("tripId", -1L) == tripId)
            val points = snapshot.optJSONArray("routePoints") ?: JSONArray()
            val safePoints = JSONArray()
            for (index in 0 until points.length()) {
                val point = points.optJSONObject(index) ?: continue
                val lat = point.optDouble("lat", Double.NaN)
                val lon = point.optDouble("lon", Double.NaN)
                val ts = point.optLong("ts", -1L)
                if (lat.isFinite() && lat in -90.0..90.0 &&
                    lon.isFinite() && lon in -180.0..180.0 && ts > 0L
                ) {
                    safePoints.put(
                        JSONObject()
                            .put("lat", lat)
                            .put("lon", lon)
                            .put("ts", ts)
                            .put("gapBefore", point.optBoolean("gapBefore", false))
                    )
                }
            }
            require(safePoints.length() >= 2)
            // Bound the archive at write time as well as restore time. Evenly sample
            // oversized input so both the beginning and end of the route are retained.
            val boundedPoints = if (safePoints.length() <= 500) {
                safePoints
            } else {
                JSONArray().apply {
                    val lastIndex = safePoints.length() - 1
                    for (sampleIndex in 0 until 500) {
                        val sourceIndex = (sampleIndex.toDouble() * lastIndex / 499.0).toInt()
                        put(safePoints.getJSONObject(sourceIndex))
                    }
                }
            }
            JSONObject()
                .put("tripId", tripId)
                .put("completedAtMs", completedAtMs)
                .put("routePoints", boundedPoints)
        }.getOrNull() ?: return false

        return runCatching {
            context.dataStore.edit { preferences ->
                val root = runCatching {
                    JSONObject(preferences[KEY_COMPLETED_TRIP_GPS_ROUTES_JSON] ?: "{}")
                }.getOrElse { JSONObject() }
                val existing = root.optJSONArray("routes") ?: JSONArray()
                val byTrip = linkedMapOf<Long, JSONObject>()
                for (index in 0 until existing.length()) {
                    val item = existing.optJSONObject(index) ?: continue
                    val id = item.optLong("tripId", -1L)
                    if (id > 0L && id != tripId) byTrip[id] = item
                }
                byTrip[tripId] = incoming
                val retained = byTrip.values.sortedBy { it.optLong("completedAtMs", 0L) }.takeLast(40)
                val routes = JSONArray().apply { retained.forEach { put(it) } }
                preferences[KEY_COMPLETED_TRIP_GPS_ROUTES_JSON] = JSONObject()
                    .put("schemaVersion", 1)
                    .put("routes", routes)
                    .toString()
                preferences.appendLocalBackupChangeLocked(
                    source = "TRIP_GPS_ROUTE_HISTORY",
                    operation = BackupSourceCatalog.OP_UPDATE,
                    timestampMs = completedAtMs
                )
            }
            true
        }.getOrDefault(false)
    }

    suspend fun exportCompletedTripGpsRoutesJson(): String? =
        context.dataStore.data.first()[KEY_COMPLETED_TRIP_GPS_ROUTES_JSON]

    /** Validates imported route archives and bounds both route count and points per route. */
    open suspend fun restoreCompletedTripGpsRoutesJson(raw: String?) {
        val validated = raw?.let { value ->
            runCatching {
                val root = JSONObject(value)
                require(root.optInt("schemaVersion", 0) == 1)
                val source = root.optJSONArray("routes") ?: JSONArray()
                val routesById = linkedMapOf<Long, JSONObject>()
                for (index in 0 until source.length()) {
                    val item = source.optJSONObject(index) ?: continue
                    val id = item.optLong("tripId", -1L)
                    val completedAt = item.optLong("completedAtMs", -1L)
                    if (id <= 0L || completedAt <= 0L) continue
                    val sourcePoints = item.optJSONArray("routePoints") ?: JSONArray()
                    val points = JSONArray()
                    for (pointIndex in 0 until sourcePoints.length()) {
                        val point = sourcePoints.optJSONObject(pointIndex) ?: continue
                        val lat = point.optDouble("lat", Double.NaN)
                        val lon = point.optDouble("lon", Double.NaN)
                        val ts = point.optLong("ts", -1L)
                        if (lat.isFinite() && lat in -90.0..90.0 &&
                            lon.isFinite() && lon in -180.0..180.0 && ts > 0L &&
                            points.length() < 500
                        ) {
                            points.put(
                                JSONObject()
                                    .put("lat", lat)
                                    .put("lon", lon)
                                    .put("ts", ts)
                                    .put("gapBefore", point.optBoolean("gapBefore", false))
                            )
                        }
                    }
                    if (points.length() >= 2) {
                        routesById[id] = JSONObject()
                            .put("tripId", id)
                            .put("completedAtMs", completedAt)
                            .put("routePoints", points)
                    }
                }
                val routes = JSONArray().apply {
                    routesById.values.sortedBy { it.optLong("completedAtMs", 0L) }
                        .takeLast(40).forEach { put(it) }
                }
                JSONObject().put("schemaVersion", 1).put("routes", routes).toString()
            }.getOrNull()
        }
        context.dataStore.edit { preferences ->
            if (validated == null) preferences.remove(KEY_COMPLETED_TRIP_GPS_ROUTES_JSON)
            else preferences[KEY_COMPLETED_TRIP_GPS_ROUTES_JSON] = validated
        }
    }

    suspend fun readActiveTripGpsSnapshotJson(): String? {
        return context.dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .first()[KEY_ACTIVE_TRIP_GPS_STATE_JSON]
    }

    suspend fun saveActiveTripGpsSnapshotJson(json: String?) {
        context.dataStore.edit { preferences ->
            if (json.isNullOrBlank()) {
                preferences.remove(KEY_ACTIVE_TRIP_GPS_STATE_JSON)
            } else {
                preferences[KEY_ACTIVE_TRIP_GPS_STATE_JSON] = json
            }
        }
    }

    open suspend fun readObdLastDevice(): Pair<String, String>? {
        val prefs = context.dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .first()
        val address = prefs[KEY_OBD_LAST_DEVICE_ADDRESS]?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val name = prefs[KEY_OBD_LAST_DEVICE_NAME]?.trim()?.takeIf { it.isNotEmpty() } ?: address
        return name to address
    }

    open suspend fun saveObdLastDevice(name: String, address: String) {
        val cleanAddress = address.trim()
        if (cleanAddress.isEmpty()) return
        val cleanName = name.trim().ifEmpty { cleanAddress }
        context.dataStore.edit { preferences ->
            preferences[KEY_OBD_LAST_DEVICE_NAME] = cleanName
            preferences[KEY_OBD_LAST_DEVICE_ADDRESS] = cleanAddress
        }
    }

    suspend fun saveComponentLimit(config: ComponentThresholdConfig, recordChange: Boolean = true) {
        context.dataStore.edit { preferences ->
            val previous = parseLimitsJson(preferences[KEY_TELEMETRY_LIMITS_JSON])
            val current = previous.toMutableMap()
            val existed = current.containsKey(config.componentId)
            val op: String
            if (config.hasAnyLimit()) {
                current[config.componentId] = config
                op = if (existed) BackupSourceCatalog.OP_UPDATE else BackupSourceCatalog.OP_CREATE
            } else {
                current.remove(config.componentId)
                op = BackupSourceCatalog.OP_DELETE
            }
            val newEncoded = encodeLimitsJson(current)
            val oldEncoded = encodeLimitsJson(previous)
            preferences[KEY_TELEMETRY_LIMITS_JSON] = newEncoded
            if (recordChange && newEncoded != oldEncoded) {
                preferences.appendLocalBackupChangeLocked(
                    source = BackupSourceCatalog.SOURCE_TELEMETRY_LIMITS,
                    operation = op
                )
            }
        }
    }

    suspend fun clearComponentLimit(componentId: String, recordChange: Boolean = true) {
        context.dataStore.edit { preferences ->
            val current = parseLimitsJson(preferences[KEY_TELEMETRY_LIMITS_JSON]).toMutableMap()
            val removed = current.remove(componentId) != null
            preferences[KEY_TELEMETRY_LIMITS_JSON] = encodeLimitsJson(current)
            if (recordChange && removed) {
                preferences.appendLocalBackupChangeLocked(
                    source = BackupSourceCatalog.SOURCE_TELEMETRY_LIMITS,
                    operation = BackupSourceCatalog.OP_DELETE
                )
            }
        }
    }

    suspend fun saveAllLimits(
        limits: Map<String, ComponentThresholdConfig>,
        recordChange: Boolean = true
    ) {
        context.dataStore.edit { preferences ->
            val previous = parseLimitsJson(preferences[KEY_TELEMETRY_LIMITS_JSON])
            val filtered = limits.filterValues { it.hasAnyLimit() }
            val oldEncoded = encodeLimitsJson(previous)
            val newEncoded = encodeLimitsJson(filtered)
            preferences[KEY_TELEMETRY_LIMITS_JSON] = newEncoded
            if (recordChange && oldEncoded != newEncoded) {
                preferences.appendLocalBackupChangeLocked(
                    source = BackupSourceCatalog.SOURCE_TELEMETRY_LIMITS,
                    operation = if (filtered.isEmpty()) BackupSourceCatalog.OP_DELETE else BackupSourceCatalog.OP_UPDATE
                )
            }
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
            preferences.appendLocalBackupChangeLocked(
                source = BackupSourceCatalog.SOURCE_MANUAL_ODOMETER_HISTORY,
                operation = BackupSourceCatalog.OP_CREATE,
                timestampMs = timestamp
            )
        }
    }

    fun exportOdometerHistoryToJsonArray(records: List<ManualOdometerChangeRecord>): JSONArray {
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
        return arr
    }

    fun parseOdometerHistoryFromJsonArray(arr: JSONArray?): List<ManualOdometerChangeRecord> {
        if (arr == null) return emptyList()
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
        return list
    }

    private fun parseOdometerHistoryJson(raw: String?): List<ManualOdometerChangeRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            parseOdometerHistoryFromJsonArray(JSONArray(raw))
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeOdometerHistoryJson(records: List<ManualOdometerChangeRecord>): String {
        return exportOdometerHistoryToJsonArray(records).toString()
    }

    private fun parseLocalBackupEventsJson(raw: String?): List<LocalBackupChangeRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<LocalBackupChangeRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val seq = obj.optLong("seq", 0L)
                val src = obj.optString("source", "")
                val op = obj.optString("operation", "")
                val ts = obj.optLong("timestampMs", 0L)
                if (seq > 0L && src.isNotBlank() && op.isNotBlank() && ts > 0L) {
                    list.add(
                        LocalBackupChangeRecord(
                            seq = seq,
                            source = src,
                            operation = op,
                            timestampMs = ts
                        )
                    )
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeLocalBackupEventsJson(records: List<LocalBackupChangeRecord>): String {
        val arr = JSONArray()
        records.forEach { rec ->
            arr.put(
                JSONObject().apply {
                    put("seq", rec.seq)
                    put("source", rec.source)
                    put("operation", rec.operation)
                    put("timestampMs", rec.timestampMs)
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
