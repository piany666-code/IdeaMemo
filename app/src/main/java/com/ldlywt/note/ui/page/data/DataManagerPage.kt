package com.ldlywt.note.ui.page.data

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavHostController
import com.ldlywt.note.R
import com.ldlywt.note.component.LoadingComponent
import com.ldlywt.note.component.RYDialog
import com.ldlywt.note.ui.page.LocalMemosState
import com.ldlywt.note.ui.page.router.debouncedPopBackStack
import com.ldlywt.note.ui.page.settings.SettingsBean
import com.ldlywt.note.utils.BackUp
import com.ldlywt.note.utils.ExportHtmlContract
import com.ldlywt.note.utils.ExportMarkDownContract
import com.ldlywt.note.utils.ExportTextContract
import com.ldlywt.note.utils.ExportUriMemory
import com.ldlywt.note.utils.ImportHtmlZipContract
import com.ldlywt.note.utils.ImportTextContract
import com.ldlywt.note.utils.lunchIo
import com.ldlywt.note.utils.lunchMain
import com.ldlywt.note.utils.str
import com.ldlywt.note.utils.toast
import com.moriafly.salt.ui.Item
import com.moriafly.salt.ui.RoundedColumn
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text as SaltText
import com.moriafly.salt.ui.TextButton as SaltTextButton
import com.moriafly.salt.ui.TitleBar
import com.moriafly.salt.ui.UnstableSaltApi
import com.moriafly.salt.ui.dialog.BasicDialog
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

@OptIn(UnstableSaltApi::class)
@Composable
fun DataManagerPage(
    navController: NavHostController
) {
    val noteState = LocalMemosState.current
    var isLoading by remember { mutableStateOf(false) }
    var isSuccess by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val exportTxtLauncher = rememberLauncherForActivityResult(ExportTextContract) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        ExportUriMemory.remember(context, uri)
        lunchMain {
            withContext(Dispatchers.IO) {
                BackUp.exportTXTFile(list = noteState.notes, uri)
            }
        }
    }

    val exportHtmlLauncher = rememberLauncherForActivityResult(ExportHtmlContract) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        ExportUriMemory.remember(context, uri)
        lunchMain {
            isLoading = true
            withContext(Dispatchers.IO) {
                BackUp.exportHtmlZip(list = noteState.notes, uri)
            }
            isLoading = false
            isSuccess = true
        }
    }

    val exportMarkDownLauncher =
        rememberLauncherForActivityResult(ExportMarkDownContract("IdeaMemo")) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            ExportUriMemory.remember(context, uri)
            lunchIo {
                BackUp.exportMarkDownFile(list = noteState.notes, uri)
                toast(R.string.excute_success.str)
            }
        }

    val importHtmlZipLauncher = rememberLauncherForActivityResult(ImportHtmlZipContract) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        lunchMain {
            isLoading = true
            val result = BackUp.importFromHtmlZip(context, uri)
            isLoading = false
            result.onSuccess { count ->
                isSuccess = true
                Toast.makeText(
                    context,
                    context.getString(R.string.import_success_count, count),
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure { e ->
                isSuccess = false
                Toast.makeText(
                    context,
                    context.getString(R.string.import_failed, e.message ?: ""),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val importTextLauncher = rememberLauncherForActivityResult(ImportTextContract) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        lunchMain {
            isLoading = true
            val result = BackUp.importFromMarkdownOrText(context, uri)
            isLoading = false
            result.onSuccess { count ->
                isSuccess = true
                Toast.makeText(
                    context,
                    context.getString(R.string.import_success_count, count),
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure { e ->
                isSuccess = false
                Toast.makeText(
                    context,
                    context.getString(R.string.import_failed, e.message ?: ""),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val localDataList = listOf(
        SettingsBean(R.string.txt_export, Icons.Outlined.TextFields) {
            exportTxtLauncher.launch(null)
        },
        SettingsBean(R.string.mk_export, Icons.Outlined.FormatColorText) {
            exportMarkDownLauncher.launch(null)
        },
        SettingsBean(R.string.html_export, Icons.Outlined.FileDownload) {
            exportHtmlLauncher.launch(null)
        },
        SettingsBean(R.string.html_import, Icons.Outlined.FileUpload) {
            importHtmlZipLauncher.launch(null)
        },
        SettingsBean(R.string.import_markdown_txt, Icons.Outlined.FileUpload) {
            importTextLauncher.launch(null)
        },
        SettingsBean(R.string.data_help_title, Icons.Outlined.Info) {
            showHelpDialog = true
        },
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(color = SaltTheme.colors.background)
    ) {

        Spacer(modifier = Modifier.height(30.dp))

        TitleBar(
            onBack = {
                navController.debouncedPopBackStack()
            },
            text = R.string.local_data_manager.str
        )
        RoundedColumn {
            localDataList.forEachIndexed { index, it ->
                Item(
                    onClick = {
                        it.onClick()
                    },
                    text = it.title.str,
                )
            }
        }
    }

    LoadingComponent(isLoading = isLoading, isSuccess = isSuccess) {
        isSuccess = false
    }

    if (showHelpDialog) {
        RYDialog(
            visible = true,
            properties = DialogProperties(),
            title = {
                SaltText(
                    text = stringResource(R.string.data_help_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = SaltTheme.colors.text
                )
            },
            text = {
                SaltText(
                    text = stringResource(R.string.data_help_message),
                    style = SaltTheme.textStyles.paragraph,
                    color = SaltTheme.colors.subText
                )
            },
            confirmButton = {
                SaltTextButton(
                    onClick = { showHelpDialog = false },
                    modifier = Modifier.fillMaxWidth(),
                    text = stringResource(R.string.confirm)
                )
            },
        )
    }
}
