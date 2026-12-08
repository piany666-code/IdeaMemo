package com.ldlywt.note.bean

import java.time.LocalDate

/** 周报/月报的统计周期，日期均为本地日期字符串（yyyy-MM-dd）。 */
data class ReportPeriod(
    val type: String,
    val periodKey: String,
    val startDate: String,
    val endDate: String,
) {
    val start: LocalDate get() = LocalDate.parse(startDate)
    val end: LocalDate get() = LocalDate.parse(endDate)
}
