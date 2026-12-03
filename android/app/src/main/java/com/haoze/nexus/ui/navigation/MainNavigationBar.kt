package com.haoze.nexus.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FlexibleBottomAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoze.nexus.ui.component.FloatingBottomBar
import com.haoze.nexus.ui.component.FloatingBottomBarItem
import com.haoze.nexus.ui.compose.BottomBarDestination
import com.haoze.nexus.ui.design.component.LocalBlurState
import com.haoze.nexus.ui.design.component.LocalHandlePageChange
import com.haoze.nexus.ui.design.component.LocalPagerState
import com.haoze.nexus.ui.design.component.LocalSelectedPage
import com.haoze.nexus.ui.design.theme.LocalCardConfig
import com.haoze.nexus.ui.design.theme.LocalThemeConfig
import com.haoze.nexus.ui.design.theme.NexusBottomBarStyle

/**
 * 底部导航容器，复用参考项目的 BakaSU 风格实现：
 * 悬浮胶囊（[FloatingBottomBar]）或 Material3 Expressive 标准底栏。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainNavigationBar(
    destinations: List<BottomBarDestination>,
    modifier: Modifier = Modifier,
    isBottomBar: Boolean = true,
) {
    if (destinations.isEmpty()) return

    val themeConfig = LocalThemeConfig.current
    val cardConfig = LocalCardConfig.current
    val page = LocalSelectedPage.current
    val pagerState = LocalPagerState.current
    val targetPage = pagerState?.targetPage ?: page
    val handlePageChange = LocalHandlePageChange.current

    if (isBottomBar && themeConfig.bottomBarStyle == NexusBottomBarStyle.FLOATING) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal),
                )
                .padding(
                    bottom = 12.dp + WindowInsets.navigationBars.asPaddingValues()
                        .calculateBottomPadding(),
                ),
            contentAlignment = Alignment.Center,
        ) {
            FloatingBottomBar(
                selectedIndex = targetPage,
                onSelected = { handlePageChange(it) },
                tabsCount = destinations.size,
                isBlurEnabled = LocalBlurState.current != null,
            ) { activateTab ->
                destinations.forEachIndexed { index, destination ->
                    FloatingBottomBarItem(
                        selected = index == targetPage,
                        onClick = { activateTab(index) },
                        modifier = Modifier.defaultMinSize(minWidth = 76.dp),
                    ) {
                        val contentColor = LocalContentColor.current
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = stringResource(destination.tabLabelRes),
                            tint = contentColor,
                        )
                        Text(
                            text = stringResource(destination.tabLabelRes),
                            color = contentColor,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Visible,
                        )
                    }
                }
            }
        }
    } else if (isBottomBar) {
        FlexibleBottomAppBar(
            modifier = modifier.windowInsetsPadding(
                WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal),
            ),
            containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(
                alpha = cardConfig.cardAlpha
            ),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            destinations.forEachIndexed { index, destination ->
                BottomBarNavigationItem(
                    isSelected = index == page,
                    destination = destination,
                    onClick = { handlePageChange(index) },
                )
            }
        }
    }
}

@Composable
private fun RowScope.BottomBarNavigationItem(
    isSelected: Boolean,
    destination: BottomBarDestination,
    onClick: () -> Unit,
) {
    NavigationBarItem(
        selected = isSelected,
        onClick = onClick,
        icon = {
            Icon(
                imageVector = destination.icon,
                contentDescription = stringResource(destination.tabLabelRes),
            )
        },
        label = {
            Text(
                text = stringResource(destination.tabLabelRes),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
            )
        },
        alwaysShowLabel = false,
    )
}
