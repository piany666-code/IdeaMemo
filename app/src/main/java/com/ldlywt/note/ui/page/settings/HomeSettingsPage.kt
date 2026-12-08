@file:JvmName("SettingsPageKt")

package com.ldlywt.note.ui.page.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastSumBy
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.google.android.material.color.DynamicColors
import com.ldlywt.note.R
import com.ldlywt.note.component.AiTextSettingDialog
import com.ldlywt.note.component.ItemPopup
import com.ldlywt.note.component.RYScaffold
import com.ldlywt.note.ui.page.LocalMemosState
import com.ldlywt.note.ui.page.router.Screen
import com.ldlywt.note.ui.page.summary.summaryRunLabel
import com.ldlywt.note.utils.SettingsPreferences
import com.ldlywt.note.utils.str
import com.ldlywt.note.utils.toYYMMDD
import com.moriafly.salt.ui.Item
import com.moriafly.salt.ui.ItemSwitcher
import com.moriafly.salt.ui.ItemTitle
import com.moriafly.salt.ui.RoundedColumn
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.UnstableSaltApi
import com.moriafly.salt.ui.popup.PopupMenuItem
import com.moriafly.salt.ui.popup.rememberPopupState
import kotlinx.coroutines.launch


@Composable
fun SettingsPage(
    navController: NavHostController,
    onOpenDrawer: () -> Unit,
    aiViewModel: AiSettingsViewModel = hiltViewModel(),
) {
    RYScaffold(
        title = R.string.settings.str,
        navigationIcon = {
            IconButton(onClick = onOpenDrawer) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = "Menu",
                    tint = SaltTheme.colors.text
                )
            }
        },
        content = {
            SettingsPreferenceScreen(navController, aiViewModel)
        }
    )
}

data class SettingsBean(val title: Int, val imageVector: ImageVector, val onClick: () -> Unit)

@OptIn(UnstableSaltApi::class)
@Composable
fun SettingsPreferenceScreen(
    navController: NavHostController,
    aiViewModel: AiSettingsViewModel,
) {
    val themeModePopupMenuState = rememberPopupState()
    val fontScalePopupMenuState = rememberPopupState()
    val dynamicColor by SettingsPreferences.dynamicColor.collectAsState(false)
    val themeMode by SettingsPreferences.themeMode.collectAsState(SettingsPreferences.ThemeMode.SYSTEM)
    val fontScale by SettingsPreferences.fontScale.collectAsState(100)
    val aiApiKey by aiViewModel.apiKey.collectAsState()
    val aiBaseUrl by aiViewModel.baseUrl.collectAsState()
    val aiModel by aiViewModel.model.collectAsState()
    val aiAutoOnOpen by aiViewModel.autoOnOpen.collectAsState()
    val aiPendingCount by aiViewModel.pendingCount.collectAsState()
    val aiPendingReportCount by aiViewModel.pendingReportCount.collectAsState()
    val aiRunState by aiViewModel.runState.collectAsState()
    var editingField by remember { mutableStateOf<AiEditField?>(null) }
    val scope = rememberCoroutineScope()

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = {

            item {
                RoundedColumn {
                    ItemTitle(text = stringResource(R.string.user_interface))
                    if (DynamicColors.isDynamicColorAvailable()) {
                        ItemSwitcher(
                            state = dynamicColor,
                            onChange = { checked ->
                                scope.launch {
                                    SettingsPreferences.changeDynamicColor(checked)
                                }
                            },
                            text = stringResource(R.string.dynamic_color_switcher_text),
                            sub = stringResource(R.string.dynamic_color_switcher_sub),
                            iconPainter = painterResource(id = R.drawable.color),
                            iconPaddingValues = PaddingValues(all = 1.7.dp),
                            iconColor = SaltTheme.colors.text,
                        )
                    }
                    ItemPopup(
                        state = themeModePopupMenuState,
                        iconPainter = painterResource(id = R.drawable.app_theme),
                        iconPaddingValues = PaddingValues(all = 1.8.dp),
                        iconColor = SaltTheme.colors.text,
                        text = stringResource(R.string.theme_mode_switcher_text),
                        selectedItem = stringResource(id = themeMode.resId),
                        popupWidth = 140
                    ) {

                        val options =
                            SettingsPreferences.ThemeMode.entries.map { stringResource(id = it.resId) }
                        val selectedIndex = SettingsPreferences.ThemeMode.entries.indexOf(themeMode)

                        options.forEachIndexed { index, label ->
                            PopupMenuItem(
                                onClick = {
                                    scope.launch {
                                        SettingsPreferences.changeThemeMode(SettingsPreferences.ThemeMode.entries[index])
                                    }
                                    themeModePopupMenuState.dismiss()
                                },
                                selected = selectedIndex == index,
                                text = label,
                                iconColor = SaltTheme.colors.text
                            )
                        }
                    }

                    ItemPopup(
                        state = fontScalePopupMenuState,
                        iconPainter = rememberVectorPainter(Icons.Outlined.FormatSize),
                        iconColor = SaltTheme.colors.text,
                        text = stringResource(R.string.font_scale),
                        selectedItem = fontScaleLabel(fontScale),
                        popupWidth = 160
                    ) {
                        SettingsPreferences.fontScaleOptions.forEach { option ->
                            PopupMenuItem(
                                onClick = {
                                    scope.launch {
                                        SettingsPreferences.changeFontScale(option)
                                    }
                                    fontScalePopupMenuState.dismiss()
                                },
                                selected = fontScale == option,
                                text = fontScaleLabel(option),
                                iconColor = SaltTheme.colors.text
                            )
                        }
                    }
                }
            }

            item {
                RoundedColumn {
                    ItemTitle(text = stringResource(R.string.ai_settings))
                    Item(
                        onClick = { editingField = AiEditField.KEY },
                        text = R.string.ai_api_key.str,
                        sub = if (aiApiKey.isBlank()) {
                            R.string.ai_api_key_not_set.str
                        } else {
                            "••••${aiApiKey.takeLast(4)}"
                        },
                        iconPainter = rememberVectorPainter(Icons.Outlined.Key),
                    )
                    Item(
                        onClick = { editingField = AiEditField.BASE_URL },
                        text = R.string.ai_base_url.str,
                        sub = aiBaseUrl,
                        iconPainter = rememberVectorPainter(Icons.Outlined.Link),
                    )
                    Item(
                        onClick = { editingField = AiEditField.MODEL },
                        text = R.string.ai_model.str,
                        sub = aiModel,
                        iconPainter = rememberVectorPainter(Icons.Outlined.SmartToy),
                    )
                    ItemSwitcher(
                        state = aiAutoOnOpen,
                        onChange = { aiViewModel.setAutoOnOpen(it) },
                        text = stringResource(R.string.ai_auto_on_open),
                        sub = stringResource(R.string.ai_auto_on_open_sub),
                        iconPainter = rememberVectorPainter(Icons.Outlined.AutoAwesome),
                        iconPaddingValues = PaddingValues(all = 2.dp),
                        iconColor = SaltTheme.colors.text,
                    )
                    Item(
                        onClick = {
                            if (aiApiKey.isBlank()) {
                                editingField = AiEditField.KEY
                            } else {
                                aiViewModel.summarizeNow()
                            }
                        },
                        text = R.string.ai_summarize_now.str,
                        sub = summaryRunLabel(aiPendingCount, aiRunState, aiPendingReportCount),
                        iconPainter = rememberVectorPainter(Icons.Outlined.PlayArrow),
                    )
                    Item(
                        onClick = { navController.navigate(Screen.SummaryList) },
                        text = R.string.ai_open_summary.str,
                        sub = when {
                            aiPendingCount > 0 && aiPendingReportCount > 0 ->
                                stringResource(R.string.ai_pending_all, aiPendingCount, aiPendingReportCount)

                            aiPendingCount > 0 -> stringResource(R.string.ai_pending_days, aiPendingCount)
                            aiPendingReportCount > 0 ->
                                stringResource(R.string.ai_pending_reports, aiPendingReportCount)

                            else -> stringResource(R.string.ai_all_done)
                        },
                        iconPainter = rememberVectorPainter(Icons.Outlined.Article),
                    )
                }
            }

            item {
                RoundedColumn {
                    ItemTitle(text = stringResource(R.string.safe))
                    Item(
                        onClick = {
                            navController.navigate(Screen.DataManager)
                        },
                        text = R.string.local_data_manager.str,
                        iconPainter = rememberVectorPainter(ImageVector.vectorResource(R.drawable.ic_database))
                    )

                    Item(
                        onClick = {
                            navController.navigate(Screen.RecycleBin)
                        },
                        text = R.string.recycle_bin.str,
                        iconPainter = rememberVectorPainter(Icons.Outlined.DeleteOutline)
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(120.dp))
            }
        })

    when (editingField) {
        AiEditField.KEY -> AiTextSettingDialog(
            title = stringResource(R.string.ai_api_key),
            initialValue = aiApiKey,
            isPassword = true,
            onDismissRequest = { editingField = null },
            onSave = aiViewModel::saveApiKey,
        )

        AiEditField.BASE_URL -> AiTextSettingDialog(
            title = stringResource(R.string.ai_base_url),
            initialValue = aiBaseUrl,
            onDismissRequest = { editingField = null },
            onSave = aiViewModel::saveBaseUrl,
        )

        AiEditField.MODEL -> AiTextSettingDialog(
            title = stringResource(R.string.ai_model),
            initialValue = aiModel,
            onDismissRequest = { editingField = null },
            onSave = aiViewModel::saveModel,
        )

        null -> Unit
    }
}

private enum class AiEditField { KEY, BASE_URL, MODEL }

@Composable
private fun fontScaleLabel(percent: Int): String = when (percent) {
    85 -> stringResource(R.string.font_scale_small)
    115 -> stringResource(R.string.font_scale_large)
    130 -> stringResource(R.string.font_scale_extra_large)
    else -> stringResource(R.string.font_scale_standard)
}

@Composable
fun SettingsHeadLayout() {
    val noteState = LocalMemosState.current
    val memos = noteState.notes
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .background(SaltTheme.colors.subBackground, RoundedCornerShape(16.dp))
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val daysCount = memos.map { it.note.createTime.toYYMMDD() }.toSet().size
        val notesCount = memos.size
        val charactersCount = memos.fastSumBy { it.note.content.length }
        val mediaCount = memos.fastSumBy { it.note.attachments.size }

        StatItem(R.string.dyas.str, daysCount.toString(), Modifier.weight(1f))
        StatItem(R.string.all_note.str, notesCount.toString(), Modifier.weight(1f))
        StatItem(R.string.characters.str, charactersCount.toString(), Modifier.weight(1f))
        StatItem(R.string.picture.str, mediaCount.toString(), Modifier.weight(1f))
    }
}

@Composable
private fun StatItem(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = SaltTheme.textStyles.sub.copy(
                fontSize = 12.sp,
                color = SaltTheme.colors.subText,
                fontWeight = FontWeight.Normal
            )
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = SaltTheme.textStyles.main.copy(
                fontSize = 18.sp,
                color = SaltTheme.colors.text,
                fontWeight = FontWeight.Bold
            )
        )
    }
}
