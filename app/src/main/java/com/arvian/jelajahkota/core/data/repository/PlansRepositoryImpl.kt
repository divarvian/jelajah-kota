package com.arvian.jelajahkota.core.data.repository

import com.arvian.jelajahkota.R
import com.arvian.jelajahkota.core.domain.model.VisitPlan
import com.arvian.jelajahkota.core.domain.repository.PlansRepository
import com.arvian.jelajahkota.feature.plans.IndonesianDateFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class PlansRepositoryImpl : PlansRepository {

    private val defaultStart = LocalDate.now().plusDays(3)
    private val defaultEnd = defaultStart.plusDays(2)

    private val plans = MutableStateFlow(
        listOf(
            VisitPlan(
                id = "plan_1",
                placeId = "place_jodipan",
                placeName = "Kampung Warna-Warni Jodipan",
                placeLocation = "Jl. Juanda, Jodipan, Kec. Blimbing, Kota Malang",
                imageResId = R.drawable.img_destination_jodipan,
                startDate = "${IndonesianDateFormatter.dayOfWeekShort(defaultStart.dayOfWeek)}, ${IndonesianDateFormatter.dayMonthYear(defaultStart)}",
                endDate = "${IndonesianDateFormatter.dayOfWeekShort(defaultEnd.dayOfWeek)}, ${IndonesianDateFormatter.dayMonthYear(defaultEnd)}",
                durationDays = 3,
                visitorCount = 2,
                notes = "Membawa kamera mirrorless & payung lipat.",
                startEpochDay = defaultStart.toEpochDay(),
                endEpochDay = defaultEnd.toEpochDay()
            )
        )
    )

    override fun getPlans(): Flow<List<VisitPlan>> = plans.asStateFlow()

    override fun getPlanById(planId: String): Flow<VisitPlan?> = plans.map { list ->
        list.find { it.id == planId }
    }

    override suspend fun savePlan(plan: VisitPlan): Result<VisitPlan> {
        plans.update { current ->
            (listOf(plan) + current.filterNot { it.id == plan.id })
                .sortedBy { it.startEpochDay }
        }
        return Result.success(plan)
    }

    override suspend fun updatePlan(
        planId: String,
        startEpochDay: Long,
        endEpochDay: Long,
        visitorCount: Int,
        notes: String
    ): Result<VisitPlan> {
        if (endEpochDay < startEpochDay) {
            return Result.failure(IllegalArgumentException("Tanggal selesai tidak boleh sebelum tanggal mulai."))
        }
        val parsedStart = LocalDate.ofEpochDay(startEpochDay)
        val parsedEnd = LocalDate.ofEpochDay(endEpochDay)
        val duration = (ChronoUnit.DAYS.between(parsedStart, parsedEnd).toInt() + 1).coerceAtLeast(1)
        val formattedStart = "${IndonesianDateFormatter.dayOfWeekShort(parsedStart.dayOfWeek)}, ${IndonesianDateFormatter.dayMonthYear(parsedStart)}"
        val formattedEnd = "${IndonesianDateFormatter.dayOfWeekShort(parsedEnd.dayOfWeek)}, ${IndonesianDateFormatter.dayMonthYear(parsedEnd)}"

        var updated: VisitPlan? = null
        plans.update { current ->
            current.map { existing ->
                if (existing.id == planId) {
                    existing.copy(
                        startDate = formattedStart,
                        endDate = formattedEnd,
                        durationDays = duration,
                        visitorCount = visitorCount.coerceIn(VisitPlan.MIN_VISITORS, VisitPlan.MAX_VISITORS),
                        notes = notes.trim().take(VisitPlan.MAX_NOTES_LENGTH),
                        startEpochDay = startEpochDay,
                        endEpochDay = endEpochDay
                    ).also { updated = it }
                } else {
                    existing
                }
            }.sortedBy { it.startEpochDay }
        }
        return updated?.let { Result.success(it) }
            ?: Result.failure(NoSuchElementException("Rencana kunjungan tidak ditemukan."))
    }

    override suspend fun deletePlan(planId: String): Result<Unit> {
        val existed = plans.value.any { it.id == planId }
        if (!existed) {
            return Result.failure(NoSuchElementException("Rencana kunjungan tidak ditemukan."))
        }
        plans.update { current ->
            current.filterNot { it.id == planId }
        }
        return Result.success(Unit)
    }
}
