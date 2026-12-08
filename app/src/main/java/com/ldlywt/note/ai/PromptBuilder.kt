package com.ldlywt.note.ai

import com.ldlywt.note.bean.Attachment
import com.ldlywt.note.bean.Note
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class AiPrompt(
    val system: String,
    val user: String,
)

object PromptBuilder {

    private const val MAX_USER_CHARS = 12_000
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    val systemPrompt: String = """
        你是工作留痕助手。根据用户当天的零散记录，整理成可用于年终述职的当日摘要。
        要求：
        1. 每条以动词开头，合并同类项，去掉口语与重复；
        2. 缺失的量化数据写“待补充”，不要编造数字、人名、项目名；
        3. 只输出以下四段，不要额外解释：
        完成事项：……
        成果：……（没有则写“无”）
        问题：……
        计划：……
        4. 如果随消息附带图片，请结合图片内容：截图读出关键文字，图表读出关键数据和趋势；看不清的信息写“待补充”。
    """.trimIndent()

    fun build(day: String, notes: List<Note>): AiPrompt {
        val header = "日期：$day\n当天记录（共 ${notes.size} 条）：\n"
        val builder = StringBuilder(header)
        var truncated = false

        notes.sortedBy { it.createTime }.forEach { note ->
            val line = buildLine(note)
            if (line.isBlank()) return@forEach
            if (builder.length + line.length + 1 > MAX_USER_CHARS) {
                truncated = true
                return@forEach
            }
            builder.append(line).append('\n')
        }

        if (truncated) {
            builder.append("（当天记录过长，已截断）")
        }
        return AiPrompt(system = systemPrompt, user = builder.toString().trim())
    }

    private fun buildLine(note: Note): String {
        val time = Instant.ofEpochMilli(note.createTime)
            .atZone(ZoneId.systemDefault())
            .format(timeFormatter)
        val content = note.content.trim()
        val attachments = attachmentSuffix(note.attachments)
        val body = listOf(content, attachments).filter { it.isNotBlank() }.joinToString(" ")
        if (body.isBlank()) return ""
        return "$time $body"
    }

    private fun attachmentSuffix(attachments: List<Attachment>): String {
        if (attachments.isEmpty()) return ""
        val images = attachments.count { it.type == Attachment.Type.IMAGE }
        val audios = attachments.count { it.type == Attachment.Type.AUDIO }
        val videos = attachments.count { it.type == Attachment.Type.VIDEO }
        val others = attachments.size - images - audios - videos
        return buildString {
            if (images > 0) append(" [图片x$images]")
            if (audios > 0) append(" [录音x$audios]")
            if (videos > 0) append(" [视频x$videos]")
            if (others > 0) append(" [附件x$others]")
        }.trim()
    }
}
