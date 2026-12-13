package ua.kpi.practical_example_27

import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.diagnostics.CheckStatus
import ua.kpi.release.BuildInfoRows
import ua.kpi.release.BuildSnapshot
import ua.kpi.release.PermissionState
import ua.kpi.release.Readiness
import ua.kpi.release.ReleaseChecks
import ua.kpi.release.ReleaseGuide
import ua.kpi.release.ReleaseReport
import ua.kpi.release.SelfCheckSummary
import ua.kpi.release.SigningClassifier
import ua.kpi.release.SigningKind

class ReleaseChecksTest {

    private fun snapshot(
        debuggable: Boolean = false,
        signing: SigningKind = SigningKind.RELEASE,
        versionName: String = "6.0",
        versionCode: Long = 6L,
        targetSdk: Int = 36,
        permissions: List<PermissionState> = listOf(
            PermissionState("android.permission.INTERNET", true),
            PermissionState("android.permission.POST_NOTIFICATIONS", false)
        )
    ) = BuildSnapshot(
        appName = "Система освітлення з IoT",
        packageName = "ua.kpi.iot_lighting_system",
        versionName = versionName,
        versionCode = versionCode,
        minSdk = 26,
        targetSdk = targetSdk,
        deviceSdk = 35,
        deviceRelease = "15",
        deviceModel = "Pixel",
        debuggable = debuggable,
        signing = signing,
        signingFingerprint = "AA:BB",
        installedAtMs = 0L,
        updatedAtMs = 1_700_000_000_000L,
        permissions = permissions,
        backupAllowed = true,
        kotlinVersion = "2.0.20"
    )

    private fun status(checks: List<ua.kpi.release.ReleaseCheck>, id: String): CheckStatus =
        checks.first { it.id == id }.result.status

    private val healthy = SelfCheckSummary(passed = 10, warnings = 0, failed = 0)
    private val enough = ReleaseChecks.MIN_FREE_BYTES

    @Test
    fun aSignedReleaseBuildIsReady() {
        val checks = ReleaseChecks.evaluate(snapshot(), enough, healthy)
        assertTrue(checks.all { it.result.status == CheckStatus.PASSED })
        assertEquals(Readiness.READY, ReleaseChecks.readiness(checks))
    }

    @Test
    fun aDebugBuildOnlyWarns() {
        val checks = ReleaseChecks.evaluate(snapshot(debuggable = true, signing = SigningKind.DEBUG), enough, healthy)
        assertEquals(CheckStatus.WARNING, status(checks, "build.type"))
        assertEquals(CheckStatus.WARNING, status(checks, "build.signing"))
        assertEquals(Readiness.WITH_WARNINGS, ReleaseChecks.readiness(checks))
    }

    @Test
    fun aReleaseSignedWithTheDebugKeyBlocksPublishing() {
        val checks = ReleaseChecks.evaluate(snapshot(signing = SigningKind.DEBUG), enough, healthy)
        assertEquals(CheckStatus.FAILED, status(checks, "build.signing"))
        assertEquals(Readiness.BLOCKED, ReleaseChecks.readiness(checks))
    }

    @Test
    fun versionIsValidated() {
        assertEquals(CheckStatus.FAILED, status(ReleaseChecks.evaluate(snapshot(versionCode = 0L), enough, healthy), "build.version"))
        assertEquals(CheckStatus.FAILED, status(ReleaseChecks.evaluate(snapshot(versionName = "beta"), enough, healthy), "build.version"))
        assertEquals(CheckStatus.PASSED, status(ReleaseChecks.evaluate(snapshot(versionName = "1.2.3"), enough, healthy), "build.version"))
    }

    @Test
    fun oldTargetSdkFails() {
        val checks = ReleaseChecks.evaluate(snapshot(targetSdk = ReleaseChecks.PLAY_TARGET_SDK - 1), enough, healthy)
        assertEquals(CheckStatus.FAILED, status(checks, "build.target"))
    }

    @Test
    fun reviewedPermissionsAreFlagged() {
        val risky = snapshot(permissions = listOf(PermissionState("android.permission.READ_SMS", false)))
        val result = ReleaseChecks.evaluate(risky, enough, healthy).first { it.id == "build.permissions" }.result
        assertEquals(CheckStatus.WARNING, result.status)
        assertTrue(result.detail.contains("READ_SMS"))
    }

    @Test
    fun lowStorageWarns() {
        val checks = ReleaseChecks.evaluate(snapshot(), 1024L, healthy)
        assertEquals(CheckStatus.WARNING, status(checks, "env.space"))
    }

    @Test
    fun selfCheckResultDrivesItsRow() {
        assertEquals(CheckStatus.WARNING, status(ReleaseChecks.evaluate(snapshot(), enough, null), "quality.selfcheck"))
        assertEquals(CheckStatus.WARNING, status(ReleaseChecks.evaluate(snapshot(), enough, SelfCheckSummary(9, 1, 0)), "quality.selfcheck"))
        assertEquals(CheckStatus.FAILED, status(ReleaseChecks.evaluate(snapshot(), enough, SelfCheckSummary(9, 0, 1)), "quality.selfcheck"))
    }

    @Test
    fun debugSubjectsAreRecognised() {
        assertEquals(SigningKind.DEBUG, SigningClassifier.kindOf("C=US,O=Android,CN=Android Debug"))
        assertEquals(SigningKind.RELEASE, SigningClassifier.kindOf("CN=KPI Lighting,O=KPI"))
        assertEquals(SigningKind.UNKNOWN, SigningClassifier.kindOf(null))
        assertEquals(SigningKind.UNKNOWN, SigningClassifier.kindOf(" "))
    }

    @Test
    fun fingerprintIsColonSeparatedUpperCaseHex() {
        val value = SigningClassifier.fingerprint(byteArrayOf(1, 2, 3))
        assertEquals(32 * 3 - 1, value.length)
        assertTrue(Regex("([0-9A-F]{2}:){31}[0-9A-F]{2}").matches(value))
    }

    @Test
    fun dateAndPermissionNamesAreFormatted() {
        assertEquals("14.11.2023 22:13", BuildInfoRows.date(1_700_000_000_000L, ZoneOffset.UTC))
        assertEquals("невідомо", BuildInfoRows.date(0L, ZoneOffset.UTC))
        assertEquals("INTERNET", PermissionState("android.permission.INTERNET", true).shortName)
    }

    @Test
    fun reportListsEveryCheckAndTheVerdict() {
        val snapshot = snapshot()
        val checks = ReleaseChecks.evaluate(snapshot, enough, null)
        val text = ReleaseReport.text(snapshot, checks, "07.12.2026 10:00", ZoneOffset.UTC)
        checks.forEach { assertTrue(text.contains(it.title)) }
        assertTrue(text.contains("[УВАГА] Самоперевірка застосунку"))
        assertTrue(text.contains("Версія: 6.0"))
        assertTrue(text.endsWith(Readiness.WITH_WARNINGS.title))
    }

    @Test
    fun buildGuideCoversApkAndBundle() {
        val text = ReleaseGuide.asText()
        assertTrue(text.contains("assembleRelease"))
        assertTrue(text.contains("bundleRelease"))
        assertTrue(text.contains("keytool"))
    }
}
