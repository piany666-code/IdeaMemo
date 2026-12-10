package com.ldlywt.note.ai

import com.ldlywt.note.bean.ImageTag

/** 日总结输出里对单张图片的标注。[index] 是模型给出的附图序号（1 起），未给出时为 0。 */
data class ImageLabel(
    val tag: String,
    val note: String,
    val index: Int = 0,
)

data class ParsedSummary(
    val content: String,
    val labels: List<ImageLabel>,
)

/**
 * 把日总结输出里的「图片标注」段拆出来：
 * 正文只留完成事项/问题，标注单独存到附件上，供周报/月报按类型取材。
 */
object ImageTagParser {

    private const val HEADER = "图片标注"

    private val numberedPrefixes = listOf(
        Regex("""^\s*图片\s*(\d+)\s*[｜|:：]\s*"""),
        Regex("""^\s*(\d+)\s*[｜|]\s*"""),
        Regex("""^\s*(\d+)\s*[.、)）]\s*"""),
    )
    private val bulletPrefix = Regex("""^\s*[-*•·]\s*""")

    fun split(raw: String): ParsedSummary {
        val lines = raw.replace("\r\n", "\n").split('\n')
        val headerIndex = lines.indexOfFirst { isHeader(it) }
        if (headerIndex < 0) return ParsedSummary(raw.trim(), emptyList())
        val labels = lines.drop(headerIndex + 1).mapNotNull { parseLine(it) }
        val content = lines.take(headerIndex).joinToString("\n").trim()
        // 模型把标注段放在最前面时不要丢掉正文
        if (content.isBlank()) return ParsedSummary(raw.trim(), labels)
        return ParsedSummary(content, labels)
    }

    private fun isHeader(line: String): Boolean =
        line.replace("*", "").replace("#", "").trim().startsWith(HEADER)

    private fun parseLine(line: String): ImageLabel? {
        var text = line.trim().replace(Regex("""^\*+|\*+$"""), "").trim()
        if (text.isEmpty()) return null

        var index = 0
        var consumed = true
        while (consumed) {
            consumed = false
            bulletPrefix.find(text)?.let {
                text = text.substring(it.range.last + 1)
                consumed = true
            }
            if (consumed) continue
            for (prefix in numberedPrefixes) {
                val match = prefix.find(text) ?: continue
                if (index == 0) index = match.groupValues[1].toIntOrNull() ?: 0
                text = text.substring(match.range.last + 1)
                consumed = true
                break
            }
        }

        text = text.trim()
        if (text.isEmpty() || text == "无" || text.startsWith("无（") || text.startsWith("无(")) return null

        val separator = text.indexOfFirst { it in "｜|:：" }
        if (separator > 0) {
            val head = text.substring(0, separator).trim()
            val tail = text.substring(separator + 1).trim()
            classify(head)?.let { return ImageLabel(it, tail, index) }
        }
        return ImageLabel(ImageTag.OTHER, text, index)
    }

    internal fun classify(raw: String): String? {
        val token = raw.trim()
        if (token.isEmpty() || token.length > 8) return null
        return when {
            token.contains("现场") -> ImageTag.SCENE
            token.contains("文件") || token.contains("截图") || token.contains("表格") ||
                    token.contains("单据") || token.contains("发票") || token.contains("图表") ||
                    token.contains("文档") || token.contains("报告") || token.contains("照片") -> ImageTag.FILE
            token.contains("无关") || token.contains("看不清") || token.contains("无法") ||
                    token.contains("忽略") -> ImageTag.IRRELEVANT
            token.contains("其他") || token.contains("其它") -> ImageTag.OTHER
            else -> null
        }
    }
}

/** 按模型给出的序号把标注对到图片路径；序号缺失或越界时按顺序补齐空位。 */
internal fun mapLabelsToPaths(images: List<String>, labels: List<ImageLabel>): Map<String, ImageLabel> {
    val result = LinkedHashMap<String, ImageLabel>()
    val used = HashSet<Int>()
    labels.filter { it.index in 1..images.size }.forEach { label ->
        val position = label.index - 1
        if (used.add(position)) result[images[position]] = label
    }
    var cursor = 0
    labels.filter { it.index !in 1..images.size }.forEach { label ->
        while (cursor < images.size && cursor in used) cursor++
        if (cursor < images.size) {
            used.add(cursor)
            result[images[cursor]] = label
        }
    }
    return result
}
