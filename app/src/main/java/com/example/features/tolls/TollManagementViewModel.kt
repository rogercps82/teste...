package com.example.features.tolls

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.ocr.TollTicketOcrProcessor
import com.example.core.util.Formatters
import com.example.database.TollAssociationStatus
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.database.entity.TollReimbursementHistoryEntity
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.TollAnalyticsEngine
import com.example.domain.model.TollAnalyticsReport
import com.example.domain.model.TollChartCategory
import com.example.domain.model.TollDocumentStatus
import com.example.domain.model.TollDuplicateConflict
import com.example.domain.model.TollDuplicateDetector
import com.example.domain.model.TollDuplicatePdfPrompt
import com.example.domain.model.TollFilterState
import com.example.domain.model.TollImportDocumentDraft
import com.example.domain.model.TollManualField
import com.example.domain.model.TollMultiImportSummary
import com.example.domain.model.TollOcrStatus
import com.example.domain.model.TollPassageDraft
import com.example.domain.model.TollPassageOriginInfo
import com.example.domain.model.TollPaymentMethod
import com.example.domain.model.TollPeriodFilter
import com.example.domain.model.TollTicketOcrResult
import com.example.domain.model.TollTripCandidate
import com.example.domain.model.TollTripSuggestionEngine
import com.example.domain.model.TollTwoMonthsComparison
import com.example.domain.model.TollViewMode
import com.example.domain.model.TollWeeklySummary
import com.example.domain.model.VeloeTollParser
import com.example.domain.repository.TollRepository
import com.example.domain.repository.TripRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class ManualTollEntryUiState(
    val isOpen: Boolean = false,
    val dateText: String = "",
    val timeText: String = "",
    val highway: String = "",
    val plaza: String = "",
    val concessionaire: String = "",
    val amountRaw: String = "",
    val paymentMethod: TollPaymentMethod = TollPaymentMethod.DINHEIRO,
    val selectedTripId: Long? = null,
    val hasUserTouchedTripSelection: Boolean = false,
    val matchingWorkTrips: List<TripEntryEntity> = emptyList(),
    val isReimbursable: Boolean = true,
    val ocrStatus: TollOcrStatus = TollOcrStatus.IDLE,
    val lastOcrResult: TollTicketOcrResult? = null,
    val showOcrDetailsDialog: Boolean = false,
    val fieldsNeedingReview: Set<TollManualField> = emptySet(),
    val formError: String? = null,
    val isSaving: Boolean = false
)

data class ManualTollTripAssociationUiState(
    val targetToll: TollEntryEntity? = null,
    val selectedTripId: Long? = null,
    val searchQuery: String = "",
    val showOnlySuggestions: Boolean = false,
    val isConfirmStep: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val filteredSuggestions: List<TollTripCandidate> = emptyList(),
    val filteredOtherTrips: List<TollTripCandidate> = emptyList(),
    val suggestionsCount: Int = 0,
    val allTripsCount: Int = 0,
    val selectedTrip: TripEntryEntity? = null
) {
    val isOpen: Boolean get() = targetToll != null
}

data class TollManagementUiState(
    val isLoading: Boolean = true,
    val isExtractingPdfs: Boolean = false,
    val isSavingImport: Boolean = false,
    val isOperating: Boolean = false,
    val viewMode: TollViewMode = TollViewMode.WEEKLY,
    val selectedBatchId: Long? = null,
    val selectedChartCategory: TollChartCategory = TollChartCategory.BY_DAY,
    val filterState: TollFilterState = TollFilterState(),
    val batches: List<TollImportBatchEntity> = emptyList(),
    val weeklySummaries: List<TollWeeklySummary> = emptyList(),
    val selectedWeeklySummary: TollWeeklySummary? = null,
    val filteredEntries: List<TollEntryEntity> = emptyList(),
    val analyticsReport: TollAnalyticsReport = TollAnalyticsReport(),
    val reimbursementHistory: List<TollReimbursementHistoryEntity> = emptyList(),
    val twoMonthsComparison: TollTwoMonthsComparison? = null,
    val importDrafts: List<TollImportDocumentDraft> = emptyList(),
    val activePreviewDraftId: String? = null,
    val multiImportSummary: TollMultiImportSummary = TollMultiImportSummary(),
    val activeDuplicatePdfPrompt: TollDuplicatePdfPrompt? = null,
    val finishedWorkTrips: List<TripEntryEntity> = emptyList(),
    val allTrips: List<TripEntryEntity> = emptyList(),
    val manualEntryState: ManualTollEntryUiState = ManualTollEntryUiState(),
    val pendingManualDuplicateConflicts: List<TollDuplicateConflict> = emptyList(),
    val tripAssociationState: ManualTollTripAssociationUiState = ManualTollTripAssociationUiState(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class TollManagementViewModel(
    private val tollRepository: TollRepository,
    private val tripRepository: TripRepository? = null
) : ViewModel() {

    private val _viewMode = MutableStateFlow(TollViewMode.WEEKLY)
    private val _selectedBatchId = MutableStateFlow<Long?>(null)
    private val _selectedChartCategory = MutableStateFlow(TollChartCategory.BY_DAY)
    private val _filterState = MutableStateFlow(TollFilterState())
    private val _compareMonths = MutableStateFlow<Pair<String?, String?>>(null to null)
    private val _importDrafts = MutableStateFlow<List<TollImportDocumentDraft>>(emptyList())
    private val _activePreviewDraftId = MutableStateFlow<String?>(null)
    private val _duplicatePdfPrompts = MutableStateFlow<List<TollDuplicatePdfPrompt>>(emptyList())
    private val _isExtractingPdfs = MutableStateFlow(false)
    private val _isSavingImport = MutableStateFlow(false)
    private val _isOperating = MutableStateFlow(false)
    private val _manualEntryState = MutableStateFlow(ManualTollEntryUiState())
    private val _pendingManualDuplicates = MutableStateFlow<List<TollDuplicateConflict>>(emptyList())
    private val _tripAssociationState = MutableStateFlow(ManualTollTripAssociationUiState())
    private val _finishedWorkTrips = MutableStateFlow<List<TripEntryEntity>>(emptyList())
    private val _allTrips = MutableStateFlow<List<TripEntryEntity>>(emptyList())
    private val _messages = MutableStateFlow<Pair<String?, String?>>(null to null)

    init {
        viewModelScope.launch {
            (tripRepository?.getAllTrips() ?: flowOf(emptyList())).collect { trips ->
                val activeTrips = trips
                    .filter { it.deletedAt == null }
                    .sortedByDescending { it.startTimestamp }
                val workTrips = activeTrips
                    .filter { it.purpose == "TRABALHO" && it.endTimestamp != null && it.endOdometer != null }
                _allTrips.value = activeTrips
                _finishedWorkTrips.value = workTrips
                if (_manualEntryState.value.isOpen) {
                    _manualEntryState.update { current ->
                        applyWorkTripMatches(current, activeTrips)
                    }
                }
            }
        }
    }

    private val dbDataFlow = combine(
        tollRepository.getAllBatches(),
        tollRepository.getAllEntries(),
        tollRepository.getAllReimbursementHistory(),
        _finishedWorkTrips,
        _allTrips
    ) { batches, entries, history, finishedWorkTrips, allTrips ->
        DbTollBundle(batches, entries, history, finishedWorkTrips, allTrips)
    }

    private val uiControlsFlow = combine(
        _viewMode,
        _selectedBatchId,
        _selectedChartCategory,
        _filterState,
        _compareMonths
    ) { mode, batchId, chartCat, filter, compareMonths ->
        UiControls(mode, batchId, chartCat, filter, compareMonths)
    }

    private val importFlow = combine(
        _importDrafts,
        _activePreviewDraftId,
        _isExtractingPdfs,
        _isSavingImport,
        _duplicatePdfPrompts
    ) { drafts, activeId, extracting, saving, dupPrompts ->
        ImportUiSlice(drafts, activeId, extracting, saving, dupPrompts)
    }

    private val manualAndOpsFlow = combine(
        _isOperating,
        _manualEntryState,
        _pendingManualDuplicates,
        _tripAssociationState,
        _messages
    ) { operating, manualState, manualDups, tripAssocState, msgs ->
        ManualAndOpsSlice(operating, manualState, manualDups, tripAssocState, msgs)
    }

    val uiState: StateFlow<TollManagementUiState> = combine(
        dbDataFlow,
        uiControlsFlow,
        importFlow,
        manualAndOpsFlow
    ) { db, controls, importSlice, manualOps ->
        val batches = db.batches
        val entries = db.entries
        val weeklySummaries = TollAnalyticsEngine.buildWeeklySummaries(batches, entries)
        val resolvedBatchId = controls.selectedBatchId
            ?.takeIf { id -> weeklySummaries.any { it.batch.id == id } }
            ?: weeklySummaries.firstOrNull()?.batch?.id
        val selectedWeekly = weeklySummaries.firstOrNull { it.batch.id == resolvedBatchId }

        val filtered = TollAnalyticsEngine.applyFilters(entries, controls.filterState)
        val analytics = TollAnalyticsEngine.evaluateAnalytics(
            allEntries = entries,
            filteredEntries = filtered,
            filterState = controls.filterState,
            batches = batches
        )
        val twoMonthsComparison = TollAnalyticsEngine.compareTwoMonths(
            rows = analytics.monthlyComparisons,
            monthAKey = controls.compareMonths.first,
            monthBKey = controls.compareMonths.second
        )

        val drafts = importSlice.drafts
        val multiSummary = buildMultiImportSummary(drafts)
        val resolvedManualState = if (manualOps.manualState.isOpen) {
            applyWorkTripMatches(manualOps.manualState, db.allTrips)
        } else {
            manualOps.manualState
        }
        val resolvedAssociationState = resolveTripAssociationState(
            state = manualOps.tripAssociationState,
            allTrips = db.allTrips
        )

        TollManagementUiState(
            isLoading = false,
            isExtractingPdfs = importSlice.isExtracting,
            isSavingImport = importSlice.isSaving,
            isOperating = manualOps.isOperating,
            viewMode = controls.viewMode,
            selectedBatchId = resolvedBatchId,
            selectedChartCategory = controls.chartCategory,
            filterState = controls.filterState,
            batches = batches,
            weeklySummaries = weeklySummaries,
            selectedWeeklySummary = selectedWeekly,
            filteredEntries = filtered,
            analyticsReport = analytics,
            reimbursementHistory = db.history,
            twoMonthsComparison = twoMonthsComparison,
            importDrafts = drafts,
            activePreviewDraftId = importSlice.activeDraftId
                ?.takeIf { id -> drafts.any { it.draftId == id } }
                ?: drafts.firstOrNull()?.draftId,
            multiImportSummary = multiSummary,
            activeDuplicatePdfPrompt = importSlice.duplicatePrompts.firstOrNull { prompt ->
                drafts.any { it.draftId == prompt.draftId }
            },
            finishedWorkTrips = db.finishedWorkTrips,
            allTrips = db.allTrips,
            manualEntryState = resolvedManualState,
            pendingManualDuplicateConflicts = manualOps.pendingDuplicates,
            tripAssociationState = resolvedAssociationState,
            statusMessage = manualOps.messages.first,
            errorMessage = manualOps.messages.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TollManagementUiState(isLoading = true)
    )

    fun processSelectedPdfUris(uris: List<Uri>) {
        if (uris.isEmpty() || _isExtractingPdfs.value) return
        _isExtractingPdfs.value = true
        viewModelScope.launch {
            try {
                val existingBatches = tollRepository.getAllBatchesSync()
                val existingEntries = tollRepository.getAllEntriesSync()

                // Preserva rascunhos já abertos se desejar acrescentar mais PDFs ou inicia novo conjunto se vazio
                val accumulatedDrafts = _importDrafts.value.toMutableList()
                val alreadyAccumulatedPassages = accumulatedDrafts.flatMap { it.passages }.toMutableList()
                val detectedDuplicatePrompts = _duplicatePdfPrompts.value.toMutableList()

                uris.forEachIndexed { idx, uri ->
                    val rawDraft = tollRepository.extractDraftFromUri(
                        uri = uri,
                        existingBatches = existingBatches,
                        existingEntries = existingEntries,
                        batchIndexOffset = accumulatedDrafts.size + idx
                    )

                    val duplicateMatch = VeloeTollParser.findDuplicateBatchCandidate(
                        extractionSha256 = rawDraft.fileSha256,
                        passages = rawDraft.passages,
                        existingBatches = existingBatches,
                        existingEntries = existingEntries
                    )
                    if (duplicateMatch != null) {
                        detectedDuplicatePrompts.add(
                            TollDuplicatePdfPrompt(
                                draftId = rawDraft.draftId,
                                incomingFileName = rawDraft.sourceFileName,
                                existingBatchCode = duplicateMatch.batch.batchCode,
                                existingFileName = duplicateMatch.batch.sourceFileName,
                                existingImportedAt = duplicateMatch.batch.importedAt,
                                existingWeekLabel = duplicateMatch.batch.weekLabel,
                                existingPassagesCount = duplicateMatch.batchPassagesCount,
                                matchReason = duplicateMatch.reason
                            )
                        )
                    }

                    // Verifica também duplicidade contra passagens já carregadas nos outros PDFs deste lote
                    val crossCheckedPassages = if (alreadyAccumulatedPassages.isNotEmpty()) {
                        VeloeTollParser.annotateDuplicates(
                            drafts = rawDraft.passages,
                            existingEntries = existingEntries,
                            otherBatchDrafts = alreadyAccumulatedPassages
                        )
                    } else {
                        rawDraft.passages
                    }

                    val finalDraft = rawDraft.copy(passages = crossCheckedPassages)
                    accumulatedDrafts.add(finalDraft)
                    alreadyAccumulatedPassages.addAll(finalDraft.passages)
                }

                _importDrafts.value = accumulatedDrafts
                _activePreviewDraftId.value = accumulatedDrafts.firstOrNull()?.draftId
                _duplicatePdfPrompts.value = detectedDuplicatePrompts

                val readyCount = accumulatedDrafts.count { it.canSave }
                val failCount = accumulatedDrafts.count {
                    it.status == TollDocumentStatus.FAILED_IMAGE_ONLY ||
                        it.status == TollDocumentStatus.FAILED_READ ||
                        it.status == TollDocumentStatus.FAILED_NO_PASSAGES
                }
                _messages.value = when {
                    failCount > 0 && readyCount > 0 ->
                        "${uris.size} PDF(s) processado(s): $readyCount pronto(s) e $failCount com aviso/falha." to null
                    failCount > 0 && readyCount == 0 ->
                        null to "Nenhum registro pronto para salvar. Revise os avisos da leitura local."
                    else ->
                        "${uris.size} extrato(s) PDF lido(s) localmente com sucesso!" to null
                }
            } catch (e: Exception) {
                _messages.value = null to (e.message ?: "Erro ao processar arquivos PDF selecionados.")
            } finally {
                _isExtractingPdfs.value = false
            }
        }
    }

    fun cancelDuplicatePdfImport(draftId: String) {
        _duplicatePdfPrompts.value = _duplicatePdfPrompts.value.filterNot { it.draftId == draftId }
        removeDraftFromPreview(draftId)
        _messages.value = "Importação do PDF duplicado cancelada." to null
    }

    fun proceedWithDuplicatePdfImport(draftId: String) {
        _duplicatePdfPrompts.value = _duplicatePdfPrompts.value.filterNot { it.draftId == draftId }
        _activePreviewDraftId.value = draftId
    }

    fun selectPreviewDraft(draftId: String) {
        _activePreviewDraftId.value = draftId
    }

    fun removeDraftFromPreview(draftId: String) {
        val current = _importDrafts.value
        val target = current.firstOrNull { it.draftId == draftId } ?: return
        tollRepository.cleanupTempFiles(listOf(target))
        val remaining = current.filterNot { it.draftId == draftId }
        _importDrafts.value = remaining
        if (_activePreviewDraftId.value == draftId) {
            _activePreviewDraftId.value = remaining.firstOrNull()?.draftId
        }
    }

    fun togglePassageSelection(draftId: String, draftItemId: String) {
        _importDrafts.value = _importDrafts.value.map { doc ->
            if (doc.draftId != draftId) doc
            else doc.copy(
                passages = doc.passages.map { p ->
                    if (p.draftItemId == draftItemId) p.copy(isSelectedToSave = !p.isSelectedToSave) else p
                }
            )
        }
    }

    fun editDraftPassage(
        draftId: String,
        draftItemId: String,
        dateText: String,
        timeText: String,
        concessionaire: String,
        highway: String,
        municipality: String,
        amountRaw: String,
        isPaid: Boolean,
        isReimbursable: Boolean
    ) {
        val amount = parseMoneyInput(amountRaw)
        if (amount == null || amount <= 0.0) {
            _messages.value = null to "Informe um valor válido maior que zero."
            return
        }
        val normDate = VeloeTollParser.normalizeDateText(dateText)
        val normTime = VeloeTollParser.normalizeTimeText(timeText)
        val ts = VeloeTollParser.parsePassageTimestamp(normDate, normTime)
        if (ts == null) {
            _messages.value = null to "Data ou horário inválido. Use dd/MM/aaaa e HH:mm."
            return
        }
        if (concessionaire.trim().isEmpty()) {
            _messages.value = null to "Informe o nome da concessionária."
            return
        }

        _importDrafts.value = _importDrafts.value.map { doc ->
            if (doc.draftId != draftId) doc
            else doc.copy(
                passages = doc.passages.map { p ->
                    if (p.draftItemId == draftItemId) {
                        p.copy(
                            passageTimestamp = ts,
                            dateText = normDate,
                            timeText = normTime,
                            concessionaire = concessionaire.trim(),
                            highway = highway.trim().ifBlank { "Não informada" },
                            municipality = municipality.trim().ifBlank { "Não informado" },
                            amount = amount,
                            isPaid = isPaid,
                            isReimbursable = isReimbursable,
                            isManuallyEdited = true
                        )
                    } else p
                }
            )
        }
        _messages.value = "Passagem atualizada na prévia." to null
    }

    fun recoverUnparsedLine(
        draftId: String,
        unparsedId: String,
        dateText: String,
        timeText: String,
        concessionaire: String,
        highway: String,
        municipality: String,
        amountRaw: String
    ) {
        val amount = parseMoneyInput(amountRaw)
        if (amount == null || amount <= 0.0) {
            _messages.value = null to "Informe um valor válido maior que zero para recuperar a linha."
            return
        }
        val normDate = VeloeTollParser.normalizeDateText(dateText)
        val normTime = VeloeTollParser.normalizeTimeText(timeText)
        val ts = VeloeTollParser.parsePassageTimestamp(normDate, normTime)
        if (ts == null) {
            _messages.value = null to "Data ou horário inválido. Use dd/MM/aaaa e HH:mm."
            return
        }
        if (concessionaire.trim().isEmpty()) {
            _messages.value = null to "Informe a concessionária para recuperar a linha."
            return
        }

        _importDrafts.value = _importDrafts.value.map { doc ->
            if (doc.draftId != draftId) doc
            else {
                val targetLine = doc.unparsedLines.firstOrNull { it.id == unparsedId }
                val recovered = TollPassageDraft(
                    pageNumber = targetLine?.pageNumber ?: 1,
                    passageTimestamp = ts,
                    dateText = normDate,
                    timeText = normTime,
                    concessionaire = concessionaire.trim(),
                    highway = highway.trim().ifBlank { "Não informada" },
                    municipality = municipality.trim().ifBlank { "Não informado" },
                    amount = amount,
                    sourcePdfName = doc.sourceFileName,
                    isPaid = true,
                    isReimbursable = true,
                    isReimbursed = false,
                    isSelectedToSave = true,
                    isManuallyEdited = true
                )
                val updatedPassages = doc.passages + recovered
                val updatedUnparsed = doc.unparsedLines.filterNot { it.id == unparsedId }
                val newStatus = if (updatedPassages.isNotEmpty() && updatedUnparsed.isEmpty()) {
                    TollDocumentStatus.READY
                } else {
                    doc.status
                }
                doc.copy(
                    passages = updatedPassages,
                    unparsedLines = updatedUnparsed,
                    status = newStatus
                )
            }
        }
        _messages.value = "Linha recuperada e adicionada à prévia!" to null
    }

    fun dismissUnparsedLine(draftId: String, unparsedId: String) {
        _importDrafts.value = _importDrafts.value.map { doc ->
            if (doc.draftId != draftId) doc
            else {
                val remainingUnparsed = doc.unparsedLines.filterNot { it.id == unparsedId }
                val newStatus = if (doc.passages.isNotEmpty() && remainingUnparsed.isEmpty()) {
                    TollDocumentStatus.READY
                } else {
                    doc.status
                }
                doc.copy(unparsedLines = remainingUnparsed, status = newStatus)
            }
        }
    }

    fun saveAllReadyDrafts() {
        val currentDrafts = _importDrafts.value
        val saveTargets = currentDrafts.filter { it.canSave }
        if (saveTargets.isEmpty() || _isSavingImport.value) {
            if (saveTargets.isEmpty()) {
                _messages.value = null to "Nenhuma passagem selecionada para salvar."
            }
            return
        }

        _isSavingImport.value = true
        viewModelScope.launch {
            var savedFiles = 0
            var savedPassages = 0
            var lastSavedBatchId: Long? = null
            val remainingDrafts = mutableListOf<TollImportDocumentDraft>()
            val failureNotes = mutableListOf<String>()

            currentDrafts.forEach { draft ->
                if (!draft.canSave) {
                    remainingDrafts.add(draft)
                } else {
                    val result = tollRepository.saveDocumentDraft(draft)
                    result.fold(
                        onSuccess = { batchId ->
                            savedFiles++
                            savedPassages += draft.selectedPassages.size
                            lastSavedBatchId = batchId
                        },
                        onFailure = { err ->
                            failureNotes.add("${draft.sourceFileName}: ${err.message ?: "falha ao salvar"}")
                            remainingDrafts.add(
                                draft.copy(errorMessage = err.message ?: "Erro ao salvar este arquivo.")
                            )
                        }
                    )
                }
            }

            // Mantém somente arquivos com erro pendente (ou limpa se todos os válidos foram salvos e não havia falhas)
            val onlyFailedLeft = remainingDrafts.filter { it.canSave || it.errorMessage != null }
            _importDrafts.value = if (failureNotes.isEmpty() && onlyFailedLeft.isEmpty()) {
                tollRepository.cleanupTempFiles(remainingDrafts)
                emptyList()
            } else {
                remainingDrafts
            }

            if (lastSavedBatchId != null) {
                _selectedBatchId.value = lastSavedBatchId
            }

            _isSavingImport.value = false
            _messages.value = when {
                savedFiles > 0 && failureNotes.isEmpty() ->
                    "$savedFiles lote(s) e $savedPassages passagem(ns) salvos com sucesso!" to null
                savedFiles > 0 && failureNotes.isNotEmpty() ->
                    "$savedFiles lote(s) salvos. Falha em: ${failureNotes.joinToString("; ")}" to null
                else ->
                    null to "Falha ao salvar importação: ${failureNotes.joinToString("; ")}"
            }
        }
    }

    fun saveSingleDraft(draftId: String) {
        val target = _importDrafts.value.firstOrNull { it.draftId == draftId } ?: return
        if (!target.canSave || _isSavingImport.value) {
            _messages.value = null to "Selecione ao menos uma passagem válida neste arquivo para salvar."
            return
        }

        _isSavingImport.value = true
        viewModelScope.launch {
            val result = tollRepository.saveDocumentDraft(target)
            result.fold(
                onSuccess = { batchId ->
                    val remaining = _importDrafts.value.filterNot { it.draftId == draftId }
                    _importDrafts.value = remaining
                    _activePreviewDraftId.value = remaining.firstOrNull()?.draftId
                    _selectedBatchId.value = batchId
                    _messages.value = "Lote '${target.batchCode}' (${target.selectedPassages.size} passagens) salvo!" to null
                },
                onFailure = { err ->
                    _importDrafts.value = _importDrafts.value.map {
                        if (it.draftId == draftId) it.copy(errorMessage = err.message) else it
                    }
                    _messages.value = null to (err.message ?: "Erro ao salvar lote.")
                }
            )
            _isSavingImport.value = false
        }
    }

    fun cancelImportPreview() {
        tollRepository.cleanupTempFiles(_importDrafts.value)
        _importDrafts.value = emptyList()
        _activePreviewDraftId.value = null
        _duplicatePdfPrompts.value = emptyList()
    }

    fun setViewMode(mode: TollViewMode) {
        _viewMode.value = mode
    }

    fun selectWeeklyBatch(batchId: Long) {
        _selectedBatchId.value = batchId
    }

    fun setChartCategory(category: TollChartCategory) {
        _selectedChartCategory.value = category
    }

    fun selectCompareMonths(monthAKey: String?, monthBKey: String?) {
        _compareMonths.value = monthAKey to monthBKey
    }

    fun resolvePassageOrigin(entry: TollEntryEntity): TollPassageOriginInfo {
        return TollAnalyticsEngine.buildPassageOriginInfo(
            entry = entry,
            batches = uiState.value.batches
        )
    }

    fun setSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(searchQuery = query)
    }

    fun setPeriodFilter(period: TollPeriodFilter) {
        _filterState.value = _filterState.value.copy(periodFilter = period)
    }

    fun setCustomDateRange(startMs: Long, endMs: Long) {
        _filterState.value = _filterState.value.copy(
            periodFilter = TollPeriodFilter.CUSTOM,
            customStartMs = minOf(startMs, endMs),
            customEndMs = maxOf(startMs, endMs)
        )
    }

    fun setConcessionaireFilter(concessionaire: String?) {
        _filterState.value = _filterState.value.copy(selectedConcessionaire = concessionaire)
    }

    fun setHighwayFilter(highway: String?) {
        _filterState.value = _filterState.value.copy(selectedHighway = highway)
    }

    fun setMunicipalityFilter(municipality: String?) {
        _filterState.value = _filterState.value.copy(selectedMunicipality = municipality)
    }

    fun setAmountRangeFilter(minRaw: String, maxRaw: String) {
        val minVal = parseMoneyInput(minRaw)
        val maxVal = parseMoneyInput(maxRaw)
        _filterState.value = _filterState.value.copy(
            minAmount = minVal,
            maxAmount = maxVal
        )
    }

    fun clearFilters() {
        _filterState.value = TollFilterState()
    }

    fun openManualTollDialog() {
        tollRepository.cleanupOcrTempFiles()
        _pendingManualDuplicates.value = emptyList()
        val now = System.currentTimeMillis()
        val initial = ManualTollEntryUiState(
            isOpen = true,
            dateText = Formatters.formatShortDate(now),
            timeText = Formatters.formatTimeOnly(now)
        )
        _manualEntryState.value = applyWorkTripMatches(initial, _allTrips.value)
    }

    fun dismissManualTollDialog() {
        _pendingManualDuplicates.value = emptyList()
        _manualEntryState.value = ManualTollEntryUiState()
        tollRepository.cleanupOcrTempFiles()
    }

    fun onManualDateChanged(value: String) {
        _manualEntryState.update { current ->
            val updated = current.copy(
                dateText = value,
                fieldsNeedingReview = current.fieldsNeedingReview - TollManualField.DATE,
                formError = null
            )
            applyWorkTripMatches(updated, _allTrips.value)
        }
    }

    fun onManualTimeChanged(value: String) {
        _manualEntryState.update { current ->
            val updated = current.copy(
                timeText = value,
                fieldsNeedingReview = current.fieldsNeedingReview - TollManualField.TIME,
                formError = null
            )
            applyWorkTripMatches(updated, _allTrips.value)
        }
    }

    fun onManualHighwayChanged(value: String) {
        _manualEntryState.update { current ->
            val updated = current.copy(
                highway = value,
                fieldsNeedingReview = current.fieldsNeedingReview - TollManualField.HIGHWAY,
                formError = null
            )
            applyWorkTripMatches(updated, _allTrips.value)
        }
    }

    fun onManualPlazaChanged(value: String) {
        _manualEntryState.update { current ->
            val updated = current.copy(
                plaza = value,
                fieldsNeedingReview = current.fieldsNeedingReview - TollManualField.PLAZA,
                formError = null
            )
            applyWorkTripMatches(updated, _allTrips.value)
        }
    }

    fun onManualConcessionaireChanged(value: String) {
        _manualEntryState.update { current ->
            val updated = current.copy(
                concessionaire = value,
                fieldsNeedingReview = current.fieldsNeedingReview - TollManualField.CONCESSIONAIRE,
                formError = null
            )
            applyWorkTripMatches(updated, _allTrips.value)
        }
    }

    fun onManualAmountChanged(value: String) {
        _manualEntryState.update { current ->
            current.copy(
                amountRaw = value,
                fieldsNeedingReview = current.fieldsNeedingReview - TollManualField.AMOUNT,
                formError = null
            )
        }
    }

    fun onManualPaymentMethodChanged(method: TollPaymentMethod) {
        _manualEntryState.update { current ->
            current.copy(paymentMethod = method, formError = null)
        }
    }

    fun onManualTripSelected(tripId: Long?) {
        _manualEntryState.update { current ->
            current.copy(
                selectedTripId = tripId,
                hasUserTouchedTripSelection = true,
                formError = null
            )
        }
    }

    fun onManualReimbursableChanged(reimbursable: Boolean) {
        _manualEntryState.update { current ->
            current.copy(isReimbursable = reimbursable, formError = null)
        }
    }

    fun showOcrDetailsDialog() {
        _manualEntryState.update { it.copy(showOcrDetailsDialog = true) }
    }

    fun dismissOcrDetailsDialog() {
        _manualEntryState.update { it.copy(showOcrDetailsDialog = false) }
    }

    fun processManualTicketOcr(
        context: Context,
        uri: Uri,
        tempCameraFile: File? = null
    ) {
        val activeStatus = _manualEntryState.value.ocrStatus
        if (activeStatus == TollOcrStatus.PREPARING_IMAGE || activeStatus == TollOcrStatus.READING_TEXT) {
            TollTicketOcrProcessor.cleanupTempFile(tempCameraFile)
            return
        }

        _manualEntryState.update {
            it.copy(ocrStatus = TollOcrStatus.PREPARING_IMAGE, formError = null)
        }

        viewModelScope.launch {
            val result = try {
                TollTicketOcrProcessor.processImageUri(
                    context = context,
                    uri = uri,
                    deleteTempFileAfter = tempCameraFile,
                    onStageChanged = { stage ->
                        _manualEntryState.update { current ->
                            if (current.isOpen) current.copy(ocrStatus = stage) else current
                        }
                    }
                )
            } finally {
                TollTicketOcrProcessor.cleanupTempFile(tempCameraFile)
                tollRepository.cleanupOcrTempFiles()
            }

            _manualEntryState.update { current ->
                if (!current.isOpen) return@update current
                val updated = current.copy(
                    dateText = result.dateText.ifBlank { current.dateText },
                    timeText = result.timeText.ifBlank { current.timeText },
                    highway = result.highway.ifBlank { current.highway },
                    plaza = result.plaza.ifBlank { current.plaza },
                    concessionaire = result.concessionaire.ifBlank { current.concessionaire },
                    amountRaw = result.amountText.ifBlank { current.amountRaw },
                    paymentMethod = result.paymentMethodHint ?: current.paymentMethod,
                    ocrStatus = result.status,
                    lastOcrResult = result,
                    fieldsNeedingReview = result.fieldsNeedingReview,
                    formError = null
                )
                applyWorkTripMatches(updated, _allTrips.value)
            }
        }
    }

    fun submitManualTollEntry(forceSaveDespiteDuplicate: Boolean = false) {
        val state = _manualEntryState.value
        if (state.isSaving) return

        val normDate = VeloeTollParser.normalizeDateText(state.dateText)
        val normTime = VeloeTollParser.normalizeTimeText(state.timeText)
        val ts = VeloeTollParser.parsePassageTimestamp(normDate, normTime)
        if (ts == null) {
            _manualEntryState.update { it.copy(formError = "Data ou horário inválido. Use dd/MM/aaaa e HH:mm.") }
            return
        }

        val trimmedHighway = state.highway.trim()
        val trimmedPlaza = state.plaza.trim()
        val trimmedConc = state.concessionaire.trim()
        if (trimmedConc.isEmpty()) {
            _manualEntryState.update { it.copy(formError = "Informe a concessionária do pedágio.") }
            return
        }
        if (trimmedHighway.isEmpty() && trimmedPlaza.isEmpty()) {
            _manualEntryState.update { it.copy(formError = "Informe ao menos a rodovia ou a praça de pedágio.") }
            return
        }

        val amount = parseMoneyInput(state.amountRaw)
        if (amount == null || amount <= 0.0) {
            _manualEntryState.update { it.copy(formError = "Informe o valor pago maior que zero.") }
            return
        }

        val matchingTrips = computeMatchingTrips(
            dateText = normDate,
            timeText = normTime,
            concessionaire = trimmedConc,
            highway = trimmedHighway,
            plaza = trimmedPlaza,
            trips = _allTrips.value
        )
        val selectedTripId = state.selectedTripId
        if (selectedTripId != null && matchingTrips.none { it.id == selectedTripId }) {
            _manualEntryState.update {
                it.copy(
                    matchingWorkTrips = matchingTrips,
                    selectedTripId = null,
                    formError = "A data/horário informados não correspondem ao deslocamento selecionado."
                )
            }
            return
        }

        viewModelScope.launch {
            val existingEntries = tollRepository.getAllEntriesSync()
            if (!forceSaveDespiteDuplicate) {
                val conflicts = TollDuplicateDetector.findPotentialDuplicates(
                    dateText = normDate,
                    timeText = normTime,
                    highway = trimmedHighway,
                    plaza = trimmedPlaza,
                    concessionaire = trimmedConc,
                    amount = amount,
                    existingEntries = existingEntries
                )
                if (conflicts.isNotEmpty()) {
                    _pendingManualDuplicates.value = conflicts
                    return@launch
                }
            }

            _manualEntryState.update { it.copy(isSaving = true, formError = null) }
            val saveResult = tollRepository.saveManualTollEntry(
                dateText = normDate,
                timeText = normTime,
                highway = trimmedHighway,
                plaza = trimmedPlaza,
                concessionaire = trimmedConc,
                amount = amount,
                paymentMethod = state.paymentMethod.label,
                tripId = selectedTripId,
                isReimbursable = state.isReimbursable
            )

            saveResult.fold(
                onSuccess = {
                    _pendingManualDuplicates.value = emptyList()
                    _manualEntryState.value = ManualTollEntryUiState()
                    tollRepository.cleanupOcrTempFiles()
                    _messages.value = "Passagem de pedágio registrada manualmente!" to null
                },
                onFailure = { err ->
                    val errText = err.message ?: "Erro ao salvar passagem manual."
                    _manualEntryState.update { it.copy(isSaving = false, formError = errText) }
                    _messages.value = null to errText
                }
            )
        }
    }

    fun dismissManualDuplicateDialog() {
        _pendingManualDuplicates.value = emptyList()
    }

    fun confirmSaveManualDespiteDuplicate() {
        _pendingManualDuplicates.value = emptyList()
        submitManualTollEntry(forceSaveDespiteDuplicate = true)
    }

    fun updateSavedEntry(
        entry: TollEntryEntity,
        dateText: String,
        timeText: String,
        concessionaire: String,
        highway: String,
        municipality: String,
        amountRaw: String,
        isPaid: Boolean,
        isReimbursable: Boolean,
        isReimbursed: Boolean,
        plaza: String = entry.plaza,
        paymentMethod: String = entry.paymentMethod,
        tripId: Long? = entry.tripId
    ) {
        if (_isOperating.value) return
        val amount = parseMoneyInput(amountRaw)
        if (amount == null || amount <= 0.0) {
            _messages.value = null to "Informe um valor válido maior que zero."
            return
        }
        val normDate = VeloeTollParser.normalizeDateText(dateText)
        val normTime = VeloeTollParser.normalizeTimeText(timeText)
        val ts = VeloeTollParser.parsePassageTimestamp(normDate, normTime)
        if (ts == null) {
            _messages.value = null to "Data ou horário inválido. Use dd/MM/aaaa e HH:mm."
            return
        }
        if (concessionaire.trim().isEmpty()) {
            _messages.value = null to "Informe a concessionária."
            return
        }

        _isOperating.value = true
        viewModelScope.launch {
            val result = tollRepository.updateTollEntry(
                entry.copy(
                    passageTimestamp = ts,
                    dateText = normDate,
                    timeText = normTime,
                    concessionaire = concessionaire.trim(),
                    highway = highway.trim().ifBlank { "Não informada" },
                    municipality = if (entry.entryOrigin == "MANUAL") {
                        municipality.trim()
                    } else {
                        municipality.trim().ifBlank { "Não informado" }
                    },
                    plaza = plaza.trim(),
                    paymentMethod = paymentMethod.trim(),
                    tripId = if (entry.entryOrigin == "MANUAL") tripId else entry.tripId,
                    amount = amount,
                    isPaid = isPaid,
                    isReimbursable = isReimbursable,
                    isReimbursed = isReimbursed
                )
            )
            _messages.value = result.fold(
                onSuccess = { "Passagem de pedágio atualizada!" to null },
                onFailure = { null to (it.message ?: "Erro ao atualizar passagem.") }
            )
            _isOperating.value = false
        }
    }

    fun toggleReimbursed(entry: TollEntryEntity) {
        if (_isOperating.value) return
        _isOperating.value = true
        viewModelScope.launch {
            val res = tollRepository.toggleReimbursedStatus(entry)
            _messages.value = res.fold(
                onSuccess = {
                    val label = if (!entry.isReimbursed) "Passagem marcada como reembolsada." else "Reembolso marcado como pendente."
                    label to null
                },
                onFailure = { null to (it.message ?: "Erro ao atualizar reembolso.") }
            )
            _isOperating.value = false
        }
    }

    fun deleteSavedEntry(entryId: Long) {
        if (_isOperating.value) return
        _isOperating.value = true
        viewModelScope.launch {
            val res = tollRepository.deleteTollEntry(entryId)
            _messages.value = res.fold(
                onSuccess = { "Passagem removida do histórico." to null },
                onFailure = { null to (it.message ?: "Erro ao remover passagem.") }
            )
            _isOperating.value = false
        }
    }

    fun deleteBatch(batchId: Long) {
        if (_isOperating.value) return
        _isOperating.value = true
        viewModelScope.launch {
            val res = tollRepository.deleteTollBatch(batchId)
            _messages.value = res.fold(
                onSuccess = { "Lote semanal de pedágio excluído." to null },
                onFailure = { null to (it.message ?: "Erro ao excluir lote.") }
            )
            _isOperating.value = false
        }
    }

    fun markBatchAsReimbursed(batchId: Long) {
        if (_isOperating.value) return
        _isOperating.value = true
        viewModelScope.launch {
            val res = tollRepository.markBatchPendingReimbursed(batchId)
            _messages.value = res.fold(
                onSuccess = { info ->
                    if (info.updatedCount == 0) {
                        "Todas as passagens reembolsáveis deste relatório já estão marcadas como pagas." to null
                    } else {
                        "${info.updatedCount} passagem(ns) pendente(s) (${Formatters.formatCurrency(info.updatedAmount)}) marcada(s) como reembolsada(s)!" to null
                    }
                },
                onFailure = { null to (it.message ?: "Erro ao marcar relatório como reembolsado.") }
            )
            _isOperating.value = false
        }
    }

    fun resolveStoredPdfUri(batch: TollImportBatchEntity): Uri? {
        return tollRepository.resolveStoredPdfUri(batch)
    }

    fun notifyMessage(status: String? = null, error: String? = null) {
        _messages.value = status to error
    }

    fun openAssociateTripDialog(entry: TollEntryEntity) {
        if (entry.tripId != null || entry.associationStatus == TollAssociationStatus.ASSOCIATED) {
            _messages.value = null to "Este pedágio já está associado a uma viagem."
            return
        }
        val ranked = TollTripSuggestionEngine.rankTripsForToll(entry, _allTrips.value)
        val initialSelection = if (ranked.suggestions.size == 1) ranked.suggestions.first().trip.id else null
        _tripAssociationState.value = ManualTollTripAssociationUiState(
            targetToll = entry,
            selectedTripId = initialSelection,
            searchQuery = "",
            showOnlySuggestions = false,
            isConfirmStep = false,
            isSaving = false,
            errorMessage = null
        )
    }

    fun dismissAssociateTripDialog() {
        if (_tripAssociationState.value.isSaving) return
        _tripAssociationState.value = ManualTollTripAssociationUiState()
    }

    fun onAssociationSearchQueryChanged(query: String) {
        _tripAssociationState.update { current ->
            current.copy(searchQuery = query, errorMessage = null)
        }
    }

    fun toggleShowOnlySuggestionsInAssociation(onlySuggestions: Boolean) {
        _tripAssociationState.update { current ->
            current.copy(showOnlySuggestions = onlySuggestions, errorMessage = null)
        }
    }

    fun selectTripForAssociation(tripId: Long) {
        _tripAssociationState.update { current ->
            current.copy(selectedTripId = tripId, errorMessage = null)
        }
    }

    fun requestConfirmTripAssociation() {
        val current = _tripAssociationState.value
        val toll = current.targetToll ?: return
        val tripId = current.selectedTripId
        if (tripId == null) {
            _tripAssociationState.update { it.copy(errorMessage = "Selecione uma viagem antes de continuar.") }
            return
        }
        if (toll.tripId != null || toll.associationStatus == TollAssociationStatus.ASSOCIATED) {
            _tripAssociationState.update { it.copy(errorMessage = "Este pedágio já está associado a uma viagem.") }
            return
        }
        val selected = _allTrips.value.firstOrNull { it.id == tripId && it.deletedAt == null }
        if (selected == null) {
            _tripAssociationState.update { it.copy(errorMessage = "A viagem selecionada não foi encontrada.") }
            return
        }
        _tripAssociationState.update {
            it.copy(isConfirmStep = true, errorMessage = null)
        }
    }

    fun cancelConfirmTripAssociation() {
        if (_tripAssociationState.value.isSaving) return
        _tripAssociationState.update {
            it.copy(isConfirmStep = false, errorMessage = null)
        }
    }

    fun confirmTripAssociation() {
        val current = _tripAssociationState.value
        val toll = current.targetToll ?: return
        val tripId = current.selectedTripId ?: return
        if (current.isSaving) return
        val repo = tripRepository
        if (repo == null) {
            _tripAssociationState.update { it.copy(errorMessage = "Repositório de viagens indisponível.") }
            return
        }

        _tripAssociationState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            val result = repo.assignTollToTripManually(tollId = toll.id, tripId = tripId)
            result.fold(
                onSuccess = {
                    val linkedTrip = _allTrips.value.firstOrNull { it.id == tripId }
                    _tripAssociationState.value = ManualTollTripAssociationUiState()
                    val label = if (linkedTrip != null) {
                        "Pedágio associado à viagem '${linkedTrip.origin} → ${linkedTrip.destination}'."
                    } else {
                        "Pedágio associado à viagem com sucesso!"
                    }
                    _messages.value = label to null
                },
                onFailure = { err ->
                    val errText = err.message ?: "Não foi possível associar o pedágio à viagem."
                    _tripAssociationState.update { it.copy(isSaving = false, errorMessage = errText) }
                    _messages.value = null to errText
                }
            )
        }
    }

    fun clearMessages() {
        _messages.value = null to null
    }

    override fun onCleared() {
        super.onCleared()
        tollRepository.cleanupTempFiles(_importDrafts.value)
        tollRepository.cleanupOcrTempFiles()
    }

    private fun resolveTripAssociationState(
        state: ManualTollTripAssociationUiState,
        allTrips: List<TripEntryEntity>
    ): ManualTollTripAssociationUiState {
        val toll = state.targetToll ?: return state
        val ranked = TollTripSuggestionEngine.rankTripsForToll(toll, allTrips)
        val q = state.searchQuery.trim()
        fun matchesQuery(trip: TripEntryEntity): Boolean {
            if (q.isEmpty()) return true
            val dateStr = Formatters.formatShortDate(trip.startTimestamp)
            val timeStr = Formatters.formatTimeOnly(trip.startTimestamp)
            return trip.origin.contains(q, ignoreCase = true) ||
                trip.destination.contains(q, ignoreCase = true) ||
                trip.purpose.contains(q, ignoreCase = true) ||
                trip.notes.contains(q, ignoreCase = true) ||
                dateStr.contains(q, ignoreCase = true) ||
                timeStr.contains(q, ignoreCase = true)
        }

        val suggestionIds = ranked.suggestions.map { it.trip.id }.toSet()
        val filteredSuggestions = ranked.suggestions.filter { matchesQuery(it.trip) }
        val filteredOthers = ranked.allTrips.filter { it.trip.id !in suggestionIds && matchesQuery(it.trip) }
        val selectedTrip = state.selectedTripId?.let { selId ->
            allTrips.firstOrNull { it.id == selId }
        }

        return state.copy(
            filteredSuggestions = filteredSuggestions,
            filteredOtherTrips = filteredOthers,
            suggestionsCount = ranked.suggestions.size,
            allTripsCount = ranked.allTrips.size,
            selectedTrip = selectedTrip
        )
    }

    private fun applyWorkTripMatches(
        state: ManualTollEntryUiState,
        availableTrips: List<TripEntryEntity>
    ): ManualTollEntryUiState {
        val matches = computeMatchingTrips(
            dateText = state.dateText,
            timeText = state.timeText,
            concessionaire = state.concessionaire,
            highway = state.highway,
            plaza = state.plaza,
            trips = availableTrips
        )
        val resolvedSelectedTripId = if (state.hasUserTouchedTripSelection) {
            state.selectedTripId?.takeIf { selectedId -> matches.any { it.id == selectedId } }
        } else {
            // A sugestão nunca confirma o vínculo: o usuário precisa tocar na viagem.
            null
        }
        return state.copy(
            matchingWorkTrips = matches,
            selectedTripId = resolvedSelectedTripId
        )
    }

    private fun computeMatchingTrips(
        dateText: String,
        timeText: String,
        concessionaire: String,
        highway: String,
        plaza: String,
        trips: List<TripEntryEntity>
    ): List<TripEntryEntity> {
        val normDate = VeloeTollParser.normalizeDateText(dateText)
        val normTime = VeloeTollParser.normalizeTimeText(timeText)
        val timestamp = VeloeTollParser.parsePassageTimestamp(normDate, normTime)
            ?: return emptyList()
        val suggestionInput = TollEntryEntity(
            passageTimestamp = timestamp,
            dateText = normDate,
            timeText = normTime,
            concessionaire = concessionaire,
            highway = highway,
            municipality = "",
            amount = 0.01,
            plaza = plaza,
            entryOrigin = "MANUAL"
        )
        return TollTripSuggestionEngine.rankTripsForToll(suggestionInput, trips)
            .suggestions
            .map { it.trip }
    }

    private fun buildMultiImportSummary(drafts: List<TollImportDocumentDraft>): TollMultiImportSummary {
        if (drafts.isEmpty()) return TollMultiImportSummary()
        return TollMultiImportSummary(
            totalFiles = drafts.size,
            readyFilesCount = drafts.count { it.canSave },
            failedFilesCount = drafts.count {
                it.status == TollDocumentStatus.FAILED_IMAGE_ONLY ||
                    it.status == TollDocumentStatus.FAILED_READ ||
                    it.status == TollDocumentStatus.FAILED_NO_PASSAGES
            },
            totalIdentifiedPassages = drafts.sumOf { it.passages.size },
            totalSelectedPassages = drafts.sumOf { it.selectedPassages.size },
            totalSelectedAmount = TollAnalyticsEngine.sumMoney(drafts.map { it.selectedTotalAmount }),
            totalDuplicatesDetected = drafts.sumOf { it.duplicateCount },
            totalUnparsedLines = drafts.sumOf { it.unparsedLines.size }
        )
    }

    private fun parseMoneyInput(raw: String): Double? {
        val cleaned = raw.trim()
            .replace("R$", "", ignoreCase = true)
            .replace(" ", "")
        if (cleaned.isEmpty()) return null
        val normalized = if (cleaned.contains(",")) {
            cleaned.replace(".", "").replace(",", ".")
        } else {
            cleaned
        }
        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    private data class DbTollBundle(
        val batches: List<TollImportBatchEntity>,
        val entries: List<TollEntryEntity>,
        val history: List<TollReimbursementHistoryEntity>,
        val finishedWorkTrips: List<TripEntryEntity>,
        val allTrips: List<TripEntryEntity>
    )

    private data class UiControls(
        val viewMode: TollViewMode,
        val selectedBatchId: Long?,
        val chartCategory: TollChartCategory,
        val filterState: TollFilterState,
        val compareMonths: Pair<String?, String?>
    )

    private data class ImportUiSlice(
        val drafts: List<TollImportDocumentDraft>,
        val activeDraftId: String?,
        val isExtracting: Boolean,
        val isSaving: Boolean,
        val duplicatePrompts: List<TollDuplicatePdfPrompt>
    )

    private data class ManualAndOpsSlice(
        val isOperating: Boolean,
        val manualState: ManualTollEntryUiState,
        val pendingDuplicates: List<TollDuplicateConflict>,
        val tripAssociationState: ManualTollTripAssociationUiState,
        val messages: Pair<String?, String?>
    )

    class Factory(
        private val tollRepository: TollRepository,
        private val tripRepository: TripRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TollManagementViewModel(
                tollRepository = tollRepository,
                tripRepository = tripRepository
            ) as T
        }
    }
}
