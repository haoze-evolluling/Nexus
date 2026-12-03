package com.haoze.nexus.ui.screen.settings

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Add
import androidx.compose.material.icons.twotone.ArrowDownward
import androidx.compose.material.icons.twotone.ArrowUpward
import androidx.compose.material.icons.twotone.Delete
import androidx.compose.material.icons.twotone.Tune
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haoze.nexus.R
import com.haoze.nexus.ui.compose.BottomBarDestination
import com.haoze.nexus.ui.compose.BottomBarPreferences
import com.haoze.nexus.ui.design.component.NexusPageScaffold
import com.haoze.nexus.ui.design.settings.SegmentedColumn
import com.haoze.nexus.ui.design.settings.SettingsBaseWidget

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BottomBarSettingsPage(
    onBack: () -> Unit,
    bottomPadding: Dp
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var selected by remember {
        mutableStateOf(BottomBarPreferences.getBottomBarDestinations(context))
    }

    fun persist(updated: List<BottomBarDestination>) {
        selected = updated
        BottomBarPreferences.setBottomBarDestinations(context, updated)
        (context as? Activity)?.recreate()
    }

    NexusPageScaffold(
        title = stringResource(R.string.bottom_bar_customization),
        onBack = onBack,
        bottomPadding = bottomPadding,
        scrollBehavior = scrollBehavior
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 16.dp
            )
        ) {
            item {
                SegmentedColumn(title = stringResource(R.string.bottom_bar_selected_title)) {
                    selected.forEachIndexed { index, destination ->
                        item(key = destination.id) {
                            SettingsBaseWidget(
                                icon = destination.icon,
                                title = stringResource(destination.titleRes),
                                description = stringResource(destination.descriptionRes),
                                trailingContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                if (index > 0) {
                                                    val updated = selected.toMutableList()
                                                    val item = updated.removeAt(index)
                                                    updated.add(index - 1, item)
                                                    persist(updated)
                                                }
                                            },
                                            enabled = index > 0
                                        ) {
                                            Icon(
                                                Icons.TwoTone.ArrowUpward,
                                                contentDescription = stringResource(R.string.bottom_bar_move_up)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (index < selected.lastIndex) {
                                                    val updated = selected.toMutableList()
                                                    val item = updated.removeAt(index)
                                                    updated.add(index + 1, item)
                                                    persist(updated)
                                                }
                                            },
                                            enabled = index < selected.lastIndex
                                        ) {
                                            Icon(
                                                Icons.TwoTone.ArrowDownward,
                                                contentDescription = stringResource(R.string.bottom_bar_move_down)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (selected.size <= BottomBarDestination.MIN_COUNT) {
                                                    Toast.makeText(
                                                        context,
                                                        R.string.bottom_bar_min_toast,
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                } else {
                                                    persist(selected.filterNot { it == destination })
                                                }
                                            }
                                        ) {
                                            Icon(
                                                Icons.TwoTone.Delete,
                                                contentDescription = stringResource(R.string.bottom_bar_remove)
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }

            item {
                val available = BottomBarDestination.entries.filterNot { it in selected }
                if (available.isNotEmpty()) {
                    SegmentedColumn(title = stringResource(R.string.bottom_bar_available_title)) {
                        available.forEach { destination ->
                            item(key = "available_${destination.id}") {
                                SettingsBaseWidget(
                                    icon = destination.icon,
                                    title = stringResource(destination.titleRes),
                                    description = stringResource(destination.descriptionRes),
                                    trailingContent = {
                                        IconButton(
                                            onClick = {
                                                if (selected.size >= BottomBarDestination.MAX_COUNT) {
                                                    Toast.makeText(
                                                        context,
                                                        R.string.bottom_bar_max_toast,
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                } else {
                                                    persist(selected + destination)
                                                }
                                            }
                                        ) {
                                            Icon(
                                                Icons.TwoTone.Add,
                                                contentDescription = stringResource(R.string.bottom_bar_add)
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item {
                SegmentedColumn(title = stringResource(R.string.settings_group_actions)) {
                    item {
                        SettingsBaseWidget(
                            icon = Icons.TwoTone.Tune,
                            title = stringResource(R.string.bottom_bar_reset),
                            description = stringResource(R.string.bottom_bar_reset_desc),
                            onClick = {
                                BottomBarPreferences.resetBottomBarDestinations(context)
                                (context as? Activity)?.recreate()
                            }
                        )
                    }
                }
            }
        }
    }
}
