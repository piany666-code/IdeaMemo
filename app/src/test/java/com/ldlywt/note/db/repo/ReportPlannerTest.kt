package com.ldlywt.note.db.repo

import com.ldlywt.note.bean.PeriodReport
import com.ldlywt.note.bean.ReportType
import com.ldlywt.note.bean.Summary
import com.ldlywt.note.bean.SummaryPrompt
import com.ldlywt.note.bean.SummaryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReportPlannerTest {

    private val today = LocalDate.parse("2026-12-08")

    @Test
    fun `last complete week is pending while current week waits`() {
        val summaries = listOf(
            summary("2026-12-01", generatedAt = 100),
            summary("2026-12-08", generatedAt = 200),
        )

        val pending = computePendingWeekly(summaries, emptyList(), today)

        assertEquals(1, pending.size)
        assertEquals("2026-11-30", pending.single().period.startDate)
        assertEquals("2026-12-06", pending.single().period.endDate)
        assertEquals(1, pending.single().sourceCount)
    }

    @Test
    fun `manual weekly plan includes current week`() {
        val summaries = listOf(
            summary("2026-12-01", generatedAt = 100),
            summary("2026-12-08", generatedAt = 200),
        )

        val pending = computePendingWeekly(summaries, emptyList(), today, includeCurrent = true)

        assertEquals(2, pending.size)
        assertEquals("2026-12-07", pending.last().period.startDate)
    }

    @Test
    fun `covered week is skipped and stale week is pending`() {
        val summaries = listOf(summary("2026-12-01", generatedAt = 200))
        val covered = PeriodReport(
            type = ReportType.WEEK,
            periodKey = weekKey(LocalDate.parse("2026-11-30")),
            startDate = "2026-11-30",
            endDate = "2026-12-06",
            status = SummaryStatus.SUCCESS,
            content = "上周周报",
            sourceCount = 1,
            sourceMaxUpdateTime = 200,
        )

        assertTrue(computePendingWeekly(summaries, listOf(covered), today).isEmpty())

        val staleSummaries = listOf(summary("2026-12-01", generatedAt = 300))
        assertEquals(1, computePendingWeekly(staleSummaries, listOf(covered), today).size)
    }

    @Test
    fun `monthly report uses weekly reports and waits for month end`() {
        val weeks = listOf(
            weekReport("2026-W45", "2026-11-02", "2026-11-08", generatedAt = 100),
            weekReport("2026-W50", "2026-12-07", "2026-12-13", generatedAt = 200),
        )

        val automatic = computePendingMonthly(weeks, emptyList(), today)
        assertEquals(1, automatic.size)
        assertEquals("2026-11", automatic.single().period.periodKey)

        val manual = computePendingMonthly(weeks, emptyList(), today, includeCurrent = true)
        assertEquals(listOf("2026-11", "2026-12"), manual.map { it.period.periodKey })
    }

    @Test
    fun `monthly report becomes stale after weekly regeneration`() {
        val weeks = listOf(weekReport("2026-W45", "2026-11-02", "2026-11-08", generatedAt = 300))
        val monthly = PeriodReport(
            type = ReportType.MONTH,
            periodKey = "2026-11",
            startDate = "2026-11-01",
            endDate = "2026-11-30",
            status = SummaryStatus.SUCCESS,
            content = "十一月月报",
            sourceCount = 1,
            sourceMaxUpdateTime = 100,
        )

        val pending = computePendingMonthly(weeks, listOf(monthly), today)

        assertEquals(1, pending.size)
        assertEquals("2026-11", pending.single().period.periodKey)
    }

    @Test
    fun `monthly report assigns straddling week by its monday`() {
        val weeks = listOf(
            weekReport("2026-W49", "2026-11-30", "2026-12-06", generatedAt = 100),
        )

        val pending = computePendingMonthly(weeks, emptyList(), today)

        assertEquals(1, pending.size)
        assertEquals("2026-11", pending.single().period.periodKey)
    }

    @Test
    fun `old report prompt version is pending again`() {
        val covered = PeriodReport(
            type = ReportType.WEEK,
            periodKey = "2026-W45",
            startDate = "2026-11-02",
            endDate = "2026-11-08",
            status = SummaryStatus.SUCCESS,
            content = "旧版周报",
            sourceCount = 1,
            sourceMaxUpdateTime = 100,
            promptVersion = SummaryPrompt.REPORT_VERSION - 1,
        )

        val pending = computePendingWeekly(
            summaries = listOf(summary("2026-11-03", generatedAt = 100)),
            reports = listOf(covered),
            today = today,
        )

        assertEquals(1, pending.size)
    }

    @Test
    fun `week key uses ISO week-year at boundary`() {
        assertEquals("2026-W01", weekKey(LocalDate.parse("2025-12-29")))
    }

    private fun summary(date: String, generatedAt: Long) = Summary(
        date = date,
        content = "完成事项：测试",
        status = SummaryStatus.SUCCESS,
        generatedAt = generatedAt,
        sourceMaxUpdateTime = generatedAt,
    )

    private fun weekReport(
        key: String,
        startDate: String,
        endDate: String,
        generatedAt: Long,
    ) = PeriodReport(
        type = ReportType.WEEK,
        periodKey = key,
        startDate = startDate,
        endDate = endDate,
        status = SummaryStatus.SUCCESS,
        content = "周报内容",
        generatedAt = generatedAt,
        sourceCount = 1,
        sourceMaxUpdateTime = generatedAt,
    )
}
