package com.kidplan.app.notifications

import com.kidplan.app.data.DefaultAppData
import com.kidplan.app.data.KidPlanRepository
import com.kidplan.app.model.ClassCategory
import com.kidplan.app.model.WeeklyClass
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ClassReminderCalculatorTest {

  private val zone = ZoneId.of("America/New_York")

  @Test
  fun schedulesReminderExactlyOneHourBeforeClassTime() {
    val mathClass = WeeklyClass(
      id = "cls_math_mon",
      kidId = DefaultAppData.SAMPLE_KID_TWO,
      title = "After-School Math Club",
      subject = "Mathematics",
      teacherOrLocation = "Community Center",
      dayOfWeek = 1, // Monday
      startTime = "18:05",
      endTime = "20:05",
      category = ClassCategory.RSM_MATH,
    )

    // Monday Nov 23, 2026 at 16:00 -> should fire same day at 17:05 (1 hour before 18:05)
    val now = ZonedDateTime.of(LocalDate.of(2026, 11, 23), LocalTime.of(16, 0), zone)
    val result = ClassReminderCalculator.computeNextOccurrence(mathClass, now)
    assertNotNull(result)
    val (classStart, triggerTime) = result!!
    assertEquals(ZonedDateTime.of(LocalDate.of(2026, 11, 23), LocalTime.of(18, 5), zone), classStart)
    assertEquals(ZonedDateTime.of(LocalDate.of(2026, 11, 23), LocalTime.of(17, 5), zone), triggerTime)

    // If it is already 17:10 (past the 1-hr trigger), should advance to next Monday Nov 30 at 17:05
    val afterTrigger = ZonedDateTime.of(LocalDate.of(2026, 11, 23), LocalTime.of(17, 10), zone)
    val nextWeek = ClassReminderCalculator.computeNextOccurrence(mathClass, afterTrigger)
    assertNotNull(nextWeek)
    assertEquals(ZonedDateTime.of(LocalDate.of(2026, 11, 30), LocalTime.of(17, 5), zone), nextWeek!!.second)
  }

  @Test
  fun skipsLcpsHolidaysForRegularSchoolClasses() {
    val wedSchoolClass = WeeklyClass(
      id = "cls_school_3",
      kidId = DefaultAppData.SAMPLE_KID_ONE,
      title = "Maple Elementary — Grade 5",
      subject = "Homeroom",
      teacherOrLocation = "Ms. Jordan",
      dayOfWeek = 3, // Wednesday
      startTime = "07:50",
      endTime = "14:35",
      category = ClassCategory.SCHOOL_CORE,
    )

    // Tuesday Nov 24, 2026 evening -> Wed Nov 25 is LCPS Thanksgiving Break, so skip to Wed Dec 2 at 06:50!
    val now = ZonedDateTime.of(LocalDate.of(2026, 11, 24), LocalTime.of(20, 0), zone)
    val result = ClassReminderCalculator.computeNextOccurrence(
      weeklyClass = wedSchoolClass,
      now = now,
      skipSchoolClassesOnLcpsHolidays = true,
    )
    assertNotNull(result)
    assertEquals(ZonedDateTime.of(LocalDate.of(2026, 12, 2), LocalTime.of(7, 50), zone), result!!.first)
    assertEquals(ZonedDateTime.of(LocalDate.of(2026, 12, 2), LocalTime.of(6, 50), zone), result.second)

    // If holiday skipping is disabled, it fires on Wed Nov 25 at 06:50
    val withoutSkip = ClassReminderCalculator.computeNextOccurrence(
      weeklyClass = wedSchoolClass,
      now = now,
      skipSchoolClassesOnLcpsHolidays = false,
    )
    assertNotNull(withoutSkip)
    assertEquals(ZonedDateTime.of(LocalDate.of(2026, 11, 25), LocalTime.of(6, 50), zone), withoutSkip!!.second)
  }

  @Test
  fun computesSortedUpcomingRemindersForAllWeeklyClasses() {
    val state = DefaultAppData.createSampleState(LocalDate.of(2026, 11, 23))
    val now = ZonedDateTime.of(LocalDate.of(2026, 11, 23), LocalTime.of(22, 0), zone)
    val reminders = ClassReminderCalculator.computeUpcomingReminders(state, now)

    assertEquals(state.weeklyClasses.size, reminders.size)
    // First reminders should be Tue Nov 24 at 06:50 (1 hour before 07:50 elementary school)
    assertEquals(LocalDate.of(2026, 11, 24), reminders.first().triggerDateTime.toLocalDate())
    assertEquals(LocalTime.of(6, 50), reminders.first().triggerDateTime.toLocalTime())

    // Verify chronological ordering
    for (i in 1 until reminders.size) {
      assertFalse(reminders[i].triggerDateTime.isBefore(reminders[i - 1].triggerDateTime))
    }
  }

  @Test
  fun repositoryTogglesClassRemindersAndTriggersCallback() = runTest {
    var syncedEnabled: Boolean? = null
    val repo = KidPlanRepository(
      storageFile = null,
      onStatePersisted = { state ->
        syncedEnabled = state.notificationSettings.classRemindersEnabled
      },
    )

    assertFalse(repo.state.value.notificationSettings.classRemindersEnabled)

    repo.setClassRemindersEnabled(true)
    assertTrue(repo.state.value.notificationSettings.classRemindersEnabled)
    assertEquals(60, repo.state.value.notificationSettings.leadTimeMinutes)
    assertEquals(true, syncedEnabled)

    repo.setClassRemindersEnabled(false)
    assertFalse(repo.state.value.notificationSettings.classRemindersEnabled)
    assertEquals(false, syncedEnabled)
  }
}
