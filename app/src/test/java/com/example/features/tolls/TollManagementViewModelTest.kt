package com.example.features.tolls

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.core.ocr.TollTicketOcrProcessor
import com.example.data.repository.FinancialRepositoryImpl
import com.example.data.repository.FuelRepositoryImpl
import com.example.data.repository.MaintenanceRepositoryImpl
import com.example.data.repository.TollRepositoryImpl
import com.example.data.repository.TripRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.database.entity.TripEntryEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.TollDocumentStatus
import com.example.domain.model.TollOcrStatus
import com.example.domain.model.TollPaymentMethod
import com.example.domain.model.TollReportReimbursementStatus
import com.example.domain.model.TollViewMode
import com.example.domain.model.VeloeTollParser
import com.example.features.financial.FinancialUiState
import com.example.features.financial.FinancialViewModel
import com.example.ui.theme.AutovexTheme
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp")
class TollManagementViewModelTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var tollRepository: TollRepositoryImpl
    private lateinit var tripRepository: TripRepositoryImpl
    private lateinit var fuelRepository: FuelRepositoryImpl
    private lateinit var financialViewModel: FinancialViewModel
    private lateinit var viewModel: TollManagementViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        PDFBoxResourceLoader.init(context)
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(Runnable::run)
            .setTransactionExecutor(Runnable::run)
            .build()
        val preferencesManager = PreferencesManager(context)
        val vehicleRepo = VehicleRepositoryImpl(database, preferencesManager)
        fuelRepository = FuelRepositoryImpl(database)
        val maintenanceRepo = MaintenanceRepositoryImpl(database)
        val financialRepo = FinancialRepositoryImpl(database)
        tollRepository = TollRepositoryImpl(context, database)
        tripRepository = TripRepositoryImpl(database)

        runBlocking<Unit> {
            database.vehicleDao().insertOrUpdate(
                VehicleEntity(
                    id = 1L,
                    brand = "AUTOVEX",
                    model = "GT",
                    year = 2026,
                    plate = "AVX-2026",
                    initialOdometer = 10000.0,
                    currentOdometer = 11000.0
                )
            )
            fuelRepository.addFuelEntry(
                FuelEntryEntity(
                    timestamp = 1_700_000_000_000L,
                    odometer = 11000.0,
                    liters = 50.0,
                    pricePerLiter = 6.0,
                    totalPrice = 300.0,
                    fuelType = "Gasolina Comum",
                    isFullTank = true
                )
            )
        }

        viewModel = TollManagementViewModel(tollRepository, tripRepository)
        financialViewModel = FinancialViewModel(
            vehicleRepository = vehicleRepo,
            fuelRepository = fuelRepository,
            maintenanceRepository = maintenanceRepo,
            financialRepository = financialRepo,
            tollRepository = tollRepository
        )
    }

    @After
    fun tearDown() {
        File(context.filesDir, "autovex_toll_pdfs").deleteRecursively()
        File(context.cacheDir, "toll_pdf_drafts").deleteRecursively()
        File(context.cacheDir, "ocr_temp").deleteRecursively()
        database.close()
        Dispatchers.resetMain()
    }

    private suspend fun awaitTollState(predicate: (TollManagementUiState) -> Boolean): TollManagementUiState =
        withTimeout(10_000L) {
            viewModel.uiState.first { !it.isLoading && predicate(it) }
        }

    private suspend fun awaitFinState(predicate: (FinancialUiState) -> Boolean): FinancialUiState =
        withTimeout(10_000L) {
            financialViewModel.uiState.first { !it.isLoading && predicate(it) }
        }

    private fun buildPdfBytes(pagesLines: List<List<String>>): ByteArray {
        PDDocument().use { doc ->
            pagesLines.forEach { lines ->
                val page = PDPage()
                doc.addPage(page)
                PDPageContentStream(doc, page).use { cs ->
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA, 10f)
                    cs.newLineAtOffset(40f, 750f)
                    lines.forEachIndexed { idx, line ->
                        if (idx > 0) cs.newLineAtOffset(0f, -15f)
                        cs.showText(line)
                    }
                    cs.endText()
                }
            }
            val baos = ByteArrayOutputStream()
            doc.save(baos)
            return baos.toByteArray()
        }
    }

    private fun registerPdfUri(uriString: String, bytes: ByteArray): Uri {
        val uri = Uri.parse(uriString)
        Shadows.shadowOf(context.contentResolver).registerInputStream(
            uri,
            ByteArrayInputStream(bytes)
        )
        return uri
    }

    @Test
    fun cancelPreview_doesNotPersistAnythingAndDeletesTempFiles() = runBlocking {
        val collectJob = launch(testDispatcher) { viewModel.uiState.collect {} }
        awaitTollState { true }

        val validPdf = buildPdfBytes(
            listOf(listOf("01/04/2026 08:00 CCR AutoBAn S.A. SP-348 Jundiai - SP R$ 13,40"))
        )
        val uri = registerPdfUri("content://veloe.test/semana1.pdf", validPdf)

        viewModel.processSelectedPdfUris(listOf(uri))
        val afterExtract = awaitTollState { !it.isExtractingPdfs && it.importDrafts.size == 1 }
        assertEquals(1, afterExtract.importDrafts.size)

        viewModel.cancelImportPreview()
        awaitTollState { it.importDrafts.isEmpty() }

        assertTrue(viewModel.uiState.value.importDrafts.isEmpty())
        assertTrue(tollRepository.getAllBatchesSync().isEmpty())
        assertTrue(tollRepository.getAllEntriesSync().isEmpty())
        collectJob.cancel()
    }

    @Test
    fun multiPdfFlow_handlesFailedFileRemovalEditRecoverySaveAndFinancialIsolation() = runBlocking {
        val collectTolls = launch(testDispatcher) { viewModel.uiState.collect {} }
        val collectFin = launch(testDispatcher) { financialViewModel.uiState.collect {} }
        val initialFin = awaitFinState { it.report.realCostPerKm != null }

        val initialCostPerKm = initialFin.report.realCostPerKm!!
        assertEquals(0.30, initialCostPerKm, 0.001)

        val validPdf = buildPdfBytes(
            listOf(
                listOf(
                    "01/04/2026 08:00 CCR AutoBAn S.A. SP-348 Jundiai - SP R$ 13,40",
                    "02/04/2026 Linha sem valor completo - Jundiai - SP"
                )
            )
        )
        val imageOnlyPdf = buildPdfBytes(listOf(emptyList()))

        val uriValid = registerPdfUri("content://veloe.test/semana_ok.pdf", validPdf)
        val uriImageOnly = registerPdfUri("content://veloe.test/escaneado.pdf", imageOnlyPdf)

        viewModel.processSelectedPdfUris(listOf(uriValid, uriImageOnly))
        val previewState = awaitTollState { !it.isExtractingPdfs && it.importDrafts.size == 2 }
        assertEquals(2, previewState.importDrafts.size)
        val okDraft = previewState.importDrafts[0]
        val badDraft = previewState.importDrafts[1]
        assertEquals(TollDocumentStatus.WARNING_UNPARSED, okDraft.status)
        assertEquals(TollDocumentStatus.FAILED_IMAGE_ONLY, badDraft.status)
        assertEquals(1, okDraft.unparsedLines.size)

        // Remove arquivo com falha antes de salvar
        viewModel.removeDraftFromPreview(badDraft.draftId)
        val afterRemove = awaitTollState { it.importDrafts.size == 1 }
        assertEquals(1, afterRemove.importDrafts.size)

        // Recupera linha não interpretada manualmente
        val lineId = okDraft.unparsedLines.first().id
        viewModel.recoverUnparsedLine(
            draftId = okDraft.draftId,
            unparsedId = lineId,
            dateText = "02/04/2026",
            timeText = "09:15",
            concessionaire = "Ecovias S.A.",
            highway = "SP-160",
            municipality = "Cubatão",
            amountRaw = "36,80"
        )
        val afterRecover = awaitTollState { it.importDrafts.firstOrNull()?.passages?.size == 2 }
        assertEquals(2, afterRecover.importDrafts.first().passages.size)

        // Edita passagem existente na prévia
        val firstPassage = afterRecover.importDrafts.first().passages.first()
        viewModel.editDraftPassage(
            draftId = okDraft.draftId,
            draftItemId = firstPassage.draftItemId,
            dateText = "01/04/2026",
            timeText = "08:05",
            concessionaire = "CCR AutoBAn S.A.",
            highway = "SP-348",
            municipality = "Jundiaí",
            amountRaw = "15,00",
            isPaid = true,
            isReimbursable = true
        )
        awaitTollState {
            it.importDrafts.firstOrNull()?.passages?.firstOrNull()?.amount == 15.0
        }

        // Salva lote no Room e verifica preservação do PDF privado
        viewModel.saveAllReadyDrafts()
        awaitTollState { !it.isSavingImport && it.importDrafts.isEmpty() && it.batches.size == 1 }

        assertTrue(viewModel.uiState.value.importDrafts.isEmpty())
        val batches = tollRepository.getAllBatchesSync()
        val entries = tollRepository.getAllEntriesSync()
        assertEquals(1, batches.size)
        assertEquals(2, entries.size)
        assertTrue(File(batches.first().storedPdfPath).exists())

        // Financeiro exibe os pedágios reembolsáveis, mas NÃO altera Custo Real / km!
        val finState = awaitFinState { it.reimbursableTolls.totalCount == 2 }
        assertEquals(51.80, finState.reimbursableTolls.reimbursableAmount, 0.001)
        assertEquals(51.80, finState.reimbursableTolls.pendingReimbursementAmount, 0.001)
        assertEquals(initialCostPerKm, finState.report.realCostPerKm!!, 0.0001)

        // Marca 1 passagem como reembolsada no Financeiro e valida atualização reativa
        val targetEntry = entries.first { it.amount == 15.0 }
        financialViewModel.toggleTollReimbursed(targetEntry)
        val finAfterToggle = awaitFinState { it.reimbursableTolls.reimbursedAmount == 15.0 }
        assertEquals(15.0, finAfterToggle.reimbursableTolls.reimbursedAmount, 0.001)
        assertEquals(36.80, finAfterToggle.reimbursableTolls.pendingReimbursementAmount, 0.001)

        // Alterna para Visão Consolidada e testa filtros + busca
        viewModel.setViewMode(TollViewMode.CONSOLIDATED)
        viewModel.setSearchQuery("Cubatão")
        val filteredState = awaitTollState { it.viewMode == TollViewMode.CONSOLIDATED && it.filteredEntries.size == 1 }
        assertEquals(1, filteredState.filteredEntries.size)
        viewModel.clearFilters()
        val clearedState = awaitTollState { it.filteredEntries.size == 2 }
        assertEquals(2, clearedState.filteredEntries.size)

        // Exclui lote completo e confirma remoção das passagens + arquivo privado
        val batchPath = batches.first().storedPdfPath
        viewModel.deleteBatch(batches.first().id)
        awaitTollState { !it.isOperating && it.batches.isEmpty() }
        assertTrue(tollRepository.getAllBatches().first().isEmpty())
        assertTrue(tollRepository.getAllEntriesSync().isEmpty())
        assertFalse(File(batchPath).exists())

        collectTolls.cancel()
        collectFin.cancel()
    }

    @Test
    fun batchReimbursement_updatesOnlyPendingPassagesPreservesAlreadyReimbursedAndUpdatesFinancialWithoutDuplicates() = runBlocking {
        val collectTolls = launch(testDispatcher) { viewModel.uiState.collect {} }
        val collectFin = launch(testDispatcher) { financialViewModel.uiState.collect {} }
        awaitTollState { true }
        awaitFinState { true }

        // Gera PDF semanal com 18 passagens + linha de Total Geral no fechamento (não pode virar passagem)
        val lines = mutableListOf("VELOE EXTRATO SEMANAL", "Periodo: 01/04/2026 a 07/04/2026")
        for (i in 1..15) {
            val day = i.toString().padStart(2, '0')
            val hour = (7 + (i % 10)).toString().padStart(2, '0')
            lines.add("01/04/2026 $hour:$day CCR AutoBAn S.A. SP-348 Jundiai - SP R$ 10,00")
        }
        lines.add("02/04/2026 08:10 Ecovias S.A. SP-160 Cubatao - SP R$ 12,50")
        lines.add("03/04/2026 09:20 Rota das Bandeiras S.A. SP-065 Itatiba - SP R$ 15,00")
        lines.add("04/04/2026 10:30 Renovias S.A. SP-340 Jaguariuna - SP R$ 15,00")
        lines.add("Total Geral do Extrato R$ 192,50")

        val uri = registerPdfUri("content://veloe.test/relatorio_18.pdf", buildPdfBytes(listOf(lines)))
        viewModel.processSelectedPdfUris(listOf(uri))
        val extracted = awaitTollState { !it.isExtractingPdfs && it.importDrafts.size == 1 }

        val draft = extracted.importDrafts.single()
        assertEquals(18, draft.passages.size)
        assertTrue(draft.unparsedLines.isEmpty())
        assertEquals(192.50, draft.reportedTotalAmount!!, 0.001)

        viewModel.saveAllReadyDrafts()
        awaitTollState { !it.isSavingImport && it.importDrafts.isEmpty() && it.selectedWeeklySummary != null }

        val batch = tollRepository.getAllBatchesSync().single()
        val savedEntries = tollRepository.getAllEntriesSync()
        assertEquals(18, savedEntries.size)

        // Estado inicial: Aguardando reembolso
        assertEquals(
            TollReportReimbursementStatus.AWAITING_REIMBURSEMENT,
            viewModel.uiState.value.selectedWeeklySummary!!.reimbursementStatus
        )

        // Marca as 15 passagens de R$ 10,00 individualmente como reembolsadas
        val fifteenAlreadyPaid = savedEntries.filter { it.amount == 10.0 }
        assertEquals(15, fifteenAlreadyPaid.size)
        fifteenAlreadyPaid.forEach { entry ->
            tollRepository.toggleReimbursedStatus(entry)
        }
        val partialState = awaitTollState { it.selectedWeeklySummary?.reimbursedCount == 15 }

        val updatedBeforeBatch = tollRepository.getAllEntriesSync()
        val originalUpdatedAtMap = updatedBeforeBatch.filter { it.isReimbursed }.associate { it.id to it.updatedAt }

        val partialSummary = partialState.selectedWeeklySummary!!
        assertEquals(TollReportReimbursementStatus.PARTIALLY_REIMBURSED, partialSummary.reimbursementStatus)
        assertEquals(15, partialSummary.reimbursedCount)
        assertEquals(3, partialSummary.pendingReimbursementCount)
        assertEquals(42.50, partialSummary.pendingReimbursementAmount, 0.001)
        assertEquals(150.0, partialSummary.reimbursedAmount, 0.001)

        val financialBefore = awaitFinState { it.reimbursableTolls.reimbursedAmount == 150.0 }
        assertEquals(150.0, financialBefore.reimbursableTolls.reimbursedAmount, 0.001)
        assertEquals(42.50, financialBefore.reimbursableTolls.pendingReimbursementAmount, 0.001)
        val financialEntriesCountBefore = database.financialDao().getAllListSync().size

        // Executa marcação em lote no relatório
        viewModel.markBatchAsReimbursed(batch.id)
        val finalState = awaitTollState { !it.isOperating && it.selectedWeeklySummary?.reimbursedCount == 18 }

        // Todas as 18 agora reembolsadas -> Totalmente reembolsado
        val finalSummary = finalState.selectedWeeklySummary!!
        assertEquals(TollReportReimbursementStatus.FULLY_REIMBURSED, finalSummary.reimbursementStatus)
        assertEquals(18, finalSummary.reimbursedCount)
        assertEquals(0, finalSummary.pendingReimbursementCount)
        assertEquals(0.0, finalSummary.pendingReimbursementAmount, 0.001)
        assertEquals(192.50, finalSummary.reimbursedAmount, 0.001)

        val finalEntries = tollRepository.getAllEntriesSync()
        finalEntries.filter { it.id in originalUpdatedAtMap.keys }.forEach { preserved ->
            assertEquals(originalUpdatedAtMap[preserved.id], preserved.updatedAt)
            assertTrue(preserved.isReimbursed)
        }
        assertEquals(192.50, finalEntries.sumOf { it.amount }, 0.001)
        assertEquals(financialEntriesCountBefore, database.financialDao().getAllListSync().size)
        val finAfterBatch = awaitFinState { it.reimbursableTolls.reimbursedAmount == 192.50 }
        assertEquals(192.50, finAfterBatch.reimbursableTolls.reimbursedAmount, 0.001)
        assertEquals(0.0, finAfterBatch.reimbursableTolls.pendingReimbursementAmount, 0.001)

        // Transação em lote inexistente falha de forma atômica sem alterar nenhum registro
        val missingBatchResult = tollRepository.markBatchPendingReimbursed(999_999L)
        assertTrue(missingBatchResult.isFailure)

        collectTolls.cancel()
        collectFin.cancel()
    }

    @Test
    fun batchReimburseDialog_cancelLeavesEntriesPending_andConfirmUpdatesAllPending() = runBlocking {
        val collectJob = launch(testDispatcher) { viewModel.uiState.collect {} }
        awaitTollState { true }

        val pdfBytes = buildPdfBytes(
            listOf(
                listOf(
                    "01/04/2026 08:00 CCR AutoBAn S.A. SP-348 Jundiai - SP R$ 13,40",
                    "02/04/2026 09:00 Ecovias S.A. SP-160 Cubatao - SP R$ 29,10",
                    "Total R$ 42,50"
                )
            )
        )
        val uri = registerPdfUri("content://veloe.test/semana_dialog.pdf", pdfBytes)
        viewModel.processSelectedPdfUris(listOf(uri))
        awaitTollState { !it.isExtractingPdfs && it.importDrafts.size == 1 }
        viewModel.saveAllReadyDrafts()
        awaitTollState { !it.isSavingImport && it.importDrafts.isEmpty() && it.selectedWeeklySummary != null }

        composeRule.setContent {
            val state = viewModel.uiState.collectAsStateWithLifecycle().value
            AutovexTheme {
                TollManagementScreen(
                    uiState = state,
                    onProcessPdfUris = viewModel::processSelectedPdfUris,
                    onSelectPreviewDraft = viewModel::selectPreviewDraft,
                    onRemovePreviewDraft = viewModel::removeDraftFromPreview,
                    onToggleDraftPassage = viewModel::togglePassageSelection,
                    onEditDraftPassage = viewModel::editDraftPassage,
                    onRecoverUnparsedLine = viewModel::recoverUnparsedLine,
                    onDismissUnparsedLine = viewModel::dismissUnparsedLine,
                    onSaveSingleDraft = viewModel::saveSingleDraft,
                    onSaveAllDrafts = viewModel::saveAllReadyDrafts,
                    onCancelImport = viewModel::cancelImportPreview,
                    onSetViewMode = viewModel::setViewMode,
                    onSelectWeeklyBatch = viewModel::selectWeeklyBatch,
                    onSelectChartCategory = viewModel::setChartCategory,
                    onSearchQueryChange = viewModel::setSearchQuery,
                    onSelectPeriodFilter = viewModel::setPeriodFilter,
                    onSetCustomDateRange = viewModel::setCustomDateRange,
                    onSelectConcessionaire = viewModel::setConcessionaireFilter,
                    onSelectHighway = viewModel::setHighwayFilter,
                    onSelectMunicipality = viewModel::setMunicipalityFilter,
                    onApplyAmountRange = viewModel::setAmountRangeFilter,
                    onClearFilters = viewModel::clearFilters,
                    onUpdateSavedEntry = viewModel::updateSavedEntry,
                    onToggleReimbursed = viewModel::toggleReimbursed,
                    onDeleteSavedEntry = viewModel::deleteSavedEntry,
                    onDeleteBatch = viewModel::deleteBatch,
                    onResolveStoredPdfUri = viewModel::resolveStoredPdfUri,
                    onNotifyMessage = viewModel::notifyMessage,
                    onDismissMessage = viewModel::clearMessages,
                    onNavigateBack = {},
                    onMarkBatchReimbursed = viewModel::markBatchAsReimbursed
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("toll_scroll_container")
            .performScrollToNode(hasAnyDescendant(hasTestTag("btn_mark_report_reimbursed")))
        composeRule.onNodeWithTag("btn_mark_report_reimbursed").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_confirm_batch_reimburse").assertIsDisplayed()
        composeRule.onNodeWithText("Confirma marcar todas as passagens pendentes deste relatório como reembolso pago?").assertIsDisplayed()

        // Cancelar não altera nenhuma passagem
        composeRule.onNodeWithTag("btn_cancel_batch_reimburse").performClick()
        composeRule.waitForIdle()
        assertEquals(2, viewModel.uiState.value.selectedWeeklySummary!!.pendingReimbursementCount)
        assertEquals(TollReportReimbursementStatus.AWAITING_REIMBURSEMENT, viewModel.uiState.value.selectedWeeklySummary!!.reimbursementStatus)

        // Confirmar marca todas as passagens pendentes
        composeRule.onNodeWithTag("toll_scroll_container")
            .performScrollToNode(hasAnyDescendant(hasTestTag("btn_mark_report_reimbursed")))
        composeRule.onNodeWithTag("btn_mark_report_reimbursed").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_confirm_batch_reimburse").performClick()
        composeRule.waitForIdle()

        val afterConfirm = awaitTollState { !it.isOperating && it.selectedWeeklySummary?.reimbursedCount == 2 }
        assertEquals(0, afterConfirm.selectedWeeklySummary!!.pendingReimbursementCount)
        assertEquals(2, afterConfirm.selectedWeeklySummary!!.reimbursedCount)
        assertEquals(TollReportReimbursementStatus.FULLY_REIMBURSED, afterConfirm.selectedWeeklySummary!!.reimbursementStatus)

        collectJob.cancel()
    }

    @Test
    fun reimbursementAuditHistory_recordsIndividualToggleReversalAndBatchWithoutSyntheticLegacyHistory() = runBlocking {
        val collectJob = launch(testDispatcher) { viewModel.uiState.collect {} }
        awaitTollState { true }

        // 1. Insere registro legado pré-existente já reembolsado sem reimbursedAt
        val tsLegacy = VeloeTollParser.parsePassageTimestamp("01/03/2026", "08:00")!!
        val legacyBatchId = database.tollDao().insertBatch(
            TollImportBatchEntity(
                batchCode = "LEG-001",
                sourceFileName = "legado.pdf",
                sourceFileSha256 = "sha_legado",
                storedPdfPath = "",
                weekStartMs = tsLegacy,
                weekEndMs = tsLegacy,
                weekLabel = "Sem Legado",
                pageCount = 1,
                importedAt = 1_700_000_000_000L
            )
        )
        val legacyEntryId = database.tollDao().insertEntry(
            TollEntryEntity(
                batchId = legacyBatchId,
                batchCode = "LEG-001",
                sourcePdfName = "legado.pdf",
                passageTimestamp = tsLegacy,
                dateText = "01/03/2026",
                timeText = "08:00",
                concessionaire = "CCR Legado",
                highway = "SP-348",
                municipality = "Jundiaí",
                amount = 12.00,
                isPaid = true,
                isReimbursable = true,
                isReimbursed = true,
                reimbursedAt = null
            )
        )
        awaitTollState { it.batches.any { b -> b.batchCode == "LEG-001" } }

        // Histórico não deve fabricar registros sintéticos para dados legados
        assertTrue(database.tollDao().getAllReimbursementHistoryListSync().isEmpty())
        val legacyEntry = tollRepository.getAllEntriesSync().first { it.id == legacyEntryId }
        assertNull(legacyEntry.reimbursedAt)
        val origin = viewModel.resolvePassageOrigin(legacyEntry)
        assertEquals("legado.pdf", origin.sourcePdfName)
        assertEquals("LEG-001", origin.batchCode)

        // 2. Importa novo extrato com 2 passagens e testa alteração individual, reversão e alteração em lote
        val pdfBytes = buildPdfBytes(
            listOf(
                listOf(
                    "01/04/2026 08:00 CCR AutoBAn S.A. SP-348 Jundiai - SP R$ 13,40",
                    "02/04/2026 09:00 Ecovias S.A. SP-160 Cubatao - SP R$ 20,00",
                    "Total R$ 33,40"
                )
            )
        )
        val uri = registerPdfUri("content://veloe.test/semana_hist.pdf", pdfBytes)
        viewModel.processSelectedPdfUris(listOf(uri))
        awaitTollState { !it.isExtractingPdfs && it.importDrafts.size == 1 }
        viewModel.saveAllReadyDrafts()
        awaitTollState { !it.isSavingImport && it.batches.any { b -> b.sourceFileName == "semana_hist.pdf" } }

        val newBatch = tollRepository.getAllBatchesSync().first { it.sourceFileName == "semana_hist.pdf" }
        val newEntries = tollRepository.getAllEntriesSync().filter { it.batchId == newBatch.id }
        val firstEntry = newEntries.first { it.amount == 13.40 }

        // Individual: false -> true
        viewModel.toggleReimbursed(firstEntry)
        awaitTollState { it.reimbursementHistory.size == 1 }
        val afterMark = tollRepository.getAllEntriesSync().first { it.id == firstEntry.id }
        assertTrue(afterMark.isReimbursed)
        assertNotNull(afterMark.reimbursedAt)

        // Reversão individual: true -> false
        viewModel.toggleReimbursed(afterMark)
        awaitTollState { it.reimbursementHistory.size == 2 }
        val afterUnmark = tollRepository.getAllEntriesSync().first { it.id == firstEntry.id }
        assertFalse(afterUnmark.isReimbursed)
        assertNull(afterUnmark.reimbursedAt)

        // Em lote: deve atualizar ambas as passagens pendentes com operationType = BATCH
        viewModel.markBatchAsReimbursed(newBatch.id)
        awaitTollState { !it.isOperating && it.reimbursementHistory.size == 4 }

        val history = database.tollDao().getAllReimbursementHistoryListSync()
        assertEquals(4, history.size)
        assertEquals(2, history.count { it.operationType == "INDIVIDUAL" })
        assertEquals(2, history.count { it.operationType == "BATCH" })
        assertTrue(history.any { it.previousReimbursed && !it.newReimbursed && it.tollEntryId == firstEntry.id })

        collectJob.cancel()
    }

    @Test
    fun duplicatePdfProtection_blocksDuplicateUntilConfirmedAndAllowsSameNameWithDifferentContent() = runBlocking {
        val collectJob = launch(testDispatcher) { viewModel.uiState.collect {} }
        awaitTollState { true }

        val pdfA = buildPdfBytes(
            listOf(listOf("01/04/2026 08:00 CCR AutoBAn S.A. SP-348 Jundiai - SP R$ 13,40"))
        )
        val uriA = registerPdfUri("content://veloe.test/semana_dup.pdf", pdfA)
        viewModel.processSelectedPdfUris(listOf(uriA))
        awaitTollState { !it.isExtractingPdfs && it.importDrafts.size == 1 }
        assertNull(viewModel.uiState.value.activeDuplicatePdfPrompt)
        viewModel.saveAllReadyDrafts()
        awaitTollState { !it.isSavingImport && it.importDrafts.isEmpty() && it.batches.size == 1 }

        // 1. Mesmo conteúdo -> dispara alerta de duplicidade e cancelar remove o rascunho
        val uriARepeat = registerPdfUri("content://veloe.test/semana_dup_copia.pdf", pdfA)
        viewModel.processSelectedPdfUris(listOf(uriARepeat))
        val afterDup = awaitTollState { !it.isExtractingPdfs && it.activeDuplicatePdfPrompt != null }
        val dupPrompt = afterDup.activeDuplicatePdfPrompt
        assertNotNull(dupPrompt)
        assertEquals("semana_dup.pdf", dupPrompt!!.existingFileName)

        viewModel.cancelDuplicatePdfImport(dupPrompt.draftId)
        val afterCancelDup = awaitTollState { it.activeDuplicatePdfPrompt == null && it.importDrafts.isEmpty() }
        assertNull(afterCancelDup.activeDuplicatePdfPrompt)
        assertTrue(afterCancelDup.importDrafts.isEmpty())

        // 2. Prosseguir deliberadamente fecha alerta e mantém na prévia
        val uriARepeat2 = registerPdfUri("content://veloe.test/semana_dup_copia_2.pdf", pdfA)
        viewModel.processSelectedPdfUris(listOf(uriARepeat2))
        val afterDup2 = awaitTollState { !it.isExtractingPdfs && it.activeDuplicatePdfPrompt != null }
        val dupPrompt2 = afterDup2.activeDuplicatePdfPrompt!!
        viewModel.proceedWithDuplicatePdfImport(dupPrompt2.draftId)
        val afterProceed = awaitTollState { it.activeDuplicatePdfPrompt == null && it.importDrafts.size == 1 }
        assertNull(afterProceed.activeDuplicatePdfPrompt)
        assertEquals(1, afterProceed.importDrafts.size)
        viewModel.cancelImportPreview()
        awaitTollState { it.importDrafts.isEmpty() }

        // 3. Mesmo nome ("semana_dup.pdf"), porém conteúdo diferente -> NÃO pode ser tratado como duplicado
        val pdfDifferentSameName = buildPdfBytes(
            listOf(listOf("15/04/2026 14:20 Ecovias S.A. SP-160 Cubatao - SP R$ 36,80"))
        )
        val uriSameNameDifferent = registerPdfUri("content://veloe.test/other/semana_dup.pdf", pdfDifferentSameName)
        viewModel.processSelectedPdfUris(listOf(uriSameNameDifferent))
        val afterDiff = awaitTollState { !it.isExtractingPdfs && it.importDrafts.size == 1 }
        assertNull(afterDiff.activeDuplicatePdfPrompt)
        assertEquals(1, afterDiff.importDrafts.size)

        collectJob.cancel()
    }

    @Test
    fun deleteBatchAndPassageOriginDialogs_displayDetailsAndDeleteWithoutOrphans() = runBlocking {
        val collectJob = launch(testDispatcher) { viewModel.uiState.collect {} }
        awaitTollState { true }

        val pdfBytes = buildPdfBytes(
            listOf(
                listOf(
                    "01/04/2026 08:00 CCR AutoBAn S.A. SP-348 Jundiai - SP R$ 13,40",
                    "Total R$ 13,40"
                )
            )
        )
        val uri = registerPdfUri("content://veloe.test/auditoria_ui.pdf", pdfBytes)
        viewModel.processSelectedPdfUris(listOf(uri))
        awaitTollState { !it.isExtractingPdfs && it.importDrafts.size == 1 }
        viewModel.saveAllReadyDrafts()
        awaitTollState { !it.isSavingImport && it.batches.size == 1 }

        val batch = tollRepository.getAllBatchesSync().single()
        val entry = tollRepository.getAllEntriesSync().single()
        viewModel.toggleReimbursed(entry)
        awaitTollState { it.reimbursementHistory.size == 1 }

        val financialCountBefore = database.financialDao().getAllListSync().size

        composeRule.setContent {
            val state = viewModel.uiState.collectAsStateWithLifecycle().value
            AutovexTheme {
                TollManagementScreen(
                    uiState = state,
                    onProcessPdfUris = viewModel::processSelectedPdfUris,
                    onSelectPreviewDraft = viewModel::selectPreviewDraft,
                    onRemovePreviewDraft = viewModel::removeDraftFromPreview,
                    onToggleDraftPassage = viewModel::togglePassageSelection,
                    onEditDraftPassage = viewModel::editDraftPassage,
                    onRecoverUnparsedLine = viewModel::recoverUnparsedLine,
                    onDismissUnparsedLine = viewModel::dismissUnparsedLine,
                    onSaveSingleDraft = viewModel::saveSingleDraft,
                    onSaveAllDrafts = viewModel::saveAllReadyDrafts,
                    onCancelImport = viewModel::cancelImportPreview,
                    onSetViewMode = viewModel::setViewMode,
                    onSelectWeeklyBatch = viewModel::selectWeeklyBatch,
                    onSelectChartCategory = viewModel::setChartCategory,
                    onSearchQueryChange = viewModel::setSearchQuery,
                    onSelectPeriodFilter = viewModel::setPeriodFilter,
                    onSetCustomDateRange = viewModel::setCustomDateRange,
                    onSelectConcessionaire = viewModel::setConcessionaireFilter,
                    onSelectHighway = viewModel::setHighwayFilter,
                    onSelectMunicipality = viewModel::setMunicipalityFilter,
                    onApplyAmountRange = viewModel::setAmountRangeFilter,
                    onClearFilters = viewModel::clearFilters,
                    onUpdateSavedEntry = viewModel::updateSavedEntry,
                    onToggleReimbursed = viewModel::toggleReimbursed,
                    onDeleteSavedEntry = viewModel::deleteSavedEntry,
                    onDeleteBatch = viewModel::deleteBatch,
                    onResolveStoredPdfUri = viewModel::resolveStoredPdfUri,
                    onNotifyMessage = viewModel::notifyMessage,
                    onDismissMessage = viewModel::clearMessages,
                    onNavigateBack = {},
                    onMarkBatchReimbursed = viewModel::markBatchAsReimbursed,
                    onSelectCompareMonths = viewModel::selectCompareMonths,
                    onCancelDuplicatePdf = viewModel::cancelDuplicatePdfImport,
                    onProceedDuplicatePdf = viewModel::proceedWithDuplicatePdfImport,
                    onResolvePassageOrigin = viewModel::resolvePassageOrigin
                )
            }
        }
        composeRule.waitForIdle()

        // Painel inteligente e histórico de alterações devem existir
        composeRule.onNodeWithTag("toll_smart_reimbursement_dashboard").assertIsDisplayed()

        // Abre origem da passagem
        composeRule.onNodeWithTag("toll_scroll_container")
            .performScrollToNode(hasAnyDescendant(hasTestTag("btn_origin_toll_${entry.id}")))
        composeRule.onNodeWithTag("btn_origin_toll_${entry.id}").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_passage_origin").assertIsDisplayed()
        composeRule.onNodeWithText("PDF de origem: auditoria_ui.pdf").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_close_passage_origin").performClick()
        composeRule.waitForIdle()

        // Abre diálogo detalhado de exclusão do relatório
        composeRule.onNodeWithTag("toll_scroll_container")
            .performScrollToNode(hasAnyDescendant(hasTestTag("btn_delete_batch_${batch.id}")))
        composeRule.onNodeWithTag("btn_delete_batch_${batch.id}").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_delete_toll_batch").assertIsDisplayed()
        composeRule.onNodeWithText("Arquivo PDF: auditoria_ui.pdf").assertIsDisplayed()
        composeRule.onNodeWithText("Passagens vinculadas: 1").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_confirm_delete_toll_batch").performClick()
        composeRule.waitForIdle()

        awaitTollState { !it.isOperating && it.batches.isEmpty() }

        assertTrue(tollRepository.getAllBatchesSync().isEmpty())
        assertTrue(tollRepository.getAllEntriesSync().isEmpty())
        assertTrue(database.tollDao().getAllReimbursementHistoryListSync().isEmpty())
        assertEquals(financialCountBefore, database.financialDao().getAllListSync().size)

        collectJob.cancel()
    }

    @Test
    fun ocrTempFile_isDeletedInFinallyAndOnDismiss_withoutDeletingGalleryOriginals() = runBlocking {
        val tempFile = File(TollTicketOcrProcessor.getTempOcrDir(context), "temp_ticket.jpg")
        tempFile.writeBytes(byteArrayOf(1, 2, 3, 4))
        assertTrue(tempFile.exists())

        val invalidUri = Uri.fromFile(tempFile)
        val result = TollTicketOcrProcessor.processImageUri(
            context = context,
            uri = invalidUri,
            deleteTempFileAfter = tempFile
        )
        assertEquals(TollOcrStatus.FAILED, result.status)
        assertFalse("Temp OCR camera file must be deleted after processing", tempFile.exists())

        // Original photo outside ocr_temp must NEVER be deleted
        val galleryDir = File(context.cacheDir, "user_gallery_sim").apply { mkdirs() }
        val galleryOriginal = File(galleryDir, "ticket_galeria.jpg").apply { writeBytes(byteArrayOf(5, 6, 7)) }
        val galleryResult = TollTicketOcrProcessor.processImageUri(
            context = context,
            uri = Uri.fromFile(galleryOriginal),
            deleteTempFileAfter = null
        )
        assertEquals(TollOcrStatus.FAILED, galleryResult.status)
        assertTrue("Gallery original must never be deleted", galleryOriginal.exists())
        galleryDir.deleteRecursively()

        // Any leftover temp file inside ocr_temp is cleaned on dialog dismiss
        val orphanTemp = File(TollTicketOcrProcessor.getTempOcrDir(context), "orphan.jpg").apply { writeText("temp") }
        assertTrue(orphanTemp.exists())
        viewModel.openManualTollDialog()
        viewModel.dismissManualTollDialog()
        assertFalse(orphanTemp.exists())
    }

    @Test
    fun manualTollEntry_uiDuplicateTripAssociationAndFinancialIsolation_workEndToEnd() = runBlocking {
        val collectTolls = launch(testDispatcher) { viewModel.uiState.collect {} }
        val collectFin = launch(testDispatcher) { financialViewModel.uiState.collect {} }
        val initialFin = awaitFinState { it.report.realCostPerKm != null }
        val initialCostPerKm = initialFin.report.realCostPerKm!!

        // Pre-seed: 1 finished TRABALHO trip matching 15/06/2025 10:00..11:00
        val tripStart = VeloeTollParser.parsePassageTimestamp("15/06/2025", "10:00")!!
        val tripEnd = VeloeTollParser.parsePassageTimestamp("15/06/2025", "11:00")!!
        val trip1Id = database.tripDao().insert(
            TripEntryEntity(
                vehicleId = 1L,
                startTimestamp = tripStart,
                endTimestamp = tripEnd,
                origin = "Campinas",
                destination = "Jundiaí",
                startOdometer = 10500.0,
                endOdometer = 10550.0,
                purpose = "TRABALHO",
                ratePerKm = 1.00
            )
        )
        awaitTollState { it.finishedWorkTrips.any { t -> t.id == trip1Id } }

        composeRule.setContent {
            val state = viewModel.uiState.collectAsStateWithLifecycle().value
            AutovexTheme(motionEnabledOverride = false) {
                TollManagementScreen(
                    uiState = state,
                    onProcessPdfUris = viewModel::processSelectedPdfUris,
                    onSelectPreviewDraft = viewModel::selectPreviewDraft,
                    onRemovePreviewDraft = viewModel::removeDraftFromPreview,
                    onToggleDraftPassage = viewModel::togglePassageSelection,
                    onEditDraftPassage = viewModel::editDraftPassage,
                    onRecoverUnparsedLine = viewModel::recoverUnparsedLine,
                    onDismissUnparsedLine = viewModel::dismissUnparsedLine,
                    onSaveSingleDraft = viewModel::saveSingleDraft,
                    onSaveAllDrafts = viewModel::saveAllReadyDrafts,
                    onCancelImport = viewModel::cancelImportPreview,
                    onSetViewMode = viewModel::setViewMode,
                    onSelectWeeklyBatch = viewModel::selectWeeklyBatch,
                    onSelectChartCategory = viewModel::setChartCategory,
                    onSearchQueryChange = viewModel::setSearchQuery,
                    onSelectPeriodFilter = viewModel::setPeriodFilter,
                    onSetCustomDateRange = viewModel::setCustomDateRange,
                    onSelectConcessionaire = viewModel::setConcessionaireFilter,
                    onSelectHighway = viewModel::setHighwayFilter,
                    onSelectMunicipality = viewModel::setMunicipalityFilter,
                    onApplyAmountRange = viewModel::setAmountRangeFilter,
                    onClearFilters = viewModel::clearFilters,
                    onUpdateSavedEntry = viewModel::updateSavedEntry,
                    onToggleReimbursed = viewModel::toggleReimbursed,
                    onDeleteSavedEntry = viewModel::deleteSavedEntry,
                    onDeleteBatch = viewModel::deleteBatch,
                    onResolveStoredPdfUri = viewModel::resolveStoredPdfUri,
                    onNotifyMessage = viewModel::notifyMessage,
                    onDismissMessage = viewModel::clearMessages,
                    onNavigateBack = {},
                    onOpenManualTollDialog = viewModel::openManualTollDialog,
                    onDismissManualTollDialog = viewModel::dismissManualTollDialog,
                    onManualDateChanged = viewModel::onManualDateChanged,
                    onManualTimeChanged = viewModel::onManualTimeChanged,
                    onManualHighwayChanged = viewModel::onManualHighwayChanged,
                    onManualPlazaChanged = viewModel::onManualPlazaChanged,
                    onManualConcessionaireChanged = viewModel::onManualConcessionaireChanged,
                    onManualAmountChanged = viewModel::onManualAmountChanged,
                    onManualPaymentMethodChanged = viewModel::onManualPaymentMethodChanged,
                    onManualTripSelected = viewModel::onManualTripSelected,
                    onManualReimbursableChanged = viewModel::onManualReimbursableChanged,
                    onSubmitManualToll = { viewModel.submitManualTollEntry() },
                    onDismissManualDuplicateDialog = viewModel::dismissManualDuplicateDialog,
                    onConfirmSaveManualDespiteDuplicate = viewModel::confirmSaveManualDespiteDuplicate
                )
            }
        }
        composeRule.waitForIdle()

        // Open manual toll dialog from TollManagementScreen button
        composeRule.onNodeWithTag("btn_add_manual_toll").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_manual_toll_entry").assertIsDisplayed()

        // Fill fields matching trip1
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("input_manual_toll_date"))).performTextReplacement("15/06/2025")
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("input_manual_toll_time"))).performTextReplacement("10:25")
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("input_manual_toll_concessionaire"))).performTextReplacement("CCR AutoBAn")
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("input_manual_toll_highway"))).performTextReplacement("SP-348")
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("input_manual_toll_plaza"))).performTextReplacement("Itupeva")
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("input_manual_toll_amount"))).performTextReplacement("13,40")
        composeRule.onNodeWithTag("chip_payment_PIX").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Unique match auto-selects trip1Id
        assertEquals(trip1Id, viewModel.uiState.value.manualEntryState.selectedTripId)

        // Save manual toll
        composeRule.onNodeWithTag("btn_save_manual_toll").performClick()
        val afterFirstSave = awaitTollState { !it.manualEntryState.isOpen && it.filteredEntries.size == 1 }

        val savedManual = afterFirstSave.filteredEntries.single()
        assertEquals("MANUAL", savedManual.entryOrigin)
        assertNull(savedManual.batchId)
        assertEquals("Itupeva", savedManual.plaza)
        assertEquals("PIX", savedManual.paymentMethod)
        assertEquals(trip1Id, savedManual.tripId)
        assertEquals(13.40, savedManual.amount, 0.001)

        // Visible in Financial dashboard without contaminating realCostPerKm
        val finAfterManual = awaitFinState { it.reimbursableTolls.totalCount == 1 }
        assertEquals(13.40, finAfterManual.reimbursableTolls.pendingReimbursementAmount, 0.001)
        assertEquals(initialCostPerKm, finAfterManual.report.realCostPerKm!!, 0.0001)

        // Submit matching passage again -> triggers duplicate dialog
        viewModel.openManualTollDialog()
        viewModel.onManualDateChanged("15/06/2025")
        viewModel.onManualTimeChanged("10:27")
        viewModel.onManualConcessionaireChanged("CCR AutoBAn")
        viewModel.onManualHighwayChanged("SP-348")
        viewModel.onManualPlazaChanged("Itupeva")
        viewModel.onManualAmountChanged("13,40")
        viewModel.submitManualTollEntry()
        val dupState = awaitTollState { it.pendingManualDuplicateConflicts.isNotEmpty() }
        assertEquals(1, dupState.pendingManualDuplicateConflicts.size)

        // Cancel duplicate keeps total entries == 1
        viewModel.dismissManualDuplicateDialog()
        awaitTollState { it.pendingManualDuplicateConflicts.isEmpty() }
        assertEquals(1, tollRepository.getAllEntriesSync().size)

        // Explicit unlinked ("Sem vínculo") when >1 overlapping trips exist, preserved across retroactive reassociation
        val trip2Id = database.tripDao().insert(
            TripEntryEntity(
                vehicleId = 1L,
                startTimestamp = tripStart,
                endTimestamp = tripEnd,
                origin = "Jundiaí",
                destination = "Louveira",
                startOdometer = 10550.0,
                endOdometer = 10580.0,
                purpose = "TRABALHO",
                ratePerKm = 1.00
            )
        )
        awaitTollState { it.finishedWorkTrips.any { t -> t.id == trip2Id } }

        viewModel.onManualDateChanged("15/06/2025")
        viewModel.onManualTimeChanged("10:45")
        viewModel.onManualPlazaChanged("Valinhos")
        val ambiguousState = awaitTollState { it.manualEntryState.matchingWorkTrips.size == 2 }
        // Must NOT guess when >1 work trip matches
        assertNull(ambiguousState.manualEntryState.selectedTripId)

        viewModel.submitManualTollEntry()
        val afterSecondSave = awaitTollState { !it.manualEntryState.isOpen && it.filteredEntries.size == 2 }
        val unlinkedManual = afterSecondSave.filteredEntries.first { it.plaza == "Valinhos" }
        assertNull(unlinkedManual.tripId)

        // Retroactive Veloe reassociation must preserve the unlinked manual entry as null
        tripRepository.reassociateTollsRetroactively()
        val rechecked = tollRepository.getAllEntriesSync().first { it.id == unlinkedManual.id }
        assertNull("Unlinked manual toll must stay unlinked after retroactive reassociation", rechecked.tripId)

        collectTolls.cancel()
        collectFin.cancel()
    }
}
