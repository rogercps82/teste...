package com.example.domain.model

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.FinancialRepositoryImpl
import com.example.data.repository.MaintenanceRepositoryImpl
import com.example.data.repository.RevenueRepositoryImpl
import com.example.data.repository.TollRepositoryImpl
import com.example.data.repository.TripRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.TollAssociationStatus
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.KmRateConfigEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.database.entity.VehicleEntity
import com.example.features.revenue.RevenueViewModel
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class CrossModuleFinancialIntegrityTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var tripRepository: TripRepositoryImpl
    private lateinit var tollRepository: TollRepositoryImpl
    private lateinit var revenueRepository: RevenueRepositoryImpl
    private lateinit var maintenanceRepository: MaintenanceRepositoryImpl
    private lateinit var financialRepository: FinancialRepositoryImpl

    private val baseTs = 1_760_000_000_000L

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(Runnable::run)
            .setTransactionExecutor(Runnable::run)
            .build()
        preferencesManager = PreferencesManager(context)
        tripRepository = TripRepositoryImpl(database, preferencesManager)
        tollRepository = TollRepositoryImpl(context, database, preferencesManager)
        revenueRepository = RevenueRepositoryImpl(database)
        maintenanceRepository = MaintenanceRepositoryImpl(database)
        financialRepository = FinancialRepositoryImpl(database)

        runBlocking {
            database.vehicleDao().insertOrUpdate(
                VehicleEntity(
                    id = 1L,
                    brand = "AUTOVEX",
                    model = "GT",
                    year = 2026,
                    plate = "AVX-2026",
                    initialOdometer = 10000.0,
                    currentOdometer = 10000.0
                )
            )
            database.kmRateConfigDao().insert(
                KmRateConfigEntity(
                    id = 1L,
                    vehicleId = 1L,
                    ratePerKm = 1.0,
                    effectiveFrom = 0L,
                    effectiveTo = null,
                    notes = "Tarifa base"
                )
            )
        }
    }

    @After
    fun tearDown() {
        TripRepositoryImpl.clearManualAssignments()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun finishingOverlappingTrip_movesAutoLinkedTollToAmbiguous_andRemovesStaleTollReimbursementFromPreviousTrip() = runBlocking {
        val batchId = database.tollDao().insertBatch(
            TollImportBatchEntity(
                batchCode = "VEL-01",
                sourceFileName = "veloe.pdf",
                sourceFileSha256 = "sha1",
                storedPdfPath = "",
                weekStartMs = baseTs,
                weekEndMs = baseTs + 86_400_000L,
                weekLabel = "Sem 1",
                pageCount = 1,
                importedAt = baseTs + 90_000_000L
            )
        )
        val tollId = database.tollDao().insertEntry(
            TollEntryEntity(
                batchId = batchId,
                batchCode = "VEL-01",
                sourcePdfName = "veloe.pdf",
                entryOrigin = "VELOE_IMPORT",
                passageTimestamp = baseTs + 1_800_000L,
                dateText = "10/10/2025",
                timeText = "10:30",
                concessionaire = "CCR",
                highway = "SP-348",
                municipality = "Campinas",
                amount = 25.0,
                isReimbursable = true
            )
        )

        val tripAId = tripRepository.startTrip("Campinas", "SP", 10000.0, "TRABALHO", 1.0, "", baseTs).getOrThrow()
        tripRepository.finishTrip(tripAId, 10050.0, baseTs + 3_600_000L).getOrThrow()

        val revATollBefore = revenueRepository.getAllRevenuesSync()
            .find { it.tripId == tripAId && it.category == "TOLL_REIMBURSEMENT" }
        assertEquals(25.0, revATollBefore?.totalAmount ?: 0.0, 0.001)

        // Inicia e finaliza viagem concorrente B cobrindo o mesmo horário do pedágio
        val tripBId = tripRepository.startTrip("Jundiaí", "SP", 10050.0, "TRABALHO", 1.0, "", baseTs + 600_000L).getOrThrow()
        tripRepository.finishTrip(tripBId, 10090.0, baseTs + 3_000_000L).getOrThrow()

        val updatedToll = database.tollDao().getEntryById(tollId)!!
        assertNull(updatedToll.tripId)
        assertEquals(TollAssociationStatus.AMBIGUOUS, updatedToll.associationStatus)

        // Trip A NÃO pode manter reembolso de pedágio fantasma após desassociação por ambiguidade
        val revATollAfter = revenueRepository.getAllRevenuesSync()
            .find { it.tripId == tripAId && it.category == "TOLL_REIMBURSEMENT" }
        assertNull(revATollAfter)
    }

    @Test
    fun editingOrDeletingVeloeToll_resyncsTripTollReimbursementEvenWhenLinkedTripUnchanged() = runBlocking {
        val batchId = database.tollDao().insertBatch(
            TollImportBatchEntity(
                batchCode = "VEL-02",
                sourceFileName = "veloe2.pdf",
                sourceFileSha256 = "sha2",
                storedPdfPath = "",
                weekStartMs = baseTs,
                weekEndMs = baseTs + 86_400_000L,
                weekLabel = "Sem 2",
                pageCount = 1,
                importedAt = baseTs + 90_000_000L
            )
        )
        val tripId = tripRepository.startTrip("A", "B", 10000.0, "TRABALHO", 1.0, "", baseTs).getOrThrow()
        tripRepository.finishTrip(tripId, 10060.0, baseTs + 3_600_000L).getOrThrow()

        val tollId = database.tollDao().insertEntry(
            TollEntryEntity(
                batchId = batchId,
                batchCode = "VEL-02",
                sourcePdfName = "veloe2.pdf",
                entryOrigin = "VELOE_IMPORT",
                passageTimestamp = baseTs + 1_800_000L,
                dateText = "10/10/2025",
                timeText = "10:30",
                concessionaire = "AutoBAn",
                highway = "SP-348",
                municipality = "Jundiaí",
                amount = 15.0,
                isReimbursable = true
            )
        )
        tripRepository.reassociateTollsRetroactively().getOrThrow()

        val tollLinked = database.tollDao().getEntryById(tollId)!!
        assertEquals(tripId, tollLinked.tripId)
        assertEquals(
            15.0,
            revenueRepository.getAllRevenuesSync().first { it.tripId == tripId && it.category == "TOLL_REIMBURSEMENT" }.totalAmount,
            0.001
        )

        // Edita valor do pedágio mantendo a mesma viagem vinculada -> deve atualizar TOLL_REIMBURSEMENT
        tollRepository.updateTollEntry(tollLinked.copy(amount = 22.50)).getOrThrow()
        assertEquals(
            22.50,
            revenueRepository.getAllRevenuesSync().first { it.tripId == tripId && it.category == "TOLL_REIMBURSEMENT" }.totalAmount,
            0.001
        )

        // Exclui passagem Veloe -> deve limpar TOLL_REIMBURSEMENT da viagem imediatamente
        tollRepository.deleteTollEntry(tollId).getOrThrow()
        assertNull(
            revenueRepository.getAllRevenuesSync().find { it.tripId == tripId && it.category == "TOLL_REIMBURSEMENT" }
        )

        // Novo pedágio no mesmo lote e exclusão em lote também devem limpar TOLL_REIMBURSEMENT
        database.tollDao().insertEntry(
            TollEntryEntity(
                batchId = batchId,
                batchCode = "VEL-02",
                sourcePdfName = "veloe2.pdf",
                entryOrigin = "VELOE_IMPORT",
                passageTimestamp = baseTs + 2_000_000L,
                dateText = "10/10/2025",
                timeText = "10:33",
                concessionaire = "AutoBAn",
                highway = "SP-348",
                municipality = "Louveira",
                amount = 18.0,
                isReimbursable = true
            )
        )
        tripRepository.reassociateTollsRetroactively().getOrThrow()
        assertEquals(
            18.0,
            revenueRepository.getAllRevenuesSync().first { it.tripId == tripId && it.category == "TOLL_REIMBURSEMENT" }.totalAmount,
            0.001
        )

        tollRepository.deleteTollBatch(batchId).getOrThrow()
        assertNull(
            revenueRepository.getAllRevenuesSync().find { it.tripId == tripId && it.category == "TOLL_REIMBURSEMENT" }
        )
    }

    @Test
    fun revenueViewModelAndTripAnalytics_separateRequestedCancelledAndOverpaidItemsWithoutCrossNetting() = runBlocking {
        // Viagem 1: 100 km recebidos (R$ 100), depois editada para 50 km -> recebido excede devido
        val trip1Id = tripRepository.startTrip("A", "B", 10000.0, "TRABALHO", 1.0, "", baseTs).getOrThrow()
        tripRepository.finishTrip(trip1Id, 10100.0, baseTs + 3_600_000L).getOrThrow()
        val rev1 = revenueRepository.getAllRevenuesSync().first { it.tripId == trip1Id }
        revenueRepository.recordPayment(rev1.id, 100.0, baseTs + 4_000_000L, "Quitação").getOrThrow()
        val trip1Obj = tripRepository.getById(trip1Id)!!
        tripRepository.updateTrip(trip1Obj.copy(endOdometer = 10050.0)).getOrThrow()

        // Viagem 2: 120 km solicitados (SOLICITADO, recebido = 0)
        val trip2Id = tripRepository.startTrip("C", "D", 10100.0, "TRABALHO", 1.0, "", baseTs + 10_000_000L).getOrThrow()
        tripRepository.finishTrip(trip2Id, 10220.0, baseTs + 13_600_000L).getOrThrow()
        val rev2 = revenueRepository.getAllRevenuesSync().first { it.tripId == trip2Id }
        revenueRepository.requestReimbursement(rev2.id, 120.0, "LOTE-01", baseTs + 15_000_000L).getOrThrow()

        // Viagem 3: 80 km, sinal de R$ 20, depois cancelada (CANCELADA)
        val trip3Id = tripRepository.startTrip("E", "F", 10220.0, "TRABALHO", 1.0, "", baseTs + 20_000_000L).getOrThrow()
        tripRepository.finishTrip(trip3Id, 10300.0, baseTs + 23_600_000L).getOrThrow()
        val rev3 = revenueRepository.getAllRevenuesSync().first { it.tripId == trip3Id }
        revenueRepository.recordPayment(rev3.id, 20.0, baseTs + 24_000_000L, "Sinal").getOrThrow()
        revenueRepository.cancelRevenue(rev3.id, "Cancelado pelo cliente").getOrThrow()

        val vm = RevenueViewModel(revenueRepository)
        val collectJob = launch(testDispatcher) { vm.uiState.collect {} }
        val state = withTimeout(5_000L) { vm.uiState.first { !it.isLoading } }

        // A receber deve ser exclusivamente R$ 120 da Viagem 2 (sem compensação pelo excedente de R$ 50 da Viagem 1 e sem R$ 60 da Viagem 3 cancelada)
        assertEquals(120.0, state.totalReceivable, 0.001)
        assertEquals(120.0, state.totalReceived, 0.001) // R$ 100 + R$ 20 histórico preservado
        assertEquals(170.0, state.kmReimbursementTotal, 0.001) // R$ 50 + R$ 120 (exclui cancelada de R$ 80)
        assertEquals(0, state.pendingCount)
        assertEquals(1, state.requestedCount)
        assertEquals(120.0, state.requestedAmount, 0.001)
        assertEquals(1, state.receivedCount)
        assertTrue(state.recoveryPercentage in 0.0..100.0)

        // TripAnalyticsEngine também deve refletir SOLICITADO e excluir CANCELADA
        val trips = database.tripDao().getAllListSync()
        val revs = revenueRepository.getAllRevenuesSync()
        val enriched = TripAnalyticsEngine.enrichTrips(trips, emptyList(), revs)
        val rowsById = TripAnalyticsEngine.buildDetailedRows(enriched).associateBy { it.tripId }
        assertEquals("Solicitado", rowsById[trip2Id]?.statusLabel)

        val summary = TripAnalyticsEngine.buildReimbursementSummary(revs)
        assertEquals(170.0, summary.totalExpectedAmount, 0.001)
        assertEquals(120.0, summary.totalPendingAmount, 0.001)
        assertEquals(120.0, summary.totalReceivedAmount, 0.001)
        assertEquals(1, summary.requestedCount)

        collectJob.cancel()
    }

    @Test
    fun dashboardTotalExpensesSpent_excludesPendingUnpaidAndLegacyTollEntries_withoutDoubleCountingMaintenance() = runBlocking {
        maintenanceRepository.addAdditionalMaintenanceEntry(
            title = "Pastilhas",
            completedDate = baseTs,
            completedKm = 10000.0,
            paidValue = 300.0,
            workshop = "Oficina",
            notes = "",
            isCorrective = false
        )
        financialRepository.addManualExpense(
            category = "IPVA",
            description = "IPVA Pago",
            amount = 500.0,
            timestamp = baseTs,
            isPaid = true,
            dueDate = null,
            notes = ""
        )
        financialRepository.addManualExpense(
            category = "INSURANCE",
            description = "Seguro Pendente",
            amount = 1200.0,
            timestamp = baseTs,
            isPaid = false,
            dueDate = baseTs + 86_400_000L,
            notes = ""
        )
        // Registro legado TOLL em financial_entries não pode contaminar totais do cockpit
        database.financialDao().insert(
            FinancialEntryEntity(
                vehicleId = 1L,
                timestamp = baseTs,
                category = "TOLL",
                description = "Pedágio Legado",
                amount = 45.0,
                isPaid = true,
                linkedMaintenanceId = null
            )
        )

        val totalExpenses = database.financialDao().getTotalExpenses().first() ?: 0.0
        assertEquals(800.0, totalExpenses, 0.001)
    }
}
