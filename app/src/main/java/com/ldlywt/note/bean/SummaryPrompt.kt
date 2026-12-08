package com.ldlywt.note.bean

/**
 * 提示词版本。升级提示词后递增对应版本，
 * 旧总结会因版本落后而自动重新生成。
 */
object SummaryPrompt {
    const val DAILY_VERSION = 3
    const val REPORT_VERSION = 2
}
