package com.kidplan.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class LcpsDayType(val label: String, val isNoSchool: Boolean) {
  HOLIDAY("LCPS Holiday — No School", true),
  STUDENT_HOLIDAY("Student Holiday — No School", true),
  MILESTONE("LCPS School Milestone", false),
}

data class LcpsCalendarEvent(
  val date: LocalDate,
  val title: String,
  val shortLabel: String,
  val description: String,
  val dayType: LcpsDayType,
  val schoolYear: String,
) {
  val isNoSchool: Boolean get() = dayType.isNoSchool
}

data class LcpsHolidayGroup(
  val title: String,
  val startDate: LocalDate,
  val endDate: LocalDate,
  val dayType: LcpsDayType,
  val description: String,
  val schoolYear: String,
) {
  fun formattedDateRange(): String {
    val sameMonthFmt = DateTimeFormatter.ofPattern("MMM d", Locale.US)
    val dayOnlyFmt = DateTimeFormatter.ofPattern("d", Locale.US)
    val fullFmt = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)
    return when {
      startDate == endDate -> startDate.format(fullFmt)
      startDate.year == endDate.year && startDate.month == endDate.month ->
        "${startDate.format(sameMonthFmt)}–${endDate.format(dayOnlyFmt)}, ${startDate.year}"
      startDate.year == endDate.year ->
        "${startDate.format(sameMonthFmt)} – ${endDate.format(sameMonthFmt)}, ${startDate.year}"
      else ->
        "${startDate.format(sameMonthFmt)}, ${startDate.year} – ${endDate.format(sameMonthFmt)}, ${endDate.year}"
    }
  }
}

/**
 * Official Loudoun County Public Schools (LCPS) Student Calendar for the
 * 2026–2027 and 2027–2028 school years (Board-adopted holidays, student holidays /
 * teacher workdays, major breaks, and grading period milestones).
 */
object LcpsCalendar {
  const val DISTRICT_NAME = "Loudoun County Public Schools"
  const val DISTRICT_SHORT = "LCPS"

  private val schoolYearRanges: List<Triple<String, LocalDate, LocalDate>> = listOf(
    Triple("2026–2027", LocalDate.of(2026, 8, 17), LocalDate.of(2027, 6, 11)),
    Triple("2027–2028", LocalDate.of(2027, 8, 19), LocalDate.of(2028, 6, 14)),
  )

  val allEvents: List<LcpsCalendarEvent> = buildList {
    // =========================================================================
    // LCPS 2026–2027 Student Calendar
    // =========================================================================
    val sy2627 = "2026–2027"

    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2026, 8, 17),
        title = "First Day of School",
        shortLabel = "1st Day",
        description = "Welcome back! First instructional day of the LCPS 2026–2027 school year.",
        dayType = LcpsDayType.MILESTONE,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2026, 9, 4),
        title = "Student Holiday (Labor Day Weekend)",
        shortLabel = "Student Off",
        description = "No school for LCPS students ahead of Labor Day weekend.",
        dayType = LcpsDayType.STUDENT_HOLIDAY,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2026, 9, 7),
        title = "Labor Day — No School",
        shortLabel = "Labor Day",
        description = "LCPS Holiday. All schools and administrative offices are closed.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2026, 9, 21),
        title = "Yom Kippur — No School",
        shortLabel = "Yom Kippur",
        description = "LCPS Holiday. All schools and administrative offices are closed.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2026, 10, 12),
        title = "Indigenous Peoples' Day — No School",
        shortLabel = "Indig. Day",
        description = "LCPS Holiday. All schools and administrative offices are closed.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2026, 10, 28),
        title = "End of 1st Grading Period",
        shortLabel = "End Q1",
        description = "Last day of the 1st Quarter for LCPS students.",
        dayType = LcpsDayType.MILESTONE,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2026, 10, 29),
        title = "Student Holiday / Teacher Workday",
        shortLabel = "Workday",
        description = "No school for LCPS students (Quarter 1 grading & teacher workday).",
        dayType = LcpsDayType.STUDENT_HOLIDAY,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2026, 10, 30),
        title = "Student Holiday / Teacher Workday",
        shortLabel = "Workday",
        description = "No school for LCPS students (teacher workday & conference prep).",
        dayType = LcpsDayType.STUDENT_HOLIDAY,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2026, 11, 2),
        title = "Student Holiday — School-Led Prof. Development",
        shortLabel = "Staff Dev",
        description = "No school for LCPS students (School-Led Professional Development day).",
        dayType = LcpsDayType.STUDENT_HOLIDAY,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2026, 11, 3),
        title = "Student Holiday — Countywide Staff Dev.",
        shortLabel = "Staff Dev",
        description = "No school for LCPS students (Countywide Staff Development / Election Day). 2nd Quarter begins Wed, Nov 4.",
        dayType = LcpsDayType.STUDENT_HOLIDAY,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2026, 11, 9),
        title = "Diwali — No School",
        shortLabel = "Diwali",
        description = "LCPS Holiday. All schools and administrative offices are closed.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2026, 11, 25),
        title = "Thanksgiving Break — No School",
        shortLabel = "Break",
        description = "LCPS Thanksgiving Break (Nov 25–27). Schools and offices closed; classes resume Mon, Nov 30.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2026, 11, 26),
        title = "Thanksgiving Day — No School",
        shortLabel = "Thanksgiving",
        description = "Happy Thanksgiving! LCPS schools and administrative offices are closed.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2026, 11, 27),
        title = "Thanksgiving Break — No School",
        shortLabel = "Break",
        description = "Final day of LCPS Thanksgiving Break. Classes resume Monday, Nov 30.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2627,
      ),
    )

    // Winter Break 2026–2027: Mon Dec 21, 2026 – Fri Jan 1, 2027 (weekdays)
    addWeekdayRange(
      start = LocalDate.of(2026, 12, 21),
      end = LocalDate.of(2027, 1, 1),
      schoolYear = sy2627,
      dayType = LcpsDayType.HOLIDAY,
      titleForDate = { d ->
        when (d) {
          LocalDate.of(2026, 12, 24) -> "Winter Break (Christmas Eve) — No School"
          LocalDate.of(2026, 12, 25) -> "Winter Break (Christmas Day) — No School"
          LocalDate.of(2027, 1, 1) -> "Winter Break (New Year's Day) — No School"
          else -> "Winter Break — No School"
        }
      },
      shortLabelForDate = { d ->
        when (d) {
          LocalDate.of(2026, 12, 25) -> "Christmas"
          LocalDate.of(2027, 1, 1) -> "New Year's"
          else -> "Winter Brk"
        }
      },
      description = "LCPS Winter Break (Dec 21 – Jan 1). Classes resume Monday, Jan 4, 2027.",
    )

    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2027, 1, 18),
        title = "Martin Luther King Jr. Day — No School",
        shortLabel = "MLK Day",
        description = "LCPS Holiday. All schools and administrative offices are closed.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2027, 1, 22),
        title = "End of 2nd Grading Period",
        shortLabel = "End Q2",
        description = "Last day of the 2nd Quarter / 1st Semester for LCPS students.",
        dayType = LcpsDayType.MILESTONE,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2027, 1, 25),
        title = "Student Holiday / Teacher Workday",
        shortLabel = "Workday",
        description = "No school for LCPS students (Moveable Student Holiday / Planning Day). 3rd Quarter begins Tue, Jan 26.",
        dayType = LcpsDayType.STUDENT_HOLIDAY,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2027, 2, 5),
        title = "Lunar New Year — No School",
        shortLabel = "Lunar NY",
        description = "LCPS Holiday (Lunar New Year observed). Schools and offices are closed.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2027, 2, 15),
        title = "Presidents' Day — No School",
        shortLabel = "Pres. Day",
        description = "LCPS Holiday. All schools and administrative offices are closed.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2027, 3, 8),
        title = "Student Holiday / Teacher Workday",
        shortLabel = "Workday",
        description = "No school for LCPS students (Student Holiday / Teacher Workday ahead of Eid al-Fitr).",
        dayType = LcpsDayType.STUDENT_HOLIDAY,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2027, 3, 9),
        title = "Eid al-Fitr — No School",
        shortLabel = "Eid al-Fitr",
        description = "LCPS Holiday. All schools and administrative offices are closed.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2627,
      ),
    )

    // Spring Break 2026–2027: Mon Mar 22 – Fri Mar 26, 2027
    addWeekdayRange(
      start = LocalDate.of(2027, 3, 22),
      end = LocalDate.of(2027, 3, 26),
      schoolYear = sy2627,
      dayType = LcpsDayType.HOLIDAY,
      titleForDate = { "Spring Break — No School" },
      shortLabelForDate = { "Spring Brk" },
      description = "LCPS Spring Break (Mar 22 – Mar 26). Classes resume Monday, Mar 29, 2027.",
    )

    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2027, 4, 9),
        title = "End of 3rd Grading Period",
        shortLabel = "End Q3",
        description = "Last day of the 3rd Quarter for LCPS students.",
        dayType = LcpsDayType.MILESTONE,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2027, 4, 12),
        title = "Student Holiday / Teacher Workday",
        shortLabel = "Workday",
        description = "No school for LCPS students (Planning & Grading Day). 4th Quarter begins Tue, Apr 13.",
        dayType = LcpsDayType.STUDENT_HOLIDAY,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2027, 5, 31),
        title = "Memorial Day — No School",
        shortLabel = "Memorial",
        description = "LCPS Holiday. All schools and administrative offices are closed.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2627,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2027, 6, 11),
        title = "Last Day of School (End of 4th Quarter)",
        shortLabel = "Last Day",
        description = "Final day of the LCPS 2026–2027 school year! Have a great summer!",
        dayType = LcpsDayType.MILESTONE,
        schoolYear = sy2627,
      ),
    )

    // =========================================================================
    // LCPS 2027–2028 Student Calendar
    // =========================================================================
    val sy2728 = "2027–2028"

    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2027, 8, 19),
        title = "First Day of School (2027–2028)",
        shortLabel = "1st Day",
        description = "First instructional day of the LCPS 2027–2028 school year.",
        dayType = LcpsDayType.MILESTONE,
        schoolYear = sy2728,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2027, 9, 3),
        title = "Student Holiday (Labor Day Weekend)",
        shortLabel = "Student Off",
        description = "No school for LCPS students ahead of Labor Day weekend.",
        dayType = LcpsDayType.STUDENT_HOLIDAY,
        schoolYear = sy2728,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2027, 9, 6),
        title = "Labor Day — No School",
        shortLabel = "Labor Day",
        description = "LCPS Holiday. All schools and administrative offices are closed.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2728,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2027, 10, 11),
        title = "Indigenous Peoples' Day & Yom Kippur — No School",
        shortLabel = "Indig./YK",
        description = "LCPS Holiday. All schools and administrative offices are closed.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2728,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2027, 10, 28),
        title = "Student Holiday / Teacher Workday",
        shortLabel = "Workday",
        description = "No school for LCPS students (End of Quarter teacher workday).",
        dayType = LcpsDayType.STUDENT_HOLIDAY,
        schoolYear = sy2728,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2027, 10, 29),
        title = "Diwali — No School",
        shortLabel = "Diwali",
        description = "LCPS Holiday. All schools and administrative offices are closed.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2728,
      ),
    )
    addWeekdayRange(
      start = LocalDate.of(2027, 11, 1),
      end = LocalDate.of(2027, 11, 2),
      schoolYear = sy2728,
      dayType = LcpsDayType.STUDENT_HOLIDAY,
      titleForDate = { "Student Holiday / Staff Development" },
      shortLabelForDate = { "Staff Dev" },
      description = "No school for LCPS students (Staff Development / Teacher Workdays).",
    )
    addWeekdayRange(
      start = LocalDate.of(2027, 11, 24),
      end = LocalDate.of(2027, 11, 26),
      schoolYear = sy2728,
      dayType = LcpsDayType.HOLIDAY,
      titleForDate = { d ->
        if (d == LocalDate.of(2027, 11, 25)) "Thanksgiving Day — No School" else "Thanksgiving Break — No School"
      },
      shortLabelForDate = { d ->
        if (d == LocalDate.of(2027, 11, 25)) "Thanksgiving" else "Break"
      },
      description = "LCPS Thanksgiving Break (Nov 24–26). Classes resume Monday, Nov 29, 2027.",
    )
    addWeekdayRange(
      start = LocalDate.of(2027, 12, 20),
      end = LocalDate.of(2027, 12, 31),
      schoolYear = sy2728,
      dayType = LcpsDayType.HOLIDAY,
      titleForDate = { d ->
        when (d) {
          LocalDate.of(2027, 12, 24) -> "Winter Break (Christmas Eve) — No School"
          LocalDate.of(2027, 12, 25) -> "Winter Break (Christmas Day) — No School"
          else -> "Winter Break — No School"
        }
      },
      shortLabelForDate = { "Winter Brk" },
      description = "LCPS Winter Break (Dec 20 – Dec 31). Classes resume Monday, Jan 3, 2028.",
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2028, 1, 17),
        title = "Martin Luther King Jr. Day — No School",
        shortLabel = "MLK Day",
        description = "LCPS Holiday. All schools and administrative offices are closed.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2728,
      ),
    )
    addWeekdayRange(
      start = LocalDate.of(2028, 1, 24),
      end = LocalDate.of(2028, 1, 25),
      schoolYear = sy2728,
      dayType = LcpsDayType.STUDENT_HOLIDAY,
      titleForDate = { "Student Holiday / Teacher Workday" },
      shortLabelForDate = { "Workday" },
      description = "No school for LCPS students ahead of Lunar New Year.",
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2028, 1, 26),
        title = "Lunar New Year — No School",
        shortLabel = "Lunar NY",
        description = "LCPS Holiday. All schools and administrative offices are closed.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2728,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2028, 2, 21),
        title = "Presidents' Day — No School",
        shortLabel = "Pres. Day",
        description = "LCPS Holiday. All schools and administrative offices are closed.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2728,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2028, 2, 25),
        title = "Eid al-Fitr (Observed) — No School",
        shortLabel = "Eid al-Fitr",
        description = "LCPS Holiday. All schools and administrative offices are closed.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2728,
      ),
    )
    addWeekdayRange(
      start = LocalDate.of(2028, 3, 6),
      end = LocalDate.of(2028, 3, 7),
      schoolYear = sy2728,
      dayType = LcpsDayType.STUDENT_HOLIDAY,
      titleForDate = { "Student Holiday / Teacher Workday" },
      shortLabelForDate = { "Workday" },
      description = "No school for LCPS students (Early March student holidays).",
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2028, 4, 3),
        title = "Student Holiday / Teacher Workday",
        shortLabel = "Workday",
        description = "No school for LCPS students.",
        dayType = LcpsDayType.STUDENT_HOLIDAY,
        schoolYear = sy2728,
      ),
    )
    addWeekdayRange(
      start = LocalDate.of(2028, 4, 10),
      end = LocalDate.of(2028, 4, 14),
      schoolYear = sy2728,
      dayType = LcpsDayType.HOLIDAY,
      titleForDate = { "Spring Break — No School" },
      shortLabelForDate = { "Spring Brk" },
      description = "LCPS Spring Break (Apr 10 – Apr 14). Classes resume Monday, Apr 17, 2028.",
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2028, 5, 29),
        title = "Memorial Day — No School",
        shortLabel = "Memorial",
        description = "LCPS Holiday. All schools and administrative offices are closed.",
        dayType = LcpsDayType.HOLIDAY,
        schoolYear = sy2728,
      ),
    )
    add(
      LcpsCalendarEvent(
        date = LocalDate.of(2028, 6, 14),
        title = "Last Day of School (2027–2028)",
        shortLabel = "Last Day",
        description = "Final day of the LCPS 2027–2028 school year!",
        dayType = LcpsDayType.MILESTONE,
        schoolYear = sy2728,
      ),
    )
  }.sortedBy { it.date }

  private val eventsByDate: Map<LocalDate, LcpsCalendarEvent> = allEvents.associateBy { it.date }

  private val holidayGroups: List<LcpsHolidayGroup> = buildHolidayGroups(allEvents)

  fun eventForDate(date: LocalDate): LcpsCalendarEvent? = eventsByDate[date]

  fun eventsInMonth(yearMonth: YearMonth): List<LcpsCalendarEvent> {
    return allEvents.filter { YearMonth.from(it.date) == yearMonth }
  }

  /**
   * Returns true if [date] falls during summer break between known LCPS school years.
   */
  fun isSummerBreak(date: LocalDate): Boolean {
    val sy2627End = LocalDate.of(2027, 6, 11)
    val sy2728Start = LocalDate.of(2027, 8, 19)
    val sy2728End = LocalDate.of(2028, 6, 14)
    val sy2627Start = LocalDate.of(2026, 8, 17)
    return (date.isAfter(sy2627End) && date.isBefore(sy2728Start)) ||
      (date.isAfter(sy2728End) && date.year == 2028 && date.monthValue <= 8) ||
      (date.isBefore(sy2627Start) && date.year == 2026 && date.monthValue >= 6)
  }

  /**
   * Returns true when regular LCPS elementary school classes are NOT in session
   * (either an official LCPS holiday, student holiday/teacher workday, or summer break).
   */
  fun isNoSchoolDay(date: LocalDate): Boolean {
    return eventForDate(date)?.isNoSchool == true || isSummerBreak(date)
  }

  fun schoolYearLabel(date: LocalDate): String {
    val matching = schoolYearRanges.firstOrNull { (_, start, end) ->
      !date.isBefore(start) && !date.isAfter(end)
    }
    if (matching != null) return "LCPS ${matching.first}"
    return if (date.monthValue >= 7) {
      "LCPS ${date.year}–${date.year + 1}"
    } else {
      "LCPS ${date.year - 1}–${date.year}"
    }
  }

  /**
   * Returns grouped LCPS holidays, student holidays, and milestones on or after [fromDate].
   */
  fun upcomingHolidayGroups(
    fromDate: LocalDate,
    includeMilestones: Boolean = true,
    schoolYearFilter: String? = null,
  ): List<LcpsHolidayGroup> {
    return holidayGroups.filter { group ->
      !group.endDate.isBefore(fromDate) &&
        (includeMilestones || group.dayType.isNoSchool) &&
        (schoolYearFilter == null || group.schoolYear == schoolYearFilter)
    }
  }

  /**
   * Returns all grouped LCPS events for a specific school year (e.g. "2026–2027").
   */
  fun holidayGroupsForSchoolYear(schoolYear: String): List<LcpsHolidayGroup> {
    return holidayGroups.filter { it.schoolYear == schoolYear }
  }

  fun availableSchoolYears(): List<String> = schoolYearRanges.map { it.first }

  private fun MutableList<LcpsCalendarEvent>.addWeekdayRange(
    start: LocalDate,
    end: LocalDate,
    schoolYear: String,
    dayType: LcpsDayType,
    titleForDate: (LocalDate) -> String,
    shortLabelForDate: (LocalDate) -> String,
    description: String,
  ) {
    var cursor = start
    while (!cursor.isAfter(end)) {
      if (cursor.dayOfWeek != DayOfWeek.SATURDAY && cursor.dayOfWeek != DayOfWeek.SUNDAY) {
        add(
          LcpsCalendarEvent(
            date = cursor,
            title = titleForDate(cursor),
            shortLabel = shortLabelForDate(cursor),
            description = description,
            dayType = dayType,
            schoolYear = schoolYear,
          ),
        )
      }
      cursor = cursor.plusDays(1)
    }
  }

  private fun buildHolidayGroups(events: List<LcpsCalendarEvent>): List<LcpsHolidayGroup> {
    if (events.isEmpty()) return emptyList()
    val groups = mutableListOf<LcpsHolidayGroup>()
    var i = 0
    while (i < events.size) {
      val first = events[i]
      val groupKey = groupTitleKey(first)
      var endIdx = i
      while (endIdx + 1 < events.size) {
        val prev = events[endIdx]
        val next = events[endIdx + 1]
        val daysApart = java.time.temporal.ChronoUnit.DAYS.between(prev.date, next.date)
        val sameLogicalGroup = next.schoolYear == first.schoolYear &&
          next.dayType == first.dayType &&
          groupTitleKey(next) == groupKey &&
          daysApart <= 3 // bridges Sat/Sun inside multi-week breaks like Winter Break
        if (sameLogicalGroup) {
          endIdx++
        } else {
          break
        }
      }
      val last = events[endIdx]
      val groupTitle = if (endIdx > i) {
        groupKey
      } else {
        first.title.removeSuffix(" — No School")
      }
      groups += LcpsHolidayGroup(
        title = groupTitle,
        startDate = first.date,
        endDate = last.date,
        dayType = first.dayType,
        description = first.description,
        schoolYear = first.schoolYear,
      )
      i = endIdx + 1
    }
    return groups
  }

  private fun groupTitleKey(event: LcpsCalendarEvent): String {
    val t = event.title
    return when {
      t.startsWith("Winter Break") -> "Winter Break"
      t.startsWith("Thanksgiving") -> "Thanksgiving Break"
      t.startsWith("Spring Break") -> "Spring Break"
      t.startsWith("Student Holiday / Teacher Workday") -> "Student Holiday / Teacher Workdays"
      t.startsWith("Student Holiday / Staff Development") -> "Student Holiday / Staff Development"
      else -> t.removeSuffix(" — No School")
    }
  }
}
