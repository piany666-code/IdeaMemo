package com.ldlywt.note.db.repo

import com.ldlywt.note.bean.Attachment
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
}
