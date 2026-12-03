package com.haoze.nexus.ui.design.theme

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 背景图运行时状态：是否已加载，以及从背景提取的种子色。 */
@Stable
class BackgroundRenderState {
    var imageLoaded by mutableStateOf(false)
    var seedColor by mutableIntStateOf(0)
}
