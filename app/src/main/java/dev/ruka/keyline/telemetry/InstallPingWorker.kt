package dev.ruka.keyline.telemetry

import android.content.Context
import android.os.Build
import android.telephony.TelephonyManager
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.ruka.keyline.BuildConfig
import dev.ruka.keyline.data.prefs.PreferencesRepository
import dev.ruka.keyline.domain.telemetry.InstallPing
import dev.ruka.keyline.domain.telemetry.InstallPingLogic
import dev.ruka.keyline.domain.update.UpdateUrls
import dev.ruka.keyline.update.UpdateLog
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object InstallPingScheduler {
    private const val NAME = "keyline-install-ping"

    fun ensure(context: Context) {
        if (BuildConfig.TELEMETRY_TOKEN.isBlank()) return
        if (InstallPingLogic.isEmulator(Build.FINGERPRINT, Build.MODEL, Build.HARDWARE)) return
        val request = OneTimeWorkRequestBuilder<InstallPingWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(NAME, ExistingWorkPolicy.KEEP, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(NAME)
    }
}

class InstallPingWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val token = BuildConfig.TELEMETRY_TOKEN
            val repository = PreferencesRepository(applicationContext)
            val prefs = repository.current()
            when (
                val decision = InstallPingLogic.decide(
                    enabled = prefs.installPing,
                    tokenPresent = token.isNotBlank(),
                    reportedVersionCode = prefs.telemetryReportedVersion,
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    emulator = InstallPingLogic.isEmulator(Build.FINGERPRINT, Build.MODEL, Build.HARDWARE),
                )
            ) {
                InstallPingLogic.Decision.Skip -> Result.success()
                is InstallPingLogic.Decision.Send -> {
                    val ping = InstallPing(
                        event = decision.event,
                        installId = repository.installId(),
                        versionName = BuildConfig.VERSION_NAME,
                        versionCode = BuildConfig.VERSION_CODE,
                        previousVersionCode = decision.previousVersionCode,
                        manufacturer = Build.MANUFACTURER.orEmpty(),
                        model = Build.MODEL.orEmpty(),
                        sdkInt = Build.VERSION.SDK_INT,
                        locale = Locale.getDefault().toLanguageTag(),
                        timezone = TimeZone.getDefault().id,
                        simCountry = country { it.simCountryIso },
                        networkCountry = country { it.networkCountryIso },
                    )
                    val code = post(BuildConfig.TELEMETRY_URL, token, InstallPingLogic.body(ping))
                    if (code in 200..299) {
                        repository.setTelemetryReported(BuildConfig.VERSION_CODE)
                        UpdateLog.line("ping", "${decision.event} HTTP $code")
                        UpdateLog.persist(applicationContext)
                        Result.success()
                    } else {
                        UpdateLog.line("ping", "${decision.event} HTTP $code")
                        UpdateLog.persist(applicationContext)
                        Result.retry()
                    }
                }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Throwable) {
            UpdateLog.line("ping", "ERROR ${error.javaClass.simpleName}")
            UpdateLog.persist(applicationContext)
            Result.retry()
        }
    }

    private fun country(read: (TelephonyManager) -> String?): String {
        val manager = applicationContext.getSystemService(TelephonyManager::class.java) ?: return ""
        return runCatching { read(manager).orEmpty() }.getOrDefault("")
    }

    private fun post(url: String, token: String, json: String): Int {
        val https = UpdateUrls.httpsOrNull(url) ?: error("refusing non-https url")
        val connection = (URL(https).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            instanceFollowRedirects = false
            connectTimeout = 10_000
            readTimeout = 10_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/json")
        }
        try {
            connection.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            stream?.use { input ->
                val buffer = ByteArray(256)
                while (true) {
                    if (input.read(buffer) < 0) break
                }
            }
            return code
        } finally {
            connection.disconnect()
        }
    }
}
