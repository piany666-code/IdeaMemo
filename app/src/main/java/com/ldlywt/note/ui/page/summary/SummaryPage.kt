package com.ldlywt.note.ui.page.summary

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.ldlywt.note.R
import com.ldlywt.note.ai.AiError
import com.ldlywt.note.ai.SummaryRunState
import com.ldlywt.note.bean.Summary
import com.ldlywt.note.bean.SummaryStatus
import com.ldlywt.note.component.AiTextSettingDialog
import com.ldlywt.note.component.RYScaffold
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.TextButton

@Composable
fun SummaryPage(
    navController: NavHostController,
    viewModel: SummaryViewModel = hiltViewModel(),
) {
    val summaries by viewModel.summaries.collectAsState()
    val pendingCount by viewModel.pendingCount.collectAsState()
    val configured by viewModel.configured.collectAsState()
    val apiKey by viewModel.apiKey.collectAsState()
    val runState by viewModel.runState.collectAsState()
    var showKeyDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    RYScaffold(
        title = stringResource(R.string.ai_summary),
        navController = navController,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                StatusCard(
                    configured = configured,
                    pendingCount = pendingCount,
                    runState = runState,
                    onSummarize = viewModel::summarizeNow,
                    onSetKey = { showKeyDialog = true },
                )
            }

            if (summaries.isEmpty()) {
                item {
                    EmptySummaryHint(
                        configured = configured,
                        onSetKey = { showKeyDialog = true },
                    )
                }
            }

            items(summaries, key = { it.date }) { summary ->
                SummaryCard(
                    summary = summary,
                    onRegenerate = { viewModel.regenerate(summary.date) },
                    onCopy = {
                        clipboardManager.setText(AnnotatedString(summary.content))
                        Toast.makeText(context, R.string.ai_copied, Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }
    }

    if (showKeyDialog) {
        AiTextSettingDialog(
            title = stringResource(R.string.ai_api_key),
            initialValue = apiKey,
            isPassword = true,
            onDismissRequest = { showKeyDialog = false },
            onSave = viewModel::saveApiKey,
        )
    }
}

@Composable
private fun StatusCard(
    configured: Boolean,
    pendingCount: Int,
    runState: SummaryRunState,
    onSummarize: () -> Unit,
    onSetKey: () -> Unit,
) {
    val running = runState is SummaryRunState.Running
    val statusText = summaryRunLabel(pendingCount, runState)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SaltTheme.colors.subBackground, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Text(
            text = statusText,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = SaltTheme.colors.text,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.ai_auto_on_open_sub),
            fontSize = 12.sp,
            color = SaltTheme.colors.subText,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (configured) {
                TextButton(
                    onClick = onSummarize,
                    enabled = !running,
                    text = stringResource(R.string.ai_summarize_now),
                )
            } else {
                TextButton(
                    onClick = onSetKey,
                    text = stringResource(R.string.ai_set_key),
                )
            }
        }
    }
}

@Composable
private fun EmptySummaryHint(
    configured: Boolean,
    onSetKey: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Outlined.AutoAwesome,
            contentDescription = null,
            tint = SaltTheme.colors.subText,
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(
                if (configured) R.string.ai_empty_title else R.string.ai_need_key_title
            ),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = SaltTheme.colors.text,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(
                if (configured) R.string.ai_empty_message else R.string.ai_need_key_message
            ),
            fontSize = 13.sp,
            color = SaltTheme.colors.subText,
        )
        if (!configured) {
            Spacer(Modifier.height(12.dp))
            TextButton(
                onClick = onSetKey,
                text = stringResource(R.string.ai_set_key),
            )
        }
    }
}

@Composable
private fun SummaryCard(
    summary: Summary,
    onRegenerate: () -> Unit,
    onCopy: () -> Unit,
) {
    var expanded by rememberSaveable(summary.date) { mutableStateOf(false) }
    val failed = summary.status == SummaryStatus.FAILED

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SaltTheme.colors.subBackground, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = summary.date,
                modifier = Modifier.weight(1f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = SaltTheme.colors.text,
            )
            Text(
                text = stringResource(R.string.ai_notes_count, summary.sourceNoteCount),
                fontSize = 12.sp,
                color = SaltTheme.colors.subText,
            )
        }
        Spacer(Modifier.height(8.dp))

        if (failed) {
            Text(
                text = stringResource(
                    R.string.ai_summary_failed,
                    aiErrorText(summary.errorMessage),
                ),
                fontSize = 14.sp,
                color = Color(0xFFD93F3F),
            )
        } else {
            Text(
                text = summary.content,
                modifier = Modifier.clickable { expanded = !expanded },
                fontSize = 14.sp,
                color = SaltTheme.colors.subText,
                maxLines = if (expanded) Int.MAX_VALUE else 7,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = onCopy,
                    text = stringResource(R.string.copy),
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = summary.model,
                modifier = Modifier.weight(1f),
                fontSize = 11.sp,
                color = SaltTheme.colors.subText,
            )
            TextButton(
                onClick = onRegenerate,
                text = stringResource(
                    if (failed) R.string.ai_retry else R.string.ai_regenerate
                ),
            )
        }
    }
}

@Composable
private fun aiErrorText(code: String?): String = when (code) {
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
