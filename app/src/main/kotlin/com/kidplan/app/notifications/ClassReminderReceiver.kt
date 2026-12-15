package com.kidplan.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kidplan.app.KidPlanApplication
import com.kidplan.app.data.LcpsCalendar
import com.kidplan.app.model.ClassCategory
import com.kidplan.app.model.ScheduleItemType
import java.time.LocalDate

class ClassReminderReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val app = context.applicationContext as? KidPlanApplication ?: return
    val state = app.repository.state.value

    when (intent.action) {
      Intent.ACTION_BOOT_COMPLETED,
      Intent.ACTION_MY_PACKAGE_REPLACED,
      Intent.ACTION_TIME_CHANGED,
      Intent.ACTION_TIMEZONE_CHANGED,
      -> {
        ClassReminderScheduler.syncReminders(context, state)
      }

      ClassReminderScheduler.ACTION_CLASS_REMINDER -> {
        if (!state.notificationSettings.classRemindersEnabled) {
          ClassReminderScheduler.cancelAllReminders(context)
          return
        }

        val kidId = intent.getStringExtra(ClassReminderScheduler.EXTRA_KID_ID).orEmpty()
        val kidName = intent.getStringExtra(ClassReminderScheduler.EXTRA_KID_NAME) ?: "Student"
        val kidEmoji = intent.getStringExtra(ClassReminderScheduler.EXTRA_KID_EMOJI) ?: "🎒"
        val classTitle = intent.getStringExtra(ClassReminderScheduler.EXTRA_CLASS_TITLE) ?: "Scheduled Class"
        val categoryName = intent.getStringExtra(ClassReminderScheduler.EXTRA_CLASS_CATEGORY)
        val startTime = intent.getStringExtra(ClassReminderScheduler.EXTRA_START_TIME).orEmpty()
        val endTime = intent.getStringExtra(ClassReminderScheduler.EXTRA_END_TIME).orEmpty()
        val location = intent.getStringExtra(ClassReminderScheduler.EXTRA_LOCATION).orEmpty()
        val notificationId = intent.getIntExtra(ClassReminderScheduler.EXTRA_NOTIFICATION_ID, 10_001)

        val today = LocalDate.now()
        val isSchoolCore = categoryName == ClassCategory.SCHOOL_CORE.name
        val hasBreakItemToday = state.scheduleItems.any {
          it.kidId == kidId && it.dateIso == today.toString() && it.itemType == ScheduleItemType.BREAK
        }
        val shouldSkipForHoliday = isSchoolCore &&
          state.notificationSettings.skipSchoolClassesOnLcpsHolidays &&
          (LcpsCalendar.isNoSchoolDay(today) || hasBreakItemToday)

        if (!shouldSkipForHoliday) {
          ClassReminderScheduler.postClassReminderNotification(
            context = context,
            notificationId = notificationId,
            kidName = kidName,
            kidEmoji = kidEmoji,
            classTitle = classTitle,
            startTime24 = startTime,
            endTime24 = endTime,
            location = location,
          )
        }

        // Schedule the next upcoming occurrence of all weekly class reminders
        ClassReminderScheduler.syncReminders(context, state)
      }
    }
  }
}
