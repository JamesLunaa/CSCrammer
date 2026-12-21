package com.example.civora.domain

import com.example.civora.domain.model.Question
import com.example.civora.domain.model.Subject
import java.util.concurrent.TimeUnit

data class ResultItem(val question: Question, val chosen: Int?, val isCorrect: Boolean)

data class SubjectScore(val subject: Subject, val correct: Int, val total: Int)

/** Per-subject scores in the fixed subject order; subjects with no items are left out. */
fun subjectBreakdown(items: List<ResultItem>): List<SubjectScore> =
    Subject.entries.mapNotNull { subject ->
        val mine = items.filter { it.question.subject == subject }
        if (mine.isEmpty()) null else SubjectScore(subject, mine.count { it.isCorrect }, mine.size)
    }

/** Display name of a session mode, as stored in `sessions.mode`. */
fun modeLabel(mode: String): String = when {
    mode == "quick" -> "Quick review"
    mode == "practice" -> "Practice"
    mode == "mistakes" -> "Mistakes drill"
    mode == "bookmarks" -> "Bookmarks drill"
    mode == "custom" -> "My questions drill"
    isMockMode(mode) -> if (mode.endsWith("mini")) "Mini mock exam" else "Full mock exam"
    else -> "Session"
}

/** m:ss, or h:mm:ss from an hour up. */
fun formatDuration(ms: Long): String {
    val h = TimeUnit.MILLISECONDS.toHours(ms)
    val m = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
    val s = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
