package com.example.civora.ui.quiz

import com.example.civora.domain.model.Difficulty
import com.example.civora.domain.model.Subject

/** Where a feedback-per-answer quiz gets its questions from. */
sealed interface QuizSource {
    val mode: String
    val filtersJson: String get() = "{}"

    data object Quick : QuizSource {
        override val mode = "quick"
    }

    /** Re-drill questions whose latest attempt is wrong. */
    data object Mistakes : QuizSource {
        override val mode = "mistakes"
    }

    data object Bookmarks : QuizSource {
        override val mode = "bookmarks"
    }

    /** Every question the user wrote. */
    data object Custom : QuizSource {
        override val mode = "custom"
    }

    /** [count] of 0 means every matching question. */
    data class Practice(
        val subject: Subject,
        val topics: List<String>,
        val difficulties: List<Difficulty>,
        val count: Int,
    ) : QuizSource {
        override val mode = "practice"
        override val filtersJson: String
            get() = "{" +
                "\"subject\":${jsonString(subject.name)}," +
                "\"topics\":${jsonString(topics.joinToString("|"))}," +
                "\"difficulties\":${jsonString(difficulties.joinToString(",") { it.name })}," +
                "\"count\":$count}"
    }

    companion object {
        const val ROUTE = "quiz/{mode}?subject={subject}&topics={topics}&difficulties={difficulties}&count={count}"

        fun route(source: QuizSource): String = when (source) {
            Quick -> "quiz/quick"
            Mistakes -> "quiz/mistakes"
            Bookmarks -> "quiz/bookmarks"
            Custom -> "quiz/custom"
            is Practice -> "quiz/practice" +
                "?subject=${source.subject.name}" +
                "&topics=${encodeUriComponent(source.topics.joinToString("|"))}" +
                "&difficulties=${source.difficulties.joinToString(",") { it.name }}" +
                "&count=${source.count}"
        }

        fun fromArgs(mode: String?, subject: String?, topics: String?, difficulties: String?, count: Int): QuizSource? =
            when (mode) {
                Quick.mode -> Quick
                Mistakes.mode -> Mistakes
                Bookmarks.mode -> Bookmarks
                Custom.mode -> Custom
                "practice" -> {
                    val s = Subject.entries.firstOrNull { it.name == subject }
                    if (s == null) null else Practice(
                        subject = s,
                        topics = topics.orEmpty().split("|").filter { it.isNotEmpty() },
                        difficulties = difficulties.orEmpty().split(",").mapNotNull { n ->
                            Difficulty.entries.firstOrNull { it.name == n }
                        },
                        count = count,
                    )
                }
                else -> null
            }
    }
}

/** Percent-encodes everything but RFC 3986 unreserved characters (UTF-8), for route arguments. */
internal fun encodeUriComponent(value: String): String = buildString {
    for (byte in value.encodeToByteArray()) {
        val c = byte.toInt() and 0xFF
        if (c in 'A'.code..'Z'.code || c in 'a'.code..'z'.code || c in '0'.code..'9'.code || c.toChar() in "-_.~") {
            append(c.toChar())
        } else {
            append('%').append(HEX[c shr 4]).append(HEX[c and 0x0F])
        }
    }
}

private const val HEX = "0123456789ABCDEF"

/** A JSON string literal. Session filters are only stored for reference, never parsed back. */
internal fun jsonString(value: String): String = buildString {
    append('"')
    for (ch in value) {
        when {
            ch == '"' -> append("\\\"")
            ch == '\\' -> append("\\\\")
            ch == '\n' -> append("\\n")
            ch == '\r' -> append("\\r")
            ch == '\t' -> append("\\t")
            ch < ' ' -> append("\\u").append(ch.code.toString(16).padStart(4, '0'))
            else -> append(ch)
        }
    }
    append('"')
}
