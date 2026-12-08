package com.ldlywt.note.ui.page.summary

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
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
import coil.compose.AsyncImage
import com.ldlywt.note.R
import com.ldlywt.note.ai.SummaryRunState
import com.ldlywt.note.bean.PeriodReport
import com.ldlywt.note.bean.ReportType
import com.ldlywt.note.bean.Summary
import com.ldlywt.note.bean.SummaryStatus
import com.ldlywt.note.component.AiTextSettingDialog
import com.ldlywt.note.component.RYScaffold
import com.ldlywt.note.ui.page.router.Screen
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.TextButton

@Composable
fun SummaryPage(
    navController: NavHostController,
    viewModel: SummaryViewModel = hiltViewModel(),
) {
    val summaries by viewModel.summaries.collectAsState()
    val weeklyReports by viewModel.weeklyReports.collectAsState()
    val monthlyReports by viewModel.monthlyReports.collectAsState()
    val pendingCount by viewModel.pendingCount.collectAsState()
    val pendingReportCount by viewModel.pendingReportCount.collectAsState()
    val configured by viewModel.configured.collectAsState()
    val apiKey by viewModel.apiKey.collectAsState()
    val runState by viewModel.runState.collectAsState()
    var showKeyDialog by remember { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableStateOf(0) }
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val copyText: (String) -> Unit = { text ->
        clipboardManager.setText(AnnotatedString(text))
        Toast.makeText(context, R.string.ai_copied, Toast.LENGTH_SHORT).show()
    }

    RYScaffold(
        title = stringResource(R.string.ai_summary),
        navController = navController,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            StatusCard(
                configured = configured,
                pendingCount = pendingCount,
                pendingReportCount = pendingReportCount,
                runState = runState,
                onSummarize = viewModel::summarizeNow,
                onSetKey = { showKeyDialog = true },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            )

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = SaltTheme.colors.background,
                contentColor = SaltTheme.colors.text,
            ) {
                SummaryTab.entries.forEachIndexed { index, tab ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(stringResource(tab.titleRes), fontSize = 14.sp) },
                    )
                }
            }

            when (SummaryTab.entries[selectedTab]) {
                SummaryTab.DAILY -> DailySummaryList(
                    summaries = summaries,
                    configured = configured,
                    onSetKey = { showKeyDialog = true },
                    onRegenerate = viewModel::regenerate,
                    onCopy = { copyText(it.content) },
                    onOpenNote = { noteId -> navController.navigate(Screen.MemoPreview(noteId)) },
                )

                SummaryTab.WEEKLY -> ReportList(
                    reports = weeklyReports,
                    weekly = true,
                    configured = configured,
                    onSetKey = { showKeyDialog = true },
                    navController = navController,
                    onRegenerate = viewModel::regenerateReport,
                    onCopy = { copyText(it.content) },
                )

                SummaryTab.MONTHLY -> ReportList(
                    reports = monthlyReports,
                    weekly = false,
                    configured = configured,
                    onSetKey = { showKeyDialog = true },
                    navController = navController,
                    onRegenerate = viewModel::regenerateReport,
                    onCopy = { copyText(it.content) },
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

private enum class SummaryTab(val titleRes: Int) {
    DAILY(R.string.ai_tab_daily),
    WEEKLY(R.string.ai_tab_weekly),
    MONTHLY(R.string.ai_tab_monthly),
}

@Composable
private fun DailySummaryList(
    summaries: List<Summary>,
    configured: Boolean,
    onSetKey: () -> Unit,
    onRegenerate: (String) -> Unit,
    onCopy: (Summary) -> Unit,
    onOpenNote: (Long) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (summaries.isEmpty()) {
            item {
                EmptySummaryHint(configured = configured, onSetKey = onSetKey)
            }
        }
        items(summaries, key = { it.date }) { summary ->
            SummaryCard(
                summary = summary,
                onRegenerate = { onRegenerate(summary.date) },
                onCopy = { onCopy(summary) },
                onOpenNote = { onOpenNote(summary.summaryNoteId) },
            )
        }
    }
}

@Composable
private fun ReportList(
    reports: List<PeriodReport>,
    weekly: Boolean,
    configured: Boolean,
    onSetKey: () -> Unit,
    navController: NavHostController,
    onRegenerate: (PeriodReport) -> Unit,
    onCopy: (PeriodReport) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (reports.isEmpty()) {
            item {
                if (configured) {
                    EmptyReportHint(weekly = weekly)
                } else {
                    EmptySummaryHint(configured = false, onSetKey = onSetKey)
                }
            }
        }
        items(reports, key = { it.periodKey }) { report ->
            ReportCard(
                report = report,
                navController = navController,
                onRegenerate = { onRegenerate(report) },
                onCopy = { onCopy(report) },
            )
        }
    }
}

@Composable
private fun StatusCard(
    configured: Boolean,
    pendingCount: Int,
    pendingReportCount: Int,
    runState: SummaryRunState,
    onSummarize: () -> Unit,
    onSetKey: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val running = runState is SummaryRunState.Running
    val statusText = summaryRunLabel(pendingCount, runState, pendingReportCount)

    Column(
        modifier = modifier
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
private fun EmptyReportHint(weekly: Boolean) {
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
                if (weekly) R.string.ai_weekly_empty_title else R.string.ai_monthly_empty_title
            ),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = SaltTheme.colors.text,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(
                if (weekly) R.string.ai_weekly_empty_message else R.string.ai_monthly_empty_message
            ),
            fontSize = 13.sp,
            color = SaltTheme.colors.subText,
        )
    }
}

@Composable
private fun ReportCard(
    report: PeriodReport,
    navController: NavHostController,
    onRegenerate: () -> Unit,
    onCopy: () -> Unit,
) {
    var expanded by rememberSaveable(report.type, report.periodKey) { mutableStateOf(false) }
    val failed = report.status == SummaryStatus.FAILED

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SaltTheme.colors.subBackground, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = reportPeriodTitle(report),
                modifier = Modifier.weight(1f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = SaltTheme.colors.text,
            )
            Text(
                text = stringResource(
                    if (report.type == ReportType.WEEK) R.string.ai_weekly_sources
                    else R.string.ai_monthly_sources,
                    report.sourceCount,
                ),
                fontSize = 12.sp,
                color = SaltTheme.colors.subText,
            )
        }
        Spacer(Modifier.height(8.dp))

        if (failed) {
            Text(
                text = stringResource(
                    R.string.ai_summary_failed,
                    aiErrorText(report.errorMessage),
                ),
                fontSize = 14.sp,
                color = Color(0xFFD93F3F),
            )
        } else {
            Text(
                text = report.content,
                modifier = Modifier.clickable { expanded = !expanded },
                fontSize = 14.sp,
                color = SaltTheme.colors.subText,
                maxLines = if (expanded) Int.MAX_VALUE else 8,
                overflow = TextOverflow.Ellipsis,
            )
            if (report.imagePaths.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                ReportImageRow(report = report, navController = navController)
            }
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
                text = report.model,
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
private fun ReportImageRow(
    report: PeriodReport,
    navController: NavHostController,
) {
    val images = report.imagePaths
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .height(90.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(count = images.size, key = { images[it] }) { index ->
            AsyncImage(
                model = images[index],
                contentDescription = null,
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        navController.navigate(
                            Screen.PictureDisplay(
                                pathList = images,
                                curIndex = index,
                                timestamps = List(images.size) { report.generatedAt },
                            )
                        )
                    },
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun SummaryCard(
    summary: Summary,
    onRegenerate: () -> Unit,
    onCopy: () -> Unit,
    onOpenNote: () -> Unit,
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
                if (summary.summaryNoteId > 0) {
                    TextButton(
                        onClick = onOpenNote,
                        text = stringResource(R.string.ai_open_note),
                    )
                }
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

