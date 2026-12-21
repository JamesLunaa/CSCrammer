package com.example.civora.print

import com.example.civora.data.db.SessionEntity
import com.example.civora.domain.ResultItem
import com.example.civora.domain.Scoring
import com.example.civora.domain.formatDuration
import com.example.civora.domain.isMockMode
import com.example.civora.domain.modeLabel
import com.example.civora.domain.model.Question
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What gets printed or saved as PDF: an optional summary header, then questions. */
data class PrintDoc(
    val title: String,
    /** Lines under the title, e.g. the date. */
    val subtitle: String?,
    /** Score line (session prints only). */
    val score: String?,
    /** Pass/fail line (mock prints only), with whether it passed. */
    val verdict: Pair<String, Boolean>?,
    val questions: List<PrintQuestion>,
    /** Suggested file name, with the .pdf extension. */
    val fileName: String,
)

data class PrintQuestion(
    val number: Int,
    val meta: String,
    val text: String,
    val choices: List<String>,
    val answerIndex: Int,
    /** The choice the user picked, or null if none. */
    val chosen: Int?,
    /** False prints a plain worksheet item: no answer marked, no explanation. */
    val revealed: Boolean,
    val explanation: String,
) {
    val outcome: Outcome
        get() = when {
            !revealed -> Outcome.Unmarked
            chosen == null -> Outcome.NotAnswered
            chosen == answerIndex -> Outcome.Correct
            else -> Outcome.Wrong
        }

    enum class Outcome { Unmarked, Correct, Wrong, NotAnswered }
}

private fun Question.meta() = "${subject.shortLabel} · $topic · ${difficulty.name}"

private fun stamp(millis: Long): String = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date(millis))

// Newer JDKs put a narrow no-break space before AM/PM; keep it a plain space for every font.
private fun dateLine(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))
        .replace('\u202F', ' ').replace('\u00A0', ' ')

/**
 * One question from the quiz player. Before the answer is checked it prints as a worksheet item;
 * after, with the user's choice marked and, if it was wrong, the correct one too.
 */
fun questionPrintDoc(question: Question, number: Int, selected: Int?, revealed: Boolean, now: Long): PrintDoc =
    PrintDoc(
        title = "Question $number",
        subtitle = dateLine(now),
        score = null,
        verdict = null,
        questions = listOf(question.toPrint(number, if (revealed) selected else null, revealed)),
        fileName = "cscrammer-question-${stamp(now)}.pdf",
    )

/** A finished session as shown on Results: summary, then every question with the answer given. */
fun sessionPrintDoc(session: SessionEntity, items: List<ResultItem>): PrintDoc {
    val percent = Scoring.percent(session.correct, session.total)
    val mock = isMockMode(session.mode)
    val passed = Scoring.passed(session.correct, session.total)
    val at = session.finishedAt ?: session.startedAt
    return PrintDoc(
        title = modeLabel(session.mode),
        subtitle = dateLine(at),
        score = "${session.correct} / ${session.total} correct · $percent% · ${formatDuration(session.durationMs)}",
        verdict = if (mock) {
            (if (passed) "Passed" else "Below the ${Scoring.PASS_PERCENT}% pass mark") to passed
        } else {
            null
        },
        questions = items.mapIndexed { i, item -> item.question.toPrint(i + 1, item.chosen, revealed = true) },
        fileName = "cscrammer-${session.mode}-${stamp(at)}.pdf",
    )
}

private fun Question.toPrint(number: Int, chosen: Int?, revealed: Boolean) = PrintQuestion(
    number = number,
    meta = meta(),
    text = text,
    choices = choices,
    answerIndex = answerIndex,
    chosen = chosen,
    revealed = revealed,
    explanation = explanation,
)
