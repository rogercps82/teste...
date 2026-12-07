package com.example.features.opening

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.datastore.PreferencesManager
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.OpeningEstimateDiagnostic
import com.example.domain.model.OpeningEstimateState
import com.example.domain.model.SmartOpeningEstimator
import com.example.domain.model.SmartOpeningTelemetry
import com.example.domain.repository.FuelRepository
import com.example.domain.repository.TripRepository
import com.example.domain.repository.VehicleRepository
import com.example.features.trips.TripOperationalCoordinator
import com.example.features.trips.TripOperationalSnapshot
import com.example.features.trips.gps.TripGpsLiveSnapshot
import com.example.features.trips.gps.TripGpsTrackingCoordinator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SmartOpeningUiState(
    val isLoading: Boolean = true,
    val telemetry: SmartOpeningTelemetry = SmartOpeningTelemetry(
        estimateState = OpeningEstimateState.Loading()
    ),
    val tripOperational: TripOperationalSnapshot = TripOperationalSnapshot(),
    val tripGpsSnapshot: TripGpsLiveSnapshot = TripGpsLiveSnapshot(),
    val currentVehicleOdometer: Double = 0.0,
    val pendingFinishTripDialogTarget: TripEntryEntity? = null,
    val tripFeedbackError: String? = null,
    val readErrorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class SmartOpeningViewModel(
    private val vehicleRepository: VehicleRepository,
    private val fuelRepository: FuelRepository,
    private val tripRepository: TripRepository? = null,
    private val preferencesManager: PreferencesManager? = null,
    private val operationalCoordinator: TripOperationalCoordinator = TripOperationalCoordinator(),
    private val gpsTrackingCoordinator: TripGpsTrackingCoordinator? = null
) : ViewModel() {

    private val _hasEnteredCockpit = MutableStateFlow(false)
    val hasEnteredCockpit: StateFlow<Boolean> = _hasEnteredCockpit.asStateFlow()

    private val _dialogTripTarget = MutableStateFlow<TripEntryEntity?>(null)
    private val _feedbackError = MutableStateFlow<String?>(null)
    private val _reloadTrigger = MutableStateFlow(0)

    private fun buildTripStream() = combine(
        tripRepository?.getAllTrips() ?: flowOf(emptyList()),
        tripRepository?.getActiveTrip() ?: flowOf(null),
        preferencesManager?.closedDays ?: flowOf(emptySet()),
        operationalCoordinator.editingTripId,
        operationalCoordinator.pendingFinalizationTripId,
        gpsTrackingCoordinator?.snapshot ?: flowOf(TripGpsLiveSnapshot())
    ) { trips, activeTrip, closedDays, editingId, pendingId, gpsSnapshot ->
        TripOperationalCoordinator.resolveSnapshot(
            trips = trips,
            activeTrip = activeTrip,
            closedDays = closedDays,
            editingTripId = editingId,
            pendingFinalizationTripId = pendingId
        )
    }

    val uiState: StateFlow<SmartOpeningUiState> = _reloadTrigger
        .flatMapLatest {
            combine(
                vehicleRepository.getVehicleFlow(),
                fuelRepository.getAllEntries(),
                buildTripStream(),
                _dialogTripTarget,
                _feedbackError
            ) { vehicle, fuelEntries, tripSnapshot, dialogTarget, errorMsg ->
                SmartOpeningUiState(
                    isLoading = false,
                    telemetry = SmartOpeningEstimator.evaluate(
                        vehicle = vehicle,
                        fuelEntries = fuelEntries
                    ),
                    tripOperational = tripSnapshot,
                    tripGpsSnapshot = gpsTrackingCoordinator?.snapshot?.value ?: TripGpsLiveSnapshot(),
                    currentVehicleOdometer = vehicle?.currentOdometer ?: 0.0,
                    pendingFinishTripDialogTarget = dialogTarget,
                    tripFeedbackError = errorMsg,
                    readErrorMessage = null
                )
            }
                .onStart {
                    emit(
                        SmartOpeningUiState(
                            isLoading = true,
                            telemetry = SmartOpeningTelemetry(
                                estimateState = OpeningEstimateState.Loading()
                            )
                        )
                    )
                }
                .catch { error ->
                    val errorDetail = error.message?.takeIf { it.isNotBlank() }
                        ?: "Falha ao consultar os ciclos de abastecimento no banco local."
                    emit(
                        SmartOpeningUiState(
                            isLoading = false,
                            telemetry = SmartOpeningTelemetry(
                                estimateState = OpeningEstimateState.Error(
                                    message = SmartOpeningTelemetry.MSG_ESTIMATE_ERROR,
                                    detail = errorDetail
                                ),
                                diagnostic = OpeningEstimateDiagnostic(
                                    failureReason = "READ_ERROR: $errorDetail"
                                )
                            ),
                            readErrorMessage = errorDetail
                        )
                    )
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = SmartOpeningUiState(
                isLoading = true,
                telemetry = SmartOpeningTelemetry(
                    estimateState = OpeningEstimateState.Loading()
                )
            )
        )

    fun retryLoad() {
        _reloadTrigger.value += 1
    }

    fun refresh() {
        _reloadTrigger.value += 1
    }

    fun enterCockpit() {
        _hasEnteredCockpit.value = true
    }

    fun requestFinishTrip(trip: TripEntryEntity) {
        operationalCoordinator.setPendingFinalizationTrip(trip.id)
        _dialogTripTarget.value = trip
        _feedbackError.value = null
    }

    fun dismissFinishTripDialog() {
        operationalCoordinator.setPendingFinalizationTrip(null)
        _dialogTripTarget.value = null
        _feedbackError.value = null
    }

    fun confirmFinishTrip(tripId: Long, endOdometer: Double, closeDay: Boolean) {
        val repo = tripRepository ?: return
        viewModelScope.launch {
            val res = repo.finishTrip(
                tripId = tripId,
                endOdometer = endOdometer,
                endTimestamp = System.currentTimeMillis()
            )
            res.onSuccess {
                if (closeDay && preferencesManager != null) {
                    val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    preferencesManager.markDayClosed(todayStr)
                }
                operationalCoordinator.setPendingFinalizationTrip(null)
                _dialogTripTarget.value = null
                _feedbackError.value = null
            }.onFailure { err ->
                _feedbackError.value = err.message ?: "Não foi possível finalizar o deslocamento."
            }
        }
    }

    class Factory(
        private val vehicleRepository: VehicleRepository,
        private val fuelRepository: FuelRepository,
        private val tripRepository: TripRepository? = null,
        private val preferencesManager: PreferencesManager? = null,
        private val operationalCoordinator: TripOperationalCoordinator = TripOperationalCoordinator(),
        private val gpsTrackingCoordinator: TripGpsTrackingCoordinator? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SmartOpeningViewModel::class.java)) {
                return SmartOpeningViewModel(
                    vehicleRepository = vehicleRepository,
                    fuelRepository = fuelRepository,
                    tripRepository = tripRepository,
                    preferencesManager = preferencesManager,
                    operationalCoordinator = operationalCoordinator,
                    gpsTrackingCoordinator = gpsTrackingCoordinator
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
