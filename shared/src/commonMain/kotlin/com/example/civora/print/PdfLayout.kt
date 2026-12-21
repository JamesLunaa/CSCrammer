package com.example.civora.print

import androidx.compose.ui.graphics.toArgb
import com.example.civora.domain.model.choiceLetter
import com.example.civora.print.PrintQuestion.Outcome
import com.example.civora.ui.theme.PaperBrand
import com.example.civora.ui.theme.PaperExpense
import com.example.civora.ui.theme.PaperExpenseTint
import com.example.civora.ui.theme.PaperIncome
import com.example.civora.ui.theme.PaperIncomeTint
import com.example.civora.ui.theme.PaperInk
import com.example.civora.ui.theme.PaperMutedInk
import com.example.civora.ui.theme.PaperRule

/** The static Archivo cuts bundled for PDF embedding (`files/pdf/`). */
enum class PdfFont(val file: String) {
    Regular("files/pdf/archivo_regular.ttf"),
    Bold("files/pdf/archivo_bold.ttf"),
    NarrowBold("files/pdf/archivo_narrow_bold.ttf"),
}

/** Text measuring, in points. */
fun interface PdfFonts {
    fun width(text: String, font: PdfFont, size: Float): Float
}

/** One page's drawing surface, in points, origin top-left, y downward. Colors are ARGB. */
interface PdfCanvas {
    fun text(text: String, x: Float, baseline: Float, font: PdfFont, size: Float, color: Int)
    fun roundRect(x: Float, y: Float, w: Float, h: Float, radius: Float, fill: Int?, stroke: Int?, strokeWidth: Float)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float)
}

/** Page sizes in points. Letter ("short bond") is the common size in the Philippines. */
enum class PaperSize(val width: Float, val height: Float) {
    Letter(612f, 792f),
    A4(595.28f, 841.89f),
}

/** A laid-out page: draw calls, without the footer (which needs the page count). */
class PdfPage internal constructor(internal val ops: List<(PdfCanvas) -> Unit>)

/**
 * Lays [doc] out on pages of [width] x [height] points and draws each through [drawPage], which
 * is called once per page with a canvas to draw on. Returns the page count.
 */
fun renderPdf(doc: PrintDoc, fonts: PdfFonts, width: Float, height: Float, drawPage: (draw: (PdfCanvas) -> Unit) -> Unit): Int {
    val pages = PdfLayout(fonts, width, height).layout(doc)
    pages.forEachIndexed { i, page ->
        drawPage { canvas ->
            page.ops.forEach { it(canvas) }
            footer(canvas, fonts, doc.title, i + 1, pages.size, width, height)
        }
    }
    return pages.size
}

private const val MARGIN = 48f
private const val FOOTER = 18f

private val INK = PaperInk.toArgb()
private val MUTED = PaperMutedInk.toArgb()
private val BRAND = PaperBrand.toArgb()
private val RULE = PaperRule.toArgb()
private val INCOME = PaperIncome.toArgb()
private val INCOME_TINT = PaperIncomeTint.toArgb()
private val EXPENSE = PaperExpense.toArgb()
private val EXPENSE_TINT = PaperExpenseTint.toArgb()

// Archivo's vertical metrics (units per em 1000): ascender 878, descender 210.
private const val ASCENT = 0.878f
private const val DESCENT = 0.210f

/** Baseline offset from the top of a line box of [lineHeight] for text of [size]. */
private fun baseline(size: Float, lineHeight: Float) = (lineHeight - size * (ASCENT + DESCENT)) / 2f + size * ASCENT

private fun footer(c: PdfCanvas, fonts: PdfFonts, title: String, page: Int, count: Int, w: Float, h: Float) {
    val y = h - MARGIN + FOOTER
    c.line(MARGIN, y - 12f, w - MARGIN, y - 12f, RULE, 0.5f)
    c.text("CSCrammer · $title", MARGIN, y, PdfFont.Regular, 8f, MUTED)
    val right = "Page $page of $count"
    c.text(right, w - MARGIN - fonts.width(right, PdfFont.Regular, 8f), y, PdfFont.Regular, 8f, MUTED)
}

/** An unbreakable strip of a block: its height (including any gap below) and how to draw it at (x, y). */
private class Row(val height: Float, val draw: PdfCanvas.(x: Float, y: Float) -> Unit)

/** Rows kept on one page when they fit; split between rows only when the block is taller than a page. */
private class Block(val rows: List<Row>, val spaceAfter: Float)

internal class PdfLayout(private val fonts: PdfFonts, private val pageWidth: Float, private val pageHeight: Float) {
    private val contentWidth = pageWidth - 2 * MARGIN
    private val top = MARGIN
    private val bottom = pageHeight - MARGIN - FOOTER

    fun layout(doc: PrintDoc): List<PdfPage> {
        val blocks = buildList {
            add(header(doc))
            doc.questions.forEach { add(question(it)) }
        }
        val pages = mutableListOf<MutableList<(PdfCanvas) -> Unit>>(mutableListOf())
        var y = top
        fun newPage() {
            pages += mutableListOf<(PdfCanvas) -> Unit>()
            y = top
        }
        for (block in blocks) {
            val h = block.rows.sumOf { it.height.toDouble() }.toFloat()
            if (y > top && y + h > bottom && h <= bottom - top) newPage()
            for (row in block.rows) {
                if (y > top && y + row.height > bottom) newPage()
                val at = y
                pages.last() += { c -> row.draw(c, MARGIN, at) }
                y += row.height
            }
            y += block.spaceAfter
        }
        return pages.map { PdfPage(it) }
    }

    // --- Blocks ---

    private fun header(doc: PrintDoc): Block {
        val rows = mutableListOf<Row>()
        rows += textRow("CSCrammer", PdfFont.Bold, 9f, 14f, BRAND)
        wrap(doc.title, PdfFont.Bold, 20f, contentWidth).forEach { rows += textRow(it, PdfFont.Bold, 20f, 26f, INK) }
        doc.subtitle?.let { rows += textRow(it, PdfFont.Regular, 10f, 16f, MUTED) }
        doc.score?.let { rows += textRow(it, PdfFont.NarrowBold, 15f, 22f, INK) }
        doc.verdict?.let { (text, passed) -> rows += textRow(text, PdfFont.Bold, 11f, 17f, if (passed) INCOME else EXPENSE) }
        rows += Row(14f) { x, y -> line(x, y + 7f, x + contentWidth, y + 7f, RULE, 0.75f) }
        return Block(rows, spaceAfter = 6f)
    }

    private fun question(q: PrintQuestion): Block {
        val indent = 26f
        val textX = indent
        val textWidth = contentWidth - indent
        val rows = mutableListOf<Row>()

        // Meta line, with the outcome on the right.
        val tag = when (q.outcome) {
            Outcome.Correct -> "Correct" to INCOME
            Outcome.Wrong -> "Wrong" to EXPENSE
            Outcome.NotAnswered -> "Not answered" to EXPENSE
            Outcome.Unmarked -> null
        }
        val tagWidth = tag?.let { fonts.width(it.first, PdfFont.Bold, 8.5f) + 12f } ?: 0f
        val meta = ellipsize(q.meta, PdfFont.Regular, 8.5f, textWidth - tagWidth)
        rows += Row(14f) { x, y ->
            val b = y + baseline(8.5f, 12f)
            text(meta, x + textX, b, PdfFont.Regular, 8.5f, MUTED)
            tag?.let { (label, color) ->
                text(label, x + contentWidth - fonts.width(label, PdfFont.Bold, 8.5f), b, PdfFont.Bold, 8.5f, color)
            }
        }

        // Question text; the number hangs in the left column of the first line.
        val lines = wrap(q.text, PdfFont.Regular, 11f, textWidth)
        lines.forEachIndexed { i, qLine ->
            val last = i == lines.lastIndex
            rows += Row(15f + if (last) 5f else 0f) { x, y ->
                val b = y + baseline(11f, 15f)
                if (i == 0) text("${q.number}.", x, b, PdfFont.Bold, 11f, INK)
                text(qLine, x + textX, b, PdfFont.Regular, 11f, INK)
            }
        }

        q.choices.forEachIndexed { i, choice -> rows += choiceRow(q, i, choice, indent) }

        if (q.revealed && q.explanation.isNotBlank()) {
            val ex = wrap(q.explanation, PdfFont.Regular, 9.5f, textWidth - 10f)
            rows += Row(16f) { x, y ->
                text("Explanation", x + textX + 10f, y + 3f + baseline(8.5f, 13f), PdfFont.Bold, 8.5f, MUTED)
            }
            ex.forEach { exLine ->
                rows += Row(13f) { x, y ->
                    line(x + textX + 2f, y, x + textX + 2f, y + 13f, RULE, 2f)
                    text(exLine, x + textX + 10f, y + baseline(9.5f, 13f), PdfFont.Regular, 9.5f, INK)
                }
            }
        }
        return Block(rows, spaceAfter = 14f)
    }

    private enum class Mark { Check, Cross }

    private fun choiceRow(q: PrintQuestion, index: Int, choice: String, indent: Float): Row {
        val isAnswer = index == q.answerIndex
        val isChosen = index == q.chosen
        // (label, mark, color, tint): your pick is green or red; the right answer is green if you missed it.
        val status = when {
            !q.revealed -> null
            isChosen && isAnswer -> Status("Your answer", Mark.Check, INCOME, INCOME_TINT)
            isChosen -> Status("Your answer", Mark.Cross, EXPENSE, EXPENSE_TINT)
            isAnswer -> Status("Correct answer", Mark.Check, INCOME, INCOME_TINT)
            else -> null
        }
        val size = 10f
        val lh = 13f
        val pad = 4f
        val letterCol = 18f
        val boxWidth = contentWidth - indent
        // Label text, plus the mark (6.5) and its gap (5) to the left of it, plus clear space before the choice text.
        val labelWidth = status?.let { fonts.width(it.label, PdfFont.Bold, 8.5f) + 11.5f + 12f } ?: 0f
        val textWidth = boxWidth - 10f - letterCol - labelWidth - 10f
        val lines = wrap(choice, PdfFont.Regular, size, textWidth)
        val boxHeight = lines.size * lh + 2 * pad
        val gap = 3f
        return Row(boxHeight + gap) { x, y ->
            val bx = x + indent
            roundRect(
                bx, y, boxWidth, boxHeight, 5f,
                fill = status?.tint,
                stroke = status?.color ?: RULE,
                strokeWidth = if (status != null) 1.2f else 0.6f,
            )
            val first = y + pad + baseline(size, lh)
            text(choiceLetter(index), bx + 10f, first, PdfFont.Bold, size, status?.color ?: INK)
            lines.forEachIndexed { i, cLine ->
                text(cLine, bx + 10f + letterCol, first + i * lh, PdfFont.Regular, size, INK)
            }
            status?.let { s ->
                val labelX = bx + boxWidth - 10f - fonts.width(s.label, PdfFont.Bold, 8.5f)
                text(s.label, labelX, first, PdfFont.Bold, 8.5f, s.color)
                val m = 6.5f
                val mx = labelX - 5f - m
                val my = first - m
                when (s.mark) {
                    Mark.Check -> {
                        line(mx, my + m * 0.55f, mx + m * 0.38f, my + m * 0.92f, s.color, 1.4f)
                        line(mx + m * 0.38f, my + m * 0.92f, mx + m, my + m * 0.05f, s.color, 1.4f)
                    }
                    Mark.Cross -> {
                        line(mx + m * 0.1f, my + m * 0.1f, mx + m * 0.9f, my + m * 0.9f, s.color, 1.4f)
                        line(mx + m * 0.9f, my + m * 0.1f, mx + m * 0.1f, my + m * 0.9f, s.color, 1.4f)
                    }
                }
            }
        }
    }

    private class Status(val label: String, val mark: Mark, val color: Int, val tint: Int)

    // --- Text ---

    private fun textRow(value: String, font: PdfFont, size: Float, lineHeight: Float, color: Int) =
        Row(lineHeight) { x, y -> text(value, x, y + baseline(size, lineHeight), font, size, color) }

    private fun ellipsize(text: String, font: PdfFont, size: Float, maxWidth: Float): String {
        if (fonts.width(text, font, size) <= maxWidth) return text
        var end = text.length
        while (end > 0 && fonts.width(text.take(end) + "…", font, size) > maxWidth) end--
        return text.take(end).trimEnd() + "…"
    }

    /** Greedy word wrap; keeps explicit line breaks and splits words longer than a line. */
    internal fun wrap(text: String, font: PdfFont, size: Float, maxWidth: Float): List<String> {
        val out = mutableListOf<String>()
        for (paragraph in text.replace("\r\n", "\n").split('\n')) {
            var line = ""
            for (word in paragraph.split(' ').filter { it.isNotEmpty() }) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (fonts.width(candidate, font, size) <= maxWidth) {
                    line = candidate
                    continue
                }
                if (line.isNotEmpty()) out += line
                line = word
                while (fonts.width(line, font, size) > maxWidth && line.length > 1) {
                    var cut = line.length - 1
                    while (cut > 1 && fonts.width(line.take(cut), font, size) > maxWidth) cut--
                    out += line.take(cut)
                    line = line.drop(cut)
                }
            }
            out += line
        }
        return out
    }
}
