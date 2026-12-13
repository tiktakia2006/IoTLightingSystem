package ua.kpi.reports

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.IOException
import java.io.OutputStream

class PaintTextMeasurer : TextMeasurer {
    private val regular = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    private val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    override fun width(text: String, sizePt: Float, bold: Boolean): Float {
        val paint = if (bold) this.bold else regular
        paint.textSize = sizePt
        return paint.measureText(text)
    }
}

object PdfReportWriter {

    private val REGULAR: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    private val BOLD: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

    fun write(document: ReportDocument, out: OutputStream, spec: PageSpec = PageSpec()): Int {
        val layouts = ReportLayouter(spec, PaintTextMeasurer()).layout(document)
        val pdf = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        try {
            layouts.forEach { layout ->
                val info = PdfDocument.PageInfo.Builder(spec.width.toInt(), spec.height.toInt(), layout.number).create()
                val page = pdf.startPage(info)
                val items = layout.items + ReportChrome.items(spec, document, layout.number, layouts.size)
                items.forEach { draw(page.canvas, it, paint) }
                pdf.finishPage(page)
            }
            pdf.writeTo(out)
        } finally {
            pdf.close()
        }
        return layouts.size
    }

    private fun draw(canvas: Canvas, item: DrawItem, paint: Paint) {
        paint.reset()
        paint.isAntiAlias = true
        when (item) {
            is DrawItem.Text -> {
                paint.color = item.colorArgb
                paint.textSize = item.sizePt
                paint.typeface = if (item.bold) BOLD else REGULAR
                paint.textAlign = when (item.align) {
                    TextAlign.LEFT -> Paint.Align.LEFT
                    TextAlign.RIGHT -> Paint.Align.RIGHT
                    TextAlign.CENTER -> Paint.Align.CENTER
                }
                canvas.drawText(item.text, item.x, item.baseline, paint)
            }
            is DrawItem.Line -> {
                paint.color = item.colorArgb
                paint.strokeWidth = item.widthPt
                canvas.drawLine(item.x1, item.y1, item.x2, item.y2, paint)
            }
            is DrawItem.Rect -> {
                paint.color = item.fillArgb
                paint.style = Paint.Style.FILL
                canvas.drawRect(item.x, item.y, item.x + item.width, item.y + item.height, paint)
            }
        }
    }
}

object PdfPreview {

    fun pageCount(file: File): Int =
        try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer -> renderer.pageCount }
            }
        } catch (e: IOException) {
            0
        } catch (e: SecurityException) {
            0
        }

    fun renderPage(file: File, index: Int, widthPx: Int): Bitmap? =
        try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    if (index < 0 || index >= renderer.pageCount) {
                        null
                    } else {
                        renderer.openPage(index).use { page ->
                            val scale = widthPx.toFloat() / page.width
                            val height = (page.height * scale).toInt().coerceAtLeast(1)
                            val bitmap = Bitmap.createBitmap(widthPx, height, Bitmap.Config.ARGB_8888)
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmap
                        }
                    }
                }
            }
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        }
}
