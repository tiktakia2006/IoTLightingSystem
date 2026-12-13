package ua.kpi.diagnostics

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.ConnectivityManager
import androidx.core.app.NotificationManagerCompat
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import ua.kpi.attachments.FileTypes
import ua.kpi.attachments.PhotoProcessor
import ua.kpi.common.Sharing
import ua.kpi.reports.PdfPreview
import ua.kpi.reports.PdfReportWriter
import ua.kpi.reports.ReportBlock
import ua.kpi.reports.ReportDocument

class EnvironmentChecks(private val context: Context) {

    private fun check(id: String, title: String, run: () -> CheckResult) =
        SelfCheck(id, CheckGroup.ENVIRONMENT, title, run)

    private fun workDir(): File = File(context.cacheDir, "selfcheck").apply { mkdirs() }

    fun all(): List<SelfCheck> = listOf(
        check("env.storage", "Сховище кешу доступне для запису") {
            try {
                val file = File(workDir(), "probe.bin")
                file.writeBytes(ByteArray(1024) { 1 })
                val ok = file.readBytes().size == 1024
                file.delete()
                if (ok) CheckResult.passed("Запис і читання 1 КБ") else CheckResult.failed("Розмір файлу не збігається")
            } catch (e: IOException) {
                CheckResult.failed("Не вдалося записати файл")
            }
        },
        check("env.space", "Достатньо вільного місця") {
            val free = context.filesDir.usableSpace
            if (free >= MIN_FREE_BYTES) {
                CheckResult.passed("Вільно " + FileTypes.formatSize(free))
            } else {
                CheckResult.warning("Лишилось лише " + FileTypes.formatSize(free))
            }
        },
        check("env.provider", "FileProvider видає адреси файлів") {
            try {
                val uri = Sharing.uriFor(context, File(context.filesDir, "reports/probe.pdf"))
                CheckResult.passed(uri.toString())
            } catch (e: IllegalArgumentException) {
                CheckResult.failed("Папка не описана в file_paths.xml")
            }
        },
        check("env.notifications", "Сповіщення дозволені") {
            if (NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                CheckResult.passed("Сповіщення увімкнені")
            } else {
                CheckResult.warning("Сповіщення вимкнені: попередження про аварії не показуватимуться")
            }
        },
        check("env.sensors", "Датчики пристрою") {
            val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val count = manager?.getSensorList(Sensor.TYPE_ALL)?.size ?: 0
            if (count > 0) CheckResult.passed("Датчиків: $count") else CheckResult.warning("Датчиків не знайдено, діятиме симуляція")
        },
        check("env.battery", "Батарея читається") {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra("level", -1) ?: -1
            if (level >= 0) CheckResult.passed("Заряд: $level%") else CheckResult.warning("Не вдалося прочитати стан батареї")
        },
        check("env.network", "Мережа") {
            val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            if (manager?.activeNetwork != null) {
                CheckResult.passed("Підключення є")
            } else {
                CheckResult.warning("Немає мережі: застосунок працює офлайн")
            }
        },
        check("env.pdf", "Генерація й читання PDF") {
            try {
                val file = File(workDir(), "probe.pdf")
                val document = ReportDocument("Перевірка", "", "", "", listOf(ReportBlock.Paragraph("Тестовий абзац")))
                file.outputStream().use { PdfReportWriter.write(document, it) }
                val head = file.readBytes().take(4).map { it.toInt().toChar() }.joinToString("")
                val pages = PdfPreview.pageCount(file)
                file.delete()
                if (head == "%PDF" && pages == 1) {
                    CheckResult.passed("Один аркуш, заголовок %PDF")
                } else {
                    CheckResult.failed("Заголовок: $head, сторінок: $pages")
                }
            } catch (e: IOException) {
                CheckResult.failed("Не вдалося створити PDF")
            }
        },
        check("env.photo", "Обробка зображень") {
            val bitmap = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(0xFF336699.toInt())
            val stream = ByteArrayOutputStream()
            val encoded = bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)
            bitmap.recycle()
            val processed = if (encoded) PhotoProcessor.process(stream.toByteArray()) else null
            if (processed != null && processed.bytes.isNotEmpty()) {
                CheckResult.passed("JPEG ${processed.bytes.size} Б")
            } else {
                CheckResult.failed("Зображення не оброблено")
            }
        }
    )

    companion object {
        const val MIN_FREE_BYTES = 50L * 1024 * 1024
    }
}
