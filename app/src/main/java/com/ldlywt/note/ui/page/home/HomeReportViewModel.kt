package com.ldlywt.note.ui.page.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ldlywt.note.bean.PeriodReport
import com.ldlywt.note.bean.ReportType
import com.ldlywt.note.db.repo.SummaryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class HomeReportViewModel @Inject constructor(
    repository: SummaryRepository,
) : ViewModel() {

    val weeklyReports: StateFlow<List<PeriodReport>> = repository.observeReports()
        .map { list -> list.filter { it.type == ReportType.WEEK } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val monthlyReports: StateFlow<List<PeriodReport>> = repository.observeReports()
        .map { list -> list.filter { it.type == ReportType.MONTH } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
