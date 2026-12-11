package dev.ruka.keyline.data.settings

import android.content.Intent
import android.content.pm.PackageManager
import dev.ruka.keyline.domain.search.SettingsIndex

/**
 * Which settings destinations this device can open.
 * Resolved once and reused for every keystroke.
 */
object SettingsAvailability {
    fun resolve(packageManager: PackageManager): Map<String, String> {
        val resolved = LinkedHashMap<String, String>()
        for (entry in SettingsIndex.entries) {
            if (entry.internal) {
                resolved[entry.id] = ""
                continue
            }
            val action = entry.actions.firstOrNull { candidate ->
                val intent = Intent(candidate).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                packageManager.resolveActivity(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
                ) != null
            }
            if (action != null) resolved[entry.id] = action
        }
        return resolved
    }
}
