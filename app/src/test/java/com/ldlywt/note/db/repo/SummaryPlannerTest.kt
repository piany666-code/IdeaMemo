package com.ldlywt.note.db.repo

import com.ldlywt.note.bean.DayRecordCount
import com.ldlywt.note.bean.Summary
import com.ldlywt.note.bean.SummaryPrompt
import com.ldlywt.note.bean.SummaryStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class SummaryPlannerTest {

    private val today = "2026-12-08"

    @Test
    fun `days without summaries are pending`() {
        val days = listOf(DayRecordCount("2026-12-06", 3, 100L))

        val pending = computePendingDays(days, emptyList(), today)

        assertEquals(1, pending.size)
        assertEquals("2026-12-06", pending.single().day)
    }

    @Test
    fun `successful summary covering latest update is skipped`() {
        val days = listOf(DayRecordCount("2026-12-06", 3, 100L))
        val summaries = listOf(
            Summary(date = "2026-12-06", status = SummaryStatus.SUCCESS, sourceMaxUpdateTime = 100L)
        )

        assertEquals(0, computePendingDays(days, summaries, today).size)
    }

    @Test
    fun `edited day and failed summary are pending again`() {
        val days = listOf(
            DayRecordCount("2026-12-05", 2, 200L),
            DayRecordCount("2026-12-06", 3, 100L),
        )
        val summaries = listOf(
            Summary(date = "2026-12-05", status = SummaryStatus.SUCCESS, sourceMaxUpdateTime = 150L),
            Summary(date = "2026-12-06", status = SummaryStatus.FAILED, errorMessage = "NETWORK"),
        )

        val pending = computePendingDays(days, summaries, today)

        assertEquals(listOf("2026-12-05", "2026-12-06"), pending.map { it.day })
    }

    @Test
    fun `today and future days are ignored`() {
        val days = listOf(
            DayRecordCount("2026-12-08", 1, 100L),
            DayRecordCount("2026-12-09", 1, 100L),
        )

        assertEquals(0, computePendingDays(days, emptyList(), today).size)
    }

    @Test
    fun `manual run can include today`() {
        val days = listOf(DayRecordCount("2026-12-08", 1, 100L))

        val pending = computePendingDays(days, emptyList(), today, includeToday = true)

        assertEquals(1, pending.size)
        assertEquals("2026-12-08", pending.single().day)
    }

    @Test
    fun `old prompt version is pending again`() {
        val days = listOf(DayRecordCount("2026-12-06", 3, 100L))
        val summaries = listOf(
            Summary(
                date = "2026-12-06",
                status = SummaryStatus.SUCCESS,
                sourceMaxUpdateTime = 100L,
                promptVersion = SummaryPrompt.DAILY_VERSION - 1,
            )
        )

        val pending = computePendingDays(days, summaries, today)

        assertEquals(1, pending.size)
        assertEquals("2026-12-06", pending.single().day)
    }

    @Test
    fun `stale today summary is upgraded automatically`() {
        val days = listOf(DayRecordCount("2026-12-08", 1, 100L))
        val summaries = listOf(
            Summary(
                date = "2026-12-08",
                status = SummaryStatus.SUCCESS,
                sourceMaxUpdateTime = 100L,
                promptVersion = 0,
            )
        )

        val pending = computePendingDays(days, summaries, today)

        assertEquals(1, pending.size)
        assertEquals("2026-12-08", pending.single().day)
    }
}
