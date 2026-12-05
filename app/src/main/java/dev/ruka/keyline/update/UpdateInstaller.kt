package dev.ruka.keyline.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import dev.ruka.keyline.domain.update.Checksums
import dev.ruka.keyline.domain.update.ApkIdentity
import dev.ruka.keyline.domain.update.SigningIdentity
import java.io.File
import java.security.MessageDigest

internal sealed interface VerifiedApk {
    data object Ok : VerifiedApk
    data object Checksum : VerifiedApk
    data object Identity : VerifiedApk
}

internal class UpdateVerifier(private val context: Context) {
    fun verify(file: File, expectedSha256: String): VerifiedApk {
        val actual = sha256(file)
        if (!Checksums.matches(actual, expectedSha256)) return VerifiedApk.Checksum
        val candidate = identity(file) ?: return VerifiedApk.Identity
        val installed = installedIdentity() ?: return VerifiedApk.Identity
        if (!ApkIdentity.acceptsUpdate(installed, candidate)) return VerifiedApk.Identity
        if (candidate.packageName != context.packageName) return VerifiedApk.Identity
        return VerifiedApk.Ok
    }

    private fun installedIdentity(): SigningIdentity? {
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
        )
        return identityOf(info)
    }

    private fun identity(file: File): SigningIdentity? {
        val info = context.packageManager.getPackageArchiveInfo(
            file.absolutePath,
            PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
        ) ?: return null
        info.applicationInfo?.apply {
            sourceDir = file.absolutePath
            publicSourceDir = file.absolutePath
        }
        return identityOf(info)
    }

    private fun identityOf(info: PackageInfo): SigningIdentity? = try {
        val signing = info.signingInfo ?: return null
        val signers = signing.apkContentsSigners?.toList().orEmpty()
        if (signers.isEmpty() || info.packageName.isNullOrBlank()) return null
        val history = signing.signingCertificateHistory?.map { digest(it) }.orEmpty()
        SigningIdentity(info.packageName, signers.map { digest(it) }.toSet(), history)
    } catch (_: Throwable) {
        null
    }

    private fun digest(signature: android.content.pm.Signature): String =
        MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

internal class UpdateInstaller(private val context: Context) {
    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun unknownSourcesIntent(): Intent = Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun commit(file: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(file.length())
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            session.openWrite("keyline", 0, file.length()).use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
                session.fsync(out)
            }
            val callback = Intent(context, UpdateInstallReceiver::class.java).setPackage(context.packageName)
            val pending = android.app.PendingIntent.getBroadcast(
                context,
                sessionId,
                callback,
                android.app.PendingIntent.FLAG_MUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
            )
            session.commit(pending.intentSender)
        }
    }
}
