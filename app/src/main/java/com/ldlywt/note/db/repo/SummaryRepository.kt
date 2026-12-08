package com.ldlywt.note.db.repo

import androidx.room.withTransaction
import com.ldlywt.note.bean.Attachment
import com.ldlywt.note.bean.DayRecordCount
import com.ldlywt.note.bean.Note
import com.ldlywt.note.bean.PendingDay
import com.ldlywt.note.bean.Summary
import com.ldlywt.note.bean.SummaryRef
import com.ldlywt.note.bean.SummaryStatus
import com.ldlywt.note.db.AppDatabase
import com.ldlywt.note.db.dao.NoteDao
import com.ldlywt.note.db.dao.SummaryDao
import com.ldlywt.note.db.dao.SummaryRefDao
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SummaryRepository @Inject constructor(
    private val summaryDao: SummaryDao,
    private val summaryRefDao: SummaryRefDao,
    private val noteDao: NoteDao,
    private val database: AppDatabase,
) {

    fun observeAll(): Flow<List<Summary>> = summaryDao.observeAll()

    fun observeDayRecordCounts(): Flow<List<DayRecordCount>> = noteDao.observeDayRecordCounts()

    suspend fun getAll(): List<Summary> = summaryDao.getAll()

    suspend fun getByDate(date: String): Summary? = summaryDao.getByDate(date)

    suspend fun getNotesOfDay(date: String) = noteDao.getNotesOfDay(date)

    suspend fun save(summary: Summary) = summaryDao.upsert(summary)

    suspend fun delete(date: String) = summaryDao.deleteByDate(date)

    /**
     * 保存成功的摘要：同时创建/更新时间流里的总结记录，并写入引用列表。
     * 返回带 [Summary.summaryNoteId] 的摘要行。
     */
    suspend fun saveGeneratedSummary(
        day: String,
        content: String,
        notes: List<Note>,
        model: String,
        sourceMaxUpdateTime: Long,
        existing: Summary?,
    ): Summary = database.withTransaction {
        val timestamp = timelineTimestamp(day)
        val existingNote = findSummaryNote(existing, day)
        val noteId = if (existingNote != null) {
            existingNote.content = content
            existingNote.isSummary = true
            existingNote.updateTime = timestamp
            noteDao.update(existingNote)
            existingNote.noteId
        } else {
            noteDao.insert(
                Note(
                    content = content,
                    createTime = timestamp,
                    updateTime = timestamp,
                    isSummary = true,
                )
            )
        }

        summaryRefDao.deleteBySummary(noteId)
        summaryRefDao.insertAll(buildSummaryRefs(noteId, notes))

        val summary = Summary(
            id = existing?.id ?: 0,
            date = day,
            content = content,
            status = SummaryStatus.SUCCESS,
            errorMessage = null,
            model = model,
            generatedAt = System.currentTimeMillis(),
            sourceMaxUpdateTime = sourceMaxUpdateTime,
            sourceNoteCount = notes.size,
            summaryNoteId = noteId,
        )
        summaryDao.upsert(summary)
        summary
    }

    /** 失败时只更新摘要行，保留时间流里已有的总结记录。 */
    suspend fun saveFailure(
        day: String,
        error: String?,
        model: String,
        sourceMaxUpdateTime: Long,
        sourceNoteCount: Int,
        existing: Summary?,
    ) {
        summaryDao.upsert(
            Summary(
                id = existing?.id ?: 0,
                date = day,
                content = existing?.content.orEmpty(),
                status = SummaryStatus.FAILED,
                errorMessage = error,
                model = model,
                generatedAt = System.currentTimeMillis(),
                sourceMaxUpdateTime = sourceMaxUpdateTime,
                sourceNoteCount = sourceNoteCount,
                summaryNoteId = existing?.summaryNoteId ?: 0,
            )
        )
    }

    /** 用户在时间流里编辑总结记录后，同步摘要页显示的内容。 */
    suspend fun syncContentFromNote(note: Note) {
        if (!note.isSummary || note.noteId <= 0) return
        summaryDao.updateContentByNoteId(note.noteId, note.content)
    }

    /** 把旧版本只存在于 Summary 表的摘要补成时间流记录，只执行一次。 */
    suspend fun backfillSummaryNotes() {
        summaryDao.getAll()
            .filter { it.status == SummaryStatus.SUCCESS && it.summaryNoteId == 0L && it.content.isNotBlank() }
            .forEach { summary ->
                val notes = getNotesOfDay(summary.date)
                if (notes.isEmpty()) return@forEach
                saveGeneratedSummary(
                    day = summary.date,
                    content = summary.content,
                    notes = notes,
                    model = summary.model,
                    sourceMaxUpdateTime = summary.sourceMaxUpdateTime,
                    existing = summary,
                )
            }
    }

    private suspend fun findSummaryNote(existing: Summary?, day: String): Note? {
        val byId = existing?.summaryNoteId
            ?.takeIf { it > 0 }
            ?.let { noteDao.queryByIdOrNull(it) }
        if (byId != null && !byId.isDeleted) return byId
        return noteDao.getSummaryNoteByDay(day)
    }

    /** 总结记录排在当天的末尾；今天的总结最多用当前时间，避免未来时间戳。 */
    private fun timelineTimestamp(day: String): Long {
        val endOfDay = runCatching {
            LocalDate.parse(day)
                .atTime(23, 59, 59)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        }.getOrDefault(System.currentTimeMillis())
        return minOf(endOfDay, System.currentTimeMillis())
    }

    /**
     * 找出早于 [today] 且尚未被成功摘要覆盖的日期，按时间升序返回。
     * 摘要生成后当天记录又被编辑过时，会因为 maxUpdateTime 变大而重新入队。
     */
    suspend fun pendingDays(today: String, limit: Int, includeToday: Boolean = false): List<PendingDay> {
        val days = noteDao.getDayRecordCounts()
        val summaries = summaryDao.getAll()
        return computePendingDays(days, summaries, today, includeToday).take(limit)
    }

    suspend fun pendingDayCount(today: String, includeToday: Boolean = false): Int {
        return computePendingDays(
            noteDao.getDayRecordCounts(),
            summaryDao.getAll(),
            today,
            includeToday,
        ).size
    }
}

internal fun buildSummaryRefs(summaryNoteId: Long, notes: List<Note>): List<SummaryRef> =
    notes.sortedBy { it.createTime }.mapIndexed { index, note ->
        SummaryRef(
            summaryNoteId = summaryNoteId,
            sourceNoteId = note.noteId,
            orderIndex = index,
            sourceTime = note.createTime,
            sourcePreview = summaryPreview(note),
        )
    }

internal fun summaryPreview(note: Note): String {
    val text = note.content.trim().replace(Regex("\\s+"), " ")
    if (text.isNotBlank()) return text.take(60)
    val images = note.attachments.count { it.type == Attachment.Type.IMAGE }
    val audios = note.attachments.count { it.type == Attachment.Type.AUDIO }
    return when {
        images > 0 && audios > 0 -> "[图片x$images] [录音x$audios]"
        images > 0 -> "[图片x$images]"
        audios > 0 -> "[录音x$audios]"
        else -> "（空记录）"
    }
}

internal fun computePendingDays(
    days: List<DayRecordCount>,
    summaries: List<Summary>,
    today: String,
    includeToday: Boolean = false,
): List<PendingDay> {
    val coveredDays = summaries
        .filter { it.status == SummaryStatus.SUCCESS }
        .associateBy { it.date }
    return days.asSequence()
        .filter { it.day < today || (includeToday && it.day == today) }
        .filter { day ->
            val summary = coveredDays[day.day]
            summary == null || summary.sourceMaxUpdateTime < day.maxUpdateTime
        }
        .map { PendingDay(it.day, it.noteCount, it.maxUpdateTime) }
        .toList()
}
