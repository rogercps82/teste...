package com.example.features.alerts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.datastore.PreferencesManager
import com.example.database.AutovexDatabase
import com.example.database.entity.AlertRecordEntity
import com.example.domain.model.AlertCategory
import com.example.domain.model.BackupSourceCatalog
import com.example.maintenance.MaintenanceNotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AlertsCenterUiState(
    val isLoading: Boolean = true,
    val allAlerts: List<AlertRecordEntity> = emptyList(),
    val filteredAlerts: List<AlertRecordEntity> = emptyList(),
    val activeCount: Int = 0,
    val manuallyResolvedCount: Int = 0,
    val autoNormalizedCount: Int = 0,
    val totalCount: Int = 0,
    val currentTab: AlertStatusTab = AlertStatusTab.ACTIVE,
    val selectedCategory: AlertCategory? = null,
    val selectedAlertForDetail: AlertDetailUiModel? = null,
    val maintenanceAlertsEnabled: Boolean = true,
    val consumptionAlertsEnabled: Boolean = true,
    val costAlertsEnabled: Boolean = true
) {
    // Propriedades de compatibilidade com interfaces e testes existentes
    val resolvedCount: Int get() = manuallyResolvedCount + autoNormalizedCount
    val showResolvedTab: Boolean get() = currentTab != AlertStatusTab.ACTIVE
}

class AlertsViewModel(
    private val database: AutovexDatabase,
    private val preferencesManager: PreferencesManager,
    private val autoSyncOnInit: Boolean = true
) : ViewModel() {

    private val _currentTab = MutableStateFlow(AlertStatusTab.ACTIVE)
    private val _selectedCategory = MutableStateFlow<AlertCategory?>(null)
    private val _selectedAlertForDetail = MutableStateFlow<AlertRecordEntity?>(null)

    private val prefsFlow = combine(
        preferencesManager.isMaintenanceAlertsEnabled,
        preferencesManager.isConsumptionAlertsEnabled,
        preferencesManager.isCostAlertsEnabled
    ) { maint, consumption, cost ->
        Triple(maint, consumption, cost)
    }

    val uiState: StateFlow<AlertsCenterUiState> = combine(
        database.alertDao().getAll(),
        _currentTab,
        _selectedCategory,
        _selectedAlertForDetail,
        prefsFlow
    ) { alerts, currentTab, selectedCategory, selectedDetailEntity, prefs ->
        val active = alerts.filter { !it.isResolved }
        val manuallyResolved = alerts.filter {
            it.isResolved && !it.recommendation.startsWith(AlertMetadataCodec.AUTO_NORMALIZED_PREFIX)
        }
        val autoNormalized = alerts.filter {
            it.isResolved && it.recommendation.startsWith(AlertMetadataCodec.AUTO_NORMALIZED_PREFIX)
        }

        val baseList = when (currentTab) {
            AlertStatusTab.ACTIVE -> active
            AlertStatusTab.RESOLVED -> manuallyResolved
            AlertStatusTab.NORMALIZED -> autoNormalized
            AlertStatusTab.HISTORY -> alerts
        }

        val filtered = if (selectedCategory == null) {
            baseList
        } else {
            baseList.filter { it.category.equals(selectedCategory.id, ignoreCase = true) }
        }

        val detailUiModel = selectedDetailEntity?.let { selected ->
            val latest = alerts.firstOrNull { it.id == selected.id } ?: selected
            AlertMetadataCodec.toUiModel(latest)
        }

        AlertsCenterUiState(
            isLoading = false,
            allAlerts = alerts,
            filteredAlerts = filtered,
            activeCount = active.size,
            manuallyResolvedCount = manuallyResolved.size,
            autoNormalizedCount = autoNormalized.size,
            totalCount = alerts.size,
            currentTab = currentTab,
            selectedCategory = selectedCategory,
            selectedAlertForDetail = detailUiModel,
            maintenanceAlertsEnabled = prefs.first,
            consumptionAlertsEnabled = prefs.second,
            costAlertsEnabled = prefs.third
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AlertsCenterUiState(isLoading = true)
    )

    init {
        if (autoSyncOnInit) {
            viewModelScope.launch {
                combine(
                    database.vehicleDao().getVehicleFlow(),
                    database.fuelDao().getAllEntries(),
                    database.maintenancePlanDao().getAll(),
                    database.financialDao().getAll(),
                    database.maintenanceDao().getAll()
                ) { vehicle, fuels, plans, financials, maints ->
                    listOf(
                        vehicle?.currentOdometer,
                        vehicle?.tankCapacityLiters,
                        fuels.size,
                        fuels.hashCode(),
                        plans.size,
                        plans.hashCode(),
                        financials.size,
                        financials.hashCode(),
                        maints.size,
                        maints.hashCode()
                    )
                }
                    .distinctUntilChanged()
                    .collectLatest {
                        MaintenanceNotificationHelper.syncAlertRecords(
                            database = database,
                            preferencesManager = preferencesManager
                        )
                    }
            }
        }
    }

    fun setStatusTab(tab: AlertStatusTab) {
        _currentTab.value = tab
    }

    fun setShowResolvedTab(showResolved: Boolean) {
        _currentTab.value = if (showResolved) AlertStatusTab.RESOLVED else AlertStatusTab.ACTIVE
    }

    fun setSelectedCategory(category: AlertCategory?) {
        _selectedCategory.value = category
    }

    fun selectAlertForDetail(alert: AlertRecordEntity?) {
        _selectedAlertForDetail.value = alert
    }

    fun markResolved(alertId: Long) {
        viewModelScope.launch {
            val existing = database.alertDao().getAllListSync().firstOrNull { it.id == alertId }
            val now = System.currentTimeMillis()
            database.alertDao().updateResolvedState(
                id = alertId,
                resolved = true,
                resolvedAt = now
            )
            if (existing != null && !existing.isResolved) {
                runCatching {
                    preferencesManager.recordLocalBackupChange(
                        source = BackupSourceCatalog.SOURCE_ALERT_RECORDS,
                        operation = BackupSourceCatalog.OP_UPDATE,
                        timestampMs = now
                    )
                }
            }
            // Atualiza a seleção do detalhe se o alerta aberto for o mesmo
            val current = _selectedAlertForDetail.value
            if (current != null && current.id == alertId) {
                _selectedAlertForDetail.value = database.alertDao().getAllListSync().firstOrNull { it.id == alertId }
            }
        }
    }

    fun reopenAlert(alertId: Long) {
        viewModelScope.launch {
            val existing = database.alertDao().getAllListSync().firstOrNull { it.id == alertId }
            if (existing != null) {
                val restoredRec = if (existing.recommendation.startsWith(AlertMetadataCodec.AUTO_NORMALIZED_PREFIX)) {
                    "Atenção: condição reaberta manualmente para acompanhamento."
                } else {
                    existing.recommendation
                }
                database.alertDao().update(
                    existing.copy(
                        isResolved = false,
                        resolvedAt = null,
                        recommendation = restoredRec
                    )
                )
                if (existing.isResolved) {
                    runCatching {
                        preferencesManager.recordLocalBackupChange(
                            source = BackupSourceCatalog.SOURCE_ALERT_RECORDS,
                            operation = BackupSourceCatalog.OP_UPDATE
                        )
                    }
                }
                _selectedAlertForDetail.value = database.alertDao().getAllListSync().firstOrNull { it.id == alertId }
            }
        }
    }

    fun setMaintenanceAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setMaintenanceAlertsEnabled(enabled)
        }
    }

    fun setConsumptionAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setConsumptionAlertsEnabled(enabled)
        }
    }

    fun setCostAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setCostAlertsEnabled(enabled)
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            MaintenanceNotificationHelper.syncAlertRecords(
                database = database,
                preferencesManager = preferencesManager
            )
        }
    }

    class Factory(
        private val database: AutovexDatabase,
        private val preferencesManager: PreferencesManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AlertsViewModel(
                database = database,
                preferencesManager = preferencesManager
            ) as T
        }
    }
}
