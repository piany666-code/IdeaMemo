package com.ldlywt.note.ui.page.input

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import com.ldlywt.note.R
import com.ldlywt.note.bean.Attachment
import com.ldlywt.note.bean.Note
import com.ldlywt.note.component.AudioPlayback
import com.ldlywt.note.component.PIconButton
import com.ldlywt.note.component.RecordingBar
import com.ldlywt.note.component.rememberAudioRecorderState
import com.ldlywt.note.ui.page.LocalMemosViewModel
import com.ldlywt.note.utils.handlePickFiles
import com.ldlywt.note.utils.str
import com.ldlywt.note.utils.toast
import com.moriafly.salt.ui.SaltTheme
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ChatInputDialog(
    isShow: Boolean,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    dismiss: () -> Unit
) {
    val softwareKeyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    var text by remember { mutableStateOf(TextFieldValue("")) }
    val context = LocalContext.current
    var photoImageUri by remember { mutableStateOf<Uri?>(null) }
    val memosViewModel = LocalMemosViewModel.current
    val memoInputViewModel = hiltViewModel<MemoInputViewModel>()

    val recordState = rememberAudioRecorderState(
        onRecorded = { attachment -> memoInputViewModel.uploadAttachments.add(attachment) },
        onError = { toast(R.string.record_failed.str) },
        onPermissionDenied = { toast(R.string.record_permission_denied.str) }
    )

    var isFocused by remember { mutableStateOf(false) }
    // 窗口尚未拿到焦点时请求焦点会被系统丢弃，等拿到焦点再请求，不再固定延时
    val isWindowFocused = LocalWindowInfo.current.isWindowFocused
    var hasRequestedInitialFocus by remember { mutableStateOf(false) }
    val isActive by remember {
        derivedStateOf {
            isFocused || text.text.isNotEmpty() ||
                memoInputViewModel.uploadAttachments.isNotEmpty() || recordState.isRecording
        }
    }

    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    var lastImeVisible by remember { mutableStateOf(false) }

    LaunchedEffect(isImeVisible) {
        if (lastImeVisible && !isImeVisible && isFocused && !recordState.isRecording) {
            focusManager.clearFocus()
            dismiss()
        }
        lastImeVisible = isImeVisible
    }

    LaunchedEffect(recordState.isRecording) {
        if (recordState.isRecording) {
            focusManager.clearFocus()
            softwareKeyboardController?.hide()
        }
    }

    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) {
            photoImageUri?.let { uri ->
                coroutineScope.launch {
                    handlePickFiles(setOf(uri)) { list ->
                        memoInputViewModel.uploadAttachments.addAll(list)
                    }
                }
            }
        }
    }

    val pickMultipleMedia = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(3)
    ) { uris ->
        coroutineScope.launch {
            handlePickFiles(uris.toSet()) { list ->
                memoInputViewModel.uploadAttachments.addAll(list)
            }
        }
    }

    fun submit() = coroutineScope.launch {
        AudioPlayback.stop()
        val content = text.text
        if (content.isNotBlank() || memoInputViewModel.uploadAttachments.isNotEmpty()) {
            memosViewModel.insertOrUpdate(Note(content = content, attachments = memoInputViewModel.uploadAttachments.toList()))
            text = TextFieldValue("")
            memoInputViewModel.clearAttachments()
        }
        focusManager.clearFocus()
        softwareKeyboardController?.hide()
        dismiss()
    }

    // 冷启动或重新展开时自动聚焦并弹出键盘，实现「打开就打字」
    LaunchedEffect(isShow, isWindowFocused, recordState.isRecording) {
        if (!isShow || !isWindowFocused || recordState.isRecording || hasRequestedInitialFocus) {
            return@LaunchedEffect
        }
        repeat(3) {
            if (runCatching { focusRequester.requestFocus() }.isSuccess) {
                hasRequestedInitialFocus = true
                softwareKeyboardController?.show()
                return@LaunchedEffect
            }
            withFrameNanos { }
        }
    }

    // 处理返回键：一步到位清除焦点、隐藏键盘并收起状态
    BackHandler(enabled = isActive || isFocused) {
        if (recordState.isRecording) {
            recordState.cancel()
            return@BackHandler
        }
        focusManager.clearFocus()
        softwareKeyboardController?.hide()
        dismiss()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            // 输入区是浮在列表之上的，空白处没有可点击的子元素，
            // 需要自己消费触摸事件，否则会穿透到下方的笔记卡片
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            }
            .shadow(elevation = 24.dp) // 增加上边缘阴影
            .background(color = SaltTheme.colors.background) // 移除背景圆角以贴合边缘
            .border(width = 1.dp, color = SaltTheme.colors.subText.copy(alpha = 0.05f))
            .imePadding() // 核心：移除 animateContentSize 动画，实现零延迟随键盘升起
            .navigationBarsPadding()
    ) {
        if (recordState.isRecording) {
            RecordingBar(
                elapsedMs = recordState.elapsedMs,
                onCancel = { recordState.cancel() },
                onFinish = { recordState.finish() }
            )
        } else {
            // 1. 输入框区域
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { it: TextFieldValue ->
                        text = it
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { isFocused = it.isFocused }
                        .heightIn(min = 44.dp, max = 200.dp)
                        .onPreviewKeyEvent {
                            // 拦截返回键事件，一步到位关闭：在 KeyDown 时直接消费并执行关闭逻辑
                            if (it.key == Key.Back) {
                                if (isFocused || isActive) {
                                    if (it.type == KeyEventType.KeyDown) {
                                        focusManager.clearFocus()
                                        softwareKeyboardController?.hide()
                                        dismiss()
                                    }
                                    true
                                } else false
                            } else false
                        },
                    textStyle = SaltTheme.textStyles.paragraph.copy(fontSize = 15.sp),
                    placeholder = { Text(stringResource(R.string.any_thoughts), color = SaltTheme.colors.subText, fontSize = 15.sp) },
                    shape = RoundedCornerShape(6.dp), // 修改圆角为 6dp
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = SaltTheme.colors.subBackground,
                        unfocusedContainerColor = SaltTheme.colors.subBackground,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        cursorColor = SaltTheme.colors.highlight,
                        focusedTextColor = SaltTheme.colors.text,
                        unfocusedTextColor = SaltTheme.colors.text
                    ),
                    maxLines = 10,
                    keyboardOptions = keyboardOptions
                )
            }

            // 2. 附件预览
            if (isActive && memoInputViewModel.uploadAttachments.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.height(80.dp).padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(memoInputViewModel.uploadAttachments.toList(), key = { it.path }) { resource ->
                        if (resource.type == Attachment.Type.AUDIO) {
                            InputAudio(attachment = resource, isEdit = true, delete = { pat ->
                                memoInputViewModel.deleteResource(pat)
                            })
                        } else {
                            InputImage(attachment = resource, isEdit = true, delete = { pat ->
                                memoInputViewModel.deleteResource(pat)
                            })
                        }
                    }
                }
            }

            // 3. 操作栏：导入图片 → 拍照 → 录音
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PIconButton(imageVector = Icons.Outlined.Image, contentDescription = stringResource(R.string.add_image)) {
                        pickMultipleMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    PIconButton(imageVector = Icons.Outlined.PhotoCamera, contentDescription = stringResource(R.string.take_photo)) {
                        try {
                            val imagesFolder = File(context.cacheDir, "capture_picture").apply { if (!exists()) mkdirs() }
                            val file = File.createTempFile("capture_picture_", ".jpg", imagesFolder)
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
                            photoImageUri = uri
                            takePhoto.launch(uri)
                        } catch (e: ActivityNotFoundException) {
                            toast(e.localizedMessage ?: "Unable to take picture.")
                        }
                    }
                    PIconButton(imageVector = Icons.Outlined.Mic, contentDescription = stringResource(R.string.record_audio)) {
                        recordState.start()
                    }
                }

                // 发送按钮
                PIconButton(
                    imageVector = Icons.Outlined.Send,
                    contentDescription = stringResource(R.string.send),
                    tint = if (text.text.isNotEmpty() || memoInputViewModel.uploadAttachments.isNotEmpty()) SaltTheme.colors.highlight else SaltTheme.colors.subText,
                    onClick = { if (text.text.isNotEmpty() || memoInputViewModel.uploadAttachments.isNotEmpty()) submit() else focusRequester.requestFocus() }
                )
            }
        }
    }
}
