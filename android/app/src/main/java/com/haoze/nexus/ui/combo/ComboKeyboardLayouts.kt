package com.haoze.nexus.ui.combo

import com.haoze.nexus.ui.keyboard.KeyboardLayouts

/** 竖屏组合模式的键盘层。 */
enum class ComboLayer { LETTERS, NUMBERS, SYMBOLS }

enum class ComboKeyKind {
    /** 字母/符号键，受 Shift 锁定状态影响。 */
    CHARACTER,

    /** Esc/Tab/退格/回车/方向键/空格等功能键。 */
    FUNCTION,

    /** Shift/Ctrl/Alt/Win 等粘滞修饰键。 */
    MODIFIER,

    /** 切换数字与符号层。 */
    LAYER,
}

/**
 * 手机输入法风格的单枚按键。
 *
 * @param shift 该字符在 US 布局上需要 Shift 才能输入（如 !、@、{、?）。
 */
data class ComboKeySpec(
    val label: String,
    val code: Int = 0,
    val kind: ComboKeyKind = ComboKeyKind.CHARACTER,
    val weight: Float = 1f,
    val shift: Boolean = false,
    val target: ComboLayer? = null,
)

/**
 * 竖屏组合键盘的布局表：字母层、数字层与符号层。
 * 字母键发送基础 HID 键码，大小写由粘滞 Shift 完成；
 * 需要 Shift 的符号在按下时自动附带左 Shift。
 */
object ComboKeyboardLayouts {

    private val toolRow: List<ComboKeySpec> = listOf(
        fn("Esc", KeyboardLayouts.KEY_ESC),
        fn("Tab", KeyboardLayouts.KEY_TAB),
        mod("Ctrl", KeyboardLayouts.MOD_LCTRL),
        mod("Alt", KeyboardLayouts.MOD_LALT),
        mod("Win", KeyboardLayouts.MOD_LWIN),
        fn("Del", KeyboardLayouts.KEY_DELETE),
        fn("←", KeyboardLayouts.KEY_LEFT),
        fn("↑", KeyboardLayouts.KEY_UP),
        fn("↓", KeyboardLayouts.KEY_DOWN),
        fn("→", KeyboardLayouts.KEY_RIGHT),
    )

    private val letterRows: List<List<ComboKeySpec>> = listOf(
        toolRow,
        listOf(
            char("Q", KeyboardLayouts.KEY_Q), char("W", KeyboardLayouts.KEY_W),
            char("E", KeyboardLayouts.KEY_E), char("R", KeyboardLayouts.KEY_R),
            char("T", KeyboardLayouts.KEY_T), char("Y", KeyboardLayouts.KEY_Y),
            char("U", KeyboardLayouts.KEY_U), char("I", KeyboardLayouts.KEY_I),
            char("O", KeyboardLayouts.KEY_O), char("P", KeyboardLayouts.KEY_P),
        ),
        listOf(
            char("A", KeyboardLayouts.KEY_A), char("S", KeyboardLayouts.KEY_S),
            char("D", KeyboardLayouts.KEY_D), char("F", KeyboardLayouts.KEY_F),
            char("G", KeyboardLayouts.KEY_G), char("H", KeyboardLayouts.KEY_H),
            char("J", KeyboardLayouts.KEY_J), char("K", KeyboardLayouts.KEY_K),
            char("L", KeyboardLayouts.KEY_L),
        ),
        listOf(
            mod("⇧", KeyboardLayouts.MOD_LSHIFT, weight = 1.4f),
            char("Z", KeyboardLayouts.KEY_Z), char("X", KeyboardLayouts.KEY_X),
            char("C", KeyboardLayouts.KEY_C), char("V", KeyboardLayouts.KEY_V),
            char("B", KeyboardLayouts.KEY_B), char("N", KeyboardLayouts.KEY_N),
            char("M", KeyboardLayouts.KEY_M),
            fn("⌫", KeyboardLayouts.KEY_BACKSPACE, weight = 1.6f),
        ),
        listOf(
            layer("?123", ComboLayer.NUMBERS, weight = 1.5f),
            char(",", KeyboardLayouts.KEY_COMMA),
            fn("", KeyboardLayouts.KEY_SPACE, weight = 4.5f),
            char(".", KeyboardLayouts.KEY_PERIOD),
            fn("↵", KeyboardLayouts.KEY_ENTER, weight = 1.5f),
        ),
    )

    private val numberRows: List<List<ComboKeySpec>> = listOf(
        toolRow,
        listOf(
            char("1", KeyboardLayouts.KEY_1), char("2", KeyboardLayouts.KEY_2),
            char("3", KeyboardLayouts.KEY_3), char("4", KeyboardLayouts.KEY_4),
            char("5", KeyboardLayouts.KEY_5), char("6", KeyboardLayouts.KEY_6),
            char("7", KeyboardLayouts.KEY_7), char("8", KeyboardLayouts.KEY_8),
            char("9", KeyboardLayouts.KEY_9), char("0", KeyboardLayouts.KEY_0),
        ),
        listOf(
            char("-", KeyboardLayouts.KEY_MINUS),
            char("/", KeyboardLayouts.KEY_SLASH),
            char(":", KeyboardLayouts.KEY_SEMICOLON, shift = true),
            char(";", KeyboardLayouts.KEY_SEMICOLON),
            char("(", KeyboardLayouts.KEY_9, shift = true),
            char(")", KeyboardLayouts.KEY_0, shift = true),
            char("$", KeyboardLayouts.KEY_4, shift = true),
            char("&", KeyboardLayouts.KEY_7, shift = true),
            char("@", KeyboardLayouts.KEY_2, shift = true),
            char("\"", KeyboardLayouts.KEY_APOSTROPHE, shift = true),
        ),
        listOf(
            char("!", KeyboardLayouts.KEY_1, shift = true),
            char("?", KeyboardLayouts.KEY_SLASH, shift = true),
            char("'", KeyboardLayouts.KEY_APOSTROPHE),
            char(",", KeyboardLayouts.KEY_COMMA),
            char(".", KeyboardLayouts.KEY_PERIOD),
            char("_", KeyboardLayouts.KEY_MINUS, shift = true),
            char("=", KeyboardLayouts.KEY_EQUAL),
            char("+", KeyboardLayouts.KEY_EQUAL, shift = true),
            fn("⌫", KeyboardLayouts.KEY_BACKSPACE, weight = 1.5f),
        ),
        listOf(
            layer("ABC", ComboLayer.LETTERS, weight = 1.4f),
            layer("#+=", ComboLayer.SYMBOLS, weight = 1.2f),
            char("[", KeyboardLayouts.KEY_LBRACKET, weight = 0.9f),
            char("]", KeyboardLayouts.KEY_RBRACKET, weight = 0.9f),
            fn("", KeyboardLayouts.KEY_SPACE, weight = 3.6f),
            fn("↵", KeyboardLayouts.KEY_ENTER, weight = 1.5f),
        ),
    )

    private val symbolRows: List<List<ComboKeySpec>> = listOf(
        toolRow,
        listOf(
            char("~", KeyboardLayouts.KEY_GRAVE, shift = true),
            char("`", KeyboardLayouts.KEY_GRAVE),
            char("\\", KeyboardLayouts.KEY_BACKSLASH),
            char("|", KeyboardLayouts.KEY_BACKSLASH, shift = true),
            char("<", KeyboardLayouts.KEY_COMMA, shift = true),
            char(">", KeyboardLayouts.KEY_PERIOD, shift = true),
            char("^", KeyboardLayouts.KEY_6, shift = true),
            char("%", KeyboardLayouts.KEY_5, shift = true),
            char("*", KeyboardLayouts.KEY_8, shift = true),
            char("#", KeyboardLayouts.KEY_3, shift = true),
        ),
        listOf(
            char("[", KeyboardLayouts.KEY_LBRACKET),
            char("]", KeyboardLayouts.KEY_RBRACKET),
            char("{", KeyboardLayouts.KEY_LBRACKET, shift = true),
            char("}", KeyboardLayouts.KEY_RBRACKET, shift = true),
            char("(", KeyboardLayouts.KEY_9, shift = true),
            char(")", KeyboardLayouts.KEY_0, shift = true),
            char("$", KeyboardLayouts.KEY_4, shift = true),
            char("&", KeyboardLayouts.KEY_7, shift = true),
            char("@", KeyboardLayouts.KEY_2, shift = true),
            char("\"", KeyboardLayouts.KEY_APOSTROPHE, shift = true),
        ),
        listOf(
            char("-", KeyboardLayouts.KEY_MINUS),
            char("_", KeyboardLayouts.KEY_MINUS, shift = true),
            char("=", KeyboardLayouts.KEY_EQUAL),
            char("+", KeyboardLayouts.KEY_EQUAL, shift = true),
            char(";", KeyboardLayouts.KEY_SEMICOLON),
            char(":", KeyboardLayouts.KEY_SEMICOLON, shift = true),
            char("/", KeyboardLayouts.KEY_SLASH),
            char("?", KeyboardLayouts.KEY_SLASH, shift = true),
            char("!", KeyboardLayouts.KEY_1, shift = true),
            fn("⌫", KeyboardLayouts.KEY_BACKSPACE, weight = 1.5f),
        ),
        listOf(
            layer("ABC", ComboLayer.LETTERS, weight = 1.3f),
            layer("123", ComboLayer.NUMBERS, weight = 1.1f),
            char(",", KeyboardLayouts.KEY_COMMA, weight = 0.8f),
            char(".", KeyboardLayouts.KEY_PERIOD, weight = 0.8f),
            char("'", KeyboardLayouts.KEY_APOSTROPHE, weight = 0.8f),
            fn("", KeyboardLayouts.KEY_SPACE, weight = 3.7f),
            fn("↵", KeyboardLayouts.KEY_ENTER, weight = 1.5f),
        ),
    )

    fun rows(layer: ComboLayer): List<List<ComboKeySpec>> = when (layer) {
        ComboLayer.LETTERS -> letterRows
        ComboLayer.NUMBERS -> numberRows
        ComboLayer.SYMBOLS -> symbolRows
    }

    private fun char(
        label: String,
        code: Int,
        weight: Float = 1f,
        shift: Boolean = false,
    ) = ComboKeySpec(label, code, ComboKeyKind.CHARACTER, weight, shift)

    private fun fn(label: String, code: Int, weight: Float = 1f) =
        ComboKeySpec(label, code, ComboKeyKind.FUNCTION, weight)

    private fun mod(label: String, code: Int, weight: Float = 1f) =
        ComboKeySpec(label, code, ComboKeyKind.MODIFIER, weight)

    private fun layer(label: String, target: ComboLayer, weight: Float = 1f) =
        ComboKeySpec(label, kind = ComboKeyKind.LAYER, weight = weight, target = target)
}
