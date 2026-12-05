package com.mizan.app.ui.screens.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mizan.app.data.repository.MizanRepository
import com.mizan.app.domain.calculator.MetabolismCalculator
import com.mizan.app.domain.model.DailyDashboard
import com.mizan.app.domain.model.HistorySummary
import com.mizan.app.domain.model.PeriodEvaluationSummary
import com.mizan.app.domain.model.UserProfile
import com.mizan.app.domain.model.WeeklySliceSummary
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

enum class EvaluationTab(val labelTr: String) {
    WEEKLY("Haftalık"),
    MONTHLY("Aylık"),
    MICROS("Mikro Besin"),
}

data class MicroHistoryUiState(
    val selectedTab: EvaluationTab = EvaluationTab.WEEKLY,
    val profile: UserProfile? = null,
    // Weekly evaluation state (Monday .. Sunday)
    val weekStart: LocalDate = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
    val weeklyHistory: HistorySummary? = null,
    val weeklyEval: PeriodEvaluationSummary? = null,
    // Monthly evaluation state
    val selectedMonth: YearMonth = YearMonth.now(),
    val monthlyEval: PeriodEvaluationSummary? = null,
    val monthlyWeeks: List<WeeklySliceSummary> = emptyList(),
    // Selected day (for daily micro detail + chart inspection)
    val selectedDate: LocalDate = LocalDate.now(),
    val selectedDayDashboard: DailyDashboard? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
) {
    val weekEnd: LocalDate get() = weekStart.plusDays(6)
    val canGoNextWeek: Boolean
        get() = weekStart.isBefore(LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)))
    val canGoNextMonth: Boolean
        get() = selectedMonth.isBefore(YearMonth.now())
    val canGoNextDay: Boolean
        get() = selectedDate.isBefore(LocalDate.now())
}

class MicroHistoryViewModel(
    private val repository: MizanRepository,
    initialDate: LocalDate,
) : ViewModel() {

    private val initialMonday = initialDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    private val _uiState = MutableStateFlow(
        MicroHistoryUiState(
            selectedTab = EvaluationTab.WEEKLY,
            weekStart = initialMonday,
            selectedMonth = YearMonth.from(initialDate),
            selectedDate = initialDate,
        ),
    )
    val uiState: StateFlow<MicroHistoryUiState> = _uiState.asStateFlow()

    private var weekJob: Job? = null
    private var monthJob: Job? = null
    private var dayDetailJob: Job? = null

    init {
        loadAll()
    }

    fun selectTab(tab: EvaluationTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        if (tab == EvaluationTab.MONTHLY && _uiState.value.monthlyEval == null) {
            loadMonth(_uiState.value.selectedMonth)
        }
    }

    fun shiftWeek(deltaWeeks: Long) {
        val currentMonday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val targetMonday = _uiState.value.weekStart.plusWeeks(deltaWeeks)
        if (targetMonday.isAfter(currentMonday)) return
        val newSelectedDay = if (targetMonday == currentMonday) LocalDate.now() else targetMonday
        _uiState.update { it.copy(weekStart = targetMonday, selectedDate = newSelectedDay) }
        loadWeek(targetMonday)
        loadDayDetail(newSelectedDay)
    }

    fun jumpToWeek(anyDateInWeek: LocalDate) {
        val currentMonday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val targetMonday = minOf(
            anyDateInWeek.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
            currentMonday,
        )
        _uiState.update {
            it.copy(
                selectedTab = EvaluationTab.WEEKLY,
                weekStart = targetMonday,
                selectedDate = anyDateInWeek,
            )
        }
        loadWeek(targetMonday)
        loadDayDetail(anyDateInWeek)
    }

    fun shiftMonth(deltaMonths: Long) {
        val next = _uiState.value.selectedMonth.plusMonths(deltaMonths)
        if (next.isAfter(YearMonth.now())) return
        _uiState.update { it.copy(selectedMonth = next) }
        loadMonth(next)
    }

    fun selectDay(date: LocalDate) {
        _uiState.update { it.copy(selectedDate = date) }
        loadDayDetail(date)
    }

    fun shiftDay(deltaDays: Long) {
        val next = _uiState.value.selectedDate.plusDays(deltaDays)
        if (next.isAfter(LocalDate.now())) return
        _uiState.update { it.copy(selectedDate = next) }
        loadDayDetail(next)
    }

    fun openMicrosForDay(date: LocalDate) {
        _uiState.update { it.copy(selectedDate = date, selectedTab = EvaluationTab.MICROS) }
        loadDayDetail(date)
    }

    fun loadAll() {
        val state = _uiState.value
        weekJob?.cancel()
        monthJob?.cancel()
        dayDetailJob?.cancel()

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                val profile = repository.getProfile()
                val weekHistory = repository.getHistory(endDate = state.weekEnd, days = 7)
                val weekEval = MetabolismCalculator.evaluatePeriod(weekHistory)
                val monthEnd = state.selectedMonth.atEndOfMonth()
                val monthHistory = repository.getHistory(
                    endDate = monthEnd,
                    days = state.selectedMonth.lengthOfMonth(),
                )
                val monthEval = MetabolismCalculator.evaluatePeriod(monthHistory)
                val monthWeeks = MetabolismCalculator.sliceMonthIntoWeeks(monthHistory.days)
                val dayDash = repository.getDailyDashboard(state.selectedDate)
                LoadedBundle(profile, weekHistory, weekEval, monthEval, monthWeeks, dayDash)
            }.onSuccess { bundle ->
                _uiState.update {
                    it.copy(
                        profile = bundle.profile,
                        weeklyHistory = bundle.weekHistory,
                        weeklyEval = bundle.weekEval,
                        monthlyEval = bundle.monthEval,
                        monthlyWeeks = bundle.monthWeeks,
                        selectedDayDashboard = bundle.dayDash,
                        isLoading = false,
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Değerlendirme verileri yüklenirken bir sorun oluştu.",
                    )
                }
            }
        }
    }

    private fun loadWeek(monday: LocalDate) {
        weekJob?.cancel()
        weekJob = viewModelScope.launch {
            runCatching {
                val history = repository.getHistory(endDate = monday.plusDays(6), days = 7)
                history to MetabolismCalculator.evaluatePeriod(history)
            }.onSuccess { (history, eval) ->
                _uiState.update { it.copy(weeklyHistory = history, weeklyEval = eval) }
            }
        }
    }

    private fun loadMonth(month: YearMonth) {
        monthJob?.cancel()
        monthJob = viewModelScope.launch {
            runCatching {
                val history = repository.getHistory(
                    endDate = month.atEndOfMonth(),
                    days = month.lengthOfMonth(),
                )
                val eval = MetabolismCalculator.evaluatePeriod(history)
                val weeks = MetabolismCalculator.sliceMonthIntoWeeks(history.days)
                eval to weeks
            }.onSuccess { (eval, weeks) ->
                _uiState.update { it.copy(monthlyEval = eval, monthlyWeeks = weeks) }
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

    private data class LoadedBundle(
        val profile: UserProfile,
        val weekHistory: HistorySummary,
        val weekEval: PeriodEvaluationSummary,
        val monthEval: PeriodEvaluationSummary,
        val monthWeeks: List<WeeklySliceSummary>,
        val dayDash: DailyDashboard,
    )

    class Factory(
        private val repository: MizanRepository,
        private val initialDate: LocalDate,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MicroHistoryViewModel(repository, initialDate) as T
    }
}
