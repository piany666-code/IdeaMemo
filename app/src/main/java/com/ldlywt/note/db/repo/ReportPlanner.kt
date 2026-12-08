package com.ldlywt.note.db.repo

import com.ldlywt.note.bean.PendingReport
import com.ldlywt.note.bean.PeriodReport
import com.ldlywt.note.bean.ReportPeriod
import com.ldlywt.note.bean.ReportType
import com.ldlywt.note.bean.Summary
import com.ldlywt.note.bean.SummaryPrompt
import com.ldlywt.note.bean.SummaryStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields

private val isoWeeks: WeekFields = WeekFields.ISO

internal fun weekStart(date: LocalDate): LocalDate =
    date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

internal fun weekKey(weekStart: LocalDate): String {
    val year = weekStart.get(isoWeeks.weekBasedYear())
    val week = weekStart.get(isoWeeks.weekOfWeekBasedYear())
    return "%d-W%02d".format(year, week)
}

/**
 * 找出需要生成/重算的周报。
 * 默认只处理已经结束的周（周一到周日）；手动触发时允许把当前未结束的一周也算进去。
 */
internal fun computePendingWeekly(
    summaries: List<Summary>,
    reports: List<PeriodReport>,
    today: LocalDate,
    includeCurrent: Boolean = false,
): List<PendingReport> {
    val covered = reports
        .filter {
            it.type == ReportType.WEEK &&
                    it.status == SummaryStatus.SUCCESS &&
                    it.content.isNotBlank() &&
                    it.promptVersion >= SummaryPrompt.REPORT_VERSION
        }
        .associateBy { it.periodKey }

    return summaries
        .asSequence()
        .filter { it.status == SummaryStatus.SUCCESS && it.content.isNotBlank() }
        .mapNotNull { summary -> runCatching { LocalDate.parse(summary.date) to summary }.getOrNull() }
        .groupBy { (date, _) -> weekStart(date) }
        .mapNotNull { (start, items) ->
            val end = start.plusDays(6)
            if (!includeCurrent && !end.isBefore(today)) return@mapNotNull null

            val key = weekKey(start)
            val sourceCount = items.size
            val sourceMaxUpdateTime = items.maxOf { (_, summary) -> summary.generatedAt }
            val existing = covered[key]
            if (existing != null &&
                existing.sourceMaxUpdateTime >= sourceMaxUpdateTime &&
                existing.sourceCount == sourceCount
            ) {
                return@mapNotNull null
            }

            PendingReport(
                period = ReportPeriod(
                    type = ReportType.WEEK,
                    periodKey = key,
                    startDate = start.toString(),
                    endDate = end.toString(),
                ),
                sourceCount = sourceCount,
                sourceMaxUpdateTime = sourceMaxUpdateTime,
            )
        }
        .sortedBy { it.period.startDate }
        .toList()
}

/**
 * 找出需要生成/重算的月报。数据源是上月的周报，
 * 默认只处理已经结束的月份；手动触发时允许包含当前月。
 */
internal fun computePendingMonthly(
    weeklyReports: List<PeriodReport>,
    monthlyReports: List<PeriodReport>,
    today: LocalDate,
    includeCurrent: Boolean = false,
): List<PendingReport> {
    val covered = monthlyReports
        .filter {
            it.type == ReportType.MONTH &&
                    it.status == SummaryStatus.SUCCESS &&
                    it.content.isNotBlank() &&
                    it.promptVersion >= SummaryPrompt.REPORT_VERSION
        }
        .associateBy { it.periodKey }
    val currentMonth = YearMonth.from(today)

    return weeklyReports
        .asSequence()
        .filter { it.type == ReportType.WEEK && it.status == SummaryStatus.SUCCESS && it.content.isNotBlank() }
        .mapNotNull { report -> runCatching { YearMonth.from(LocalDate.parse(report.startDate)) to report }.getOrNull() }
        .groupBy { (month, _) -> month }
        .mapNotNull { (month, items) ->
            val end = month.atEndOfMonth()
            if (!includeCurrent && !end.isBefore(today)) return@mapNotNull null
            if (includeCurrent && month.isAfter(currentMonth)) return@mapNotNull null

            val key = month.toString()
            val sourceCount = items.size
            val sourceMaxUpdateTime = items.maxOf { (_, report) -> report.generatedAt }
            val existing = covered[key]
            if (existing != null &&
                existing.sourceMaxUpdateTime >= sourceMaxUpdateTime &&
                existing.sourceCount == sourceCount
            ) {
                return@mapNotNull null
            }

            PendingReport(
                period = ReportPeriod(
                    type = ReportType.MONTH,
                    periodKey = key,
                    startDate = month.atDay(1).toString(),
                    endDate = end.toString(),
                ),
                sourceCount = sourceCount,
                sourceMaxUpdateTime = sourceMaxUpdateTime,
            )
        }
        .sortedBy { it.period.startDate }
        .toList()
}
