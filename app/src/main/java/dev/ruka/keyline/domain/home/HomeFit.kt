package dev.ruka.keyline.domain.home

/**
 * How many home-app rows fit under the widgets on one screen.
 * Heights are in dp and already include the system font scale, so the
 * center panel can show every row that fits and no row that would clip.
 * The center panel does not scroll, so this is also the settings cap.
 */
object HomeFit {
    fun maxApps(
        availableHeightDp: Float,
        widgetHeightsDp: List<Float>,
        rowHeightDp: Float,
    ): Int {
        if (rowHeightDp <= 0f) return 1
        // A few dp of slack so rounding cannot clip the last row.
        var used = 4f
        widgetHeightsDp.forEach { height ->
            used += height.coerceAtLeast(0f) + 8f
        }
        val room = availableHeightDp - used
        if (room < rowHeightDp) return 1
        return (room / rowHeightDp).toInt().coerceIn(1, FrequentApps.MAX_COUNT)
    }
}
