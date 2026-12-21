package com.example.civora.print

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.roundToInt

/** Typefaces for the bundled static Archivo cuts. Android falls back to system fonts for missing glyphs. */
internal class AndroidPdfFonts(private val typefaces: Map<PdfFont, Typeface>) : PdfFonts {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { fontFeatureSettings = NO_LIGATURES }

    fun typeface(font: PdfFont): Typeface = typefaces.getValue(font)

    @Synchronized
    override fun width(text: String, font: PdfFont, size: Float): Float {
        paint.typeface = typeface(font)
        paint.textSize = size
        return paint.measureText(text)
    }

    companion object {
        /**
         * Ligature glyphs (e.g. "ffi") have no text mapping in the PDF, so search and copy would read
         * "official" as "o cial". PDFBox on desktop doesn't form ligatures either.
         */
        const val NO_LIGATURES = "'liga' 0, 'clig' 0"

        private val mutex = Mutex()
        private var cached: AndroidPdfFonts? = null

        /** Typeface needs a file, so the font bytes are copied to the cache dir once per process. */
        suspend fun get(context: Context): AndroidPdfFonts = mutex.withLock {
            cached ?: run {
                val dir = File(context.cacheDir, "pdf-fonts").apply { mkdirs() }
                val faces = loadPdfFontBytes().mapValues { (font, bytes) ->
                    val file = File(dir, font.file.substringAfterLast('/'))
                    if (!file.exists() || file.length() != bytes.size.toLong()) file.writeBytes(bytes)
                    Typeface.createFromFile(file)
                }
                AndroidPdfFonts(faces).also { cached = it }
            }
        }
    }
}

private class AndroidPdfCanvas(private val canvas: Canvas, private val fonts: AndroidPdfFonts) : PdfCanvas {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    override fun text(text: String, x: Float, baseline: Float, font: PdfFont, size: Float, color: Int) {
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.FILL
        paint.typeface = fonts.typeface(font)
        paint.textSize = size
        paint.color = color
        paint.fontFeatureSettings = AndroidPdfFonts.NO_LIGATURES
        canvas.drawText(text, x, baseline, paint)
    }

    override fun roundRect(x: Float, y: Float, w: Float, h: Float, radius: Float, fill: Int?, stroke: Int?, strokeWidth: Float) {
        rect.set(x, y, x + w, y + h)
        paint.reset()
        paint.isAntiAlias = true
        fill?.let {
            paint.style = Paint.Style.FILL
            paint.color = it
            canvas.drawRoundRect(rect, radius, radius, paint)
        }
        stroke?.let {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = strokeWidth
            paint.color = it
            canvas.drawRoundRect(rect, radius, radius, paint)
        }
    }

    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float) {
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = color
        canvas.drawLine(x1, y1, x2, y2, paint)
    }
}

internal class RenderedPdf(val bytes: ByteArray, val pages: Int)

/** Renders [doc] to PDF bytes on pages of [width] x [height] points. */
internal fun renderAndroidPdf(doc: PrintDoc, fonts: AndroidPdfFonts, width: Float, height: Float): RenderedPdf {
    val pdf = PdfDocument()
    try {
        var number = 1
        val pages = renderPdf(doc, fonts, width, height) { draw ->
            val info = PdfDocument.PageInfo.Builder(width.roundToInt(), height.roundToInt(), number++).create()
            val page = pdf.startPage(info)
            draw(AndroidPdfCanvas(page.canvas, fonts))
            pdf.finishPage(page)
        }
        val out = ByteArrayOutputStream()
        pdf.writeTo(out)
        return RenderedPdf(out.toByteArray(), pages)
    } finally {
        pdf.close()
    }
}
