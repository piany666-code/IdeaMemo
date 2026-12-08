package com.ldlywt.note.ui.page.router

import kotlinx.serialization.Serializable


@Serializable
sealed class Screen {

    @Serializable
    data object Main : Screen()

    @Serializable
    data class InputDetail(val id: Long) : Screen()

    @Serializable
    data class MemoPreview(val id: Long) : Screen()

    @Serializable
    data class DateRangePage(val startTime: Long, val endTime: Long) : Screen()

    @Serializable
    object Search : Screen()

    @Serializable
    object DataManager : Screen()

    @Serializable
    object Statistics : Screen()

    @Serializable
    data class PictureDisplay(val pathList: List<String>, val curIndex: Int, val timestamps: List<Long>) : Screen()

    @Serializable
    object RecycleBin : Screen()

    @Serializable
    object SummaryList : Screen()
}
