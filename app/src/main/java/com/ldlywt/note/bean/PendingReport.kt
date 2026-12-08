package com.ldlywt.note.bean

/** 待生成的周报/月报，附带当前数据源的快照信息。 */
data class PendingReport(
    val period: ReportPeriod,
    val sourceCount: Int,
    val sourceMaxUpdateTime: Long,
)
