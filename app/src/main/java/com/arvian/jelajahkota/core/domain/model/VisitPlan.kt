package com.arvian.jelajahkota.core.domain.model

import androidx.annotation.DrawableRes
import java.time.LocalDate

enum class VisitPlanStatus(
    val code: String,
    val label: String
) {
    PLANNED("planned", "Direncanakan"),
    VISITED("visited", "Dikunjungi"),
    CANCELLED("cancelled", "Dibatalkan");

    companion object {
        fun fromCode(raw: String?): VisitPlanStatus = when (raw?.trim()?.lowercase()) {
            "visited", "completed", "dikunjungi", "selesai" -> VISITED
            "cancelled", "canceled", "dibatalkan", "batal" -> CANCELLED
            else -> PLANNED
        }
    }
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
    val status: VisitPlanStatus = VisitPlanStatus.PLANNED,
    val startEpochDay: Long = 0L,
    val endEpochDay: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun isOngoingOn(today: LocalDate = LocalDate.now()): Boolean {
        if (status != VisitPlanStatus.PLANNED || startEpochDay <= 0L) return false
        val todayEpoch = today.toEpochDay()
        val effectiveEnd = if (endEpochDay >= startEpochDay) endEpochDay else startEpochDay
        return todayEpoch in startEpochDay..effectiveEnd
    }

    fun isPastDueOn(today: LocalDate = LocalDate.now()): Boolean {
        if (status != VisitPlanStatus.PLANNED || startEpochDay <= 0L) return false
        val effectiveEnd = if (endEpochDay >= startEpochDay) endEpochDay else startEpochDay
        return today.toEpochDay() > effectiveEnd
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
