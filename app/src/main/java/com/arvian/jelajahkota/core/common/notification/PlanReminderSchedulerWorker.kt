package com.arvian.jelajahkota.core.common.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.arvian.jelajahkota.MainActivity
import com.arvian.jelajahkota.R

/**
 * Local reminder worker executed by WorkManager to notify the user on H-1 (09:00)
 * and Hari-H (07:00) for their saved visit plans.
 */
class PlanReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val planId = inputData.getString(KEY_PLAN_ID).orEmpty()
        val placeName = inputData.getString(KEY_PLACE_NAME).orEmpty().ifBlank { "Destinasi Wisata" }
        val startDateLabel = inputData.getString(KEY_START_DATE_LABEL).orEmpty()
        val isDayBefore = inputData.getBoolean(KEY_IS_DAY_BEFORE, true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        ensureChannel(applicationContext)

        val title = if (isDayBefore) {
            "Besok waktunya jelajah!"
        } else {
            "Hari ini jadwal kunjunganmu!"
        }
        val body = if (isDayBefore) {
            "Rencana kunjungan ke $placeName dijadwalkan besok ($startDateLabel). Siapkan perjalananmu!"
        } else {
            "Selamat berwisata ke $placeName hari ini ($startDateLabel). Nikmati waktumu di JelajahKota!"
        }

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_PLANS)
            putExtra(EXTRA_PLAN_ID, planId)
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            planId.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val notificationId = (planId + if (isDayBefore) "_d1" else "_d0").hashCode()
        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(notificationId, notification)
        }
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "jelajahkota_plan_reminders"
        const val WORK_TAG = "jelajahkota_plan_reminder"
        const val KEY_PLAN_ID = "plan_id"
        const val KEY_PLACE_NAME = "place_name"
        const val KEY_START_DATE_LABEL = "start_date_label"
        const val KEY_IS_DAY_BEFORE = "is_day_before"
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        const val EXTRA_PLAN_ID = "extra_plan_id"
        const val TAB_PLANS = "JADWALKAN"

        fun ensureChannel(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Pengingat Rencana Kunjungan",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifikasi lokal H-1 dan Hari-H untuk jadwal wisata yang Anda simpan."
                }
                manager.createNotificationChannel(channel)
            }
        }
    }
}
