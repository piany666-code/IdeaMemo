package com.ldlywt.note.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.ldlywt.note.bean.SummaryRef

@Dao
interface SummaryRefDao {

    @Query("SELECT * FROM SummaryRef WHERE summary_note_id = :summaryNoteId ORDER BY order_index ASC")
    suspend fun getBySummary(summaryNoteId: Long): List<SummaryRef>

    @Insert
    suspend fun insertAll(refs: List<SummaryRef>)

    @Query("DELETE FROM SummaryRef WHERE summary_note_id = :summaryNoteId")
    suspend fun deleteBySummary(summaryNoteId: Long)
}
