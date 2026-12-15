package com.kidplan.app.ai

import com.kidplan.app.data.DefaultAppData
import com.kidplan.app.data.LcpsCalendar
import com.kidplan.app.gmail.RawGmailMessage
import com.kidplan.app.model.ClassCategory
import com.kidplan.app.model.ItemPriority
import com.kidplan.app.model.ScheduleItem
import com.kidplan.app.model.ScheduleItemType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OnDeviceAiParserTest {

  private val kids = DefaultAppData.createSampleState(LocalDate.of(2026, 11, 26)).kids

  @Test
  fun parsesGeminiNanoJsonOutputWithMarkdownFences() {
    val rawAiOutput = """
      ```json
      {
        "summary": "Alex has a Geography quiz on Dec 9 and Maya starts Soccer on Thursdays.",
        "items": [
          {
            "kidName": "Alex",
            "title": "Northeast States & Capitals Quiz",
            "description": "Study all 11 Northeast states and capitals.",
            "itemType": "TEST",
            "dateIso": "2026-12-09",
            "startTime": "09:00",
            "endTime": "09:45",
            "subject": "Geography",
            "priority": "HIGH",
            "studyWords": ["Augusta", "Boston", "Trenton"]
          }
        ],
        "classes": [
          {
            "kidName": "Maya",
            "title": "Youth Soccer Practice",
            "subject": "Soccer",
            "teacherOrLocation": "Community Park",
            "dayOfWeek": 4,
            "startTime": "17:30",
            "endTime": "18:30",
            "category": "SPORTS",
            "notes": "Bring shin guards and water bottle"
          }
        ]
      }
      ```
    """.trimIndent()

    val msg = RawGmailMessage(
      id = "ai_test_1",
      sender = "Shared to KidPlan",
      subject = "December Updates",
      dateHeader = "",
      bodyText = "Dec 9 quiz and Thursday soccer",
    )

    val parsed = OnDeviceAiParser.parseAiExtractionJson(
      rawAiOutput = rawAiOutput,
      message = msg,
      kids = kids,
      referenceDate = LocalDate.of(2026, 11, 26),
    )

    assertNotNull(parsed)
    assertEquals("Gemini Nano (On-Device)", parsed!!.emailRecord.parserSource)
    assertEquals(1, parsed.items.size)
    val item = parsed.items.first()
    assertEquals(DefaultAppData.SAMPLE_KID_ONE, item.kidId)
    assertEquals("2026-12-09", item.dateIso)
    assertEquals(ScheduleItemType.TEST, item.itemType)
    assertEquals(ItemPriority.HIGH, item.priority)
    assertEquals(listOf("Augusta", "Boston", "Trenton"), item.studyWords)

    assertEquals(1, parsed.classes.size)
    val cls = parsed.classes.first()
    assertEquals(DefaultAppData.SAMPLE_KID_TWO, cls.kidId)
    assertEquals(4, cls.dayOfWeek)
    assertEquals("17:30", cls.startTime)
    assertEquals(ClassCategory.SPORTS, cls.category)
  }

  @Test
  fun buildsLocalDailyBriefForHolidayAndRegularSchoolDay() {
    val thanksgiving = LocalDate.of(2026, 11, 26)
    val lcpsEvent = LcpsCalendar.eventForDate(thanksgiving)
    val holidayBrief = OnDeviceAiParser.buildLocalDailyBrief(
      selectedDate = thanksgiving,
      kidLabel = "Alex & Maya",
      itemsForDay = emptyList(),
      classesForDay = emptyList(),
      lcpsEvent = lcpsEvent,
      isSummerBreak = false,
    )
    assertEquals("On-Device Smart Summary", holidayBrief.sourceLabel)
    assertTrue(holidayBrief.bullets.any { it.contains("Thanksgiving", ignoreCase = true) })

    val testItem = ScheduleItem(
      id = "t1",
      kidId = DefaultAppData.SAMPLE_KID_TWO,
      title = "Phonics Doubling Rule Test",
      itemType = ScheduleItemType.TEST,
      dateIso = "2026-12-01",
      priority = ItemPriority.HIGH,
      studyWords = listOf("bigger", "biggest", "sadder"),
    )
    val schoolBrief = OnDeviceAiParser.buildLocalDailyBrief(
      selectedDate = LocalDate.of(2026, 12, 1),
      kidLabel = "Maya",
      itemsForDay = listOf(testItem),
      classesForDay = emptyList(),
      lcpsEvent = null,
      isSummerBreak = false,
    )
    assertTrue(schoolBrief.bullets.any { it.contains("Phonics Doubling Rule Test") })
    assertTrue(schoolBrief.bullets.any { it.contains("bigger") })
  }
}
