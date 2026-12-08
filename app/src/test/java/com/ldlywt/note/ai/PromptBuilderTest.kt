package com.ldlywt.note.ai

import com.ldlywt.note.bean.Attachment
import com.ldlywt.note.bean.Note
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
}
