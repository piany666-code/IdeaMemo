package com.ldlywt.note.db.repo

import com.ldlywt.note.bean.DayRecordCount
import com.ldlywt.note.bean.PendingDay
import com.ldlywt.note.bean.Summary
import com.ldlywt.note.bean.SummaryStatus
import com.ldlywt.note.db.dao.NoteDao
import com.ldlywt.note.db.dao.SummaryDao
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SummaryRepository @Inject constructor(
    private val summaryDao: SummaryDao,
    private val noteDao: NoteDao,
) {

    fun observeAll(): Flow<List<Summary>> = summaryDao.observeAll()

    fun observeDayRecordCounts(): Flow<List<DayRecordCount>> = noteDao.observeDayRecordCounts()

    suspend fun getAll(): List<Summary> = summaryDao.getAll()

    suspend fun getByDate(date: String): Summary? = summaryDao.getByDate(date)

    suspend fun getNotesOfDay(date: String) = noteDao.getNotesOfDay(date)

    suspend fun save(summary: Summary) = summaryDao.upsert(summary)

    suspend fun delete(date: String) = summaryDao.deleteByDate(date)

    /**
     * 找出早于 [today] 且尚未被成功摘要覆盖的日期，按时间升序返回。
     * 摘要生成后当天记录又被编辑过时，会因为 maxUpdateTime 变大而重新入队。
     */
    suspend fun pendingDays(today: String, limit: Int): List<PendingDay> {
        val days = noteDao.getDayRecordCounts()
        val summaries = summaryDao.getAll()
        return computePendingDays(days, summaries, today).take(limit)
    }

    suspend fun pendingDayCount(today: String): Int {
        return computePendingDays(
            noteDao.getDayRecordCounts(),
            summaryDao.getAll(),
            today,
        ).size
    }
}

internal fun computePendingDays(
    days: List<DayRecordCount>,
    summaries: List<Summary>,
    today: String,
): List<PendingDay> {
    val coveredDays = summaries
        .filter { it.status == SummaryStatus.SUCCESS }
        .associateBy { it.date }
    return days.asSequence()
        .filter { it.day < today }
        .filter { day ->
            val summary = coveredDays[day.day]
            summary == null || summary.sourceMaxUpdateTime < day.maxUpdateTime
        }
        .map { PendingDay(it.day, it.noteCount, it.maxUpdateTime) }
        .toList()
}
