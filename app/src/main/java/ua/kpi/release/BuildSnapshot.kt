package ua.kpi.release

import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import ua.kpi.diagnostics.CheckResult

enum class SigningKind(val title: String) {
    DEBUG("Debug-ключ Android"),
    RELEASE("Власний ключ"),
    UNKNOWN("Невідомо")
}

data class PermissionState(val name: String, val granted: Boolean) {
    val shortName: String
        get() = name.substringAfterLast('.')
}

data class BuildSnapshot(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val deviceSdk: Int,
    val deviceRelease: String,
    val deviceModel: String,
    val debuggable: Boolean,
    val signing: SigningKind,
    val signingFingerprint: String?,
    val installedAtMs: Long,
    val updatedAtMs: Long,
    val permissions: List<PermissionState>,
    val backupAllowed: Boolean,
    val kotlinVersion: String
) {
    val buildType: String
        get() = if (debuggable) "Debug" else "Release"
}

data class ReleaseCheck(val id: String, val title: String, val result: CheckResult)

data class SelfCheckSummary(val passed: Int, val warnings: Int, val failed: Int) {
    val total: Int
        get() = passed + warnings + failed
}

enum class Readiness(val title: String) {
    READY("Готово до публікації"),
    WITH_WARNINGS("Є зауваження"),
    BLOCKED("Публікація заблокована")
}

object SigningClassifier {
    fun kindOf(subject: String?): SigningKind = when {
        subject.isNullOrBlank() -> SigningKind.UNKNOWN
        subject.contains("CN=Android Debug", ignoreCase = true) -> SigningKind.DEBUG
        else -> SigningKind.RELEASE
    }

    fun fingerprint(encoded: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(encoded)
            .joinToString(":") { "%02X".format(it.toInt() and 0xFF) }
}

object BuildInfoRows {
    private val formatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

    fun date(millis: Long, zone: ZoneId): String =
        if (millis <= 0L) "невідомо" else formatter.format(Instant.ofEpochMilli(millis).atZone(zone))

    fun application(snapshot: BuildSnapshot, zone: ZoneId): List<Pair<String, String>> = listOf(
        "Назва" to snapshot.appName,
        "Пакет" to snapshot.packageName,
        "Версія" to snapshot.versionName,
        "Код версії" to snapshot.versionCode.toString(),
        "Тип збірки" to snapshot.buildType,
        "Мінімальна версія Android" to "API " + snapshot.minSdk,
        "Цільова версія Android" to "API " + snapshot.targetSdk,
        "Kotlin (середовище виконання)" to snapshot.kotlinVersion,
        "Підпис" to snapshot.signing.title,
        "Встановлено" to date(snapshot.installedAtMs, zone),
        "Оновлено" to date(snapshot.updatedAtMs, zone)
    )

    fun device(snapshot: BuildSnapshot): List<Pair<String, String>> = listOf(
        "Модель" to snapshot.deviceModel,
        "Android" to snapshot.deviceRelease + " (API " + snapshot.deviceSdk + ")"
    )
}
