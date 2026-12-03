package com.haoze.nexus.ui.design.component

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable

/**
 * Scaffold 窗口内边距：与 BakaSU `ui/util/ScaffoldWindowInsets.kt` 对齐。
 *
 * 带悬浮底栏的页面传入 `includeBottom = false`，底部内边距由底栏高度单独承担。
 */
@Composable
fun adaptiveScaffoldWindowInsets(includeBottom: Boolean = true): WindowInsets = if (includeBottom) {
    WindowInsets.safeDrawing
} else {
    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
}
