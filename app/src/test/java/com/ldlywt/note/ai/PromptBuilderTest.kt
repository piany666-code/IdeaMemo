package com.ldlywt.note.ai

import com.ldlywt.note.bean.Attachment
import com.ldlywt.note.bean.Note
import com.ldlywt.note.bean.PeriodReport
import com.ldlywt.note.bean.ReportPeriod
import com.ldlywt.note.bean.ReportType
import com.ldlywt.note.bean.Summary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBuilderTest {

    @Test
    fun `builds header and attachment placeholders`() {
        val note = Note(
            content = "完成登录页联调",
            createTime = 1_700_000_000_000,
            attachments = listOf(
                Attachment(type = Attachment.Type.IMAGE),
                Attachment(type = Attachment.Type.IMAGE),
                Attachment(type = Attachment.Type.AUDIO),
            ),
        )

        val prompt = PromptBuilder.build("2026-12-07", listOf(note))

        assertTrue(prompt.user.startsWith("日期：2026-12-07"))
        assertTrue(prompt.user.contains("当天记录（共 1 条）"))
        assertTrue(prompt.user.contains("完成登录页联调"))
        assertTrue(prompt.user.contains("[图片x2]"))
        assertTrue(prompt.user.contains("[录音x1]"))
        assertTrue(prompt.system.contains("完成事项"))
        assertTrue(prompt.system.contains("问题"))
        assertFalse(prompt.system.contains("成果"))
        assertFalse(prompt.system.contains("计划"))
    }

    @Test
    fun `truncates oversized day`() {
        val longNote = Note(content = "x".repeat(20_000), createTime = 1_700_000_000_000)

        val prompt = PromptBuilder.build("2026-12-07", listOf(longNote))

        assertTrue(prompt.user.contains("已截断"))
        assertTrue(prompt.user.length < 12_500)
    }

    @Test
    fun `skips empty notes`() {
        val empty = Note(content = "   ", createTime = 1_700_000_000_000)

        val prompt = PromptBuilder.build("2026-12-07", listOf(empty))

        assertEquals("日期：2026-12-07\n当天记录（共 1 条）：", prompt.user)
        assertFalse(prompt.user.contains("[图片"))
    }

    @Test
    fun `builds weekly prompt from daily summaries`() {
        val period = ReportPeriod(
            type = ReportType.WEEK,
            periodKey = "2026-W49",
            startDate = "2026-11-30",
            endDate = "2026-12-06",
        )
        val summaries = listOf(
            Summary(date = "2026-12-02", content = "完成登录页联调"),
            Summary(date = "2026-12-01", content = "整理接口文档"),
        )

        val prompt = PromptBuilder.buildWeekly(period, summaries)

        assertTrue(prompt.system.contains("本周概览"))
        assertTrue(prompt.system.contains("主要工作"))
        assertTrue(prompt.user.contains("周期：2026-11-30 至 2026-12-06"))
        assertTrue(prompt.user.contains("每日摘要（共 2 天）"))
        assertTrue(prompt.user.indexOf("2026-12-01") < prompt.user.indexOf("2026-12-02"))
        assertTrue(prompt.user.contains("完成登录页联调"))
    }

    @Test
    fun `weekly prompt appends file image notes only`() {
        val period = ReportPeriod(
            type = ReportType.WEEK,
            periodKey = "2026-W49",
            startDate = "2026-11-30",
            endDate = "2026-12-06",
        )
        val summaries = listOf(Summary(date = "2026-12-01", content = "完成验收"))

        val prompt = PromptBuilder.buildWeekly(
            period,
            summaries,
            fileNotes = mapOf("2026-12-01" to listOf("验收单：金额 12 万元")),
        )

        assertTrue(prompt.user.contains("[文件照] 验收单：金额 12 万元"))
        assertFalse(prompt.user.contains("现场照"))
    }

    @Test
    fun `builds monthly prompt from weekly reports`() {
        val period = ReportPeriod(
            type = ReportType.MONTH,
            periodKey = "2026-11",
            startDate = "2026-11-01",
            endDate = "2026-11-30",
        )
        val weeks = listOf(
            PeriodReport(
                periodKey = "2026-W45",
                startDate = "2026-11-02",
                endDate = "2026-11-08",
                content = "本周完成接口迁移",
            ),
        )

        val prompt = PromptBuilder.buildMonthly(period, weeks)

        assertTrue(prompt.system.contains("本月概览"))
        assertTrue(prompt.system.contains("重点工作"))
        assertTrue(prompt.user.contains("月份：2026-11"))
        assertTrue(prompt.user.contains("周报（共 1 份）"))
        assertTrue(prompt.user.contains("本周完成接口迁移"))
    }
}
