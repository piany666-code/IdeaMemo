package com.ldlywt.note.db.repo

import com.ldlywt.note.ai.ImageLabel
import com.ldlywt.note.bean.Attachment
import com.ldlywt.note.bean.ImageTag
import com.ldlywt.note.bean.Note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SummaryRefBuilderTest {

    @Test
    fun `orders refs by note time and builds previews`() {
        val later = Note(noteId = 9, content = "  B   note ", createTime = 200)
        val earlier = Note(noteId = 3, content = "A", createTime = 100)

        val refs = buildSummaryRefs(42, listOf(later, earlier))

        assertEquals(listOf(3L, 9L), refs.map { it.sourceNoteId })
        assertEquals(listOf(0, 1), refs.map { it.orderIndex })
        assertEquals("A", refs[0].sourcePreview)
        assertEquals("B note", refs[1].sourcePreview)
        assertTrue(refs.all { it.summaryNoteId == 42L })
    }

    @Test
    fun `attachment-only note uses placeholder preview`() {
        val note = Note(
            noteId = 5,
            content = "   ",
            createTime = 1,
            attachments = listOf(
                Attachment(type = Attachment.Type.IMAGE),
                Attachment(type = Attachment.Type.AUDIO),
            ),
        )

        assertEquals("[图片x1] [录音x1]", summaryPreview(note))
    }

    @Test
    fun `long preview is truncated`() {
        val note = Note(noteId = 1, content = "x".repeat(200), createTime = 1)

        assertEquals(60, summaryPreview(note).length)
    }

    @Test
    fun `summary images keep day order and skip non-images`() {
        val later = Note(
            noteId = 2,
            createTime = 200,
            attachments = listOf(
                Attachment(type = Attachment.Type.IMAGE, path = "/b.jpg"),
                Attachment(type = Attachment.Type.AUDIO, path = "/a.m4a"),
            ),
        )
        val earlier = Note(
            noteId = 1,
            createTime = 100,
            attachments = listOf(
                Attachment(type = Attachment.Type.IMAGE, path = "/a.jpg"),
                Attachment(type = Attachment.Type.IMAGE, path = "/b.jpg"),
            ),
        )

        val images = summaryImages(listOf(later, earlier))

        assertEquals(listOf("/a.jpg", "/b.jpg"), images.map { it.path })
    }

    @Test
    fun `image labels are applied to summary images`() {
        val note = Note(
            noteId = 1,
            createTime = 100,
            attachments = listOf(
                Attachment(type = Attachment.Type.IMAGE, path = "/a.jpg"),
                Attachment(type = Attachment.Type.IMAGE, path = "/b.jpg"),
            ),
        )

        val images = summaryImages(
            listOf(note),
            imageLabels = mapOf("/a.jpg" to ImageLabel(ImageTag.FILE, "验收单：金额 12 万")),
        )

        assertEquals(ImageTag.FILE, images[0].aiTag)
        assertEquals("验收单：金额 12 万", images[0].aiNote)
        assertEquals("", images[1].aiTag)
    }

    @Test
    fun `previous labels survive when a regeneration has no labels`() {
        val note = Note(
            noteId = 1,
            createTime = 100,
            attachments = listOf(Attachment(type = Attachment.Type.IMAGE, path = "/a.jpg")),
        )
        val previous = mapOf(
            "/a.jpg" to Attachment(
                type = Attachment.Type.IMAGE,
                path = "/a.jpg",
                aiTag = ImageTag.SCENE,
                aiNote = "在工地巡检",
            ),
        )

        val images = summaryImages(listOf(note), previous = previous)

        assertEquals(ImageTag.SCENE, images.single().aiTag)
        assertEquals("在工地巡检", images.single().aiNote)
    }

    @Test
    fun `weekly file notes ignore scene and irrelevant images`() {
        val summaryNote = Note(
            createTime = 100,
            attachments = listOf(
                Attachment(
                    type = Attachment.Type.IMAGE,
                    path = "/file.jpg",
                    aiTag = ImageTag.FILE,
                    aiNote = "验收单：金额 12 万",
                ),
                Attachment(
                    type = Attachment.Type.IMAGE,
                    path = "/scene.jpg",
                    aiTag = ImageTag.SCENE,
                    aiNote = "在现场巡检",
                ),
                Attachment(
                    type = Attachment.Type.IMAGE,
                    path = "/other.jpg",
                    aiTag = ImageTag.IRRELEVANT,
                ),
            ),
        )

        val notes = summaryFileImageNotes(listOf(summaryNote))

        assertEquals(1, notes.size)
        assertEquals(listOf("验收单：金额 12 万"), notes.values.single())
    }
}
