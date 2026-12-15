package com.kidplan.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kidplan.app.model.ScheduleItem
import com.kidplan.app.model.ScheduleItemType
import com.kidplan.app.ui.KidPlanUiState
import com.kidplan.app.ui.TaskFilter
import com.kidplan.app.ui.components.ScheduleItemCard
import com.kidplan.app.ui.theme.AdaptiveLayoutSpec
import java.time.LocalDate

internal fun filterTasksForTab(
  items: List<ScheduleItem>,
  selectedKidId: String?,
  filter: TaskFilter,
  today: LocalDate = LocalDate.now(),
): List<ScheduleItem> {
  val filtered = items
    .filter { selectedKidId == null || it.kidId == selectedKidId }
    .filter { it.itemType != ScheduleItemType.BREAK }
    .filter { item ->
      val date = runCatching { LocalDate.parse(item.dateIso) }.getOrNull()
      val isCurrentOrFuture = date == null || !date.isBefore(today)
      when (filter) {
        TaskFilter.UPCOMING -> !item.isCompleted && isCurrentOrFuture
        TaskFilter.DUE_SOON -> !item.isCompleted && date != null && !date.isBefore(today) && !date.isAfter(today.plusDays(7))
        TaskFilter.TESTS_PROJECTS -> !item.isCompleted && isCurrentOrFuture &&
          (item.itemType == ScheduleItemType.TEST || item.itemType == ScheduleItemType.PROJECT)
        TaskFilter.HOMEWORK -> !item.isCompleted && isCurrentOrFuture && item.itemType == ScheduleItemType.HOMEWORK
        TaskFilter.ACTIONS -> !item.isCompleted && isCurrentOrFuture && item.itemType == ScheduleItemType.ACTION_REQUIRED
        TaskFilter.PAST -> !item.isCompleted && date != null && date.isBefore(today)
        TaskFilter.COMPLETED -> item.isCompleted
      }
    }

  return if (filter == TaskFilter.PAST || filter == TaskFilter.COMPLETED) {
    filtered.sortedWith(compareByDescending<ScheduleItem> { it.dateIso }.thenBy { it.priority.ordinal })
  } else {
    filtered.sortedWith(compareBy<ScheduleItem> { it.dateIso }.thenBy { it.priority.ordinal })
  }
}

@Composable
fun TasksScreen(
  uiState: KidPlanUiState,
  layoutSpec: AdaptiveLayoutSpec,
  onSelectFilter: (TaskFilter) -> Unit,
  onToggleComplete: (String) -> Unit,
  onEditItem: (ScheduleItem) -> Unit,
  onDeleteItem: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val kidsById = remember(uiState.db.kids) { uiState.db.kids.associateBy { it.id } }
  val today = LocalDate.now()
  val horizontalPadding = layoutSpec.horizontalPadding
  val bottomPadding = if (layoutSpec.isCompactWidth) 96.dp else 32.dp

  val visibleItems = remember(uiState.db.scheduleItems, uiState.selectedKidId, uiState.selectedTaskFilter, today) {
    filterTasksForTab(
      items = uiState.db.scheduleItems,
      selectedKidId = uiState.selectedKidId,
      filter = uiState.selectedTaskFilter,
      today = today,
    )
  }

  val grouped = remember(visibleItems, today) {
    visibleItems.groupBy { item ->
      val date = runCatching { LocalDate.parse(item.dateIso) }.getOrNull()
      when {
        item.isCompleted -> "Completed ⭐"
        date == null -> "Scheduled"
        date.isBefore(today) -> "Past Events & Tasks"
        date == today -> "Due Today"
        date == today.plusDays(1) -> "Due Tomorrow"
        !date.isAfter(today.plusDays(7)) -> "Next 7 Days"
        else -> "Coming Up Later"
      }
    }
  }

  Column(modifier = modifier.fillMaxSize()) {
    LazyRow(
      contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(TaskFilter.entries) { filter ->
        FilterChip(
          selected = uiState.selectedTaskFilter == filter,
          onClick = { onSelectFilter(filter) },
          label = { Text(filter.label) },
        )
      }
    }

    if (layoutSpec.taskGridColumns > 1) {
      // Tablet / Foldable multi-column grid
      LazyVerticalGrid(
        columns = GridCells.Fixed(layoutSpec.taskGridColumns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
          start = horizontalPadding,
          end = horizontalPadding,
          top = 8.dp,
          bottom = bottomPadding,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (visibleItems.isEmpty()) {
          item(span = { GridItemSpan(maxLineSpan) }) {
            EmptyTasksBanner(filterLabel = uiState.selectedTaskFilter.label)
          }
        } else {
          grouped.forEach { (sectionTitle, sectionItems) ->
            item(
              key = "header_$sectionTitle",
              span = { GridItemSpan(maxLineSpan) },
            ) {
              Text(
                text = "$sectionTitle (${sectionItems.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
              )
            }
            gridItems(sectionItems, key = { it.id }) { item ->
              ScheduleItemCard(
                item = item,
                kid = kidsById[item.kidId],
                showKidBadge = uiState.selectedKidId == null,
                showDateBadge = true,
                onToggleComplete = { onToggleComplete(item.id) },
                onEdit = { onEditItem(item) },
                onDelete = { onDeleteItem(item.id) },
              )
            }
          }
        }
      }
    } else {
      // Compact Phone single-column list
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
          start = horizontalPadding,
          end = horizontalPadding,
          top = 8.dp,
          bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (visibleItems.isEmpty()) {
          item {
            EmptyTasksBanner(filterLabel = uiState.selectedTaskFilter.label)
          }
        } else {
          grouped.forEach { (sectionTitle, sectionItems) ->
            item(key = "header_$sectionTitle") {
              Text(
                text = "$sectionTitle (${sectionItems.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
              )
            }
            items(sectionItems, key = { it.id }) { item ->
              ScheduleItemCard(
                item = item,
                kid = kidsById[item.kidId],
                showKidBadge = uiState.selectedKidId == null,
                showDateBadge = true,
                onToggleComplete = { onToggleComplete(item.id) },
                onEdit = { onEditItem(item) },
                onDelete = { onDeleteItem(item.id) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun EmptyTasksBanner(filterLabel: String) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
  ) {
    Text(
      text = "No items match \"$filterLabel\" right now. Everything looks caught up!",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(18.dp),
    )
  }
}
