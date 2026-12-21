package com.example.civora.print

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType0Font
import java.awt.Color

/** Archivo cuts embedded (subset) into one PDFBox document. */
internal class PdfBoxFonts(document: PDDocument, bytes: Map<PdfFont, ByteArray>) : PdfFonts {
    private val fonts = bytes.mapValues { (_, data) -> PDType0Font.load(document, data.inputStream(), true) }
    private val supported = HashMap<Pair<PdfFont, Int>, Boolean>()

    fun font(font: PdfFont): PDType0Font = fonts.getValue(font)

    /**
     * PDFBox throws on characters the font lacks (custom questions may hold anything, e.g. emoji),
     * so those become "?"; tabs, controls and special spaces (the JDK puts U+202F before "AM")
     * become plain spaces.
     */
    fun clean(text: String, font: PdfFont): String {
        val pd = font(font)
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            i += Character.charCount(cp)
            when {
                Character.isISOControl(cp) || Character.isSpaceChar(cp) -> out.append(' ')
                supported.getOrPut(font to cp) { runCatching { pd.encode(String(Character.toChars(cp))) }.isSuccess } ->
                    out.appendCodePoint(cp)
                else -> out.append('?')
            }
        }
        return out.toString()
    }

    override fun width(text: String, font: PdfFont, size: Float): Float =
        font(font).getStringWidth(clean(text, font)) / 1000f * size
}

private class PdfBoxCanvas(
    private val stream: PDPageContentStream,
    private val pageHeight: Float,
    private val fonts: PdfBoxFonts,
) : PdfCanvas {
    private fun flip(y: Float) = pageHeight - y

    override fun text(text: String, x: Float, baseline: Float, font: PdfFont, size: Float, color: Int) {
        stream.beginText()
        stream.setFont(fonts.font(font), size)
        stream.setNonStrokingColor(Color(color, true))
        stream.newLineAtOffset(x, flip(baseline))
        stream.showText(fonts.clean(text, font))
        stream.endText()
    }

    override fun roundRect(x: Float, y: Float, w: Float, h: Float, radius: Float, fill: Int?, stroke: Int?, strokeWidth: Float) {
        if (fill == null && stroke == null) return
        fill?.let { stream.setNonStrokingColor(Color(it, true)) }
        stroke?.let {
            stream.setStrokingColor(Color(it, true))
            stream.setLineWidth(strokeWidth)
        }
        // Rounded rectangle from four Bézier corners (k = 0.5523 approximates a quarter circle).
        val r = radius.coerceAtMost(minOf(w, h) / 2)
        val k = 0.5523f * r
        val left = x
        val right = x + w
        val top = flip(y)
        val bottom = flip(y + h)
        stream.moveTo(left + r, top)
        stream.lineTo(right - r, top)
        stream.curveTo(right - r + k, top, right, top - r + k, right, top - r)
        stream.lineTo(right, bottom + r)
        stream.curveTo(right, bottom + r - k, right - r + k, bottom, right - r, bottom)
        stream.lineTo(left + r, bottom)
        stream.curveTo(left + r - k, bottom, left, bottom + r - k, left, bottom + r)
        stream.lineTo(left, top - r)
        stream.curveTo(left, top - r + k, left + r - k, top, left + r, top)
        stream.closePath()
        when {
            fill != null && stroke != null -> stream.fillAndStroke()
            fill != null -> stream.fill()
            else -> stream.stroke()
        }
    }

    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float) {
        stream.setStrokingColor(Color(color, true))
        stream.setLineWidth(width)
        stream.setLineCapStyle(1)
        stream.moveTo(x1, flip(y1))
        stream.lineTo(x2, flip(y2))
        stream.stroke()
    }
}

/** Builds the PDF in memory. The caller saves or prints it, then closes it. */
internal fun buildPdfBoxDocument(doc: PrintDoc, fontBytes: Map<PdfFont, ByteArray>, paper: PaperSize): PDDocument {
    val document = PDDocument()
    try {
        val fonts = PdfBoxFonts(document, fontBytes)
        renderPdf(doc, fonts, paper.width, paper.height) { draw ->
            val page = PDPage(PDRectangle(paper.width, paper.height))
            document.addPage(page)
            PDPageContentStream(document, page).use { draw(PdfBoxCanvas(it, paper.height, fonts)) }
        }
        document.documentInformation.title = doc.title
        document.documentInformation.creator = "CSCrammer"
        return document
    } catch (e: Throwable) {
        document.close()
        throw e
    }
}
