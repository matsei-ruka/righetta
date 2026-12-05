package dev.ruka.keyline

import android.app.Application
import androidx.work.Configuration
import androidx.work.WorkManager
import dev.ruka.keyline.data.prefs.PreferencesRepository
import dev.ruka.keyline.update.UpdateScheduler
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class KeylineApplication : Application() {
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> },
    )

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            try {
                if (!WorkManager.isInitialized()) {
                    WorkManager.initialize(this@KeylineApplication, Configuration.Builder().build())
                }
                val enabled = PreferencesRepository(this@KeylineApplication).preferences.first().autoUpdateCheck
                if (enabled) UpdateScheduler.ensure(this@KeylineApplication)
            } catch (_: Throwable) {
                // A failed update scheduler must not take down the home screen.
            }
        }
    }
}
