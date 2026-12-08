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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.navigation.NavHostController
import com.google.android.material.color.DynamicColors
import com.ldlywt.note.R
import com.ldlywt.note.component.ItemPopup
import com.ldlywt.note.component.RYScaffold
import com.ldlywt.note.ui.page.LocalMemosState
import com.ldlywt.note.ui.page.router.Screen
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
    onOpenDrawer: () -> Unit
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
            SettingsPreferenceScreen(navController)
        }
    )
}

data class SettingsBean(val title: Int, val imageVector: ImageVector, val onClick: () -> Unit)

@OptIn(UnstableSaltApi::class)
@Composable
fun SettingsPreferenceScreen(navController: NavHostController) {
    val themeModePopupMenuState = rememberPopupState()
    val fontScalePopupMenuState = rememberPopupState()
    val dynamicColor by SettingsPreferences.dynamicColor.collectAsState(false)
    val themeMode by SettingsPreferences.themeMode.collectAsState(SettingsPreferences.ThemeMode.SYSTEM)
    val fontScale by SettingsPreferences.fontScale.collectAsState(100)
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
}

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
