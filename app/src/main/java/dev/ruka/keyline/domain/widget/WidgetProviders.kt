package dev.ruka.keyline.domain.widget

/** Turns what the system reports about one widget provider into a picker row. */
object WidgetProviders {
    /**
     * Null when the provider is meant for another surface (lock screen, keyguard only).
     * The label falls back to the class name, then to the app name, so a row is never blank.
     */
    fun choice(
        flat: String,
        className: String,
        label: String?,
        appLabel: String?,
        homeScreen: Boolean,
        cols: Int = 0,
        rows: Int = 0,
    ): WidgetChoice? {
        if (!homeScreen) return null
        if (flat == WidgetLayout.CLOCK_PROVIDER || flat == WidgetLayout.CALENDAR_PROVIDER) return null
        val name = label?.trim().orEmpty().ifEmpty { className.substringAfterLast('.') }
        val app = appLabel?.trim().orEmpty()
        val shown = if (app.isNotEmpty() && !name.contains(app, ignoreCase = true)) "$name · $app" else name
        return WidgetChoice(
            id = flat,
            label = shown,
            kind = WidgetKind.App,
            provider = flat,
            name = name,
            app = app,
            cols = cols,
            rows = rows,
        )
    }
}
