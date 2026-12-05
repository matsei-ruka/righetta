package dev.ruka.keyline.domain.gesture

enum class GestureId {
    SwipeDown,
    TwoFingerDown,
    SwipeUp,
    DoubleTap,
}

enum class GestureAction {
    None,
    Notifications,
    QuickSettings,
    AppList,
    Lock,
    Clock,
    Calendar,
}

data class GestureBinding(
    val action: GestureAction,
)

object GestureMap {
    fun defaults(): Map<GestureId, GestureBinding> = mapOf(
        GestureId.SwipeDown to GestureBinding(GestureAction.Notifications),
        GestureId.TwoFingerDown to GestureBinding(GestureAction.QuickSettings),
        GestureId.SwipeUp to GestureBinding(GestureAction.AppList),
        GestureId.DoubleTap to GestureBinding(GestureAction.Lock),
    )

    fun encode(map: Map<GestureId, GestureBinding>): String =
        GestureId.entries.joinToString("\n") { id ->
            id.name + "=" + (map[id]?.action ?: GestureAction.None).name
        }

    fun decode(raw: String?): Map<GestureId, GestureBinding> {
        val parsed = defaults().toMutableMap()
        if (raw.isNullOrBlank()) return parsed
        raw.lineSequence().forEach { line ->
            val parts = line.split("=", limit = 2)
            if (parts.size != 2) return@forEach
            val id = GestureId.entries.firstOrNull { it.name == parts[0] } ?: return@forEach
            val action = GestureAction.entries.firstOrNull { it.name == parts[1] } ?: return@forEach
            parsed[id] = GestureBinding(action)
        }
        return parsed
    }

    fun cycle(current: GestureAction, delta: Int): GestureAction {
        val values = GestureAction.entries
        val index = ((current.ordinal + delta) % values.size + values.size) % values.size
        return values[index]
    }
}
