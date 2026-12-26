package com.example.mobile_productivity_app

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class TaskDatesTest {
    @Test
    fun headingUsesTheGivenDayAndLocale() {
        assertEquals("Saturday, December 26", LocalDate.of(2026, 12, 26).taskHeading(Locale.US))
        assertEquals("Friday, January 1", LocalDate.of(2027, 1, 1).taskHeading(Locale.US))
    }

    @Test
    fun deadlinesCountCalendarDaysAcrossNewYear() {
        val today = LocalDate.of(2026, 12, 31)
        for (offset in listOf(-1L, 0L, 1L, 2L, 7L, 8L)) {
            assertEquals(offset, today.plusDays(offset).daysFrom(today))
        }
    }

    @Test
    fun shortDayStillCountsAsOneCalendarDay() {
        val zone = ZoneId.of("America/New_York")
        val start = LocalDate.of(2026, 3, 8).atStartOfDay(zone)
        val next = start.plusHours(23)
        assertEquals(0, next.hour)
        assertEquals(1L, next.toLocalDate().daysFrom(start.toLocalDate()))
    }
}
