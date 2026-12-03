package com.haoze.nexus.ui.design.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity

/** 点击后在触摸位置展开下拉菜单。 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsDropdownWidget(
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    title: String,
    description: String? = null,
    iconPlaceholder: Boolean = true,
    enabled: Boolean = true,
    renderOnBackground: Boolean = true,
    isError: Boolean = false,
    choice: Int,
    data: List<String>,
    leadingContent: (@Composable () -> Unit)? = null,
    onChoiceChange: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var touchPoint by remember { mutableStateOf(Offset.Zero) }

    val (offsetX, offsetY) = with(LocalDensity.current) {
        touchPoint.x.toDp() to touchPoint.y.toDp()
    }

    Box {
        SettingsBaseWidget(
            modifier = modifier,
            icon = icon,
            title = title,
            description = description,
            enabled = enabled,
            isOnBackground = renderOnBackground,
            isError = isError,
            onClick = { offset ->
                touchPoint = offset
                expanded = !expanded
            },
            leadingContent = leadingContent,
            iconPlaceholder = iconPlaceholder,
        ) {}

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(offsetX, offsetY)
        ) {
            DropdownMenuPopup(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                DropdownMenuGroup(shapes = MenuDefaults.groupShapes()) {
                    data.forEachIndexed { index, item ->
                        SelectableDropdownMenuItem(
                            selected = index == choice,
                            onClick = {
                                onChoiceChange(index)
                                expanded = false
                            },
                            text = { Text(text = item) },
                            shapes = MenuDefaults.itemShape(index = index, count = data.size),
                        )
                    }
                }
            }
        }
    }
}
