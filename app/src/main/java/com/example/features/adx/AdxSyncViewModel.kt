package com.example.features.adx

import android.content.Context
import android.net.Uri
import com.example.adx.AdxForensicExporter
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.adx.AdxLocalIdentity
import com.example.adx.AdxPackageExporter
import com.example.adx.AdxPairingManager
import com.example.adx.AdxProtocol
import com.example.adx.AdxReceiptProcessor
import com.example.adx.AdxSelectiveRecoveryManager
import com.example.adx.AdxSelectiveRecoveryPhase
import com.example.adx.AdxSelectiveRecoveryPreview
import com.example.adx.AdxSelectiveRecoveryResult
import com.example.adx.HistoricalAdxImportManager
import com.example.adx.HistoricalImportCommitResult
import com.example.adx.HistoricalImportDryRunReport
import com.example.adx.HistoricalImportPhase
import com.example.database.AutovexDatabase
import com.example.database.entity.AdxConsumedReceiptEntity
import com.example.database.entity.AdxCursorStateEntity
import com.example.database.entity.AdxOutboxItemEntity
import com.example.database.entity.AdxPackageHistoryEntity
import com.example.database.entity.AdxPairingKeyEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdxSharePayload(
    val packageId: String,
    val fileName: String,
    val uri: Uri
)

data class PendingVexFinReplace(
    val publicKeySpkiBase64: String,
    val expectedFingerprint: String,
    val peerLabel: String
)

data class HistoricalImportUiState(
    val isDialogOpen: Boolean = false,
    val phase: HistoricalImportPhase = HistoricalImportPhase.AWAITING_FILE,
    val selectedUri: Uri? = null,
    val selectedFileName: String? = null,
    val dryRunReport: HistoricalImportDryRunReport? = null,
    val commitResult: HistoricalImportCommitResult? = null,
    val errorDiagnostic: String? = null,
    val isWorking: Boolean = false
)

data class SelectiveRecoveryUiState(
    val isDialogOpen: Boolean = false,
    val phase: AdxSelectiveRecoveryPhase = AdxSelectiveRecoveryPhase.AWAITING_FILE,
    val selectedUri: Uri? = null,
    val selectedFileName: String? = null,
    val preview: AdxSelectiveRecoveryPreview? = null,
    val commitResult: AdxSelectiveRecoveryResult? = null,
    val errorDiagnostic: String? = null,
    val isWorking: Boolean = false
)

data class AdxSyncUiState(
    val isBusy: Boolean = false,
    val localIdentity: AdxLocalIdentity? = null,
    val trustedVexFinKey: AdxPairingKeyEntity? = null,
    val cursorState: AdxCursorStateEntity? = null,
    val pendingOutboxCount: Int = 0,
    val problematicOutboxItems: List<AdxOutboxItemEntity> = emptyList(),
    val packages: List<AdxPackageHistoryEntity> = emptyList(),
    val receipts: List<AdxConsumedReceiptEntity> = emptyList(),
    val pendingSharePayload: AdxSharePayload? = null,
    val pendingReplaceVexFinRequest: PendingVexFinReplace? = null,
    val historicalImport: HistoricalImportUiState = HistoricalImportUiState(),
    val selectiveRecovery: SelectiveRecoveryUiState = SelectiveRecoveryUiState(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class AdxSyncViewModel(
    private val database: AutovexDatabase,
    private val pairingManager: AdxPairingManager,
    private val packageExporter: AdxPackageExporter,
    private val receiptProcessor: AdxReceiptProcessor,
    private val historicalImportManager: HistoricalAdxImportManager,
    private val selectiveRecoveryManager: AdxSelectiveRecoveryManager? = null
) : ViewModel() {

    private val adxDao = database.adxDao()

    private val _uiState = MutableStateFlow(AdxSyncUiState())
    val uiState: StateFlow<AdxSyncUiState> = _uiState.asStateFlow()

    init {
        observeSyncData()
        ensureLocalIdentity()
    }

    private fun observeSyncData() {
        viewModelScope.launch {
            val coreFlow = combine(
                adxDao.observeCursorState(),
                adxDao.observePendingOutboxCount(),
                adxDao.observeProblematicOutboxItems(),
                adxDao.observeActivePairingKeyByRole(AdxProtocol.ROLE_PEER_VEXFIN)
            ) { cursor, pendingCount, problematic, vexFinKey ->
                QuadState(cursor, pendingCount, problematic, vexFinKey)
            }

            combine(
                coreFlow,
                adxDao.observeAllPackages(),
                adxDao.observeAllConsumedReceipts()
            ) { core, packages, receipts ->
                Triple(core, packages, receipts)
            }.collect { (core, packages, receipts) ->
                _uiState.update { state ->
                    state.copy(
                        cursorState = core.cursor,
                        pendingOutboxCount = core.pendingCount,
                        problematicOutboxItems = core.problematic,
                        trustedVexFinKey = core.vexFinKey,
                        packages = packages,
                        receipts = receipts
                    )
                }
            }
        }
    }

    private fun ensureLocalIdentity() {
        viewModelScope.launch {
            runCatching { pairingManager.ensureLocalIdentity() }
                .onSuccess { identity ->
                    _uiState.update { it.copy(localIdentity = identity) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(errorMessage = "Falha ao inicializar identidade criptográfica do AUTOVEX: ${err.message}")
                    }
                }
        }
    }

    fun openHistoricalImportPanel() {
        if (_uiState.value.historicalImport.isWorking) return
        _uiState.update {
            it.copy(
                historicalImport = HistoricalImportUiState(
                    isDialogOpen = true,
                    phase = HistoricalImportPhase.AWAITING_FILE
                )
            )
        }
    }

    fun dismissHistoricalImportPanel() {
        if (_uiState.value.historicalImport.isWorking) return
        _uiState.update {
            it.copy(historicalImport = HistoricalImportUiState(isDialogOpen = false))
        }
    }

    fun selectHistoricalBackupUri(uri: Uri, displayName: String) {
        if (_uiState.value.historicalImport.isWorking || _uiState.value.isBusy) return
        val label = displayName.ifBlank { "autovex_backup.json" }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    historicalImport = HistoricalImportUiState(
                        isDialogOpen = true,
                        phase = HistoricalImportPhase.VALIDATING,
                        selectedUri = uri,
                        selectedFileName = label,
                        dryRunReport = null,
                        commitResult = null,
                        errorDiagnostic = null,
                        isWorking = true
                    )
                )
            }
            val result = historicalImportManager.analyzeFromUri(
                uri = uri,
                displayName = label,
                onPhase = { phase ->
                    _uiState.update { s ->
                        s.copy(historicalImport = s.historicalImport.copy(phase = phase))
                    }
                }
            )
            result.onSuccess { report ->
                _uiState.update { s ->
                    s.copy(
                        historicalImport = s.historicalImport.copy(
                            isDialogOpen = true,
                            phase = HistoricalImportPhase.READY_FOR_CONFIRMATION,
                            dryRunReport = report,
                            commitResult = null,
                            errorDiagnostic = null,
                            isWorking = false
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update { s ->
                    s.copy(
                        historicalImport = s.historicalImport.copy(
                            isDialogOpen = true,
                            phase = HistoricalImportPhase.FAILED,
                            dryRunReport = null,
                            commitResult = null,
                            errorDiagnostic = err.message ?: "Falha na validação/simulação do backup histórico.",
                            isWorking = false
                        )
                    )
                }
            }
        }
    }

    fun resimulateHistoricalImport() {
        val current = _uiState.value.historicalImport
        val uri = current.selectedUri ?: return
        selectHistoricalBackupUri(uri, current.selectedFileName ?: "autovex_backup.json")
    }

    fun confirmHistoricalImport() {
        val hist = _uiState.value.historicalImport
        val uri = hist.selectedUri ?: return
        val report = hist.dryRunReport ?: return
        if (hist.isWorking || _uiState.value.isBusy) return
        if (hist.phase != HistoricalImportPhase.READY_FOR_CONFIRMATION || !report.canConfirm) {
            return
        }

        viewModelScope.launch {
            _uiState.update { s ->
                s.copy(
                    isBusy = true,
                    statusMessage = null,
                    errorMessage = null,
                    historicalImport = s.historicalImport.copy(
                        phase = HistoricalImportPhase.IMPORTING,
                        errorDiagnostic = null,
                        isWorking = true
                    )
                )
            }

            val result = historicalImportManager.importFromUri(
                uri = uri,
                displayName = hist.selectedFileName ?: report.sourceLabel,
                createSafetyBackup = true,
                onPhase = { phase ->
                    _uiState.update { s ->
                        s.copy(historicalImport = s.historicalImport.copy(phase = phase))
                    }
                }
            )

            result.onSuccess { commit ->
                _uiState.update { s ->
                    s.copy(
                        isBusy = false,
                        statusMessage = "Importação histórica v${commit.sourceSchemaVersion} concluída: ${commit.insertedCount} inserido(s), ${commit.reusedExistingCount} já existente(s), ${commit.totalActiveFinancialCoreInDb} registros prontos para pacote FULL.",
                        historicalImport = s.historicalImport.copy(
                            isDialogOpen = true,
                            phase = HistoricalImportPhase.COMPLETED,
                            commitResult = commit,
                            errorDiagnostic = null,
                            isWorking = false
                        )
                    )
                }
            }.onFailure { err ->
                val detail = err.message ?: "Erro transacional ao importar backup histórico."
                _uiState.update { s ->
                    s.copy(
                        isBusy = false,
                        errorMessage = detail,
                        historicalImport = s.historicalImport.copy(
                            isDialogOpen = true,
                            phase = HistoricalImportPhase.FAILED,
                            commitResult = null,
                            errorDiagnostic = detail,
                            isWorking = false
                        )
                    )
                }
            }
        }
    }

    fun openSelectiveRecoveryPanel() {
        if (_uiState.value.selectiveRecovery.isWorking) return
        _uiState.update {
            it.copy(
                selectiveRecovery = SelectiveRecoveryUiState(
                    isDialogOpen = true,
                    phase = AdxSelectiveRecoveryPhase.AWAITING_FILE
                )
            )
        }
    }

    fun dismissSelectiveRecoveryPanel() {
        if (_uiState.value.selectiveRecovery.isWorking) return
        _uiState.update {
            it.copy(selectiveRecovery = SelectiveRecoveryUiState(isDialogOpen = false))
        }
    }

    fun selectSelectiveRecoveryUri(uri: Uri, displayName: String) {
        val manager = selectiveRecoveryManager ?: return
        if (_uiState.value.selectiveRecovery.isWorking || _uiState.value.isBusy) return
        val label = displayName.ifBlank { "pacote_adx_full.adx" }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectiveRecovery = SelectiveRecoveryUiState(
                        isDialogOpen = true,
                        phase = AdxSelectiveRecoveryPhase.VALIDATING,
                        selectedUri = uri,
                        selectedFileName = label,
                        preview = null,
                        commitResult = null,
                        errorDiagnostic = null,
                        isWorking = true
                    )
                )
            }
            val result = manager.analyzeFromUri(
                uri = uri,
                displayName = label,
                onPhase = { phase ->
                    _uiState.update { s ->
                        s.copy(selectiveRecovery = s.selectiveRecovery.copy(phase = phase))
                    }
                }
            )
            result.onSuccess { preview ->
                _uiState.update { s ->
                    s.copy(
                        selectiveRecovery = s.selectiveRecovery.copy(
                            isDialogOpen = true,
                            phase = AdxSelectiveRecoveryPhase.READY_FOR_CONFIRMATION,
                            preview = preview,
                            commitResult = null,
                            errorDiagnostic = null,
                            isWorking = false
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update { s ->
                    s.copy(
                        selectiveRecovery = s.selectiveRecovery.copy(
                            isDialogOpen = true,
                            phase = AdxSelectiveRecoveryPhase.FAILED,
                            preview = null,
                            commitResult = null,
                            errorDiagnostic = err.message ?: "Falha na validação do pacote .adx FULL.",
                            isWorking = false
                        )
                    )
                }
            }
        }
    }

    fun reanalyzeSelectiveRecovery() {
        val current = _uiState.value.selectiveRecovery
        val uri = current.selectedUri ?: return
        selectSelectiveRecoveryUri(uri, current.selectedFileName ?: "pacote_adx_full.adx")
    }

    fun confirmSelectiveRecovery() {
        val manager = selectiveRecoveryManager ?: return
        val sel = _uiState.value.selectiveRecovery
        val uri = sel.selectedUri ?: return
        val preview = sel.preview ?: return
        if (sel.isWorking || _uiState.value.isBusy) return
        if (sel.phase != AdxSelectiveRecoveryPhase.READY_FOR_CONFIRMATION || !preview.canExecute) {
            return
        }

        viewModelScope.launch {
            _uiState.update { s ->
                s.copy(
                    isBusy = true,
                    statusMessage = null,
                    errorMessage = null,
                    selectiveRecovery = s.selectiveRecovery.copy(
                        phase = AdxSelectiveRecoveryPhase.COMMITTING,
                        errorDiagnostic = null,
                        isWorking = true
                    )
                )
            }
            val result = manager.executeFromUri(
                uri = uri,
                displayName = sel.selectedFileName ?: preview.packageMetadata.sourceLabel,
                onPhase = { phase ->
                    _uiState.update { s ->
                        s.copy(selectiveRecovery = s.selectiveRecovery.copy(phase = phase))
                    }
                }
            )
            result.onSuccess { commit ->
                val summary = if (commit.idempotentNoOp) {
                    "Recuperação pontual verificada: todos os 8 registros de 04/12/2026 já estavam íntegros no banco."
                } else {
                    "Recuperação pontual 04/12/2026 concluída: ${commit.insertedTripsCount} viagens, ${commit.insertedTollsCount} pedágios, ${commit.insertedRevenuesCount} receitas."
                }
                _uiState.update { s ->
                    s.copy(
                        isBusy = false,
                        statusMessage = summary,
                        selectiveRecovery = s.selectiveRecovery.copy(
                            isDialogOpen = true,
                            phase = AdxSelectiveRecoveryPhase.COMPLETED,
                            commitResult = commit,
                            errorDiagnostic = null,
                            isWorking = false
                        )
                    )
                }
            }.onFailure { err ->
                val detail = err.message ?: "Erro transacional na recuperação pontual ADX."
                _uiState.update { s ->
                    s.copy(
                        isBusy = false,
                        errorMessage = detail,
                        selectiveRecovery = s.selectiveRecovery.copy(
                            isDialogOpen = true,
                            phase = AdxSelectiveRecoveryPhase.FAILED,
                            commitResult = null,
                            errorDiagnostic = detail,
                            isWorking = false
                        )
                    )
                }
            }
        }
    }

    fun generateFullPackage() {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
            packageExporter.exportFullPackage()
                .onSuccess { result ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            statusMessage = "Pacote FULL gerado e assinado (${result.packageFile.name}). Compartilhe com o VexFin e aguarde o recibo."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.message ?: "Erro ao gerar pacote FULL ADX."
                        )
                    }
                }
        }
    }

    fun generateIncrementalPackage(includeRejectedAndConflicts: Boolean = false) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
            packageExporter.exportIncrementalPackage(includeRejectedAndConflicts = includeRejectedAndConflicts)
                .onSuccess { result ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            statusMessage = if (includeRejectedAndConflicts) {
                                "Pacote INCREMENTAL (com itens com erro/conflito) gerado (${result.packageFile.name})."
                            } else {
                                "Pacote INCREMENTAL gerado (${result.packageFile.name}). Cursor confirmado permanece inalterado até o recibo."
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.message ?: "Erro ao gerar pacote INCREMENTAL ADX."
                        )
                    }
                }
        }
    }

    fun generateIncrementalPackageWithErrors() {
        generateIncrementalPackage(includeRejectedAndConflicts = true)
    }

    fun prepareSharePackage(pkg: AdxPackageHistoryEntity) {
        viewModelScope.launch {
            val uri = packageExporter.resolvePackageShareUri(pkg)
            if (uri == null) {
                _uiState.update {
                    it.copy(errorMessage = "Arquivo do pacote '${pkg.fileName}' não encontrado ou inacessível no armazenamento privado.")
                }
                return@launch
            }
            packageExporter.markPackageShared(pkg.packageId)
            _uiState.update {
                it.copy(
                    pendingSharePayload = AdxSharePayload(
                        packageId = pkg.packageId,
                        fileName = pkg.fileName,
                        uri = uri
                    )
                )
            }
        }
    }

    fun consumePendingShare() {
        _uiState.update { it.copy(pendingSharePayload = null) }
    }

    fun importReceiptFromUri(uri: Uri) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
            receiptProcessor.processReceiptFromUri(uri)
                .onSuccess { result ->
                    val cursorMsg = if (result.newConfirmedCursor > result.previousConfirmedCursor) {
                        "Cursor confirmado avançou de #${result.previousConfirmedCursor} para #${result.newConfirmedCursor}."
                    } else {
                        "Cursor confirmado mantido em #${result.newConfirmedCursor}."
                    }
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            statusMessage = "Recibo ${result.overallStatus} validado. $cursorMsg (${result.diagnosticSummary})"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.message ?: "Recibo .adxreceipt.json rejeitado."
                        )
                    }
                }
        }
    }

    fun requestRegisterVexFinKey(
        publicKeySpkiBase64: String,
        expectedFingerprint: String,
        peerLabel: String = AdxProtocol.DESTINATION_APP_VEXFIN
    ) {
        if (_uiState.value.isBusy) return
        val existing = _uiState.value.trustedVexFinKey
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
            val attempt = pairingManager.registerTrustedVexFinKey(
                publicKeySpkiBase64 = publicKeySpkiBase64,
                expectedFingerprint = expectedFingerprint,
                peerLabel = peerLabel,
                allowReplaceExisting = false
            )
            attempt.onSuccess { paired ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = "Chave confiável do VexFin pareada (${paired.fingerprintSha256.take(12)}...)."
                    )
                }
            }.onFailure { err ->
                if (existing != null && err is IllegalStateException) {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            pendingReplaceVexFinRequest = PendingVexFinReplace(
                                publicKeySpkiBase64 = publicKeySpkiBase64,
                                expectedFingerprint = expectedFingerprint,
                                peerLabel = peerLabel
                            )
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.message ?: "Falha ao registrar chave do VexFin."
                        )
                    }
                }
            }
        }
    }

    fun confirmReplaceVexFinKey() {
        val pending = _uiState.value.pendingReplaceVexFinRequest ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    pendingReplaceVexFinRequest = null,
                    statusMessage = null,
                    errorMessage = null
                )
            }
            pairingManager.registerTrustedVexFinKey(
                publicKeySpkiBase64 = pending.publicKeySpkiBase64,
                expectedFingerprint = pending.expectedFingerprint,
                peerLabel = pending.peerLabel,
                allowReplaceExisting = true
            ).onSuccess { paired ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = "Chave confiável do VexFin substituída (${paired.fingerprintSha256.take(12)}...). Chave anterior revogada."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = err.message ?: "Falha ao substituir chave do VexFin."
                    )
                }
            }
        }
    }

    fun cancelReplaceVexFinKey() {
        _uiState.update { it.copy(pendingReplaceVexFinRequest = null) }
    }

    fun revokeTrustedVexFinKey() {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
            pairingManager.revokeTrustedVexFinKey()
                .onSuccess { revoked ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            statusMessage = if (revoked) {
                                "Chave confiável do VexFin revogada. Novos recibos exigirão novo pareamento."
                            } else {
                                "Nenhuma chave ativa do VexFin para revogar."
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.message ?: "Falha ao revogar chave do VexFin."
                        )
                    }
                }
        }
    }

    fun requeueProblematicItems() {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
            runCatching { adxDao.requeueRejectedAndConflictItems() }
                .onSuccess { count ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            statusMessage = if (count > 0) {
                                "$count item(ns) reenfileirado(s) como PENDING para próximo pacote INCREMENTAL."
                            } else {
                                "Nenhum item rejeitado ou em conflito para reenfileirar."
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.message ?: "Falha ao reenfileirar pendências."
                        )
                    }
                }
        }
    }

    fun notifyInfo(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun exportErrorDiagnosticReport() {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
            packageExporter.exportErrorDiagnosticReport()
                .onSuccess { file ->
                    val uri = packageExporter.resolveDiagnosticFileShareUri(file)
                    if (uri != null) {
                        _uiState.update {
                            it.copy(
                                isBusy = false,
                                pendingSharePayload = AdxSharePayload(
                                    packageId = "diagnostic-${file.name}",
                                    fileName = file.name,
                                    uri = uri
                                ),
                                statusMessage = "Relatório de diagnóstico de erros gerado (${file.name}). Compartilhe para análise."
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isBusy = false,
                                errorMessage = "Falha ao gerar URI de compartilhamento do relatório de erros."
                            )
                        }
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.message ?: "Erro ao exportar relatório de diagnóstico de erros."
                        )
                    }
                }
        }
    }

        fun exportForensicAudit(context: Context) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = null, errorMessage = null) }
            AdxForensicExporter.exportForensicAuditZip(context)
                .onSuccess { result ->
                    val uri = AdxForensicExporter.resolveForensicShareUri(context, result.forensicZipFile)
                    if (uri != null) {
                        _uiState.update {
                            it.copy(
                                isBusy = false,
                                pendingSharePayload = AdxSharePayload(
                                    packageId = "forensic-${result.originalPackageName}",
                                    fileName = result.forensicZipFile.name,
                                    uri = uri
                                ),
                                statusMessage = "Pacote forense gerado de '${result.originalPackageName}' (${result.originalPackageSizeBytes / 1024} KB). Compartilhe o ZIP de auditoria."
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isBusy = false,
                                errorMessage = "Falha ao gerar URI de compartilhamento para o pacote forense."
                            )
                        }
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.message ?: "Erro ao gerar exportação forense ADX."
                        )
                    }
                }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private data class QuadState(
        val cursor: AdxCursorStateEntity?,
        val pendingCount: Int,
        val problematic: List<AdxOutboxItemEntity>,
        val vexFinKey: AdxPairingKeyEntity?
    )

    class Factory(
        private val database: AutovexDatabase,
        private val pairingManager: AdxPairingManager,
        private val packageExporter: AdxPackageExporter,
        private val receiptProcessor: AdxReceiptProcessor,
        private val historicalImportManager: HistoricalAdxImportManager,
        private val selectiveRecoveryManager: AdxSelectiveRecoveryManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AdxSyncViewModel(
                database = database,
                pairingManager = pairingManager,
                packageExporter = packageExporter,
                receiptProcessor = receiptProcessor,
                historicalImportManager = historicalImportManager,
                selectiveRecoveryManager = selectiveRecoveryManager
            ) as T
        }
    }
}
