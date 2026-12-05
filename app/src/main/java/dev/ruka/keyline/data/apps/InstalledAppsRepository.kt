package dev.ruka.keyline.data.apps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.util.Log
import dev.ruka.keyline.domain.model.AppRecord
import dev.ruka.keyline.domain.model.componentKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AppsSnapshot {
    data class Ready(val apps: List<AppRecord>) : AppsSnapshot
    data object Failed : AppsSnapshot
}

/**
 * Reads activities that publish a launcher icon.
 * The manifest `<queries>` block for MAIN / LAUNCHER is what makes them visible.
 */
class InstalledAppsRepository(private val context: Context) {
    private val refreshes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    fun refresh() {
        refreshes.tryEmit(Unit)
    }

    fun observe(): Flow<AppsSnapshot> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                launch { send(loadSnapshot()) }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        launch { send(loadSnapshot()) }
        val ticks = launch {
            refreshes.collect { send(loadSnapshot()) }
        }
        awaitClose {
            ticks.cancel()
            context.unregisterReceiver(receiver)
        }
    }.distinctUntilChanged()

    private suspend fun loadSnapshot(): AppsSnapshot = withContext(Dispatchers.IO) {
        try {
            AppsSnapshot.Ready(loadBlocking())
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            Log.e(TAG, "Couldn't read launchable apps", error)
            AppsSnapshot.Failed
        }
    }

    private fun loadBlocking(): List<AppRecord> {
        val packageManager = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = packageManager.queryIntentActivities(
            intent,
            PackageManager.ResolveInfoFlags.of(0L),
        )
        val self = context.packageName
        val apps = ArrayList<AppRecord>(resolved.size)
        for (info in resolved) {
            val activity = info.activityInfo ?: continue
            if (activity.packageName == self) continue
            if (!isLaunchable(packageManager, activity)) continue
            val label = info.loadLabel(packageManager)?.toString()?.trim().orEmpty().ifEmpty {
                activity.name.substringAfterLast('.')
            }
            apps += AppRecord(
                key = componentKey(activity.packageName, activity.name),
                label = label,
                packageName = activity.packageName,
                activityName = activity.name,
            )
        }
        return apps.distinctBy { it.key }
    }

    private fun isLaunchable(packageManager: PackageManager, activity: ActivityInfo): Boolean {
        if (!activity.enabled || !activity.applicationInfo.enabled) return false
        val state = try {
            packageManager.getApplicationEnabledSetting(activity.packageName)
        } catch (error: IllegalArgumentException) {
            return false
        }
        return state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED &&
            state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
    }

    private companion object {
        const val TAG = "Righetta"
    }
}
