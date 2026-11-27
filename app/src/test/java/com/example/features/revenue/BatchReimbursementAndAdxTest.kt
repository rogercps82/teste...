package com.example.features.revenue

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.adx.AdxPackageExporter
import com.example.adx.AdxProtocol
import com.example.adx.TestAdxKeyProvider
import com.example.core.util.Formatters
import com.example.data.repository.RevenueRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.TollAssociationStatus
import com.example.database.entity.RevenueEntryEntity
import com.example.database.entity.RevenuePaymentEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TripEntryEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.BatchReimbursementPolicy
import com.example.domain.model.TripAnalyticsEngine
import com.example.features.trips.TripReimbursementsSection
import com.example.features.trips.TripUiState
import com.example.ui.components.formatCompactReimbursementTitle
import com.example.ui.theme.AutovexTheme
import com.example.ui.theme.FuelVisualTheme
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.toStaticAnimated
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp")
class BatchReimbursementAndAdxTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var revenueRepository: RevenueRepositoryImpl

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        revenueRepository = RevenueRepositoryImpl(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun batchReceipt_preservesPartials_excludesIneligible_preventsDuplicates_andRecordsIncrementalAdx(): Unit = runBlocking {
        val now = 1_760_000_000_000L

        database.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L,
                brand = "Renault",
                model = "Sandero",
                year = 2011,
                plate = "EYD-0J67",
                initialOdometer = 50_000.0,
                currentOdometer = 50_260.6
            )
        )

        val workTrip1Id = database.tripDao().insert(
            TripEntryEntity(
                startTimestamp = now - 7_200_000L,
                endTimestamp = now - 3_600_000L,
                origin = "Matriz",
                destination = "Cliente Norte",
                startOdometer = 50_000.0,
                endOdometer = 50_150.0,
                purpose = "TRABALHO",
                ratePerKm = 1.00
            )
        )
        val workTrip2Id = database.tripDao().insert(
            TripEntryEntity(
                startTimestamp = now - 3_000_000L,
                endTimestamp = now - 1_200_000L,
                origin = "Cliente Norte",
                destination = "Cliente Sul",
                startOdometer = 50_150.0,
                endOdometer = 50_235.6,
                purpose = "TRABALHO",
                ratePerKm = 1.00
            )
        )
        val personalTripId = database.tripDao().insert(
            TripEntryEntity(
                startTimestamp = now - 900_000L,
                endTimestamp = now - 600_000L,
                origin = "Casa",
                destination = "Mercado",
                startOdometer = 50_235.6,
                endOdometer = 50_260.6,
                purpose = "PESSOAL",
                ratePerKm = 0.0
            )
        )

        val tollId = database.tollDao().insertEntry(
            TollEntryEntity(
                vehicleId = 1L,
                batchId = null,
                batchCode = "MANUAL",
                sourcePdfName = "Recibo",
                passageTimestamp = now - 5_000_000L,
                dateText = "10/10/2026",
                timeText = "10:20",
                concessionaire = "CCR",
                highway = "SP-348",
                municipality = "Jundiaí",
                plaza = "Itupeva",
                amount = 32.40,
                isPaid = true,
                isReimbursable = true,
                isReimbursed = false,
                tripId = workTrip1Id,
                associationStatus = TollAssociationStatus.ASSOCIATED,
                dedupKey = "BATCH-TOLL-1"
            )
        )

        // 1) KM parcialmente recebido (previsto 150, já recebeu 50 -> pendente 100)
        val partialKmId = database.revenueDao().insertRevenue(
            RevenueEntryEntity(
                category = "KM_REIMBURSEMENT",
                description = "Reembolso KM: Matriz -> Cliente Norte",
                totalAmount = 150.00,
                receivedAmount = 50.00,
                referenceDate = now - 3_600_000L,
                status = "PARCIALMENTE_RECEBIDA",
                tripId = workTrip1Id
            )
        )
        val originalPartialPaymentId = database.revenueDao().insertPayment(
            RevenuePaymentEntity(
                revenueId = partialKmId,
                amount = 50.00,
                paymentDate = now - 1_800_000L,
                notes = "Adiantamento parcial"
            )
        )
        val originalPartialPaymentUuid = database.revenueDao().getPaymentsForRevenueSync(partialKmId)
            .first { it.id == originalPartialPaymentId }.syncUuid
        val originalPartialKmUuid = database.revenueDao().getRevenueById(partialKmId)!!.syncUuid

        // 2) Pedágio pendente (32.40) vinculado à viagem 1
        val pendingTollId = database.revenueDao().insertRevenue(
            RevenueEntryEntity(
                category = "TOLL_REIMBURSEMENT",
                description = "Pedágios Viagem: Matriz -> Cliente Norte",
                totalAmount = 32.40,
                receivedAmount = 0.0,
                referenceDate = now - 3_600_000L,
                status = "PENDENTE",
                tripId = workTrip1Id
            )
        )
        val originalTollRevUuid = database.revenueDao().getRevenueById(pendingTollId)!!.syncUuid

        // 3) KM pendente (85.60) da viagem 2
        val pendingKm2Id = database.revenueDao().insertRevenue(
            RevenueEntryEntity(
                category = "KM_REIMBURSEMENT",
                description = "Reembolso KM: Cliente Norte -> Cliente Sul",
                totalAmount = 85.60,
                receivedAmount = 0.0,
                referenceDate = now - 1_200_000L,
                status = "PENDENTE",
                tripId = workTrip2Id
            )
        )
        val originalKm2Uuid = database.revenueDao().getRevenueById(pendingKm2Id)!!.syncUuid

        // 4) Já recebido (deve ser ignorado)
        val alreadyReceivedId = database.revenueDao().insertRevenue(
            RevenueEntryEntity(
                category = "KM_REIMBURSEMENT",
                description = "Reembolso KM já quitado",
                totalAmount = 60.00,
                receivedAmount = 60.00,
                referenceDate = now - 9_000_000L,
                status = "RECEBIDA",
                tripId = workTrip2Id
            )
        )

        // 5) Cancelado (deve ser ignorado)
        val cancelledId = database.revenueDao().insertRevenue(
            RevenueEntryEntity(
                category = "KM_REIMBURSEMENT",
                description = "Reembolso cancelado",
                totalAmount = 40.00,
                receivedAmount = 0.0,
                referenceDate = now - 8_000_000L,
                status = "CANCELADA",
                tripId = workTrip2Id
            )
        )

        // 6) Registro vinculado a deslocamento PESSOAL (deve ser rejeitado mesmo se enviado por ID)
        val personalRevId = database.revenueDao().insertRevenue(
            RevenueEntryEntity(
                category = "KM_REIMBURSEMENT",
                description = "Deslocamento pessoal não reembolsável",
                totalAmount = 25.00,
                receivedAmount = 0.0,
                referenceDate = now - 600_000L,
                status = "PENDENTE",
                tripId = personalTripId
            )
        )

        // Executa lote com IDs duplicados + inelegíveis misturados
        val batchRes = revenueRepository.recordBatchPayments(
            revenueIds = listOf(
                partialKmId,
                partialKmId, // duplicado proposital
                pendingTollId,
                pendingKm2Id,
                alreadyReceivedId,
                cancelledId,
                personalRevId
            ),
            paymentDate = now,
            notes = "Lote Quinzenal"
        ).getOrThrow()

        assertEquals(3, batchRes.processedCount)
        assertEquals(3, batchRes.skippedCount)
        assertEquals(218.00, batchRes.totalPaidAmount, 0.001)

        // Verifica preservação do recebimento parcial anterior + lançamento apenas do saldo (100.00)
        val updatedPartialKm = database.revenueDao().getRevenueById(partialKmId)!!
        assertEquals(originalPartialKmUuid, updatedPartialKm.syncUuid)
        assertEquals("RECEBIDA", updatedPartialKm.status)
        assertEquals(150.00, updatedPartialKm.receivedAmount, 0.001)
        val partialPayments = database.revenueDao().getPaymentsForRevenueSync(partialKmId)
        assertEquals(2, partialPayments.size)
        assertTrue(partialPayments.any { it.id == originalPartialPaymentId && it.syncUuid == originalPartialPaymentUuid && it.amount == 50.00 && it.notes == "Adiantamento parcial" })
        assertTrue(partialPayments.any { it.id != originalPartialPaymentId && it.amount == 100.00 && it.notes == "Lote Quinzenal" })

        // Verifica pedágio sincronizado (reimbursed = true + histórico REVENUE_PAYMENT_SYNC)
        val updatedTollRev = database.revenueDao().getRevenueById(pendingTollId)!!
        assertEquals(originalTollRevUuid, updatedTollRev.syncUuid)
        assertEquals("RECEBIDA", updatedTollRev.status)
        assertEquals(32.40, updatedTollRev.receivedAmount, 0.001)

        val updatedToll = database.tollDao().getAllEntriesListSync().first { it.id == tollId }
        assertTrue("Pedágio vinculado deve ser marcado como reembolsado", updatedToll.isReimbursed)
        assertEquals(now, updatedToll.reimbursedAt)
        val tollHistories = database.tollDao().getAllReimbursementHistoryListSync().filter { it.tollEntryId == tollId }
        assertEquals(1, tollHistories.size)
        assertEquals("REVENUE_PAYMENT_SYNC", tollHistories.first().operationType)

        // Verifica KM 2 recebido preservando syncUuid
        val updatedKm2 = database.revenueDao().getRevenueById(pendingKm2Id)!!
        assertEquals(originalKm2Uuid, updatedKm2.syncUuid)
        assertEquals("RECEBIDA", updatedKm2.status)
        assertEquals(85.60, updatedKm2.receivedAmount, 0.001)

        // Verifica que registros inelegíveis NÃO receberam nenhum pagamento
        assertEquals(0, database.revenueDao().getPaymentsForRevenueSync(alreadyReceivedId).size)
        assertEquals(0, database.revenueDao().getPaymentsForRevenueSync(cancelledId).size)
        assertEquals(0, database.revenueDao().getPaymentsForRevenueSync(personalRevId).size)
        assertEquals("CANCELADA", database.revenueDao().getRevenueById(cancelledId)!!.status)
        assertEquals(0.0, database.revenueDao().getRevenueById(personalRevId)!!.receivedAmount, 0.001)

        // Proteção contra duplicidade / reprocessamento (segundo clique com mesmos IDs)
        val outboxCountAfterFirstBatch = database.adxDao().getAllOutboxItemsSync().size
        val paymentsCountAfterFirstBatch = database.revenueDao().getAllPaymentsSync().size

        val duplicateBatchResult = revenueRepository.recordBatchPayments(
            revenueIds = listOf(partialKmId, pendingTollId, pendingKm2Id),
            paymentDate = now + 1000L,
            notes = "Clique duplicado"
        )
        assertTrue("Segundo disparo em lote já quitado deve falhar sem duplicar lançamentos", duplicateBatchResult.isFailure)
        assertEquals(paymentsCountAfterFirstBatch, database.revenueDao().getAllPaymentsSync().size)
        assertEquals(outboxCountAfterFirstBatch, database.adxDao().getAllOutboxItemsSync().size)

        // Consistência de caixa
        val allRevs = database.revenueDao().getAllRevenuesListSync()
        assertEquals(6, allRevs.size) // nenhuma receita duplicada criada
        val summary = TripAnalyticsEngine.buildReimbursementSummary(
            allRevs.filter { it.id != personalRevId }
        )
        assertEquals(328.00, summary.totalReceivedAmount, 0.001) // 150 + 32.40 + 85.60 + 60
        assertEquals(0.0, summary.totalPendingAmount, 0.001)

        // Atualização incremental do ADX
        val outboxItems = database.adxDao().getAllOutboxItemsSync()
        assertEquals(3, outboxItems.count { it.entityType == AdxProtocol.ENTITY_REVENUE_PAYMENTS && it.operation == AdxProtocol.OP_CREATE })
        assertEquals(3, outboxItems.count { it.entityType == AdxProtocol.ENTITY_REVENUE_ENTRIES && it.operation == AdxProtocol.OP_UPDATE })
        assertEquals(1, outboxItems.count { it.entityType == AdxProtocol.ENTITY_TOLL_ENTRIES && it.operation == AdxProtocol.OP_UPDATE })
        assertEquals(1, outboxItems.count { it.entityType == AdxProtocol.ENTITY_TOLL_REIMBURSEMENT_HISTORY && it.operation == AdxProtocol.OP_CREATE })
        assertEquals("Todas as mutações do lote devem compartilhar o mesmo changeSeq transacional", 1, outboxItems.map { it.changeSeq }.toSet().size)

        val tempDir = File(context.cacheDir, "adx_batch_test_${System.nanoTime()}").apply { mkdirs() }
        val exporter = AdxPackageExporter(
            context = context,
            database = database,
            keyProvider = TestAdxKeyProvider(),
            outputDirOverride = tempDir
        )
        val exported = exporter.exportIncrementalPackage(nowMillis = now + 5000L).getOrThrow()
        assertTrue(exported.packageFile.exists() && exported.packageFile.length() > 0L)
        ZipFile(exported.packageFile).use { zip ->
            val revJson = zip.getInputStream(zip.getEntry("entities/revenue_entries.json")).bufferedReader().readText()
            val payJson = zip.getInputStream(zip.getEntry("entities/revenue_payments.json")).bufferedReader().readText()
            val tollJson = zip.getInputStream(zip.getEntry("entities/toll_entries.json")).bufferedReader().readText()
            assertTrue(revJson.contains(originalPartialKmUuid))
            assertTrue(revJson.contains(originalTollRevUuid))
            assertTrue(revJson.contains(originalKm2Uuid))
            assertTrue(payJson.contains("Lote Quinzenal"))
            assertTrue(tollJson.contains(updatedToll.syncUuid))
        }
        tempDir.deleteRecursively()
    }

    @Test
    fun tripReimbursementsUi_selectionSelectAllDeselectExactSumConfirmationAnd3DIcons() {
        val now = 1_760_000_000_000L
        val workTrip = TripEntryEntity(id = 10L, startTimestamp = now, endTimestamp = now + 3600_000L, origin = "Base", destination = "Cliente A", startOdometer = 1000.0, endOdometer = 1100.0, purpose = "TRABALHO", ratePerKm = 1.0)
        val personalTrip = TripEntryEntity(id = 11L, startTimestamp = now, endTimestamp = now + 1200_000L, origin = "Casa", destination = "Parque", startOdometer = 1100.0, endOdometer = 1120.0, purpose = "PESSOAL", ratePerKm = 0.0)

        val revKmPartial = RevenueEntryEntity(id = 1L, category = "KM_REIMBURSEMENT", description = "KM Base -> Cliente A", totalAmount = 150.0, receivedAmount = 50.0, referenceDate = now, status = "PARCIALMENTE_RECEBIDA", tripId = workTrip.id)
        val revTollPending = RevenueEntryEntity(id = 2L, category = "TOLL_REIMBURSEMENT", description = "Pedágio Anhanguera", totalAmount = 32.40, receivedAmount = 0.0, referenceDate = now, status = "PENDENTE", tripId = workTrip.id)
        val revKmReceived = RevenueEntryEntity(id = 3L, category = "KM_REIMBURSEMENT", description = "KM já recebido", totalAmount = 80.0, receivedAmount = 80.0, referenceDate = now, status = "RECEBIDA", tripId = workTrip.id)
        val revKmCancelled = RevenueEntryEntity(id = 4L, category = "KM_REIMBURSEMENT", description = "KM cancelado", totalAmount = 40.0, receivedAmount = 0.0, referenceDate = now, status = "CANCELADA", tripId = workTrip.id)
        val revPersonal = RevenueEntryEntity(id = 5L, category = "KM_REIMBURSEMENT", description = "KM pessoal bloqueado", totalAmount = 20.0, receivedAmount = 0.0, referenceDate = now, status = "PENDENTE", tripId = personalTrip.id)

        val allRevs = listOf(revKmPartial, revTollPending, revKmReceived, revKmCancelled, revPersonal)
        val tripsById = mapOf(workTrip.id to workTrip, personalTrip.id to personalTrip)
        val eligibleIds = allRevs.filter {
            BatchReimbursementPolicy.isEligibleForBatchReceipt(it, it.tripId?.let(tripsById::get), requireReimbursementCategory = true)
        }.map { it.id }.toSet()

        assertEquals(setOf(1L, 2L), eligibleIds)

        var selectedIds by mutableStateOf<Set<Long>>(emptySet())
        var confirmedNotes by mutableStateOf<String?>(null)

        fun buildState(): TripUiState {
            val sum = BatchReimbursementPolicy.sumSelectedPendingAmount(allRevs, selectedIds, tripsById, requireReimbursementCategory = true)
            return TripUiState(
                trips = listOf(workTrip, personalTrip),
                tripRevenues = allRevs,
                reimbursementSummary = TripAnalyticsEngine.buildReimbursementSummary(allRevs),
                eligibleBatchReimbursementIds = eligibleIds,
                selectedReimbursementIds = selectedIds,
                selectedReimbursementsTotalAmount = sum,
                isLoading = false
            )
        }

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(
                    LocalMotionEnabled provides false,
                    LocalFuelVisualTheme provides FuelVisualTheme.Gasolina.toStaticAnimated()
                ) {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            TripReimbursementsSection(
                                uiState = buildState(),
                                onRecordPayment = { _, _, _ -> },
                                onDeletePayment = {},
                                onAssignAmbiguousToll = { _, _ -> },
                                onSyncTollsRetroactively = {},
                                onToggleReimbursementSelection = { id ->
                                    selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                                },
                                onToggleSelectAllReimbursements = {
                                    selectedIds = if (selectedIds.size == eligibleIds.size) emptySet() else eligibleIds
                                },
                                onConfirmBatchPayment = { notes ->
                                    confirmedNotes = notes
                                    selectedIds = emptySet()
                                }
                            )
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()

        // 1. Cards superiores de resumo de KM e Pedágio limpos (sem ícones); ícones 3D preservados nos itens de reembolso
        composeRule.onNodeWithTag("icon_kpi_km_reimbursement").assertDoesNotExist()
        composeRule.onNodeWithTag("icon_kpi_toll_reimbursement").assertDoesNotExist()
        composeRule.onNodeWithTag("icon_reimbursement_km_1").assertIsDisplayed()
        composeRule.onNodeWithTag("icon_reimbursement_toll_2").assertIsDisplayed()

        // 2. Somente itens elegíveis possuem checkbox; recebidos, cancelados e pessoais NÃO
        composeRule.onNodeWithTag("checkbox_reimbursement_1").assertIsDisplayed()
        composeRule.onNodeWithTag("checkbox_reimbursement_2").assertIsDisplayed()
        composeRule.onNodeWithTag("checkbox_reimbursement_3").assertDoesNotExist()
        composeRule.onNodeWithTag("checkbox_reimbursement_4").assertDoesNotExist()
        composeRule.onNodeWithTag("checkbox_reimbursement_5").assertDoesNotExist()

        // Botão desabilitado quando nada selecionado
        composeRule.onNodeWithTag("btn_batch_register_payment").assertIsNotEnabled()

        // 3. Seleção individual (item 1 com saldo parcial de R$ 100,00)
        composeRule.onNodeWithTag("checkbox_reimbursement_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_batch_selected_count").assertTextContains("1 selecionado(s)")
        composeRule.onNodeWithTag("text_batch_selected_total").assertTextContains(Formatters.formatCurrency(100.0))
        composeRule.onNodeWithTag("btn_batch_register_payment").assertIsEnabled()

        // 4. Selecionar todos (100,00 + 32,40 = 132,40)
        composeRule.onNodeWithTag("checkbox_select_all_reimbursements").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_batch_selected_count").assertTextContains("2 selecionado(s)")
        composeRule.onNodeWithTag("text_batch_selected_total").assertTextContains(Formatters.formatCurrency(132.40))

        // 5. Desmarcar individualmente o item 1 -> resta apenas item 2 (32,40)
        composeRule.onNodeWithTag("checkbox_reimbursement_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_batch_selected_count").assertTextContains("1 selecionado(s)")
        composeRule.onNodeWithTag("text_batch_selected_total").assertTextContains(Formatters.formatCurrency(32.40))

        // 6. Selecionar todos novamente e abrir diálogo de confirmação explícita
        composeRule.onNodeWithTag("checkbox_select_all_reimbursements").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_batch_register_payment").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_confirm_batch_payment").assertIsDisplayed()
        composeRule.onNodeWithTag("dialog_batch_count").assertTextContains("2 reembolsos selecionados")
        composeRule.onNodeWithTag("dialog_batch_total").assertTextContains(Formatters.formatCurrency(132.40), substring = true)

        // 7. Confirmar em lote
        composeRule.onNodeWithTag("btn_confirm_batch_payment").performClick()
        composeRule.waitForIdle()
        assertEquals("Recebimento em lote", confirmedNotes)
        assertTrue(selectedIds.isEmpty())
    }

    @Test
    fun revenueScreen_rendersNew3DIconsAndBatchSelectionControls() {
        val now = 1_760_000_000_000L
        val revKm = RevenueEntryEntity(id = 101L, category = "KM_REIMBURSEMENT", description = "KM São Paulo -> Campinas", totalAmount = 95.0, receivedAmount = 0.0, referenceDate = now, status = "PENDENTE", tripId = 1L)
        val revToll = RevenueEntryEntity(id = 102L, category = "TOLL_REIMBURSEMENT", description = "Pedágio Bandeirantes", totalAmount = 14.80, receivedAmount = 0.0, referenceDate = now, status = "PENDENTE", tripId = 1L)
        val revPaid = RevenueEntryEntity(id = 103L, category = "KM_REIMBURSEMENT", description = "KM Campinas -> Sorocaba", totalAmount = 80.0, receivedAmount = 80.0, referenceDate = now, status = "RECEBIDA", tripId = 2L)

        var deletedRevenueId: Long? = null
        val state = RevenueUiState(
            revenues = listOf(revKm, revToll, revPaid),
            kmReimbursementTotal = 175.0,
            tollReimbursementTotal = 14.80,
            totalReceived = 80.0,
            totalReceivable = 109.80,
            eligibleBatchReimbursementIds = setOf(101L, 102L),
            selectedReimbursementIds = setOf(101L, 102L),
            selectedReimbursementsTotalAmount = 109.80,
            isLoading = false
        )

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(
                    LocalMotionEnabled provides false,
                    LocalFuelVisualTheme provides FuelVisualTheme.Neutral.toStaticAnimated()
                ) {
                    RevenueScreen(
                        uiState = state,
                        onSaveManualRevenue = { _, _, _, _, _, _, _ -> },
                        onRecordPayment = { _, _, _, _ -> },
                        onDeleteRevenue = { deletedRevenueId = it },
                        onNavigateBack = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Cards superiores de resumo KM e Pedágios limpos, sem ícones decorativos
        composeRule.onNodeWithTag("icon_revenue_summary_km").assertDoesNotExist()
        composeRule.onNodeWithTag("icon_revenue_summary_toll").assertDoesNotExist()
        composeRule.onNodeWithTag("panel_revenue_batch_controls").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_batch_register_payment").assertIsEnabled()
        composeRule.onNodeWithTag("text_batch_selected_total").assertTextContains(Formatters.formatCurrency(109.80))

        // Valida botão excluir compacto no card pago + confirmação de exclusão preservada
        composeRule.onNodeWithTag("revenue_screen_scroll")
            .performScrollToNode(hasTestTag("card_revenue_103"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_delete_revenue_103").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_confirm_delete_revenue").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_confirm_delete_revenue").performClick()
        composeRule.waitForIdle()
        assertEquals(103L, deletedRevenueId)
    }

    @Test
    fun formatCompactReimbursementTitle_abbreviatesOnlyLongTitlesWithoutAlteringShortOnes() {
        assertEquals(
            "KM Centro -> Leste",
            formatCompactReimbursementTitle("KM Centro -> Leste", "KM_REIMBURSEMENT")
        )
        assertEquals(
            "Reemb. KM: Base Central ➔ Cliente Industrial (60.0 km)",
            formatCompactReimbursementTitle(
                "Reembolso KM: Base Central ➔ Cliente Industrial (60.0 km)",
                "KM_REIMBURSEMENT"
            )
        )
        assertEquals(
            "Reemb. Ped.: Rod. Anhanguera / Praça Itupeva (2 pass.)",
            formatCompactReimbursementTitle(
                "Reembolso Pedágios: Rod. Anhanguera / Praça Itupeva (2 passagens)",
                "TOLL_REIMBURSEMENT"
            )
        )
    }
}
