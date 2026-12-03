package com.haoze.nexus.ui.design.component

import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf

/** 全局 Snackbar 宿主，由各页面在 Scaffold 层提供。 */
val LocalSnackbarHost = compositionLocalOf { SnackbarHostState() }

/** 主壳层的 Pager 状态。 */
val LocalPagerState = staticCompositionLocalOf<PagerState?> { null }

/** 当前页面索引。 */
val LocalPagerPage = staticCompositionLocalOf<Int?> { null }

/** 当前选中的底栏索引。 */
val LocalSelectedPage = staticCompositionLocalOf { 0 }

/** 切换底栏页面。 */
val LocalHandlePageChange = staticCompositionLocalOf<(Int) -> Unit> { {} }

/** 是否竖屏（用于底栏/侧栏切换）。 */
val LocalPortraitState = staticCompositionLocalOf { true }
