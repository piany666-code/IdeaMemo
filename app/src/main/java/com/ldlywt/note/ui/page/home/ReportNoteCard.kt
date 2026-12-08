package com.ldlywt.note.ui.page.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.ldlywt.note.R
import com.ldlywt.note.bean.Attachment
import com.ldlywt.note.bean.Note
import com.ldlywt.note.bean.PeriodReport
import com.ldlywt.note.bean.ReportType
import com.ldlywt.note.bean.SummaryStatus
import com.ldlywt.note.component.ImageCard
import com.ldlywt.note.ui.page.summary.aiErrorText
import com.ldlywt.note.ui.page.summary.reportPeriodTitle
import com.ldlywt.note.utils.toTime
import com.moriafly.salt.ui.SaltTheme

@Composable
fun ReportNoteCard(
    report: PeriodReport,
    navController: NavHostController,
) {
    var expanded by rememberSaveable(report.type, report.periodKey) { mutableStateOf(false) }
    val failed = report.status == SummaryStatus.FAILED
    val imageNote = Note(
        createTime = report.generatedAt,
        updateTime = report.generatedAt,
        attachments = report.imagePaths.map { Attachment(type = Attachment.Type.IMAGE, path = it) },
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = SaltTheme.colors.subBackground),
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(CardDefaults.shape)
            .clickable { expanded = !expanded },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${reportPeriodTitle(report)} ${stringResource(
                        if (report.type == ReportType.WEEK) R.string.ai_tab_weekly
                        else R.string.ai_tab_monthly
                    )}",
                    modifier = Modifier.weight(1f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = SaltTheme.colors.highlight,
                )
                Text(
                    text = stringResource(
                        if (report.type == ReportType.WEEK) R.string.ai_weekly_sources
                        else R.string.ai_monthly_sources,
                        report.sourceCount,
                    ),
                    fontSize = 11.sp,
                    color = SaltTheme.colors.subText,
                )
            }
            Spacer(Modifier.height(6.dp))

            if (failed) {
                Text(
                    text = stringResource(R.string.ai_summary_failed, aiErrorText(report.errorMessage)),
                    fontSize = 14.sp,
                    color = androidx.compose.ui.graphics.Color(0xFFD93F3F),
                )
            } else {
                Text(
                    text = report.content,
                    fontSize = 16.sp,
                    lineHeight = 26.sp,
                    color = SaltTheme.colors.text,
                    maxLines = if (expanded) Int.MAX_VALUE else 8,
                    overflow = TextOverflow.Ellipsis,
                )
                if (report.imagePaths.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    ImageCard(imageNote, navController)
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = report.model,
                    modifier = Modifier.weight(1f),
                    fontSize = 10.sp,
                    color = SaltTheme.colors.subText,
                )
                Text(
                    text = report.generatedAt.toTime(),
                    fontSize = 10.sp,
                    color = SaltTheme.colors.subText,
                )
            }
        }
    }
}
