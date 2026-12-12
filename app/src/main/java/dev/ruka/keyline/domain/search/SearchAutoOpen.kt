package dev.ruka.keyline.domain.search

/**
 * Decides whether a search key should open an app immediately.
 *
 * Only a query that just grew by typing can open, and only when exactly one
 * app remains. Contacts and other non-app hits stay on screen and do not count.
 * Backspace, clearing, and a query put back when the launcher returns do not open.
 * The same query is opened at most once while it is still the current query.
 */
object SearchAutoOpen {
    enum class Edit { Typed, Deleted, Cleared, Restored, Unchanged }

    enum class HitKind { App, Other }

    fun edit(before: String, after: String, fromTyping: Boolean): Edit = when {
        fromTyping && after.length > before.length && after.startsWith(before) -> Edit.Typed
        !fromTyping && before.isNotEmpty() && after.isEmpty() -> Edit.Cleared
        !fromTyping && after.length < before.length && before.startsWith(after) -> Edit.Deleted
        before == after -> Edit.Unchanged
        else -> Edit.Restored
    }

    fun decide(
        enabled: Boolean,
        edit: Edit,
        hits: List<HitKind>,
        query: String,
        alreadyLaunched: Boolean,
    ): Boolean = decide(
        enabled = enabled,
        edit = edit,
        appMatches = hits.count { it == HitKind.App },
        query = query,
        alreadyLaunched = alreadyLaunched,
    )

    fun decide(
        enabled: Boolean,
        edit: Edit,
        appMatches: Int,
        query: String,
        alreadyLaunched: Boolean,
    ): Boolean {
        if (!enabled) return false
        if (edit != Edit.Typed) return false
        if (query.isEmpty()) return false
        if (alreadyLaunched) return false
        return appMatches == 1
    }
}
