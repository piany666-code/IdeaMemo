package com.ldlywt.note.bean

import androidx.room.ColumnInfo

/** 某一天的笔记数量与最新更新时间，用于推导待总结队列。 */
data class DayRecordCount(
    @ColumnInfo(name = "day") val day: String,
    @ColumnInfo(name = "note_count") val noteCount: Int,
    @ColumnInfo(name = "max_update_time") val maxUpdateTime: Long,
)

data class PendingDay(
    val day: String,
    val noteCount: Int,
    val maxUpdateTime: Long,
)
