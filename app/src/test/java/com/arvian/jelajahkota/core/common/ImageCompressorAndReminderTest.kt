package com.arvian.jelajahkota.core.common

import com.arvian.jelajahkota.core.common.media.ImageCompressor
import com.arvian.jelajahkota.core.common.notification.WorkManagerPlanReminderScheduler
import com.arvian.jelajahkota.core.domain.model.VisitPlan
import com.arvian.jelajahkota.core.domain.model.VisitPlanStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ImageCompressorAndReminderTest {

    @Test
    fun `readBoundedBytes accepts streams within limit and rejects empty or oversized streams`() {
        val exact = ByteArray(1024) { 1 }
        val ok = ImageCompressor.readBoundedBytes(ByteArrayInputStream(exact), maxBytes = 1024)
        assertTrue(ok.isSuccess)
        assertEquals(1024, ok.getOrThrow().size)

        val tooBig = ByteArray(1025) { 2 }
        val rejected = ImageCompressor.readBoundedBytes(ByteArrayInputStream(tooBig), maxBytes = 1024)
        assertTrue(rejected.isFailure)

        val empty = ImageCompressor.readBoundedBytes(ByteArrayInputStream(ByteArray(0)), maxBytes = 1024)
        assertTrue(empty.isFailure)
    }

    @Test
    fun `computeScaledDimensions preserves aspect ratio and does not upscale small images`() {
        assertEquals(400 to 300, ImageCompressor.computeScaledDimensions(400, 300, 512))
        assertEquals(1600 to 1200, ImageCompressor.computeScaledDimensions(4000, 3000, 1600))
        assertEquals(256 to 512, ImageCompressor.computeScaledDimensions(1000, 2000, 512))
    }

    @Test
    fun `computeInSampleSize scales down in powers of two`() {
        assertEquals(1, ImageCompressor.computeInSampleSize(800, 600, 1600))
        assertEquals(2, ImageCompressor.computeInSampleSize(4000, 3000, 1600))
        assertEquals(8, ImageCompressor.computeInSampleSize(8000, 6000, 1000))
    }

    @Test
    fun `computeTriggerDelayMillis returns positive delay for future timestamps and null for past`() {
        val zone = ZoneId.of("Asia/Jakarta")
        val now = ZonedDateTime.of(LocalDate.of(2026, 12, 10), LocalTime.of(10, 0), zone)

        val past = WorkManagerPlanReminderScheduler.computeTriggerDelayMillis(
            targetDate = LocalDate.of(2026, 12, 10),
            targetTime = LocalTime.of(9, 0),
            now = now
        )
        assertNull(past)

        val future = WorkManagerPlanReminderScheduler.computeTriggerDelayMillis(
            targetDate = LocalDate.of(2026, 12, 11),
            targetTime = LocalTime.of(9, 0),
            now = now
        )
        assertNotNull(future)
        assertEquals(23L * 60L * 60L * 1000L, future)
    }

    @Test
    fun `VisitPlan statusOn classifies upcoming ongoing and completed accurately`() {
        val today = LocalDate.of(2026, 12, 10)
        val base = VisitPlan(
            id = "p",
            placeId = "place_jodipan",
            placeName = "Jodipan",
            placeLocation = "Malang",
            imageResId = 0,
            startDate = "",
            endDate = "",
            durationDays = 2,
            visitorCount = 2
        )

        val upcoming = base.copy(
            startEpochDay = today.plusDays(2).toEpochDay(),
            endEpochDay = today.plusDays(3).toEpochDay(),
            status = VisitPlanStatus.PLANNED
        )
        val ongoing = base.copy(
            startEpochDay = today.minusDays(1).toEpochDay(),
            endEpochDay = today.plusDays(1).toEpochDay(),
            status = VisitPlanStatus.PLANNED
        )
        val pastDue = base.copy(
            startEpochDay = today.minusDays(5).toEpochDay(),
            endEpochDay = today.minusDays(2).toEpochDay(),
            status = VisitPlanStatus.PLANNED
        )
        val visited = pastDue.copy(status = VisitPlanStatus.VISITED)

        assertEquals(2L, upcoming.daysUntilStart(today))
        assertEquals(false, upcoming.isOngoingOn(today))
        assertEquals(false, upcoming.isPastDueOn(today))
        assertEquals(true, ongoing.isOngoingOn(today))
        assertEquals(true, pastDue.isPastDueOn(today))
        assertEquals(false, visited.isPastDueOn(today))
        assertEquals(VisitPlanStatus.CANCELLED, VisitPlanStatus.fromCode("cancelled"))
        assertEquals(VisitPlanStatus.VISITED, VisitPlanStatus.fromCode("visited"))
        assertEquals(VisitPlanStatus.PLANNED, VisitPlanStatus.fromCode("unknown"))
    }
}
