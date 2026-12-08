package com.ldlywt.note.ui.page.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ldlywt.note.ai.SummaryRunner
import com.ldlywt.note.ai.SummaryRunState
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
class AiSettingsViewModel @Inject constructor(
    private val repository: SummaryRepository,
    private val runner: SummaryRunner,
) : ViewModel() {

    val apiKey: StateFlow<String> = SettingsPreferences.aiApiKey
        .map { it.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val baseUrl: StateFlow<String> = SettingsPreferences.aiBaseUrl
        .map { it.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val model: StateFlow<String> = SettingsPreferences.aiModel
        .map { it.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val autoOnOpen: StateFlow<Boolean> = SettingsPreferences.aiAutoOnOpen
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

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

    val runState: StateFlow<SummaryRunState> = runner.state

    fun saveApiKey(value: String) {
        viewModelScope.launch { SettingsPreferences.changeAiApiKey(value.trim()) }
    }

    fun saveBaseUrl(value: String) {
        val normalized = value.trim().ifBlank { SettingsPreferences.defaultAiBaseUrl }
        viewModelScope.launch { SettingsPreferences.changeAiBaseUrl(normalized) }
    }

    fun saveModel(value: String) {
        val normalized = value.trim().ifBlank { SettingsPreferences.defaultAiModel }
        viewModelScope.launch { SettingsPreferences.changeAiModel(normalized) }
    }

    fun setAutoOnOpen(enabled: Boolean) {
        viewModelScope.launch { SettingsPreferences.changeAiAutoOnOpen(enabled) }
    }

    fun summarizeNow() = runner.triggerManual()
}
