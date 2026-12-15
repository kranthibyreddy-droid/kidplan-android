package com.kidplan.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class LcpsCalendarTest {

  @Test
  fun identifiesOfficialLcps2026To2027HolidaysAndBreaks() {
    // Thanksgiving Break: Nov 25-27, 2026
    assertTrue(LcpsCalendar.isNoSchoolDay(LocalDate.of(2026, 11, 25)))
    assertTrue(LcpsCalendar.isNoSchoolDay(LocalDate.of(2026, 11, 26)))
    assertTrue(LcpsCalendar.isNoSchoolDay(LocalDate.of(2026, 11, 27)))
    assertFalse(LcpsCalendar.isNoSchoolDay(LocalDate.of(2026, 11, 24)))
    assertFalse(LcpsCalendar.isNoSchoolDay(LocalDate.of(2026, 11, 30)))

    // Winter Break: Dec 21, 2026 - Jan 1, 2027
    assertTrue(LcpsCalendar.isNoSchoolDay(LocalDate.of(2026, 12, 21)))
    assertTrue(LcpsCalendar.isNoSchoolDay(LocalDate.of(2026, 12, 25)))
    assertTrue(LcpsCalendar.isNoSchoolDay(LocalDate.of(2027, 1, 1)))
    assertFalse(LcpsCalendar.isNoSchoolDay(LocalDate.of(2027, 1, 4)))

    // Major 2027 holidays
    assertEquals(LcpsDayType.HOLIDAY, LcpsCalendar.eventForDate(LocalDate.of(2027, 1, 18))?.dayType) // MLK Day
    assertEquals(LcpsDayType.HOLIDAY, LcpsCalendar.eventForDate(LocalDate.of(2027, 2, 5))?.dayType) // Lunar New Year
    assertEquals(LcpsDayType.HOLIDAY, LcpsCalendar.eventForDate(LocalDate.of(2027, 2, 15))?.dayType) // Presidents' Day
    assertEquals(LcpsDayType.HOLIDAY, LcpsCalendar.eventForDate(LocalDate.of(2027, 3, 9))?.dayType) // Eid al-Fitr
    assertEquals(LcpsDayType.HOLIDAY, LcpsCalendar.eventForDate(LocalDate.of(2027, 3, 22))?.dayType) // Spring Break start
    assertEquals(LcpsDayType.HOLIDAY, LcpsCalendar.eventForDate(LocalDate.of(2027, 3, 26))?.dayType) // Spring Break end
    assertEquals(LcpsDayType.HOLIDAY, LcpsCalendar.eventForDate(LocalDate.of(2027, 5, 31))?.dayType) // Memorial Day
  }

  @Test
  fun identifiesStudentHolidaysAndMilestonesCorrectly() {
    // Student holidays / teacher workdays are no-school days
    val jan25 = LcpsCalendar.eventForDate(LocalDate.of(2027, 1, 25))
    assertNotNull(jan25)
    assertEquals(LcpsDayType.STUDENT_HOLIDAY, jan25?.dayType)
    assertTrue(LcpsCalendar.isNoSchoolDay(LocalDate.of(2027, 1, 25)))

    val apr12 = LcpsCalendar.eventForDate(LocalDate.of(2027, 4, 12))
    assertNotNull(apr12)
    assertEquals(LcpsDayType.STUDENT_HOLIDAY, apr12?.dayType)
    assertTrue(LcpsCalendar.isNoSchoolDay(LocalDate.of(2027, 4, 12)))

    // Milestones (e.g. First Day, End of Quarter, Last Day) keep school IN session
    val lastDay = LcpsCalendar.eventForDate(LocalDate.of(2027, 6, 11))
    assertNotNull(lastDay)
    assertEquals(LcpsDayType.MILESTONE, lastDay?.dayType)
    assertFalse(LcpsCalendar.isNoSchoolDay(LocalDate.of(2027, 6, 11)))
  }

  @Test
  fun detectsSummerBreakBetweenSchoolYears() {
    assertNull(LcpsCalendar.eventForDate(LocalDate.of(2027, 7, 15)))
    assertTrue(LcpsCalendar.isSummerBreak(LocalDate.of(2027, 7, 15)))
    assertTrue(LcpsCalendar.isNoSchoolDay(LocalDate.of(2027, 7, 15)))
    assertFalse(LcpsCalendar.isSummerBreak(LocalDate.of(2027, 8, 19))) // First day 2027-2028
  }

  @Test
  fun groupsMultiDayBreaksCleanly() {
    val sy2627 = LcpsCalendar.holidayGroupsForSchoolYear("2026–2027")
    val winterBreak = sy2627.firstOrNull { it.title == "Winter Break" }
    assertNotNull(winterBreak)
    assertEquals(LocalDate.of(2026, 12, 21), winterBreak?.startDate)
    assertEquals(LocalDate.of(2027, 1, 1), winterBreak?.endDate)
    assertEquals("Dec 21, 2026 – Jan 1, 2027", winterBreak?.formattedDateRange())

    val springBreak = sy2627.firstOrNull { it.title == "Spring Break" }
    assertNotNull(springBreak)
    assertEquals(LocalDate.of(2027, 3, 22), springBreak?.startDate)
    assertEquals(LocalDate.of(2027, 3, 26), springBreak?.endDate)

    // November 2026 should contain Staff Dev days, Diwali, and Thanksgiving Break
    val novEvents = LcpsCalendar.eventsInMonth(YearMonth.of(2026, 11))
    assertTrue(novEvents.any { it.date == LocalDate.of(2026, 11, 9) && it.title.contains("Diwali") })
    assertTrue(novEvents.any { it.date == LocalDate.of(2026, 11, 26) && it.title.contains("Thanksgiving") })
  }
}
