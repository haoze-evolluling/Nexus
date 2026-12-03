package com.haoze.nexus.ui.screen.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Translate
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.haoze.nexus.R
import com.haoze.nexus.ui.AppLanguageManager
import com.haoze.nexus.ui.AppLanguageMode
import com.haoze.nexus.ui.design.settings.SegmentedColumn
import com.haoze.nexus.ui.design.settings.SettingsChooseWidget

/** 语言：应用界面显示语言。 */
@Composable
fun LanguageSettingsPage(onBack: () -> Unit, bottomPadding: Dp) {
    val context = LocalContext.current
    val mode = AppLanguageManager.getMode(context)

    SettingsSubScaffold(
        title = stringResource(R.string.language_settings),
        onBack = onBack,
        bottomPadding = bottomPadding
    ) {
        item {
            SegmentedColumn(title = stringResource(R.string.language_settings)) {
                item {
                    SettingsChooseWidget(
                        icon = Icons.TwoTone.Translate,
                        title = stringResource(R.string.language_settings),
                        description = stringResource(R.string.language_settings_summary),
                        items = listOf(
                            stringResource(R.string.language_follow_system),
                            stringResource(R.string.language_chinese),
                            stringResource(R.string.language_english)
                        ),
                        selectedIndex = when (mode) {
                            AppLanguageMode.SYSTEM -> 0
                            AppLanguageMode.CHINESE -> 1
                            AppLanguageMode.ENGLISH -> 2
                        },
                        onSelectedIndexChange = { index ->
                            val selected = when (index) {
                                1 -> AppLanguageMode.CHINESE
                                2 -> AppLanguageMode.ENGLISH
                                else -> AppLanguageMode.SYSTEM
                            }
                            AppLanguageManager.setMode(context, selected)
                            (context as? android.app.Activity)?.recreate()
                        }
                    )
                }
            }
        }
    }
}
