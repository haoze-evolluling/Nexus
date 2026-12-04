package com.haoze.nexus.ui.screen.device

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.twotone.Bluetooth
import androidx.compose.material.icons.twotone.Warning
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haoze.nexus.R
import com.haoze.nexus.ui.design.component.NexusPageScaffold
import com.haoze.nexus.ui.design.component.WarningCard
import com.haoze.nexus.ui.design.settings.SegmentedColumn
import com.haoze.nexus.ui.design.settings.SettingsBaseWidget
import kotlinx.coroutines.delay

/**
 * 设备列表页：沿用 BakaSU 设计体系的分段卡片与大标题顶栏，
 * 取代旧版弹窗，承载已配对设备的选择、连接与断开。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DeviceListPage(
    devices: List<BluetoothDevice>,
    permissionDenied: Boolean,
    connectingAddress: String?,
    connectedAddress: String?,
    lastConnectedAddress: String?,
    onBack: () -> Unit,
    onDeviceSelected: (BluetoothDevice) -> Unit,
    onDisconnect: () -> Unit,
    onConnectionTimeout: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    LaunchedEffect(connectingAddress) {
        if (connectingAddress != null) {
            // 服务端会先完成有界重试并回报失败；这里只保留一个兜底超时。
            delay(30_000L)
            onConnectionTimeout()
        }
    }

    NexusPageScaffold(
        title = stringResource(R.string.device_list_title),
        onBack = onBack,
        bottomPadding = bottomPadding,
        scrollBehavior = scrollBehavior
    ) { padding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 16.dp
            )
        ) {
            item {
                Text(
                    text = stringResource(R.string.device_list_subtitle),
                    modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when {
                permissionDenied -> item {
                    WarningCard(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        message = stringResource(R.string.device_list_permission_denied),
                        icon = {
                            Icon(
                                imageVector = Icons.TwoTone.Warning,
                                contentDescription = null
                            )
                        }
                    )
                }

                devices.isEmpty() -> item {
                    SegmentedColumn {
                        item {
                            SettingsBaseWidget(
                                icon = Icons.TwoTone.Bluetooth,
                                title = null,
                                foreContent = {
                                    Text(
                                        text = stringResource(R.string.device_no_paired),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            )
                        }
                    }
                }

                else -> item {
                    SegmentedColumn(title = stringResource(R.string.device_list_group_paired)) {
                        devices.forEach { device ->
                            item(key = device.address) {
                                DeviceRow(
                                    device = device,
                                    connectingAddress = connectingAddress,
                                    connectedAddress = connectedAddress,
                                    lastConnectedAddress = lastConnectedAddress,
                                    onDeviceSelected = onDeviceSelected,
                                    onDisconnect = onDisconnect
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("MissingPermission") // 设备列表仅在蓝牙连接权限授予后展示。
@Composable
private fun DeviceRow(
    device: BluetoothDevice,
    connectingAddress: String?,
    connectedAddress: String?,
    lastConnectedAddress: String?,
    onDeviceSelected: (BluetoothDevice) -> Unit,
    onDisconnect: () -> Unit
) {
    val isConnecting = device.address == connectingAddress
    val isConnected = device.address == connectedAddress
    val isLastConnected = device.address == lastConnectedAddress
    val canSelect = !isConnected && connectingAddress == null
    val status = when {
        isConnecting -> stringResource(R.string.device_connecting)
        isConnected -> stringResource(R.string.status_connected_label)
        isLastConnected -> stringResource(R.string.device_last_connected)
        else -> null
    }
    val onRowClick: ((Offset) -> Unit)? =
        if (canSelect) ({ onDeviceSelected(device) }) else null

    SettingsBaseWidget(
        icon = Icons.TwoTone.Bluetooth,
        title = device.name ?: stringResource(R.string.status_unknown_device),
        description = device.address,
        enabled = canSelect || isConnected,
        onClick = onRowClick,
        foreContent = {
            status?.let {
                StatusBadge(
                    text = it,
                    containerColor = when {
                        isConnecting -> MaterialTheme.colorScheme.tertiaryContainer
                        isConnected -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = when {
                        isConnecting -> MaterialTheme.colorScheme.onTertiaryContainer
                        isConnected -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSecondaryContainer
                    }
                )
            }
        },
        descriptionColumnContent = {
            if (isConnecting) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        },
        trailingContent = {
            when {
                isConnected -> TextButton(onClick = onDisconnect) {
                    Text(
                        text = stringResource(R.string.btn_disconnect),
                        color = MaterialTheme.colorScheme.error
                    )
                }

                !isConnecting -> Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

@Composable
private fun StatusBadge(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Text(
        text = text,
        modifier = Modifier
            .padding(start = 8.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        color = contentColor
    )
}
