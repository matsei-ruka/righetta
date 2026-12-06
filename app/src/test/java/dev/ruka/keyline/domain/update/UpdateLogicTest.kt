package dev.ruka.keyline.domain.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateLogicTest {
    private val sha = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"

    private fun manifest(
        versionCode: Int = 7,
        minSdk: Int = 35,
        mandatory: Boolean = false,
        apkUrl: String = "https://github.com/matsei-ruka/keyline/releases/download/v0.5.0/keyline-0.5.0.apk",
    ) = UpdateManifest(
        versionCode = versionCode,
        versionName = "0.5.0",
        apkUrl = apkUrl,
        sha256 = sha,
        minSdk = minSdk,
        releaseNotes = "Notes",
        mandatory = mandatory,
    )

    @Test
    fun newerBuildIsOffered() {
        val decision = UpdateOffer.decide(manifest(), installedVersionCode = 6, deviceSdk = 35, skippedVersionCode = 0)
        assertEquals(UpdateDecision.Available(manifest()), decision)
    }

    @Test
    fun currentAndOlderBuildsAreIgnored() {
        assertEquals(UpdateDecision.None, UpdateOffer.decide(manifest(6), 6, 35, 0))
        assertEquals(UpdateDecision.None, UpdateOffer.decide(manifest(5), 6, 35, 0))
    }

    @Test
    fun deviceBelowMinSdkIsIgnored() {
        assertEquals(UpdateDecision.None, UpdateOffer.decide(manifest(minSdk = 36), 6, 35, 0))
    }

    @Test
    fun skippedVersionStaysQuietUntilANewerOne() {
        assertEquals(UpdateDecision.Skipped, UpdateOffer.decide(manifest(7), 6, 35, skippedVersionCode = 7))
        assertTrue(UpdateOffer.decide(manifest(8), 6, 35, skippedVersionCode = 7) is UpdateDecision.Available)
    }

    @Test
    fun mandatoryUpdateIsOfferedEvenWhenSkipped() {
        val decision = UpdateOffer.decide(manifest(mandatory = true), 6, 35, skippedVersionCode = 7)
        assertTrue(decision is UpdateDecision.Available)
    }

    @Test
    fun manifestRoundTripKeepsTheFields() {
        val original = manifest().copy(releaseNotes = "Line one\nQuote \"here\"", mandatory = true)
        val parsed = UpdateManifestJson.parse(UpdateManifestJson.encode(original))
        assertEquals(original, parsed)
    }

    @Test
    fun manifestRejectsHttpAndAShortChecksum() {
        val http = UpdateManifestJson.encode(manifest(apkUrl = "http://example.com/app.apk"))
        assertNull(UpdateManifestJson.parse(http))
        val badHash = UpdateManifestJson.encode(manifest()).replace(sha, "abcd")
        assertNull(UpdateManifestJson.parse(badHash))
        assertNull(UpdateManifestJson.parse("{"))
        assertNull(UpdateUrls.httpsOrNull("http://github.com/a.apk"))
        val longUrl = "https://release-assets.githubusercontent.com/asset?sig=" + "a".repeat(800)
        assertEquals(longUrl, UpdateUrls.httpsOrNull(longUrl))
        assertTrue(UpdateUrls.allowedDownloadHost("release-assets.githubusercontent.com"))
        assertTrue(UpdateUrls.allowedDownloadHost("objects.githubusercontent.com"))
        assertTrue(UpdateUrls.allowedDownloadHost("cdn.jsdelivr.net"))
        val jsDelivr = "https://cdn.jsdelivr.net/gh/matsei-ruka/righetta@main/update.json"
        assertEquals(jsDelivr, UpdateUrls.httpsOrNull(jsDelivr))
        assertFalse(UpdateUrls.allowedDownloadHost("example.com"))
        assertEquals(
            "https://github.com/matsei-ruka/keyline/releases/download/v0.5.0/keyline-0.5.0.apk",
            UpdateUrls.httpsOrNull(manifest().apkUrl),
        )
    }

    @Test
    fun checksumMatchesKnownBytesAndIgnoresCase() {
        val digest = Checksums.sha256("abc".encodeToByteArray())
        assertEquals(sha, digest)
        assertTrue(Checksums.matches(digest.uppercase(), sha))
        assertFalse(Checksums.matches(digest.dropLast(1) + "0", sha))
    }

    @Test
    fun installRequiresTheSamePackageAndCertificate() {
        val installed = SigningIdentity("dev.ruka.keyline", setOf(sha))
        assertTrue(ApkIdentity.sameInstall(installed, installed.copy(certificateSha256 = setOf(sha.uppercase()))))
        assertFalse(ApkIdentity.sameInstall(installed, installed.copy(packageName = "other.app")))
        assertFalse(ApkIdentity.sameInstall(installed, installed.copy(certificateSha256 = setOf("0".repeat(64)))))
        assertFalse(ApkIdentity.sameInstall(installed, installed.copy(certificateSha256 = emptySet())))
    }

    @Test
    fun rotatedSignerIsTrustedWhenTheInstalledCertIsInTheLineage() {
        val debug = "11".repeat(32)
        val release = "22".repeat(32)
        val installed = SigningIdentity("dev.ruka.keyline", setOf(debug))
        val rotated = SigningIdentity(
            "dev.ruka.keyline",
            setOf(release),
            certificateHistory = listOf(debug, release),
        )
        assertTrue(ApkIdentity.acceptsUpdate(installed, rotated))
        assertTrue(ApkIdentity.acceptsUpdate(rotated, rotated.copy(certificateHistory = emptyList())))
        assertFalse(ApkIdentity.acceptsUpdate(installed, rotated.copy(certificateHistory = listOf(release))))
        assertFalse(ApkIdentity.acceptsUpdate(installed.copy(packageName = "other.app"), rotated))
        assertFalse(ApkIdentity.acceptsUpdate(installed, rotated.copy(certificateSha256 = setOf("33".repeat(32)))))
    }
}
