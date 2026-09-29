package com.example.calendar

/** Splits a Jalali month into calendar weeks for grid UIs (Saturday-first, like the app). */
object MonthLayout {
    /**
     * Rows of exactly 7 cells; each cell is a day of the month or null for padding before the
     * 1st and after the last day. A month spans 5 or 6 rows (4 only for a 28-day month starting
     * on Saturday, which Jalali months never are).
     */
    fun weeks(year: Int, month: Int): List<List<Int?>> {
        val leadingBlanks = JalaliCalendar.getDayOfWeek(year, month, 1)
        val days = JalaliCalendar.getDaysInMonth(year, month)
        val cells: List<Int?> = List(leadingBlanks) { null } + (1..days).toList()
        return cells.chunked(7).map { week -> week + List(7 - week.size) { null } }
    }
}
