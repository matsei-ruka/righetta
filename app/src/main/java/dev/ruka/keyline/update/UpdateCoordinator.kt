package dev.ruka.keyline.update

import android.content.Context
import dev.ruka.keyline.BuildConfig
import dev.ruka.keyline.data.prefs.PreferencesRepository
import dev.ruka.keyline.domain.update.UpdateDecision
import dev.ruka.keyline.domain.update.UpdateManifest
import dev.ruka.keyline.domain.update.UpdateManifestJson
import dev.ruka.keyline.domain.update.UpdateOffer
import java.io.File

internal class UpdateCoordinator(context: Context) {
    private val app = context.applicationContext
    private val preferences = PreferencesRepository(app)
    private val verifier = UpdateVerifier(app)
    private val installer = UpdateInstaller(app)

    suspend fun restore() {
        try {
            val stored = storedOffer(preferences.current().skippedUpdateCode) ?: return
            publish(stored)
        } catch (_: Throwable) {
            UpdateBus.status(UpdateStatus.Idle)
        }
    }

    suspend fun check(manual: Boolean) {
        try {
            checkUnchecked(manual)
        } catch (_: Throwable) {
            UpdateBus.status(if (manual) UpdateStatus.Failed else UpdateStatus.Idle)
        }
    }

    private suspend fun checkUnchecked(manual: Boolean) {
        val prefs = preferences.current()
        if (!manual && !prefs.autoUpdateCheck) return
        UpdateBus.status(UpdateStatus.Checking)
        val manifest = fetch()
        if (manifest == null) {
            val stored = storedOffer(prefs.skippedUpdateCode)
            if (stored != null) publish(stored) else UpdateBus.status(if (manual) UpdateStatus.Failed else UpdateStatus.Idle)
            return
        }
        when (val decision = UpdateOffer.decide(manifest, BuildConfig.VERSION_CODE, android.os.Build.VERSION.SDK_INT, prefs.skippedUpdateCode)) {
            is UpdateDecision.Available -> {
                preferences.setUpdateOffer(UpdateManifestJson.encode(manifest))
                publish(manifest)
            }
            else -> {
                preferences.setUpdateOffer(null)
                UpdateBus.offer(null)
                UpdateNotifier.cancel(app)
                UpdateBus.status(if (manual) UpdateStatus.UpToDate else UpdateStatus.Idle)
            }
        }
    }

    suspend fun later() {
        try {
            preferences.setUpdateOffer(null)
            UpdateBus.offer(null)
            UpdateNotifier.cancel(app)
            UpdateBus.status(UpdateStatus.Idle)
        } catch (_: Throwable) {
            UpdateBus.status(UpdateStatus.Idle)
        }
    }

    suspend fun skip() {
        try {
            val offer = UpdateBus.offer.value ?: storedOffer(skipped = -1)
            if (offer != null && !offer.mandatory) preferences.setSkippedUpdate(offer.versionCode)
            preferences.setUpdateOffer(null)
            UpdateBus.offer(null)
            UpdateNotifier.cancel(app)
            UpdateBus.status(UpdateStatus.Idle)
        } catch (_: Throwable) {
            UpdateBus.status(UpdateStatus.Idle)
        }
    }

    suspend fun install(): IntentOrNull {
        return try {
            installUnchecked()
        } catch (_: Throwable) {
            UpdateBus.status(UpdateStatus.Failed)
            IntentOrNull.None
        }
    }

    private suspend fun installUnchecked(): IntentOrNull {
        val manifest = UpdateBus.offer.value ?: storedOffer(preferences.current().skippedUpdateCode) ?: run {
            UpdateBus.status(UpdateStatus.Failed)
            return IntentOrNull.None
        }
        if (!installer.canInstall()) {
            UpdateBus.status(UpdateStatus.NeedPermission)
            return IntentOrNull.Settings(installer.unknownSourcesIntent())
        }
        UpdateBus.status(UpdateStatus.Downloading)
        val file = File(app.cacheDir, "keyline-update.apk")
        val verified = try {
            HttpsFetch.file(manifest.apkUrl, file, MAX_APK_BYTES)
            verifier.verify(file, manifest.sha256)
        } catch (_: Exception) {
            file.delete()
            UpdateBus.status(UpdateStatus.Failed)
            return IntentOrNull.None
        }
        when (verified) {
            VerifiedApk.Checksum -> {
                file.delete()
                UpdateBus.status(UpdateStatus.ChecksumMismatch)
                return IntentOrNull.None
            }
            VerifiedApk.Identity -> {
                file.delete()
                UpdateBus.status(UpdateStatus.NotKeyline)
                return IntentOrNull.None
            }
            VerifiedApk.Ok -> Unit
        }
        return try {
            installer.commit(file)
            UpdateNotifier.cancel(app)
            IntentOrNull.None
        } catch (_: Exception) {
            file.delete()
            UpdateBus.status(UpdateStatus.Failed)
            IntentOrNull.None
        }
    }

    private fun publish(manifest: UpdateManifest) {
        UpdateBus.offer(manifest)
        UpdateBus.status(UpdateStatus.Idle)
        if (AppVisibility.resumed.get()) UpdateNotifier.cancel(app) else UpdateNotifier.show(app, manifest)
    }

    private suspend fun storedOffer(skipped: Int): UpdateManifest? {
        val parsed = UpdateManifestJson.parse(preferences.current().updateOfferJson.orEmpty()) ?: return null
        val decision = UpdateOffer.decide(parsed, BuildConfig.VERSION_CODE, android.os.Build.VERSION.SDK_INT, skipped)
        return (decision as? UpdateDecision.Available)?.manifest
    }

    private fun fetch(): UpdateManifest? = try {
        val body = HttpsFetch.bytes(BuildConfig.UPDATE_MANIFEST_URL, MAX_MANIFEST_BYTES)
        UpdateManifestJson.parse(body.toString(Charsets.UTF_8))
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val MAX_MANIFEST_BYTES = 64L * 1024L
        const val MAX_APK_BYTES = 40L * 1024L * 1024L
    }
}

internal sealed interface IntentOrNull {
    data object None : IntentOrNull
    data class Settings(val intent: android.content.Intent) : IntentOrNull
}
