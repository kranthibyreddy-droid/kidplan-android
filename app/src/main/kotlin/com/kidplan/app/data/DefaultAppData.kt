package com.kidplan.app.data

import com.kidplan.app.model.ClassCategory
import com.kidplan.app.model.EmailSyncConfig
import com.kidplan.app.model.ItemPriority
import com.kidplan.app.model.KidPlanDatabaseState
import com.kidplan.app.model.KidProfile
import com.kidplan.app.model.OnDeviceAiConfig
import com.kidplan.app.model.ScheduleItem
import com.kidplan.app.model.ScheduleItemType
import com.kidplan.app.model.SyncedEmailRecord
import com.kidplan.app.model.WeeklyClass
import java.time.LocalDate

/**
 * Clean, generic initial state and optional sample schedule factory for KidPlan.
 * Contains no personal emails, student names, or family-specific credentials.
 */
object DefaultAppData {
  const val SAMPLE_KID_ONE = "kid_sample_1"
  const val SAMPLE_KID_TWO = "kid_sample_2"

  /**
   * Fresh initial state for a new user: starts clean so the user adds their own
   * children and selects their own email account during initial setup.
   */
  fun createEmptyInitialState(): KidPlanDatabaseState {
    return KidPlanDatabaseState(
      kids = emptyList(),
      weeklyClasses = emptyList(),
      scheduleItems = emptyList(),
      syncedEmails = emptyList(),
      aiConfig = OnDeviceAiConfig(),
      emailSyncConfig = EmailSyncConfig(),
    )
  }

  /**
   * Generic fictional sample schedule used for unit tests and the optional
   * "Load Sample Schedule" demo button in Settings.
   */
  fun createSampleState(referenceDate: LocalDate = LocalDate.now()): KidPlanDatabaseState {
    val tomorrow = referenceDate.plusDays(1)
    val inThreeDays = referenceDate.plusDays(3)
    val inSixDays = referenceDate.plusDays(6)

    val kids = listOf(
      KidProfile(
        id = SAMPLE_KID_ONE,
        name = "Alex",
        grade = "Grade 5",
        school = "Maple Elementary School",
        homeroomTeacher = "Ms. Jordan",
        teacherEmail = "jordan@school.edu",
        sectionCode = "5A",
        avatarEmoji = "🚀",
        accentColorHex = 0xFF2563EB,
        starsEarned = 4,
      ),
      KidProfile(
        id = SAMPLE_KID_TWO,
        name = "Maya",
        grade = "Grade 2",
        school = "Oak Elementary School",
        homeroomTeacher = "Mr. Lee",
        teacherEmail = "lee@school.edu",
        sectionCode = "2B",
        avatarEmoji = "🦖",
        accentColorHex = 0xFF0D9488,
        starsEarned = 3,
      ),
    )

    val weeklyClasses = buildList {
      for (day in 1..5) {
        add(
          WeeklyClass(
            id = "sample_cls_kid1_school_$day",
            kidId = SAMPLE_KID_ONE,
            title = "Maple Elementary — Grade 5",
            subject = "Homeroom, ELA, Math & Science",
            teacherOrLocation = "Ms. Jordan (Room 5A)",
            dayOfWeek = day,
            startTime = "07:50",
            endTime = "14:35",
            category = ClassCategory.SCHOOL_CORE,
            notes = "Check daily reading and math practice.",
          ),
        )
        add(
          WeeklyClass(
            id = "sample_cls_kid2_school_$day",
            kidId = SAMPLE_KID_TWO,
            title = "Oak Elementary — Grade 2",
            subject = "Homeroom, Phonics & Math",
            teacherOrLocation = "Mr. Lee (Room 2B)",
            dayOfWeek = day,
            startTime = "07:50",
            endTime = "14:35",
            category = ClassCategory.SCHOOL_CORE,
            notes = "Bring reading folder every morning.",
          ),
        )
      }
      add(
        WeeklyClass(
          id = "sample_cls_kid1_math_wed",
          kidId = SAMPLE_KID_ONE,
          title = "After-School Math Club",
          subject = "Mathematics",
          teacherOrLocation = "Community Learning Center",
          dayOfWeek = 3,
          startTime = "18:05",
          endTime = "19:35",
          category = ClassCategory.RSM_MATH,
          notes = "Weekly problem set due before class.",
        ),
      )
      add(
        WeeklyClass(
          id = "sample_cls_kid2_music_sat",
          kidId = SAMPLE_KID_TWO,
          title = "Music Lesson",
          subject = "Music",
          teacherOrLocation = "Music Studio",
          dayOfWeek = 6,
          startTime = "10:00",
          endTime = "11:00",
          category = ClassCategory.MUSIC,
          notes = "Practice weekly scales before lesson.",
        ),
      )
    }

    val scheduleItems = listOf(
      ScheduleItem(
        id = "sample_item_essay",
        kidId = SAMPLE_KID_ONE,
        title = "Science Reading Essay Due",
        description = "Complete short persuasive paragraph and review rubric.",
        itemType = ScheduleItemType.PROJECT,
        dateIso = tomorrow.toString(),
        subject = "Reading & ELA",
        priority = ItemPriority.HIGH,
      ),
      ScheduleItem(
        id = "sample_item_math_quiz",
        kidId = SAMPLE_KID_TWO,
        title = "Measurement Quiz",
        description = "Practice measuring inches and centimeters with a ruler.",
        itemType = ScheduleItemType.TEST,
        dateIso = inThreeDays.toString(),
        subject = "Math",
        priority = ItemPriority.HIGH,
      ),
      ScheduleItem(
        id = "sample_item_spelling",
        kidId = SAMPLE_KID_TWO,
        title = "Weekly Spelling Practice",
        description = "Review this week's spelling pattern words.",
        itemType = ScheduleItemType.HOMEWORK,
        dateIso = inSixDays.toString(),
        subject = "Spelling",
        priority = ItemPriority.MEDIUM,
        studyWords = listOf("bigger", "biggest", "running", "swimmer", "clapped"),
      ),
    )

    val syncedEmails = listOf(
      SyncedEmailRecord(
        id = "sample_update_1",
        sender = "Ms. Jordan <jordan@school.edu>",
        subject = "Grade 5 Weekly Update",
        date = referenceDate.toString(),
        matchedKidIds = listOf(SAMPLE_KID_ONE),
        extractedCount = 1,
        summary = "Sample weekly school update loaded locally.",
        syncedAtEpochMs = System.currentTimeMillis(),
        parserSource = "Sample Data",
      ),
    )

    return KidPlanDatabaseState(
      kids = kids,
      weeklyClasses = weeklyClasses,
      scheduleItems = scheduleItems,
      syncedEmails = syncedEmails,
      aiConfig = OnDeviceAiConfig(
        lastAiStatusNote = "Sample schedule loaded locally • Add your own kids or sync your email in Settings.",
      ),
      emailSyncConfig = EmailSyncConfig(hasCompletedInitialSetup = true),
    )
  }
}
