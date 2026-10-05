package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkifyTest {
    @Test
    fun findsUrlsEmailsAndPhones() {
        val text = "سایت www.example.com/doc و https://a.ir/x?y=1، ایمیل ali@mail.ir یا تماس ۰۹۱۲ ۳۴۵ ۶۷۸۹."
        val links = Linkify.find(text)
        assertEquals(listOf(Linkify.Kind.URL, Linkify.Kind.URL, Linkify.Kind.EMAIL, Linkify.Kind.PHONE), links.map { it.kind })
        assertEquals("https://www.example.com/doc", links[0].target)
        assertEquals("https://a.ir/x?y=1", links[1].target)
        assertEquals("mailto:ali@mail.ir", links[2].target)
        assertEquals("tel:09123456789", links[3].target)
        // The trailing full stop is not part of the number's range.
        assertEquals("۰۹۱۲ ۳۴۵ ۶۷۸۹", text.substring(links[3].start, links[3].end))
    }

    @Test
    fun plainTextHasNoLinks() {
        assertTrue(Linkify.find("جلسه ساعت ۱۰ در اتاق ۲۰۳").isEmpty())
        assertTrue(Linkify.find("").isEmpty())
    }

    @Test
    fun anEmailDomainIsNotAlsoAUrl() {
        val links = Linkify.find("to: team@www.example.com")
        assertEquals(listOf(Linkify.Kind.EMAIL), links.map { it.kind })
        assertEquals("mailto:team@www.example.com", links.single().target)
    }
}
