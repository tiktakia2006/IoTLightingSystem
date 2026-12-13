package ua.kpi.release

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import java.io.ByteArrayInputStream
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import ua.kpi.common.AppInfo

@Suppress("DEPRECATION")
private const val LEGACY_SIGNATURES_FLAG = PackageManager.GET_SIGNATURES

object AndroidBuildReader {

    fun read(context: Context): BuildSnapshot {
        val app = context.applicationContext
        val signingFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            LEGACY_SIGNATURES_FLAG
        }
        val info = AppInfo.packageInfo(app, PackageManager.GET_PERMISSIONS or signingFlag) ?: PackageInfo()
        val applicationInfo = app.applicationInfo
        val certificate = firstCertificate(info)
        return BuildSnapshot(
            appName = applicationInfo.loadLabel(app.packageManager).toString(),
            packageName = app.packageName,
            versionName = info.versionName.orEmpty(),
            versionCode = PackageInfoCompat.getLongVersionCode(info),
            minSdk = applicationInfo.minSdkVersion,
            targetSdk = applicationInfo.targetSdkVersion,
            deviceSdk = Build.VERSION.SDK_INT,
            deviceRelease = Build.VERSION.RELEASE.orEmpty(),
            deviceModel = listOf(Build.MANUFACTURER, Build.MODEL).filter { !it.isNullOrBlank() }.joinToString(" "),
            debuggable = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
            signing = SigningClassifier.kindOf(certificate?.subjectX500Principal?.name),
            signingFingerprint = certificate?.let { SigningClassifier.fingerprint(it.encoded) },
            installedAtMs = info.firstInstallTime,
            updatedAtMs = info.lastUpdateTime,
            permissions = permissions(info, app.packageName),
            backupAllowed = applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0,
            kotlinVersion = KotlinVersion.CURRENT.toString()
        )
    }

    private fun permissions(info: PackageInfo, ownPackage: String): List<PermissionState> {
        val names = info.requestedPermissions ?: return emptyList()
        val flags = info.requestedPermissionsFlags
        return names.indices
            .filter { !names[it].startsWith(ownPackage) }
            .map { index ->
                val granted = flags != null &&
                    index < flags.size &&
                    flags[index] and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0
                PermissionState(names[index], granted)
            }
            .sortedBy { it.name }
    }

    private fun firstCertificate(info: PackageInfo): X509Certificate? {
        val encoded = signatureBytes(info).firstOrNull() ?: return null
        return try {
            CertificateFactory.getInstance("X.509")
                .generateCertificate(ByteArrayInputStream(encoded)) as? X509Certificate
        } catch (e: CertificateException) {
            null
        }
    }

    private fun signatureBytes(info: PackageInfo): List<ByteArray> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signing = info.signingInfo ?: return emptyList()
            val signatures = if (signing.hasMultipleSigners()) {
                signing.apkContentsSigners
            } else {
                signing.signingCertificateHistory
            }
            return signatures?.map { it.toByteArray() }.orEmpty()
        }
        @Suppress("DEPRECATION")
        return info.signatures?.map { it.toByteArray() }.orEmpty()
    }
}
