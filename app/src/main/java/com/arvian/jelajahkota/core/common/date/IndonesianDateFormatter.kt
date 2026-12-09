package com.arvian.jelajahkota.core.common.date

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month

/**
 * Pure-Kotlin Indonesian date formatting helpers shared cleanly across domain, data DTOs,
 * and feature presentation layers without violating package boundaries.
 */
object IndonesianDateFormatter {
    fun dayOfWeekShort(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "Sen"
        DayOfWeek.TUESDAY -> "Sel"
        DayOfWeek.WEDNESDAY -> "Rab"
        DayOfWeek.THURSDAY -> "Kam"
        DayOfWeek.FRIDAY -> "Jum"
        DayOfWeek.SATURDAY -> "Sab"
        DayOfWeek.SUNDAY -> "Min"
    }

    fun monthShort(month: Month): String = when (month) {
        Month.JANUARY -> "Jan"
        Month.FEBRUARY -> "Feb"
        Month.MARCH -> "Mar"
        Month.APRIL -> "Apr"
        Month.MAY -> "Mei"
        Month.JUNE -> "Jun"
        Month.JULY -> "Jul"
        Month.AUGUST -> "Agu"
        Month.SEPTEMBER -> "Sep"
        Month.OCTOBER -> "Okt"
        Month.NOVEMBER -> "Nov"
        Month.DECEMBER -> "Des"
    }

    fun monthFull(month: Month): String = when (month) {
        Month.JANUARY -> "Januari"
        Month.FEBRUARY -> "Februari"
        Month.MARCH -> "Maret"
        Month.APRIL -> "April"
        Month.MAY -> "Mei"
        Month.JUNE -> "Juni"
        Month.JULY -> "Juli"
        Month.AUGUST -> "Agustus"
        Month.SEPTEMBER -> "September"
        Month.OCTOBER -> "Oktober"
        Month.NOVEMBER -> "November"
        Month.DECEMBER -> "Desember"
    }

    fun dayMonth(date: LocalDate): String = "${date.dayOfMonth} ${monthShort(date.month)}"

    fun dayMonthYear(date: LocalDate): String = "${date.dayOfMonth} ${monthShort(date.month)} ${date.year}"

    fun dayOfWeekDayMonthYear(date: LocalDate): String =
        "${dayOfWeekShort(date.dayOfWeek)}, ${dayMonthYear(date)}"

    fun dateRange(start: LocalDate, end: LocalDate): String = when {
        start == end -> dayMonthYear(start)
        start.month == end.month && start.year == end.year ->
            "${start.dayOfMonth} - ${end.dayOfMonth} ${monthShort(start.month)} ${start.year}"
        start.year == end.year ->
            "${dayMonth(start)} - ${dayMonthYear(end)}"
        else ->
            "${dayMonthYear(start)} - ${dayMonthYear(end)}"
    }
}
