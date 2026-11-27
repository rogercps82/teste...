package com.example.features.vehicle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.constants.AppConstants
import com.example.core.datastore.PreferencesManager
import com.example.core.util.Formatters
import com.example.domain.model.Vehicle
import com.example.domain.repository.VehicleRepository
import com.example.ui.theme.VehicleThemeColor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs

data class PendingVehicleData(
    val brand: String,
    val model: String,
    val year: Int,
    val plate: String,
    val vin: String,
    val fuelType: String,
    val tankCapacity: Double,
    val initialOdometer: Double,
    val currentOdometer: Double,
    val notes: String
)

data class VehicleProfileUiState(
    val vehicle: Vehicle? = null,
    val isSaving: Boolean = false,
    val successMessage: String? = null,
    val errorMessage: String? = null,
    val showOdometerConfirmation: Boolean = false,
    val pendingCurrentOdometer: Double? = null,
    val pendingVehicleData: PendingVehicleData? = null,
    val inconsistencyMessage: String? = null,
    val selectedThemeColor: VehicleThemeColor = VehicleThemeColor.ORANGE,
    val isCardBorderAnimationEnabled: Boolean = true
)

class VehicleProfileViewModel(
    private val repository: VehicleRepository,
    private val preferencesManager: PreferencesManager? = null
) : ViewModel() {

    private val _isSaving = MutableStateFlow(false)
    private val _message = MutableStateFlow<Pair<String?, String?>>(null to null)
    private val _showOdometerConfirmation = MutableStateFlow(false)
    private val _pendingCurrentOdometer = MutableStateFlow<Double?>(null)
    private val _pendingVehicleData = MutableStateFlow<PendingVehicleData?>(null)
    private val _inconsistencyMessage = MutableStateFlow<String?>(null)
    private val writeMutex = Mutex()

    private val accentColorFlow = (preferencesManager?.vehicleAccentColor ?: flowOf("ORANGE"))
        .stateIn(viewModelScope, SharingStarted.Eagerly, "ORANGE")

    private val cardBorderAnimFlow = (preferencesManager?.cardBorderAnimationEnabled ?: flowOf(true))
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    private val selectedThemeColorFlow = accentColorFlow.map { VehicleThemeColor.fromId(it) }

    val uiState: StateFlow<VehicleProfileUiState> = combine(
        repository.getVehicleFlow(),
        _isSaving,
        _message,
        selectedThemeColorFlow,
        _showOdometerConfirmation
    ) { vehicle, saving, message, color, showConfirm ->
        Item1(vehicle, saving, message, color, showConfirm)
    }.combine(
        combine(
            _pendingCurrentOdometer,
            _pendingVehicleData,
            _inconsistencyMessage,
            cardBorderAnimFlow
        ) { pendingKm, pendingData, inconsistency, borderAnim ->
            Item2(pendingKm, pendingData, inconsistency, borderAnim)
        }
    ) { i1, i2 ->
        VehicleProfileUiState(
            vehicle = i1.vehicle,
            isSaving = i1.isSaving,
            errorMessage = i1.message.first,
            successMessage = i1.message.second,
            selectedThemeColor = i1.color,
            showOdometerConfirmation = i1.showConfirm,
            pendingCurrentOdometer = i2.pendingKm,
            pendingVehicleData = i2.pendingData,
            inconsistencyMessage = i2.inconsistency,
            isCardBorderAnimationEnabled = i2.borderAnim
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VehicleProfileUiState()
    )

    fun selectThemeColor(color: VehicleThemeColor) {
        viewModelScope.launch {
            preferencesManager?.setVehicleAccentColor(color.id)
        }
    }

    fun setCardBorderAnimationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager?.setCardBorderAnimationEnabled(enabled)
        }
    }

    fun saveVehicle(
        brand: String,
        model: String,
        year: Int?,
        plate: String,
        vin: String,
        fuelType: String,
        tankCapacity: Double?,
        initialOdometer: Double?,
        currentOdometer: Double?,
        notes: String
    ) {
        viewModelScope.launch {
            writeMutex.withLock {
                _isSaving.value = true
                _message.value = null to null
                try {
                    if (tankCapacity == null || !tankCapacity.isFinite() || tankCapacity <= 0.0) {
                        _message.value = "Informe uma capacidade do tanque válida (maior que zero litros)." to null
                        return@withLock
                    }

                    val newOdometer = currentOdometer ?: 0.0
                    if (!newOdometer.isFinite() || newOdometer < 0.0) {
                        _message.value = "Informe um odômetro atual válido." to null
                        return@withLock
                    }

                    val initOdo = initialOdometer ?: 0.0
                    if (!initOdo.isFinite() || initOdo < 0.0) {
                        _message.value = "Informe um odômetro inicial válido." to null
                        return@withLock
                    }

                    val current = repository.getVehicle()
                    val prevOdometer = current?.currentOdometer ?: 0.0
                    val maxHistorical = repository.getMaxHistoricalOdometer()
                    val isOdometerChanged = current != null && abs(newOdometer - prevOdometer) > 0.001
                    val isLowerThanHistorical = maxHistorical > 0.0 && newOdometer + 0.001 < maxHistorical

                    // Qualquer alteração manual do odômetro ou valor inferior ao histórico exige confirmação explícita
                    if (isOdometerChanged || isLowerThanHistorical) {
                        _pendingCurrentOdometer.value = newOdometer
                        _pendingVehicleData.value = PendingVehicleData(
                            brand = brand,
                            model = model,
                            year = year ?: (current?.year ?: 2026),
                            plate = plate,
                            vin = vin,
                            fuelType = fuelType,
                            tankCapacity = tankCapacity,
                            initialOdometer = initOdo,
                            currentOdometer = newOdometer,
                            notes = notes
                        )
                        _inconsistencyMessage.value = when {
                            isLowerThanHistorical ->
                                "Atenção: o odômetro informado (${Formatters.formatNumber(newOdometer, 0)} km) é inferior ao maior registro histórico (${Formatters.formatNumber(maxHistorical, 0)} km) em abastecimentos ou manutenções."
                            current != null && newOdometer + 0.001 < prevOdometer -> {
                                val diff = prevOdometer - newOdometer
                                "O odômetro informado (${Formatters.formatNumber(newOdometer, 0)} km) é inferior ao registrado anteriormente (${Formatters.formatNumber(prevOdometer, 0)} km - redução de ${Formatters.formatNumber(diff, 0)} km). Deseja confirmar essa correção manual?"
                            }
                            else -> null
                        }
                        _showOdometerConfirmation.value = true
                        return@withLock
                    }

                    val nowTs = System.currentTimeMillis()
                    val updated = Vehicle(
                        id = AppConstants.SINGLE_VEHICLE_ID,
                        brand = brand.trim().ifEmpty { "AUTOVEX" },
                        model = model.trim().ifEmpty { "GT" },
                        year = year ?: (current?.year ?: 2026),
                        plate = plate.trim().uppercase(),
                        vin = vin.trim().uppercase(),
                        fuelType = fuelType.trim().ifEmpty { "Flex" },
                        tankCapacityLiters = tankCapacity,
                        initialOdometer = initOdo,
                        currentOdometer = newOdometer,
                        notes = notes.trim(),
                        createdAt = current?.createdAt ?: nowTs,
                        updatedAt = nowTs
                    )
                    repository.saveVehicle(updated)
                    if (current != null && abs(newOdometer - prevOdometer) > 0.001) {
                        preferencesManager?.recordManualOdometerChange(
                            previousKm = prevOdometer,
                            newKm = newOdometer,
                            source = "PERFIL_VEICULO",
                            timestamp = nowTs
                        )
                    }
                    _message.value = null to "Veículo salvo com sucesso!"
                } catch (e: Exception) {
                    _message.value = "Erro ao salvar veículo: ${e.message}" to null
                } finally {
                    _isSaving.value = false
                }
            }
        }
    }

    fun confirmOdometerUpdate() {
        val pending = _pendingVehicleData.value ?: return
        viewModelScope.launch {
            writeMutex.withLock {
                _isSaving.value = true
                _message.value = null to null
                try {
                    if (!pending.tankCapacity.isFinite() || pending.tankCapacity <= 0.0) {
                        _message.value = "Informe uma capacidade do tanque válida (maior que zero litros)." to null
                        return@withLock
                    }
                    val current = repository.getVehicle()
                    val prevOdometer = current?.currentOdometer
                    val nowTs = System.currentTimeMillis()
                    val updated = Vehicle(
                        id = AppConstants.SINGLE_VEHICLE_ID,
                        brand = pending.brand.trim().ifEmpty { "AUTOVEX" },
                        model = pending.model.trim().ifEmpty { "GT" },
                        year = pending.year,
                        plate = pending.plate.trim().uppercase(),
                        vin = pending.vin.trim().uppercase(),
                        fuelType = pending.fuelType.trim().ifEmpty { "Flex" },
                        tankCapacityLiters = pending.tankCapacity,
                        initialOdometer = pending.initialOdometer,
                        currentOdometer = pending.currentOdometer,
                        notes = pending.notes.trim(),
                        createdAt = current?.createdAt ?: nowTs,
                        updatedAt = nowTs
                    )
                    repository.saveVehicle(updated)
                    if (prevOdometer != null && abs(pending.currentOdometer - prevOdometer) > 0.001) {
                        preferencesManager?.recordManualOdometerChange(
                            previousKm = prevOdometer,
                            newKm = pending.currentOdometer,
                            source = "PERFIL_VEICULO_CONFIRMADA",
                            timestamp = nowTs
                        )
                    }
                    _message.value = null to "Odômetro e dados do veículo atualizados com sucesso! Históricos preservados."
                } catch (e: Exception) {
                    _message.value = "Erro ao salvar veículo: ${e.message}" to null
                } finally {
                    _showOdometerConfirmation.value = false
                    _pendingCurrentOdometer.value = null
                    _pendingVehicleData.value = null
                    _inconsistencyMessage.value = null
                    _isSaving.value = false
                }
            }
        }
    }

    fun cancelOdometerUpdate() {
        _showOdometerConfirmation.value = false
        _pendingCurrentOdometer.value = null
        _pendingVehicleData.value = null
        _inconsistencyMessage.value = null
    }

    fun clearMessage() {
        _message.value = null to null
    }

    class Factory(
        private val repository: VehicleRepository,
        private val preferencesManager: PreferencesManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VehicleProfileViewModel(repository, preferencesManager) as T
        }
    }
}

private data class Item1(
    val vehicle: Vehicle?,
    val isSaving: Boolean,
    val message: Pair<String?, String?>,
    val color: VehicleThemeColor,
    val showConfirm: Boolean
)

private data class Item2(
    val pendingKm: Double?,
    val pendingData: PendingVehicleData?,
    val inconsistency: String?,
    val borderAnim: Boolean
)

