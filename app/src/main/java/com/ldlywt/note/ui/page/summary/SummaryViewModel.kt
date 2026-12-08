package com.ldlywt.note.ui.page.summary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ldlywt.note.ai.SummaryRunner
import com.ldlywt.note.ai.SummaryRunState
import com.ldlywt.note.bean.PeriodReport
import com.ldlywt.note.bean.ReportType
import com.ldlywt.note.bean.SummaryStatus
import com.ldlywt.note.db.repo.SummaryRepository
import com.ldlywt.note.db.repo.computePendingDays
import com.ldlywt.note.db.repo.computePendingMonthly
import com.ldlywt.note.db.repo.computePendingWeekly
import com.ldlywt.note.utils.SettingsPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class SummaryViewModel @Inject constructor(
    private val repository: SummaryRepository,
    private val runner: SummaryRunner,
) : ViewModel() {

    val summaries = repository.observeAll().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    val reports = repository.observeReports().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    val weeklyReports: StateFlow<List<PeriodReport>> = reports
        .map { list -> list.filter { it.type == ReportType.WEEK } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val monthlyReports: StateFlow<List<PeriodReport>> = reports
        .map { list -> list.filter { it.type == ReportType.MONTH } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pendingCount: StateFlow<Int> = combine(
        repository.observeDayRecordCounts(),
        repository.observeAll(),
    ) { days, summaries ->
        computePendingDays(days, summaries, LocalDate.now().toString()).size
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val pendingReportCount: StateFlow<Int> = combine(
        repository.observeAll(),
        repository.observeReports(),
    ) { summaries, reports ->
        val today = LocalDate.now()
        val success = reports.filter { it.status == SummaryStatus.SUCCESS }
        val weekly = computePendingWeekly(summaries, success, today)
        val monthly = computePendingMonthly(
            weeklyReports = success.filter { it.type == ReportType.WEEK },
            monthlyReports = success.filter { it.type == ReportType.MONTH },
            today = today,
        )
        weekly.size + monthly.size
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val configured: StateFlow<Boolean> = SettingsPreferences.aiApiKey
        .map { !it.isNullOrBlank() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val apiKey: StateFlow<String> = SettingsPreferences.aiApiKey
        .map { it.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val runState: StateFlow<SummaryRunState> = runner.state

    fun summarizeNow() = runner.triggerManual()

    fun regenerate(day: String) = runner.regenerate(day)

    fun regenerateReport(report: PeriodReport) = runner.regenerateReport(report)

    fun saveApiKey(value: String) {
        viewModelScope.launch {
            SettingsPreferences.changeAiApiKey(value.trim())
        }
    }
}
