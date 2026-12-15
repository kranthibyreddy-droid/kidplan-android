package com.kidplan.app.gmail

import com.kidplan.app.data.DefaultAppData
import com.kidplan.app.model.ScheduleItemType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SchoolEmailParserTest {

  private val kids = DefaultAppData.createSampleState(LocalDate.of(2026, 11, 20)).kids

  @Test
  fun parsesWeeklyTeacherLetterDatesAndTests() {
    val msg = RawGmailMessage(
      id = "test_teacher_1",
      sender = "Ms. Jordan <jordan@school.edu>",
      subject = "5A - Grade 5 (Alex) - Weekly Friday Letter!",
      dateHeader = "20 Nov 2026 14:58:37 -0500",
      bodyText = """
        Good afternoon,
        Upcoming dates:
        Tuesday, November 24th: Persuasive Essay Due
        Tuesday, November 24th: Geography Project Due
        Friday, December 4th: Module 4, Week 1 Spelling Test
        Science
        After Thanksgiving Break: 5.3 Force & Motion
        Tentative Test Date: 12/10
      """.trimIndent(),
    )

    val result = SchoolEmailParser.parseEmail(msg, kids, fallbackDate = LocalDate.of(2026, 11, 20))
    assertEquals(listOf(DefaultAppData.SAMPLE_KID_ONE), result.emailRecord.matchedKidIds)
    assertTrue("Expected Persuasive Essay Due on 2026-11-24", result.items.any {
      it.dateIso == "2026-11-24" && it.title.contains("Persuasive Essay", ignoreCase = true)
    })
    assertTrue("Expected Spelling Test on 2026-12-04", result.items.any {
      it.dateIso == "2026-12-04" && it.itemType == ScheduleItemType.TEST
    })
    assertTrue("Expected Science Test on 2026-12-10", result.items.any {
      it.dateIso == "2026-12-10" && it.itemType == ScheduleItemType.TEST
    })
  }

  @Test
  fun parsesMathProgramHomeworkAndFlagsNotSubmittedPreviousWeek() {
    val msg = RawGmailMessage(
      id = "test_hw_1",
      sender = "branch@mathschool.com",
      subject = "RSM Homework Online: 2026.Branch.English Level II Sat. Lesson 11. Homework",
      dateHeader = "Sun, 22 Nov 2026 00:28:11 +0000",
      bodyText = """
        <p>Dear Parent, Below is the update about <b>Alex's</b> latest homework.</p>
        <td>2026.Branch.English Level II Sat Lesson 10. Homework (Previous week)</td>
        <td><span>Not Submitted</span></td>
        <td><a href="https://portal.example.edu/assignment/12345">Lesson 11. Homework</a></td>
      """.trimIndent(),
    )

    val result = SchoolEmailParser.parseEmail(msg, kids, fallbackDate = LocalDate.of(2026, 11, 22))
    assertEquals(listOf(DefaultAppData.SAMPLE_KID_ONE), result.emailRecord.matchedKidIds)
    assertEquals(2, result.items.size)
    assertTrue(result.items.any { it.title.contains("Lesson 10") && it.title.contains("Catch Up") })
    assertTrue(result.items.any { it.title.contains("Lesson 11") && it.dateIso == "2026-11-28" })
    assertTrue(result.items.all { it.externalUrl == "https://portal.example.edu/assignment/12345" })
  }

  @Test
  fun parsesRegistrationTableIntoWeeklyClass() {
    val msg = RawGmailMessage(
      id = "test_reg_1",
      sender = "Math Center <branch@mathschool.com>",
      subject = "Update to Maya's Registration for Fall/Spring 2026 - 2027",
      dateHeader = "Sat, 7 Nov 2026 16:46:05 +0000",
      bodyText = """
        <table>
          <tr><td>Class</td><td>Status</td><td>Day</td><td>Time</td></tr>
          <tr><td>2_3 Mon</td><td>Enrolled</td><td>Monday</td><td>06:05 PM - 08:05 PM ET</td></tr>
        </table>
      """.trimIndent(),
    )

    val result = SchoolEmailParser.parseEmail(msg, kids, fallbackDate = LocalDate.of(2026, 11, 7))
    assertEquals(listOf(DefaultAppData.SAMPLE_KID_TWO), result.emailRecord.matchedKidIds)
    assertEquals(1, result.classes.size)
    val cls = result.classes.first()
    assertEquals(1, cls.dayOfWeek)
    assertEquals("18:05", cls.startTime)
    assertEquals("20:05", cls.endTime)
  }

  @Test
  fun parsesEventWithExplicitDateAndTimeRange() {
    val msg = RawGmailMessage(
      id = "test_event_1",
      sender = "Math Center <branch@mathschool.com>",
      subject = "[Alex] Grade 5 Families: Middle School Math Pathways Night — December 1",
      dateHeader = "Sat, 21 Nov 2026 14:21:20 +0000",
      bodyText = """
        Please join us for Middle School Math Pathways Night.
        Date: Tuesday, December 1, 2026
        Time: 6:30–7:30 PM
        Location: Online
      """.trimIndent(),
    )

    val result = SchoolEmailParser.parseEmail(msg, kids, fallbackDate = LocalDate.of(2026, 11, 21))
    assertEquals(1, result.items.size)
    val item = result.items.first()
    assertEquals("2026-12-01", item.dateIso)
    assertEquals("18:30", item.startTime)
    assertEquals("19:30", item.endTime)
  }

  @Test
  fun parsesRelativeTomorrowReminder() {
    val msg = RawGmailMessage(
      id = "test_tomorrow_1",
      sender = "Mr. Lee <lee@school.edu>",
      subject = "2B - Grade 2 (Maya) - Classroom Celebration",
      dateHeader = "23 Nov 2026 18:35:37 -0500",
      bodyText = "Tomorrow we will have our class celebration from 10:40 - 11:10!",
    )

    val result = SchoolEmailParser.parseEmail(msg, kids, fallbackDate = LocalDate.of(2026, 11, 23))
    assertEquals(1, result.items.size)
    val item = result.items.first()
    assertEquals(DefaultAppData.SAMPLE_KID_TWO, item.kidId)
    assertEquals("2026-11-24", item.dateIso)
    assertEquals("10:40", item.startTime)
    assertEquals("11:10", item.endTime)
  }

  @Test
  fun parsesNaturalEventBeforeDateSentencesAndSubjectFallback() {
    val msg = RawGmailMessage(
      id = "test_natural_1",
      sender = "Ms. Jordan <jordan@school.edu>",
      subject = "Grade 5 December Reminders",
      dateHeader = "11 Dec 2026 09:00:00 -0500",
      bodyText = """
        Hello families,
        Science Test on Thursday, December 17.
        Math homework due 12/15.
        Winter Concert on Dec 18 from 6:00 - 7:30 PM.
      """.trimIndent(),
    )

    val result = SchoolEmailParser.parseEmail(msg, kids, fallbackDate = LocalDate.of(2026, 12, 11))
    assertTrue(result.items.any { it.dateIso == "2026-12-17" && it.itemType == ScheduleItemType.TEST })
    assertTrue(result.items.any { it.dateIso == "2026-12-15" && it.itemType == ScheduleItemType.HOMEWORK })
    assertTrue(result.items.any { it.dateIso == "2026-12-18" && it.startTime == "18:00" && it.endTime == "19:30" })

    val subjectDatedMsg = RawGmailMessage(
      id = "test_subject_date_1",
      sender = "school@lcps.org",
      subject = "Picture Day - Dec 16",
      dateHeader = "11 Dec 2026 09:00:00 -0500",
      bodyText = "Don't forget to wear your best smile for school photos!",
    )
    val subjectResult = SchoolEmailParser.parseEmail(subjectDatedMsg, kids, fallbackDate = LocalDate.of(2026, 12, 11))
    assertTrue(subjectResult.items.any { it.dateIso == "2026-12-16" && it.title.contains("Picture Day") })
  }
}
