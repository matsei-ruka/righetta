package dev.ruka.keyline.domain.input

/**
 * A hardware key, already pulled off the Android event.
 *
 * [keyCode] uses the platform's KeyEvent values. [unicodeCodePoint] is what that
 * key types with the current modifiers, or 0 when it types nothing.
 * Ctrl+E edits widgets and Ctrl+N adds one. Other Ctrl and Meta chords stay unhandled.
 * Alt is still allowed to type: the Titan symbol layer sends Alt plus a character.
 */
data class KeyGesture(
    val keyCode: Int,
    val unicodeCodePoint: Int,
    val ctrl: Boolean,
    val alt: Boolean,
    val meta: Boolean,
)

sealed interface KeyCommand {
    data class Type(val text: String) : KeyCommand
    data class Shortcut(val letter: Char) : KeyCommand
    data object Backspace : KeyCommand
    data object Confirm : KeyCommand
    data object Up : KeyCommand
    data object Down : KeyCommand
    data object Left : KeyCommand
    data object Right : KeyCommand
    data object OpenList : KeyCommand
    data object Menu : KeyCommand
    data object Back : KeyCommand
    data object EditWidgets : KeyCommand
    data object Insert : KeyCommand
    data object PanelPrevious : KeyCommand
    data object PanelNext : KeyCommand
    data object Unhandled : KeyCommand
}

/** Android KeyEvent codes. Kept here so domain tests do not need the Android jar. */
object KeyCodes {
    const val BACK = 4
    const val DPAD_UP = 19
    const val DPAD_DOWN = 20
    const val DPAD_LEFT = 21
    const val DPAD_RIGHT = 22
    const val DPAD_CENTER = 23
    const val TAB = 61
    const val ENTER = 66
    const val DEL = 67
    const val MENU = 82
    const val SEARCH = 84
    const val E = 33
    const val N = 42
    const val ESCAPE = 111
    const val FORWARD_DEL = 112
    const val NUMPAD_ENTER = 160
    const val LEFT_BRACKET = 71
    const val RIGHT_BRACKET = 72
}

object KeyInterpreter {
    fun interpret(gesture: KeyGesture): KeyCommand {
        if (gesture.meta || (gesture.ctrl && gesture.alt)) return KeyCommand.Unhandled
        if (gesture.ctrl) {
            return when (gesture.keyCode) {
                KeyCodes.E -> KeyCommand.EditWidgets
                KeyCodes.N -> KeyCommand.Insert
                else -> KeyCommand.Unhandled
            }
        }
        if (gesture.alt) {
            when (gesture.keyCode) {
                KeyCodes.DPAD_LEFT -> return KeyCommand.PanelPrevious
                KeyCodes.DPAD_RIGHT -> return KeyCommand.PanelNext
            }
        }
        when (gesture.keyCode) {
            KeyCodes.ENTER, KeyCodes.NUMPAD_ENTER, KeyCodes.DPAD_CENTER -> return KeyCommand.Confirm
            KeyCodes.DEL, KeyCodes.FORWARD_DEL -> return KeyCommand.Backspace
            KeyCodes.DPAD_UP -> return KeyCommand.Up
            KeyCodes.DPAD_DOWN -> return KeyCommand.Down
            KeyCodes.DPAD_LEFT -> return KeyCommand.Left
            KeyCodes.DPAD_RIGHT -> return KeyCommand.Right
            KeyCodes.TAB, KeyCodes.SEARCH -> return KeyCommand.OpenList
            KeyCodes.MENU -> return KeyCommand.Menu
            KeyCodes.BACK, KeyCodes.ESCAPE -> return KeyCommand.Back
            KeyCodes.LEFT_BRACKET -> return KeyCommand.PanelPrevious
            KeyCodes.RIGHT_BRACKET -> return KeyCommand.PanelNext
        }
        val codePoint = gesture.unicodeCodePoint
        if (isTypingCharacter(codePoint)) {
            return KeyCommand.Type(String(Character.toChars(codePoint)))
        }
        return KeyCommand.Unhandled
    }

    private fun isTypingCharacter(codePoint: Int): Boolean {
        if (codePoint == ' '.code) return true
        if (codePoint <= 32 || codePoint == 127) return false
        return when (Character.getType(codePoint)) {
            Character.CONTROL.toInt(),
            Character.SURROGATE.toInt(),
            Character.UNASSIGNED.toInt(),
            Character.PRIVATE_USE.toInt(),
            -> false
            else -> true
        }
    }
}
