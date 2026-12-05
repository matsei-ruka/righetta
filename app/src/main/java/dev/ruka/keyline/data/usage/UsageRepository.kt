package dev.ruka.keyline.data.usage

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process

/** Optional system usage. Righetta still ranks from its own launches when this is off. */
class UsageRepository(private val context: Context) {
    fun granted(): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun foregroundMillis(sinceMillis: Long, nowMillis: Long = System.currentTimeMillis()): Map<String, Long> {
        if (!granted()) return emptyMap()
        val manager = context.getSystemService(UsageStatsManager::class.java) ?: return emptyMap()
        val stats = manager.queryUsageStats(UsageStatsManager.INTERVAL_BEST, sinceMillis, nowMillis) ?: return emptyMap()
        val totals = HashMap<String, Long>()
        for (stat in stats) {
            val pkg = stat.packageName ?: continue
            totals[pkg] = (totals[pkg] ?: 0L) + stat.totalTimeInForeground
        }
        return totals
    }
}
