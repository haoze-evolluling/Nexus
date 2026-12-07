package com.haoze.nexus.ui.component.animation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Stable
class ScreenEntranceState internal constructor(
    val topBarProgress: Float,
    val mainProgress: Float,
    val wingsProgress: Float,
    val centerProgress: Float,
    val bottomProgress: Float
) {
    val topBarOffsetY: Dp get() = lerp(-20.dp.value, 0f, topBarProgress).dp
    val topBarAlpha: Float get() = topBarProgress.coerceIn(0f, 1f)

    val mainScale: Float get() = lerp(0.94f, 1f, mainProgress)
    val mainOffsetY: Dp get() = lerp(16.dp.value, 0f, mainProgress).dp
    val mainAlpha: Float get() = mainProgress.coerceIn(0f, 1f)

    val leftWingOffsetX: Dp get() = lerp(-28.dp.value, 0f, wingsProgress).dp
    val leftWingAlpha: Float get() = wingsProgress.coerceIn(0f, 1f)

    val rightWingOffsetX: Dp get() = lerp(28.dp.value, 0f, wingsProgress).dp
    val rightWingAlpha: Float get() = wingsProgress.coerceIn(0f, 1f)

    val centerScale: Float get() = lerp(0.85f, 1f, centerProgress)
    val centerAlpha: Float get() = centerProgress.coerceIn(0f, 1f)

    val bottomBarOffsetY: Dp get() = lerp(20.dp.value, 0f, bottomProgress).dp
    val bottomBarAlpha: Float get() = bottomProgress.coerceIn(0f, 1f)
}

@Composable
fun rememberScreenEntranceTransition(): ScreenEntranceState {
    val topAnim = remember { Animatable(0f) }
    val mainAnim = remember { Animatable(0f) }
    val wingsAnim = remember { Animatable(0f) }
    val centerAnim = remember { Animatable(0f) }
    val bottomAnim = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            topAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = 380f
                )
            )
        }
        launch {
            mainAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = 320f
                )
            )
        }
        launch {
            delay(30)
            wingsAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = 350f
                )
            )
        }
        launch {
            delay(40)
            centerAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.80f,
                    stiffness = 360f
                )
            )
        }
        launch {
            delay(60)
            bottomAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = 380f
                )
            )
        }
    }

    return remember(topAnim.value, mainAnim.value, wingsAnim.value, centerAnim.value, bottomAnim.value) {
        ScreenEntranceState(
            topBarProgress = topAnim.value,
            mainProgress = mainAnim.value,
            wingsProgress = wingsAnim.value,
            centerProgress = centerAnim.value,
            bottomProgress = bottomAnim.value
        )
    }
}

fun Modifier.screenEntranceTopBar(state: ScreenEntranceState): Modifier = this.graphicsLayer {
    translationY = state.topBarOffsetY.toPx()
    alpha = state.topBarAlpha
}

fun Modifier.screenEntranceMain(state: ScreenEntranceState): Modifier = this.graphicsLayer {
    scaleX = state.mainScale
    scaleY = state.mainScale
    translationY = state.mainOffsetY.toPx()
    alpha = state.mainAlpha
}

fun Modifier.screenEntranceLeftWing(state: ScreenEntranceState): Modifier = this.graphicsLayer {
    translationX = state.leftWingOffsetX.toPx()
    alpha = state.leftWingAlpha
}

fun Modifier.screenEntranceRightWing(state: ScreenEntranceState): Modifier = this.graphicsLayer {
    translationX = state.rightWingOffsetX.toPx()
    alpha = state.rightWingAlpha
}

fun Modifier.screenEntranceCenter(state: ScreenEntranceState): Modifier = this.graphicsLayer {
    scaleX = state.centerScale
    scaleY = state.centerScale
    alpha = state.centerAlpha
}

fun Modifier.screenEntranceBottomBar(state: ScreenEntranceState): Modifier = this.graphicsLayer {
    translationY = state.bottomBarOffsetY.toPx()
    alpha = state.bottomBarAlpha
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.bouncyCardClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.94f,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.75f,
            stiffness = 500f
        ),
        label = "bouncy_card_scale"
    )

    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick,
            onLongClick = onLongClick
        )
}
