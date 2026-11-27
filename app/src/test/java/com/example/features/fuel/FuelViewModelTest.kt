package com.example.features.fuel

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.FuelRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.VehicleEntity
import com.example.domain.model.FuelTypeCatalog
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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class FuelViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var fuelRepository: FuelRepositoryImpl
    private lateinit var vehicleRepository: VehicleRepositoryImpl
    private lateinit var viewModel: FuelViewModel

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
        runBlocking {
            preferencesManager.cancelTrackingSession()
            database.vehicleDao().insertOrUpdate(
                VehicleEntity(
                    id = 1L,
                    brand = "AUTOVEX",
                    model = "GT",
                    year = 2026,
                    plate = "AVX-2026",
                    fuelType = "Flex",
                    initialOdometer = 10000.0,
                    currentOdometer = 10000.0
                )
            )
        }
        fuelRepository = FuelRepositoryImpl(database)
        vehicleRepository = VehicleRepositoryImpl(database, preferencesManager)
        viewModel = FuelViewModel(fuelRepository, vehicleRepository, preferencesManager)
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private suspend fun awaitState(predicate: (FuelUiState) -> Boolean): FuelUiState = withTimeout(5_000L) {
        viewModel.uiState.first { it.vehicle != null && predicate(it) }
    }

    @Test
    fun defaultFuelType_neverUses10FlexAndSupportsCustomOutrosPersistence() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }

        val initial = awaitState { true }
        assertEquals(FuelTypeCatalog.GASOLINA_COMUM, initial.formFuelType)
        assertFalse(initial.formFuelType.contains("1.0", ignoreCase = true))

        // Select "Outros" without typing custom text -> validation blocks and unlocks isSubmitting
        viewModel.onFormFuelTypeChanged(FuelTypeCatalog.OUTROS)
        viewModel.onFormOdometerChanged("10400")
        viewModel.onFormLitersChanged("40")
        viewModel.onFormPricePerLiterChanged("6.50")
        viewModel.saveFuelEntry()

        var state = awaitState { it.formErrorMessage != null }
        assertFalse(state.isSubmitting)

        // Provide custom fuel name and save
        viewModel.onFormCustomFuelTypeChanged("Gasolina Podium")
        viewModel.saveFuelEntry()
        state = awaitState { it.allEntries.size == 1 && !it.isSubmitting }

        assertEquals("Gasolina Podium", state.allEntries.first().fuelType)
        assertFalse(state.isSubmitting)
        assertNull(state.formErrorMessage)

        job.cancel()
    }

    @Test
    fun consumptionCycles_closeOnlyOnFullTankAndAutoStartNextCycle() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        awaitState { true }

        // 1st Full tank at 10000 km -> starts active cycle #1
        viewModel.onFormFuelTypeChanged(FuelTypeCatalog.GASOLINA_COMUM)
        viewModel.onFormOdometerChanged("10000")
        viewModel.onFormLitersChanged("40")
        viewModel.onFormPricePerLiterChanged("5.50")
        viewModel.onFormIsFullTankChanged(true)
        viewModel.saveFuelEntry()

        var state = awaitState { it.allEntries.size == 1 && !it.isSubmitting }
        assertEquals(0, state.completedCycles.size)
        assertNotNull(state.activeCycle)
        assertEquals(10000.0, state.activeCycle!!.referenceFullTank.odometer, 0.001)

        // 2nd Partial fill at 10200 km -> stays in active cycle #1 without closing
        viewModel.selectTab(0)
        viewModel.onFormOdometerChanged("10200")
        viewModel.onFormLitersChanged("15")
        viewModel.onFormPricePerLiterChanged("5.50")
        viewModel.onFormIsFullTankChanged(false)
        viewModel.saveFuelEntry()

        state = awaitState { it.allEntries.size == 2 && !it.isSubmitting }
        assertEquals(0, state.completedCycles.size)
        assertEquals(15.0, state.activeCycle?.accumulatedPartialLiters ?: 0.0, 0.001)

        // 3rd Full tank at 10550 km with 40 L -> closes Cycle #1 (550 km / 55 L = 10.0 km/L) and opens Cycle #2
        viewModel.selectTab(0)
        viewModel.onFormFuelTypeChanged(FuelTypeCatalog.DIESEL_S10)
        viewModel.onFormOdometerChanged("10550")
        viewModel.onFormLitersChanged("40")
        viewModel.onFormPricePerLiterChanged("6.00")
        viewModel.onFormIsFullTankChanged(true)
        viewModel.saveFuelEntry()

        state = awaitState { it.allEntries.size == 3 && !it.isSubmitting }
        assertEquals(1, state.completedCycles.size)
        assertEquals(10.0, state.completedCycles.first().kmPerLiter, 0.001)
        assertEquals(10550.0, state.activeCycle?.referenceFullTank?.odometer ?: 0.0, 0.001)
        assertEquals(0, state.activeCycle?.partialEntries?.size)

        job.cancel()
    }

    @Test
    fun regressiveOdometerError_unlocksIsSubmittingSoUserCanCorrectAndRetry() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        awaitState { true }

        viewModel.onFormOdometerChanged("9500") // lower than 10000
        viewModel.onFormLitersChanged("20")
        viewModel.onFormPricePerLiterChanged("5.00")
        viewModel.saveFuelEntry()

        val errorState = awaitState { it.formErrorMessage != null }
        assertFalse(errorState.isSubmitting)
        assertEquals(0, errorState.allEntries.size)

        // Retry with valid odometer
        viewModel.onFormOdometerChanged("10300")
        viewModel.saveFuelEntry()
        val savedState = awaitState { it.allEntries.size == 1 }
        assertEquals(1, savedState.allEntries.size)
        assertFalse(savedState.isSubmitting)

        job.cancel()
    }

    @Test
    fun tankCapacityValidation_blocksSingleFillAboveLimit_allowsEqual_allowsPartialSumAndPreservesHistoryWhenUpdated() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        awaitState { true }

        // Capacidade do veículo configurado no setUp é 50.0 L
        viewModel.onFormOdometerChanged("10200")
        viewModel.onFormLitersChanged("50.5")
        viewModel.onFormPricePerLiterChanged("5.50")

        // Feedback imediato já alerta sobre capacidade excedida
        var state = awaitState { it.formErrorMessage != null }
        assertEquals(com.example.domain.model.FuelCalculationUtils.TANK_CAPACITY_EXCEEDED_ERROR, state.formErrorMessage)

        viewModel.saveFuelEntry()
        state = awaitState { it.formErrorMessage != null && !it.isSubmitting }
        assertEquals(com.example.domain.model.FuelCalculationUtils.TANK_CAPACITY_EXCEEDED_ERROR, state.formErrorMessage)
        assertEquals(0, state.allEntries.size)

        // Exatamente igual à capacidade (50.0 L) -> permitido
        viewModel.onFormLitersChanged("50.0")
        viewModel.saveFuelEntry()
        state = awaitState { it.allEntries.size == 1 && !it.isSubmitting }
        assertEquals(50.0, state.allEntries.first().liters, 0.001)

        // Dois abastecimentos parciais de 30L + 30L = 60L no mesmo ciclo -> permitido!
        viewModel.selectTab(0)
        viewModel.onFormOdometerChanged("10400")
        viewModel.onFormLitersChanged("30.0")
        viewModel.onFormPricePerLiterChanged("5.50")
        viewModel.onFormIsFullTankChanged(false)
        viewModel.saveFuelEntry()
        state = awaitState { it.allEntries.size == 2 && !it.isSubmitting }

        viewModel.selectTab(0)
        viewModel.onFormOdometerChanged("10600")
        viewModel.onFormLitersChanged("30.0")
        viewModel.onFormPricePerLiterChanged("5.50")
        viewModel.onFormIsFullTankChanged(false)
        viewModel.saveFuelEntry()
        state = awaitState { it.allEntries.size == 3 && !it.isSubmitting }
        assertEquals(60.0, state.activeCycle!!.accumulatedPartialLiters, 0.001)

        // Atualiza a capacidade do tanque do veículo para 45L -> registros antigos de 50L preservados
        val existingVehicle = vehicleRepository.getVehicleFlow().first()!!
        vehicleRepository.saveVehicle(existingVehicle.copy(tankCapacityLiters = 45.0))
        state = awaitState { (it.vehicle?.tankCapacityLiters ?: 0.0) == 45.0 }
        assertEquals(3, state.allEntries.size)

        job.cancel()
    }

    @Test
    fun bidirectionalCalculations_editableDateTime_editAndDeleteRecalculateCyclesAndOdometer() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        awaitState { true }

        // Cálculo bidirecional seguro com arredondamento
        viewModel.onFormLitersChanged("33.33")
        viewModel.onFormPricePerLiterChanged("5.79")
        var state = awaitState { it.formTotalPriceStr == "192.98" }
        assertEquals("192.98", state.formTotalPriceStr)

        // Alterar valor total recalcula preço/L
        viewModel.onFormTotalPriceChanged("200.00")
        state = awaitState { it.formPricePerLiterStr == "6.00" }
        assertEquals("6.00", state.formPricePerLiterStr)

        // Alterar data/hora manual e salvar 2 tanques cheios
        val customTs1 = 1_700_000_000_000L
        val customTs2 = 1_700_100_000_000L
        viewModel.onFormDateTimeChanged(customTs1)
        viewModel.onFormOdometerChanged("10000")
        viewModel.onFormLitersChanged("40.0")
        viewModel.onFormPricePerLiterChanged("5.00")
        viewModel.onFormIsFullTankChanged(true)
        viewModel.saveFuelEntry()
        state = awaitState { it.allEntries.size == 1 && !it.isSubmitting }
        assertEquals(customTs1, state.allEntries.first().timestamp)

        viewModel.selectTab(0)
        viewModel.onFormDateTimeChanged(customTs2)
        viewModel.onFormOdometerChanged("10400")
        viewModel.onFormLitersChanged("40.0")
        viewModel.onFormPricePerLiterChanged("5.00")
        viewModel.onFormIsFullTankChanged(true)
        viewModel.saveFuelEntry()
        state = awaitState { it.allEntries.size == 2 && !it.isSubmitting }
        assertEquals(1, state.completedCycles.size)
        assertEquals(10.0, state.completedCycles.first().kmPerLiter, 0.001)

        // Editar segundo abastecimento para 10500 km -> consumo recalculado para 12.5 km/L e odômetro 10500
        val secondEntry = state.allEntries.maxByOrNull { it.odometer }!!
        viewModel.editEntry(secondEntry)
        viewModel.onFormOdometerChanged("10500")
        viewModel.saveFuelEntry()
        state = awaitState { (it.vehicle?.currentOdometer ?: 0.0) == 10500.0 && !it.isSubmitting }
        assertEquals(12.5, state.completedCycles.first().kmPerLiter, 0.001)

        // Excluir segundo abastecimento -> ciclos voltam a 0 e odômetro volta a 10000
        viewModel.confirmDelete(state.allEntries.maxByOrNull { it.odometer }!!)
        viewModel.executeDelete()
        state = awaitState { it.allEntries.size == 1 && !it.isDeleting }
        assertEquals(0, state.completedCycles.size)
        assertEquals(10000.0, state.vehicle?.currentOdometer ?: 0.0, 0.001)

        job.cancel()
    }

    @Test
    fun formFuelType_automaticallyPullsLastRecordedFuelEntryAndRespectsManualOverride() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        awaitState { true }

        // Simula abastecimento registrado fora da aba (ex.: botão rápido do Cockpit) com Etanol
        fuelRepository.addFuelEntry(
            com.example.database.entity.FuelEntryEntity(
                vehicleId = 1L,
                timestamp = 1_750_000_000_000L,
                odometer = 10_100.0,
                liters = 35.0,
                pricePerLiter = 3.99,
                totalPrice = 139.65,
                fuelType = FuelTypeCatalog.ETANOL,
                gasStation = "Posto Flex",
                isFullTank = true,
                notes = ""
            )
        )

        var state = awaitState { it.lastEntry?.fuelType == FuelTypeCatalog.ETANOL }
        assertEquals(FuelTypeCatalog.ETANOL, state.formFuelType)

        // Troca manual pelo usuário na aba Abastecer deve ser respeitada
        viewModel.onFormFuelTypeChanged(FuelTypeCatalog.DIESEL_S10)
        state = awaitState { it.formFuelType == FuelTypeCatalog.DIESEL_S10 }
        assertEquals(FuelTypeCatalog.DIESEL_S10, state.formFuelType)

        // Resetar formulário volta a puxar o último abastecimento registrado (Etanol)
        viewModel.resetForm()
        state = awaitState { it.formFuelType == FuelTypeCatalog.ETANOL }
        assertEquals(FuelTypeCatalog.ETANOL, state.formFuelType)

        // Novo abastecimento em GNV passa a ser o novo combustível puxado automaticamente
        viewModel.onFormFuelTypeChanged(FuelTypeCatalog.GNV)
        viewModel.onFormOdometerChanged("10400")
        viewModel.onFormLitersChanged("18.0")
        viewModel.onFormPricePerLiterChanged("4.79")
        viewModel.saveFuelEntry()

        state = awaitState { it.allEntries.size == 2 && !it.isSubmitting }
        assertEquals(FuelTypeCatalog.GNV, state.lastEntry?.fuelType)
        assertEquals(FuelTypeCatalog.GNV, state.formFuelType)

        job.cancel()
    }
}
