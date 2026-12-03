package com.haoze.nexus.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Bluetooth
import androidx.compose.material.icons.twotone.Check
import androidx.compose.material.icons.twotone.Keyboard
import androidx.compose.material.icons.twotone.PowerSettingsNew
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haoze.nexus.R
import com.haoze.nexus.macro.Macro
import com.haoze.nexus.ui.design.component.NexusPageScaffold
import com.haoze.nexus.ui.design.settings.LocalSegmentedItemShape
import com.haoze.nexus.ui.design.settings.SegmentedColumn
import com.haoze.nexus.ui.design.settings.SettingsBaseWidget
import com.haoze.nexus.ui.design.theme.LocalCardConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentScreen(
    isConnected: Boolean,
    connectedDeviceName: String?,
    macros: List<Macro>,
    onBack: () -> Unit,
    onCoreCommand: (CoreCommand) -> Unit,
    onMacroClick: (Macro) -> Unit,
    onMacroLongClick: (Macro) -> Unit,
    onAddMacro: () -> Unit,
    showBackIcon: Boolean = true,
    contentBottomPadding: Dp = 0.dp
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    NexusPageScaffold(
        title = stringResource(R.string.home_agent_title),
        onBack = if (showBackIcon) onBack else null,
        bottomPadding = contentBottomPadding,
        scrollBehavior = scrollBehavior
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 16.dp
            )
        ) {
            item {
                SegmentedColumn(title = stringResource(R.string.home_connection_status)) {
                    item {
                        SettingsBaseWidget(
                            icon = Icons.TwoTone.Bluetooth,
                            title = stringResource(R.string.home_connection_status),
                            description = connectionStatusText(isConnected, connectedDeviceName),
                            onClick = {}
                        )
                    }
                }
            }

            item {
                SegmentedColumn(title = stringResource(R.string.home_agent_title)) {
                    item {
                        CoreCommandGrid(onCoreCommand = onCoreCommand)
                    }
                }
            }

            item {
                SegmentedColumn(title = stringResource(R.string.macro_list_title)) {
                    macros.forEach { macro ->
                        item(key = macro.id) {
                            SettingsBaseWidget(
                                icon = Icons.TwoTone.Keyboard,
                                title = macro.label,
                                description = macro.description.ifBlank { macro.command },
                                onClick = { onMacroClick(macro) },
                                onLongClick = if (!macro.isPreset) {
                                    { onMacroLongClick(macro) }
                                } else {
                                    null
                                }
                            )
                        }
                    }
                    item {
                        SettingsBaseWidget(
                            icon = Icons.TwoTone.Check,
                            title = stringResource(R.string.btn_add_macro),
                            description = stringResource(R.string.macro_long_press_hint),
                            onClick = { onAddMacro() }
                        )
                    }
                }
            }
        }
    }
}

private data class CoreCommandSpec(
    val title: String,
    val icon: ImageVector,
    val color: Color,
    val command: CoreCommand
)

@Composable
private fun CoreCommandGrid(onCoreCommand: (CoreCommand) -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val error = MaterialTheme.colorScheme.error
    val commands = listOf(
        CoreCommandSpec(stringResource(R.string.btn_yes), Icons.TwoTone.Check, primary, CoreCommand.YES),
        CoreCommandSpec(stringResource(R.string.btn_yes_to_all), Icons.TwoTone.Check, primary, CoreCommand.YES_TO_ALL),
        CoreCommandSpec(stringResource(R.string.btn_no), Icons.TwoTone.PowerSettingsNew, error, CoreCommand.NO),
        CoreCommandSpec(stringResource(R.string.btn_ctrl_c), Icons.TwoTone.Keyboard, primary, CoreCommand.CTRL_C),
        CoreCommandSpec(stringResource(R.string.btn_backspace), Icons.TwoTone.Keyboard, error, CoreCommand.BACKSPACE),
        CoreCommandSpec(stringResource(R.string.btn_enter), Icons.TwoTone.Keyboard, primary, CoreCommand.ENTER)
    )

    val cardConfig = LocalCardConfig.current
    Surface(
        shape = LocalSegmentedItemShape.current,
        color = MaterialTheme.colorScheme.surfaceBright.copy(alpha = cardConfig.cardAlpha),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            commands.chunked(2).forEachIndexed { rowIndex, rowCommands ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                CoreCommandTile(
                    spec = rowCommands[0],
                    modifier = Modifier.weight(1f),
                    onClick = { onCoreCommand(rowCommands[0].command) }
                )
                if (rowCommands.size == 1) {
                    Spacer(Modifier.weight(1f))
                } else {
                    CoreCommandVerticalDivider()
                    CoreCommandTile(
                        spec = rowCommands[1],
                        modifier = Modifier.weight(1f),
                        onClick = { onCoreCommand(rowCommands[1].command) }
                    )
                }
            }
                if (rowIndex < commands.lastIndex / 2) {
                    HorizontalDivider(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun CoreCommandTile(
    spec: CoreCommandSpec,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = spec.title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = spec.color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = spec.icon,
            contentDescription = null,
            tint = spec.color,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun CoreCommandVerticalDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

@Composable
private fun connectionStatusText(isConnected: Boolean, connectedDeviceName: String?): String {
    return if (isConnected && connectedDeviceName != null) {
        stringResource(
            R.string.device_name_status,
            connectedDeviceName,
            stringResource(R.string.status_connected_label)
        )
    } else {
        stringResource(R.string.status_not_connected)
    }
}
