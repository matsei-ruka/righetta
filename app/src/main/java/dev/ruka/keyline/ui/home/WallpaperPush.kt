package dev.ruka.keyline.ui.home

import android.app.Application
import dev.ruka.keyline.domain.model.UserPreferences
import dev.ruka.keyline.update.UpdateLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Wallpaper writes outlive the activity. Cancelling this job only debounces a
 * newer request; the process scope itself stays up when the launcher pauses.
 */
object WallpaperPush {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private val _results = MutableSharedFlow<WallpaperWrite>(replay = 1, extraBufferCapacity = 4)
    val results: SharedFlow<WallpaperWrite> = _results.asSharedFlow()

    fun cancel() {
        job?.cancel()
    }

    fun schedule(app: Application, prefs: UserPreferences, announce: Boolean) {
        if (!prefs.systemWallpaper) {
            job?.cancel()
            return
        }
        job?.cancel()
        job = scope.launch {
            delay(500)
            val write = try {
                withContext(kotlinx.coroutines.NonCancellable) {
                    LockWallpaper.apply(app, prefs)
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Throwable) {
                UpdateLog.error("wallpaper", error)
                UpdateLog.persist(app)
                WallpaperWrite(false, error.message?.take(180) ?: error.javaClass.simpleName)
            }
            if (announce) _results.emit(write)
        }
    }
}
