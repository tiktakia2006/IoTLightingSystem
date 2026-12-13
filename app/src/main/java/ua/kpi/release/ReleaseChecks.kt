package ua.kpi.release

import ua.kpi.diagnostics.CheckResult
import ua.kpi.diagnostics.CheckStatus

object ReleaseChecks {
    const val PLAY_TARGET_SDK = 36
    const val MIN_FREE_BYTES = 50L * 1024L * 1024L

    private val versionNamePattern = Regex("""\d+(\.\d+){1,2}([-+][0-9A-Za-z.]+)?""")

    private val reviewedPermissions = setOf(
        "READ_SMS", "SEND_SMS", "RECEIVE_SMS", "READ_CALL_LOG", "WRITE_CALL_LOG",
        "READ_CONTACTS", "WRITE_CONTACTS", "RECORD_AUDIO", "READ_EXTERNAL_STORAGE",
        "WRITE_EXTERNAL_STORAGE", "MANAGE_EXTERNAL_STORAGE", "SYSTEM_ALERT_WINDOW",
        "REQUEST_INSTALL_PACKAGES", "QUERY_ALL_PACKAGES", "ACCESS_BACKGROUND_LOCATION"
    )

    fun evaluate(
        snapshot: BuildSnapshot,
        freeBytes: Long,
        selfCheck: SelfCheckSummary?
    ): List<ReleaseCheck> = listOf(
        buildType(snapshot),
        signing(snapshot),
        version(snapshot),
        targetSdk(snapshot),
        permissions(snapshot),
        storage(freeBytes),
        selfCheck(selfCheck)
    )

    fun readiness(checks: List<ReleaseCheck>): Readiness = when {
        checks.any { it.result.status == CheckStatus.FAILED } -> Readiness.BLOCKED
        checks.any { it.result.status == CheckStatus.WARNING } -> Readiness.WITH_WARNINGS
        else -> Readiness.READY
    }

    private fun buildType(s: BuildSnapshot): ReleaseCheck = ReleaseCheck(
        "build.type",
        "Тип збірки",
        if (s.debuggable) {
            CheckResult.warning("Це debug-збірка. Для магазину потрібна release з R8")
        } else {
            CheckResult.passed("Release-збірка без прапорця debuggable")
        }
    )

    private fun signing(s: BuildSnapshot): ReleaseCheck {
        val result = when (s.signing) {
            SigningKind.RELEASE -> CheckResult.passed("SHA-256: " + (s.signingFingerprint ?: "невідомо"))
            SigningKind.DEBUG ->
                if (s.debuggable) {
                    CheckResult.warning("Підписано debug-ключем, що нормально для розробки")
                } else {
                    CheckResult.failed("Release підписано debug-ключем. Налаштуйте keystore.properties")
                }
            SigningKind.UNKNOWN -> CheckResult.warning("Не вдалося прочитати сертифікат підпису")
        }
        return ReleaseCheck("build.signing", "Підпис пакета", result)
    }

    private fun version(s: BuildSnapshot): ReleaseCheck {
        val label = s.versionName + " (" + s.versionCode + ")"
        val result = when {
            s.versionCode <= 0L -> CheckResult.failed("Код версії має бути додатним")
            !versionNamePattern.matches(s.versionName) ->
                CheckResult.failed("Назва версії \"" + s.versionName + "\" не схожа на 1.0 або 1.0.0")
            else -> CheckResult.passed(label)
        }
        return ReleaseCheck("build.version", "Версія застосунку", result)
    }

    private fun targetSdk(s: BuildSnapshot): ReleaseCheck = ReleaseCheck(
        "build.target",
        "Цільова версія Android",
        if (s.targetSdk >= PLAY_TARGET_SDK) {
            CheckResult.passed("targetSdk " + s.targetSdk)
        } else {
            CheckResult.failed("targetSdk " + s.targetSdk + ", рекомендовано не менше " + PLAY_TARGET_SDK)
        }
    )

    private fun permissions(s: BuildSnapshot): ReleaseCheck {
        val reviewed = s.permissions.filter { it.shortName in reviewedPermissions }
        val granted = s.permissions.count { it.granted }
        val summary = "Оголошено " + s.permissions.size + ", надано зараз " + granted
        val result = if (reviewed.isEmpty()) {
            CheckResult.passed(summary)
        } else {
            CheckResult.warning(
                summary + ". Потребують пояснення в Play Console: " + reviewed.joinToString { it.shortName }
            )
        }
        return ReleaseCheck("build.permissions", "Дозволи", result)
    }

    private fun storage(freeBytes: Long): ReleaseCheck = ReleaseCheck(
        "env.space",
        "Вільне місце на пристрої",
        if (freeBytes >= MIN_FREE_BYTES) {
            CheckResult.passed((freeBytes / (1024L * 1024L)).toString() + " МБ вільно")
        } else {
            CheckResult.warning("Лишилось лише " + (freeBytes / (1024L * 1024L)) + " МБ")
        }
    )

    private fun selfCheck(summary: SelfCheckSummary?): ReleaseCheck {
        val result = when {
            summary == null -> CheckResult.warning("Самоперевірку ще не запускали")
            summary.failed > 0 -> CheckResult.failed(summary.failed.toString() + " з " + summary.total + " перевірок не пройдено")
            summary.warnings > 0 -> CheckResult.warning(summary.warnings.toString() + " попереджень із " + summary.total)
            else -> CheckResult.passed(summary.total.toString() + " перевірок пройдено")
        }
        return ReleaseCheck("quality.selfcheck", "Самоперевірка застосунку", result)
    }
}

object ReleaseReport {
    fun text(
        snapshot: BuildSnapshot,
        checks: List<ReleaseCheck>,
        generatedAt: String,
        zone: java.time.ZoneId
    ): String = buildString {
        appendLine("Звіт готовності до релізу")
        appendLine("Сформовано: " + generatedAt)
        appendLine()
        BuildInfoRows.application(snapshot, zone).forEach { (label, value) ->
            appendLine(label + ": " + value)
        }
        appendLine()
        appendLine("Перевірки")
        checks.forEach { check ->
            val marker = when (check.result.status) {
                CheckStatus.PASSED -> "[OK]"
                CheckStatus.WARNING -> "[УВАГА]"
                CheckStatus.FAILED -> "[ПОМИЛКА]"
            }
            appendLine(marker + " " + check.title + ": " + check.result.detail)
        }
        appendLine()
        append("Підсумок: " + ReleaseChecks.readiness(checks).title)
    }
}

data class BuildCommand(val title: String, val command: String)

object ReleaseGuide {
    val commands: List<BuildCommand> = listOf(
        BuildCommand("Unit-тести", "./gradlew testDebugUnitTest"),
        BuildCommand("UI-тести на пристрої", "./gradlew connectedDebugAndroidTest"),
        BuildCommand("Статичний аналіз", "./gradlew lintRelease"),
        BuildCommand("Debug APK", "./gradlew assembleDebug"),
        BuildCommand("Release APK", "./gradlew assembleRelease"),
        BuildCommand("Release AAB для Google Play", "./gradlew bundleRelease"),
        BuildCommand(
            "Створення ключа підпису",
            "keytool -genkeypair -v -keystore release.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000"
        )
    )

    fun asText(): String = commands.joinToString("\n\n") { "# " + it.title + "\n" + it.command }
}
