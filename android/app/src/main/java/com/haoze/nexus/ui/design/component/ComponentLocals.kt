package com.haoze.nexus.ui.design.component

import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf

val LocalSnackbarHost = compositionLocalOf { SnackbarHostState() }

val LocalPagerState = staticCompositionLocalOf<PagerState?> { null }

val LocalPagerPage = staticCompositionLocalOf<Int?> { null }

val LocalSelectedPage = staticCompositionLocalOf { 0 }

val LocalHandlePageChange = staticCompositionLocalOf<(Int) -> Unit> { {} }

val LocalPortraitState = staticCompositionLocalOf { true }
