package com.example.domain.model

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.database.AutovexDatabase
import com.example.database.ExpenseScope
import com.example.database.TollAssociationStatus
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.KmRateConfigEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.VehicleEntity
import com.example.data.repository.RevenueRepositoryImpl
import com.example.data.repository.TripRepositoryImpl
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class LocalFinancialRulesConsolidationTest {

    private lateinit var database: AutovexDatabase
    private lateinit var tripRepository: TripRepositoryImpl
    private lateinit var revenueRepository: RevenueRepositoryImpl

    private val vehicleId = 1L
    private val baseTimestamp = 1_760_000_000_000L // Sexta-feira estática

    @Before
    fun setUp() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
                .allowMainThreadQueries()
                .build()

            tripRepository = TripRepositoryImpl(database)
            revenueRepository = RevenueRepositoryImpl(database)

            // Inicializa veículo único
            database.vehicleDao().insertOrUpdate(
                VehicleEntity(
                    id = vehicleId,
                    brand = "Fiat",
                    model = "Uno",
                    year = 2020,
                    plate = "ABC-1234",
                    currentOdometer = 1000.0,
                    initialOdometer = 1000.0
                )
            )

            // Configuração de tarifa padrão inicial (R$ 0.99/km)
            database.kmRateConfigDao().insert(
                KmRateConfigEntity(
                    id = 1L,
                    vehicleId = vehicleId,
                    ratePerKm = 0.99,
                    effectiveFrom = 0L,
                    effectiveTo = null,
                    notes = "Tarifa inicial"
                )
            )
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun test01_workTripGeneratesKmReimbursementCorrectly() {
        runBlocking {
            val startOdo = 1000.0
            val endOdo = 1100.0
            val rate = 1.50

            val tripId = tripRepository.startTrip(
                origin = "Base",
                destination = "Cliente A",
                startOdometer = startOdo,
                purpose = "TRABALHO",
                ratePerKm = rate,
                notes = "Viagem profissional",
                startTimestamp = baseTimestamp
            ).getOrThrow()

            val finishResult = tripRepository.finishTrip(
                tripId = tripId,
                endOdometer = endOdo,
                endTimestamp = baseTimestamp + 3600_000L
            )
            assertTrue(finishResult.isSuccess)

            val revenues = revenueRepository.getAllRevenuesSync().filter { it.tripId == tripId }
            assertEquals(1, revenues.size)

            val kmRev = revenues.first()
            assertEquals("KM_REIMBURSEMENT", kmRev.category)
            assertEquals(150.00, kmRev.totalAmount, 0.001)
            assertEquals(0.0, kmRev.receivedAmount, 0.001)
            assertEquals("PENDENTE", kmRev.status)
            assertNull(kmRev.requestedAt)
        }
    }

    @Test
    fun test02_personalTripDoesNotGenerateReimbursement() {
        runBlocking {
            val startOdo = 1100.0
            val endOdo = 1150.0

            val tripId = tripRepository.startTrip(
                origin = "Casa",
                destination = "Mercado",
                startOdometer = startOdo,
                purpose = "PESSOAL",
                ratePerKm = 1.50,
                notes = "Viagem particular",
                startTimestamp = baseTimestamp + 7200_000L
            ).getOrThrow()

            val finishResult = tripRepository.finishTrip(
                tripId = tripId,
                endOdometer = endOdo,
                endTimestamp = baseTimestamp + 9000_000L
            )
            assertTrue(finishResult.isSuccess)

            val revenues = revenueRepository.getAllRevenuesSync().filter { it.tripId == tripId }
            assertTrue(revenues.isEmpty())
        }
    }

    @Test
    fun test03_tollAssociatedWithWorkTripGeneratesEligibleReimbursement() {
        runBlocking {
            val startTs = baseTimestamp + 10_000_000L
            val endTs = startTs + 7200_000L

            val tripId = tripRepository.startTrip(
                origin = "São Paulo",
                destination = "Campinas",
                startOdometer = 2000.0,
                purpose = "TRABALHO",
                ratePerKm = 1.20,
                notes = "",
                startTimestamp = startTs
            ).getOrThrow()

            // Insere pedágio dentro da janela da viagem
            val tollId = database.tollDao().insertEntry(
                TollEntryEntity(
                    vehicleId = vehicleId,
                    passageTimestamp = startTs + 1800_000L,
                    dateText = "2025-10-10",
                    timeText = "10:30",
                    concessionaire = "Autoban",
                    highway = "SP-330",
                    municipality = "Jundiaí",
                    amount = 14.50,
                    isReimbursable = true,
                    associationStatus = TollAssociationStatus.UNASSOCIATED
                )
            )

            tripRepository.finishTrip(tripId, 2100.0, endTs)

            val tolls = database.tollDao().getAllEntriesListSync()
            val toll = tolls.find { it.id == tollId }
            assertNotNull(toll)
            assertEquals(tripId, toll?.tripId)
            assertEquals(TollAssociationStatus.ASSOCIATED, toll?.associationStatus)

            val revenues = revenueRepository.getAllRevenuesSync().filter { it.tripId == tripId }
            val tollRev = revenues.find { it.category == "TOLL_REIMBURSEMENT" }
            assertNotNull(tollRev)
            assertEquals(14.50, tollRev?.totalAmount ?: 0.0, 0.001)
            assertEquals("PENDENTE", tollRev?.status)
        }
    }

    @Test
    fun test04_tollAssociatedWithPersonalTripDoesNotGenerateReimbursement() {
        runBlocking {
            val startTs = baseTimestamp + 20_000_000L
            val endTs = startTs + 3600_000L

            val tripId = tripRepository.startTrip(
                origin = "Casa",
                destination = "Praia",
                startOdometer = 3000.0,
                purpose = "PESSOAL",
                ratePerKm = 1.0,
                notes = "",
                startTimestamp = startTs
            ).getOrThrow()

            val tollId = database.tollDao().insertEntry(
                TollEntryEntity(
                    vehicleId = vehicleId,
                    passageTimestamp = startTs + 1000_000L,
                    dateText = "2025-10-10",
                    timeText = "11:00",
                    concessionaire = "Ecovias",
                    highway = "SP-160",
                    municipality = "Santos",
                    amount = 33.80,
                    isReimbursable = true,
                    tripId = tripId,
                    associationStatus = TollAssociationStatus.UNASSOCIATED
                )
            )

            tripRepository.finishTrip(tripId, 3080.0, endTs)

            // Sincronização não deve gerar reembolso para viagem pessoal
            revenueRepository.syncTripReimbursements(tripId)

            val revenues = revenueRepository.getAllRevenuesSync().filter { it.tripId == tripId }
            assertTrue(revenues.isEmpty())

            val updatedToll = database.tollDao().getEntryById(tollId)
            assertEquals(TollAssociationStatus.UNASSOCIATED, updatedToll?.associationStatus)
        }
    }

    @Test
    fun test05_tollWithoutAssociationDoesNotGenerateReimbursementAutomatically() {
        runBlocking {
            val tollId = database.tollDao().insertEntry(
                TollEntryEntity(
                    vehicleId = vehicleId,
                    passageTimestamp = baseTimestamp + 30_000_000L,
                    dateText = "2025-10-10",
                    timeText = "14:00",
                    concessionaire = "CCR",
                    highway = "SP-280",
                    municipality = "Itu",
                    amount = 11.20,
                    isReimbursable = true,
                    tripId = null,
                    associationStatus = TollAssociationStatus.UNASSOCIATED
                )
            )

            val revenues = revenueRepository.getAllRevenuesSync()
            val tollRev = revenues.find { it.category == "TOLL_REIMBURSEMENT" }
            assertNull(tollRev)

            val toll = database.tollDao().getEntryById(tollId)
            assertNull(toll?.tripId)
            assertEquals(TollAssociationStatus.UNASSOCIATED, toll?.associationStatus)
        }
    }

    @Test
    fun test06_ambiguousTollRemainsUnassociatedWithoutGuessing() {
        runBlocking {
            // Viagem 1 de trabalho: 10:00 às 12:00
            val t1Start = baseTimestamp + 40_000_000L
            val t1End = t1Start + 7200_000L
            val trip1 = tripRepository.startTrip("A", "B", 4000.0, "TRABALHO", 1.0, "", t1Start).getOrThrow()
            tripRepository.finishTrip(trip1, 4050.0, t1End)

            // Viagem 2 de trabalho concorrente/sobreposta: 10:30 às 12:30
            val t2Start = t1Start + 1800_000L
            val t2End = t2Start + 7200_000L
            val trip2 = database.tripDao().insert(
                com.example.database.entity.TripEntryEntity(
                    vehicleId = vehicleId,
                    origin = "C",
                    destination = "D",
                    startOdometer = 4100.0,
                    endOdometer = 4160.0,
                    purpose = "TRABALHO",
                    ratePerKm = 1.0,
                    startTimestamp = t2Start,
                    endTimestamp = t2End
                )
            )

            // Pedágio às 11:00 (cobre ambas as viagens)
            val tollId = database.tollDao().insertEntry(
                TollEntryEntity(
                    vehicleId = vehicleId,
                    passageTimestamp = t1Start + 3600_000L,
                    dateText = "2025-10-10",
                    timeText = "11:00",
                    concessionaire = "Viaoeste",
                    highway = "SP-280",
                    municipality = "Barueri",
                    amount = 6.50,
                    isReimbursable = true,
                    tripId = null,
                    associationStatus = TollAssociationStatus.UNASSOCIATED
                )
            )

            // Executa reassociação retroativa
            tripRepository.reassociateTollsRetroactively()

            val toll = database.tollDao().getEntryById(tollId)
            assertNotNull(toll)
            assertEquals(TollAssociationStatus.AMBIGUOUS, toll?.associationStatus)
            assertNull(toll?.tripId) // Não chuta nenhuma viagem!

            // Nenhuma receita de pedágio deve ter sido atribuída
            val revsTrip1 = revenueRepository.getAllRevenuesSync().filter { it.tripId == trip1 && it.category == "TOLL_REIMBURSEMENT" }
            val revsTrip2 = revenueRepository.getAllRevenuesSync().filter { it.tripId == trip2 && it.category == "TOLL_REIMBURSEMENT" }
            assertTrue(revsTrip1.isEmpty())
            assertTrue(revsTrip2.isEmpty())
        }
    }

    @Test
    fun test07_historicalDuplicateTollsRemainPreservedWithoutDeduplicationDestruction() {
        runBlocking {
            val dedupKey = "dedup_hash_duplicate_toll_123"
            val t = baseTimestamp + 50_000_000L

            val id1 = database.tollDao().insertEntry(
                TollEntryEntity(
                    vehicleId = vehicleId,
                    passageTimestamp = t,
                    dateText = "2025-10-10",
                    timeText = "15:00",
                    concessionaire = "Rodoanel",
                    highway = "SP-021",
                    municipality = "São Paulo",
                    amount = 4.20,
                    dedupKey = dedupKey,
                    sourcePdfName = "fatura_veloe_outubro.pdf"
                )
            )

            val id2 = database.tollDao().insertEntry(
                TollEntryEntity(
                    vehicleId = vehicleId,
                    passageTimestamp = t,
                    dateText = "2025-10-10",
                    timeText = "15:00",
                    concessionaire = "Rodoanel",
                    highway = "SP-021",
                    municipality = "São Paulo",
                    amount = 4.20,
                    dedupKey = dedupKey,
                    sourcePdfName = "fatura_veloe_novembro_complementar.pdf"
                )
            )

            val allTolls = database.tollDao().getAllEntriesListSync()
            val matching = allTolls.filter { it.dedupKey == dedupKey }
            assertEquals(2, matching.size)
            assertTrue(matching.any { it.id == id1 })
            assertTrue(matching.any { it.id == id2 })
        }
    }

    @Test
    fun test08_fuelFillupDuringWorkTripDoesNotBecomeWorkAndDoesNotGenerateReimbursement() {
        runBlocking {
            val startTs = baseTimestamp + 60_000_000L
            val endTs = startTs + 3600_000L

            val tripId = tripRepository.startTrip("Origem", "Destino", 5000.0, "TRABALHO", 1.0, "", startTs).getOrThrow()

            // Registra abastecimento particular no meio do horário da viagem
            database.fuelDao().insert(
                FuelEntryEntity(
                    vehicleId = vehicleId,
                    timestamp = startTs + 1800_000L,
                    odometer = 5025.0,
                    liters = 20.0,
                    pricePerLiter = 5.50,
                    totalPrice = 110.00,
                    fuelType = "GASOLINA",
                    expenseScope = ExpenseScope.PERSONAL
                )
            )

            tripRepository.finishTrip(tripId, 5050.0, endTs)

            val revenues = revenueRepository.getAllRevenuesSync().filter { it.tripId == tripId }
            assertEquals(1, revenues.size)
            assertEquals("KM_REIMBURSEMENT", revenues.first().category)
            assertEquals(50.00, revenues.first().totalAmount, 0.001) // Somente 50 km * R$ 1.00
        }
    }

    @Test
    fun test09_personalExpensesNotIncludedInReimbursementCalculations() {
        runBlocking {
            val workTrip = com.example.database.entity.TripEntryEntity(
                id = 101L,
                vehicleId = vehicleId,
                origin = "Base",
                destination = "Cliente",
                startOdometer = 100.0,
                endOdometer = 200.0,
                purpose = "TRABALHO",
                ratePerKm = 1.0,
                startTimestamp = baseTimestamp,
                endTimestamp = baseTimestamp + 3600_000L
            )

            val personalTrip = com.example.database.entity.TripEntryEntity(
                id = 102L,
                vehicleId = vehicleId,
                origin = "Casa",
                destination = "Shopping",
                startOdometer = 200.0,
                endOdometer = 250.0,
                purpose = "PESSOAL",
                ratePerKm = 1.0,
                startTimestamp = baseTimestamp + 7200_000L,
                endTimestamp = baseTimestamp + 10800_000L
            )

            val enriched = TripAnalyticsEngine.enrichTrips(
                trips = listOf(workTrip, personalTrip),
                tolls = emptyList(),
                revenues = emptyList()
            )

            val report = TripAnalyticsEngine.buildProfessionalFinanceReport(enriched)
            assertEquals(1, report.workTripsCount)
            assertEquals(100.0, report.totalWorkKm, 0.001)
            assertEquals(100.0, report.totalExpected, 0.001)

            val personalItem = enriched.find { it.trip.id == 102L }
            assertNotNull(personalItem)
            assertEquals("NAO_REEMBOLSAVEL", personalItem?.financialStatus)
            assertEquals(0.0, personalItem?.totalExpectedReimbursement ?: -1.0, 0.001)
        }
    }

    @Test
    fun test10_existingReceiptsAndPaymentsAreNotDeleted() {
        runBlocking {
            val tripId = tripRepository.startTrip("A", "B", 6000.0, "TRABALHO", 1.0, "", baseTimestamp).getOrThrow()
            tripRepository.finishTrip(tripId, 6100.0, baseTimestamp + 3600_000L)

            val rev = revenueRepository.getAllRevenuesSync().first { it.tripId == tripId }
            val payRes = revenueRepository.recordPayment(rev.id, 50.00, baseTimestamp + 4000_000L, "Adiantamento")
            assertTrue(payRes.isSuccess)

            // Re-sincroniza
            revenueRepository.syncTripReimbursements(tripId)

            val updatedRev = revenueRepository.getRevenueById(rev.id)
            assertNotNull(updatedRev)
            assertEquals(50.00, updatedRev?.receivedAmount ?: 0.0, 0.001)

            val payments = revenueRepository.getAllPaymentsSync().filter { it.revenueId == rev.id }
            assertEquals(1, payments.size)
            assertEquals(50.00, payments.first().amount, 0.001)
        }
    }

    @Test
    fun test11_existingReceiptsNotReducedWhenDistanceOrTollsReduced() {
        runBlocking {
            // Viagem inicial: 100 km @ R$ 1.00 = R$ 100.00
            val tripId = tripRepository.startTrip("A", "B", 7000.0, "TRABALHO", 1.0, "", baseTimestamp).getOrThrow()
            tripRepository.finishTrip(tripId, 7100.0, baseTimestamp + 3600_000L)

            val rev = revenueRepository.getAllRevenuesSync().first { it.tripId == tripId }
            revenueRepository.recordPayment(rev.id, 100.00, baseTimestamp + 4000_000L, "Pagamento integral")

            val revAfterPayment = revenueRepository.getRevenueById(rev.id)
            assertEquals("RECEBIDA", revAfterPayment?.status)
            assertEquals(100.00, revAfterPayment?.receivedAmount ?: 0.0, 0.001)

            // Viagem é corrigida para menor: 7040 km (delta = 40 km, valor devido R$ 40.00)
            val trip = tripRepository.getById(tripId)!!
            tripRepository.updateTrip(trip.copy(endOdometer = 7040.0))

            revenueRepository.syncTripReimbursements(tripId)

            val revAfterReduction = revenueRepository.getRevenueById(rev.id)
            assertNotNull(revAfterReduction)
            // RECEBIMENTO NUNCA É REDUZIDO OU CLAMPED!
            assertEquals(100.00, revAfterReduction?.receivedAmount ?: 0.0, 0.001)
            assertEquals(40.00, revAfterReduction?.totalAmount ?: 0.0, 0.001)
            assertEquals("RECEBIDA", revAfterReduction?.status)
            assertTrue(revAfterReduction?.notes?.contains("Divergência") == true)

            val payments = revenueRepository.getAllPaymentsSync().filter { it.revenueId == rev.id }
            assertEquals(1, payments.size)
            assertEquals(100.00, payments.first().amount, 0.001)
        }
    }

    @Test
    fun test12_receiptsNotDuplicatedOnRepeatedRecalculations() {
        runBlocking {
            val tripId = tripRepository.startTrip("A", "B", 8000.0, "TRABALHO", 1.0, "", baseTimestamp).getOrThrow()
            tripRepository.finishTrip(tripId, 8050.0, baseTimestamp + 3600_000L)

            val rev = revenueRepository.getAllRevenuesSync().first { it.tripId == tripId }
            revenueRepository.recordPayment(rev.id, 25.00, baseTimestamp + 4000_000L, "Parcela 1")

            // Executa 5 recalculos repetidos
            repeat(5) {
                revenueRepository.syncTripReimbursements(tripId)
            }

            val revenues = revenueRepository.getAllRevenuesSync().filter { it.tripId == tripId }
            assertEquals(1, revenues.size)

            val payments = revenueRepository.getAllPaymentsSync().filter { it.revenueId == rev.id }
            assertEquals(1, payments.size)
            assertEquals(25.00, revenues.first().receivedAmount, 0.001)
        }
    }

    @Test
    fun test13_reimbursementRequestDoesNotEqualReceipt() {
        runBlocking {
            val tripId = tripRepository.startTrip("A", "B", 9000.0, "TRABALHO", 1.5, "", baseTimestamp).getOrThrow()
            tripRepository.finishTrip(tripId, 9100.0, baseTimestamp + 3600_000L)

            val rev = revenueRepository.getAllRevenuesSync().first { it.tripId == tripId }
            assertEquals("PENDENTE", rev.status)
            assertEquals(0.0, rev.receivedAmount, 0.001)

            val reqTs = baseTimestamp + 5000_000L
            val reqRes = revenueRepository.requestReimbursement(rev.id, 150.00, "LOTE-OUTUBRO-01", reqTs)
            assertTrue(reqRes.isSuccess)

            val updated = revenueRepository.getRevenueById(rev.id)
            assertNotNull(updated)
            assertEquals("SOLICITADO", updated?.status)
            assertEquals(150.00, updated?.requestedAmount ?: 0.0, 0.001)
            assertEquals("LOTE-OUTUBRO-01", updated?.requestBatchCode)
            assertEquals(reqTs, updated?.requestedAt)
            // Solicitação NÃO é recebimento contábil:
            assertEquals(0.0, updated?.receivedAmount ?: -1.0, 0.001)
        }
    }

    @Test
    fun test14_partialPaymentSetsStatusParcialmenteRecebida() {
        runBlocking {
            val tripId = tripRepository.startTrip("A", "B", 10000.0, "TRABALHO", 1.0, "", baseTimestamp).getOrThrow()
            tripRepository.finishTrip(tripId, 10100.0, baseTimestamp + 3600_000L)

            val rev = revenueRepository.getAllRevenuesSync().first { it.tripId == tripId }
            val payRes = revenueRepository.recordPayment(rev.id, 40.00, baseTimestamp + 4000_000L, "Pagamento Parcial")
            assertTrue(payRes.isSuccess)

            val updated = revenueRepository.getRevenueById(rev.id)
            assertEquals("PARCIALMENTE_RECEBIDA", updated?.status)
            assertEquals(40.00, updated?.receivedAmount ?: 0.0, 0.001)
            assertEquals(100.00, updated?.totalAmount ?: 0.0, 0.001)
        }
    }

    @Test
    fun test15_fullPaymentSetsStatusRecebida() {
        runBlocking {
            val tripId = tripRepository.startTrip("A", "B", 11000.0, "TRABALHO", 1.0, "", baseTimestamp).getOrThrow()
            tripRepository.finishTrip(tripId, 11100.0, baseTimestamp + 3600_000L)

            val rev = revenueRepository.getAllRevenuesSync().first { it.tripId == tripId }
            revenueRepository.recordPayment(rev.id, 40.00, baseTimestamp + 4000_000L, "Parcial")
            revenueRepository.recordPayment(rev.id, 60.00, baseTimestamp + 5000_000L, "Quitação")

            val updated = revenueRepository.getRevenueById(rev.id)
            assertEquals("RECEBIDA", updated?.status)
            assertEquals(100.00, updated?.receivedAmount ?: 0.0, 0.001)
        }
    }

    @Test
    fun test16_cancellationPreservesPriorHistoryAndPayments() {
        runBlocking {
            val tripId = tripRepository.startTrip("A", "B", 12000.0, "TRABALHO", 1.0, "", baseTimestamp).getOrThrow()
            tripRepository.finishTrip(tripId, 12100.0, baseTimestamp + 3600_000L)

            val rev = revenueRepository.getAllRevenuesSync().first { it.tripId == tripId }
            revenueRepository.recordPayment(rev.id, 30.00, baseTimestamp + 4000_000L, "Sinal")

            val cancelRes = revenueRepository.cancelRevenue(rev.id, "Acordo rescindido")
            assertTrue(cancelRes.isSuccess)

            val updated = revenueRepository.getRevenueById(rev.id)
            assertEquals("CANCELADA", updated?.status)
            assertEquals(30.00, updated?.receivedAmount ?: 0.0, 0.001)
            assertTrue(updated?.notes?.contains("Cancelada: Acordo rescindido") == true)

            val payments = revenueRepository.getAllPaymentsSync().filter { it.revenueId == rev.id }
            assertEquals(1, payments.size)
            assertEquals(30.00, payments.first().amount, 0.001)
        }
    }

    @Test
    fun test17_modifyingDefaultTariffDoesNotModifyOlderTrips() {
        runBlocking {
            // Tarifa no momento 1: R$ 1.25/km
            val t1 = baseTimestamp + 70_000_000L
            database.kmRateConfigDao().insert(
                KmRateConfigEntity(
                    vehicleId = vehicleId,
                    ratePerKm = 1.25,
                    effectiveFrom = t1,
                    effectiveTo = null,
                    notes = "Tarifa 2025"
                )
            )

            val tripId = tripRepository.startTrip("A", "B", 13000.0, "TRABALHO", 0.0, "", t1 + 1000L).getOrThrow()
            val tripCreated = tripRepository.getById(tripId)
            assertEquals(1.25, tripCreated?.ratePerKm ?: 0.0, 0.001)

            tripRepository.finishTrip(tripId, 13100.0, t1 + 3600_000L)

            val rev1 = revenueRepository.getAllRevenuesSync().first { it.tripId == tripId }
            assertEquals(125.00, rev1.totalAmount, 0.001) // 100 km * R$ 1.25

            // Posteriormente a tarifa sobe para R$ 2.00/km no momento 2
            val t2 = t1 + 86400_000L
            database.kmRateConfigDao().insert(
                KmRateConfigEntity(
                    vehicleId = vehicleId,
                    ratePerKm = 2.00,
                    effectiveFrom = t2,
                    effectiveTo = null,
                    notes = "Tarifa 2026 Reajustada"
                )
            )

            // Re-sincroniza viagem antiga: a tarifa histórica NUNCA é recalculada com o novo valor!
            revenueRepository.syncTripReimbursements(tripId)

            val revAfterNewConfig = revenueRepository.getRevenueById(rev1.id)
            assertEquals(125.00, revAfterNewConfig?.totalAmount ?: 0.0, 0.001)
            val tripAfter = tripRepository.getById(tripId)
            assertEquals(1.25, tripAfter?.ratePerKm ?: 0.0, 0.001)
        }
    }

    @Test
    fun test18_midnightCrossingTripIsCompletedAndProcessedCorrectly() {
        runBlocking {
            // Viagem inicia 23:15 de um dia e termina 01:45 do dia seguinte
            val calStart = Calendar.getInstance().apply {
                set(2025, Calendar.OCTOBER, 10, 23, 15, 0)
            }
            val calEnd = Calendar.getInstance().apply {
                set(2025, Calendar.OCTOBER, 11, 1, 45, 0)
            }
            val startTs = calStart.timeInMillis
            val endTs = calEnd.timeInMillis

            val tripId = tripRepository.startTrip(
                origin = "Aeroporto Guarulhos",
                destination = "Campinas",
                startOdometer = 14000.0,
                purpose = "TRABALHO",
                ratePerKm = 1.0,
                notes = "Viagem noturna cruzando meia-noite",
                startTimestamp = startTs
            ).getOrThrow()

            val finishResult = tripRepository.finishTrip(tripId, 14120.0, endTs)
            assertTrue("Viagem noturna que cruza meia-noite deve finalizar com sucesso sem rejeição de sameDay", finishResult.isSuccess)

            val trip = tripRepository.getById(tripId)
            assertNotNull(trip)
            assertEquals(endTs, trip?.endTimestamp)
            assertEquals(14120.0, trip?.endOdometer ?: 0.0, 0.001)

            val revenues = revenueRepository.getAllRevenuesSync().filter { it.tripId == tripId }
            assertEquals(1, revenues.size)
            assertEquals(120.00, revenues.first().totalAmount, 0.001)
        }
    }

    @Test
    fun test19_reprocessingSameDataProducesIdempotentResults() {
        runBlocking {
            val tripId = tripRepository.startTrip("Origem", "Destino", 15000.0, "TRABALHO", 1.0, "", baseTimestamp).getOrThrow()
            tripRepository.finishTrip(tripId, 15080.0, baseTimestamp + 3600_000L)

            val tollId = database.tollDao().insertEntry(
                TollEntryEntity(
                    vehicleId = vehicleId,
                    passageTimestamp = baseTimestamp + 1800_000L,
                    dateText = "2025-10-10",
                    timeText = "10:30",
                    concessionaire = "CCR",
                    highway = "SP-330",
                    municipality = "Jundiaí",
                    amount = 12.00,
                    isReimbursable = true,
                    associationStatus = TollAssociationStatus.UNASSOCIATED
                )
            )

            // Processamento 1
            tripRepository.reassociateTollsRetroactively()
            revenueRepository.syncTripReimbursements(tripId)

            val revs1 = revenueRepository.getAllRevenuesSync().map { it.copy(updatedAt = 0L) }
            val tolls1 = database.tollDao().getAllEntriesListSync().map { it.copy(updatedAt = 0L) }

            // Processamento 2 (reprocessamento idêntico)
            tripRepository.reassociateTollsRetroactively()
            revenueRepository.syncTripReimbursements(tripId)

            val revs2 = revenueRepository.getAllRevenuesSync().map { it.copy(updatedAt = 0L) }
            val tolls2 = database.tollDao().getAllEntriesListSync().map { it.copy(updatedAt = 0L) }

            assertEquals(revs1.size, revs2.size)
            assertEquals(revs1, revs2)
            assertEquals(tolls1, tolls2)
        }
    }

    @Test
    fun test20_reportsAndTotalsDoNotDoubleCountTollsOrReimbursements() {
        runBlocking {
            val tripId = tripRepository.startTrip("Origem", "Destino", 16000.0, "TRABALHO", 1.0, "", baseTimestamp).getOrThrow()
            tripRepository.finishTrip(tripId, 16100.0, baseTimestamp + 3600_000L)

            val tollId = database.tollDao().insertEntry(
                TollEntryEntity(
                    vehicleId = vehicleId,
                    passageTimestamp = baseTimestamp + 1800_000L,
                    dateText = "2025-10-10",
                    timeText = "10:30",
                    concessionaire = "CCR",
                    highway = "SP-330",
                    municipality = "Jundiaí",
                    amount = 15.00,
                    isReimbursable = true,
                    tripId = tripId,
                    associationStatus = TollAssociationStatus.ASSOCIATED
                )
            )

            revenueRepository.syncTripReimbursements(tripId)

            val trips = database.tripDao().getAllListSync()
            val tolls = database.tollDao().getAllEntriesListSync()
            val revenues = revenueRepository.getAllRevenuesSync()

            val enriched = TripAnalyticsEngine.enrichTrips(trips, tolls, revenues)
            val financeReport = TripAnalyticsEngine.buildProfessionalFinanceReport(enriched)
            val reimbursementSummary = TripAnalyticsEngine.buildReimbursementSummary(revenues)

            // Verificações de não dupla contagem
            assertEquals(100.00, financeReport.expectedKmTotal, 0.001)
            assertEquals(15.00, financeReport.expectedTollsTotal, 0.001)
            assertEquals(115.00, financeReport.totalExpected, 0.001)

            assertEquals(100.00, reimbursementSummary.expectedKmAmount, 0.001)
            assertEquals(15.00, reimbursementSummary.expectedTollsAmount, 0.001)
            assertEquals(115.00, reimbursementSummary.totalExpectedAmount, 0.001)
            assertEquals(0.0, reimbursementSummary.totalReceivedAmount, 0.001)
            assertEquals(115.00, reimbursementSummary.totalPendingAmount, 0.001)
        }
    }
}
