package dev.ruka.keyline.domain.telemetry

import dev.ruka.keyline.domain.update.FlatJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallPingTest {
    @Test
    fun bodyHasOnlyTheDeclaredFields() {
        val json = InstallPingLogic.body(
            InstallPing(
                event = InstallPingLogic.UPDATE,
                installId = "8c1a0b2e-4d5f-4a6b-9c7d-1e2f3a4b5c6d",
                versionName = "0.7.6",
                versionCode = 18,
                previousVersionCode = 17,
                manufacturer = "Unihertz",
                model = "Titan 2",
                sdkInt = 35,
                locale = "it-IT",
                timezone = "Asia/Dubai",
                simCountry = "ae",
                networkCountry = "ae",
            ),
        )
        val parsed = FlatJson.parse(json)
        assertTrue(parsed != null)
        assertEquals(InstallPingLogic.fields.toSet(), parsed!!.keys())
        assertEquals(InstallPingLogic.UPDATE, parsed.string("event"))
        assertEquals("8c1a0b2e-4d5f-4a6b-9c7d-1e2f3a4b5c6d", parsed.string("installId"))
        assertEquals("0.7.6", parsed.string("versionName"))
        assertEquals(18, parsed.int("versionCode"))
        assertEquals(17, parsed.int("previousVersionCode"))
        assertEquals("Unihertz", parsed.string("manufacturer"))
        assertEquals("Titan 2", parsed.string("model"))
        assertEquals(35, parsed.int("sdkInt"))
        assertEquals("it-IT", parsed.string("locale"))
        assertEquals("Asia/Dubai", parsed.string("timezone"))
        assertEquals("ae", parsed.string("simCountry"))
        assertEquals("ae", parsed.string("networkCountry"))
    }

    @Test
    fun freshInstallEncodesANullPreviousVersion() {
        val json = InstallPingLogic.body(
            InstallPing(
                event = InstallPingLogic.INSTALL,
                installId = "id",
                versionName = "0.7.6",
                versionCode = 18,
                previousVersionCode = null,
                manufacturer = "",
                model = "",
                sdkInt = 35,
                locale = "en-US",
                timezone = "UTC",
                simCountry = "",
                networkCountry = "",
            ),
        )
        val parsed = FlatJson.parse(json)!!
        assertEquals(InstallPingLogic.INSTALL, parsed.string("event"))
        assertTrue(parsed.isNull("previousVersionCode"))
        assertNull(parsed.int("previousVersionCode"))
    }

    @Test
    fun oneReportPerVersionCode() {
        assertEquals(
            InstallPingLogic.Decision.Skip,
            InstallPingLogic.decide(enabled = false, tokenPresent = true, reportedVersionCode = null, currentVersionCode = 18),
        )
        assertEquals(
            InstallPingLogic.Decision.Skip,
            InstallPingLogic.decide(enabled = true, tokenPresent = false, reportedVersionCode = null, currentVersionCode = 18),
        )
        assertEquals(
            InstallPingLogic.Decision.Send(InstallPingLogic.INSTALL, null),
            InstallPingLogic.decide(enabled = true, tokenPresent = true, reportedVersionCode = null, currentVersionCode = 18),
        )
        assertEquals(
            InstallPingLogic.Decision.Skip,
            InstallPingLogic.decide(enabled = true, tokenPresent = true, reportedVersionCode = 18, currentVersionCode = 18),
        )
        assertEquals(
            InstallPingLogic.Decision.Send(InstallPingLogic.UPDATE, 17),
            InstallPingLogic.decide(enabled = true, tokenPresent = true, reportedVersionCode = 17, currentVersionCode = 18),
        )
        assertEquals(
            InstallPingLogic.Decision.Skip,
            InstallPingLogic.decide(
                enabled = true,
                tokenPresent = true,
                reportedVersionCode = null,
                currentVersionCode = 18,
                emulator = true,
            ),
        )
    }

    @Test
    fun emulatorsAreRecognized() {
        assertTrue(
            InstallPingLogic.isEmulator(
                fingerprint = "generic/sdk_gphone64_x86_64/userdebug",
                model = "sdk_gphone64_x86_64",
                hardware = "ranchu",
            ),
        )
        assertTrue(InstallPingLogic.isEmulator("google/emulator/user", "Pixel", "qcom"))
        assertTrue(InstallPingLogic.isEmulator("google/husky/user", "Pixel 8", "goldfish"))
        assertTrue(InstallPingLogic.isEmulator("google/husky/user", "sdk_gphone64_x86_64", "qcom"))
        assertFalse(InstallPingLogic.isEmulator("Unihertz/Titan2/user", "Titan 2", "mt6878"))
    }
}
