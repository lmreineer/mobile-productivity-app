package com.example.mobile_productivity_app.data.local

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DateConvertersTest {
    private val converters = DateConverters()

    @Test
    fun epochAndPrecedingDayHaveExactValues() {
        assertEquals(0L, converters.toEpochDay(LocalDate.of(1970, 1, 1)))
        assertEquals(-1L, converters.toEpochDay(LocalDate.of(1969, 12, 31)))
        assertEquals(LocalDate.of(1970, 1, 1), converters.fromEpochDay(0L))
        assertEquals(LocalDate.of(1969, 12, 31), converters.fromEpochDay(-1L))
    }

    @Test
    fun datesRoundTripAcrossNewYear() {
        for (date in listOf(LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1))) {
            assertEquals(date, converters.fromEpochDay(converters.toEpochDay(date)))
        }
    }
}
