package com.haoze.nexus.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haoze.nexus.ui.compose.BottomBarDestination
import com.haoze.nexus.ui.compose.FloatingNavigationBar

/** 悬浮底栏容器：底部居中并避开系统导航栏。 */
@Composable
fun MainNavigationBar(
    items: List<BottomBarDestination>,
    selectedPage: Int,
    onSelected: (Int) -> Unit,
    pagerProgress: (() -> Float)? = null,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        FloatingNavigationBar(
            selectedPage = selectedPage.coerceIn(0, items.lastIndex),
            onPageSelected = onSelected,
            items = items,
            pagerProgress = pagerProgress,
            isGlassEnabled = true
        )
    }
}
