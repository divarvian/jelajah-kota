package com.arvian.jelajahkota.core.common.notification

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.arvian.jelajahkota.core.domain.model.VisitPlan
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

interface PlanReminderScheduler {
    fun hasNotificationPermission(): Boolean
    fun syncReminders(plans: List<VisitPlan>, enabled: Boolean)
    fun cancelAll()
}

class NoOpPlanReminderScheduler(
    private val granted: Boolean = true
) : PlanReminderScheduler {
    override fun hasNotificationPermission(): Boolean = granted
    override fun syncReminders(plans: List<VisitPlan>, enabled: Boolean) = Unit
    override fun cancelAll() = Unit
}

class WorkManagerPlanReminderScheduler(
    private val context: Context,
    private val zoneId: ZoneId = ZoneId.systemDefault()
) : PlanReminderScheduler {

    override fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    override fun syncReminders(plans: List<VisitPlan>, enabled: Boolean) {
        val workManager = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        workManager.cancelAllWorkByTag(PlanReminderWorker.WORK_TAG)
        if (!enabled || plans.isEmpty()) return

        PlanReminderWorker.ensureChannel(context)
        val now = ZonedDateTime.now(zoneId)

        plans.forEach { plan ->
            if (plan.startEpochDay <= 0L) return@forEach
            val startDate = LocalDate.ofEpochDay(plan.startEpochDay)

            // H-1 reminder at 09:00 local time
            computeTriggerDelayMillis(
                targetDate = startDate.minusDays(1),
                targetTime = LocalTime.of(9, 0),
                now = now
            )?.let { delayMs ->
                enqueueReminder(workManager, plan, isDayBefore = true, delayMs = delayMs)
            }

            // Hari-H reminder at 07:00 local time
            computeTriggerDelayMillis(
                targetDate = startDate,
                targetTime = LocalTime.of(7, 0),
                now = now
            )?.let { delayMs ->
                enqueueReminder(workManager, plan, isDayBefore = false, delayMs = delayMs)
            }
        }
    }

    override fun cancelAll() {
        runCatching {
            WorkManager.getInstance(context).cancelAllWorkByTag(PlanReminderWorker.WORK_TAG)
        }
    }

    private fun enqueueReminder(
        workManager: WorkManager,
        plan: VisitPlan,
        isDayBefore: Boolean,
        delayMs: Long
    ) {
        val uniqueName = "plan_reminder_${plan.id}_${if (isDayBefore) "d1" else "d0"}"
        val request = OneTimeWorkRequestBuilder<PlanReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .addTag(PlanReminderWorker.WORK_TAG)
            .setInputData(
                workDataOf(
                    PlanReminderWorker.KEY_PLAN_ID to plan.id,
                    PlanReminderWorker.KEY_PLACE_NAME to plan.placeName,
                    PlanReminderWorker.KEY_START_DATE_LABEL to plan.startDate,
                    PlanReminderWorker.KEY_IS_DAY_BEFORE to isDayBefore
                )
            )
            .build()
        workManager.enqueueUniqueWork(uniqueName, ExistingWorkPolicy.REPLACE, request)
    }

    companion object {
        /**
         * Returns positive delay in millis until [targetDate] at [targetTime], or null if already passed.
         */
        fun computeTriggerDelayMillis(
            targetDate: LocalDate,
            targetTime: LocalTime,
            now: ZonedDateTime
        ): Long? {
            val trigger = ZonedDateTime.of(targetDate, targetTime, now.zone)
            val delay = Duration.between(now, trigger).toMillis()
            return if (delay > 0L) delay else null
        }
    }
}
