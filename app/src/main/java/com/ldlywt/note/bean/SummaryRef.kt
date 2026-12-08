package com.ldlywt.note.bean

import android.os.Parcelable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

/**
 * 总结记录里的一条引用，指向被总结的原始记录。
 * 这里保存快照（时间、摘要前缀），原记录被删除后引用仍能正常显示。
 */
@Serializable
@Parcelize
@Entity(
    tableName = "SummaryRef",
    indices = [
        Index(value = ["summary_note_id"]),
        Index(value = ["source_note_id"]),
    ],
)
data class SummaryRef(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0,
    @ColumnInfo(name = "summary_note_id") val summaryNoteId: Long = 0,
    @ColumnInfo(name = "source_note_id") val sourceNoteId: Long = 0,
    @ColumnInfo(name = "order_index") val orderIndex: Int = 0,
    @ColumnInfo(name = "source_time") val sourceTime: Long = 0,
    @ColumnInfo(name = "source_preview") val sourcePreview: String = "",
) : Parcelable
