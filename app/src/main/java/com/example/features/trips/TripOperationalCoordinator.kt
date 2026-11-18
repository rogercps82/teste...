package com.example.features.trips

import com.example.database.entity.TripEntryEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 4 estados operacionais estritamente mutuamente exclusivos (+ IDLE quando nenhum se aplica),
 * compartilhados como fonte única de verdade entre a Tela de Abertura Inteligente e o Módulo Viagens.
 */
enum class TripOperationalStatus {
    IN_PROGRESS,           // 1. Deslocamento em andamento (exibe animação do carro na tela principal)
    EDITING,               // 2. Editando deslocamento
    PENDING_FINALIZATION,  // 3. Finalização pendente (diálogo aberto ou viagem aberta de dia anterior)
    DAY_CLOSED,            // 4. Dia encerrado
    IDLE                   // Nenhum dos 4 estados aplicáveis
}

data class TripOperationalSnapshot(
    val status: TripOperationalStatus = TripOperationalStatus.IDLE,
    val subjectTrip: TripEntryEntity? = null
)

class TripOperationalCoordinator {

    private val _editingTripId = MutableStateFlow<Long?>(null)
    val editingTripId: StateFlow<Long?> = _editingTripId.asStateFlow()

    private val _pendingFinalizationTripId = MutableStateFlow<Long?>(null)
    val pendingFinalizationTripId: StateFlow<Long?> = _pendingFinalizationTripId.asStateFlow()

    fun setEditingTrip(tripId: Long?) {
        _editingTripId.value = tripId
    }

    fun setPendingFinalizationTrip(tripId: Long?) {
        _pendingFinalizationTripId.value = tripId
    }

    fun clearTransientStates() {
        _editingTripId.value = null
        _pendingFinalizationTripId.value = null
    }

    companion object {
        fun resolveSnapshot(
            trips: List<TripEntryEntity>,
            activeTrip: TripEntryEntity?,
            closedDays: Set<String>,
            editingTripId: Long?,
            pendingFinalizationTripId: Long?,
            nowMillis: Long = System.currentTimeMillis()
        ): TripOperationalSnapshot {
            // Prioridade 1: Editando deslocamento (bloqueia animação de andamento simultânea)
            if (editingTripId != null) {
                val editingTrip = trips.find { it.id == editingTripId } ?: activeTrip
                if (editingTrip != null) {
                    return TripOperationalSnapshot(
                        status = TripOperationalStatus.EDITING,
                        subjectTrip = editingTrip
                    )
                }
            }

            // Prioridade 2: Finalização pendente (usuário iniciou finalização ou há viagem em aberto de dia anterior)
            if (pendingFinalizationTripId != null) {
                val pendingTrip = trips.find { it.id == pendingFinalizationTripId } ?: activeTrip
                if (pendingTrip != null && pendingTrip.endTimestamp == null) {
                    return TripOperationalSnapshot(
                        status = TripOperationalStatus.PENDING_FINALIZATION,
                        subjectTrip = pendingTrip
                    )
                }
            }

            if (activeTrip != null) {
                val isSameDayAsNow = isSameCalendarDay(activeTrip.startTimestamp, nowMillis)
                return if (!isSameDayAsNow) {
                    TripOperationalSnapshot(
                        status = TripOperationalStatus.PENDING_FINALIZATION,
                        subjectTrip = activeTrip
                    )
                } else {
                    TripOperationalSnapshot(
                        status = TripOperationalStatus.IN_PROGRESS,
                        subjectTrip = activeTrip
                    )
                }
            }

            // Prioridade 4: Dia encerrado (somente quando não há deslocamento ativo/pendente/em edição)
            val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
            if (closedDays.contains(todayStr)) {
                return TripOperationalSnapshot(
                    status = TripOperationalStatus.DAY_CLOSED,
                    subjectTrip = null
                )
            }

            return TripOperationalSnapshot(
                status = TripOperationalStatus.IDLE,
                subjectTrip = null
            )
        }

        internal fun isSameCalendarDay(tsA: Long, tsB: Long): Boolean {
            val calA = Calendar.getInstance().apply { timeInMillis = tsA }
            val calB = Calendar.getInstance().apply { timeInMillis = tsB }
            return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
                calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
        }
    }
}
