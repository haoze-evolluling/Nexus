package com.haoze.nexus.ui.screen.settings

import android.app.Activity
import android.content.Context
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.BugReport
import androidx.compose.material.icons.twotone.Devices
import androidx.compose.material.icons.twotone.Face
import androidx.compose.material.icons.twotone.GraphicEq
import androidx.compose.material.icons.twotone.Refresh
import androidx.compose.material.icons.twotone.RestartAlt
import androidx.compose.material.icons.twotone.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.core.content.edit
import com.haoze.nexus.R
import com.haoze.nexus.audio.PcTrustRepository
import com.haoze.nexus.audio.SettingsRepository
import com.haoze.nexus.crash.CrashLogManager
import com.haoze.nexus.macro.MacroRepository
import com.haoze.nexus.sound.CustomSoundPackRepository
import com.haoze.nexus.ui.AppLanguageManager
import com.haoze.nexus.ui.compose.BottomBarPreferences
import com.haoze.nexus.ui.compose.RecognitionAvatarRepository
import com.haoze.nexus.ui.compose.ThemeController
import com.haoze.nexus.ui.data.SettingsPrefs
import com.haoze.nexus.ui.design.component.rememberConfirmDialog
import com.haoze.nexus.ui.design.settings.SegmentedColumn
import com.haoze.nexus.ui.design.settings.SettingsBaseWidget
import com.haoze.nexus.ui.design.theme.NexusThemeHolder
import kotlinx.coroutines.launch

/** 数据管理：恢复默认设置与清理本地数据。 */
@Composable
fun DataManagementSettingsPage(
    onBack: () -> Unit,
    bottomPadding: Dp
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val confirmDialog = rememberConfirmDialog(
        onConfirm = {
            val action = pendingAction
            pendingAction = null
            action?.invoke()
        },
        onDismiss = { pendingAction = null }
    )

    fun toast(messageRes: Int) {
        Toast.makeText(context, messageRes, Toast.LENGTH_SHORT).show()
    }

    fun confirm(titleRes: Int, messageRes: Int, confirmRes: Int, action: () -> Unit) {
        pendingAction = action
        confirmDialog.showConfirm(
            title = resources.getString(titleRes),
            content = resources.getString(messageRes),
            confirm = resources.getString(confirmRes)
        )
    }

    fun restoreDefaultSettings() {
        scope.launch {
            runCatching { SettingsRepository(context).resetToDefaults() }
            SettingsPrefs.get(context).edit { clear() }
            context.getSharedPreferences(AppLanguageManager.PREFS_NAME, Context.MODE_PRIVATE)
                .edit { clear() }
            ThemeController.init(context)
            NexusThemeHolder.repository?.loadInto(NexusThemeHolder.config, NexusThemeHolder.cardConfig)
            toast(R.string.toast_settings_reset)
            (context as? Activity)?.recreate()
        }
    }

    SettingsSubScaffold(
        title = stringResource(R.string.settings_section_data),
        onBack = onBack,
        bottomPadding = bottomPadding
    ) {
        item {
            SegmentedColumn(title = stringResource(R.string.settings_section_restore_defaults)) {
                item {
                    SettingsBaseWidget(
                        icon = Icons.TwoTone.RestartAlt,
                        title = stringResource(R.string.settings_restore_default_settings),
                        description = stringResource(R.string.settings_restore_default_settings_desc),
                        isError = true,
                        onClick = {
                            confirm(
                                titleRes = R.string.settings_restore_default_settings,
                                messageRes = R.string.dialog_reset_settings_confirm,
                                confirmRes = R.string.dialog_reset
                            ) { restoreDefaultSettings() }
                        }
                    )
                }
                item {
                    SettingsBaseWidget(
                        icon = Icons.TwoTone.Tune,
                        title = stringResource(R.string.bottom_bar_reset),
                        description = stringResource(R.string.bottom_bar_reset_desc),
                        onClick = {
                            confirm(
                                titleRes = R.string.bottom_bar_reset,
                                messageRes = R.string.dialog_reset_bottom_bar_confirm,
                                confirmRes = R.string.dialog_reset
                            ) {
                                BottomBarPreferences.resetBottomBarDestinations(context)
                                toast(R.string.bottom_bar_reset_toast)
                                (context as? Activity)?.recreate()
                            }
                        }
                    )
                }
                item {
                    SettingsBaseWidget(
                        icon = Icons.TwoTone.Refresh,
                        title = stringResource(R.string.settings_reset_macros),
                        description = stringResource(R.string.settings_reset_macros_desc),
                        isError = true,
                        onClick = {
                            confirm(
                                titleRes = R.string.settings_reset_macros,
                                messageRes = R.string.dialog_reset_macros_confirm,
                                confirmRes = R.string.dialog_reset
                            ) {
                                MacroRepository(context).resetToDefaults()
                                toast(R.string.toast_macros_reset)
                            }
                        }
                    )
                }
            }
        }

        item {
            SegmentedColumn(title = stringResource(R.string.settings_section_clear_data)) {
                item {
                    SettingsBaseWidget(
                        icon = Icons.TwoTone.GraphicEq,
                        title = stringResource(R.string.settings_clear_sound_packs),
                        description = stringResource(R.string.settings_clear_sound_packs_desc),
                        isError = true,
                        onClick = {
                            confirm(
                                titleRes = R.string.settings_clear_sound_packs,
                                messageRes = R.string.dialog_clear_sound_packs_confirm,
                                confirmRes = R.string.dialog_clear
                            ) {
                                CustomSoundPackRepository(context).deleteAllPacks()
                                toast(R.string.toast_sound_packs_cleared)
                            }
                        }
                    )
                }
                item {
                    SettingsBaseWidget(
                        icon = Icons.TwoTone.Devices,
                        title = stringResource(R.string.settings_clear_trusted_pcs),
                        description = stringResource(R.string.settings_clear_trusted_pcs_desc),
                        isError = true,
                        onClick = {
                            confirm(
                                titleRes = R.string.settings_clear_trusted_pcs,
                                messageRes = R.string.dialog_clear_trusted_pcs_confirm,
                                confirmRes = R.string.dialog_clear
                            ) {
                                scope.launch {
                                    runCatching { PcTrustRepository(context).clearAll() }
                                    toast(R.string.toast_trusted_pcs_cleared)
                                }
                            }
                        }
                    )
                }
                item {
                    SettingsBaseWidget(
                        icon = Icons.TwoTone.BugReport,
                        title = stringResource(R.string.settings_clear_crash_logs),
                        description = stringResource(R.string.settings_clear_crash_logs_desc),
                        isError = true,
                        onClick = {
                            confirm(
                                titleRes = R.string.settings_clear_crash_logs,
                                messageRes = R.string.dialog_clear_crash_logs_confirm,
                                confirmRes = R.string.dialog_clear
                            ) {
                                CrashLogManager.clearCrashLogs(context)
                                toast(R.string.toast_crash_logs_cleared)
                            }
                        }
                    )
                }
                item {
                    SettingsBaseWidget(
                        icon = Icons.TwoTone.Face,
                        title = stringResource(R.string.settings_clear_avatar_cache),
                        description = stringResource(R.string.settings_clear_avatar_cache_desc),
                        isError = true,
                        onClick = {
                            confirm(
                                titleRes = R.string.settings_clear_avatar_cache,
                                messageRes = R.string.dialog_clear_avatar_cache_confirm,
                                confirmRes = R.string.dialog_clear
                            ) {
                                RecognitionAvatarRepository.clearCache(context)
                                toast(R.string.toast_avatar_cache_cleared)
                            }
                        }
                    )
                }
            }
        }
    }
}
