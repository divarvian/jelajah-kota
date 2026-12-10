package com.arvian.jelajahkota.core.data.supabase.repository

import com.arvian.jelajahkota.core.common.dispatcher.DefaultDispatcherProvider
import com.arvian.jelajahkota.core.common.dispatcher.DispatcherProvider
import com.arvian.jelajahkota.core.data.supabase.SupabaseErrorMapper
import com.arvian.jelajahkota.core.data.supabase.dto.SupabaseMappers.toDomain
import com.arvian.jelajahkota.core.data.supabase.dto.VisitPlanDto
import com.arvian.jelajahkota.core.data.supabase.dto.VisitPlanInsertDto
import com.arvian.jelajahkota.core.data.supabase.dto.VisitPlanStatusUpdateDto
import com.arvian.jelajahkota.core.data.supabase.dto.VisitPlanUpdateDto
import com.arvian.jelajahkota.core.domain.model.VisitPlan
import com.arvian.jelajahkota.core.domain.model.VisitPlanStatus
import com.arvian.jelajahkota.core.domain.repository.PlansRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Full 3NF Supabase [PlansRepository]:
 * - Joins live `place:places(name, location, image_url)` (preserves remote photos across restarts)
 * - Supports full CRUD: Create, Read, Update (`start_date`, `end_date`, `visitor_count`, `notes`), Delete
 */
class SupabasePlansRepositoryImpl(
    private val client: SupabaseClient,
    private val authRepository: SupabaseAuthRepositoryImpl,
    dispatchers: DispatcherProvider = DefaultDispatcherProvider()
) : PlansRepository {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val plans = MutableStateFlow<List<VisitPlan>>(emptyList())
    @Volatile
    private var lastLoadedUserId: String? = null

    init {
        scope.launch {
            authRepository.getCurrentUser().collect { user ->
                if (user == null) {
                    lastLoadedUserId = null
                    plans.value = emptyList()
                } else {
                    if (lastLoadedUserId != null && lastLoadedUserId != user.id) {
                        plans.value = emptyList()
                    }
                    lastLoadedUserId = user.id
                    refreshPlans(user.id)
                }
            }
        }
    }

    override suspend fun refresh(): Result<Unit> {
        val userId = authRepository.currentUserIdOrNull() ?: return Result.success(Unit)
        return refreshPlans(userId)
    }

    private suspend fun refreshPlans(userId: String): Result<Unit> {
        return try {
            val rows = client.from("visit_plans")
                .select(columns = PLAN_SELECT_COLUMNS) {
                    filter { eq("user_id", userId) }
                    order("start_date", Order.ASCENDING)
                }
                .decodeList<VisitPlanDto>()
            plans.value = rows.map { it.toDomain() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal memuat rencana kunjungan.")
                )
            )
        }
    }

    override fun getPlans(): Flow<List<VisitPlan>> = plans.asStateFlow()

    override fun getPlanById(planId: String): Flow<VisitPlan?> =
        plans.map { list -> list.find { it.id == planId } }

    override suspend fun savePlan(plan: VisitPlan): Result<VisitPlan> {
        val userId = authRepository.currentUserIdOrNull()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu untuk menyimpan rencana."))

        val startDate = if (plan.startEpochDay != 0L) LocalDate.ofEpochDay(plan.startEpochDay) else LocalDate.now()
        val endDate = if (plan.endEpochDay != 0L) LocalDate.ofEpochDay(plan.endEpochDay) else startDate
        val validEnd = if (endDate.isBefore(startDate)) startDate else endDate

        val payload = VisitPlanInsertDto(
            userId = userId,
            placeId = plan.placeId,
            startDate = startDate.toString(),
            endDate = validEnd.toString(),
            visitorCount = plan.visitorCount.coerceIn(VisitPlan.MIN_VISITORS, VisitPlan.MAX_VISITORS),
            notes = plan.notes.trim().take(VisitPlan.MAX_NOTES_LENGTH),
            status = plan.status.code
        )

        return try {
            val saved = client.from("visit_plans")
                .insert(payload) { select(columns = PLAN_SELECT_COLUMNS) }
                .decodeSingle<VisitPlanDto>()
                .toDomain(
                    fallbackPlaceName = plan.placeName,
                    fallbackPlaceLocation = plan.placeLocation,
                    fallbackImageUrl = plan.imageUrl
                )
            plans.update { current ->
                (listOf(saved) + current.filterNot { it.id == saved.id })
                    .sortedBy { it.startEpochDay }
            }
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal menyimpan rencana kunjungan.")
                )
            )
        }
    }

    override suspend fun updatePlan(
        planId: String,
        startEpochDay: Long,
        endEpochDay: Long,
        visitorCount: Int,
        notes: String
    ): Result<VisitPlan> {
        val userId = authRepository.currentUserIdOrNull()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu."))
        if (endEpochDay < startEpochDay) {
            return Result.failure(IllegalArgumentException("Tanggal selesai tidak boleh sebelum tanggal mulai."))
        }
        val todayEpochDay = LocalDate.now().toEpochDay()
        val existingPlan = plans.value.firstOrNull { it.id == planId }
        val keepingHistoricalDates = existingPlan != null &&
            existingPlan.endEpochDay < todayEpochDay &&
            startEpochDay == existingPlan.startEpochDay &&
            endEpochDay == existingPlan.endEpochDay
        if (startEpochDay < todayEpochDay && !keepingHistoricalDates) {
            return Result.failure(IllegalArgumentException("Tanggal mulai kunjungan tidak boleh di masa lalu."))
        }

        val payload = VisitPlanUpdateDto(
            startDate = LocalDate.ofEpochDay(startEpochDay).toString(),
            endDate = LocalDate.ofEpochDay(endEpochDay).toString(),
            visitorCount = visitorCount.coerceIn(VisitPlan.MIN_VISITORS, VisitPlan.MAX_VISITORS),
            notes = notes.trim().take(VisitPlan.MAX_NOTES_LENGTH)
        )

        return try {
            val saved = client.from("visit_plans")
                .update(payload) {
                    select(columns = PLAN_SELECT_COLUMNS)
                    filter {
                        eq("id", planId)
                        eq("user_id", userId)
                    }
                }
                .decodeSingle<VisitPlanDto>()
                .toDomain(
                    fallbackPlaceName = existingPlan?.placeName ?: "Destinasi Wisata",
                    fallbackPlaceLocation = existingPlan?.placeLocation.orEmpty(),
                    fallbackImageUrl = existingPlan?.imageUrl
                )
            plans.update { current ->
                current.map { if (it.id == planId) saved else it }
                    .sortedBy { it.startEpochDay }
            }
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal memperbarui rencana kunjungan.")
                )
            )
        }
    }

    override suspend fun updatePlanStatus(planId: String, status: VisitPlanStatus): Result<VisitPlan> {
        val userId = authRepository.currentUserIdOrNull()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu."))
        val existingPlan = plans.value.firstOrNull { it.id == planId }
        return try {
            val saved = client.from("visit_plans")
                .update(VisitPlanStatusUpdateDto(status = status.code)) {
                    select(columns = PLAN_SELECT_COLUMNS)
                    filter {
                        eq("id", planId)
                        eq("user_id", userId)
                    }
                }
                .decodeSingle<VisitPlanDto>()
                .toDomain(
                    fallbackPlaceName = existingPlan?.placeName ?: "Destinasi Wisata",
                    fallbackPlaceLocation = existingPlan?.placeLocation.orEmpty(),
                    fallbackImageUrl = existingPlan?.imageUrl
                )
            plans.update { current ->
                current.map { if (it.id == planId) saved else it }
                    .sortedBy { it.startEpochDay }
            }
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal memperbarui status rencana kunjungan.")
                )
            )
        }
    }

    override suspend fun deletePlan(planId: String): Result<Unit> {
        val userId = authRepository.currentUserIdOrNull()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu."))
        return try {
            client.from("visit_plans").delete {
                filter {
                    eq("id", planId)
                    eq("user_id", userId)
                }
            }
            plans.update { current -> current.filterNot { it.id == planId } }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal menghapus rencana kunjungan.")
                )
            )
        }
    }

    companion object {
        internal val PLAN_SELECT_COLUMNS = Columns.raw(
            "id, user_id, place_id, start_date, end_date, visitor_count, notes, status, created_at, " +
                "place:places(name, location, image_url)"
        )
    }
}
