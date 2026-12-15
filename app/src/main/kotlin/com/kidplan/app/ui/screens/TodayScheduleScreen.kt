package com.kidplan.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kidplan.app.ai.DailyAiBriefResult
import com.kidplan.app.data.LcpsCalendar
import com.kidplan.app.data.LcpsCalendarEvent
import com.kidplan.app.data.LcpsDayType
import com.kidplan.app.data.LcpsHolidayGroup
import com.kidplan.app.model.ClassCategory
import com.kidplan.app.model.ScheduleItem
import com.kidplan.app.model.ScheduleItemType
import com.kidplan.app.model.WeeklyClass
import com.kidplan.app.ui.KidPlanUiState
import com.kidplan.app.ui.components.DateFormatters
import com.kidplan.app.ui.components.ScheduleItemCard
import com.kidplan.app.ui.components.WeeklyClassCard
import com.kidplan.app.ui.theme.AdaptiveLayoutSpec
import com.kidplan.app.ui.theme.BadgeActionBg
import com.kidplan.app.ui.theme.BadgeActionFg
import com.kidplan.app.ui.theme.BadgeBreakBg
import com.kidplan.app.ui.theme.BadgeBreakFg
import com.kidplan.app.ui.theme.BadgeProjectBg
import com.kidplan.app.ui.theme.BadgeProjectFg
import com.kidplan.app.ui.theme.BadgeTestFg
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun TodayScheduleScreen(
  uiState: KidPlanUiState,
  layoutSpec: AdaptiveLayoutSpec,
  onSelectDate: (LocalDate) -> Unit,
  onSelectMonth: (YearMonth) -> Unit,
  onToggleCalendarMode: () -> Unit,
  onJumpToToday: () -> Unit,
  onGenerateDailyBrief: () -> Unit,
  onToggleComplete: (String) -> Unit,
  onEditItem: (ScheduleItem) -> Unit,
  onDeleteItem: (String) -> Unit,
  onEditClass: (WeeklyClass) -> Unit,
  onDeleteClass: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val kidsById = remember(uiState.db.kids) { uiState.db.kids.associateBy { it.id } }
  val selectedDateIso = uiState.selectedDate.toString()
  val dayOfWeek = uiState.selectedDate.dayOfWeek.value
  var showHolidaysDialog by remember { mutableStateOf(false) }

  val filteredItems = remember(uiState.db.scheduleItems, uiState.selectedKidId) {
    uiState.db.scheduleItems.filter { item ->
      uiState.selectedKidId == null || item.kidId == uiState.selectedKidId
    }
  }

  val rawItemsForDay = remember(filteredItems, selectedDateIso) {
    filteredItems
      .filter { it.dateIso == selectedDateIso }
      .sortedWith(compareBy<ScheduleItem> { it.isCompleted }.thenBy { it.startTime ?: "23:59" }.thenBy { it.priority.ordinal })
  }

  val lcpsEvent = remember(uiState.selectedDate) { LcpsCalendar.eventForDate(uiState.selectedDate) }
  val isSummerBreak = remember(uiState.selectedDate) { LcpsCalendar.isSummerBreak(uiState.selectedDate) }
  val isLcpsNoSchool = (lcpsEvent?.isNoSchool == true) || isSummerBreak
  val isBreakDay = isLcpsNoSchool || rawItemsForDay.any { it.itemType == ScheduleItemType.BREAK }

  // When the authoritative LCPS calendar already shows a holiday/break banner for this date,
  // hide duplicate generic BREAK items pulled from newsletters so the day stays clean.
  val itemsForDay = remember(rawItemsForDay, isLcpsNoSchool) {
    if (isLcpsNoSchool) {
      rawItemsForDay.filterNot { it.itemType == ScheduleItemType.BREAK }
    } else {
      rawItemsForDay
    }
  }

  val classesForDay = remember(uiState.db.weeklyClasses, uiState.selectedKidId, dayOfWeek, isBreakDay) {
    uiState.db.weeklyClasses
      .filter { cls ->
        (uiState.selectedKidId == null || cls.kidId == uiState.selectedKidId) &&
          cls.dayOfWeek == dayOfWeek &&
          !(isBreakDay && cls.category == ClassCategory.SCHOOL_CORE)
      }
      .sortedBy { it.startTime }
  }

  val itemsByDate = remember(filteredItems) { filteredItems.groupBy { it.dateIso } }
  val checkableTasks = itemsForDay.filter { it.itemType != ScheduleItemType.BREAK }
  val completedCount = checkableTasks.count { it.isCompleted }
  val horizontalPadding = layoutSpec.horizontalPadding

  if (layoutSpec.useTwoPaneToday) {
    // Tablet / Foldable / Landscape 2-pane layout: Calendar + Day Status on Left, Schedule on Right
    Row(
      modifier = modifier
        .fillMaxSize()
        .padding(horizontal = horizontalPadding),
      horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      LazyColumn(
        modifier = Modifier
          .weight(0.45f)
          .fillMaxHeight(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          LcpsCalendarCard(
            displayedMonth = uiState.displayedMonth,
            selectedDate = uiState.selectedDate,
            isMonthExpanded = uiState.isMonthCalendarExpanded,
            itemsByDate = itemsByDate,
            onSelectDate = onSelectDate,
            onSelectMonth = onSelectMonth,
            onToggleCalendarMode = onToggleCalendarMode,
            onJumpToToday = onJumpToToday,
            onOpenHolidaysSheet = { showHolidaysDialog = true },
          )
        }
        item {
          DailyHeroSummaryCard(
            selectedDate = uiState.selectedDate,
            classCount = classesForDay.size,
            taskCount = checkableTasks.size,
            completedCount = completedCount,
            isBreakDay = isBreakDay,
            lcpsEvent = lcpsEvent,
            isSummerBreak = isSummerBreak,
            isGeneratingBrief = uiState.isGeneratingBrief,
            onGenerateDailyBrief = onGenerateDailyBrief,
          )
        }
        val activeBrief = uiState.dailyBrief?.takeIf {
          uiState.dailyBriefDate == uiState.selectedDate && uiState.dailyBriefKidId == uiState.selectedKidId
        }
        if (activeBrief != null) {
          item { OnDeviceDailyBriefCard(brief = activeBrief) }
        }
        if (lcpsEvent != null) {
          item { LcpsCalendarEventBanner(event = lcpsEvent) }
        } else if (isSummerBreak) {
          item { LcpsSummerBreakBanner() }
        } else if (isBreakDay) {
          item { GenericBreakBanner() }
        }
      }

      LazyColumn(
        modifier = Modifier
          .weight(0.55f)
          .fillMaxHeight(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          SectionHeader(
            icon = Icons.Default.EventAvailable,
            title = "Events & Due Tasks (${itemsForDay.size})",
            modifier = Modifier.padding(vertical = 2.dp),
          )
        }
        if (itemsForDay.isEmpty()) {
          item {
            EmptyDayCard(
              text = if (isBreakDay) {
                "No homework or events due on ${DateFormatters.formatIsoDateFriendly(selectedDateIso)}. Enjoy the LCPS break!"
              } else {
                "No school events or tasks due on ${DateFormatters.formatIsoDateFriendly(selectedDateIso)}. Tap + to add a daily goal!"
              },
            )
          }
        } else {
          items(itemsForDay, key = { it.id }) { item ->
            ScheduleItemCard(
              item = item,
              kid = kidsById[item.kidId],
              showKidBadge = uiState.selectedKidId == null,
              showDateBadge = false,
              onToggleComplete = { onToggleComplete(item.id) },
              onEdit = { onEditItem(item) },
              onDelete = { onDeleteItem(item.id) },
            )
          }
        }

        item {
          SectionHeader(
            icon = Icons.Default.School,
            title = "${DateFormatters.dayNameFull(dayOfWeek)} Classes (${classesForDay.size})",
            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
          )
        }
        if (classesForDay.isEmpty()) {
          item {
            EmptyDayCard(
              text = if (isBreakDay) {
                "No regular LCPS classes today (${lcpsEvent?.shortLabel ?: "School Break"})."
              } else {
                "No recurring classes on ${DateFormatters.dayNameFull(dayOfWeek)}."
              },
            )
          }
        } else {
          items(classesForDay, key = { it.id }) { weeklyClass ->
            WeeklyClassCard(
              weeklyClass = weeklyClass,
              kid = kidsById[weeklyClass.kidId],
              showKidBadge = uiState.selectedKidId == null,
              onEdit = { onEditClass(weeklyClass) },
              onDelete = { onDeleteClass(weeklyClass.id) },
            )
          }
        }
      }
    }
  } else {
    // Compact Phone vertical layout
    LazyColumn(
      modifier = modifier.fillMaxSize(),
      contentPadding = PaddingValues(bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // LCPS Interactive Calendar (Month Grid or Scrollable Strip)
      item {
        LcpsCalendarCard(
          displayedMonth = uiState.displayedMonth,
          selectedDate = uiState.selectedDate,
          isMonthExpanded = uiState.isMonthCalendarExpanded,
          itemsByDate = itemsByDate,
          onSelectDate = onSelectDate,
          onSelectMonth = onSelectMonth,
          onToggleCalendarMode = onToggleCalendarMode,
          onJumpToToday = onJumpToToday,
          onOpenHolidaysSheet = { showHolidaysDialog = true },
          modifier = Modifier.padding(horizontal = horizontalPadding),
        )
      }

      // Daily Summary Card
      item {
        DailyHeroSummaryCard(
          selectedDate = uiState.selectedDate,
          classCount = classesForDay.size,
          taskCount = checkableTasks.size,
          completedCount = completedCount,
          isBreakDay = isBreakDay,
          lcpsEvent = lcpsEvent,
          isSummerBreak = isSummerBreak,
          isGeneratingBrief = uiState.isGeneratingBrief,
          onGenerateDailyBrief = onGenerateDailyBrief,
          modifier = Modifier.padding(horizontal = horizontalPadding),
        )
      }

      val activeBrief = uiState.dailyBrief?.takeIf {
        uiState.dailyBriefDate == uiState.selectedDate && uiState.dailyBriefKidId == uiState.selectedKidId
      }
      if (activeBrief != null) {
        item {
          OnDeviceDailyBriefCard(
            brief = activeBrief,
            modifier = Modifier.padding(horizontal = horizontalPadding),
          )
        }
      }

      // Authoritative LCPS Holiday / Student Holiday / Milestone Banner
      if (lcpsEvent != null) {
        item {
          LcpsCalendarEventBanner(
            event = lcpsEvent,
            modifier = Modifier.padding(horizontal = horizontalPadding),
          )
        }
      } else if (isSummerBreak) {
        item {
          LcpsSummerBreakBanner(
            modifier = Modifier.padding(horizontal = horizontalPadding),
          )
        }
      } else if (isBreakDay) {
        item {
          GenericBreakBanner(
            modifier = Modifier.padding(horizontal = horizontalPadding),
          )
        }
      }

      // Events & Due Tasks section
      item {
        SectionHeader(
          icon = Icons.Default.EventAvailable,
          title = "Events & Due Tasks (${itemsForDay.size})",
          modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 2.dp),
        )
      }

      if (itemsForDay.isEmpty()) {
        item {
          EmptyDayCard(
            text = if (isBreakDay) {
              "No homework or events due on ${DateFormatters.formatIsoDateFriendly(selectedDateIso)}. Enjoy the LCPS break!"
            } else {
              "No school events or tasks due on ${DateFormatters.formatIsoDateFriendly(selectedDateIso)}. Tap + to add a daily goal!"
            },
            modifier = Modifier.padding(horizontal = horizontalPadding),
          )
        }
      } else {
        items(itemsForDay, key = { it.id }) { item ->
          ScheduleItemCard(
            item = item,
            kid = kidsById[item.kidId],
            showKidBadge = uiState.selectedKidId == null,
            showDateBadge = false,
            onToggleComplete = { onToggleComplete(item.id) },
            onEdit = { onEditItem(item) },
            onDelete = { onDeleteItem(item.id) },
            modifier = Modifier.padding(horizontal = horizontalPadding),
          )
        }
      }

      // Scheduled Classes section
      item {
        SectionHeader(
          icon = Icons.Default.School,
          title = "${DateFormatters.dayNameFull(dayOfWeek)} Classes (${classesForDay.size})",
          modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 4.dp),
        )
      }

      if (classesForDay.isEmpty()) {
        item {
          EmptyDayCard(
            text = if (isBreakDay) {
              "No regular LCPS classes today (${lcpsEvent?.shortLabel ?: "School Break"})."
            } else {
              "No recurring classes on ${DateFormatters.dayNameFull(dayOfWeek)}."
            },
            modifier = Modifier.padding(horizontal = horizontalPadding),
          )
        }
      } else {
        items(classesForDay, key = { it.id }) { weeklyClass ->
          WeeklyClassCard(
            weeklyClass = weeklyClass,
            kid = kidsById[weeklyClass.kidId],
            showKidBadge = uiState.selectedKidId == null,
            onEdit = { onEditClass(weeklyClass) },
            onDelete = { onDeleteClass(weeklyClass.id) },
            modifier = Modifier.padding(horizontal = horizontalPadding),
          )
        }
      }
    }
  }

  if (showHolidaysDialog) {
    LcpsHolidaysDialog(
      currentDate = uiState.selectedDate,
      onDismiss = { showHolidaysDialog = false },
      onSelectHolidayDate = { targetDate ->
        onSelectDate(targetDate)
        showHolidaysDialog = false
      },
    )
  }
}

@Composable
private fun GenericBreakBanner(modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = BadgeBreakBg,
    border = BorderStroke(1.dp, BadgeBreakFg.copy(alpha = 0.3f)),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Default.BeachAccess,
        contentDescription = null,
        tint = BadgeBreakFg,
        modifier = Modifier.size(22.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Column {
        Text(
          text = "School Break — No Regular LCPS Classes",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = BadgeBreakFg,
        )
        Text(
          text = "Regular elementary classes are hidden today so kids can enjoy break and catch up on weekend homework.",
          style = MaterialTheme.typography.bodySmall,
          color = BadgeBreakFg.copy(alpha = 0.85f),
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LcpsCalendarCard(
  displayedMonth: YearMonth,
  selectedDate: LocalDate,
  isMonthExpanded: Boolean,
  itemsByDate: Map<String, List<ScheduleItem>>,
  onSelectDate: (LocalDate) -> Unit,
  onSelectMonth: (YearMonth) -> Unit,
  onToggleCalendarMode: () -> Unit,
  onJumpToToday: () -> Unit,
  onOpenHolidaysSheet: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val monthTitle = displayedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US))
  val schoolYearTag = remember(displayedMonth) {
    LcpsCalendar.schoolYearLabel(displayedMonth.atDay(15))
  }
  val monthEvents = remember(displayedMonth) { LcpsCalendar.eventsInMonth(displayedMonth) }
  val monthHolidayGroups = remember(displayedMonth) {
    LcpsCalendar.holidayGroupsForSchoolYear(
      schoolYearTag.removePrefix("LCPS "),
    ).filter { group ->
      YearMonth.from(group.startDate) == displayedMonth || YearMonth.from(group.endDate) == displayedMonth
    }
  }
  val defaultDate = remember { KidPlanUiState.defaultInitialDate() }
  val showTodayButton = selectedDate != defaultDate || displayedMonth != YearMonth.from(defaultDate)

  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      // Top row: LCPS district badge + Holidays shortcut + Month/Strip toggle
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Default.School,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
              text = "$schoolYearTag Calendar",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = BadgeBreakBg,
            border = BorderStroke(1.dp, BadgeBreakFg.copy(alpha = 0.3f)),
            modifier = Modifier.clickable(onClick = onOpenHolidaysSheet),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Default.BeachAccess,
                contentDescription = null,
                tint = BadgeBreakFg,
                modifier = Modifier.size(13.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "Holidays",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = BadgeBreakFg,
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.clickable(onClick = onToggleCalendarMode),
          ) {
            Icon(
              imageVector = if (isMonthExpanded) Icons.Default.ViewWeek else Icons.Default.CalendarMonth,
              contentDescription = if (isMonthExpanded) "Switch to strip view" else "Switch to month view",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(6.dp).size(16.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Month Navigation Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        IconButton(
          onClick = { onSelectMonth(displayedMonth.minusMonths(1)) },
          modifier = Modifier.size(32.dp),
        ) {
          Icon(
            imageVector = Icons.Default.ChevronLeft,
            contentDescription = "Previous month",
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = monthTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (showTodayButton) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier.clickable(onClick = onJumpToToday),
            ) {
              Text(
                text = "Today",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
              )
            }
          }
        }

        IconButton(
          onClick = { onSelectMonth(displayedMonth.plusMonths(1)) },
          modifier = Modifier.size(32.dp),
        ) {
          Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = "Next month",
          )
        }
      }

      Spacer(modifier = Modifier.height(4.dp))

      if (isMonthExpanded) {
        LcpsMonthGrid(
          displayedMonth = displayedMonth,
          selectedDate = selectedDate,
          itemsByDate = itemsByDate,
          onSelectDate = onSelectDate,
        )
      } else {
        LcpsDateStrip(
          displayedMonth = displayedMonth,
          selectedDate = selectedDate,
          itemsByDate = itemsByDate,
          onSelectDate = onSelectDate,
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Compact LCPS Legend
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        CalendarLegendDot(color = BadgeBreakFg, label = "Holiday")
        CalendarLegendDot(color = BadgeActionFg, label = "Student Off")
        CalendarLegendDot(color = BadgeProjectFg, label = "Milestone")
        CalendarLegendDot(color = BadgeTestFg, label = "Due/Test")
      }

      // Holidays & Milestones in this displayed month (tappable quick chips)
      if (monthHolidayGroups.isNotEmpty() || monthEvents.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        Spacer(modifier = Modifier.height(8.dp))

        val displayGroups = if (monthHolidayGroups.isNotEmpty()) {
          monthHolidayGroups
        } else {
          monthEvents.map { ev ->
            LcpsHolidayGroup(
              title = ev.title.removeSuffix(" — No School"),
              startDate = ev.date,
              endDate = ev.date,
              dayType = ev.dayType,
              description = ev.description,
              schoolYear = ev.schoolYear,
            )
          }
        }

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          displayGroups.forEach { group ->
            val (bg, fg) = lcpsDayTypeColors(group.dayType)
            val shortDates = formatCompactRangeInMonth(group.startDate, group.endDate)
            val jumpDate = if (YearMonth.from(group.startDate) == displayedMonth) {
              group.startDate
            } else {
              group.endDate
            }
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = bg,
              border = BorderStroke(1.dp, fg.copy(alpha = 0.3f)),
              modifier = Modifier.clickable { onSelectDate(jumpDate) },
            ) {
              Text(
                text = "$shortDates · ${group.title}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LcpsMonthGrid(
  displayedMonth: YearMonth,
  selectedDate: LocalDate,
  itemsByDate: Map<String, List<ScheduleItem>>,
  onSelectDate: (LocalDate) -> Unit,
) {
  val dayHeaders = listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")
  val firstDayOfMonth = displayedMonth.atDay(1)
  // Sunday = 0, Monday = 1 .. Saturday = 6
  val leadingBlanks = firstDayOfMonth.dayOfWeek.value % 7
  val daysInMonth = displayedMonth.lengthOfMonth()
  val totalCells = leadingBlanks + daysInMonth
  val rowCount = (totalCells + 6) / 7

  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    // Sun..Sat header row
    Row(modifier = Modifier.fillMaxWidth()) {
      dayHeaders.forEach { dayLabel ->
        Text(
          text = dayLabel,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          modifier = Modifier.weight(1f),
        )
      }
    }

    // Calendar week rows
    for (week in 0 until rowCount) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        for (col in 0..6) {
          val dayNum = week * 7 + col - leadingBlanks + 1
          if (dayNum < 1 || dayNum > daysInMonth) {
            Spacer(modifier = Modifier.weight(1f).height(44.dp))
          } else {
            val date = displayedMonth.atDay(dayNum)
            val isSelected = date == selectedDate
            val lcpsEvent = LcpsCalendar.eventForDate(date)
            val isSummerWeekday = LcpsCalendar.isSummerBreak(date) &&
              date.dayOfWeek != DayOfWeek.SATURDAY &&
              date.dayOfWeek != DayOfWeek.SUNDAY
            val dayItems = itemsByDate[date.toString()].orEmpty()
            val hasUrgent = dayItems.any {
              !it.isCompleted && (
                it.itemType == ScheduleItemType.TEST ||
                  it.itemType == ScheduleItemType.PROJECT ||
                  it.itemType == ScheduleItemType.HOMEWORK
                )
            }
            val hasEvent = dayItems.any {
              it.itemType == ScheduleItemType.EVENT || it.itemType == ScheduleItemType.ACTION_REQUIRED
            }

            val (cellBg, cellFg, cellBorder) = when {
              isSelected -> Triple(
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.onPrimary,
                MaterialTheme.colorScheme.primary,
              )
              lcpsEvent != null -> {
                val (bg, fg) = lcpsDayTypeColors(lcpsEvent.dayType)
                Triple(bg, fg, fg.copy(alpha = 0.45f))
              }
              isSummerWeekday -> Triple(
                BadgeBreakBg.copy(alpha = 0.45f),
                BadgeBreakFg,
                BadgeBreakFg.copy(alpha = 0.25f),
              )
              else -> Triple(
                Color.Transparent,
                if (date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY) {
                  MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                  MaterialTheme.colorScheme.onSurface
                },
                Color.Transparent,
              )
            }

            Surface(
              shape = RoundedCornerShape(10.dp),
              color = cellBg,
              border = if (cellBorder != Color.Transparent) BorderStroke(1.dp, cellBorder) else null,
              modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .clickable { onSelectDate(date) },
            ) {
              Column(
                modifier = Modifier.fillMaxSize().padding(vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
              ) {
                Text(
                  text = dayNum.toString(),
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = if (isSelected || lcpsEvent != null) FontWeight.Bold else FontWeight.Medium,
                  color = cellFg,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                  horizontalArrangement = Arrangement.spacedBy(2.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  if (lcpsEvent != null) {
                    val (_, lcpsDotColor) = lcpsDayTypeColors(lcpsEvent.dayType)
                    Box(
                      modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) Color.White else lcpsDotColor),
                    )
                  }
                  if (hasUrgent) {
                    Box(
                      modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) Color(0xFFFCA5A5) else BadgeTestFg),
                    )
                  }
                  if (hasEvent) {
                    Box(
                      modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) Color(0xFFFDE68A) else MaterialTheme.colorScheme.secondary),
                    )
                  }
                  if (lcpsEvent == null && !hasUrgent && !hasEvent) {
                    Spacer(modifier = Modifier.height(5.dp))
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LcpsDateStrip(
  displayedMonth: YearMonth,
  selectedDate: LocalDate,
  itemsByDate: Map<String, List<ScheduleItem>>,
  onSelectDate: (LocalDate) -> Unit,
) {
  val dates = remember(displayedMonth) {
    (1..displayedMonth.lengthOfMonth()).map { displayedMonth.atDay(it) }
  }
  val listState = rememberLazyListState()

  LaunchedEffect(displayedMonth, selectedDate) {
    val targetIndex = if (YearMonth.from(selectedDate) == displayedMonth) {
      (selectedDate.dayOfMonth - 2).coerceAtLeast(0)
    } else {
      0
    }
    listState.animateScrollToItem(targetIndex)
  }

  LazyRow(
    state = listState,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    items(dates, key = { it.toString() }) { date ->
      val isSelected = date == selectedDate
      val lcpsEvent = LcpsCalendar.eventForDate(date)
      val dayItems = itemsByDate[date.toString()].orEmpty()
      val hasUrgent = dayItems.any {
        !it.isCompleted && (
          it.itemType == ScheduleItemType.TEST ||
            it.itemType == ScheduleItemType.PROJECT ||
            it.itemType == ScheduleItemType.HOMEWORK
          )
      }
      val hasEvent = dayItems.any {
        it.itemType == ScheduleItemType.EVENT || it.itemType == ScheduleItemType.ACTION_REQUIRED
      }

      val (tileBg, tileFg, tileBorder) = when {
        isSelected -> Triple(
          MaterialTheme.colorScheme.primary,
          MaterialTheme.colorScheme.onPrimary,
          MaterialTheme.colorScheme.primary,
        )
        lcpsEvent != null -> {
          val (bg, fg) = lcpsDayTypeColors(lcpsEvent.dayType)
          Triple(bg, fg, fg.copy(alpha = 0.45f))
        }
        else -> Triple(
          MaterialTheme.colorScheme.surface,
          MaterialTheme.colorScheme.onSurface,
          MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
        )
      }

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = tileBg,
        border = BorderStroke(1.dp, tileBorder),
        modifier = Modifier
          .width(62.dp)
          .clickable { onSelectDate(date) },
      ) {
        Column(
          modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US).uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else tileFg.copy(alpha = 0.8f),
          )
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = tileFg,
          )
          Text(
            text = lcpsEvent?.shortLabel ?: date.month.getDisplayName(TextStyle.SHORT, Locale.US),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (lcpsEvent != null) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f) else tileFg.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (hasUrgent) {
              Box(
                modifier = Modifier
                  .size(6.dp)
                  .clip(CircleShape)
                  .background(if (isSelected) Color.White else BadgeTestFg),
              )
            }
            if (hasEvent) {
              Box(
                modifier = Modifier
                  .size(6.dp)
                  .clip(CircleShape)
                  .background(if (isSelected) Color(0xFFFDE68A) else MaterialTheme.colorScheme.secondary),
              )
            }
            if (lcpsEvent != null && !hasUrgent && !hasEvent) {
              val (_, dotFg) = lcpsDayTypeColors(lcpsEvent.dayType)
              Box(
                modifier = Modifier
                  .size(6.dp)
                  .clip(CircleShape)
                  .background(if (isSelected) Color.White else dotFg),
              )
            }
            if (!hasUrgent && !hasEvent && lcpsEvent == null) {
              Spacer(modifier = Modifier.height(6.dp))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CalendarLegendDot(color: Color, label: String) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(
      modifier = Modifier
        .size(7.dp)
        .clip(CircleShape)
        .background(color),
    )
    Spacer(modifier = Modifier.width(4.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun LcpsCalendarEventBanner(
  event: LcpsCalendarEvent,
  modifier: Modifier = Modifier,
) {
  val (bg, fg) = lcpsDayTypeColors(event.dayType)
  val icon = when (event.dayType) {
    LcpsDayType.HOLIDAY -> Icons.Default.BeachAccess
    LcpsDayType.STUDENT_HOLIDAY -> Icons.Default.EventBusy
    LcpsDayType.MILESTONE -> Icons.Default.Flag
  }

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = bg,
    border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.Top,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = fg,
        modifier = Modifier.padding(top = 2.dp).size(22.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = fg.copy(alpha = 0.14f),
          ) {
            Text(
              text = "${LcpsCalendar.DISTRICT_SHORT} ${event.schoolYear} • ${event.dayType.label}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = fg,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
          text = event.title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = fg,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = event.description,
          style = MaterialTheme.typography.bodySmall,
          color = fg.copy(alpha = 0.88f),
        )
      }
    }
  }
}

@Composable
private fun LcpsSummerBreakBanner(modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = BadgeBreakBg,
    border = BorderStroke(1.dp, BadgeBreakFg.copy(alpha = 0.35f)),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Default.BeachAccess,
        contentDescription = null,
        tint = BadgeBreakFg,
        modifier = Modifier.size(22.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Column {
        Text(
          text = "LCPS Summer Break — No School",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = BadgeBreakFg,
        )
        Text(
          text = "Regular Loudoun County Public Schools elementary classes are paused for summer break.",
          style = MaterialTheme.typography.bodySmall,
          color = BadgeBreakFg.copy(alpha = 0.88f),
        )
      }
    }
  }
}

@Composable
private fun LcpsHolidaysDialog(
  currentDate: LocalDate,
  onDismiss: () -> Unit,
  onSelectHolidayDate: (LocalDate) -> Unit,
) {
  val schoolYears = remember { LcpsCalendar.availableSchoolYears() }
  val initialSy = remember(currentDate) {
    val label = LcpsCalendar.schoolYearLabel(currentDate).removePrefix("LCPS ")
    if (label in schoolYears) label else schoolYears.first()
  }
  var selectedSchoolYear by remember { mutableStateOf(initialSy) }
  val groups = remember(selectedSchoolYear) {
    LcpsCalendar.holidayGroupsForSchoolYear(selectedSchoolYear)
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column {
        Text(
          text = "Loudoun County Public Schools",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "Official Student Holidays, Breaks & Key Dates",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 420.dp),
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          schoolYears.forEach { sy ->
            FilterChip(
              selected = selectedSchoolYear == sy,
              onClick = { selectedSchoolYear = sy },
              label = { Text(sy, fontWeight = FontWeight.SemiBold) },
            )
          }
        }
        Spacer(modifier = Modifier.height(6.dp))
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(groups, key = { "${it.schoolYear}_${it.startDate}_${it.title}" }) { group ->
            val (bg, fg) = lcpsDayTypeColors(group.dayType)
            val isPast = group.endDate.isBefore(currentDate)
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = if (isPast) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f) else bg,
              border = BorderStroke(
                1.dp,
                if (isPast) MaterialTheme.colorScheme.outline.copy(alpha = 0.25f) else fg.copy(alpha = 0.35f),
              ),
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelectHolidayDate(group.startDate) },
            ) {
              Column(modifier = Modifier.padding(10.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = group.formattedDateRange(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else fg,
                  )
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isPast) {
                      MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)
                    } else {
                      fg.copy(alpha = 0.14f)
                    },
                  ) {
                    Text(
                      text = when (group.dayType) {
                        LcpsDayType.HOLIDAY -> "Holiday"
                        LcpsDayType.STUDENT_HOLIDAY -> "Student Off"
                        LcpsDayType.MILESTONE -> "Milestone"
                      },
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.SemiBold,
                      color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else fg,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                  text = group.title,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Close")
      }
    },
  )
}

@Composable
private fun DailyHeroSummaryCard(
  selectedDate: LocalDate,
  classCount: Int,
  taskCount: Int,
  completedCount: Int,
  isBreakDay: Boolean,
  lcpsEvent: LcpsCalendarEvent?,
  isSummerBreak: Boolean,
  isGeneratingBrief: Boolean,
  onGenerateDailyBrief: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val dateTitle = selectedDate.format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US))
  val progress = if (taskCount > 0) completedCount.toFloat() / taskCount.toFloat() else 0f

  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
    ),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Default.CalendarMonth,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = dateTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
          modifier = Modifier.clickable(enabled = !isGeneratingBrief, onClick = onGenerateDailyBrief),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (isGeneratingBrief) {
              CircularProgressIndicator(
                modifier = Modifier.size(13.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
              )
            } else {
              Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
              )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = if (isGeneratingBrief) "Thinking..." else "AI Brief",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = when {
          isBreakDay -> {
            val reason = lcpsEvent?.shortLabel ?: if (isSummerBreak) "Summer Break" else "School Break"
            "LCPS No School ($reason) • $taskCount item(s) on the radar"
          }
          taskCount == 0 -> "$classCount class(es) scheduled • All clear on due tasks!"
          completedCount == taskCount -> "All $taskCount task(s) done! Awesome job! ⭐"
          else -> "$classCount class(es) • $completedCount of $taskCount task(s) & event(s) checked off"
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f),
      )
      if (taskCount > 0) {
        Spacer(modifier = Modifier.height(10.dp))
        LinearProgressIndicator(
          progress = { progress },
          modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(CircleShape),
          color = MaterialTheme.colorScheme.primary,
          trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
        )
      }
    }
  }
}

@Composable
private fun OnDeviceDailyBriefCard(
  brief: DailyAiBriefResult,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = BadgeProjectBg.copy(alpha = 0.65f),
    border = BorderStroke(1.dp, BadgeProjectFg.copy(alpha = 0.3f)),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Default.AutoAwesome,
            contentDescription = null,
            tint = BadgeProjectFg,
            modifier = Modifier.size(17.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = brief.headline,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = BadgeProjectFg,
          )
        }
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = BadgeProjectFg.copy(alpha = 0.14f),
        ) {
          Text(
            text = brief.sourceLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = BadgeProjectFg,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
      brief.bullets.forEach { bullet ->
        Text(
          text = "• $bullet",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(vertical = 2.dp),
        )
      }
    }
  }
}

private fun lcpsDayTypeColors(dayType: LcpsDayType): Pair<Color, Color> = when (dayType) {
  LcpsDayType.HOLIDAY -> BadgeBreakBg to BadgeBreakFg
  LcpsDayType.STUDENT_HOLIDAY -> BadgeActionBg to BadgeActionFg
  LcpsDayType.MILESTONE -> BadgeProjectBg to BadgeProjectFg
}

private fun formatCompactRangeInMonth(start: LocalDate, end: LocalDate): String {
  val fmt = DateTimeFormatter.ofPattern("MMM d", Locale.US)
  return when {
    start == end -> start.format(fmt)
    start.month == end.month -> "${start.format(fmt)}–${end.dayOfMonth}"
    else -> "${start.format(fmt)}–${end.format(fmt)}"
  }
}

@Composable
private fun SectionHeader(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(18.dp),
    )
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onBackground,
    )
  }
}

@Composable
private fun EmptyDayCard(
  text: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(16.dp),
    )
  }
}
