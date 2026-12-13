package com.example.features.maintenance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.constants.AppConstants
import com.example.core.datastore.PreferencesManager
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.domain.model.MaintenanceCriterion
import com.example.domain.model.MaintenanceDueStatus
import com.example.domain.model.MaintenanceDomainUtils
import com.example.domain.repository.MaintenanceRepository
import com.example.domain.repository.VehicleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale
import java.util.UUID

class MaintenanceViewModel(
    private val maintenanceRepository: MaintenanceRepository,
    private val vehicleRepository: VehicleRepository,
    private val onMaintenanceUpdated: () -> Unit = {},
    private val preferencesManager: PreferencesManager? = null
) : ViewModel() {

    class Factory(
        private val maintenanceRepository: MaintenanceRepository,
        private val vehicleRepository: VehicleRepository,
        private val onMaintenanceUpdated: () -> Unit = {},
        private val preferencesManager: PreferencesManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MaintenanceViewModel(
                maintenanceRepository = maintenanceRepository,
                vehicleRepository = vehicleRepository,
                onMaintenanceUpdated = onMaintenanceUpdated,
                preferencesManager = preferencesManager
            ) as T
        }
    }

    private val _uiState = MutableStateFlow(MaintenanceUiState())
    val uiState: StateFlow<MaintenanceUiState> = _uiState.asStateFlow()
    private val writeMutex = Mutex()

    init {
        viewModelScope.launch {
            maintenanceRepository.ensureDefaultPlansExist()
        }

        viewModelScope.launch {
            combine(
                maintenanceRepository.getAllPlans(),
                maintenanceRepository.getAllHistory(),
                vehicleRepository.getVehicleFlow()
            ) { plans, history, vehicle ->
                Triple(plans, history, vehicle)
            }.collect { (plans, history, vehicle) ->
                val currentKm = vehicle?.currentOdometer ?: 0.0
                val now = System.currentTimeMillis()
                val snapshots = plans.map { plan ->
                    MaintenanceDomainUtils.evaluatePlanStatus(plan, currentKm, now)
                }
                val summary = MaintenanceDomainUtils.buildCockpitSummary(plans, currentKm, now)

                _uiState.update { current ->
                    val filtered = filterHistory(
                        entries = history,
                        query = current.historySearchQuery,
                        itemFilter = current.historyItemFilter
                    )
                    current.copy(
                        isLoading = false,
                        vehicle = vehicle,
                        planSnapshots = snapshots,
                        summary = summary,
                        historyEntries = history,
                        tireHistory = history.mapNotNull(TireInspectionCodec::decode),
                        tireServiceHistory = history.mapNotNull(TireServiceCodec::decode),
                        batteryHistory = history.mapNotNull(BatteryInspectionCodec::decode),
                        filteredHistory = filtered
                    )
                }
            }
        }
    }

    init {
        preferencesManager?.let { manager ->
            viewModelScope.launch {
                manager.preTripChecklist.collect { ids ->
                    val checked = ids.mapNotNull { id -> PreTripCheck.entries.firstOrNull { it.name == id } }.toSet()
                    _uiState.update { it.copy(preTripChecked = checked) }
                }
            }
        }
    }

    fun updatePreTripChecklist(checked: Set<PreTripCheck>) {
        val safeChecked = checked.intersect(PreTripCheck.entries.toSet())
        _uiState.update { it.copy(preTripChecked = safeChecked) }
        preferencesManager?.let { manager ->
            viewModelScope.launch { manager.savePreTripChecklist(safeChecked.map { it.name }.toSet()) }
        }
    }

    fun resetPreTripChecklist() {
        _uiState.update { it.copy(preTripChecked = emptySet()) }
        preferencesManager?.let { manager ->
            viewModelScope.launch { manager.resetPreTripChecklist() }
        }
    }

    private fun filterHistory(
        entries: List<MaintenanceEntryEntity>,
        query: String,
        itemFilter: String
    ): List<MaintenanceEntryEntity> {
        return entries.filter { entry ->
            if (TireInspectionCodec.isTireEntry(entry) || TireServiceCodec.isServiceEntry(entry) || BatteryInspectionCodec.isBatteryEntry(entry)) return@filter false
            val matchesItem = itemFilter.equals("TODOS", ignoreCase = true) ||
                entry.planItemKey.equals(itemFilter, ignoreCase = true) ||
                entry.title.equals(itemFilter, ignoreCase = true)

            val trimmedQuery = query.trim()
            val matchesQuery = trimmedQuery.isEmpty() ||
                entry.title.contains(trimmedQuery, ignoreCase = true) ||
                entry.workshop.contains(trimmedQuery, ignoreCase = true) ||
                entry.notes.contains(trimmedQuery, ignoreCase = true)

            matchesItem && matchesQuery
        }.sortedWith(compareByDescending<MaintenanceEntryEntity> { it.timestamp }.thenByDescending { it.id })
    }

    fun selectTab(tabIndex: Int) {
        _uiState.update { it.copy(selectedTab = tabIndex) }
    }

    fun onHistorySearchChanged(query: String) {
        _uiState.update { current ->
            current.copy(
                historySearchQuery = query,
                filteredHistory = filterHistory(current.historyEntries, query, current.historyItemFilter)
            )
        }
    }

    fun onHistoryItemFilterChanged(itemKey: String) {
        _uiState.update { current ->
            current.copy(
                historyItemFilter = itemKey,
                filteredHistory = filterHistory(current.historyEntries, current.historySearchQuery, itemKey)
            )
        }
    }

    fun saveTireInspection(
        positions: Set<TirePosition>,
        pressurePsiInput: String,
        treadDepthMmInput: String,
        condition: TireCondition,
        notes: String
    ) {
        val completedKm = _uiState.value.vehicle?.currentOdometer
            ?.takeIf { it.isFinite() && it >= 0.0 }
        if (completedKm == null) {
            _uiState.update { it.copy(errorMessage = "Atualize a quilometragem do veículo antes de registrar a inspeção dos pneus. Nenhum registro foi salvo.") }
            return
        }
        if (positions.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Selecione ao menos um pneu.") }
            return
        }
        val pressure = MaintenanceDomainUtils.parseDecimalInput(pressurePsiInput)
        val tread = MaintenanceDomainUtils.parseDecimalInput(treadDepthMmInput)
        if (pressurePsiInput.isNotBlank() && (pressure == null || pressure <= 0.0)) {
            _uiState.update { it.copy(errorMessage = "Informe uma pressão válida em PSI.") }
            return
        }
        if (treadDepthMmInput.isNotBlank() && (tread == null || tread < 0.0)) {
            _uiState.update { it.copy(errorMessage = "Informe uma profundidade válida em milímetros.") }
            return
        }
        if (pressure == null && tread == null && notes.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Informe a pressão, a profundidade dos sulcos ou uma observação.") }
            return
        }
        viewModelScope.launch {
            if (!writeMutex.tryLock()) return@launch
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, userMessage = null) }
            try {
                val inputs = positions.map { position ->
                    com.example.domain.model.TireInspectionInput(
                        positionId = position.name,
                        positionLabel = position.label,
                        notesJson = TireInspectionCodec.encode(pressure, tread, condition, notes)
                    )
                }
                val saved = maintenanceRepository.addTireInspectionEntries(
                    entries = inputs,
                    completedDate = System.currentTimeMillis(),
                    completedKm = completedKm
                )
                _uiState.update { it.copy(isSubmitting = false, userMessage = "Inspeção registrada para $saved pneu(s).") }
                onMaintenanceUpdated()
            } catch (error: Exception) {
                _uiState.update { it.copy(isSubmitting = false, errorMessage = error.message ?: "Não foi possível salvar a inspeção.") }
            } finally {
                writeMutex.unlock()
            }
        }
    }

    fun saveBatteryInspection(voltageInput: String, condition: BatteryCondition, workshop: String, notes: String) {
        val completedKm = _uiState.value.vehicle?.currentOdometer
            ?.takeIf { it.isFinite() && it >= 0.0 }
        if (completedKm == null) {
            _uiState.update { it.copy(errorMessage = "Atualize a quilometragem do veículo antes de registrar a inspeção da bateria. Nenhum registro foi salvo.") }
            return
        }
        val voltage = MaintenanceDomainUtils.parseDecimalInput(voltageInput)
        if (voltage == null || voltage !in 0.0..30.0) {
            _uiState.update { it.copy(errorMessage = "Informe uma tensão válida da bateria em volts.") }
            return
        }
        if (workshop.length > 120 || notes.length > 1200) {
            _uiState.update { it.copy(errorMessage = "Revise os limites de texto da inspeção.") }
            return
        }
        viewModelScope.launch {
            if (!writeMutex.tryLock()) return@launch
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, userMessage = null) }
            try {
                maintenanceRepository.addBatteryInspection(
                    input = com.example.domain.model.BatteryInspectionInput(
                        voltage = voltage,
                        conditionId = condition.name,
                        workshop = workshop,
                        notes = notes
                    ),
                    completedDate = System.currentTimeMillis(),
                    completedKm = completedKm
                )
                _uiState.update { it.copy(isSubmitting = false, userMessage = "Inspeção da bateria registrada no histórico.") }
                onMaintenanceUpdated()
            } catch (error: Exception) {
                _uiState.update { it.copy(isSubmitting = false, errorMessage = error.message ?: "Não foi possível registrar a bateria.") }
            } finally {
                writeMutex.unlock()
            }
        }
    }

    fun saveTireService(type: TireServiceType, workshop: String, notes: String) {
        val completedKm = _uiState.value.vehicle?.currentOdometer
            ?.takeIf { it.isFinite() && it >= 0.0 }
        if (completedKm == null) {
            _uiState.update { it.copy(errorMessage = "Atualize a quilometragem do veículo antes de registrar o serviço dos pneus. Nenhum registro foi salvo.") }
            return
        }
        if (workshop.length > 120 || notes.length > 1200) {
            _uiState.update { it.copy(errorMessage = "Revise os limites de texto do serviço.") }
            return
        }
        viewModelScope.launch {
            if (!writeMutex.tryLock()) return@launch
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, userMessage = null) }
            try {
                maintenanceRepository.addTireServiceEntry(
                    input = com.example.domain.model.TireServiceInput(type.name, workshop, notes),
                    completedDate = System.currentTimeMillis(),
                    completedKm = completedKm
                )
                _uiState.update { it.copy(isSubmitting = false, userMessage = "${type.label} registrado no histórico de pneus.") }
                onMaintenanceUpdated()
            } catch (error: Exception) {
                _uiState.update { it.copy(isSubmitting = false, errorMessage = error.message ?: "Não foi possível registrar o serviço.") }
            } finally {
                writeMutex.unlock()
            }
        }
    }

    // --- CONFIGURAÇÃO DE PLANO & NOVO SERVIÇO ---

    fun openConfigurePlan(plan: MaintenancePlanEntity) {
        _uiState.update {
            it.copy(
                showPlanDialog = true,
                editingPlan = plan,
                isCreatingCustomPlan = false,
                planName = plan.name,
                planCriterion = MaintenanceCriterion.fromId(plan.criterion),
                planIntervalKmStr = plan.intervalKm?.let { km -> formatCleanDouble(km) } ?: "",
                planIntervalDaysStr = plan.intervalDays?.toString() ?: "",
                planWarningKmStr = plan.warningKmBefore?.let { w -> formatCleanDouble(w) } ?: "",
                planWarningDaysStr = plan.warningDaysBefore?.toString() ?: "",
                planLastKmStr = plan.lastMaintenanceKm?.let { km -> formatCleanDouble(km) } ?: "",
                planLastDateMs = plan.lastMaintenanceDate,
                planNextDueKmStr = plan.nextDueKm?.let { km -> formatCleanDouble(km) } ?: "",
                planNextDueDateMs = plan.nextDueDate,
                planNotes = plan.notes,
                planFormError = null
            )
        }
    }

    fun openCreateCustomPlan() {
        _uiState.update {
            it.copy(
                showPlanDialog = true,
                editingPlan = null,
                isCreatingCustomPlan = true,
                planName = "",
                planCriterion = MaintenanceCriterion.KM,
                planIntervalKmStr = "",
                planIntervalDaysStr = "",
                planWarningKmStr = "",
                planWarningDaysStr = "",
                planLastKmStr = "",
                planLastDateMs = null,
                planNextDueKmStr = "",
                planNextDueDateMs = null,
                planNotes = "",
                planFormError = null
            )
        }
    }

    fun dismissPlanDialog() {
        _uiState.update { it.copy(showPlanDialog = false, editingPlan = null, planFormError = null) }
    }

    fun onPlanNameChanged(value: String) {
        _uiState.update { it.copy(planName = value, planFormError = null) }
    }

    fun onPlanCriterionChanged(criterion: MaintenanceCriterion) {
        _uiState.update { it.copy(planCriterion = criterion, planFormError = null) }
    }

    fun onPlanIntervalKmChanged(value: String) {
        _uiState.update { current ->
            val interval = MaintenanceDomainUtils.parseDecimalInput(value)
            val lastKm = MaintenanceDomainUtils.parseDecimalInput(current.planLastKmStr)
                ?: current.vehicle?.currentOdometer
            val autoNext = MaintenanceDomainUtils.calculateNextDueKm(lastKm, current.planCriterion, interval)
            current.copy(
                planIntervalKmStr = value,
                planNextDueKmStr = if (autoNext != null) formatCleanDouble(autoNext) else current.planNextDueKmStr,
                planFormError = null
            )
        }
    }

    fun onPlanIntervalDaysChanged(value: String) {
        _uiState.update { current ->
            val days = value.trim().toIntOrNull()
            val baseDate = current.planLastDateMs ?: System.currentTimeMillis()
            val autoNextDate = MaintenanceDomainUtils.calculateNextDueDate(baseDate, current.planCriterion, days)
            current.copy(
                planIntervalDaysStr = value,
                planNextDueDateMs = autoNextDate ?: current.planNextDueDateMs,
                planFormError = null
            )
        }
    }

    fun onPlanWarningKmChanged(value: String) {
        _uiState.update { it.copy(planWarningKmStr = value, planFormError = null) }
    }

    fun onPlanWarningDaysChanged(value: String) {
        _uiState.update { it.copy(planWarningDaysStr = value, planFormError = null) }
    }

    fun onPlanLastKmChanged(value: String) {
        _uiState.update { current ->
            val lastKm = MaintenanceDomainUtils.parseDecimalInput(value)
            val interval = MaintenanceDomainUtils.parseDecimalInput(current.planIntervalKmStr)
            val autoNext = MaintenanceDomainUtils.calculateNextDueKm(lastKm, current.planCriterion, interval)
            current.copy(
                planLastKmStr = value,
                planNextDueKmStr = if (autoNext != null) formatCleanDouble(autoNext) else current.planNextDueKmStr,
                planFormError = null
            )
        }
    }

    fun onPlanLastDateChanged(dateMs: Long?) {
        _uiState.update { current ->
            val intervalDays = current.planIntervalDaysStr.trim().toIntOrNull()
            val autoNext = MaintenanceDomainUtils.calculateNextDueDate(dateMs, current.planCriterion, intervalDays)
            current.copy(
                planLastDateMs = dateMs,
                planNextDueDateMs = autoNext ?: current.planNextDueDateMs,
                planFormError = null
            )
        }
    }

    fun onPlanNextDueKmChanged(value: String) {
        _uiState.update { it.copy(planNextDueKmStr = value, planFormError = null) }
    }

    fun onPlanNextDueDateChanged(dateMs: Long?) {
        _uiState.update { it.copy(planNextDueDateMs = dateMs, planFormError = null) }
    }

    fun onPlanNotesChanged(value: String) {
        _uiState.update { it.copy(planNotes = value) }
    }

    fun savePlan() {
        val state = _uiState.value
        if (state.isSubmitting) return

        val criterion = state.planCriterion
        val tracksKm = criterion == MaintenanceCriterion.KM || criterion == MaintenanceCriterion.BOTH
        val tracksDate = criterion == MaintenanceCriterion.DATE || criterion == MaintenanceCriterion.BOTH

        val intervalKm = if (tracksKm) MaintenanceDomainUtils.parseDecimalInput(state.planIntervalKmStr) else null
        val intervalDays = if (tracksDate) state.planIntervalDaysStr.trim().toIntOrNull() else null
        val warningKm = if (tracksKm) MaintenanceDomainUtils.parseDecimalInput(state.planWarningKmStr) else null
        val warningDays = if (tracksDate) state.planWarningDaysStr.trim().toIntOrNull() else null
        val lastKm = MaintenanceDomainUtils.parseDecimalInput(state.planLastKmStr)
        val lastDate = state.planLastDateMs

        val explicitNextKm = if (tracksKm) MaintenanceDomainUtils.parseDecimalInput(state.planNextDueKmStr) else null
        val resolvedNextKm = if (tracksKm) {
            explicitNextKm ?: MaintenanceDomainUtils.calculateNextDueKm(
                baseKm = lastKm ?: state.vehicle?.currentOdometer ?: 0.0,
                criterion = criterion,
                intervalKm = intervalKm
            )
        } else null

        val explicitNextDate = if (tracksDate) state.planNextDueDateMs else null
        val resolvedNextDate = if (tracksDate) {
            explicitNextDate ?: MaintenanceDomainUtils.calculateNextDueDate(
                baseDateMillis = lastDate ?: System.currentTimeMillis(),
                criterion = criterion,
                intervalDays = intervalDays
            )
        } else null

        val validation = MaintenanceDomainUtils.validatePlanInput(
            name = state.planName,
            criterion = criterion,
            intervalKm = intervalKm,
            intervalDays = intervalDays,
            lastKm = lastKm,
            nextDueKm = resolvedNextKm,
            lastDate = lastDate,
            nextDueDate = resolvedNextDate,
            warningKmBefore = warningKm,
            warningDaysBefore = warningDays
        )

        if (validation is MaintenanceDomainUtils.ValidationResult.Error) {
            _uiState.update { it.copy(planFormError = validation.message) }
            return
        }

        viewModelScope.launch {
            writeMutex.withLock {
                val current = _uiState.value
                if (current.isSubmitting) return@withLock
                _uiState.update { it.copy(isSubmitting = true, planFormError = null) }
                try {
                    val existing = current.editingPlan
                    val now = System.currentTimeMillis()
                    val entity = if (existing != null) {
                        existing.copy(
                            name = if (existing.isCustom) current.planName.trim() else existing.name,
                            criterion = criterion.id,
                            intervalKm = intervalKm,
                            intervalDays = intervalDays,
                            warningKmBefore = warningKm,
                            warningDaysBefore = warningDays,
                            lastMaintenanceKm = lastKm,
                            lastMaintenanceDate = lastDate,
                            nextDueKm = resolvedNextKm,
                            nextDueDate = resolvedNextDate,
                            notes = current.planNotes.trim(),
                            updatedAt = now
                        )
                    } else {
                        MaintenancePlanEntity(
                            vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                            itemKey = "CUSTOM_${UUID.randomUUID().toString().take(8).uppercase()}",
                            name = current.planName.trim(),
                            isCustom = true,
                            criterion = criterion.id,
                            intervalKm = intervalKm,
                            intervalDays = intervalDays,
                            warningKmBefore = warningKm,
                            warningDaysBefore = warningDays,
                            lastMaintenanceKm = lastKm,
                            lastMaintenanceDate = lastDate,
                            nextDueKm = resolvedNextKm,
                            nextDueDate = resolvedNextDate,
                            notes = current.planNotes.trim(),
                            createdAt = now,
                            updatedAt = now
                        )
                    }
                    maintenanceRepository.savePlan(entity)
                    onMaintenanceUpdated()
                    _uiState.update {
                        it.copy(
                            showPlanDialog = false,
                            editingPlan = null,
                            userMessage = "Plano de manutenção salvo com sucesso!"
                        )
                    }
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(planFormError = e.message ?: "Erro ao salvar plano preventivo.")
                    }
                } finally {
                    _uiState.update { it.copy(isSubmitting = false) }
                }
            }
        }
    }

    // --- CONFIRMAÇÃO DE MANUTENÇÃO REALIZADA ---

    fun openConfirmCompletion(plan: MaintenancePlanEntity) {
        val currentKm = _uiState.value.vehicle?.currentOdometer ?: 0.0
        _uiState.update {
            it.copy(
                planToConfirm = plan,
                confirmDateMs = System.currentTimeMillis(),
                confirmKmStr = if (currentKm > 0.0) formatCleanDouble(currentKm) else "",
                confirmPaidValueStr = "",
                confirmWorkshop = "",
                confirmNotes = "",
                confirmIsCorrective = false,
                confirmError = null
            )
        }
    }

    fun dismissConfirmCompletion() {
        _uiState.update { it.copy(planToConfirm = null, confirmError = null) }
    }

    fun onConfirmDateChanged(dateMs: Long) {
        _uiState.update { it.copy(confirmDateMs = dateMs, confirmError = null) }
    }

    fun onConfirmKmChanged(value: String) {
        _uiState.update { it.copy(confirmKmStr = value, confirmError = null) }
    }

    fun onConfirmPaidValueChanged(value: String) {
        _uiState.update { it.copy(confirmPaidValueStr = value, confirmError = null) }
    }

    fun onConfirmWorkshopChanged(value: String) {
        _uiState.update { it.copy(confirmWorkshop = value) }
    }

    fun onConfirmNotesChanged(value: String) {
        _uiState.update { it.copy(confirmNotes = value) }
    }

    fun onConfirmIsCorrectiveChanged(isCorrective: Boolean) {
        _uiState.update { it.copy(confirmIsCorrective = isCorrective) }
    }

    fun confirmCompletion() {
        val state = _uiState.value
        val plan = state.planToConfirm ?: return
        if (state.isSubmitting) return

        val completedKm = MaintenanceDomainUtils.parseDecimalInput(state.confirmKmStr)
        if (completedKm == null || completedKm < 0.0) {
            _uiState.update { it.copy(confirmError = "Informe uma quilometragem válida.") }
            return
        }

        val paidRaw = state.confirmPaidValueStr.trim()
        val paidValue = if (paidRaw.isEmpty()) null else {
            val parsed = MaintenanceDomainUtils.parseDecimalInput(paidRaw)
            if (parsed == null || parsed < 0.0) {
                _uiState.update { it.copy(confirmError = "Valor pago inválido.") }
                return
            }
            parsed
        }

        viewModelScope.launch {
            writeMutex.withLock {
                val current = _uiState.value
                if (current.isSubmitting) return@withLock
                _uiState.update { it.copy(isSubmitting = true, confirmError = null) }
                try {
                    maintenanceRepository.confirmMaintenanceCompletion(
                        planId = plan.id,
                        completedDate = current.confirmDateMs,
                        completedKm = completedKm,
                        paidValue = paidValue,
                        workshop = current.confirmWorkshop,
                        notes = current.confirmNotes,
                        isCorrective = current.confirmIsCorrective
                    )
                    onMaintenanceUpdated()
                    _uiState.update {
                        it.copy(
                            planToConfirm = null,
                            userMessage = "Manutenção confirmada e próxima previsão recalculada!"
                        )
                    }
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(confirmError = e.message ?: "Erro ao confirmar manutenção.")
                    }
                } finally {
                    _uiState.update { it.copy(isSubmitting = false) }
                }
            }
        }
    }

    // --- CONFIRMAÇÃO EM LOTE (MARCAR TODOS COMO REALIZADA) ---

    fun openBulkConfirmCompletion() {
        val state = _uiState.value
        val allPlanIds = state.planSnapshots.map { it.plan.id }.toSet()
        if (allPlanIds.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Nenhum item de manutenção disponível para marcar.") }
            return
        }
        val currentKm = state.vehicle?.currentOdometer ?: 0.0
        _uiState.update {
            it.copy(
                showBulkConfirmDialog = true,
                bulkSelectedPlanIds = allPlanIds,
                bulkConfirmDateMs = System.currentTimeMillis(),
                bulkConfirmKmStr = if (currentKm > 0.0) formatCleanDouble(currentKm) else "",
                bulkConfirmPaidValueStr = "",
                bulkConfirmWorkshop = "",
                bulkConfirmNotes = "",
                bulkConfirmIsCorrective = false,
                bulkConfirmError = null
            )
        }
    }

    fun dismissBulkConfirmCompletion() {
        _uiState.update { it.copy(showBulkConfirmDialog = false, bulkConfirmError = null) }
    }

    fun toggleBulkPlanSelection(planId: Long) {
        _uiState.update { current ->
            val updated = if (current.bulkSelectedPlanIds.contains(planId)) {
                current.bulkSelectedPlanIds - planId
            } else {
                current.bulkSelectedPlanIds + planId
            }
            current.copy(bulkSelectedPlanIds = updated, bulkConfirmError = null)
        }
    }

    fun selectAllBulkPlans() {
        _uiState.update { current ->
            current.copy(
                bulkSelectedPlanIds = current.planSnapshots.map { it.plan.id }.toSet(),
                bulkConfirmError = null
            )
        }
    }

    fun selectDueBulkPlans() {
        _uiState.update { current ->
            val dueIds = current.planSnapshots
                .filter { it.status == MaintenanceDueStatus.OVERDUE || it.status == MaintenanceDueStatus.UPCOMING }
                .map { it.plan.id }
                .toSet()
            current.copy(bulkSelectedPlanIds = dueIds, bulkConfirmError = null)
        }
    }

    fun selectConfiguredBulkPlans() {
        _uiState.update { current ->
            val configuredIds = current.planSnapshots
                .filter { MaintenanceCriterion.fromId(it.plan.criterion) != MaintenanceCriterion.NONE }
                .map { it.plan.id }
                .toSet()
            current.copy(bulkSelectedPlanIds = configuredIds, bulkConfirmError = null)
        }
    }

    fun clearBulkPlanSelection() {
        _uiState.update { it.copy(bulkSelectedPlanIds = emptySet(), bulkConfirmError = null) }
    }

    fun onBulkConfirmDateChanged(dateMs: Long) {
        _uiState.update { it.copy(bulkConfirmDateMs = dateMs, bulkConfirmError = null) }
    }

    fun onBulkConfirmKmChanged(value: String) {
        _uiState.update { it.copy(bulkConfirmKmStr = value, bulkConfirmError = null) }
    }

    fun onBulkConfirmPaidValueChanged(value: String) {
        _uiState.update { it.copy(bulkConfirmPaidValueStr = value, bulkConfirmError = null) }
    }

    fun onBulkConfirmWorkshopChanged(value: String) {
        _uiState.update { it.copy(bulkConfirmWorkshop = value) }
    }

    fun onBulkConfirmNotesChanged(value: String) {
        _uiState.update { it.copy(bulkConfirmNotes = value) }
    }

    fun onBulkConfirmIsCorrectiveChanged(isCorrective: Boolean) {
        _uiState.update { it.copy(bulkConfirmIsCorrective = isCorrective) }
    }

    fun confirmBulkCompletion() {
        val state = _uiState.value
        if (state.isSubmitting) return

        val selectedIds = state.planSnapshots
            .map { it.plan.id }
            .filter { state.bulkSelectedPlanIds.contains(it) }
        if (selectedIds.isEmpty()) {
            _uiState.update { it.copy(bulkConfirmError = "Selecione ao menos um item para marcar como realizado.") }
            return
        }

        val completedKm = MaintenanceDomainUtils.parseDecimalInput(state.bulkConfirmKmStr)
        if (completedKm == null || completedKm < 0.0) {
            _uiState.update { it.copy(bulkConfirmError = "Informe uma quilometragem válida.") }
            return
        }

        val paidRaw = state.bulkConfirmPaidValueStr.trim()
        val totalPaidValue = if (paidRaw.isEmpty()) null else {
            val parsed = MaintenanceDomainUtils.parseDecimalInput(paidRaw)
            if (parsed == null || parsed < 0.0) {
                _uiState.update { it.copy(bulkConfirmError = "Valor total pago inválido.") }
                return
            }
            parsed
        }

        viewModelScope.launch {
            writeMutex.withLock {
                val current = _uiState.value
                if (current.isSubmitting) return@withLock
                _uiState.update { it.copy(isSubmitting = true, bulkConfirmError = null) }
                try {
                    val count = maintenanceRepository.confirmBulkMaintenanceCompletion(
                        planIds = selectedIds,
                        completedDate = current.bulkConfirmDateMs,
                        completedKm = completedKm,
                        totalPaidValue = totalPaidValue,
                        workshop = current.bulkConfirmWorkshop,
                        notes = current.bulkConfirmNotes,
                        isCorrective = current.bulkConfirmIsCorrective
                    )
                    onMaintenanceUpdated()
                    val msg = if (count == 1) {
                        "1 manutenção marcada como realizada e previsão recalculada!"
                    } else {
                        "$count manutenções marcadas como realizadas e previsões recalculadas!"
                    }
                    _uiState.update {
                        it.copy(
                            showBulkConfirmDialog = false,
                            bulkSelectedPlanIds = emptySet(),
                            userMessage = msg
                        )
                    }
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(bulkConfirmError = e.message ?: "Erro ao confirmar manutenções em lote.")
                    }
                } finally {
                    _uiState.update { it.copy(isSubmitting = false) }
                }
            }
        }
    }

    // --- MANUTENÇÃO ADICIONAL (AVULSA / CORRETIVA OU EXTRA) ---

    fun openAdditionalMaintenanceDialog() {
        val currentKm = _uiState.value.vehicle?.currentOdometer ?: 0.0
        _uiState.update {
            it.copy(
                showAdditionalMaintenanceDialog = true,
                additionalTitle = "",
                additionalDateMs = System.currentTimeMillis(),
                additionalKmStr = if (currentKm > 0.0) formatCleanDouble(currentKm) else "",
                additionalPaidValueStr = "",
                additionalWorkshop = "",
                additionalNotes = "",
                additionalIsCorrective = false,
                additionalError = null
            )
        }
    }

    fun dismissAdditionalMaintenanceDialog() {
        _uiState.update { it.copy(showAdditionalMaintenanceDialog = false, additionalError = null) }
    }

    fun onAdditionalTitleChanged(value: String) {
        _uiState.update { it.copy(additionalTitle = value, additionalError = null) }
    }

    fun onAdditionalDateChanged(dateMs: Long) {
        _uiState.update { it.copy(additionalDateMs = dateMs, additionalError = null) }
    }

    fun onAdditionalKmChanged(value: String) {
        _uiState.update { it.copy(additionalKmStr = value, additionalError = null) }
    }

    fun onAdditionalPaidValueChanged(value: String) {
        _uiState.update { it.copy(additionalPaidValueStr = value, additionalError = null) }
    }

    fun onAdditionalWorkshopChanged(value: String) {
        _uiState.update { it.copy(additionalWorkshop = value) }
    }

    fun onAdditionalNotesChanged(value: String) {
        _uiState.update { it.copy(additionalNotes = value) }
    }

    fun onAdditionalIsCorrectiveChanged(isCorrective: Boolean) {
        _uiState.update { it.copy(additionalIsCorrective = isCorrective) }
    }

    fun saveAdditionalMaintenance() {
        val state = _uiState.value
        if (state.isSubmitting) return

        val title = state.additionalTitle.trim()
        if (title.isEmpty()) {
            _uiState.update { it.copy(additionalError = "Informe o nome do serviço realizado.") }
            return
        }

        val completedKm = MaintenanceDomainUtils.parseDecimalInput(state.additionalKmStr)
        if (completedKm == null || completedKm < 0.0) {
            _uiState.update { it.copy(additionalError = "Informe uma quilometragem válida.") }
            return
        }

        val paidRaw = state.additionalPaidValueStr.trim()
        val paidValue = if (paidRaw.isEmpty()) null else {
            val parsed = MaintenanceDomainUtils.parseDecimalInput(paidRaw)
            if (parsed == null || parsed < 0.0) {
                _uiState.update { it.copy(additionalError = "Valor pago inválido.") }
                return
            }
            parsed
        }

        viewModelScope.launch {
            writeMutex.withLock {
                val current = _uiState.value
                if (current.isSubmitting) return@withLock
                _uiState.update { it.copy(isSubmitting = true, additionalError = null) }
                try {
                    maintenanceRepository.addAdditionalMaintenanceEntry(
                        title = title,
                        completedDate = current.additionalDateMs,
                        completedKm = completedKm,
                        paidValue = paidValue,
                        workshop = current.additionalWorkshop,
                        notes = current.additionalNotes,
                        isCorrective = current.additionalIsCorrective
                    )
                    onMaintenanceUpdated()
                    _uiState.update {
                        it.copy(
                            showAdditionalMaintenanceDialog = false,
                            userMessage = if (current.additionalIsCorrective) {
                                "Manutenção corretiva adicional registrada!"
                            } else {
                                "Manutenção adicional registrada no histórico!"
                            }
                        )
                    }
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(additionalError = e.message ?: "Erro ao registrar manutenção adicional.")
                    }
                } finally {
                    _uiState.update { it.copy(isSubmitting = false) }
                }
            }
        }
    }

    // --- EDIÇÃO E EXCLUSÃO DE HISTÓRICO DE SERVIÇOS ---

    fun openEditHistory(entry: MaintenanceEntryEntity) {
        _uiState.update {
            it.copy(
                historyBeingEdited = entry,
                editHistoryTitle = entry.title,
                editHistoryDateMs = entry.timestamp,
                editHistoryKmStr = formatCleanDouble(entry.odometer),
                editHistoryCostStr = if (entry.cost > 0.0) String.format(Locale.US, "%.2f", entry.cost) else "",
                editHistoryWorkshop = entry.workshop,
                editHistoryNotes = entry.notes,
                editHistoryIsCorrective = entry.isCorrective,
                editHistoryError = null
            )
        }
    }

    fun dismissEditHistory() {
        _uiState.update { it.copy(historyBeingEdited = null, editHistoryError = null) }
    }

    fun onEditHistoryTitleChanged(value: String) {
        _uiState.update { it.copy(editHistoryTitle = value, editHistoryError = null) }
    }

    fun onEditHistoryDateChanged(dateMs: Long) {
        _uiState.update { it.copy(editHistoryDateMs = dateMs, editHistoryError = null) }
    }

    fun onEditHistoryKmChanged(value: String) {
        _uiState.update { it.copy(editHistoryKmStr = value, editHistoryError = null) }
    }

    fun onEditHistoryCostChanged(value: String) {
        _uiState.update { it.copy(editHistoryCostStr = value, editHistoryError = null) }
    }

    fun onEditHistoryWorkshopChanged(value: String) {
        _uiState.update { it.copy(editHistoryWorkshop = value) }
    }

    fun onEditHistoryNotesChanged(value: String) {
        _uiState.update { it.copy(editHistoryNotes = value) }
    }

    fun onEditHistoryIsCorrectiveChanged(isCorrective: Boolean) {
        _uiState.update { it.copy(editHistoryIsCorrective = isCorrective) }
    }

    fun saveHistoryEdit() {
        val state = _uiState.value
        val existing = state.historyBeingEdited ?: return
        if (state.isSubmitting) return

        val title = state.editHistoryTitle.trim()
        if (title.isEmpty()) {
            _uiState.update { it.copy(editHistoryError = "Informe o nome do serviço.") }
            return
        }
        val odometer = MaintenanceDomainUtils.parseDecimalInput(state.editHistoryKmStr)
        if (odometer == null || odometer < 0.0) {
            _uiState.update { it.copy(editHistoryError = "Quilometragem inválida.") }
            return
        }
        val costRaw = state.editHistoryCostStr.trim()
        val cost = if (costRaw.isEmpty()) 0.0 else {
            val parsed = MaintenanceDomainUtils.parseDecimalInput(costRaw)
            if (parsed == null || parsed < 0.0) {
                _uiState.update { it.copy(editHistoryError = "Valor inválido.") }
                return
            }
            parsed
        }

        viewModelScope.launch {
            writeMutex.withLock {
                if (_uiState.value.isSubmitting) return@withLock
                _uiState.update { it.copy(isSubmitting = true, editHistoryError = null) }
                try {
                    maintenanceRepository.updateMaintenanceEntry(
                        existing.copy(
                            title = title,
                            timestamp = _uiState.value.editHistoryDateMs,
                            odometer = odometer,
                            cost = cost,
                            workshop = _uiState.value.editHistoryWorkshop.trim(),
                            notes = _uiState.value.editHistoryNotes.trim(),
                            isCorrective = _uiState.value.editHistoryIsCorrective
                        )
                    )
                    onMaintenanceUpdated()
                    _uiState.update {
                        it.copy(
                            historyBeingEdited = null,
                            userMessage = "Registro de serviço atualizado!"
                        )
                    }
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(editHistoryError = e.message ?: "Erro ao atualizar serviço.")
                    }
                } finally {
                    _uiState.update { it.copy(isSubmitting = false) }
                }
            }
        }
    }

    fun requestDeleteCustomPlan(plan: MaintenancePlanEntity) {
        _uiState.update { it.copy(planToDelete = plan) }
    }

    fun dismissDeleteCustomPlan() {
        _uiState.update { it.copy(planToDelete = null) }
    }

    fun executeDeleteCustomPlan() {
        val plan = _uiState.value.planToDelete ?: return
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            writeMutex.withLock {
                _uiState.update { it.copy(isSubmitting = true) }
                try {
                    maintenanceRepository.deleteCustomPlan(plan.id)
                    onMaintenanceUpdated()
                    _uiState.update {
                        it.copy(
                            planToDelete = null,
                            userMessage = "Serviço personalizado removido."
                        )
                    }
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            planToDelete = null,
                            errorMessage = e.message ?: "Erro ao remover serviço."
                        )
                    }
                } finally {
                    _uiState.update { it.copy(isSubmitting = false) }
                }
            }
        }
    }

    fun requestDeleteHistory(entry: MaintenanceEntryEntity) {
        _uiState.update { it.copy(historyToDelete = entry) }
    }

    fun dismissDeleteHistory() {
        _uiState.update { it.copy(historyToDelete = null) }
    }

    fun executeDeleteHistory() {
        val entry = _uiState.value.historyToDelete ?: return
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            writeMutex.withLock {
                _uiState.update { it.copy(isSubmitting = true) }
                try {
                    maintenanceRepository.deleteMaintenanceEntry(entry.id)
                    onMaintenanceUpdated()
                    _uiState.update {
                        it.copy(
                            historyToDelete = null,
                            userMessage = "Registro excluído do histórico e do financeiro."
                        )
                    }
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            historyToDelete = null,
                            errorMessage = e.message ?: "Erro ao excluir registro."
                        )
                    }
                } finally {
                    _uiState.update { it.copy(isSubmitting = false) }
                }
            }
        }
    }

    // --- COPIAR CONFIGURAÇÃO ENTRE ITENS PREVENTIVOS ---

    fun openCopyConfigDialog(initialSource: MaintenancePlanEntity? = null) {
        val allPlans = _uiState.value.planSnapshots.map { it.plan }
        val configuredPlans = allPlans.filter { MaintenanceCriterion.fromId(it.criterion) != MaintenanceCriterion.NONE }
        val source = initialSource?.takeIf { MaintenanceCriterion.fromId(it.criterion) != MaintenanceCriterion.NONE }
            ?: configuredPlans.firstOrNull()
        if (source == null) {
            _uiState.update {
                it.copy(errorMessage = "Configure ao menos um item preventivo antes de copiar sua configuração.")
            }
            return
        }
        val crit = MaintenanceCriterion.fromId(source.criterion)
        _uiState.update {
            it.copy(
                showCopyConfigDialog = true,
                copySourcePlan = source,
                copyCriterion = if (crit == MaintenanceCriterion.NONE) MaintenanceCriterion.KM else crit,
                copyIntervalKmStr = source.intervalKm?.let { km -> formatCleanDouble(km) } ?: "",
                copyIntervalDaysStr = source.intervalDays?.toString() ?: "",
                copyWarningKmStr = source.warningKmBefore?.let { w -> formatCleanDouble(w) } ?: "",
                copyWarningDaysStr = source.warningDaysBefore?.toString() ?: "",
                copySelectedTargetIds = emptySet(),
                showCopyOverwriteConfirm = false,
                copyConfigError = null
            )
        }
    }

    fun onCopySourcePlanSelected(source: MaintenancePlanEntity) {
        val crit = MaintenanceCriterion.fromId(source.criterion)
        _uiState.update { current ->
            current.copy(
                copySourcePlan = source,
                copyCriterion = if (crit == MaintenanceCriterion.NONE) MaintenanceCriterion.KM else crit,
                copyIntervalKmStr = source.intervalKm?.let { km -> formatCleanDouble(km) } ?: "",
                copyIntervalDaysStr = source.intervalDays?.toString() ?: "",
                copyWarningKmStr = source.warningKmBefore?.let { w -> formatCleanDouble(w) } ?: "",
                copyWarningDaysStr = source.warningDaysBefore?.toString() ?: "",
                copySelectedTargetIds = current.copySelectedTargetIds - source.id,
                copyConfigError = null
            )
        }
    }

    fun dismissCopyConfigDialog() {
        _uiState.update {
            it.copy(
                showCopyConfigDialog = false,
                showCopyOverwriteConfirm = false,
                copyConfigError = null
            )
        }
    }

    fun onCopyCriterionChanged(criterion: MaintenanceCriterion) {
        if (criterion == MaintenanceCriterion.NONE) return
        _uiState.update { it.copy(copyCriterion = criterion, copyConfigError = null) }
    }

    fun onCopyIntervalKmChanged(value: String) {
        _uiState.update { it.copy(copyIntervalKmStr = value, copyConfigError = null) }
    }

    fun onCopyIntervalDaysChanged(value: String) {
        _uiState.update { it.copy(copyIntervalDaysStr = value, copyConfigError = null) }
    }

    fun onCopyWarningKmChanged(value: String) {
        _uiState.update { it.copy(copyWarningKmStr = value, copyConfigError = null) }
    }

    fun onCopyWarningDaysChanged(value: String) {
        _uiState.update { it.copy(copyWarningDaysStr = value, copyConfigError = null) }
    }

    fun toggleCopyTargetPlan(planId: Long) {
        _uiState.update { current ->
            if (current.copySourcePlan?.id == planId) return@update current
            val updated = if (current.copySelectedTargetIds.contains(planId)) {
                current.copySelectedTargetIds - planId
            } else {
                current.copySelectedTargetIds + planId
            }
            current.copy(copySelectedTargetIds = updated, copyConfigError = null)
        }
    }

    fun dismissCopyOverwriteConfirm() {
        _uiState.update { it.copy(showCopyOverwriteConfirm = false) }
    }

    fun requestApplyCopyConfig() {
        val state = _uiState.value
        if (state.isSubmitting) return
        val source = state.copySourcePlan ?: return
        val targets = state.copySelectedTargetIds.filter { it != source.id }
        if (targets.isEmpty()) {
            _uiState.update { it.copy(copyConfigError = "Selecione ao menos um item de destino.") }
            return
        }

        val criterion = state.copyCriterion
        val tracksKm = criterion == MaintenanceCriterion.KM || criterion == MaintenanceCriterion.BOTH
        val tracksDate = criterion == MaintenanceCriterion.DATE || criterion == MaintenanceCriterion.BOTH

        val intervalKm = if (tracksKm) MaintenanceDomainUtils.parseDecimalInput(state.copyIntervalKmStr) else null
        val intervalDays = if (tracksDate) state.copyIntervalDaysStr.trim().toIntOrNull() else null
        val warningKm = if (tracksKm) MaintenanceDomainUtils.parseDecimalInput(state.copyWarningKmStr) else null
        val warningDays = if (tracksDate) state.copyWarningDaysStr.trim().toIntOrNull() else null

        if (tracksKm && (intervalKm == null || intervalKm <= 0.0)) {
            _uiState.update { it.copy(copyConfigError = "Informe um intervalo em km maior que zero.") }
            return
        }
        if (tracksDate && (intervalDays == null || intervalDays <= 0)) {
            _uiState.update { it.copy(copyConfigError = "Informe um intervalo em dias maior que zero.") }
            return
        }
        if (tracksKm && state.copyWarningKmStr.isNotBlank() && (warningKm == null || warningKm <= 0.0)) {
            _uiState.update { it.copy(copyConfigError = "A antecedência de aviso por km deve ser maior que zero.") }
            return
        }
        if (tracksDate && state.copyWarningDaysStr.isNotBlank() && (warningDays == null || warningDays <= 0)) {
            _uiState.update { it.copy(copyConfigError = "A antecedência de aviso por dias deve ser maior que zero.") }
            return
        }

        val hasConfiguredTarget = state.planSnapshots
            .filter { targets.contains(it.plan.id) }
            .any { MaintenanceCriterion.fromId(it.plan.criterion) != MaintenanceCriterion.NONE }

        if (hasConfiguredTarget) {
            _uiState.update { it.copy(showCopyOverwriteConfirm = true, copyConfigError = null) }
        } else {
            executeApplyCopyConfig()
        }
    }

    fun executeApplyCopyConfig() {
        val state = _uiState.value
        val source = state.copySourcePlan ?: return
        if (state.isSubmitting) return

        val criterion = state.copyCriterion
        val tracksKm = criterion == MaintenanceCriterion.KM || criterion == MaintenanceCriterion.BOTH
        val tracksDate = criterion == MaintenanceCriterion.DATE || criterion == MaintenanceCriterion.BOTH

        val intervalKm = if (tracksKm) MaintenanceDomainUtils.parseDecimalInput(state.copyIntervalKmStr) else null
        val intervalDays = if (tracksDate) state.copyIntervalDaysStr.trim().toIntOrNull() else null
        val warningKm = if (tracksKm) MaintenanceDomainUtils.parseDecimalInput(state.copyWarningKmStr) else null
        val warningDays = if (tracksDate) state.copyWarningDaysStr.trim().toIntOrNull() else null
        val targets = state.copySelectedTargetIds.filter { it != source.id }

        viewModelScope.launch {
            writeMutex.withLock {
                if (_uiState.value.isSubmitting) return@withLock
                _uiState.update { it.copy(isSubmitting = true, copyConfigError = null) }
                try {
                    val count = maintenanceRepository.copyPlanConfiguration(
                        sourcePlanId = source.id,
                        targetPlanIds = targets,
                        criterion = criterion,
                        intervalKm = intervalKm,
                        intervalDays = intervalDays,
                        warningKmBefore = warningKm,
                        warningDaysBefore = warningDays
                    )
                    onMaintenanceUpdated()
                    _uiState.update {
                        it.copy(
                            showCopyConfigDialog = false,
                            showCopyOverwriteConfirm = false,
                            copySelectedTargetIds = emptySet(),
                            userMessage = "Configuração copiada para $count item(ns) sem alterar históricos!"
                        )
                    }
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            showCopyOverwriteConfirm = false,
                            copyConfigError = e.message ?: "Erro ao copiar configuração."
                        )
                    }
                } finally {
                    _uiState.update { it.copy(isSubmitting = false) }
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(userMessage = null, errorMessage = null) }
    }

    private fun formatCleanDouble(value: Double): String {
        return if (value % 1.0 == 0.0) {
            String.format(Locale.US, "%.0f", value)
        } else {
            String.format(Locale.US, "%.1f", value)
        }
    }
}
