package com.ldlywt.note.bean

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

/** 日总结给图片打的标记，周报/月报据此筛选图片，避免重复读图。 */
object ImageTag {
    const val SCENE = "现场照"
    const val FILE = "文件照"
    const val OTHER = "其他"
    const val IRRELEVANT = "无关"
}

@Serializable
@Parcelize
data class Attachment(
    val type: Type = Type.IMAGE,
    val path: String = "",
    val description: String = "",
    val fileName: String = "",
    val aiTag: String = "",
    val aiNote: String = "",
) : Parcelable {
    enum class Type { AUDIO, IMAGE, VIDEO, GENERIC, FILE }

    fun isMedia(): Boolean {
        return type == Attachment.Type.IMAGE || type == Attachment.Type.VIDEO
    }

    fun isEmpty() = path.isEmpty() && description.isEmpty() && fileName.isEmpty()
}

data class NoteIdWithPath(
    val noteId: Long,
    val path: String
)
