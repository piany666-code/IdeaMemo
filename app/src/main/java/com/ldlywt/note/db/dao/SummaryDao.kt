package com.ldlywt.note.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ldlywt.note.bean.Summary
import kotlinx.coroutines.flow.Flow

@Dao
interface SummaryDao {

    @Query("SELECT * FROM Summary ORDER BY date DESC")
    fun observeAll(): Flow<List<Summary>>

    @Query("SELECT * FROM Summary ORDER BY date DESC")
    suspend fun getAll(): List<Summary>

    @Query("SELECT * FROM Summary WHERE status = 'SUCCESS' ORDER BY date ASC")
    suspend fun getAllSuccess(): List<Summary>

    @Query("SELECT * FROM Summary WHERE status = 'SUCCESS' AND date >= :startDate AND date <= :endDate ORDER BY date ASC")
    suspend fun getSuccessBetween(startDate: String, endDate: String): List<Summary>

    @Query("SELECT * FROM Summary WHERE date = :date LIMIT 1")
    suspend fun getByDate(date: String): Summary?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(summary: Summary)

    @Query("DELETE FROM Summary WHERE date = :date")
    suspend fun deleteByDate(date: String)

    @Query("UPDATE Summary SET content = :content, generated_at = :generatedAt WHERE summary_note_id = :summaryNoteId")
    suspend fun updateContentByNoteId(summaryNoteId: Long, content: String, generatedAt: Long)
}
