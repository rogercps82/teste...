package com.example.features.maintenance

import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.domain.model.MaintenanceCockpitSummary
import com.example.domain.model.MaintenanceCriterion
import com.example.domain.model.MaintenancePlanStatusSnapshot
import com.example.domain.model.Vehicle

data class MaintenanceUiState(
    val isLoading: Boolean = true,
    val vehicle: Vehicle? = null,
    val planSnapshots: List<MaintenancePlanStatusSnapshot> = emptyList(),
    val summary: MaintenanceCockpitSummary = MaintenanceCockpitSummary(),
    val historyEntries: List<MaintenanceEntryEntity> = emptyList(),
    val tireHistory: List<TireInspectionRecord> = emptyList(),
    val tireServiceHistory: List<TireServiceRecord> = emptyList(),
    val batteryHistory: List<BatteryInspectionRecord> = emptyList(),
    val preTripChecked: Set<PreTripCheck> = emptySet(),
    val filteredHistory: List<MaintenanceEntryEntity> = emptyList(),
    val selectedTab: Int = 0, // 0 = Plano Preventivo, 1 = Histórico de Serviços
    val historySearchQuery: String = "",
    val historyItemFilter: String = "TODOS",

    // Dialog de Configuração de Plano / Novo Serviço
    val showPlanDialog: Boolean = false,
    val editingPlan: MaintenancePlanEntity? = null,
    val isCreatingCustomPlan: Boolean = false,
    val planName: String = "",
    val planCriterion: MaintenanceCriterion = MaintenanceCriterion.NONE,
    val planIntervalKmStr: String = "",
    val planIntervalDaysStr: String = "",
    val planWarningKmStr: String = "",
    val planWarningDaysStr: String = "",
    val planLastKmStr: String = "",
    val planLastDateMs: Long? = null,
    val planNextDueKmStr: String = "",
    val planNextDueDateMs: Long? = null,
    val planNotes: String = "",
    val planFormError: String? = null,

    // Dialog de Confirmação de Manutenção Realizada
    val planToConfirm: MaintenancePlanEntity? = null,
    val confirmDateMs: Long = System.currentTimeMillis(),
    val confirmKmStr: String = "",
    val confirmPaidValueStr: String = "",
    val confirmWorkshop: String = "",
    val confirmNotes: String = "",
    val confirmIsCorrective: Boolean = false,
    val confirmError: String? = null,

    // Dialog de Confirmação em Lote (Marcar Todos como Realizada)
    val showBulkConfirmDialog: Boolean = false,
    val bulkSelectedPlanIds: Set<Long> = emptySet(),
    val bulkConfirmDateMs: Long = System.currentTimeMillis(),
    val bulkConfirmKmStr: String = "",
    val bulkConfirmPaidValueStr: String = "",
    val bulkConfirmWorkshop: String = "",
    val bulkConfirmNotes: String = "",
    val bulkConfirmIsCorrective: Boolean = false,
    val bulkConfirmError: String? = null,

    // Dialog de Registro de Manutenção Adicional (avulsa)
    val showAdditionalMaintenanceDialog: Boolean = false,
    val additionalTitle: String = "",
    val additionalDateMs: Long = System.currentTimeMillis(),
    val additionalKmStr: String = "",
    val additionalPaidValueStr: String = "",
    val additionalWorkshop: String = "",
    val additionalNotes: String = "",
    val additionalIsCorrective: Boolean = false,
    val additionalError: String? = null,

    // Dialog de Edição de Histórico
    val historyBeingEdited: MaintenanceEntryEntity? = null,
    val editHistoryTitle: String = "",
    val editHistoryDateMs: Long = System.currentTimeMillis(),
    val editHistoryKmStr: String = "",
    val editHistoryCostStr: String = "",
    val editHistoryWorkshop: String = "",
    val editHistoryNotes: String = "",
    val editHistoryIsCorrective: Boolean = false,
    val editHistoryError: String? = null,

    // Confirmações de Exclusão
    val planToDelete: MaintenancePlanEntity? = null,
    val historyToDelete: MaintenanceEntryEntity? = null,

    // Dialog de Copiar Configuração
    val showCopyConfigDialog: Boolean = false,
    val copySourcePlan: MaintenancePlanEntity? = null,
    val copyCriterion: MaintenanceCriterion = MaintenanceCriterion.KM,
    val copyIntervalKmStr: String = "",
    val copyIntervalDaysStr: String = "",
    val copyWarningKmStr: String = "",
    val copyWarningDaysStr: String = "",
    val copySelectedTargetIds: Set<Long> = emptySet(),
    val showCopyOverwriteConfirm: Boolean = false,
    val copyConfigError: String? = null,

    val isSubmitting: Boolean = false,
    val userMessage: String? = null,
    val errorMessage: String? = null
)
