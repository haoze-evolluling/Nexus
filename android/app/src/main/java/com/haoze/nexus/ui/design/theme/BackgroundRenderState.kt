package com.haoze.nexus.ui.design.theme

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

@Stable
class BackgroundRenderState {
    var imageLoaded by mutableStateOf(false)
    var seedColor by mutableIntStateOf(0)
}
