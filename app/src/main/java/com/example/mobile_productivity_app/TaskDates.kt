package com.example.mobile_productivity_app

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

internal fun LocalDate.taskHeading(locale: Locale = Locale.getDefault()): String =
    format(DateTimeFormatter.ofPattern("EEEE, MMMM d", locale))

// Compare local dates directly, even when a day has 23 or 25 hours.
internal fun LocalDate.daysFrom(today: LocalDate): Long =
    ChronoUnit.DAYS.between(today, this)
