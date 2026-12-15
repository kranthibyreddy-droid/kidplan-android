package com.kidplan.app.notifications

import android.Manifest
import android.app.AlarmManager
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
import com.kidplan.app.MainActivity
import com.kidplan.app.R
import com.kidplan.app.data.LcpsCalendar
import com.kidplan.app.model.ClassCategory
import com.kidplan.app.model.KidPlanDatabaseState
import com.kidplan.app.model.ScheduleItem
import com.kidplan.app.model.ScheduleItemType
import com.kidplan.app.model.WeeklyClass
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ScheduledClassReminder(
  val weeklyClass: WeeklyClass,
  val kidName: String,
  val kidEmoji: String,
  val classStartDateTime: ZonedDateTime,
  val triggerDateTime: ZonedDateTime,
  val requestCode: Int,
)

/**
 * Pure date/time calculator for scheduling class reminders 1 hour before each weekly class,
 * while respecting Loudoun County Public Schools (LCPS) holidays and breaks.
 */
object ClassReminderCalculator {
  const val DEFAULT_LEAD_MINUTES = 60L
  private const val MAX_LOOKAHEAD_DAYS = 120L

  fun computeNextOccurrence(
    weeklyClass: WeeklyClass,
    now: ZonedDateTime,
    leadMinutes: Long = DEFAULT_LEAD_MINUTES,
    skipSchoolClassesOnLcpsHolidays: Boolean = true,
    scheduleItems: List<ScheduleItem> = emptyList(),
  ): Pair<ZonedDateTime, ZonedDateTime>? {
    val startTime = runCatching { LocalTime.parse(weeklyClass.startTime) }.getOrNull() ?: return null
    val breakDatesForKid = if (weeklyClass.category == ClassCategory.SCHOOL_CORE) {
      scheduleItems
        .filter { it.kidId == weeklyClass.kidId && it.itemType == ScheduleItemType.BREAK }
        .map { it.dateIso }
        .toSet()
    } else {
      emptySet()
    }

    val startDate = now.toLocalDate()
    for (offset in 0L..MAX_LOOKAHEAD_DAYS) {
      val candidateDate = startDate.plusDays(offset)
      if (candidateDate.dayOfWeek.value != weeklyClass.dayOfWeek) continue

      if (weeklyClass.category == ClassCategory.SCHOOL_CORE && skipSchoolClassesOnLcpsHolidays) {
        if (LcpsCalendar.isNoSchoolDay(candidateDate) || candidateDate.toString() in breakDatesForKid) {
          continue
        }
      }

      val classStart = candidateDate.atTime(startTime).atZone(now.zone)
      val triggerTime = classStart.minusMinutes(leadMinutes)
      if (triggerTime.isAfter(now)) {
        return classStart to triggerTime
      }
    }
    return null
  }

  fun computeUpcomingReminders(
    state: KidPlanDatabaseState,
    now: ZonedDateTime = ZonedDateTime.now(),
  ): List<ScheduledClassReminder> {
    val kidsById = state.kids.associateBy { it.id }
    val leadMinutes = state.notificationSettings.leadTimeMinutes.coerceAtLeast(1).toLong()
    val skipHolidays = state.notificationSettings.skipSchoolClassesOnLcpsHolidays

    return state.weeklyClasses.mapNotNull { weeklyClass ->
      val occurrence = computeNextOccurrence(
        weeklyClass = weeklyClass,
        now = now,
        leadMinutes = leadMinutes,
        skipSchoolClassesOnLcpsHolidays = skipHolidays,
        scheduleItems = state.scheduleItems,
      ) ?: return@mapNotNull null

      val kid = kidsById[weeklyClass.kidId]
      ScheduledClassReminder(
        weeklyClass = weeklyClass,
        kidName = kid?.name ?: "Student",
        kidEmoji = kid?.avatarEmoji ?: "🎒",
        classStartDateTime = occurrence.first,
        triggerDateTime = occurrence.second,
        requestCode = requestCodeForClass(weeklyClass.id),
      )
    }.sortedBy { it.triggerDateTime }
  }

  fun requestCodeForClass(classId: String): Int {
    return 10_000 + (classId.hashCode() and 0x7FFF)
  }
}

object ClassReminderScheduler {
  const val CHANNEL_ID = "kidplan_class_reminders"
  const val ACTION_CLASS_REMINDER = "com.kidplan.app.ACTION_CLASS_REMINDER"

  const val EXTRA_CLASS_ID = "extra_class_id"
  const val EXTRA_KID_ID = "extra_kid_id"
  const val EXTRA_KID_NAME = "extra_kid_name"
  const val EXTRA_KID_EMOJI = "extra_kid_emoji"
  const val EXTRA_CLASS_TITLE = "extra_class_title"
  const val EXTRA_CLASS_CATEGORY = "extra_class_category"
  const val EXTRA_START_TIME = "extra_start_time"
  const val EXTRA_END_TIME = "extra_end_time"
  const val EXTRA_LOCATION = "extra_location"
  const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

  private const val PREFS_NAME = "kidplan_class_reminder_prefs"
  private const val KEY_REQUEST_CODES = "scheduled_request_codes"
  private val time12Fmt = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

  fun ensureNotificationChannel(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    val channel = NotificationChannel(
      CHANNEL_ID,
      "Class Reminders (1 hr before)",
      NotificationManager.IMPORTANCE_HIGH,
    ).apply {
      description = "Push notifications sent 1 hour before each scheduled school or activity class."
      enableVibration(true)
    }
    manager.createNotificationChannel(channel)
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  /**
   * Synchronizes AlarmManager alarms with the current [KidPlanDatabaseState].
   * Cancels all previously scheduled alarms first; when class reminders are enabled,
   * schedules the next 1-hour-before reminder for every weekly class.
   */
  fun syncReminders(
    context: Context,
    state: KidPlanDatabaseState,
    now: ZonedDateTime = ZonedDateTime.now(),
  ) {
    val appContext = context.applicationContext
    ensureNotificationChannel(appContext)
    cancelAllReminders(appContext)

    if (!state.notificationSettings.classRemindersEnabled) return

    val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
    val upcoming = ClassReminderCalculator.computeUpcomingReminders(state, now)
    val scheduledCodes = mutableSetOf<String>()

    val canUseExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      alarmManager.canScheduleExactAlarms()
    } else {
      true
    }

    for (reminder in upcoming) {
      val intent = Intent(appContext, ClassReminderReceiver::class.java).apply {
        action = ACTION_CLASS_REMINDER
        putExtra(EXTRA_CLASS_ID, reminder.weeklyClass.id)
        putExtra(EXTRA_KID_ID, reminder.weeklyClass.kidId)
        putExtra(EXTRA_KID_NAME, reminder.kidName)
        putExtra(EXTRA_KID_EMOJI, reminder.kidEmoji)
        putExtra(EXTRA_CLASS_TITLE, reminder.weeklyClass.title)
        putExtra(EXTRA_CLASS_CATEGORY, reminder.weeklyClass.category.name)
        putExtra(EXTRA_START_TIME, reminder.weeklyClass.startTime)
        putExtra(EXTRA_END_TIME, reminder.weeklyClass.endTime)
        putExtra(EXTRA_LOCATION, reminder.weeklyClass.teacherOrLocation)
        putExtra(EXTRA_NOTIFICATION_ID, reminder.requestCode)
      }

      val pendingIntent = PendingIntent.getBroadcast(
        appContext,
        reminder.requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

      val triggerAtMillis = reminder.triggerDateTime.toInstant().toEpochMilli()
      runCatching {
        if (canUseExact) {
          alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent,
          )
        } else {
          alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent,
          )
        }
        scheduledCodes += reminder.requestCode.toString()
      }.onFailure {
        // Fallback if exact alarm permission was revoked between check and schedule
        runCatching {
          alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent,
          )
          scheduledCodes += reminder.requestCode.toString()
        }
      }
    }

    appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putStringSet(KEY_REQUEST_CODES, scheduledCodes)
      .apply()
  }

  fun cancelAllReminders(context: Context) {
    val appContext = context.applicationContext
    val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
    val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val existing = prefs.getStringSet(KEY_REQUEST_CODES, emptySet()).orEmpty()

    for (codeStr in existing) {
      val code = codeStr.toIntOrNull() ?: continue
      val intent = Intent(appContext, ClassReminderReceiver::class.java).apply {
        action = ACTION_CLASS_REMINDER
      }
      val pendingIntent = PendingIntent.getBroadcast(
        appContext,
        code,
        intent,
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
      )
      if (pendingIntent != null) {
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
      }
    }

    prefs.edit().remove(KEY_REQUEST_CODES).apply()
  }

  fun postClassReminderNotification(
    context: Context,
    notificationId: Int,
    kidName: String,
    kidEmoji: String,
    classTitle: String,
    startTime24: String,
    endTime24: String,
    location: String,
    isTest: Boolean = false,
  ): Boolean {
    val appContext = context.applicationContext
    if (!hasNotificationPermission(appContext)) return false
    ensureNotificationChannel(appContext)

    val formattedStart = formatTime(startTime24)
    val formattedEnd = formatTime(endTime24)
    val timeRange = if (formattedEnd.isNotBlank()) "$formattedStart – $formattedEnd" else formattedStart

    val titlePrefix = if (isTest) "Test Reminder • " else ""
    val contentTitle = "${titlePrefix}$kidEmoji $kidName: Class in 1 hour"
    val contentText = buildString {
      append("$classTitle starts at $formattedStart")
      if (location.isNotBlank()) {
        append(" • $location")
      }
    }
    val bigText = buildString {
      append("$classTitle ($timeRange)")
      if (location.isNotBlank()) {
        append("\nLocation / Teacher: $location")
      }
      append("\nReminder sent 1 hour before class time.")
    }

    val openAppIntent = Intent(appContext, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val contentPendingIntent = PendingIntent.getActivity(
      appContext,
      notificationId,
      openAppIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_stat_kp)
      .setContentTitle(contentTitle)
      .setContentText(contentText)
      .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setCategory(NotificationCompat.CATEGORY_REMINDER)
      .setContentIntent(contentPendingIntent)
      .setAutoCancel(true)
      .build()

    NotificationManagerCompat.from(appContext).notify(notificationId, notification)
    return true
  }

  fun sendTestNotification(context: Context, state: KidPlanDatabaseState): Boolean {
    val next = ClassReminderCalculator.computeUpcomingReminders(state).firstOrNull()
    return if (next != null) {
      postClassReminderNotification(
        context = context,
        notificationId = 99_999,
        kidName = next.kidName,
        kidEmoji = next.kidEmoji,
        classTitle = next.weeklyClass.title,
        startTime24 = next.weeklyClass.startTime,
        endTime24 = next.weeklyClass.endTime,
        location = next.weeklyClass.teacherOrLocation,
        isTest = true,
      )
    } else {
      postClassReminderNotification(
        context = context,
        notificationId = 99_999,
        kidName = "KidPlan",
        kidEmoji = "🎒",
        classTitle = "Upcoming Class",
        startTime24 = "18:05",
        endTime24 = "20:05",
        location = "Main Classroom",
        isTest = true,
      )
    }
  }

  private fun formatTime(time24: String): String {
    if (time24.isBlank()) return ""
    return runCatching { LocalTime.parse(time24).format(time12Fmt) }.getOrDefault(time24)
  }
}
