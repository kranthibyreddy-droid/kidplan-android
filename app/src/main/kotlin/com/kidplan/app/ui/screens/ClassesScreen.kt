package com.kidplan.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kidplan.app.model.WeeklyClass
import com.kidplan.app.ui.KidPlanUiState
import com.kidplan.app.ui.components.DateFormatters
import com.kidplan.app.ui.components.WeeklyClassCard
import com.kidplan.app.ui.theme.AdaptiveLayoutSpec
import com.kidplan.app.ui.theme.WindowSizeTier

@Composable
fun ClassesScreen(
  uiState: KidPlanUiState,
  layoutSpec: AdaptiveLayoutSpec,
  onSelectDay: (Int) -> Unit,
  onEditClass: (WeeklyClass) -> Unit,
  onDeleteClass: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val kidsById = remember(uiState.db.kids) { uiState.db.kids.associateBy { it.id } }
  val filteredClasses = remember(uiState.db.weeklyClasses, uiState.selectedKidId) {
    uiState.db.weeklyClasses.filter { uiState.selectedKidId == null || it.kidId == uiState.selectedKidId }
  }
  val dayClasses = remember(filteredClasses, uiState.selectedClassDayOfWeek) {
    filteredClasses
      .filter { it.dayOfWeek == uiState.selectedClassDayOfWeek }
      .sortedBy { it.startTime }
  }
  val horizontalPadding = layoutSpec.horizontalPadding
  val bottomPadding = if (layoutSpec.isCompactWidth) 96.dp else 32.dp

  // On large tablets, default to showing the full week overview; tapping any day pill filters to that day
  var showFullWeek by remember(layoutSpec.widthTier) {
    mutableStateOf(layoutSpec.widthTier == WindowSizeTier.EXPANDED)
  }

  Column(modifier = modifier.fillMaxSize()) {
    // Mon-Sun selector row (+ All Week option on medium/expanded screens)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = horizontalPadding, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      if (layoutSpec.isLargeScreen) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (showFullWeek) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
          border = BorderStroke(
            width = 1.dp,
            color = if (showFullWeek) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
          ),
          modifier = Modifier
            .weight(1.2f)
            .clickable { showFullWeek = true },
        ) {
          Column(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = "All",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = if (showFullWeek) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "${filteredClasses.size}",
              style = MaterialTheme.typography.labelSmall,
              color = if (showFullWeek) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      for (day in 1..7) {
        val isSelected = !showFullWeek && day == uiState.selectedClassDayOfWeek
        val count = filteredClasses.count { it.dayOfWeek == day }
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
          border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
          ),
          modifier = Modifier
            .weight(1f)
            .clickable {
              showFullWeek = false
              onSelectDay(day)
            },
        ) {
          Column(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = DateFormatters.dayNameShort(day),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "$count",
              style = MaterialTheme.typography.labelSmall,
              color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    if (layoutSpec.classGridColumns > 1) {
      // Tablet / Foldable 2-column grid (either full week grouped by day or selected day)
      LazyVerticalGrid(
        columns = GridCells.Fixed(layoutSpec.classGridColumns),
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
        if (showFullWeek) {
          item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
              text = "Full Weekly Timetable (${filteredClasses.size} classes)",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }
          for (day in 1..7) {
            val classes = filteredClasses.filter { it.dayOfWeek == day }.sortedBy { it.startTime }
            if (classes.isNotEmpty()) {
              item(
                key = "day_header_$day",
                span = { GridItemSpan(maxLineSpan) },
              ) {
                Text(
                  text = "${DateFormatters.dayNameFull(day)} (${classes.size})",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(top = 6.dp),
                )
              }
              gridItems(classes, key = { it.id }) { weeklyClass ->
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
        } else {
          item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
              text = "${DateFormatters.dayNameFull(uiState.selectedClassDayOfWeek)} Weekly Timetable",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }
          if (dayClasses.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
              EmptyClassesBanner(dayOfWeek = uiState.selectedClassDayOfWeek)
            }
          } else {
            gridItems(dayClasses, key = { it.id }) { weeklyClass ->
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
      // Compact Phone single-column layout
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
        item {
          Text(
            text = "${DateFormatters.dayNameFull(uiState.selectedClassDayOfWeek)} Weekly Timetable",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }

        if (dayClasses.isEmpty()) {
          item {
            EmptyClassesBanner(dayOfWeek = uiState.selectedClassDayOfWeek)
          }
        } else {
          items(dayClasses, key = { it.id }) { weeklyClass ->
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
  }
}

@Composable
private fun EmptyClassesBanner(dayOfWeek: Int) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
  ) {
    Text(
      text = "No recurring classes on ${DateFormatters.dayNameFull(dayOfWeek)}. Tap + to add sports, music, tutoring, or school specials!",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(16.dp),
    )
  }
}
