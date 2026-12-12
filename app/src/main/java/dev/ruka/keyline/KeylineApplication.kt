package dev.ruka.keyline

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import dev.ruka.keyline.data.icons.AppIconCache
import dev.ruka.keyline.data.icons.ThemedIconCache
import androidx.work.Configuration
import androidx.work.WorkManager
import dev.ruka.keyline.data.prefs.PreferencesRepository
import dev.ruka.keyline.ui.home.WallpaperPush
import dev.ruka.keyline.update.UpdateScheduler
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class KeylineApplication : Application() {
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> },
    )

    override fun onCreate() {
        super.onCreate()
        val packages = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        registerReceiver(
            object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    ThemedIconCache.bump()
                    AppIconCache.bump()
                }
            },
            packages,
            RECEIVER_EXPORTED,
        )
        scope.launch {
            try {
                if (!WorkManager.isInitialized()) {
                    WorkManager.initialize(this@KeylineApplication, Configuration.Builder().build())
                }
                val repository = PreferencesRepository(this@KeylineApplication)
                val (prefs, migrated) = repository.migrateLockWallpaper()
                if (prefs.systemWallpaper) {
                    WallpaperPush.schedule(this@KeylineApplication, prefs, announce = migrated)
                }
                if (prefs.autoUpdateCheck) UpdateScheduler.ensure(this@KeylineApplication)
                if (prefs.installPing) {
                    dev.ruka.keyline.telemetry.InstallPingScheduler.ensure(this@KeylineApplication)
                } else {
                    dev.ruka.keyline.telemetry.InstallPingScheduler.cancel(this@KeylineApplication)
                }
            } catch (_: Throwable) {
                // A failed update scheduler must not take down the home screen.
            }
        }
    }
}
