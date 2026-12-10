package com.arvian.jelajahkota.core.domain.repository

import com.arvian.jelajahkota.core.domain.model.VisitPlan
import com.arvian.jelajahkota.core.domain.model.VisitPlanStatus
import kotlinx.coroutines.flow.Flow

interface PlansRepository {
    fun getPlans(): Flow<List<VisitPlan>>
    fun getPlanById(planId: String): Flow<VisitPlan?>
    suspend fun refresh(): Result<Unit> = Result.success(Unit)
    suspend fun savePlan(plan: VisitPlan): Result<VisitPlan>
    suspend fun updatePlan(
        planId: String,
        startEpochDay: Long,
        endEpochDay: Long,
        visitorCount: Int,
        notes: String
    ): Result<VisitPlan>
    suspend fun updatePlanStatus(planId: String, status: VisitPlanStatus): Result<VisitPlan> =
        Result.failure(UnsupportedOperationException("Perubahan status belum didukung."))
    suspend fun deletePlan(planId: String): Result<Unit>
}
