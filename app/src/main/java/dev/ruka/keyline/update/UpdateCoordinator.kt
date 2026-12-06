package dev.ruka.keyline.update

import android.content.Context
import dev.ruka.keyline.BuildConfig
import dev.ruka.keyline.data.prefs.PreferencesRepository
import dev.ruka.keyline.domain.update.UpdateDecision
import dev.ruka.keyline.domain.update.UpdateManifest
import dev.ruka.keyline.domain.update.UpdateManifestJson
import dev.ruka.keyline.domain.update.UpdateOffer
import dev.ruka.keyline.domain.update.UpdateUrls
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
        } catch (error: Throwable) {
            UpdateLog.error("check", error)
            UpdateLog.persist(app)
            UpdateBus.status(if (manual) UpdateStatus.Failed else UpdateStatus.Idle)
        }
    }

    private suspend fun checkUnchecked(manual: Boolean) {
        val prefs = preferences.current()
        if (!manual && !prefs.autoUpdateCheck) return
        UpdateLog.clear()
        UpdateLog.line("check", "installed versionCode ${BuildConfig.VERSION_CODE} (${BuildConfig.VERSION_NAME})")
        UpdateLog.line("check", "install unknown apps ${if (installer.canInstall()) "allowed" else "not allowed"}")
        UpdateBus.status(UpdateStatus.Checking)
        val manifest = fetch(manual)
        UpdateLog.persist(app)
        if (manifest == null) {
            val stored = storedOffer(prefs.skippedUpdateCode)
            if (stored != null) publish(stored) else UpdateBus.status(if (manual) UpdateStatus.Failed else UpdateStatus.Idle)
            return
        }
        when (val decision = UpdateOffer.decide(manifest, BuildConfig.VERSION_CODE, android.os.Build.VERSION.SDK_INT, prefs.skippedUpdateCode)) {
            is UpdateDecision.Available -> {
                UpdateLog.line("check", "decision update available ${decision.manifest.versionName}")
                preferences.setUpdateOffer(UpdateManifestJson.encode(manifest))
                publish(manifest)
            }
            UpdateDecision.Skipped -> {
                UpdateLog.line("check", "decision skipped ${manifest.versionName}")
                preferences.setUpdateOffer(null)
                UpdateBus.offer(null)
                UpdateNotifier.cancel(app)
                UpdateBus.status(UpdateStatus.Idle)
            }
            UpdateDecision.None -> {
                UpdateLog.line("check", "decision up to date")
                preferences.setUpdateOffer(null)
                UpdateBus.offer(null)
                UpdateNotifier.cancel(app)
                UpdateBus.status(if (manual) UpdateStatus.UpToDate else UpdateStatus.Idle)
            }
        }
        UpdateLog.persist(app)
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
        } catch (error: Throwable) {
            UpdateLog.error("install", error)
            UpdateLog.persist(app)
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
        UpdateLog.line("download", "apk ${UpdateLog.safeUrl(manifest.apkUrl)}")
        UpdateLog.line("download", "expected sha256 ${manifest.sha256}")
        UpdateBus.status(UpdateStatus.Downloading)
        val file = File(app.filesDir, "update.apk")
        val verified = try {
            var lastReport = 0L
            HttpsFetch.file(manifest.apkUrl, file, MAX_APK_BYTES) { read, total ->
                if (read - lastReport >= 256L * 1024L || (total > 0 && read >= total)) {
                    lastReport = read
                    val percent = if (total > 0) " ${read * 100 / total}%" else ""
                    UpdateLog.line("download", "$read bytes$percent")
                }
            }
            verifier.verify(file, manifest.sha256)
        } catch (error: Exception) {
            file.delete()
            UpdateLog.error("download", error)
            UpdateLog.persist(app)
            UpdateBus.status(UpdateStatus.Failed)
            return IntentOrNull.None
        }
        when (verified) {
            is VerifiedApk.Checksum -> {
                UpdateLog.line("verify", "sha256 mismatch actual ${verified.actual}")
                file.delete()
                UpdateLog.persist(app)
                UpdateBus.status(UpdateStatus.ChecksumMismatch)
                return IntentOrNull.None
            }
            is VerifiedApk.Identity -> {
                UpdateLog.line("verify", "signer check failed ${verified.detail}")
                file.delete()
                UpdateLog.persist(app)
                UpdateBus.status(UpdateStatus.NotKeyline)
                return IntentOrNull.None
            }
            VerifiedApk.Ok -> UpdateLog.line("verify", "sha256 match and signer accepted")
        }
        return try {
            val session = installer.commit(file)
            UpdateLog.line("install", "PackageInstaller session $session committed")
            UpdateLog.persist(app)
            UpdateNotifier.cancel(app)
            IntentOrNull.None
        } catch (error: Exception) {
            file.delete()
            UpdateLog.error("install", error)
            UpdateLog.persist(app)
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

    private fun fetch(manual: Boolean): UpdateManifest? {
        val stamp = System.currentTimeMillis()
        val urls = manifestUrls(manual, stamp)
        var last: Exception? = null
        for (url in urls) {
            try {
                if (!UpdateUrls.allowedDownloadHost(UpdateUrls.hostOf(url.substringBefore('?')).orEmpty()) &&
                    !url.contains("10.0.2.2") && !url.contains("127.0.0.1")
                ) {
                    UpdateLog.line("manifest", "skipped host ${UpdateUrls.hostOf(url)}")
                    continue
                }
                val body = HttpsFetch.bytes(url, MAX_MANIFEST_BYTES, step = "manifest")
                val text = body.toString(Charsets.UTF_8)
                val parsed = UpdateManifestJson.parse(text)
                if (parsed == null) {
                    UpdateLog.line("manifest", "ERROR could not parse update.json (${text.length} chars)")
                    continue
                }
                UpdateLog.line(
                    "manifest",
                    "parsed versionCode ${parsed.versionCode} versionName ${parsed.versionName} minSdk ${parsed.minSdk}",
                )
                return parsed
            } catch (error: Exception) {
                last = error
                UpdateLog.error("manifest", error)
            }
        }
        if (last != null) UpdateLog.line("manifest", "every source failed")
        return null
    }

    private fun manifestUrls(manual: Boolean, stamp: Long): List<String> {
        val override = runCatching {
            File(app.filesDir, "update-url.txt").readText().lineSequence().firstOrNull { it.isNotBlank() }?.trim()
        }.getOrNull()
        if (!override.isNullOrBlank()) {
            UpdateLog.line("manifest", "using local override")
            return listOf(if (manual) UpdateUrls.withCacheBust(override, stamp) else override)
        }
        val primary = BuildConfig.UPDATE_MANIFEST_URL
        val sources = listOf(
            primary,
            "https://cdn.jsdelivr.net/gh/matsei-ruka/righetta@main/update.json",
            "https://github.com/matsei-ruka/righetta/raw/main/update.json",
        )
        return if (manual) sources.map { UpdateUrls.withCacheBust(it, stamp) } else sources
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
