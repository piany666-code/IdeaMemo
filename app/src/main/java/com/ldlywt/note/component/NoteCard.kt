package com.ldlywt.note.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import android.widget.Toast
import com.ldlywt.note.R
import com.ldlywt.note.bean.Attachment
import com.ldlywt.note.bean.NoteShowBean
import com.ldlywt.note.ui.page.LocalMemosViewModel
import com.ldlywt.note.ui.page.router.Screen
import com.ldlywt.note.utils.toTime
import com.moriafly.salt.ui.SaltTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class NoteCardFrom {
    SEARCH, TAG_DETAIL, COMMON,
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    noteShowBean: NoteShowBean,
    navHostController: NavHostController,
    from: NoteCardFrom = NoteCardFrom.COMMON,
    isCanNavigate: Boolean = true,
    highlightText: String = "",
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onSelectedChange: ((Boolean) -> Unit)? = null,
) {

    var openBottomSheet by rememberSaveable { mutableStateOf(false) }
    var isExpanded by rememberSaveable { mutableStateOf(true) }
    val note = noteShowBean.note
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val memosViewModel = LocalMemosViewModel.current
    Card(
        colors = CardDefaults.cardColors(containerColor = SaltTheme.colors.subBackground),
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(CardDefaults.shape)
            .combinedClickable(
                enabled = selectionMode || isCanNavigate,
                onClick = {
                    if (selectionMode) {
                        onSelectedChange?.invoke(!selected)
                    } else {
                        navHostController.navigate(route = Screen.MemoPreview(noteShowBean.note.noteId))
                    }
                },
                onLongClick = {
                    if (selectionMode) {
                        onSelectedChange?.invoke(!selected)
                    } else {
                        openBottomSheet = true
                    }
                },
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            if (note.isSummary) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = SaltTheme.colors.highlight,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.ai_summary_badge),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = SaltTheme.colors.highlight
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
            Text(
                text = note.content,
                style = SaltTheme.textStyles.paragraph.copy(
                    fontSize = 16.sp,
                    lineHeight = 26.sp,
                    color = SaltTheme.colors.text
                )
            )
            // 添加展开/收起按钮
            if (note.content.length > 200) {
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = if (isExpanded) stringResource(R.string.read_more) else stringResource(R.string.collapse),
                    modifier = Modifier
                        .clickable { isExpanded = !isExpanded },
                    color = Color.Blue.copy(alpha = 0.5f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            if (note.attachments.any { it.type == Attachment.Type.IMAGE }) {
                Spacer(modifier = Modifier.height(8.dp))
                ImageCard(note, navHostController)
            }

            val audioAttachments = note.attachments.filter { it.type == Attachment.Type.AUDIO }
            if (audioAttachments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    audioAttachments.forEach { attachment ->
                        AudioPlayerCard(
                            attachment = attachment,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            val refs = noteShowBean.summaryRefs.sortedBy { it.orderIndex }
            if (refs.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.ai_refs_title),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = SaltTheme.colors.subText
                )
                Spacer(modifier = Modifier.height(4.dp))
                refs.forEach { ref ->
                    Text(
                        text = "· ${ref.sourceTime.toTime().substringAfter(' ')} ${ref.sourcePreview}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    val exists = withContext(Dispatchers.IO) {
                                        memosViewModel.getNoteShowBeanById(ref.sourceNoteId) != null
                                    }
                                    if (exists) {
                                        navHostController.navigate(Screen.MemoPreview(ref.sourceNoteId))
                                    } else {
                                        Toast.makeText(context, R.string.ai_ref_deleted, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                            .padding(vertical = 3.dp),
                        fontSize = 12.sp,
                        color = SaltTheme.colors.highlight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        modifier = Modifier.padding(start = 2.dp),
                        text = note.createTime.toTime(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.outline,
                    )
                    if (note.updateTime - note.createTime > 1000) {
                        Text(
                            modifier = Modifier.padding(start = 2.dp),
                            text = stringResource(
                                R.string.updated_at,
                                note.updateTime.toTime()
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                }
                if (selectionMode) {
                    Icon(
                        imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (selected) SaltTheme.colors.highlight else SaltTheme.colors.subText,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                }
            }
        }
    }
    ActionBottomSheet(
        navHostController = navHostController,
        noteShowBean = noteShowBean,
        show = openBottomSheet,
        onDismissRequest = {
            openBottomSheet = false
        }
    )

}
