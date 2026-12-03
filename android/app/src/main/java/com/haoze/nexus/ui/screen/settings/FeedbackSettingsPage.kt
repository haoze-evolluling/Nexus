package com.haoze.nexus.ui.screen.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Delete
import androidx.compose.material.icons.twotone.GraphicEq
import androidx.compose.material.icons.twotone.Keyboard
import androidx.compose.material.icons.twotone.SportsEsports
import androidx.compose.material.icons.twotone.TouchApp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.haoze.nexus.R
import com.haoze.nexus.sound.CustomSoundPackRepository
import com.haoze.nexus.sound.SoundPackImportResult
import com.haoze.nexus.ui.data.rememberBooleanPref
import com.haoze.nexus.ui.data.writeBooleanPref
import com.haoze.nexus.ui.design.component.rememberConfirmDialog
import com.haoze.nexus.ui.design.settings.SegmentedColumn
import com.haoze.nexus.ui.design.settings.SettingsBaseWidget
import com.haoze.nexus.ui.design.settings.SettingsChooseWidget
import com.haoze.nexus.ui.design.settings.SettingsSwitchWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FeedbackSettingsPage(onBack: () -> Unit, bottomPadding: Dp) {
    val context = LocalContext.current
    val haptic = rememberBooleanPref("haptic_feedback", true)
    val sound = rememberBooleanPref("key_sound_enabled", true)
    val vibration = rememberBooleanPref("gamepad_vibration_enabled", true)
    val soundPackRepository = remember { CustomSoundPackRepository(context) }
    val scope = rememberCoroutineScope()
    var soundPacks by remember { mutableStateOf(soundPackRepository.listPacks()) }
    var selectedPackId by remember { mutableStateOf(soundPackRepository.selectedPackId()) }
    val selectedPack = soundPacks.firstOrNull { it.id == selectedPackId }

    val importSoundPack = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use {
                        soundPackRepository.importZip(it)
                    } ?: SoundPackImportResult.Failure("无法读取所选文件")
                }.getOrElse {
                    SoundPackImportResult.Failure(it.message ?: "无法读取所选文件")
                }
            }
            when (result) {
                is SoundPackImportResult.Success -> {
                    soundPacks = withContext(Dispatchers.IO) { soundPackRepository.listPacks() }
                    selectedPackId = result.pack.id
                    Toast.makeText(
                        context,
                        context.getString(R.string.sound_pack_import_success, result.pack.name),
                        Toast.LENGTH_SHORT
                    ).show()
                }

                is SoundPackImportResult.Duplicate -> {
                    soundPacks = withContext(Dispatchers.IO) { soundPackRepository.listPacks() }
                    selectedPackId = result.pack.id
                    Toast.makeText(
                        context,
                        context.getString(R.string.sound_pack_import_duplicate, result.pack.name),
                        Toast.LENGTH_SHORT
                    ).show()
                }

                is SoundPackImportResult.Failure -> Toast.makeText(
                    context,
                    context.getString(R.string.sound_pack_import_failed, result.message),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val deleteSoundPack = rememberConfirmDialog(onConfirm = {
        selectedPack?.let { pack ->
            scope.launch {
                val deleted = withContext(Dispatchers.IO) { soundPackRepository.deletePack(pack.id) }
                if (deleted) {
                    soundPacks = withContext(Dispatchers.IO) { soundPackRepository.listPacks() }
                    selectedPackId = soundPackRepository.selectedPackId()
                }
            }
        }
    })

    SettingsSubScaffold(
        title = stringResource(R.string.settings_section_feedback),
        onBack = onBack,
        bottomPadding = bottomPadding
    ) {
        item {
            SegmentedColumn(title = stringResource(R.string.settings_group_feedback)) {
                item {
                    SettingsSwitchWidget(
                        icon = Icons.TwoTone.TouchApp,
                        title = stringResource(R.string.settings_haptic_feedback),
                        description = stringResource(R.string.settings_haptic_feedback_subtitle),
                        checked = haptic.value,
                        onCheckedChange = {
                            haptic.value = it
                            writeBooleanPref(context, "haptic_feedback", it)
                        }
                    )
                }
                item {
                    SettingsSwitchWidget(
                        icon = Icons.TwoTone.Keyboard,
                        title = stringResource(R.string.settings_key_sound),
                        description = stringResource(R.string.settings_key_sound_subtitle),
                        checked = sound.value,
                        onCheckedChange = {
                            sound.value = it
                            writeBooleanPref(context, "key_sound_enabled", it)
                        }
                    )
                }
                item {
                    SettingsSwitchWidget(
                        icon = Icons.TwoTone.SportsEsports,
                        title = stringResource(R.string.settings_gamepad_vibration),
                        description = stringResource(R.string.settings_gamepad_vibration_subtitle),
                        checked = vibration.value,
                        onCheckedChange = {
                            vibration.value = it
                            writeBooleanPref(context, "gamepad_vibration_enabled", it)
                        }
                    )
                }
            }
        }
        item {
            SegmentedColumn(title = stringResource(R.string.settings_group_sound_pack)) {
                item {
                    SettingsChooseWidget(
                        icon = Icons.TwoTone.GraphicEq,
                        title = stringResource(R.string.settings_sound_pack),
                        description = stringResource(R.string.settings_sound_pack_subtitle),
                        items = listOf(
                            stringResource(R.string.settings_sound_pack_builtin)
                        ) + soundPacks.map { it.name },
                        selectedIndex = selectedPack?.let { pack ->
                            soundPacks.indexOf(pack) + 1
                        } ?: 0,
                        onSelectedIndexChange = { index ->
                            if (index == 0) {
                                soundPackRepository.select(null)
                                selectedPackId = null
                            } else {
                                soundPacks.getOrNull(index - 1)?.let { pack ->
                                    soundPackRepository.select(pack.id)
                                    selectedPackId = pack.id
                                }
                            }
                        }
                    )
                }
                item {
                    SettingsBaseWidget(
                        icon = Icons.TwoTone.GraphicEq,
                        title = stringResource(R.string.settings_sound_pack_import),
                        description = stringResource(R.string.settings_sound_pack_import_desc),
                        onClick = {
                            importSoundPack.launch(
                                arrayOf("application/zip", "application/octet-stream")
                            )
                        }
                    )
                }
                selectedPack?.let { pack ->
                    item {
                        SettingsBaseWidget(
                            icon = Icons.TwoTone.Delete,
                            title = stringResource(R.string.settings_sound_pack_delete),
                            description = pack.name,
                            isError = true,
                            onClick = {
                                deleteSoundPack.showConfirm(
                                    title = context.getString(R.string.sound_pack_delete_title),
                                    content = context.getString(
                                        R.string.sound_pack_delete_confirm,
                                        pack.name
                                    ),
                                    confirm = context.getString(R.string.dialog_reset)
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
