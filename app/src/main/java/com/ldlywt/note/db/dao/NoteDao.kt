package com.ldlywt.note.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.ldlywt.note.bean.DayRecordCount
import com.ldlywt.note.bean.Note
import com.ldlywt.note.bean.NoteShowBean
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(note: Note): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(list: List<Note>)

    @Delete
    fun delete(note: Note)

    @Update
    fun update(note: Note)

    @Transaction
    @Query("SELECT * FROM Note WHERE is_deleted = 0 order by update_time desc")
    fun queryAll(): Flow<List<Note>>

    @Transaction
    @Query("SELECT * FROM Note WHERE is_deleted = 0 order by update_time desc")
    fun queryAllData(): List<Note>

    @Query("select * from Note where note_id =:id AND is_deleted = 0")
    fun queryById(id: Int): Note

    @Query("select count(*) from Note WHERE is_deleted = 0")
    fun getCount(): Int

    @Query("delete from Note")
    fun deleteAll()

    @Transaction
    @Query("SELECT * FROM Note WHERE is_deleted = 0 AND strftime('%Y-%m', create_time/1000) = :yearMonth")
    fun queryAllNotesByYearMonth(yearMonth: String): Flow<List<Note>>

    @Query(
        """
        SELECT strftime('%Y-%m-%d', create_time/1000, 'unixepoch', 'localtime') AS day,
               COUNT(*) AS note_count,
               MAX(update_time) AS max_update_time
        FROM Note
        WHERE is_deleted = 0
          AND is_summary = 0
        GROUP BY day
        ORDER BY day ASC
        """
    )
    fun observeDayRecordCounts(): Flow<List<DayRecordCount>>

    @Query(
        """
        SELECT strftime('%Y-%m-%d', create_time/1000, 'unixepoch', 'localtime') AS day,
               COUNT(*) AS note_count,
               MAX(update_time) AS max_update_time
        FROM Note
        WHERE is_deleted = 0
          AND is_summary = 0
        GROUP BY day
        ORDER BY day ASC
        """
    )
    suspend fun getDayRecordCounts(): List<DayRecordCount>

    @Query(
        """
        SELECT * FROM Note
        WHERE is_deleted = 0
          AND is_summary = 0
          AND date(create_time/1000, 'unixepoch', 'localtime') = :date
        ORDER BY create_time ASC
        """
    )
    suspend fun getNotesOfDay(date: String): List<Note>

    @Query("SELECT * FROM Note WHERE note_id = :id LIMIT 1")
    suspend fun queryByIdOrNull(id: Long): Note?

    @Query(
        """
        SELECT * FROM Note
        WHERE is_deleted = 0
          AND is_summary = 1
          AND date(create_time/1000, 'unixepoch', 'localtime') BETWEEN :startDate AND :endDate
        ORDER BY create_time ASC
        """
    )
    suspend fun getSummaryNotesBetween(startDate: String, endDate: String): List<Note>

    @Query(
        """
        SELECT * FROM Note
        WHERE is_deleted = 0
          AND is_summary = 1
          AND date(create_time/1000, 'unixepoch', 'localtime') = :date
        ORDER BY note_id ASC
        LIMIT 1
        """
    )
    suspend fun getSummaryNoteByDay(date: String): Note?

}

