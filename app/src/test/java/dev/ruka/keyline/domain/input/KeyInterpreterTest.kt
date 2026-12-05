package dev.ruka.keyline.domain.input

import org.junit.Assert.assertEquals
import org.junit.Test

class KeyInterpreterTest {
    @Test
    fun lettersAndSymbolsType() {
        assertEquals(KeyCommand.Type("a"), interpret(29, 'a'.code))
        assertEquals(KeyCommand.Type(" "), interpret(62, ' '.code))
        assertEquals(KeyCommand.Type("@"), interpret(77, '@'.code, alt = true))
    }

    @Test
    fun commandsWinOverUnicode() {
        assertEquals(KeyCommand.Confirm, interpret(KeyCodes.ENTER, 10))
        assertEquals(KeyCommand.Confirm, interpret(KeyCodes.NUMPAD_ENTER, 10))
        assertEquals(KeyCommand.Confirm, interpret(KeyCodes.DPAD_CENTER, 0))
        assertEquals(KeyCommand.Backspace, interpret(KeyCodes.DEL, 0))
        assertEquals(KeyCommand.Backspace, interpret(KeyCodes.FORWARD_DEL, 0))
        assertEquals(KeyCommand.Back, interpret(KeyCodes.BACK, 0))
        assertEquals(KeyCommand.Back, interpret(KeyCodes.ESCAPE, 27))
        assertEquals(KeyCommand.OpenList, interpret(KeyCodes.TAB, 9))
        assertEquals(KeyCommand.OpenList, interpret(KeyCodes.SEARCH, 0))
        assertEquals(KeyCommand.Menu, interpret(KeyCodes.MENU, 0))
        assertEquals(KeyCommand.Up, interpret(KeyCodes.DPAD_UP, 0))
        assertEquals(KeyCommand.Down, interpret(KeyCodes.DPAD_DOWN, 0))
        assertEquals(KeyCommand.Left, interpret(KeyCodes.DPAD_LEFT, 0))
        assertEquals(KeyCommand.Right, interpret(KeyCodes.DPAD_RIGHT, 0))
    }

    @Test
    fun ctrlEEditsWidgetsAndCtrlNAddsOne() {
        assertEquals(KeyCommand.EditWidgets, interpret(KeyCodes.E, 0, ctrl = true))
        assertEquals(KeyCommand.Insert, interpret(KeyCodes.N, 0, ctrl = true))
        assertEquals(KeyCommand.Unhandled, interpret(KeyCodes.E, 0, ctrl = true, alt = true))
    }

    @Test
    fun shortcutsAndNonCharactersStayUnhandled() {
        assertEquals(KeyCommand.Unhandled, interpret(29, 'a'.code, ctrl = true))
        assertEquals(KeyCommand.Unhandled, interpret(29, 'a'.code, meta = true))
        assertEquals(KeyCommand.Unhandled, interpret(24, 0))
        assertEquals(KeyCommand.Unhandled, interpret(59, 0))
        assertEquals(KeyCommand.Unhandled, interpret(0, 0xE000))
    }

    private fun interpret(
        keyCode: Int,
        unicode: Int,
        ctrl: Boolean = false,
        alt: Boolean = false,
        meta: Boolean = false,
    ): KeyCommand = KeyInterpreter.interpret(KeyGesture(keyCode, unicode, ctrl, alt, meta))
}
