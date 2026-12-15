package com.kidplan.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kidplan.app.model.ClassCategory
import com.kidplan.app.model.ItemPriority
import com.kidplan.app.model.KidProfile
import com.kidplan.app.model.ScheduleItem
import com.kidplan.app.model.ScheduleItemType
import com.kidplan.app.model.WeeklyClass
import com.kidplan.app.ui.components.DateFormatters
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddTaskOrEventDialog(
  kids: List<KidProfile>,
  defaultKidId: String?,
  defaultDate: LocalDate,
  existingItem: ScheduleItem? = null,
  onDismiss: () -> Unit,
  onSave: (
    kidId: String,
    title: String,
    description: String,
    itemType: ScheduleItemType,
    dateIso: String,
    startTime: String?,
    endTime: String?,
    subject: String,
    priority: ItemPriority,
  ) -> Unit,
) {
  val isEditing = existingItem != null
  var selectedKidId by remember(existingItem) {
    mutableStateOf(existingItem?.kidId ?: defaultKidId ?: kids.firstOrNull()?.id.orEmpty())
  }
  var title by remember(existingItem) { mutableStateOf(existingItem?.title.orEmpty()) }
  var description by remember(existingItem) { mutableStateOf(existingItem?.description.orEmpty()) }
  var subject by remember(existingItem) { mutableStateOf(existingItem?.subject.orEmpty()) }
  var dateIso by remember(existingItem) { mutableStateOf(existingItem?.dateIso ?: defaultDate.toString()) }
  var startTime by remember(existingItem) { mutableStateOf(existingItem?.startTime.orEmpty()) }
  var endTime by remember(existingItem) { mutableStateOf(existingItem?.endTime.orEmpty()) }
  var selectedType by remember(existingItem) {
    mutableStateOf(existingItem?.itemType ?: ScheduleItemType.HOMEWORK)
  }
  var selectedPriority by remember(existingItem) {
    mutableStateOf(existingItem?.priority ?: ItemPriority.MEDIUM)
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (isEditing) "Edit Task or Event" else "Add Task or Event",
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("For which kid?", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          kids.forEach { kid ->
            FilterChip(
              selected = selectedKidId == kid.id,
              onClick = { selectedKidId = kid.id },
              label = { Text("${kid.avatarEmoji} ${kid.name}") },
            )
          }
        }

        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Title *") },
          placeholder = { Text("e.g., Practice Phonics Words") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        Text("Type", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(
            ScheduleItemType.HOMEWORK,
            ScheduleItemType.TEST,
            ScheduleItemType.PROJECT,
            ScheduleItemType.EVENT,
            ScheduleItemType.TASK,
            ScheduleItemType.ACTION_REQUIRED,
          ).forEach { type ->
            FilterChip(
              selected = selectedType == type,
              onClick = { selectedType = type },
              label = { Text(type.label) },
            )
          }
        }

        OutlinedTextField(
          value = dateIso,
          onValueChange = { dateIso = it },
          label = { Text("Date (YYYY-MM-DD)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = startTime,
            onValueChange = { startTime = it },
            label = { Text("Start (HH:mm)") },
            placeholder = { Text("16:30") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = endTime,
            onValueChange = { endTime = it },
            label = { Text("End (HH:mm)") },
            placeholder = { Text("17:30") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }

        Text("Priority", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ItemPriority.entries.forEach { priority ->
            FilterChip(
              selected = selectedPriority == priority,
              onClick = { selectedPriority = priority },
              label = { Text(priority.label) },
            )
          }
        }

        OutlinedTextField(
          value = subject,
          onValueChange = { subject = it },
          label = { Text("Subject") },
          placeholder = { Text("Math, Reading, Music, Sports...") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          label = { Text("Notes / Details") },
          minLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            selectedKidId,
            title,
            description,
            selectedType,
            dateIso.trim().ifBlank { defaultDate.toString() },
            startTime.trim().ifBlank { null },
            endTime.trim().ifBlank { null },
            subject,
            selectedPriority,
          )
          onDismiss()
        },
        enabled = title.isNotBlank() && selectedKidId.isNotBlank(),
      ) {
        Text(if (isEditing) "Save Changes" else "Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddWeeklyClassDialog(
  kids: List<KidProfile>,
  defaultKidId: String?,
  defaultDayOfWeek: Int,
  existingClass: WeeklyClass? = null,
  onDismiss: () -> Unit,
  onSave: (
    kidId: String,
    title: String,
    subject: String,
    teacherOrLocation: String,
    dayOfWeek: Int,
    startTime: String,
    endTime: String,
    category: ClassCategory,
    notes: String,
  ) -> Unit,
) {
  val isEditing = existingClass != null
  var selectedKidId by remember(existingClass) {
    mutableStateOf(existingClass?.kidId ?: defaultKidId ?: kids.firstOrNull()?.id.orEmpty())
  }
  var title by remember(existingClass) { mutableStateOf(existingClass?.title.orEmpty()) }
  var subject by remember(existingClass) { mutableStateOf(existingClass?.subject.orEmpty()) }
  var location by remember(existingClass) { mutableStateOf(existingClass?.teacherOrLocation.orEmpty()) }
  var dayOfWeek by remember(existingClass) { mutableIntStateOf(existingClass?.dayOfWeek ?: defaultDayOfWeek) }
  var startTime by remember(existingClass) { mutableStateOf(existingClass?.startTime ?: "16:30") }
  var endTime by remember(existingClass) { mutableStateOf(existingClass?.endTime ?: "17:30") }
  var selectedCategory by remember(existingClass) {
    mutableStateOf(existingClass?.category ?: ClassCategory.SPORTS)
  }
  var notes by remember(existingClass) { mutableStateOf(existingClass?.notes.orEmpty()) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (isEditing) "Edit Weekly Class" else "Add Weekly Class",
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("For which kid?", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          kids.forEach { kid ->
            FilterChip(
              selected = selectedKidId == kid.id,
              onClick = { selectedKidId = kid.id },
              label = { Text("${kid.avatarEmoji} ${kid.name}") },
            )
          }
        }

        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Class Name *") },
          placeholder = { Text("e.g., Soccer Practice or Piano") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = subject,
          onValueChange = { subject = it },
          label = { Text("Subject") },
          placeholder = { Text("e.g., Mathematics, Music, Sports...") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        Text("Day of Week", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          for (d in 1..7) {
            FilterChip(
              selected = dayOfWeek == d,
              onClick = { dayOfWeek = d },
              label = { Text(DateFormatters.dayNameShort(d)) },
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = startTime,
            onValueChange = { startTime = it },
            label = { Text("Start (HH:mm)") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = endTime,
            onValueChange = { endTime = it },
            label = { Text("End (HH:mm)") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }

        Text("Category", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ClassCategory.entries.forEach { cat ->
            FilterChip(
              selected = selectedCategory == cat,
              onClick = { selectedCategory = cat },
              label = { Text(cat.label) },
            )
          }
        }

        OutlinedTextField(
          value = location,
          onValueChange = { location = it },
          label = { Text("Teacher or Location") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Notes") },
          minLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            selectedKidId,
            title,
            subject.ifBlank { selectedCategory.label },
            location,
            dayOfWeek,
            startTime,
            endTime,
            selectedCategory,
            notes,
          )
          onDismiss()
        },
        enabled = title.isNotBlank() && selectedKidId.isNotBlank(),
      ) {
        Text(if (isEditing) "Save Changes" else "Add Class")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KidProfileEditorDialog(
  existingKid: KidProfile? = null,
  onDismiss: () -> Unit,
  onSave: (
    name: String,
    grade: String,
    school: String,
    homeroomTeacher: String,
    teacherEmail: String,
    avatarEmoji: String,
    accentColorHex: Long,
  ) -> Unit,
) {
  val isEditing = existingKid != null
  val emojiOptions = listOf("🚀", "🦖", "🦄", "⚽", "🎨", "🎸", "🌟", "📚")
  val colorOptions = listOf(
    0xFF2563EB to "Blue",
    0xFF0D9488 to "Teal",
    0xFF7C3AED to "Purple",
    0xFFEA580C to "Orange",
    0xFFDB2777 to "Pink",
    0xFF16A34A to "Green",
  )

  var name by remember(existingKid) { mutableStateOf(existingKid?.name.orEmpty()) }
  var grade by remember(existingKid) { mutableStateOf(existingKid?.grade.orEmpty()) }
  var school by remember(existingKid) { mutableStateOf(existingKid?.school.orEmpty()) }
  var teacher by remember(existingKid) { mutableStateOf(existingKid?.homeroomTeacher.orEmpty()) }
  var teacherEmail by remember(existingKid) { mutableStateOf(existingKid?.teacherEmail.orEmpty()) }
  var avatarEmoji by remember(existingKid) { mutableStateOf(existingKid?.avatarEmoji ?: "🚀") }
  var accentColorHex by remember(existingKid) { mutableStateOf(existingKid?.accentColorHex ?: 0xFF2563EB) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (isEditing) "Edit Student" else "Add Student",
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Student Name *") },
          placeholder = { Text("e.g., Alex") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = grade,
          onValueChange = { grade = it },
          label = { Text("Grade") },
          placeholder = { Text("e.g., Grade 5") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = school,
          onValueChange = { school = it },
          label = { Text("School Name") },
          placeholder = { Text("e.g., Maple Elementary School") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = teacher,
          onValueChange = { teacher = it },
          label = { Text("Homeroom Teacher") },
          placeholder = { Text("e.g., Ms. Jordan") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = teacherEmail,
          onValueChange = { teacherEmail = it },
          label = { Text("Teacher Email (auto-tracked)") },
          placeholder = { Text("e.g., teacher@lcps.org") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        Text("Avatar", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          emojiOptions.forEach { emoji ->
            FilterChip(
              selected = avatarEmoji == emoji,
              onClick = { avatarEmoji = emoji },
              label = { Text(emoji) },
            )
          }
        }

        Text("Badge Color", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          colorOptions.forEach { (hex, label) ->
            FilterChip(
              selected = accentColorHex == hex,
              onClick = { accentColorHex = hex },
              label = { Text(label) },
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(name, grade, school, teacher, teacherEmail, avatarEmoji, accentColorHex)
          onDismiss()
        },
        enabled = name.isNotBlank(),
      ) {
        Text(if (isEditing) "Save Changes" else "Add Student")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
fun ImportSchoolEmailDialog(
  onDismiss: () -> Unit,
  onParseEmail: (sender: String, subject: String, body: String) -> Unit,
) {
  var sender by remember { mutableStateOf("") }
  var subject by remember { mutableStateOf("") }
  var body by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Parse School Email", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Paste any school, teacher, or activity email below to automatically extract due dates and events into your kids' schedules.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedButton(
          onClick = {
            sender = "teacher@school.edu"
            subject = "Grade 5 Weekly Update"
            body = """
              Upcoming dates:
              Wednesday, December 9th: States & Capitals Quiz
              Friday, December 18th: Winter Class Celebration 1:30 - 2:15 PM
            """.trimIndent()
          },
        ) {
          Text("Fill Sample School Email")
        }

        OutlinedTextField(
          value = sender,
          onValueChange = { sender = it },
          label = { Text("From") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = subject,
          onValueChange = { subject = it },
          label = { Text("Subject") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = body,
          onValueChange = { body = it },
          label = { Text("Email Body") },
          minLines = 4,
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(2.dp))
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onParseEmail(sender, subject, body)
          onDismiss()
        },
        enabled = subject.isNotBlank() || body.isNotBlank(),
      ) {
        Text("Extract Tasks")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
