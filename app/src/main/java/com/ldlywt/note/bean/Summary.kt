package com.ldlywt.note.bean

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object SummaryStatus {
    const val SUCCESS = "SUCCESS"
    const val FAILED = "FAILED"
}

/**
 * AI 每日摘要。以本地日期（yyyy-MM-dd）唯一，
 * [sourceMaxUpdateTime] 记录生成当天被总结笔记的最大更新时间，用于判断是否需要重算。
 */
@Entity(
    tableName = "Summary",
    indices = [Index(value = ["date"], unique = true)],
)
data class Summary(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") var id: Long = 0,
    @ColumnInfo(name = "date") var date: String = "",
    @ColumnInfo(name = "content") var content: String = "",
    @ColumnInfo(name = "status") var status: String = SummaryStatus.SUCCESS,
    @ColumnInfo(name = "error_message") var errorMessage: String? = null,
    @ColumnInfo(name = "model") var model: String = "",
    @ColumnInfo(name = "generated_at") var generatedAt: Long = 0,
    @ColumnInfo(name = "source_max_update_time") var sourceMaxUpdateTime: Long = 0,
    @ColumnInfo(name = "source_note_count") var sourceNoteCount: Int = 0,
    @ColumnInfo(name = "summary_note_id") var summaryNoteId: Long = 0,
    @ColumnInfo(name = "prompt_version", defaultValue = "0") var promptVersion: Int = SummaryPrompt.DAILY_VERSION,
)
