package com.example.features.tolls

import android.app.Application
import android.content.Context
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
import com.example.adx.AdxCryptoManager
import com.example.adx.AdxPackageExporter
import com.example.adx.AdxPairingManager
import com.example.adx.AdxProtocol
import com.example.adx.TestAdxKeyProvider
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.TollRepositoryImpl
import com.example.data.repository.TripRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.SyncUuidGenerator
import com.example.database.TollAssociationStatus
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.database.entity.TripEntryEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.TollTripSuggestionEngine
import com.example.domain.model.Vehicle
import com.example.ui.theme.AutovexTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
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
import org.robolectric.annotation.Config
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TreeMap
import java.util.zip.ZipFile

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp")
class TollManualTripAssociationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var tollRepository: TollRepositoryImpl
    private lateinit var tripRepository: TripRepositoryImpl
    private lateinit var keyProvider: TestAdxKeyProvider
    private lateinit var pairingManager: AdxPairingManager
    private lateinit var exporter: AdxPackageExporter
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        preferencesManager = PreferencesManager(context)
        TripRepositoryImpl.clearManualAssignments()
        runBlocking {
            val stale = preferencesManager.getManuallyAssignedTollIdsSync()
            if (stale.isNotEmpty()) {
                preferencesManager.removeManuallyAssignedTolls(stale)
            }
        }
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(Runnable::run)
            .setTransactionExecutor(Runnable::run)
            .build()
        tollRepository = TollRepositoryImpl(context, database, preferencesManager)
        tripRepository = TripRepositoryImpl(database, preferencesManager)
        keyProvider = TestAdxKeyProvider()
        pairingManager = AdxPairingManager(database, keyProvider)
        tempDir = File(context.cacheDir, "manual_toll_assoc_test_${System.nanoTime()}").apply { mkdirs() }
        exporter = AdxPackageExporter(context, database, keyProvider, pairingManager, File(tempDir, "adx_pkgs"))

        runBlocking {
            VehicleRepositoryImpl(database, preferencesManager).saveVehicle(
                Vehicle(
                    id = 1L,
                    brand = "AUTOVEX",
                    model = "Sport Hybrid",
                    year = 2026,
                    plate = "AVX-2026",
                    initialOdometer = 10000.0,
                    currentOdometer = 11500.0
                )
            )
        }
    }

    @After
    fun tearDown() {
        runBlocking {
            TripRepositoryImpl.clearManualAssignments()
            val persisted = preferencesManager.getManuallyAssignedTollIdsSync()
            if (persisted.isNotEmpty()) {
                preferencesManager.removeManuallyAssignedTolls(persisted)
            }
        }
        database.close()
        tempDir.deleteRecursively()
        Dispatchers.resetMain()
    }

    private fun parseTs(dateTime: String): Long =
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).parse(dateTime)!!.time

    private fun readZipEntries(zipFile: File): TreeMap<String, String> {
        val result = TreeMap<String, String>()
        ZipFile(zipFile).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                result[entry.name] = zip.getInputStream(entry).readBytes().toString(Charsets.UTF_8)
            }
        }
        return result
    }

    private suspend fun seedBatch(batchCode: String = "VELOE-2026-12", pdfName: String = "extrato_veloe.pdf"): Long {
        return database.tollDao().insertBatch(
            TollImportBatchEntity(
                vehicleId = 1L,
                batchCode = batchCode,
                sourceFileName = pdfName,
                sourceFileSha256 = "sha_${batchCode}",
                storedPdfPath = "",
                weekStartMs = parseTs("01/12/2026 00:00"),
                weekEndMs = parseTs("07/12/2026 23:59"),
                weekLabel = "01/12 a 07/12/2026",
                pageCount = 1,
                importedAt = parseTs("04/12/2026 12:00"),
                syncUuid = SyncUuidGenerator.newUuid()
            )
        )
    }

    private suspend fun seedTrip(
        origin: String,
        destination: String,
        startStr: String,
        endStr: String?,
        startKm: Double = 11000.0,
        endKm: Double? = 11080.0,
        purpose: String = "TRABALHO"
    ): TripEntryEntity {
        val id = tripRepository.startTrip(
            origin = origin,
            destination = destination,
            startOdometer = startKm,
            purpose = purpose,
            ratePerKm = 1.25,
            notes = "",
            startTimestamp = parseTs(startStr)
        ).getOrThrow()
        if (endStr != null && endKm != null) {
            tripRepository.finishTrip(id, endKm, parseTs(endStr)).getOrThrow()
        }
        return database.tripDao().getByIdSync(id)!!
    }

    private suspend fun seedVeloeToll(
        batchId: Long,
        dateStr: String,
        timeStr: String,
        concessionaire: String,
        highway: String,
        municipality: String,
        amount: Double,
        tripId: Long? = null,
        isReimbursed: Boolean = false,
        reimbursedAt: Long? = null
    ): TollEntryEntity {
        val id = database.tollDao().insertEntry(
            TollEntryEntity(
                vehicleId = 1L,
                batchId = batchId,
                batchCode = "VELOE-2026-12",
                sourcePdfName = "extrato_veloe.pdf",
                passageTimestamp = parseTs("$dateStr $timeStr"),
                dateText = dateStr,
                timeText = timeStr,
                concessionaire = concessionaire,
                highway = highway,
                municipality = municipality,
                plaza = "Praça $municipality",
                paymentMethod = "TAG Veloe",
                entryOrigin = "VELOE_IMPORT",
                amount = amount,
                isPaid = true,
                isReimbursable = true,
                isReimbursed = isReimbursed,
                reimbursedAt = reimbursedAt,
                tripId = tripId,
                associationStatus = if (tripId != null) TollAssociationStatus.ASSOCIATED else TollAssociationStatus.UNASSOCIATED,
                syncUuid = SyncUuidGenerator.newUuid()
            )
        )
        return database.tollDao().getEntryById(id)!!
    }

    /**
     * Cenários 1, 2, 5 e 10 (incluindo fluxo completo de UI: botão ASSOCIAR VIAGEM,
     * sugestões inteligentes antes da listagem geral, visualização de todos os dados do pedágio/viagem,
     * busca em todas as viagens, diálogo de confirmação, associação de pedágio ocorrido minutos
     * antes do início da viagem e preservação integral dos dados originais e de pedágios já associados).
     */
    @Test
    fun uiFlow_associatesUnassociatedTollBeforeTripStart_preservesOriginalDataAndExistingAssociatedTolls() = runBlocking {
        val batchId = seedBatch()
        val tripEarlier = seedTrip(
            origin = "Campinas",
            destination = "Sorocaba",
            startStr = "03/12/2026 09:00",
            endStr = "03/12/2026 10:15",
            startKm = 11000.0,
            endKm = 11045.0
        )
        val targetTrip = seedTrip(
            origin = "Jundiaí",
            destination = "São Paulo",
            startStr = "04/12/2026 08:00",
            endStr = "04/12/2026 09:30",
            startKm = 11045.0,
            endKm = 11110.0
        )
        // Pedágio ocorrido 8 minutos ANTES do início oficial da viagem (07:52 vs 08:00)
        val unassociatedToll = seedVeloeToll(
            batchId = batchId,
            dateStr = "04/12/2026",
            timeStr = "07:52",
            concessionaire = "CCR AutoBAn S.A.",
            highway = "SP-348",
            municipality = "Jundiaí",
            amount = 11.80,
            tripId = null
        )
        // Pedágio já associado previamente na viagem anterior (não pode ser alterado)
        val preexistingAssociated = seedVeloeToll(
            batchId = batchId,
            dateStr = "03/12/2026",
            timeStr = "09:20",
            concessionaire = "CCR AutoBAn S.A.",
            highway = "SP-330",
            municipality = "Louveira",
            amount = 13.40,
            tripId = tripEarlier.id,
            isReimbursed = true,
            reimbursedAt = parseTs("03/12/2026 18:00")
        )
        val preexistingSnapshotBefore = database.tollDao().getEntryById(preexistingAssociated.id)!!

        // Valida ranking determinístico antes mesmo da UI
        val ranking = TollTripSuggestionEngine.rankTripsForToll(unassociatedToll, listOf(tripEarlier, targetTrip))
        assertEquals(1, ranking.suggestions.size)
        assertEquals(targetTrip.id, ranking.suggestions.first().trip.id)
        assertTrue(ranking.suggestions.first().reasons.any { it.contains("8 min antes do início") })
        assertTrue(ranking.suggestions.first().reasons.any { it.contains("Mesma data") })
        assertTrue(ranking.suggestions.first().reasons.any { it.contains("Rota/município compatível") })
        assertEquals(2, ranking.allTrips.size)

        val vm = TollManagementViewModel(tollRepository, tripRepository)
        val collectJob = launch(testDispatcher) { vm.uiState.collect {} }
        withTimeout(10_000L) {
            vm.uiState.first { !it.isLoading && it.filteredEntries.size == 2 && it.allTrips.size == 2 }
        }

        composeRule.setContent {
            val state = vm.uiState.collectAsStateWithLifecycle().value
            AutovexTheme(motionEnabledOverride = false) {
                TollManagementScreen(
                    uiState = state,
                    onProcessPdfUris = vm::processSelectedPdfUris,
                    onSelectPreviewDraft = vm::selectPreviewDraft,
                    onRemovePreviewDraft = vm::removeDraftFromPreview,
                    onToggleDraftPassage = vm::togglePassageSelection,
                    onEditDraftPassage = vm::editDraftPassage,
                    onRecoverUnparsedLine = vm::recoverUnparsedLine,
                    onDismissUnparsedLine = vm::dismissUnparsedLine,
                    onSaveSingleDraft = vm::saveSingleDraft,
                    onSaveAllDrafts = vm::saveAllReadyDrafts,
                    onCancelImport = vm::cancelImportPreview,
                    onSetViewMode = vm::setViewMode,
                    onSelectWeeklyBatch = vm::selectWeeklyBatch,
                    onSelectChartCategory = vm::setChartCategory,
                    onSearchQueryChange = vm::setSearchQuery,
                    onSelectPeriodFilter = vm::setPeriodFilter,
                    onSetCustomDateRange = vm::setCustomDateRange,
                    onSelectConcessionaire = vm::setConcessionaireFilter,
                    onSelectHighway = vm::setHighwayFilter,
                    onSelectMunicipality = vm::setMunicipalityFilter,
                    onApplyAmountRange = vm::setAmountRangeFilter,
                    onClearFilters = vm::clearFilters,
                    onUpdateSavedEntry = vm::updateSavedEntry,
                    onToggleReimbursed = vm::toggleReimbursed,
                    onDeleteSavedEntry = vm::deleteSavedEntry,
                    onDeleteBatch = vm::deleteBatch,
                    onResolveStoredPdfUri = vm::resolveStoredPdfUri,
                    onNotifyMessage = vm::notifyMessage,
                    onDismissMessage = vm::clearMessages,
                    onNavigateBack = {},
                    onResolvePassageOrigin = vm::resolvePassageOrigin,
                    onOpenAssociateTripDialog = vm::openAssociateTripDialog,
                    onDismissAssociateTripDialog = vm::dismissAssociateTripDialog,
                    onAssociationSearchQueryChanged = vm::onAssociationSearchQueryChanged,
                    onToggleShowOnlySuggestionsInAssociation = vm::toggleShowOnlySuggestionsInAssociation,
                    onSelectTripForAssociation = vm::selectTripForAssociation,
                    onRequestConfirmTripAssociation = vm::requestConfirmTripAssociation,
                    onCancelConfirmTripAssociation = vm::cancelConfirmTripAssociation,
                    onConfirmTripAssociation = vm::confirmTripAssociation
                )
            }
        }
        composeRule.waitForIdle()

        // Pedágio já associado NÃO exibe ação ASSOCIAR VIAGEM; pedágio sem vínculo EXIBE
        composeRule.onNodeWithTag("btn_associate_trip_${preexistingAssociated.id}").assertDoesNotExist()
        composeRule.onNodeWithTag("toll_scroll_container")
            .performScrollToNode(hasAnyDescendant(hasTestTag("btn_associate_trip_${unassociatedToll.id}")))
        composeRule.onNodeWithTag("btn_associate_trip_${unassociatedToll.id}").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Diálogo de seleção exibe resumo completo do pedágio, sugestões compatíveis e todas as viagens
        composeRule.onNodeWithTag("dialog_associate_toll_trip").assertIsDisplayed()
        composeRule.onNodeWithTag("header_suggested_trips").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("item_associate_trip_${targetTrip.id}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("header_all_other_trips").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("item_associate_trip_${tripEarlier.id}").performScrollTo().assertIsDisplayed()

        // Busca na lista geral encontra viagem anterior e limpar busca restaura
        composeRule.onNodeWithTag("input_search_associate_trip")
            .performScrollTo()
            .performTextReplacement("Campinas")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("item_associate_trip_${tripEarlier.id}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_clear_search_associate_trip").performClick()
        composeRule.waitForIdle()

        // Seleciona a viagem correta (mesmo com pedágio 8 min antes do início) e avança para confirmação
        composeRule.onNodeWithTag("item_associate_trip_${targetTrip.id}").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_continue_associate_trip").performClick()
        composeRule.waitForIdle()

        // Diálogo de confirmação obrigatório antes de salvar
        composeRule.onNodeWithTag("dialog_confirm_toll_trip_association").assertIsDisplayed()
        composeRule.onNodeWithTag("association_toll_summary").assertIsDisplayed()
        composeRule.onNodeWithTag("association_selected_trip_summary").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_confirm_toll_trip_association").performClick()
        composeRule.waitForIdle()

        withTimeout(10_000L) {
            vm.uiState.first { !it.tripAssociationState.isOpen && it.filteredEntries.any { t -> t.id == unassociatedToll.id && t.tripId == targetTrip.id } }
        }

        // 5. Preservação integral dos dados originais do pedágio associado
        val savedToll = database.tollDao().getEntryById(unassociatedToll.id)!!
        assertEquals(targetTrip.id, savedToll.tripId)
        assertEquals(TollAssociationStatus.ASSOCIATED, savedToll.associationStatus)
        assertEquals(unassociatedToll.syncUuid, savedToll.syncUuid)
        assertEquals(unassociatedToll.amount, savedToll.amount, 0.0001)
        assertEquals(unassociatedToll.dateText, savedToll.dateText)
        assertEquals(unassociatedToll.timeText, savedToll.timeText)
        assertEquals(unassociatedToll.passageTimestamp, savedToll.passageTimestamp)
        assertEquals(unassociatedToll.concessionaire, savedToll.concessionaire)
        assertEquals(unassociatedToll.highway, savedToll.highway)
        assertEquals(unassociatedToll.municipality, savedToll.municipality)
        assertEquals(unassociatedToll.plaza, savedToll.plaza)
        assertEquals(unassociatedToll.paymentMethod, savedToll.paymentMethod)
        assertEquals(unassociatedToll.entryOrigin, savedToll.entryOrigin)
        assertEquals(unassociatedToll.batchId, savedToll.batchId)
        assertEquals(unassociatedToll.batchCode, savedToll.batchCode)
        assertEquals(unassociatedToll.sourcePdfName, savedToll.sourcePdfName)
        assertEquals(unassociatedToll.dedupKey, savedToll.dedupKey)
        assertEquals(unassociatedToll.isPaid, savedToll.isPaid)
        assertEquals(unassociatedToll.isReimbursable, savedToll.isReimbursable)
        assertEquals(unassociatedToll.isReimbursed, savedToll.isReimbursed)
        assertEquals(unassociatedToll.reimbursedAt, savedToll.reimbursedAt)

        // 10. Pedágio pré-existente já associado NÃO foi alterado
        val preexistingSnapshotAfter = database.tollDao().getEntryById(preexistingAssociated.id)!!
        assertEquals(preexistingSnapshotBefore, preexistingSnapshotAfter)

        // Dados da viagem (odômetro, taxa, horários) também intactos
        val tripAfter = database.tripDao().getByIdSync(targetTrip.id)!!
        assertEquals(targetTrip.startOdometer, tripAfter.startOdometer, 0.0001)
        assertEquals(targetTrip.endOdometer!!, tripAfter.endOdometer!!, 0.0001)
        assertEquals(targetTrip.ratePerKm, tripAfter.ratePerKm, 0.0001)
        assertEquals(targetTrip.syncUuid, tripAfter.syncUuid)

        collectJob.cancel()
    }

    /**
     * Cenários 3 e 4: Impedir associação duplicada e impedir associação a viagem inexistente.
     */
    @Test
    fun repository_blocksDuplicateAssociationAndNonExistentTrip() = runBlocking {
        val batchId = seedBatch()
        val trip1 = seedTrip("Campinas", "Valinhos", "04/12/2026 10:00", "04/12/2026 11:00")
        val trip2 = seedTrip("Valinhos", "Vinhedo", "04/12/2026 14:00", "04/12/2026 15:00")

        val alreadyAssociated = seedVeloeToll(
            batchId = batchId,
            dateStr = "04/12/2026",
            timeStr = "10:15",
            concessionaire = "CCR AutoBAn",
            highway = "SP-330",
            municipality = "Valinhos",
            amount = 14.20,
            tripId = trip1.id
        )
        val unassociated = seedVeloeToll(
            batchId = batchId,
            dateStr = "04/12/2026",
            timeStr = "13:55",
            concessionaire = "Rota das Bandeiras",
            highway = "SP-065",
            municipality = "Campinas",
            amount = 16.50,
            tripId = null
        )

        // 3. Impedir associação duplicada
        val duplicateAttempt = tripRepository.assignTollToTripManually(alreadyAssociated.id, trip2.id)
        assertTrue("Associação duplicada deve falhar", duplicateAttempt.isFailure)
        val preserved = database.tollDao().getEntryById(alreadyAssociated.id)!!
        assertEquals(trip1.id, preserved.tripId)
        assertEquals(TollAssociationStatus.ASSOCIATED, preserved.associationStatus)

        // ViewModel também bloqueia abertura do fluxo para pedágio já associado
        val vm = TollManagementViewModel(tollRepository, tripRepository)
        vm.openAssociateTripDialog(preserved)
        assertFalse(vm.uiState.value.tripAssociationState.isOpen)

        // 4. Impedir associação a viagem inexistente
        val nonExistentAttempt = tripRepository.assignTollToTripManually(unassociated.id, 999_999L)
        assertTrue("Associação para viagem inexistente deve falhar", nonExistentAttempt.isFailure)
        val stillUnassociated = database.tollDao().getEntryById(unassociated.id)!!
        assertNull(stillUnassociated.tripId)
        assertEquals(TollAssociationStatus.UNASSOCIATED, stillUnassociated.associationStatus)
    }

    /**
     * Cenário 6: Fechar e reabrir o aplicativo (banco Room físico em arquivo + DataStore real)
     * e confirmar persistência mesmo com pedágio fora da janela [startTimestamp, endTimestamp]
     * e execução posterior de reassociateTollsRetroactively().
     */
    @Test
    fun fileBackedDatabaseRestart_preservesOutOfWindowManualAssociationAcrossReassociation() = runBlocking {
        val dbName = "manual_toll_restart_test_${System.nanoTime()}.db"
        var fileDb = Room.databaseBuilder(context, AutovexDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()

        try {
            val prefs1 = PreferencesManager(context)
            VehicleRepositoryImpl(fileDb, prefs1).saveVehicle(
                Vehicle(id = 1L, brand = "VW", model = "Nivus", year = 2025, plate = "RST-2026", initialOdometer = 5000.0, currentOdometer = 5200.0)
            )
            val repo1 = TripRepositoryImpl(fileDb, prefs1)
            val tripId = repo1.startTrip(
                origin = "São Paulo",
                destination = "Sorocaba",
                startOdometer = 5000.0,
                purpose = "TRABALHO",
                ratePerKm = 1.10,
                notes = "",
                startTimestamp = parseTs("04/12/2026 08:00")
            ).getOrThrow()
            repo1.finishTrip(tripId, 5095.0, parseTs("04/12/2026 09:20")).getOrThrow()

            val batchId = fileDb.tollDao().insertBatch(
                TollImportBatchEntity(
                    vehicleId = 1L,
                    batchCode = "B-RST",
                    sourceFileName = "veloe_rst.pdf",
                    sourceFileSha256 = "sha_rst",
                    storedPdfPath = "",
                    weekStartMs = parseTs("01/12/2026 00:00"),
                    weekEndMs = parseTs("07/12/2026 23:59"),
                    weekLabel = "01/12 a 07/12/2026",
                    pageCount = 1,
                    importedAt = parseTs("04/12/2026 12:00"),
                    syncUuid = SyncUuidGenerator.newUuid()
                )
            )
            // 7 minutos antes do início da viagem
            val tollId = fileDb.tollDao().insertEntry(
                TollEntryEntity(
                    vehicleId = 1L,
                    batchId = batchId,
                    batchCode = "B-RST",
                    sourcePdfName = "veloe_rst.pdf",
                    passageTimestamp = parseTs("04/12/2026 07:53"),
                    dateText = "04/12/2026",
                    timeText = "07:53",
                    concessionaire = "CCR ViaOeste",
                    highway = "SP-280",
                    municipality = "Barueri",
                    amount = 11.80,
                    entryOrigin = "VELOE_IMPORT",
                    associationStatus = TollAssociationStatus.UNASSOCIATED,
                    syncUuid = SyncUuidGenerator.newUuid()
                )
            )

            assertTrue(repo1.assignTollToTripManually(tollId, tripId).isSuccess)
            fileDb.close()
            TripRepositoryImpl.clearManualAssignments()

            // Simula reabertura completa do app
            fileDb = Room.databaseBuilder(context, AutovexDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            val prefs2 = PreferencesManager(context)
            val repo2 = TripRepositoryImpl(fileDb, prefs2)

            val reassociateResult = repo2.reassociateTollsRetroactively()
            assertTrue(reassociateResult.isSuccess)

            val persistedToll = fileDb.tollDao().getEntryById(tollId)!!
            assertEquals(tripId, persistedToll.tripId)
            assertEquals(TollAssociationStatus.ASSOCIATED, persistedToll.associationStatus)
            assertEquals(11.80, persistedToll.amount, 0.0001)
            assertTrue(TripRepositoryImpl.isManuallyAssigned(tollId))
        } finally {
            fileDb.close()
            context.deleteDatabase(dbName)
        }
    }

    /**
     * Cenários 7, 8 e 9:
     * - Exportar ADX FULL e confirmar tripUuid + associationStatus + relationships/links.json;
     * - Exportar ADX INCREMENTAL após nova associação manual e confirmar manifest, entities e links;
     * - Validar/simular recepção e importação desses dados no VexFin garantindo preservação do vínculo.
     */
    @Test
    fun adxFullAndIncrementalAndVexFinReception_preserveManualTollTripAssociation() = runBlocking {
        val batchId = seedBatch()
        val trip = seedTrip(
            origin = "Campinas",
            destination = "Piracicaba",
            startStr = "04/12/2026 10:00",
            endStr = "04/12/2026 11:20",
            startKm = 11100.0,
            endKm = 11175.0
        )
        val tollForInc = seedVeloeToll(
            batchId = batchId,
            dateStr = "04/12/2026",
            timeStr = "09:50", // 10 min antes do início da viagem
            concessionaire = "AB Colinas",
            highway = "SP-308",
            municipality = "Piracicaba",
            amount = 11.80,
            tripId = null
        )
        val tollAlreadyLinked = seedVeloeToll(
            batchId = batchId,
            dateStr = "04/12/2026",
            timeStr = "10:30",
            concessionaire = "AB Colinas",
            highway = "SP-308",
            municipality = "Capivari",
            amount = 9.40,
            tripId = trip.id
        )

        // Drena outbox inicial exportando um FULL de linha de base (simula sincronização prévia com VexFin)
        val baselineFull = exporter.exportFullPackage(nowMillis = parseTs("04/12/2026 12:00")).getOrThrow()
        assertTrue(baselineFull.packageFile.exists())

        // Associa manualmente o pedágio que estava sem viagem (fora da janela da viagem)
        tripRepository.assignTollToTripManually(tollForInc.id, trip.id).getOrThrow()

        // 7. Exportar ADX FULL após associação e confirmar vínculo preservado
        val fullAfterAssoc = exporter.exportFullPackage(nowMillis = parseTs("04/12/2026 12:05")).getOrThrow()
        val fullValidation = validateAndParseAdxPackageForVexFin(fullAfterAssoc.packageFile)
        assertEquals(AdxProtocol.SYNC_TYPE_FULL, fullValidation.syncType)
        assertTrue("Assinatura e integridade ADX FULL inválidas", fullValidation.signatureValid)

        val fullTollJson = fullValidation.tollsByUuid[tollForInc.syncUuid]!!
        assertEquals(trip.syncUuid, fullTollJson.getString("tripUuid"))
        assertEquals(TollAssociationStatus.ASSOCIATED, fullTollJson.getString("associationStatus"))
        assertEquals(1180L, fullTollJson.getLong("amountCents"))
        assertTrue(
            "relationships/links.json do FULL deve conter associated_with_trip",
            fullValidation.associatedLinks.any {
                it.first == tollForInc.syncUuid && it.second == trip.syncUuid
            }
        )
        assertTrue(
            "Pedágio previamente associado deve continuar vinculado no FULL",
            fullValidation.associatedLinks.any {
                it.first == tollAlreadyLinked.syncUuid && it.second == trip.syncUuid
            }
        )

        // 8. Exportar ADX INCREMENTAL e confirmar vínculo preservado (entity + trip + link + manifest)
        val incrementalAfterAssoc = exporter.exportIncrementalPackage(nowMillis = parseTs("04/12/2026 12:10")).getOrThrow()
        val incValidation = validateAndParseAdxPackageForVexFin(incrementalAfterAssoc.packageFile)
        assertEquals(AdxProtocol.SYNC_TYPE_INCREMENTAL, incValidation.syncType)
        assertTrue("Assinatura e integridade ADX INCREMENTAL inválidas", incValidation.signatureValid)

        val incTollJson = incValidation.tollsByUuid[tollForInc.syncUuid]
        assertNotNull("Pedágio associado manualmente deve estar em entities/toll_entries.json do INCREMENTAL", incTollJson)
        assertEquals(trip.syncUuid, incTollJson!!.getString("tripUuid"))
        assertEquals(TollAssociationStatus.ASSOCIATED, incTollJson.getString("associationStatus"))
        assertNotNull(
            "Viagem vinculada deve acompanhar o pacote INCREMENTAL",
            incValidation.tripsByUuid[trip.syncUuid]
        )
        assertTrue(
            "relationships/links.json do INCREMENTAL deve conter associated_with_trip",
            incValidation.associatedLinks.any {
                it.first == tollForInc.syncUuid && it.second == trip.syncUuid
            }
        )

        // 9. Simula importação/aplicação dos pacotes ADX no banco receptor do VexFin
        val vexFinMirror = mutableMapOf<String, VexFinTollRecord>()
        val vexFinTrips = mutableSetOf<String>()
        applyAdxPackageIntoVexFin(fullAfterAssoc.packageFile, vexFinTrips, vexFinMirror)
        applyAdxPackageIntoVexFin(incrementalAfterAssoc.packageFile, vexFinTrips, vexFinMirror)

        val importedToll = vexFinMirror[tollForInc.syncUuid]!!
        assertEquals(trip.syncUuid, importedToll.tripUuid)
        assertEquals(TollAssociationStatus.ASSOCIATED, importedToll.associationStatus)
        assertEquals(1180L, importedToll.amountCents)
        assertTrue(importedToll.tripUuid in vexFinTrips)
        assertEquals(trip.syncUuid, vexFinMirror[tollAlreadyLinked.syncUuid]?.tripUuid)
    }

    private data class VexFinTollRecord(
        val syncUuid: String,
        val tripUuid: String?,
        val associationStatus: String,
        val amountCents: Long
    )

    private data class ParsedAdxValidation(
        val syncType: String,
        val signatureValid: Boolean,
        val tollsByUuid: Map<String, JSONObject>,
        val tripsByUuid: Map<String, JSONObject>,
        val associatedLinks: Set<Pair<String, String>>
    )

    private fun validateAndParseAdxPackageForVexFin(adxFile: File): ParsedAdxValidation {
        val entries = readZipEntries(adxFile)
        val manifest = JSONObject(entries["manifest.json"]!!)
        val integrity = JSONObject(entries["integrity.json"]!!)

        val fileDigests = TreeMap<String, String>()
        entries.filterKeys { it != "integrity.json" }.forEach { (path, content) ->
            fileDigests[path] = AdxCryptoManager.sha256Hex(content.toByteArray(Charsets.UTF_8))
        }
        val expectedRoot = AdxCryptoManager.computeAdxRootV1Digest(fileDigests)
        val sig = integrity.getJSONObject("signature")
        val signingPayload = AdxCryptoManager.buildPackageSigningPayload(
            protocolVersion = manifest.getString("protocolVersion"),
            packageId = manifest.getString("packageId"),
            sourceApp = manifest.getString("sourceApp"),
            destinationApp = manifest.getString("destinationApp"),
            syncType = manifest.getString("syncType"),
            rootDigest = expectedRoot
        )
        val signatureOk = expectedRoot == integrity.getString("rootDigest") &&
            AdxCryptoManager.verifyEcdsaSignature(
                publicKeySpkiBase64 = sig.getString("signerPublicKeySpkiBase64"),
                payloadBytes = signingPayload.toByteArray(Charsets.UTF_8),
                signatureBase64 = sig.getString("signatureBase64")
            )

        val tollsMap = mutableMapOf<String, JSONObject>()
        val tollsArr = JSONObject(entries["entities/toll_entries.json"]!!).getJSONArray("records")
        for (i in 0 until tollsArr.length()) {
            val obj = tollsArr.getJSONObject(i)
            tollsMap[obj.getString("syncUuid")] = obj
        }

        val tripsMap = mutableMapOf<String, JSONObject>()
        val tripsArr = JSONObject(entries["entities/trip_entries.json"]!!).getJSONArray("records")
        for (i in 0 until tripsArr.length()) {
            val obj = tripsArr.getJSONObject(i)
            tripsMap[obj.getString("syncUuid")] = obj
        }

        val linksSet = mutableSetOf<Pair<String, String>>()
        val linksArr = JSONObject(entries["relationships/links.json"]!!).getJSONArray("links")
        for (i in 0 until linksArr.length()) {
            val obj = linksArr.getJSONObject(i)
            if (obj.getString("relation") == "associated_with_trip" &&
                obj.getString("fromEntityType") == AdxProtocol.ENTITY_TOLL_ENTRIES &&
                obj.getString("toEntityType") == AdxProtocol.ENTITY_TRIP_ENTRIES
            ) {
                linksSet.add(obj.getString("fromSyncUuid") to obj.getString("toSyncUuid"))
            }
        }

        return ParsedAdxValidation(
            syncType = manifest.getString("syncType"),
            signatureValid = signatureOk,
            tollsByUuid = tollsMap,
            tripsByUuid = tripsMap,
            associatedLinks = linksSet
        )
    }

    private fun applyAdxPackageIntoVexFin(
        adxFile: File,
        vexFinTrips: MutableSet<String>,
        vexFinTolls: MutableMap<String, VexFinTollRecord>
    ) {
        val parsed = validateAndParseAdxPackageForVexFin(adxFile)
        assertTrue("Receptor VexFin deve validar assinatura antes de importar", parsed.signatureValid)
        vexFinTrips.addAll(parsed.tripsByUuid.keys)
        parsed.tollsByUuid.forEach { (uuid, obj) ->
            val rawTripUuid = if (obj.isNull("tripUuid")) null else obj.getString("tripUuid")
            val linkTripUuid = parsed.associatedLinks.firstOrNull { it.first == uuid }?.second
            if (rawTripUuid != null && linkTripUuid != null) {
                assertEquals(
                    "Divergência entre tripUuid de toll_entries e relationships/links.json",
                    rawTripUuid,
                    linkTripUuid
                )
            }
            vexFinTolls[uuid] = VexFinTollRecord(
                syncUuid = uuid,
                tripUuid = rawTripUuid ?: linkTripUuid,
                associationStatus = obj.getString("associationStatus"),
                amountCents = obj.getLong("amountCents")
            )
        }
    }
}
