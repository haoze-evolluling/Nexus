package com.haoze.nexus.ui.combo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoze.nexus.ui.keyboard.KeyboardLayouts

/**
 * 手机输入法风格的竖屏键盘。
 *
 * 修饰键采用“粘滞”语义：轻点 Ctrl 后再按 C 即发送 Ctrl+C；
 * 需要 Shift 的符号（! @ { ? 等）在按下时自动附带左 Shift。
 * 按键按 HID 按下/释放语义发送，按住退格与方向键可沿用主机端连发。
 */
@Composable
fun PhoneKeyboardView(
    keyHeight: Dp,
    modifier: Modifier = Modifier,
    onKeyEvent: (keyCode: Int, pressed: Boolean) -> Unit,
    onPressFeedback: (keyCode: Int) -> Unit = {},
    onReleaseFeedback: (keyCode: Int) -> Unit = {},
) {
    var layer by remember { mutableStateOf(ComboLayer.LETTERS) }
    val latchedModifiers = remember { mutableStateListOf<Int>() }
    val heldCounts = remember { mutableMapOf<Int, Int>() }
    val appliedModifiers = remember { mutableMapOf<Int, Set<Int>>() }

    fun toggleModifier(code: Int) {
        if (latchedModifiers.contains(code)) {
            latchedModifiers.remove(code)
        } else {
            latchedModifiers.add(code)
        }
    }

    fun press(spec: ComboKeySpec) {
        onPressFeedback(spec.code)
        when (spec.kind) {
            ComboKeyKind.MODIFIER -> toggleModifier(spec.code)
            ComboKeyKind.LAYER -> {
                spec.target?.let { layer = it }
                // 切换层时清除粘滞修饰键，避免符号层标签与实际发送不一致
                latchedModifiers.clear()
            }
            ComboKeyKind.CHARACTER, ComboKeyKind.FUNCTION -> {
                val count = heldCounts[spec.code] ?: 0
                heldCounts[spec.code] = count + 1
                if (count == 0) {
                    val modifiers = buildSet {
                        addAll(latchedModifiers)
                        if (spec.shift) add(KeyboardLayouts.MOD_LSHIFT)
                    }
                    modifiers.forEach { onKeyEvent(it, true) }
                    onKeyEvent(spec.code, true)
                    if (modifiers.isNotEmpty()) {
                        appliedModifiers[spec.code] = modifiers
                    }
                    if (latchedModifiers.isNotEmpty()) latchedModifiers.clear()
                }
            }
        }
    }

    fun release(spec: ComboKeySpec) {
        onReleaseFeedback(spec.code)
        if (spec.kind == ComboKeyKind.MODIFIER || spec.kind == ComboKeyKind.LAYER) return
        val count = heldCounts[spec.code] ?: return
        if (count > 1) {
            heldCounts[spec.code] = count - 1
            return
        }
        heldCounts.remove(spec.code)
        onKeyEvent(spec.code, false)
        appliedModifiers.remove(spec.code)?.forEach { onKeyEvent(it, false) }
    }

    val rows = ComboKeyboardLayouts.rows(layer)
    val shiftLatched = latchedModifiers.contains(KeyboardLayouts.MOD_LSHIFT)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        rows.forEachIndexed { index, row ->
            if (index > 0) {
                // 工具行与字母区之间留出更大间距，便于盲按区分
                Spacer(Modifier.height(if (index == 1) 8.dp else 4.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                row.forEach { spec ->
                    PhoneKey(
                        spec = spec,
                        height = keyHeight,
                        latched = spec.kind == ComboKeyKind.MODIFIER &&
                            latchedModifiers.contains(spec.code),
                        shifted = shiftLatched,
                        modifier = Modifier.weight(spec.weight),
                        onPress = { press(spec) },
                        onRelease = { release(spec) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PhoneKey(
    spec: ComboKeySpec,
    height: Dp,
    latched: Boolean,
    shifted: Boolean,
    modifier: Modifier,
    onPress: () -> Unit,
    onRelease: () -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)

    val label = if (spec.kind == ComboKeyKind.CHARACTER &&
        spec.label.length == 1 &&
        spec.label[0].isLetter()
    ) {
        if (shifted) spec.label.uppercase() else spec.label.lowercase()
    } else {
        spec.label
    }

    val container = when {
        latched -> scheme.primaryContainer
        spec.code == KeyboardLayouts.KEY_ENTER -> scheme.primaryContainer
        pressed -> scheme.surfaceContainerHighest
        spec.kind == ComboKeyKind.CHARACTER -> scheme.surfaceContainerHighest
        else -> scheme.surfaceContainerHigh
    }
    val content = when {
        latched || spec.code == KeyboardLayouts.KEY_ENTER -> scheme.onPrimaryContainer
        spec.kind == ComboKeyKind.LAYER -> scheme.primary
        else -> scheme.onSurface
    }
    val borderColor = when {
        pressed -> scheme.primary.copy(alpha = 0.7f)
        else -> scheme.outlineVariant.copy(alpha = 0.6f)
    }

    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = if (pressed) 0.94f else 1f
                scaleY = if (pressed) 0.94f else 1f
            }
            .clip(shape)
            .background(container)
            .border(1.dp, borderColor, shape)
            .semantics {
                contentDescription = label.ifBlank { "Space" }
            }
            .pointerInput(spec) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    pressed = true
                    onPress()
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed || change.isConsumed) break
                            change.consume()
                        }
                    } finally {
                        pressed = false
                        onRelease()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (label.isEmpty()) {
            Box(
                modifier = Modifier
                    .size(width = 28.dp, height = 3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(content.copy(alpha = 0.7f)),
            )
        } else {
            Text(
                text = label,
                color = content,
                fontSize = when {
                    label.length == 1 -> 17.sp
                    label.length == 2 -> 12.sp
                    label.length == 3 -> 11.sp
                    else -> 10.sp
                },
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}
