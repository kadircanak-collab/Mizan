package com.mizan.app.ui.screens.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mizan.app.data.repository.MizanRepository
import com.mizan.app.domain.model.DailyDashboard
import com.mizan.app.domain.model.HistorySummary
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class MicroHistoryUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val anchorEndDate: LocalDate = LocalDate.now(),
    val history: HistorySummary? = null,
    val selectedDayDashboard: DailyDashboard? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

class MicroHistoryViewModel(
    private val repository: MizanRepository,
    initialDate: LocalDate,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MicroHistoryUiState(
            selectedDate = initialDate,
            anchorEndDate = if (initialDate.isBefore(LocalDate.now().minusDays(6))) {
                initialDate
            } else {
                maxOf(initialDate, LocalDate.now())
            },
        ),
    )
    val uiState: StateFlow<MicroHistoryUiState> = _uiState.asStateFlow()

    private var dayDetailJob: Job? = null

    init {
        loadAll()
    }

    fun selectDay(date: LocalDate) {
        _uiState.update { it.copy(selectedDate = date) }
        loadDayDetail(date)
    }

    fun loadAll() {
        val state = _uiState.value
        dayDetailJob?.cancel()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                val history = repository.getHistory(endDate = state.anchorEndDate, days = 7)
                val dayDash = repository.getDailyDashboard(state.selectedDate)
                history to dayDash
            }.onSuccess { (history, dayDash) ->
                _uiState.update {
                    it.copy(
                        history = history,
                        selectedDayDashboard = dayDash,
                        isLoading = false,
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Geçmiş veriler yüklenirken bir sorun oluştu.",
                    )
                }
            }
        }
    }

    private fun loadDayDetail(date: LocalDate) {
        dayDetailJob?.cancel()
        dayDetailJob = viewModelScope.launch {
            runCatching { repository.getDailyDashboard(date) }
                .onSuccess { dayDash ->
                    _uiState.update { it.copy(selectedDayDashboard = dayDash) }
                }
        }
    }

    class Factory(
        private val repository: MizanRepository,
        private val initialDate: LocalDate,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MicroHistoryViewModel(repository, initialDate) as T
    }
}
