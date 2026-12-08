package com.ldlywt.note.ui.page.summary

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ldlywt.note.R
import com.ldlywt.note.ai.AiError
import com.ldlywt.note.bean.PeriodReport
import com.ldlywt.note.bean.ReportType

@Composable
internal fun reportPeriodTitle(report: PeriodReport): String = when (report.type) {
    ReportType.WEEK -> stringResource(
        R.string.ai_weekly_period,
        report.startDate,
        report.endDate.substring(5),
    )

    ReportType.MONTH -> {
        val year = report.startDate.take(4)
        val month = report.startDate.substring(5, 7).trimStart('0').toIntOrNull() ?: 0
        stringResource(R.string.ai_monthly_period, year, month)
    }

    else -> report.periodKey
}

@Composable
internal fun aiErrorText(code: String?): String = when (code) {
    AiError.NOT_CONFIGURED.name -> stringResource(R.string.ai_error_not_configured)
    AiError.UNAUTHORIZED.name -> stringResource(R.string.ai_error_unauthorized)
    AiError.BAD_REQUEST.name -> stringResource(R.string.ai_error_bad_request)
    AiError.NOT_FOUND.name -> stringResource(R.string.ai_error_not_found)
    AiError.RATE_LIMITED.name -> stringResource(R.string.ai_error_rate_limited)
    AiError.SERVER.name -> stringResource(R.string.ai_error_server)
    AiError.NETWORK.name -> stringResource(R.string.ai_error_network)
    AiError.EMPTY_RESPONSE.name -> stringResource(R.string.ai_error_empty)
    else -> stringResource(R.string.ai_error_unknown)
}
