package com.kidplan.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kidplan.app.model.ClassCategory
import com.kidplan.app.model.KidProfile
import com.kidplan.app.model.ScheduleItem
import com.kidplan.app.model.ScheduleItemType
import com.kidplan.app.model.WeeklyClass
import com.kidplan.app.ui.theme.BadgeActionBg
import com.kidplan.app.ui.theme.BadgeActionFg
import com.kidplan.app.ui.theme.BadgeBreakBg
import com.kidplan.app.ui.theme.BadgeBreakFg
import com.kidplan.app.ui.theme.BadgeEventBg
import com.kidplan.app.ui.theme.BadgeEventFg
import com.kidplan.app.ui.theme.BadgeHomeworkBg
import com.kidplan.app.ui.theme.BadgeHomeworkFg
import com.kidplan.app.ui.theme.BadgeProjectBg
import com.kidplan.app.ui.theme.BadgeProjectFg
import com.kidplan.app.ui.theme.BadgeTestBg
import com.kidplan.app.ui.theme.BadgeTestFg
import com.kidplan.app.ui.theme.StarGold
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

object DateFormatters {
  private val displayDateFmt = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
  private val time12Fmt = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

  fun formatIsoDateFriendly(dateIso: String, today: LocalDate = LocalDate.now()): String {
    val date = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return dateIso
    return when (date) {
      today -> "Today (${date.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))})"
      today.plusDays(1) -> "Tomorrow (${date.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))})"
      today.minusDays(1) -> "Yesterday"
      else -> date.format(displayDateFmt)
    }
  }

  fun formatTime24To12(time24: String?): String {
    if (time24.isNullOrBlank()) return ""
    return runCatching {
      LocalTime.parse(time24).format(time12Fmt)
    }.getOrDefault(time24)
  }

  fun formatTimeRange(start: String?, end: String?): String? {
    if (start.isNullOrBlank()) return null
    val s = formatTime24To12(start)
    return if (end.isNullOrBlank()) s else "$s – ${formatTime24To12(end)}"
  }

  fun dayNameShort(dayOfWeek: Int): String {
    return DayOfWeek.of(dayOfWeek.coerceIn(1, 7)).getDisplayName(TextStyle.SHORT, Locale.US)
  }

  fun dayNameFull(dayOfWeek: Int): String {
    return DayOfWeek.of(dayOfWeek.coerceIn(1, 7)).getDisplayName(TextStyle.FULL, Locale.US)
  }
}

fun itemTypeColors(type: ScheduleItemType): Pair<Color, Color> = when (type) {
  ScheduleItemType.HOMEWORK -> BadgeHomeworkBg to BadgeHomeworkFg
  ScheduleItemType.TEST -> BadgeTestBg to BadgeTestFg
  ScheduleItemType.PROJECT -> BadgeProjectBg to BadgeProjectFg
  ScheduleItemType.EVENT -> BadgeEventBg to BadgeEventFg
  ScheduleItemType.ACTION_REQUIRED -> BadgeActionBg to BadgeActionFg
  ScheduleItemType.BREAK -> BadgeBreakBg to BadgeBreakFg
  ScheduleItemType.TASK -> BadgeHomeworkBg to BadgeHomeworkFg
}

fun classCategoryColor(category: ClassCategory): Color = when (category) {
  ClassCategory.SCHOOL_CORE -> Color(0xFF2563EB)
  ClassCategory.RSM_MATH -> Color(0xFF7C3AED)
  ClassCategory.RSM_ENGLISH -> Color(0xFF0891B2)
  ClassCategory.MUSIC -> Color(0xFFDB2777)
  ClassCategory.SPORTS -> Color(0xFF16A34A)
  ClassCategory.CLUB -> Color(0xFFEA580C)
}

@Composable
fun KidSwitcherBar(
  kids: List<KidProfile>,
  selectedKidId: String?,
  onSelectKid: (String?) -> Unit,
  modifier: Modifier = Modifier,
  horizontalPadding: androidx.compose.ui.unit.Dp = 16.dp,
) {
  val totalStars = if (selectedKidId == null) {
    kids.sumOf { it.starsEarned }
  } else {
    kids.firstOrNull { it.id == selectedKidId }?.starsEarned ?: 0
  }

  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = horizontalPadding, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    LazyRow(
      modifier = Modifier.weight(1f),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      item {
        FilterChip(
          selected = selectedKidId == null,
          onClick = { onSelectKid(null) },
          label = { Text("All Kids", fontWeight = FontWeight.SemiBold) },
        )
      }
      items(kids, key = { it.id }) { kid ->
        val kidColor = Color(kid.accentColorHex)
        FilterChip(
          selected = selectedKidId == kid.id,
          onClick = { onSelectKid(kid.id) },
          label = {
            Text(
              "${kid.avatarEmoji} ${kid.name} • ${kid.grade.replace("Grade ", "Gr ")}",
              fontWeight = FontWeight.SemiBold,
            )
          },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = kidColor.copy(alpha = 0.16f),
            selectedLabelColor = kidColor,
          ),
        )
      }
    }

    Spacer(modifier = Modifier.width(8.dp))

    Surface(
      shape = RoundedCornerShape(20.dp),
      color = Color(0xFFFEF3C7),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Default.Star,
          contentDescription = "Stars earned",
          tint = StarGold,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = "$totalStars",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = Color(0xFF92400E),
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleItemCard(
  item: ScheduleItem,
  kid: KidProfile?,
  showKidBadge: Boolean,
  showDateBadge: Boolean,
  onToggleComplete: () -> Unit,
  onEdit: (() -> Unit)? = null,
  onDelete: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val (badgeBg, badgeFg) = itemTypeColors(item.itemType)
  val uriHandler = LocalUriHandler.current
  val isCheckable = item.itemType != ScheduleItemType.BREAK

  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(
      containerColor = if (item.isCompleted) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
      } else {
        MaterialTheme.colorScheme.surface
      },
    ),
    border = BorderStroke(
      width = 1.dp,
      color = if (item.itemType == ScheduleItemType.BREAK) {
        BadgeBreakFg.copy(alpha = 0.35f)
      } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
      },
    ),
    elevation = CardDefaults.cardElevation(defaultElevation = if (item.isCompleted) 0.dp else 1.dp),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (isCheckable) {
          IconButton(
            onClick = onToggleComplete,
            modifier = Modifier.size(28.dp),
          ) {
            Icon(
              imageVector = if (item.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
              contentDescription = if (item.isCompleted) "Mark incomplete" else "Mark complete",
              tint = if (item.isCompleted) Color(0xFF16A34A) else badgeFg,
              modifier = Modifier.size(24.dp),
            )
          }
        }

        Column(modifier = Modifier.weight(1f)) {
          // Top chips row
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = badgeBg,
            ) {
              Text(
                text = item.itemType.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = badgeFg,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }

            if (showKidBadge && kid != null) {
              val kidColor = Color(kid.accentColorHex)
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = kidColor.copy(alpha = 0.14f),
              ) {
                Text(
                  text = "${kid.avatarEmoji} ${kid.name}",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = kidColor,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }

            if (item.subject.isNotBlank()) {
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
              ) {
                Text(
                  text = item.subject,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(6.dp))

          Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
            color = if (item.isCompleted) {
              MaterialTheme.colorScheme.onSurfaceVariant
            } else {
              MaterialTheme.colorScheme.onSurface
            },
          )

          val timeLabel = DateFormatters.formatTimeRange(item.startTime, item.endTime)
          if (showDateBadge || timeLabel != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.Schedule,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.primary,
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = buildString {
                  if (showDateBadge) append(DateFormatters.formatIsoDateFriendly(item.dateIso))
                  if (showDateBadge && timeLabel != null) append(" • ")
                  if (timeLabel != null) append(timeLabel)
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
              )
            }
          }

          if (item.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = item.description,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          if (item.studyWords.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = "Study Words:",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              item.studyWords.forEach { word ->
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                ) {
                  Text(
                    text = word,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
              }
            }
          }

          // Source email attribution + optional portal link
          if (!item.sourceSender.isNullOrBlank() || !item.externalUrl.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              if (!item.sourceSender.isNullOrBlank()) {
                val shortSender = item.sourceSender.substringBefore("<").trim().ifBlank { item.sourceSender }
                Row(
                  modifier = Modifier.weight(1f),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Default.Email,
                    contentDescription = "From Gmail",
                    modifier = Modifier.size(13.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = "Gmail: $shortSender${item.sourceDate?.let { " • $it" }.orEmpty()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              if (!item.externalUrl.isNullOrBlank()) {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = MaterialTheme.colorScheme.primaryContainer,
                  modifier = Modifier.clickable {
                    runCatching { uriHandler.openUri(item.externalUrl) }
                  },
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "Open Link",
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.SemiBold,
                      color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Icon(
                      imageVector = Icons.Default.OpenInNew,
                      contentDescription = "Open external link",
                      modifier = Modifier.size(12.dp),
                      tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                  }
                }
              }
            }
          }
        }

        if (onEdit != null || onDelete != null) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            if (onEdit != null) {
              IconButton(
                onClick = onEdit,
                modifier = Modifier.size(32.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.Edit,
                  contentDescription = "Edit item",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            if (onDelete != null) {
              IconButton(
                onClick = onDelete,
                modifier = Modifier.size(32.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.DeleteOutline,
                  contentDescription = "Delete item",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun WeeklyClassCard(
  weeklyClass: WeeklyClass,
  kid: KidProfile?,
  showKidBadge: Boolean,
  onEdit: (() -> Unit)? = null,
  onDelete: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val accent = classCategoryColor(weeklyClass.category)
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .width(5.dp)
          .height(54.dp)
          .clip(CircleShape)
          .background(accent),
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "${DateFormatters.formatTime24To12(weeklyClass.startTime)} – ${DateFormatters.formatTime24To12(weeklyClass.endTime)}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = accent,
          )
          if (showKidBadge && kid != null) {
            val kidColor = Color(kid.accentColorHex)
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = kidColor.copy(alpha = 0.14f),
            ) {
              Text(
                text = "${kid.avatarEmoji} ${kid.name}",
                style = MaterialTheme.typography.labelSmall,
                color = kidColor,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
          text = weeklyClass.title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
        if (weeklyClass.subject.isNotBlank() && !weeklyClass.subject.equals(weeklyClass.title, ignoreCase = true)) {
          Text(
            text = weeklyClass.subject,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = accent.copy(alpha = 0.9f),
          )
        }
        if (weeklyClass.teacherOrLocation.isNotBlank()) {
          Text(
            text = weeklyClass.teacherOrLocation,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (weeklyClass.notes.isNotBlank()) {
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = weeklyClass.notes,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      if (onEdit != null || onDelete != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (onEdit != null) {
            IconButton(
              onClick = onEdit,
              modifier = Modifier.size(36.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = "Edit class",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          if (onDelete != null) {
            IconButton(
              onClick = onDelete,
              modifier = Modifier.size(36.dp),
            ) {
              Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = "Remove class",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }
  }
}
