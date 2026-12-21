package com.example.civora.print

import com.example.civora.data.db.SessionEntity
import com.example.civora.domain.ResultItem
import com.example.civora.domain.model.Difficulty
import com.example.civora.domain.model.Question
import com.example.civora.domain.model.Subject
import kotlinx.coroutines.runBlocking
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PdfRenderTest {
    private val fonts = runBlocking { loadPdfFontBytes() }

    /** Rendered PDFs land here for a look by eye (`build/print-preview`). */
    private val outDir = File("build/print-preview").apply { mkdirs() }

    private fun q(id: Int, text: String = "Which of these is the capital of the Philippines?", explanation: String = "Manila is the capital.") =
        Question(
            id = id,
            subject = Subject.GeneralInfo,
            topic = "Philippine government and public administration",
            difficulty = Difficulty.Medium,
            text = text,
            choices = listOf("Quezon City", "Manila", "Cebu City", "Davao City, which is the largest city by land area in the country"),
            answerIndex = 1,
            explanation = explanation,
        )

    private fun render(doc: PrintDoc, name: String): String {
        val file = File(outDir, name)
        buildPdfBoxDocument(doc, fonts, PaperSize.Letter).use { it.save(file) }
        return Loader.loadPDF(file).use { PDFTextStripper().getText(it) }
    }

    @Test
    fun answeredWrongMarksBothChoicesAndExplains() {
        val text = render(questionPrintDoc(q(1), 1, selected = 2, revealed = true, now = 0), "question-wrong.pdf")
        assertTrue("Your answer" in text)
        assertTrue("Correct answer" in text)
        assertTrue("Wrong" in text)
        assertTrue("Manila is the capital." in text)
    }

    @Test
    fun unansweredQuestionIsAPlainWorksheet() {
        val text = render(questionPrintDoc(q(1), 3, selected = 2, revealed = false, now = 0), "question-worksheet.pdf")
        assertTrue("Which of these is the capital" in text)
        assertFalse("Your answer" in text)
        assertFalse("Correct answer" in text)
        assertFalse("Manila is the capital." in text)
    }

    @Test
    fun longSessionPaginatesWithFooters() {
        val items = (1..40).map { i ->
            val chosen = when (i % 4) { 0 -> null; 1 -> 2; else -> 1 }
            ResultItem(q(i, text = "Question $i: " + "lorem ipsum dolor ".repeat(i % 7 + 1)), chosen, chosen == 1)
        }
        val session = SessionEntity(
            id = 1, mode = "mock-mini", filtersJson = "{}", startedAt = 0, finishedAt = 60_000,
            total = items.size, correct = items.count { it.isCorrect }, durationMs = 3_300_000,
        )
        val doc = sessionPrintDoc(session, items)
        val file = File(outDir, "session-mock.pdf")
        buildPdfBoxDocument(doc, fonts, PaperSize.Letter).use { it.save(file) }
        Loader.loadPDF(file).use { pdf ->
            val pages = pdf.numberOfPages
            assertTrue(pages > 5, "expected several pages, got $pages")
            val text = PDFTextStripper().getText(pdf)
            assertTrue("Page $pages of $pages" in text)
            assertTrue("Mini mock exam" in text)
            assertTrue("Below the 80% pass mark" in text)
            assertTrue("Not answered" in text)
            assertEquals(40, Regex("""(?m)^\d+\. Question \d+:""").findAll(text).count())
        }
    }

    @Test
    fun unsupportedCharactersDoNotBreakRendering() {
        val text = render(
            questionPrintDoc(q(1, text = "Emoji 😀 and tab\there, ₱1,000 ≥ ₱999 × 2"), 1, selected = 1, revealed = true, now = 0),
            "question-symbols.pdf",
        )
        assertTrue("₱1,000 ≥ ₱999 × 2" in text)
    }

    @Test
    fun wrapKeepsWordsAndBreaksOverlongOnes() {
        val layout = PdfLayout({ text, _, size -> text.length * size * 0.5f }, 612f, 792f)
        val lines = layout.wrap("aaaa bbbb cccc\nsecond " + "x".repeat(30), PdfFont.Regular, 10f, 50f)
        assertEquals(listOf("aaaa bbbb", "cccc", "second", "xxxxxxxxxx", "xxxxxxxxxx", "xxxxxxxxxx"), lines)
    }
}
