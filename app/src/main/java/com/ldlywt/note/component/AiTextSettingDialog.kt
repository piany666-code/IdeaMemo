package com.ldlywt.note.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ldlywt.note.R
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import com.moriafly.salt.ui.TextButton

/** 编辑单个 AI 设置项的通用弹窗（API Key / 服务地址 / 模型名）。 */
@Composable
fun AiTextSettingDialog(
    title: String,
    initialValue: String,
    isPassword: Boolean = false,
    onDismissRequest: () -> Unit,
    onSave: (String) -> Unit,
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }
    RYDialog(
        visible = true,
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = SaltTheme.colors.text,
            )
        },
        text = {
            RYOutlineTextField(
                value = value,
                label = title,
                isPassword = isPassword,
                onValueChange = { value = it },
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(value)
                    onDismissRequest()
                },
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(R.string.ok),
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismissRequest,
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(R.string.cancel),
                textColor = SaltTheme.colors.subText,
                backgroundColor = SaltTheme.colors.subBackground,
            )
        },
    )
}
