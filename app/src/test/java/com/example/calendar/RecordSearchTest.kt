package com.example.calendar

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordSearchTest {
    @Test fun acrossFieldsInAnyOrder() {
        assertTrue(RecordSearch("۱۴۰۵/۰۹ sql كار").matches("کار", "SQL Server", "1405/09/20"))
        assertFalse(RecordSearch("sql کار").matches("SQL Server"))
    }

    @Test fun phrasesRespectFieldBoundaries() {
        assertTrue(RecordSearch("«گزارش مالی»").matches("گزارش مالی سالانه"))
        assertFalse(RecordSearch("«گزارش مالی»").matches("گزارش", "مالی"))
        assertFalse(RecordSearch("\"SQL Server\"").matches("SQL for Server"))
    }

    @Test fun halfSpacesAndEmptyInput() {
        assertTrue(RecordSearch("می‌روم").matches("می روم"))
        assertTrue(RecordSearch("   ").matches(""))
        assertTrue(RecordSearch("یادداشت").matches("يادداشت"))
    }
}
