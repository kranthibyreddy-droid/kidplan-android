package com.kidplan.app.ui.screens

import com.kidplan.app.model.ScheduleItem
import com.kidplan.app.model.ScheduleItemType
import com.kidplan.app.ui.TaskFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TasksFilterTest {

  private val today = LocalDate.of(2026, 12, 11)

  private val sampleItems = listOf(
    ScheduleItem(id = "past_test", kidId = "k1", title = "Past Test", itemType = ScheduleItemType.TEST, dateIso = "2026-11-24"),
    ScheduleItem(id = "past_hw", kidId = "k1", title = "Past HW", itemType = ScheduleItemType.HOMEWORK, dateIso = "2026-12-10"),
    ScheduleItem(id = "past_action", kidId = "k1", title = "Past Form", itemType = ScheduleItemType.ACTION_REQUIRED, dateIso = "2026-12-01"),
    ScheduleItem(id = "today_hw", kidId = "k1", title = "Today HW", itemType = ScheduleItemType.HOMEWORK, dateIso = "2026-12-11"),
    ScheduleItem(id = "soon_test", kidId = "k1", title = "Next Week Test", itemType = ScheduleItemType.TEST, dateIso = "2026-12-16"),
    ScheduleItem(id = "later_action", kidId = "k1", title = "Later Form", itemType = ScheduleItemType.ACTION_REQUIRED, dateIso = "2026-12-28"),
    ScheduleItem(id = "done_past", kidId = "k1", title = "Finished Past", itemType = ScheduleItemType.HOMEWORK, dateIso = "2026-11-20", isCompleted = true),
  )

  @Test
  fun activeTaskFiltersOnlyShowTodayAndFutureItems() {
    val upcomingIds = filterTasksForTab(sampleItems, null, TaskFilter.UPCOMING, today).map { it.id }
    assertEquals(listOf("today_hw", "soon_test", "later_action"), upcomingIds)

    val dueSoonIds = filterTasksForTab(sampleItems, null, TaskFilter.DUE_SOON, today).map { it.id }
    assertEquals(listOf("today_hw", "soon_test"), dueSoonIds)

    val testsIds = filterTasksForTab(sampleItems, null, TaskFilter.TESTS_PROJECTS, today).map { it.id }
    assertEquals(listOf("soon_test"), testsIds)

    val hwIds = filterTasksForTab(sampleItems, null, TaskFilter.HOMEWORK, today).map { it.id }
    assertEquals(listOf("today_hw"), hwIds)

    val actionIds = filterTasksForTab(sampleItems, null, TaskFilter.ACTIONS, today).map { it.id }
    assertEquals(listOf("later_action"), actionIds)
  }

  @Test
  fun pastAndCompletedFiltersSeparateHistoryCleanly() {
    val pastIds = filterTasksForTab(sampleItems, null, TaskFilter.PAST, today).map { it.id }
    assertEquals(listOf("past_hw", "past_action", "past_test"), pastIds)

    val doneIds = filterTasksForTab(sampleItems, null, TaskFilter.COMPLETED, today).map { it.id }
    assertEquals(listOf("done_past"), doneIds)
    assertTrue(pastIds.none { it == "today_hw" || it == "soon_test" })
  }
}
