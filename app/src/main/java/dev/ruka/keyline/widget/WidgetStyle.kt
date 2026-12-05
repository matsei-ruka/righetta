package dev.ruka.keyline.widget

import android.content.Context
import android.content.SharedPreferences

/** A tiny mirror of the launcher theme so widget updates don't need DataStore. */
object WidgetStyle {
    private const val FILE = "keyline_widget_style"
    private const val DARK = "dark"

    fun setDark(context: Context, dark: Boolean) {
        prefs(context).edit().putBoolean(DARK, dark).apply()
    }

    fun isDark(context: Context): Boolean = prefs(context).getBoolean(DARK, true)

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
