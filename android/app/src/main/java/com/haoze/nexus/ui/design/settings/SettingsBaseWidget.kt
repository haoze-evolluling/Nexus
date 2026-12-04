@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.haoze.nexus.ui.design.settings

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.haoze.nexus.ui.design.settings.material3internal.rememberAnimatedShape
import com.haoze.nexus.ui.design.theme.LocalCardConfig

/** SegmentedColumn 内每一项当前使用的 Shape。 */
val LocalSegmentedItemShape = compositionLocalOf<Shape> { RoundedCornerShape(16.dp) }

/**
 * 设置/列表基础行：图标 + 标题 + 描述 + 尾部内容，支持点击、禁用、错误与选中态。
 */
@Composable
fun SettingsBaseWidget(
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconColor: Color? = null,
    iconPlaceholder: Boolean = true,
    iconSize: Dp = 24.dp,
    title: String?,
    titleStyle: TextStyle = MaterialTheme.typography.titleMedium,
    description: String? = null,
    descriptionColor: Color? = null,
    descriptionStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    enabled: Boolean = true,
    isError: Boolean = false,
    selected: Boolean = false,
    isOnBackground: Boolean = true,
    fillMaxWidth: Boolean = true,
    onClick: ((Offset) -> Unit)? = null,
    onLongClick: ((Offset) -> Unit)? = null,
    clickHaptic: HapticFeedbackType? = HapticFeedbackType.ContextClick,
    leadingContent: (@Composable () -> Unit)? = null,
    foreContent: @Composable RowScope.() -> Unit = {},
    descriptionColumnContent: (@Composable ColumnScope.() -> Unit)? = null,
    containerColor: Color? = null,
    trailingContent: (@Composable BoxScope.(interactionSource: MutableInteractionSource) -> Unit)? = null,
) {
    val cardConfig = LocalCardConfig.current
    val hapticFeedback = LocalHapticFeedback.current
    val alpha = if (enabled) 1f else 0.38f
    val interactionSource = remember { MutableInteractionSource() }

    val fontScale = LocalDensity.current.fontScale
    val defaultMinHeight = if (description == null) 56.dp else 72.dp
    val adaptiveMinHeight = (defaultMinHeight * fontScale).coerceAtLeast(48.dp)
    val baseShape = LocalSegmentedItemShape.current

    val finalContainerColor = (
        containerColor ?: if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceBright
        }
    ).let { if (isOnBackground) it.copy(alpha = cardConfig.cardAlpha) else it }

    val baseContentColor = if (containerColor != null) {
        MaterialTheme.colorScheme.contentColorFor(containerColor)
    } else if (selected) {
        MaterialTheme.colorScheme.contentColorFor(MaterialTheme.colorScheme.primaryContainer)
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    val resolvedIconColor = iconColor ?: baseContentColor
    val finalDescriptionColor = when {
        isError -> MaterialTheme.colorScheme.error
        descriptionColor != null -> descriptionColor
        else -> baseContentColor
    }

    val colors = ListItemDefaults.colors(
        containerColor = finalContainerColor,
        contentColor = baseContentColor,
        leadingContentColor = resolvedIconColor,
        trailingContentColor = resolvedIconColor,
        supportingContentColor = finalDescriptionColor,
        selectedContainerColor = finalContainerColor,
        selectedContentColor = baseContentColor,
        selectedLeadingContentColor = resolvedIconColor,
        selectedTrailingContentColor = resolvedIconColor,
        selectedSupportingContentColor = finalDescriptionColor,
        disabledContainerColor = finalContainerColor,
        disabledContentColor = baseContentColor,
        disabledLeadingContentColor = resolvedIconColor,
        disabledTrailingContentColor = resolvedIconColor,
        disabledSupportingContentColor = finalDescriptionColor
    )

    val shapes = ListItemDefaults.shapes(
        shape = baseShape,
        pressedShape = RoundedCornerShape(16.dp),
        selectedShape = baseShape,
        focusedShape = baseShape,
        hoveredShape = baseShape
    )

    val clickable = onClick != null || onLongClick != null
    val clickShape = if (clickable) {
        val pressed = remember { mutableStateOf(false) }
        val focused = remember { mutableStateOf(false) }
        val hovered = remember { mutableStateOf(false) }
        val dragged = remember { mutableStateOf(false) }

        interactionSource.CollectInteractionsAsState(
            pressedState = pressed,
            focusedState = focused,
            hoveredState = hovered,
            draggedState = dragged,
        )

        shapes.shapeForInteraction(
            selected = selected,
            pressed = pressed.value,
            focused = focused.value,
            hovered = hovered.value,
            dragged = dragged.value,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        )
    } else {
        RectangleShape
    }

    val safeClickShape = if (clickable) {
        remember(clickShape) {
            object : Shape {
                override fun createOutline(
                    size: Size,
                    layoutDirection: LayoutDirection,
                    density: Density,
                ): Outline = clickShape.createOutline(size, layoutDirection, density)
            }
        }
    } else {
        RectangleShape
    }

    val listItemShapes = if (clickable) {
        ListItemDefaults.shapes(
            shape = safeClickShape,
            selectedShape = safeClickShape,
            pressedShape = safeClickShape,
            focusedShape = safeClickShape,
            hoveredShape = safeClickShape,
            draggedShape = safeClickShape,
        )
    } else {
        shapes
    }

    val finalLeadingContent: (@Composable () -> Unit)? =
        if (leadingContent == null && icon == null && !iconPlaceholder) null else {
            {
                leadingContent?.invoke()
                if (icon != null || iconPlaceholder) {
                    Box(
                        modifier = Modifier.size(24.dp).alpha(alpha),
                        contentAlignment = Alignment.Center
                    ) {
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                modifier = Modifier.size(iconSize),
                                contentDescription = null,
                                tint = resolvedIconColor
                            )
                        } else {
                            Spacer(modifier = Modifier.size(24.dp))
                        }
                    }
                }
            }
        }

    val supportingContent: @Composable () -> Unit = {
        Column {
            description?.let { text ->
                Text(text = text, style = descriptionStyle, modifier = Modifier.alpha(alpha))
            }
            descriptionColumnContent?.invoke(this)
        }
    }

    val trailing: (@Composable () -> Unit)? = trailingContent?.let { content ->
        {
            Box(modifier = Modifier.alpha(alpha), contentAlignment = Alignment.Center) {
                content(interactionSource)
            }
        }
    }

    val headline: @Composable () -> Unit = {
        Box(modifier = Modifier.alpha(alpha)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                title?.let { Text(text = it, style = titleStyle) }
                foreContent()
            }
        }
    }

    val expressiveContent: @Composable () -> Unit = {
        Column {
            headline()
            CompositionLocalProvider(
                LocalContentColor provides colors.supportingContentColor(
                    enabled = enabled,
                    selected = selected,
                    dragged = false,
                ),
            ) {
                supportingContent()
            }
        }
    }

    val itemModifier = (if (fillMaxWidth) modifier.fillMaxWidth() else modifier)
        .heightIn(min = adaptiveMinHeight)

    if (clickable) {
        var touchPoint by remember { mutableStateOf(Offset.Zero) }
        ListItem(
            selected = selected,
            modifier = itemModifier.pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitFirstDown(requireUnconsumed = false)
                        touchPoint = event.position
                    }
                }
            },
            onClick = {
                clickHaptic?.let { hapticFeedback.performHapticFeedback(it) }
                onClick?.invoke(touchPoint)
            },
            onLongClick = onLongClick?.let { longClick ->
                {
                    clickHaptic?.let { hapticFeedback.performHapticFeedback(it) }
                    longClick(touchPoint)
                }
            },
            enabled = enabled,
            colors = colors,
            shapes = listItemShapes,
            verticalAlignment = Alignment.CenterVertically,
            leadingContent = finalLeadingContent,
            trailingContent = trailing,
            interactionSource = interactionSource,
            content = expressiveContent
        )
    } else {
        ListItem(
            modifier = itemModifier
                .clip(baseShape)
                .then(if (!enabled) Modifier.semantics { disabled() } else Modifier),
            enabled = enabled,
            verticalAlignment = Alignment.CenterVertically,
            shapes = shapes,
            colors = colors,
            leadingContent = finalLeadingContent,
            trailingContent = trailing,
            contentPadding = ListItemDefaults.ContentPadding,
            content = expressiveContent,
        )
    }
}

private val ListItemShapes.hasRoundedCornerShapes: Boolean
    get() = shape is RoundedCornerShape &&
        selectedShape is RoundedCornerShape &&
        pressedShape is RoundedCornerShape &&
        focusedShape is RoundedCornerShape &&
        hoveredShape is RoundedCornerShape &&
        draggedShape is RoundedCornerShape

private val ListItemShapes.hasCornerBasedShapes: Boolean
    get() = shape is CornerBasedShape &&
        selectedShape is CornerBasedShape &&
        pressedShape is CornerBasedShape &&
        focusedShape is CornerBasedShape &&
        hoveredShape is CornerBasedShape &&
        draggedShape is CornerBasedShape

@Composable
private fun InteractionSource.CollectInteractionsAsState(
    pressedState: MutableState<Boolean>? = null,
    focusedState: MutableState<Boolean>? = null,
    hoveredState: MutableState<Boolean>? = null,
    draggedState: MutableState<Boolean>? = null,
) {
    LaunchedEffect(this) {
        val pressInteractions = pressedState?.let { mutableListOf<PressInteraction.Press>() }
        val focusInteractions = focusedState?.let { mutableListOf<FocusInteraction.Focus>() }
        val hoverInteractions = hoveredState?.let { mutableListOf<HoverInteraction.Enter>() }
        val dragInteractions = draggedState?.let { mutableListOf<DragInteraction.Start>() }

        interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> pressInteractions?.add(interaction)
                is PressInteraction.Release -> pressInteractions?.remove(interaction.press)
                is PressInteraction.Cancel -> pressInteractions?.remove(interaction.press)
                is FocusInteraction.Focus -> focusInteractions?.add(interaction)
                is FocusInteraction.Unfocus -> focusInteractions?.remove(interaction.focus)
                is HoverInteraction.Enter -> hoverInteractions?.add(interaction)
                is HoverInteraction.Exit -> hoverInteractions?.remove(interaction.enter)
                is DragInteraction.Start -> dragInteractions?.add(interaction)
                is DragInteraction.Stop -> dragInteractions?.remove(interaction.start)
                is DragInteraction.Cancel -> dragInteractions?.remove(interaction.start)
            }
            pressedState?.value = pressInteractions?.isNotEmpty() == true
            focusedState?.value = focusInteractions?.isNotEmpty() == true
            hoveredState?.value = hoverInteractions?.isNotEmpty() == true
            draggedState?.value = dragInteractions?.isNotEmpty() == true
        }
    }
}

@Composable
internal fun ListItemShapes.shapeForInteraction(
    selected: Boolean,
    pressed: Boolean,
    focused: Boolean,
    hovered: Boolean,
    dragged: Boolean,
    animationSpec: FiniteAnimationSpec<Float>,
): Shape {
    val shape = when {
        pressed -> pressedShape
        dragged -> draggedShape
        selected -> selectedShape
        focused -> focusedShape
        hovered -> hoveredShape
        else -> shape
    }

    if (hasRoundedCornerShapes) {
        return key(this) { rememberAnimatedShape(shape as RoundedCornerShape, animationSpec) }
    } else if (hasCornerBasedShapes) {
        return key(this) { rememberAnimatedShape(shape as CornerBasedShape, animationSpec) }
    }
    return shape
}
