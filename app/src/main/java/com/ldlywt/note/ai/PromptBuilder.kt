package com.ldlywt.note.ai

import com.ldlywt.note.bean.Attachment
import com.ldlywt.note.bean.Note
import com.ldlywt.note.bean.PeriodReport
import com.ldlywt.note.bean.ReportPeriod
import com.ldlywt.note.bean.Summary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class AiPrompt(
    val system: String,
    val user: String,
)

object PromptBuilder {

    private const val MAX_USER_CHARS = 12_000
    private const val MAX_REPORT_CHARS = 20_000
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    val systemPrompt: String = """
        你是工作留痕助手。根据用户当天的零散记录，整理成简洁的当日工作总结。
        要求：
        1. 只输出以下三段，不要额外解释：
        完成事项：
        - ……
        问题：
        - ……（没有则写“无”）
        图片标注：
        - 1｜文件照｜……
        2. 每条以动词开头，合并同类项，去掉口语、重复和与工作无关的内容。
        3. 缺失的量化数据写“待补充”，不要编造数字、人名、项目名。
        4. 图片标注逐张对应随消息附上的图片，按附图顺序编号，格式为“序号｜类型｜一句话说明”；类型只能是文件照、现场照、其他、无关。
           - 文件、截图、表格类图片标为“文件照”，写明文件主题和关键内容，提取关键数据、指标或结论。
           - 工作现场照标为“现场照”，只写清在什么场合、正在做什么，不要罗列环境里有什么。
           - 与工作无关或看不清的标为“无关”，说明可留空。
           - 没有附图时，图片标注写“无”。
        5. 完成事项可引用文件照里的关键数据，但不要逐张描述图片，图片内容只写在图片标注里。
    """.trimIndent()

    val weeklySystemPrompt: String = """
        你是工作留痕助手。根据用户一周的每日工作摘要，整理成一份周报。
        要求：
        1. 只输出以下四段，不要额外解释：
        本周概览：
        主要工作：
        关键数据与产出：
        问题与风险：
        2. 主要工作按项目或主题归类，合并同类项，每条以动词开头，不要逐日罗列。
        3. 保留量化数据；缺失的写“待补充”，不要编造数字、人名、项目名。
        4. 关键数据与产出只写可衡量的结果、交付物或关键指标；没有则写“无”。
        5. 问题与风险写实际遇到的阻塞或需要关注的事项；没有则写“无”。
        6. 每日摘要中标注为[文件照]的内容来自当天的工作文件，可作为量化依据参考，不要逐条罗列。
        7. 不要描述现场照片，现场照只在需要说明工作场合时一笔带过。
    """.trimIndent()

    val monthlySystemPrompt: String = """
        你是工作留痕助手。根据用户一个月的周报，整理成一份月报。
        要求：
        1. 只输出以下四段，不要额外解释：
        本月概览：
        重点工作：
        关键成果与数据：
        问题与不足：
        2. 按年度述职的视角提炼，合并各周重复项，突出连续性工作和阶段性成果，不要逐周罗列。
        3. 保留量化数据；缺失的写“待补充”，不要编造数字、人名、项目名。
        4. 关键成果与数据只写可衡量的结果、交付物或关键指标；没有则写“无”。
        5. 问题与不足写实际存在的问题或改进点；没有则写“无”。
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

    fun buildWeekly(
        period: ReportPeriod,
        summaries: List<Summary>,
        fileNotes: Map<String, List<String>> = emptyMap(),
    ): AiPrompt {
        val builder = StringBuilder(
            "周期：${period.startDate} 至 ${period.endDate}\n每日摘要（共 ${summaries.size} 天）：\n"
        )
        val truncated = appendSummaries(builder, summaries, fileNotes)
        if (truncated) {
            builder.append("\n（每日摘要过长，已截断）")
        }
        return AiPrompt(system = weeklySystemPrompt, user = builder.toString().trim())
    }

    fun buildMonthly(period: ReportPeriod, weeks: List<PeriodReport>): AiPrompt {
        val builder = StringBuilder(
            "月份：${period.startDate.substring(0, 7)}\n周报（共 ${weeks.size} 份）：\n"
        )
        var truncated = false
        weeks.sortedBy { it.startDate }.forEach { report ->
            val block = "${report.startDate} 至 ${report.endDate}\n${report.content.trim()}\n"
            if (builder.length + block.length > MAX_REPORT_CHARS) {
                truncated = true
                return@forEach
            }
            builder.append(block).append('\n')
        }
        if (truncated) {
            builder.append("（周报内容过长，已截断）")
        }
        return AiPrompt(system = monthlySystemPrompt, user = builder.toString().trim())
    }

    private fun appendSummaries(
        builder: StringBuilder,
        summaries: List<Summary>,
        fileNotes: Map<String, List<String>>,
    ): Boolean {
        var truncated = false
        summaries.sortedBy { it.date }.forEach { summary ->
            val notesBlock = fileNotes[summary.date]
                .orEmpty()
                .joinToString("") { "[文件照] ${it.trim()}\n" }
            val block = "${summary.date}\n${summary.content.trim()}\n$notesBlock"
            if (builder.length + block.length > MAX_REPORT_CHARS) {
                truncated = true
                return@forEach
            }
            builder.append(block).append('\n')
        }
        return truncated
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
