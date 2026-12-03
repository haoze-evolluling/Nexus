package com.haoze.nexus.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** 子页面切换动画：从右滑入，退出时向右滑出。 */
@Composable
fun NexusNavHost(
    navigator: NexusNavigator,
    modifier: Modifier = Modifier,
    content: @Composable (Modifier, NexusRoute) -> Unit
) {
    AnimatedContent(
        targetState = navigator.current,
        modifier = modifier,
        transitionSpec = {
            val forward = targetState != NexusRoute.Main
            val enter = slideInHorizontally(tween(260)) { width -> if (forward) width / 4 else -width / 4 } +
                fadeIn(tween(200))
            val exit = slideOutHorizontally(tween(260)) { width -> if (forward) -width / 6 else width / 6 } +
                fadeOut(tween(200))
            enter togetherWith exit
        },
        label = "NexusRoute"
    ) { route ->
        content(Modifier, route)
    }
}
