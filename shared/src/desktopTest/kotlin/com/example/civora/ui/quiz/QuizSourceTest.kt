package com.example.civora.ui.quiz

import com.example.civora.domain.model.Difficulty
import com.example.civora.domain.model.Subject
import java.net.URLDecoder
import kotlin.test.Test
import kotlin.test.assertEquals

class QuizSourceTest {

    @Test
    fun encodeUriComponentKeepsUnreservedAndRoundTrips() {
        val raw = "Fractions, decimals & percent|1987 Philippine Constitution|Ñ é/?#+%"
        val encoded = encodeUriComponent(raw)
        assertEquals(true, encoded.all { it.isLetterOrDigit() || it in "-_.~%" })
        assertEquals(raw, URLDecoder.decode(encoded, Charsets.UTF_8))
        assertEquals("a-b_c.d~e", encodeUriComponent("a-b_c.d~e"))
        assertEquals("a%20b", encodeUriComponent("a b"))
    }

    @Test
    fun practiceRouteParsesBack() {
        val source = QuizSource.Practice(
            subject = Subject.entries.first(),
            topics = listOf("Fractions, decimals & percent", "Word problems"),
            difficulties = listOf(Difficulty.entries.first()),
            count = 20,
        )
        val query = QuizSource.route(source).substringAfter('?').split('&').associate {
            val (k, v) = it.split('=', limit = 2)
            k to URLDecoder.decode(v, Charsets.UTF_8)
        }
        val parsed = QuizSource.fromArgs("practice", query["subject"], query["topics"], query["difficulties"], query.getValue("count").toInt())
        assertEquals(source, parsed)
    }

    @Test
    fun filtersJsonEscapes() {
        assertEquals("\"a\\\"b\\\\c\\nd\"", jsonString("a\"b\\c\nd"))
        val json = QuizSource.Practice(Subject.entries.first(), listOf("x"), listOf(Difficulty.entries.first()), 0).filtersJson
        assertEquals(
            "{\"subject\":\"${Subject.entries.first().name}\",\"topics\":\"x\",\"difficulties\":\"${Difficulty.entries.first().name}\",\"count\":0}",
            json,
        )
    }
}
