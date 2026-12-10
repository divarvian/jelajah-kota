package com.arvian.jelajahkota.core.domain.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceScheduleFormatterTest {

    @Test
    fun `parseOperationalDays and formatOperationalDays preserve presets ranges and notes`() {
        val everyDay = PlaceScheduleFormatter.parseOperationalDays("Setiap Hari (Senin - Minggu)")
        assertEquals(ScheduleDay.ALL, everyDay.selectedDays)
        assertEquals("", everyDay.note)
        assertEquals("Setiap Hari", PlaceScheduleFormatter.formatOperationalDays(everyDay.selectedDays, everyDay.note))

        val weekdays = PlaceScheduleFormatter.parseOperationalDays("Senin - Jumat (Tutup akhir pekan)")
        assertEquals(ScheduleDay.WEEKDAYS, weekdays.selectedDays)
        assertEquals("Tutup akhir pekan", weekdays.note)
        assertEquals(
            "Senin - Jumat (Tutup akhir pekan)",
            PlaceScheduleFormatter.formatOperationalDays(weekdays.selectedDays, weekdays.note)
        )

        val wrapAround = setOf(ScheduleDay.SATURDAY, ScheduleDay.SUNDAY, ScheduleDay.MONDAY)
        assertEquals("Sabtu - Senin", PlaceScheduleFormatter.formatOperationalDays(wrapAround))

        val nonContiguous = setOf(ScheduleDay.MONDAY, ScheduleDay.WEDNESDAY, ScheduleDay.FRIDAY)
        assertEquals("Senin, Rabu, Jumat", PlaceScheduleFormatter.formatOperationalDays(nonContiguous))
        assertEquals(nonContiguous, PlaceScheduleFormatter.parseOperationalDays("Senin, Rabu, Jumat").selectedDays)
    }

    @Test
    fun `parseOpeningHours and formatOpeningHours handle 24-hour standard and parenthetical notes`() {
        val h24 = PlaceScheduleFormatter.parseOpeningHours("24 Jam (Kampung: 07.00 - 20.00 WIB)")
        assertTrue(h24.is24Hours)
        assertEquals("Kampung: 07.00 - 20.00 WIB", h24.note)
        assertEquals(
            "24 Jam (Kampung: 07.00 - 20.00 WIB)",
            PlaceScheduleFormatter.formatOpeningHours(true, 0, 0, 23, 59, h24.note)
        )

        val standard = PlaceScheduleFormatter.parseOpeningHours("08.30 - 16.30 WIB")
        assertFalse(standard.is24Hours)
        assertEquals(8, standard.openHour)
        assertEquals(30, standard.openMinute)
        assertEquals(16, standard.closeHour)
        assertEquals(30, standard.closeMinute)
        assertEquals("", standard.note)
        assertEquals("08.30 - 16.30 WIB", PlaceScheduleFormatter.formatOpeningHours(false, 8, 30, 16, 30))

        val sunrise = PlaceScheduleFormatter.parseOpeningHours("00:00 - 18:00 WIB (Sunrise Tour)")
        assertEquals(0, sunrise.openHour)
        assertEquals(18, sunrise.closeHour)
        assertEquals("Sunrise Tour", sunrise.note)
    }

    @Test
    fun `formatTicketLabel formats zero as Gratis and groups thousands with dots`() {
        assertEquals("Gratis", PlaceScheduleFormatter.formatTicketLabel(0))
        assertEquals("Rp 15.000 / orang", PlaceScheduleFormatter.formatTicketLabel(15_000, "/ orang"))
        assertEquals("Rp 80.000 / zona", PlaceScheduleFormatter.formatTicketLabel(80_000, "/ zona"))
    }
}
