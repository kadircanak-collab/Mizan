package com.mizan.app.ui.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mizan.app.data.repository.MizanRepository
import com.mizan.app.domain.model.CalorieLightStatus
import com.mizan.app.domain.model.ConnectionMode
import com.mizan.app.domain.model.DailyDashboard
import com.mizan.app.domain.model.DayHistoryItem
import com.mizan.app.domain.model.MealEntry
import com.mizan.app.domain.model.Sex
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

data class DashboardUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val dashboard: DailyDashboard? = null,
    val weekDayStatuses: Map<LocalDate, CalorieLightStatus?> = emptyMap(),
    val userSex: Sex = Sex.MALE,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
)

class DashboardViewModel(
    private val repository: MizanRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    val connectionMode: StateFlow<ConnectionMode> = repository.connectionMode

    private var refreshJob: Job? = null

    init {
        refresh()
    }

    fun selectDate(date: LocalDate) {
        if (date == _uiState.value.selectedDate && _uiState.value.dashboard != null) return
        _uiState.update { it.copy(selectedDate = date) }
        refresh()
    }

    fun refresh() {
        val date = _uiState.value.selectedDate
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.dashboard == null, errorMessage = null) }
            runCatching {
                val profile = repository.getProfile()
                val daily = repository.getDailyDashboard(date)
                val weekSunday = date.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
                val history = repository.getHistory(endDate = weekSunday, days = 7)
                val statusMap = history.days.associate { item ->
                    item.logDate to if (item.mealCount > 0) item.lightStatus else null
                }
                Triple(profile.sex, daily, statusMap)
            }.onSuccess { (sex, daily, statusMap) ->
                _uiState.update {
                    it.copy(
                        userSex = sex,
                        dashboard = daily,
                        weekDayStatuses = statusMap,
                        isLoading = false,
                        errorMessage = null,
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Günlük veriler yüklenemedi",
                    )
                }
            }
        }
    }

    fun updateSimpleFoodQuantity(mealId: Int, newQuantity: Double, unit: String) {
        viewModelScope.launch {
            runCatching {
                repository.updateSimpleMeal(mealId, newQuantity, unit)
            }.onSuccess {
                _uiState.update { it.copy(snackbarMessage = "Porsiyon güncellendi") }
                refresh()
            }.onFailure {
                _uiState.update { it.copy(snackbarMessage = "Porsiyon güncellenemedi") }
            }
        }
    }

    fun deleteMeal(entry: MealEntry) {
        viewModelScope.launch {
            runCatching { repository.deleteMeal(entry.id) }
                .onSuccess {
                    _uiState.update { it.copy(snackbarMessage = "${entry.name} silindi") }
                    refresh()
                }
                .onFailure {
                    _uiState.update { it.copy(snackbarMessage = "Kayıt silinemedi") }
                }
        }
    }

    fun deleteMealById(mealId: Int) {
        viewModelScope.launch {
            runCatching { repository.deleteMeal(mealId) }
                .onSuccess {
                    _uiState.update { it.copy(snackbarMessage = "Besin kaydı silindi") }
                    refresh()
                }
                .onFailure {
                    _uiState.update { it.copy(snackbarMessage = "Kayıt silinemedi") }
                }
        }
    }

    fun saveCompositeAsTemplate(entry: MealEntry) {
        viewModelScope.launch {
            runCatching { repository.saveMealAsTemplate(entry.id, entry.name) }
                .onSuccess {
                    _uiState.update { it.copy(snackbarMessage = "${entry.name} tariflerine kaydedildi") }
                }
                .onFailure {
                    _uiState.update { it.copy(snackbarMessage = "Tarif kaydedilemedi") }
                }
        }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    suspend fun loadMonthHistory(yearMonth: YearMonth): Map<LocalDate, DayHistoryItem> {
        return runCatching {
            val endDate = yearMonth.atEndOfMonth()
            val history = repository.getHistory(endDate = endDate, days = yearMonth.lengthOfMonth())
            history.days.associateBy { it.logDate }
        }.getOrDefault(emptyMap())
    }

    class Factory(private val repository: MizanRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DashboardViewModel(repository) as T
    }
}
