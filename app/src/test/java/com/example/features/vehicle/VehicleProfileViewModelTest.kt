package com.example.features.vehicle

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.FuelRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.VehicleEntity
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
import org.junit.Assert.assertNotNull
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
class VehicleProfileViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var vehicleRepository: VehicleRepositoryImpl
    private lateinit var fuelRepository: FuelRepositoryImpl
    private lateinit var viewModel: VehicleProfileViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(Runnable::run)
            .setTransactionExecutor(Runnable::run)
            .build()
        val prefs = PreferencesManager(context)
        runBlocking {
            database.vehicleDao().insertOrUpdate(
                VehicleEntity(
                    id = 1L,
                    brand = "AUTOVEX",
                    model = "GT",
                    year = 2026,
                    plate = "AVX-2026",
                    fuelType = "Flex",
                    tankCapacityLiters = 52.0,
                    initialOdometer = 10000.0,
                    currentOdometer = 10000.0
                )
            )
        }
        vehicleRepository = VehicleRepositoryImpl(database, prefs)
        fuelRepository = FuelRepositoryImpl(database)
        viewModel = VehicleProfileViewModel(vehicleRepository, prefs)
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun saveVehicle_rejectsMissingOrZeroTankCapacityWithoutInventingValue_andPreservesFuelHistoryOnUpdate() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        withTimeout(5_000L) { viewModel.uiState.first { it.vehicle != null } }

        // Registra um abastecimento válido de 50L antes de atualizar a capacidade
        fuelRepository.addFuelEntry(
            FuelEntryEntity(
                vehicleId = 1L,
                timestamp = 1_700_000_000_000L,
                odometer = 10200.0,
                liters = 50.0,
                pricePerLiter = 5.5,
                totalPrice = 275.0,
                fuelType = "Gasolina Comum",
                isFullTank = true
            )
        )

        // Capacidade nula ou zero deve ser rejeitada sem inventar padrão de 50L
        viewModel.saveVehicle("AUTOVEX", "GT", 2026, "AVX-2026", "", "Flex", null, 10000.0, 10200.0, "")
        var state = withTimeout(5_000L) { viewModel.uiState.first { it.errorMessage != null } }
        assertTrue(state.errorMessage!!.contains("capacidade", ignoreCase = true))
        assertEquals(52.0, state.vehicle!!.tankCapacityLiters, 0.001)
        viewModel.clearMessage()

        viewModel.saveVehicle("AUTOVEX", "GT", 2026, "AVX-2026", "", "Flex", 0.0, 10000.0, 10200.0, "")
        state = withTimeout(5_000L) { viewModel.uiState.first { it.errorMessage != null } }
        assertNotNull(state.errorMessage)
        viewModel.clearMessage()

        // Atualiza para 45L -> salva com sucesso e preserva histórico existente
        viewModel.saveVehicle("AUTOVEX", "GT", 2026, "AVX-2026", "", "Flex", 45.0, 10000.0, 10200.0, "Atualizado")
        state = withTimeout(5_000L) { viewModel.uiState.first { it.successMessage != null } }
        assertEquals(45.0, state.vehicle!!.tankCapacityLiters, 0.001)
        assertEquals(1, database.fuelDao().getCount().first())
        assertEquals(50.0, database.fuelDao().getAllEntriesListSync().first().liters, 0.001)

        job.cancel()
    }

    @Test
    fun odometerUpdate_requiresConfirmation_andSavesOnConfirm() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        withTimeout(5_000L) { viewModel.uiState.first { it.vehicle != null } }

        // Tenta alterar odômetro de 10000 para 11500 (diferente)
        viewModel.saveVehicle("AUTOVEX", "GT", 2026, "AVX-2026", "", "Flex", 52.0, 10000.0, 11500.0, "")
        val state = withTimeout(5_000L) { viewModel.uiState.first { it.showOdometerConfirmation } }
        assertTrue(state.showOdometerConfirmation)
        assertEquals(11500.0, state.pendingCurrentOdometer!!, 0.001)

        // Confirma a atualização do odômetro
        viewModel.confirmOdometerUpdate()
        val successState = withTimeout(5_000L) { viewModel.uiState.first { it.successMessage != null } }
        assertEquals(11500.0, successState.vehicle!!.currentOdometer, 0.001)

        job.cancel()
    }

    @Test
    fun odometerUpdate_cancelDismissesConfirmation() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        withTimeout(5_000L) { viewModel.uiState.first { it.vehicle != null } }

        viewModel.saveVehicle("AUTOVEX", "GT", 2026, "AVX-2026", "", "Flex", 52.0, 10000.0, 12000.0, "")
        val state = withTimeout(5_000L) { viewModel.uiState.first { it.showOdometerConfirmation } }
        assertTrue(state.showOdometerConfirmation)

        // Cancela a alteração
        viewModel.cancelOdometerUpdate()
        val canceledState = viewModel.uiState.value
        assertTrue(!canceledState.showOdometerConfirmation)
        assertEquals(10000.0, canceledState.vehicle!!.currentOdometer, 0.001)

        job.cancel()
    }

    @Test
    fun odometerUpdate_sameValueSavesDirectly() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        withTimeout(5_000L) { viewModel.uiState.first { it.vehicle != null } }

        // Salva com o mesmo odômetro atual (10000.0)
        viewModel.saveVehicle("AUTOVEX", "GT", 2026, "AVX-2026", "", "Flex", 52.0, 10000.0, 10000.0, "")
        val state = withTimeout(5_000L) { viewModel.uiState.first { it.successMessage != null } }
        assertTrue(!state.showOdometerConfirmation)
        assertEquals(10000.0, state.vehicle!!.currentOdometer, 0.001)

        job.cancel()
    }

    @Test
    fun odometerUpdate_triggersInconsistencyWarningWhenLowerThanHistorical() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        withTimeout(5_000L) { viewModel.uiState.first { it.vehicle != null } }

        // Adiciona um abastecimento com odômetro 12000
        fuelRepository.addFuelEntry(
            FuelEntryEntity(
                vehicleId = 1L,
                timestamp = 1_700_000_000_000L,
                odometer = 12000.0,
                liters = 40.0,
                pricePerLiter = 5.0,
                totalPrice = 200.0,
                fuelType = "Gasolina",
                isFullTank = true
            )
        )

        // Tenta definir odômetro atual para 11000 (inferior ao histórico de 12000)
        viewModel.saveVehicle("AUTOVEX", "GT", 2026, "AVX-2026", "", "Flex", 52.0, 10000.0, 11000.0, "")
        val state = withTimeout(5_000L) { viewModel.uiState.first { it.showOdometerConfirmation } }
        assertTrue(state.showOdometerConfirmation)
        assertNotNull(state.inconsistencyMessage)
        assertTrue(state.inconsistencyMessage!!.contains("inferior", ignoreCase = true))

        job.cancel()
    }
}
