package com.ldlywt.note.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ldlywt.note.bean.PeriodReport
import kotlinx.coroutines.flow.Flow

@Dao
interface PeriodReportDao {

    @Query("SELECT * FROM PeriodReport ORDER BY end_date DESC")
    fun observeAll(): Flow<List<PeriodReport>>

    @Query("SELECT * FROM PeriodReport WHERE status = 'SUCCESS' ORDER BY end_date ASC")
    suspend fun getAllSuccess(): List<PeriodReport>

    @Query("SELECT * FROM PeriodReport WHERE type = :type AND period_key = :periodKey LIMIT 1")
    suspend fun getByPeriod(type: String, periodKey: String): PeriodReport?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(report: PeriodReport)
}
