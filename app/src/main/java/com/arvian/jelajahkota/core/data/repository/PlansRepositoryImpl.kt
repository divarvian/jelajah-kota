package com.arvian.jelajahkota.core.data.repository

import com.arvian.jelajahkota.R
import com.arvian.jelajahkota.core.common.date.IndonesianDateFormatter
import com.arvian.jelajahkota.core.domain.model.VisitPlan
import com.arvian.jelajahkota.core.domain.model.VisitPlanStatus
import com.arvian.jelajahkota.core.domain.repository.PlansRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class PlansRepositoryImpl(
    private val sessionStore: UserSessionStore? = null
) : PlansRepository {

    private val defaultStart = LocalDate.now().plusDays(3)
    private val defaultEnd = defaultStart

    private val seedPlans = listOf(
        VisitPlan(
            id = "plan_1",
            placeId = "place_jodipan",
            placeName = "Kampung Warna-Warni Jodipan",
            placeLocation = "Jl. Juanda, Jodipan, Kec. Blimbing, Kota Malang",
            imageResId = R.drawable.img_destination_jodipan,
            startDate = IndonesianDateFormatter.dayOfWeekDayMonthYear(defaultStart),
            endDate = IndonesianDateFormatter.dayOfWeekDayMonthYear(defaultEnd),
            durationDays = 1,
            visitorCount = 2,
            notes = "Membawa kamera mirrorless & payung lipat.",
            startEpochDay = defaultStart.toEpochDay(),
            endEpochDay = defaultEnd.toEpochDay()
        )
    )

    private val plansByUser = MutableStateFlow(mapOf(DEFAULT_SCOPE to seedPlans))

    private fun currentScopeKey(): String? = when {
        sessionStore == null -> DEFAULT_SCOPE
        else -> sessionStore.currentUser.value?.id
    }

    override fun getPlans(): Flow<List<VisitPlan>> =
        if (sessionStore == null) {
            plansByUser.map { it[DEFAULT_SCOPE].orEmpty() }
        } else {
            combine(sessionStore.currentUser, plansByUser) { user, byUser ->
                if (user == null) {
                    emptyList()
                } else {
                    byUser[user.id] ?: seedPlans
                }
            }
        }

    override fun getPlanById(planId: String): Flow<VisitPlan?> = getPlans().map { list ->
        list.find { it.id == planId }
    }

    override suspend fun savePlan(plan: VisitPlan): Result<VisitPlan> {
        val scopeKey = currentScopeKey()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu untuk menyimpan rencana."))
        plansByUser.update { byUser ->
            val current = byUser[scopeKey] ?: seedPlans
            val updated = (listOf(plan) + current.filterNot { it.id == plan.id })
                .sortedBy { it.startEpochDay }
            byUser + (scopeKey to updated)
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
        val scopeKey = currentScopeKey()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu."))
        if (endEpochDay < startEpochDay) {
            return Result.failure(IllegalArgumentException("Tanggal selesai tidak boleh sebelum tanggal mulai."))
        }
        val todayEpochDay = LocalDate.now().toEpochDay()
        val currentList = plansByUser.value[scopeKey] ?: seedPlans
        val existingPlan = currentList.firstOrNull { it.id == planId }
        val keepingHistoricalDates = existingPlan != null &&
            existingPlan.endEpochDay < todayEpochDay &&
            startEpochDay == existingPlan.startEpochDay &&
            endEpochDay == existingPlan.endEpochDay
        if (startEpochDay < todayEpochDay && !keepingHistoricalDates) {
            return Result.failure(IllegalArgumentException("Tanggal mulai kunjungan tidak boleh di masa lalu."))
        }

        val parsedStart = LocalDate.ofEpochDay(startEpochDay)
        val parsedEnd = LocalDate.ofEpochDay(endEpochDay)
        val duration = (ChronoUnit.DAYS.between(parsedStart, parsedEnd).toInt() + 1).coerceAtLeast(1)
        val formattedStart = IndonesianDateFormatter.dayOfWeekDayMonthYear(parsedStart)
        val formattedEnd = IndonesianDateFormatter.dayOfWeekDayMonthYear(parsedEnd)

        var updated: VisitPlan? = null
        plansByUser.update { byUser ->
            val current = byUser[scopeKey] ?: seedPlans
            val next = current.map { existing ->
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
            byUser + (scopeKey to next)
        }
        return updated?.let { Result.success(it) }
            ?: Result.failure(NoSuchElementException("Rencana kunjungan tidak ditemukan."))
    }

    override suspend fun updatePlanStatus(planId: String, status: VisitPlanStatus): Result<VisitPlan> {
        val scopeKey = currentScopeKey()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu."))
        var updated: VisitPlan? = null
        plansByUser.update { byUser ->
            val current = byUser[scopeKey] ?: seedPlans
            val next = current.map { existing ->
                if (existing.id == planId) {
                    existing.copy(status = status).also { updated = it }
                } else {
                    existing
                }
            }
            byUser + (scopeKey to next)
        }
        return updated?.let { Result.success(it) }
            ?: Result.failure(NoSuchElementException("Rencana kunjungan tidak ditemukan."))
    }

    override suspend fun deletePlan(planId: String): Result<Unit> {
        val scopeKey = currentScopeKey()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu."))
        val current = plansByUser.value[scopeKey] ?: seedPlans
        if (current.none { it.id == planId }) {
            return Result.failure(NoSuchElementException("Rencana kunjungan tidak ditemukan."))
        }
        plansByUser.update { byUser ->
            val list = byUser[scopeKey] ?: seedPlans
            byUser + (scopeKey to list.filterNot { it.id == planId })
        }
        return Result.success(Unit)
    }

    private companion object {
        const val DEFAULT_SCOPE = "_local_default"
    }
}
