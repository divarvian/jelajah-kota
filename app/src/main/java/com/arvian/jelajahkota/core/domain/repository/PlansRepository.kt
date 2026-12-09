package com.arvian.jelajahkota.core.domain.repository

import com.arvian.jelajahkota.core.domain.model.VisitPlan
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
    suspend fun deletePlan(planId: String): Result<Unit>
}
