package com.ldlywt.note.bean

import android.os.Parcelable
import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

@Serializable
@Parcelize
data class NoteShowBean(
    @Embedded val note: Note,
    @Relation(
        parentColumn = "note_id",
        entityColumn = "tag",
        associateBy = Junction(NoteTagCrossRef::class)
    ) val tagList: List<Tag>,
    @Relation(
        parentColumn = "note_id",
        entityColumn = "summary_note_id"
    ) val summaryRefs: List<SummaryRef> = emptyList(),
) : Parcelable {
    fun doesMatchSearchQuery(query: String): Boolean {
        return note.content.contains(query, true)
    }
}

@Serializable
@Parcelize
@Entity
data class Note(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "note_id") var noteId: Long = 0,
    @ColumnInfo(name = "note_content") var content: String = "",
    @ColumnInfo(name = "create_time") var createTime: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "update_time") var updateTime: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") var isDeleted: Boolean = false,
    var attachments: List<Attachment> = arrayListOf(),
    @ColumnInfo(name = "is_summary") var isSummary: Boolean = false,
    @Ignore var isHide: Boolean = false,
) : Parcelable
