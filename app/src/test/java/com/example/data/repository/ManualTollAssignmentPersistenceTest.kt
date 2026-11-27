package com.example.data.repository

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.database.AutovexDatabase
import com.example.database.TollAssociationStatus
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TripEntryEntity
import com.example.database.entity.VehicleEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ManualTollAssignmentPersistenceTest {

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager

    @Before
    fun setUp() {
        runBlocking {
            context = ApplicationProvider.getApplicationContext()
            database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            preferencesManager = PreferencesManager(context)
            TripRepositoryImpl.clearManualAssignments()
            val staleIds = preferencesManager.getManuallyAssignedTollIdsSync()
            if (staleIds.isNotEmpty()) {
                preferencesManager.removeManuallyAssignedTolls(staleIds)
            }
            database.vehicleDao().insertOrUpdate(
                VehicleEntity(
                    id = 1L,
                    brand = "Volkswagen",
                    model = "Polo",
                    year = 2024,
                    plate = "ABC1D23",
                    currentOdometer = 12000.0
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
            database.close()
        }
    }

    @Test
    fun veloeTollManualAssignment_persistsInDataStoreAndSurvivesProcessRestartSimulation() {
        runBlocking {
            val trip1Id = insertWorkTrip(
                destination = "Cliente Alfa",
                startTs = 1_000_000L,
                endTs = 5_000_000L,
                startKm = 1000.0,
                endKm = 1050.0
            )
            insertWorkTrip(
                destination = "Cliente Beta",
                startTs = 2_000_000L,
                endTs = 6_000_000L,
                startKm = 1050.0,
                endKm = 1100.0
            )
            val tollId = insertVeloeToll(passageTs = 3_000_000L, amount = 18.90)

            val repoBeforeRestart = TripRepositoryImpl(database, preferencesManager)
            repoBeforeRestart.reassociateTollsRetroactively()

            val ambiguousToll = database.tollDao().getEntryById(tollId)!!
            assertNull(ambiguousToll.tripId)
            assertEquals(TollAssociationStatus.AMBIGUOUS, ambiguousToll.associationStatus)

            val assignResult = repoBeforeRestart.assignTollToTripManually(tollId, trip1Id)
            assertTrue(assignResult.isSuccess)

            val persistedBeforeRestart = PreferencesManager(context).getManuallyAssignedTollIdsSync()
            assertTrue(tollId in persistedBeforeRestart)
            assertTrue(TripRepositoryImpl.isManuallyAssigned(tollId))

            // Simula encerramento completo do processo Android e perda total do cache em memória
            TripRepositoryImpl.clearManualAssignments()
            assertFalse(TripRepositoryImpl.isManuallyAssigned(tollId))

            val restartedPreferences = PreferencesManager(context)
            val repoAfterRestart = TripRepositoryImpl(database, restartedPreferences)

            val reassociationResult = repoAfterRestart.reassociateTollsRetroactively()
            assertTrue(reassociationResult.isSuccess)

            val tollAfterRestart = database.tollDao().getEntryById(tollId)!!
            assertEquals(trip1Id, tollAfterRestart.tripId)
            assertEquals(TollAssociationStatus.ASSOCIATED, tollAfterRestart.associationStatus)
            assertTrue(TripRepositoryImpl.isManuallyAssigned(tollId))
        }
    }

    @Test
    fun manualDisassignment_removesIdFromDataStoreAndRestoresAutomaticReassociation() {
        runBlocking {
            val trip1Id = insertWorkTrip(
                destination = "Cliente 1",
                startTs = 10_000_000L,
                endTs = 15_000_000L,
                startKm = 2000.0,
                endKm = 2040.0
            )
            val trip2Id = insertWorkTrip(
                destination = "Cliente 2",
                startTs = 12_000_000L,
                endTs = 18_000_000L,
                startKm = 2040.0,
                endKm = 2090.0
            )
            val tollId = insertVeloeToll(passageTs = 13_000_000L, amount = 12.40)

            val repo = TripRepositoryImpl(database, preferencesManager)
            assertTrue(repo.assignTollToTripManually(tollId, trip1Id).isSuccess)
            assertTrue(tollId in preferencesManager.getManuallyAssignedTollIdsSync())

            // Desassociação manual explícita
            assertTrue(repo.assignTollToTripManually(tollId, null).isSuccess)

            val disassignedToll = database.tollDao().getEntryById(tollId)!!
            assertNull(disassignedToll.tripId)
            assertEquals(TollAssociationStatus.UNASSOCIATED, disassignedToll.associationStatus)
            assertFalse(tollId in PreferencesManager(context).getManuallyAssignedTollIdsSync())
            assertFalse(TripRepositoryImpl.isManuallyAssigned(tollId))

            // Novo ciclo após reinicialização simulada: volta a respeitar regra padrão de ambiguidade
            TripRepositoryImpl.clearManualAssignments()
            val restartedRepo = TripRepositoryImpl(database, PreferencesManager(context))
            restartedRepo.reassociateTollsRetroactively()

            val ambiguousAfterRestart = database.tollDao().getEntryById(tollId)!!
            assertNull(ambiguousAfterRestart.tripId)
            assertEquals(TollAssociationStatus.AMBIGUOUS, ambiguousAfterRestart.associationStatus)

            // Removendo a viagem concorrente, volta a ser elegível para associação automática
            assertTrue(restartedRepo.deleteTrip(trip2Id).isSuccess)
            restartedRepo.reassociateTollsRetroactively()

            val autoAssociated = database.tollDao().getEntryById(tollId)!!
            assertEquals(trip1Id, autoAssociated.tripId)
            assertEquals(TollAssociationStatus.ASSOCIATED, autoAssociated.associationStatus)
        }
    }

    @Test
    fun concurrentManualAssignments_preserveAllIdsWithoutOverwritingPriorEntries() {
        runBlocking {
            val trip1Id = insertWorkTrip(
                destination = "Rota Norte",
                startTs = 20_000_000L,
                endTs = 30_000_000L,
                startKm = 3000.0,
                endKm = 3100.0
            )
            val trip2Id = insertWorkTrip(
                destination = "Rota Sul",
                startTs = 22_000_000L,
                endTs = 32_000_000L,
                startKm = 3100.0,
                endKm = 3200.0
            )
            val priorTollId = insertVeloeToll(passageTs = 23_000_000L, amount = 8.50)
            val tollAId = insertVeloeToll(passageTs = 24_000_000L, amount = 9.50)
            val tollBId = insertVeloeToll(passageTs = 25_000_000L, amount = 10.50)
            val tollCId = insertVeloeToll(passageTs = 26_000_000L, amount = 11.50)

            val repo = TripRepositoryImpl(database, preferencesManager)
            assertTrue(repo.assignTollToTripManually(priorTollId, trip1Id).isSuccess)

            coroutineScope {
                val results = listOf(
                    async(Dispatchers.Default) { repo.assignTollToTripManually(tollAId, trip1Id) },
                    async(Dispatchers.Default) { repo.assignTollToTripManually(tollBId, trip2Id) },
                    async(Dispatchers.Default) { repo.assignTollToTripManually(tollCId, trip1Id) }
                ).awaitAll()
                results.forEach { assertTrue(it.isSuccess) }
            }

            val allPersisted = PreferencesManager(context).getManuallyAssignedTollIdsSync()
            assertEquals(setOf(priorTollId, tollAId, tollBId, tollCId), allPersisted)

            // Simula reinicialização e reavaliação retroativa com viagens sobrepostas
            TripRepositoryImpl.clearManualAssignments()
            val restartedRepo = TripRepositoryImpl(database, PreferencesManager(context))
            restartedRepo.reassociateTollsRetroactively()

            assertEquals(trip1Id, database.tollDao().getEntryById(priorTollId)!!.tripId)
            assertEquals(trip1Id, database.tollDao().getEntryById(tollAId)!!.tripId)
            assertEquals(trip2Id, database.tollDao().getEntryById(tollBId)!!.tripId)
            assertEquals(trip1Id, database.tollDao().getEntryById(tollCId)!!.tripId)
        }
    }

    @Test
    fun dataStoreWriteFailureAndTollDeletion_preserveIntegrityWithoutCorruption() {
        runBlocking {
            val trip1Id = insertWorkTrip(
                destination = "Destino A",
                startTs = 40_000_000L,
                endTs = 45_000_000L,
                startKm = 4000.0,
                endKm = 4050.0
            )
            val trip2Id = insertWorkTrip(
                destination = "Destino B",
                startTs = 41_000_000L,
                endTs = 46_000_000L,
                startKm = 4050.0,
                endKm = 4100.0
            )
            val toll1Id = insertVeloeToll(passageTs = 42_000_000L, amount = 15.00)
            val toll2Id = insertVeloeToll(passageTs = 43_000_000L, amount = 22.00)

            val healthyRepo = TripRepositoryImpl(database, preferencesManager)
            assertTrue(healthyRepo.assignTollToTripManually(toll1Id, trip1Id).isSuccess)
            assertTrue(toll1Id in preferencesManager.getManuallyAssignedTollIdsSync())

            val failingPrefs = object : PreferencesManager(context) {
                override suspend fun setTollManuallyAssigned(tollId: Long, isManual: Boolean): Boolean {
                    return false
                }
            }
            val degradedRepo = TripRepositoryImpl(database, failingPrefs)
            val assignResult = degradedRepo.assignTollToTripManually(toll2Id, trip2Id)
            assertTrue(assignResult.isSuccess)

            // Dados previamente gravados no DataStore permanecem íntegros e sem corrupção
            val intactIds = PreferencesManager(context).getManuallyAssignedTollIdsSync()
            assertTrue(toll1Id in intactIds)
            assertFalse(toll2Id in intactIds)

            // Exclusão de pedágio via TollRepositoryImpl limpa a marca no DataStore e na memória
            val tollRepo = TollRepositoryImpl(context, database, preferencesManager)
            assertTrue(tollRepo.deleteTollEntry(toll1Id).isSuccess)

            assertFalse(toll1Id in PreferencesManager(context).getManuallyAssignedTollIdsSync())
            assertFalse(TripRepositoryImpl.isManuallyAssigned(toll1Id))
        }
    }

    private suspend fun insertWorkTrip(
        destination: String,
        startTs: Long,
        endTs: Long,
        startKm: Double,
        endKm: Double
    ): Long {
        return database.tripDao().insert(
            TripEntryEntity(
                vehicleId = 1L,
                startTimestamp = startTs,
                endTimestamp = endTs,
                origin = "Base",
                destination = destination,
                startOdometer = startKm,
                endOdometer = endKm,
                purpose = "TRABALHO",
                ratePerKm = 1.0
            )
        )
    }

    private suspend fun insertVeloeToll(passageTs: Long, amount: Double): Long {
        return database.tollDao().insertEntry(
            TollEntryEntity(
                vehicleId = 1L,
                passageTimestamp = passageTs,
                dateText = "20/11/2026",
                timeText = "10:15",
                concessionaire = "CCR AutoBAn",
                highway = "SP-330",
                municipality = "Campinas",
                amount = amount,
                entryOrigin = "VELOE_IMPORT",
                associationStatus = TollAssociationStatus.UNASSOCIATED
            )
        )
    }
}
