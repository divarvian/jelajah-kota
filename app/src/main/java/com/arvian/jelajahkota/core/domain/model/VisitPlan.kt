package com.arvian.jelajahkota.core.domain.model

import androidx.annotation.DrawableRes
import java.time.LocalDate

enum class VisitPlanStatus(val label: String) {
    UPCOMING("Akan Datang"),
    ONGOING("Berlangsung"),
    COMPLETED("Selesai")
}

data class VisitPlan(
    val id: String,
    val placeId: String,
    val placeName: String,
    val placeLocation: String,
    @param:DrawableRes val imageResId: Int,
    val imageUrl: String? = null,
    val startDate: String,
    val endDate: String,
    val durationDays: Int,
    val visitorCount: Int,
    val notes: String = "",
    val startEpochDay: Long = 0L,
    val endEpochDay: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun statusOn(today: LocalDate = LocalDate.now()): VisitPlanStatus {
        if (startEpochDay <= 0L) return VisitPlanStatus.UPCOMING
        val todayEpoch = today.toEpochDay()
        val effectiveEnd = if (endEpochDay >= startEpochDay) endEpochDay else startEpochDay
        return when {
            todayEpoch < startEpochDay -> VisitPlanStatus.UPCOMING
            todayEpoch <= effectiveEnd -> VisitPlanStatus.ONGOING
            else -> VisitPlanStatus.COMPLETED
        }
    }

    fun daysUntilStart(today: LocalDate = LocalDate.now()): Long {
        if (startEpochDay <= 0L) return Long.MAX_VALUE
        return startEpochDay - today.toEpochDay()
    }

    companion object {
        const val MIN_VISITORS = 1
        const val MAX_VISITORS = 50
        const val MAX_NOTES_LENGTH = 1000
    }
}
