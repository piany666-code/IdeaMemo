package com.ldlywt.note.bean

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object ReportType {
    const val WEEK = "WEEK"
    const val MONTH = "MONTH"
}

/**
 * AI 周报/月报。以 [type] + [periodKey] 唯一，
 * [sourceMaxUpdateTime] 记录生成时数据源的最大生成时间，用于判断是否需要重算。
 */
@Entity(
    tableName = "PeriodReport",
    indices = [Index(value = ["type", "period_key"], unique = true)],
)
data class PeriodReport(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") var id: Long = 0,
    @ColumnInfo(name = "type") var type: String = ReportType.WEEK,
    @ColumnInfo(name = "period_key") var periodKey: String = "",
    @ColumnInfo(name = "start_date") var startDate: String = "",
    @ColumnInfo(name = "end_date") var endDate: String = "",
    @ColumnInfo(name = "content") var content: String = "",
    @ColumnInfo(name = "status") var status: String = SummaryStatus.SUCCESS,
    @ColumnInfo(name = "error_message") var errorMessage: String? = null,
    @ColumnInfo(name = "model") var model: String = "",
    @ColumnInfo(name = "generated_at") var generatedAt: Long = 0,
    @ColumnInfo(name = "source_count") var sourceCount: Int = 0,
    @ColumnInfo(name = "source_max_update_time") var sourceMaxUpdateTime: Long = 0,
    @ColumnInfo(name = "image_paths") var imagePaths: List<String> = emptyList(),
    @ColumnInfo(name = "prompt_version", defaultValue = "0") var promptVersion: Int = SummaryPrompt.REPORT_VERSION,
)
