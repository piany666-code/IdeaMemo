package com.ldlywt.note.ai

import com.ldlywt.note.bean.ImageTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageTagParserTest {

    @Test
    fun `strips image section and classifies labels`() {
        val raw = """
            完成事项：
            - 完成验收
            问题：
            - 无
            图片标注：
            - 1｜文件照｜验收单：金额 12 万元，已签字
            - 2｜现场照｜在配电房巡检
            - 3｜无关｜
        """.trimIndent()

        val parsed = ImageTagParser.split(raw)

        assertEquals("完成事项：\n- 完成验收\n问题：\n- 无", parsed.content)
        assertEquals(3, parsed.labels.size)
        assertEquals(ImageTag.FILE, parsed.labels[0].tag)
        assertEquals("验收单：金额 12 万元，已签字", parsed.labels[0].note)
        assertEquals(1, parsed.labels[0].index)
        assertEquals(ImageTag.SCENE, parsed.labels[1].tag)
        assertEquals(ImageTag.IRRELEVANT, parsed.labels[2].tag)
    }

    @Test
    fun `keeps content when no image section`() {
        val raw = "完成事项：\n- 整理文档\n问题：\n- 无"

        val parsed = ImageTagParser.split(raw)

        assertEquals(raw, parsed.content)
        assertTrue(parsed.labels.isEmpty())
    }

    @Test
    fun `unrecognized tag falls back to other`() {
        val raw = "问题：\n- 无\n图片标注：\n- 1｜白板上的流程图｜讨论接口拆分"

        val label = ImageTagParser.split(raw).labels.single()

        assertEquals(ImageTag.OTHER, label.tag)
        assertEquals("白板上的流程图｜讨论接口拆分", label.note)
    }

    @Test
    fun `maps indexed labels and fills unnumbered slots in order`() {
        val images = listOf("/a.jpg", "/b.jpg", "/c.jpg")
        val labels = listOf(
            ImageLabel(ImageTag.FILE, "第三张", index = 3),
            ImageLabel(ImageTag.SCENE, "没有序号"),
        )

        val mapped = mapLabelsToPaths(images, labels)

        assertEquals(ImageTag.FILE, mapped["/c.jpg"]?.tag)
        assertEquals(ImageTag.SCENE, mapped["/a.jpg"]?.tag)
        assertTrue(mapped["/b.jpg"] == null)
    }
}
