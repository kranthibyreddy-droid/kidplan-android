package com.kidplan.app.parentvue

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
import com.kidplan.app.model.ParentVueSyncConfig
import com.kidplan.app.notifications.ClassReminderScheduler
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager job that refreshes LCPS ParentVUE student schedules,
 * assignments, school calendar events, and teacher messages directly on-device.
 */
class ParentVueSyncWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    val app = applicationContext as? KidPlanApplication ?: return Result.success()
    val config = app.repository.state.value.parentVueConfig
    if (!config.autoSyncEnabled || !config.isConfigured) {
      return Result.success()
    }

    return runCatching {
      val summary = app.repository.syncParentVueNow()
      if (summary.newItemsAdded > 0 || summary.newClassesAdded > 0) {
        postUpdateNotification(summary.newItemsAdded, summary.newClassesAdded)
      }
      Result.success()
    }.getOrElse {
      Result.retry()
    }
  }

  private fun postUpdateNotification(newItems: Int, newClasses: Int) {
    if (!ClassReminderScheduler.hasNotificationPermission(applicationContext)) return
    ensureNotificationChannel(applicationContext)

    val detail = buildString {
      if (newItems > 0) append("$newItems new assignment/event(s)")
      if (newItems > 0 && newClasses > 0) append(" and ")
      if (newClasses > 0) append("$newClasses class(es)")
      append(" synced from LCPS ParentVUE.")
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
      .setContentTitle("KidPlan updated from LCPS ParentVUE")
      .setContentText(detail)
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setContentIntent(pendingIntent)
      .setAutoCancel(true)
      .build()

    NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
  }

  companion object {
    const val CHANNEL_ID = "kidplan_parentvue_autosync"
    private const val NOTIFICATION_ID = 2028
    private const val WORK_NAME = "kidplan_parentvue_periodic_sync"

    fun ensureNotificationChannel(context: Context) {
      val manager = context.getSystemService(NotificationManager::class.java) ?: return
      val channel = NotificationChannel(
        CHANNEL_ID,
        "LCPS ParentVUE Auto-Sync",
        NotificationManager.IMPORTANCE_DEFAULT,
      ).apply {
        description = "Notifies when new classes, assignments, or calendar dates sync from LCPS ParentVUE."
      }
      manager.createNotificationChannel(channel)
    }

    fun syncWorkSchedule(context: Context, config: ParentVueSyncConfig) {
      val workManager = WorkManager.getInstance(context.applicationContext)
      if (!config.autoSyncEnabled || !config.isConfigured) {
        workManager.cancelUniqueWork(WORK_NAME)
        return
      }

      val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

      val request = PeriodicWorkRequestBuilder<ParentVueSyncWorker>(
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
