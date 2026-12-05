package com.haoze.nexus.ui.design.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haoze.nexus.ui.design.settings.AppBackButton
import com.haoze.nexus.ui.design.theme.LocalCardConfig

/**
 * 统一的页面骨架：透明 Scaffold + BakaSU 风格大标题顶栏 + Swipeable Snackbar。
 *
 * 顶栏使用 `LargeFlexibleTopAppBar` + `AppBackButton` + 12dp 左侧窗口内缩，
 * 容器色为 `surfaceContainer.copy(cardAlpha)`。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NexusPageScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomPadding: Dp = 0.dp,
    // Snackbar 与内容分开控制：部分页面（如音频、遥控）内容需要透到悬浮底栏下方，
    // 但提示必须停在底栏之上，否则会被底栏遮挡。
    snackbarBottomPadding: Dp = bottomPadding,
    snackbarHostState: SnackbarHostState = LocalSnackbarHost.current,
    scrollBehavior: TopAppBarScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(),
    content: @Composable (PaddingValues) -> Unit
) {
    val cardConfig = LocalCardConfig.current
    val topBarColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = cardConfig.cardAlpha)
    // Scaffold 的 contentWindowInsets 不含底部，这里保证 Snackbar 至少避开系统导航栏。
    val navigationBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val effectiveSnackbarBottomPadding = maxOf(snackbarBottomPadding, navigationBarInset)

    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    onBack?.let { AppBackButton(onClick = it) }
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = topBarColor,
                    scrolledContainerColor = topBarColor
                ),
                windowInsets = TopAppBarDefaults.windowInsets.add(WindowInsets(left = 12.dp)),
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = {
            SwipeableSnackbarHost(
                modifier = Modifier.padding(bottom = effectiveSnackbarBottomPadding),
                hostState = snackbarHostState
            )
        },
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        contentWindowInsets = adaptiveScaffoldWindowInsets(includeBottom = false)
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            content(
                PaddingValues(
                    top = innerPadding.calculateTopPadding(),
                    bottom = innerPadding.calculateBottomPadding() + bottomPadding
                )
            )
        }
    }
}
