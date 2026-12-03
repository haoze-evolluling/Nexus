package com.haoze.nexus.ui.keyboard

import org.junit.Assert.assertEquals
import org.junit.Test

class KeyboardCharacterLayoutTest {

    private fun key(legend: String, keyCode: Int) = KeyLayoutInfo(
        legend = legend,
        shiftedLegend = "",
        keyCode = keyCode,
    )

    private fun apply(
        layout: KeyboardCharacterLayout,
        vararg keys: KeyLayoutInfo,
    ): Map<Int, KeyLayoutInfo> = listOf(keys.toList())
        .withCharacterLayout(layout)
        .first()
        .associateBy { it.keyCode }

    @Test
    fun germanQwertzSwapsYAndZOutputCodes() {
        val result = apply(
            KeyboardCharacterLayout.GERMAN_QWERTZ,
            key("Y", KeyboardLayouts.KEY_Y),
            key("Z", KeyboardLayouts.KEY_Z),
        )

        assertEquals("Z", result.getValue(KeyboardLayouts.KEY_Z).legend)
        assertEquals("Y", result.getValue(KeyboardLayouts.KEY_Y).legend)
    }

    @Test
    fun frenchAzertySwapsQAndA() {
        val result = apply(
            KeyboardCharacterLayout.FRENCH_AZERTY,
            key("Q", KeyboardLayouts.KEY_Q),
            key("A", KeyboardLayouts.KEY_A),
        )

        assertEquals("A", result.getValue(KeyboardLayouts.KEY_A).legend)
        assertEquals("Q", result.getValue(KeyboardLayouts.KEY_Q).legend)
    }

    @Test
    fun dvorakMovesApostropheToQPosition() {
        val result = apply(
            KeyboardCharacterLayout.DVORAK,
            key("Q", KeyboardLayouts.KEY_Q),
        )

        val qPosition = result.values.single()
        assertEquals("'", qPosition.legend)
        assertEquals(KeyboardLayouts.KEY_APOSTROPHE, qPosition.keyCode)
    }

    @Test
    fun russianKeepsPhysicalKeyCodeForHostLayout() {
        val result = apply(
            KeyboardCharacterLayout.RUSSIAN_JCUKEN,
            key("Q", KeyboardLayouts.KEY_Q),
        )

        val qPosition = result.values.single()
        assertEquals("Й", qPosition.legend)
        assertEquals(KeyboardLayouts.KEY_Q, qPosition.keyCode)
    }

    @Test
    fun usLayoutLeavesKeysUntouched() {
        val original = key("Q", KeyboardLayouts.KEY_Q)
        val result = apply(KeyboardCharacterLayout.US_QWERTY, original)

        assertEquals(original, result.values.single())
    }

    @Test
    fun unknownPreferenceFallsBackToUsQwerty() {
        assertEquals(
            KeyboardCharacterLayout.US_QWERTY,
            KeyboardCharacterLayout.fromPreference("not-a-layout"),
        )
        assertEquals(
            KeyboardCharacterLayout.COLEMAK,
            KeyboardCharacterLayout.fromPreference("colemak"),
        )
    }
}
