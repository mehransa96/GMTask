package com.example.util

import com.example.calendar.withPersianDigits
import com.example.util.ChatMarkdown.Kind
import com.example.util.ChatMarkdown.Span
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatMarkdownTest {

    @Test
    fun boldItalicAndCodeBecomeSpans() {
        assertEquals(
            listOf(Span("سلام "), Span("GMTask", bold = true), Span(" و "), Span("مهم", italic = true), Span(" "), Span("x=1", code = true)),
            ChatMarkdown.inline("سلام **GMTask** و *مهم* `x=1`", persianDigits = false)
        )
        assertEquals(listOf(Span("قوی", bold = true)), ChatMarkdown.inline("__قوی__", false))
    }

    @Test
    fun unmatchedMarkersStayAsText() {
        assertEquals(listOf(Span("۵ * ۳ = ۱۵")), ChatMarkdown.inline("۵ * ۳ = ۱۵", false))
        assertEquals(listOf(Span("a ** b")), ChatMarkdown.inline("a ** b", false))
        assertEquals(listOf(Span("snake_case")), ChatMarkdown.inline("snake_case", false))
    }

    @Test
    fun blockKindsAreRecognised() {
        val lines = ChatMarkdown.parse("## برنامه امروز\n\n\n- جلسه **۱۰:۰۰**\n* ورزش\n2. خرید\n---\nپایان")
        assertEquals(listOf(Kind.HEADING, Kind.BLANK, Kind.BULLET, Kind.BULLET, Kind.NUMBERED, Kind.BLANK, Kind.PARAGRAPH), lines.map { it.kind })
        assertEquals("برنامه امروز", lines[0].plainText)
        assertEquals("•", lines[2].marker)
        assertEquals(listOf(Span("جلسه "), Span("۱۰:۰۰", bold = true)), lines[2].spans)
        assertEquals("2.", lines[4].marker)
    }

    @Test
    fun persianDigitsOutsideCode() = withPersianDigits {
        val line = ChatMarkdown.parse("3. امروز 4 وظیفه `v1.2`", persianDigits = true).single()
        assertEquals("۳.", line.marker)
        assertEquals(listOf(Span("امروز ۴ وظیفه "), Span("v1.2", code = true)), line.spans)
    }

    @Test
    fun latinDigitsByDefault() {
        val line = ChatMarkdown.parse("۳. امروز ۴ وظیفه", persianDigits = true).single()
        assertEquals("3.", line.marker)
        assertEquals(listOf(Span("امروز 4 وظیفه")), line.spans)
    }

    @Test
    fun plainTextDropsMarkup() {
        assertEquals("عنوان\n• یک\nمتن پررنگ", ChatMarkdown.toPlainText("# عنوان\n- یک\nمتن **پررنگ**\n\n"))
    }
}
