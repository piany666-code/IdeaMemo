package com.ldlywt.note.ui.page.summary

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ldlywt.note.R
import com.ldlywt.note.ai.SummaryRunState

@Composable
internal fun summaryRunLabel(pendingCount: Int, runState: SummaryRunState): String = when (val state = runState) {
    is SummaryRunState.Running ->
        stringResource(R.string.ai_running, state.day, state.index, state.total)

    is SummaryRunState.Finished ->
        when {
            state.failed > 0 -> stringResource(R.string.ai_finished_with_failure, state.success, state.remaining)
            state.success == 0 && state.remaining == 0 -> stringResource(R.string.ai_nothing_to_do)
            else -> stringResource(R.string.ai_finished, state.success, state.remaining)
        }

    SummaryRunState.Idle ->
        if (pendingCount > 0) {
            stringResource(R.string.ai_pending_days, pendingCount)
        } else {
            stringResource(R.string.ai_all_done)
        }
}
