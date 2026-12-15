package com.kidplan.app.email

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kidplan.app.KidPlanApplication
import com.kidplan.app.MainActivity
import com.kidplan.app.R
import com.kidplan.app.model.EmailSyncConfig
import com.kidplan.app.notifications.ClassReminderScheduler
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager job that fetches new school emails directly from the user's configured
 * IMAP inbox and parses them 100% locally using On-Device AI (Gemini Nano / local smart parser).
 */
class ImapEmailSyncWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    val app = applicationContext as? KidPlanApplication ?: return Result.success()
    val config = app.repository.state.value.emailSyncConfig
    if (!config.autoSyncEnabled || !config.isConfigured) {
      return Result.success()
    }

    return runCatching {
      val summary = app.repository.syncConfiguredEmailNow()
      if (summary.newItemsAdded > 0 || summary.newClassesAdded > 0) {
        postSyncUpdateNotification(summary.newItemsAdded, summary.newClassesAdded, config.emailAddress)
      }
      Result.success()
    }.getOrElse {
      Result.retry()
    }
  }

  private fun postSyncUpdateNotification(newItems: Int, newClasses: Int, email: String) {
    if (!ClassReminderScheduler.hasNotificationPermission(applicationContext)) return
    ensureNotificationChannel(applicationContext)

    val detail = buildString {
      if (newItems > 0) append("$newItems new school task/event(s)")
      if (newItems > 0 && newClasses > 0) append(" and ")
      if (newClasses > 0) append("$newClasses class(es)")
      append(" extracted on-device from $email.")
    }

    val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
      applicationContext,
      NOTIFICATION_ID,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_stat_kp)
      .setContentTitle("KidPlan synced new school updates")
      .setContentText(detail)
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setContentIntent(pendingIntent)
      .setAutoCancel(true)
      .build()

    NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
  }

  companion object {
    const val CHANNEL_ID = "kidplan_email_autosync"
    private const val NOTIFICATION_ID = 2027
    private const val WORK_NAME = "kidplan_imap_periodic_sync"

    fun ensureNotificationChannel(context: Context) {
      val manager = context.getSystemService(NotificationManager::class.java) ?: return
      val channel = NotificationChannel(
        CHANNEL_ID,
        "School Email Auto-Sync",
        NotificationManager.IMPORTANCE_DEFAULT,
      ).apply {
        description = "Notifies when new school tasks or classes are auto-synced and parsed on-device."
      }
      manager.createNotificationChannel(channel)
    }

    fun syncWorkSchedule(context: Context, config: EmailSyncConfig) {
      val workManager = WorkManager.getInstance(context.applicationContext)
      if (!config.autoSyncEnabled || !config.isConfigured) {
        workManager.cancelUniqueWork(WORK_NAME)
        return
      }

      val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

      val request = PeriodicWorkRequestBuilder<ImapEmailSyncWorker>(
        config.syncIntervalHours.coerceAtLeast(1L),
        TimeUnit.HOURS,
      )
        .setConstraints(constraints)
        .build()

      workManager.enqueueUniquePeriodicWork(
        WORK_NAME,
        ExistingPeriodicWorkPolicy.UPDATE,
        request,
      )
    }
  }
}
