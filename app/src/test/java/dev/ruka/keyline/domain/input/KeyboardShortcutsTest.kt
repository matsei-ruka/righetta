package dev.ruka.keyline.domain.input

import dev.ruka.keyline.domain.nav.Effect
import dev.ruka.keyline.domain.nav.HomePanel
import dev.ruka.keyline.domain.nav.NavContext
import dev.ruka.keyline.domain.nav.NavReducer
import dev.ruka.keyline.domain.nav.NavState
import dev.ruka.keyline.domain.nav.Page
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeyboardShortcutsTest {
    @Test
    fun encodesAndDecodesShortcutsCleanly() {
        val encoded = KeyboardShortcuts.encode(mapOf('m' to "com.mail/.Main", 'A' to "com.app/.Main", '1' to "bad"))
        assertEquals("A=com.app/.Main\nM=com.mail/.Main", encoded)
        assertEquals(
            mapOf('A' to "com.app/.Main", 'M' to "com.mail/.Main"),
            KeyboardShortcuts.decode(encoded + "\ninvalid\n=empty\n"),
        )
    }

    @Test
    fun mapsKeyCodesAToZOnly() {
        assertEquals('A', KeyboardShortcuts.letterForKeyCode(KeyboardShortcuts.KEYCODE_A))
        assertEquals('Z', KeyboardShortcuts.letterForKeyCode(KeyboardShortcuts.KEYCODE_Z))
        assertNull(KeyboardShortcuts.letterForKeyCode(KeyboardShortcuts.KEYCODE_A - 1))
        assertNull(KeyboardShortcuts.letterForKeyCode(KeyboardShortcuts.KEYCODE_Z + 1))
    }

    @Test
    fun navReducerLaunchesShortcutOnlyOnCenterHomePanel() {
        val ctx = NavContext(pinCount = 3, resultCount = 0, hiddenCount = 0)
        val home = NavReducer.reduce(NavState(page = Page.Home, panel = HomePanel.Home), KeyCommand.Shortcut('M'), ctx)
        assertEquals(Effect.LaunchShortcut('M'), home.effect)

        val feed = NavReducer.reduce(NavState(page = Page.Home, panel = HomePanel.Feed), KeyCommand.Shortcut('M'), ctx)
        assertEquals(Effect.None, feed.effect)

        val apps = NavReducer.reduce(NavState(page = Page.Apps, query = "m"), KeyCommand.Shortcut('M'), ctx)
        assertEquals(Effect.None, apps.effect)
    }
}
