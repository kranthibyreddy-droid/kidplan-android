package com.kidplan.app.data

import com.kidplan.app.gmail.RawGmailMessage
import com.kidplan.app.model.ClassCategory
import com.kidplan.app.model.ItemPriority
import com.kidplan.app.model.ScheduleItemType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class KidPlanRepositoryTest {

  @Test
  fun togglingTaskAwardsAndRemovesStars() = runTest {
    val repo = KidPlanRepository(
      storageFile = null,
      initialState = DefaultAppData.createSampleState(LocalDate.of(2026, 11, 23)),
    )
    val initialStars = repo.state.value.kids.first { it.id == DefaultAppData.SAMPLE_KID_ONE }.starsEarned
    val essayId = "sample_item_essay"

    repo.toggleItemCompleted(essayId)
    assertEquals(
      initialStars + 1,
      repo.state.value.kids.first { it.id == DefaultAppData.SAMPLE_KID_ONE }.starsEarned,
    )
    assertTrue(repo.state.value.scheduleItems.first { it.id == essayId }.isCompleted)

    repo.toggleItemCompleted(essayId)
    assertEquals(
      initialStars,
      repo.state.value.kids.first { it.id == DefaultAppData.SAMPLE_KID_ONE }.starsEarned,
    )
  }

  @Test
  fun ingestingDuplicateEmailDoesNotDuplicateScheduleItems() = runTest {
    val repo = KidPlanRepository(
      storageFile = null,
      initialState = DefaultAppData.createSampleState(LocalDate.of(2026, 11, 23)),
    )
    val email = RawGmailMessage(
      id = "dup_test_1",
      sender = "jordan@school.edu",
      subject = "5A - Grade 5 (Alex) - Quiz Reminder",
      dateHeader = "23 Nov 2026 10:00:00 -0500",
      bodyText = "Upcoming dates:\nWednesday, December 9th: Northeast Capitals Quiz",
    )

    val first = repo.ingestRawEmails(listOf(email), referenceDate = LocalDate.of(2026, 11, 23))
    assertEquals(1, first.newItemsAdded)

    val second = repo.ingestRawEmails(listOf(email), referenceDate = LocalDate.of(2026, 11, 23))
    assertEquals(0, second.newItemsAdded)
  }

  @Test
  fun updatingWeeklyClassEditsAllFieldsAndPersists() = runTest {
    var persistCalls = 0
    val repo = KidPlanRepository(
      storageFile = null,
      initialState = DefaultAppData.createSampleState(LocalDate.of(2026, 11, 23)),
      onStatePersisted = { persistCalls++ },
    )
    val original = repo.state.value.weeklyClasses.first { it.id == "sample_cls_kid1_math_wed" }

    repo.updateWeeklyClass(
      classId = original.id,
      kidId = DefaultAppData.SAMPLE_KID_TWO,
      title = "Advanced Math Thu",
      subject = "Competition Math",
      teacherOrLocation = "Learning Center Room 204",
      dayOfWeek = 4,
      startTime = "17:30",
      endTime = "19:30",
      category = ClassCategory.CLUB,
      notes = "Bring graph notebook",
    )

    val updated = repo.state.value.weeklyClasses.first { it.id == original.id }
    assertEquals(DefaultAppData.SAMPLE_KID_TWO, updated.kidId)
    assertEquals("Advanced Math Thu", updated.title)
    assertEquals("Competition Math", updated.subject)
    assertEquals("Learning Center Room 204", updated.teacherOrLocation)
    assertEquals(4, updated.dayOfWeek)
    assertEquals("17:30", updated.startTime)
    assertEquals("19:30", updated.endTime)
    assertEquals(ClassCategory.CLUB, updated.category)
    assertEquals("Bring graph notebook", updated.notes)
    assertEquals(1, persistCalls)
  }

  @Test
  fun supportsAddingEditingAndDeletingKids() = runTest {
    val repo = KidPlanRepository(storageFile = null)
    assertTrue(repo.state.value.kids.isEmpty())

    repo.addKid(
      name = "Sam",
      grade = "Grade 4",
      school = "Cedar Elementary",
      homeroomTeacher = "Ms. Patel",
      teacherEmail = "patel@school.edu",
      avatarEmoji = "⚽",
      accentColorHex = 0xFF16A34A,
    )
    assertEquals(1, repo.state.value.kids.size)
    assertTrue(repo.state.value.aiConfig.trackedSenders.contains("patel@school.edu"))

    val kid = repo.state.value.kids.first()
    repo.updateKid(
      kidId = kid.id,
      name = "Samuel",
      grade = "Grade 5",
      school = "Cedar Elementary",
      homeroomTeacher = "Mr. Kim",
      teacherEmail = "kim@school.edu",
      avatarEmoji = "🚀",
      accentColorHex = 0xFF2563EB,
    )
    assertEquals("Samuel", repo.state.value.kids.first().name)
    assertEquals("Grade 5", repo.state.value.kids.first().grade)

    repo.deleteKid(kid.id)
    assertTrue(repo.state.value.kids.isEmpty())
  }

  @Test
  fun updatingScheduleItemCorrectsDateTimeAndDoesNotDuplicateOnResync() = runTest {
    val repo = KidPlanRepository(
      storageFile = null,
      initialState = DefaultAppData.createSampleState(LocalDate.of(2026, 12, 11)),
    )
    val email = RawGmailMessage(
      id = "edit_sync_1",
      sender = "jordan@school.edu",
      subject = "5A - Grade 5 (Alex) - Concert",
      dateHeader = "11 Dec 2026 09:00:00 -0500",
      bodyText = "Friday, December 18th: Winter Concert 5:00 - 6:00 PM",
    )

    val first = repo.ingestRawEmails(listOf(email), referenceDate = LocalDate.of(2026, 12, 11))
    assertEquals(1, first.newItemsAdded)
    val pulled = repo.state.value.scheduleItems.first { it.sourceEmailId == "edit_sync_1" }

    // User corrects the pulled date and time
    repo.updateScheduleItem(
      itemId = pulled.id,
      kidId = pulled.kidId,
      title = "Winter Concert (Main Gym)",
      description = "Arrive 15 mins early",
      itemType = ScheduleItemType.EVENT,
      dateIso = "2026-12-19",
      startTime = "18:30",
      endTime = "20:00",
      subject = "Music",
      priority = ItemPriority.HIGH,
    )

    val corrected = repo.state.value.scheduleItems.first { it.id == pulled.id }
    assertEquals("2026-12-19", corrected.dateIso)
    assertEquals("18:30", corrected.startTime)
    assertEquals("20:00", corrected.endTime)
    assertEquals("Winter Concert (Main Gym)", corrected.title)
    assertEquals("edit_sync_1", corrected.sourceEmailId)

    // Re-syncing the same email must NOT re-add the old uncorrected duplicate
    val resync = repo.ingestRawEmails(listOf(email), referenceDate = LocalDate.of(2026, 12, 11))
    assertEquals(0, resync.newItemsAdded)
  }
}
