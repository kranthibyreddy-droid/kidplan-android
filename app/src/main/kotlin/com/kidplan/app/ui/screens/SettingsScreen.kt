package com.kidplan.app.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kidplan.app.ai.OnDeviceAiState
import com.kidplan.app.ai.OnDeviceAiStatus
import com.kidplan.app.data.LcpsCalendar
import com.kidplan.app.model.EmailSyncConfig
import com.kidplan.app.model.KidProfile
import com.kidplan.app.model.NotificationSettings
import com.kidplan.app.model.ParentVueSyncConfig
import com.kidplan.app.notifications.ClassReminderCalculator
import com.kidplan.app.notifications.ClassReminderScheduler
import com.kidplan.app.notifications.ScheduledClassReminder
import com.kidplan.app.ui.KidPlanUiState
import com.kidplan.app.ui.components.DateFormatters
import com.kidplan.app.ui.theme.AdaptiveLayoutSpec
import com.kidplan.app.ui.theme.BadgeActionBg
import com.kidplan.app.ui.theme.BadgeActionFg
import com.kidplan.app.ui.theme.BadgeBreakBg
import com.kidplan.app.ui.theme.BadgeBreakFg
import com.kidplan.app.ui.theme.BadgeProjectBg
import com.kidplan.app.ui.theme.BadgeProjectFg
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SettingsScreen(
  uiState: KidPlanUiState,
  layoutSpec: AdaptiveLayoutSpec,
  onToggleClassReminders: (Boolean) -> Unit,
  onToggleSkipSchoolOnHolidays: (Boolean) -> Unit,
  onTogglePreferGeminiNano: (Boolean) -> Unit,
  onRefreshAiStatus: () -> Unit,
  onDownloadAiModel: () -> Unit,
  onToggleEmailAutoSync: (Boolean) -> Unit,
  onSelectEmailSyncInterval: (Long) -> Unit,
  onSyncEmailNow: () -> Unit,
  onOpenUpdateEmailDialog: () -> Unit,
  onToggleParentVueAutoSync: (Boolean) -> Unit,
  onSelectParentVueSyncInterval: (Long) -> Unit,
  onToggleParentVueModules: (classes: Boolean, assignments: Boolean, calendar: Boolean, messages: Boolean) -> Unit,
  onSyncParentVueNow: () -> Unit,
  onOpenParentVueDialog: () -> Unit,
  onAddSenderFilter: (String) -> Unit,
  onRemoveSenderFilter: (String) -> Unit,
  onAddKid: () -> Unit,
  onEditKid: (KidProfile) -> Unit,
  onDeleteKid: (String) -> Unit,
  onLoadSampleData: () -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val notifSettings = uiState.db.notificationSettings
  val kidsById = remember(uiState.db.kids) { uiState.db.kids.associateBy { it.id } }
  var permissionDenied by remember { mutableStateOf(false) }
  val horizontalPadding = layoutSpec.horizontalPadding
  val bottomPadding = if (layoutSpec.isCompactWidth) 96.dp else 32.dp

  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      permissionDenied = false
      onToggleClassReminders(true)
    } else {
      permissionDenied = true
      onShowMessage("Notification permission denied. Enable notifications in Android Settings to receive class alerts.")
    }
  }

  val handleRemindersToggle: (Boolean) -> Unit = { enabled ->
    if (!enabled) {
      permissionDenied = false
      onToggleClassReminders(false)
    } else if (ClassReminderScheduler.hasNotificationPermission(context)) {
      permissionDenied = false
      onToggleClassReminders(true)
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else {
      onToggleClassReminders(true)
    }
  }

  val onSendTestNotification: () -> Unit = {
    val posted = ClassReminderScheduler.sendTestNotification(context, uiState.db)
    if (posted) {
      onShowMessage("Test notification sent! Check your notification shade.")
    } else {
      permissionDenied = true
      onShowMessage("Allow notification permission in Android Settings to preview alerts.")
    }
  }

  val onOpenSystemNotificationSettings: () -> Unit = {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
      putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }
    runCatching { context.startActivity(intent) }
  }

  val upcomingReminders = remember(uiState.db.weeklyClasses, uiState.db.scheduleItems, notifSettings) {
    if (notifSettings.classRemindersEnabled) {
      ClassReminderCalculator.computeUpcomingReminders(uiState.db)
    } else {
      emptyList()
    }
  }

  val triggerDateFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d • h:mm a", Locale.US) }

  if (layoutSpec.useTwoPaneSettings) {
    Row(
      modifier = modifier
        .fillMaxSize()
        .padding(horizontal = horizontalPadding),
      horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      LazyColumn(
        modifier = Modifier
          .weight(0.48f)
          .fillMaxHeight(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        item {
          NotificationsSettingsCard(
            notifSettings = notifSettings,
            permissionDenied = permissionDenied,
            onToggleReminders = handleRemindersToggle,
            onToggleSkipSchoolOnHolidays = onToggleSkipSchoolOnHolidays,
            onOpenSystemSettings = onOpenSystemNotificationSettings,
            onSendTestNotification = onSendTestNotification,
          )
        }
        item {
          ParentVueSettingsCard(
            config = uiState.db.parentVueConfig,
            isSyncing = uiState.isSyncingParentVue,
            onToggleAutoSync = onToggleParentVueAutoSync,
            onSelectIntervalHours = onSelectParentVueSyncInterval,
            onToggleModules = onToggleParentVueModules,
            onSyncNow = onSyncParentVueNow,
            onConfigure = onOpenParentVueDialog,
          )
        }
        item {
          EmailAutoSyncSettingsCard(
            emailConfig = uiState.db.emailSyncConfig,
            trackedSenders = uiState.db.aiConfig.trackedSenders,
            isSyncing = uiState.isSyncingEmail,
            onToggleAutoSync = onToggleEmailAutoSync,
            onSelectIntervalHours = onSelectEmailSyncInterval,
            onSyncNow = onSyncEmailNow,
            onUpdateEmail = onOpenUpdateEmailDialog,
            onAddSenderFilter = onAddSenderFilter,
            onRemoveSenderFilter = onRemoveSenderFilter,
          )
        }
        item {
          OnDeviceAiSettingsCard(
            aiState = uiState.onDeviceAiState,
            preferGeminiNano = uiState.db.aiConfig.preferGeminiNano,
            onTogglePreferGeminiNano = onTogglePreferGeminiNano,
            onRefreshStatus = onRefreshAiStatus,
            onDownloadModel = onDownloadAiModel,
          )
        }
        item {
          SchoolCalendarOverviewCard(
            uiState = uiState,
            onAddKid = onAddKid,
            onEditKid = onEditKid,
            onDeleteKid = onDeleteKid,
            onLoadSampleData = onLoadSampleData,
          )
        }
      }

      LazyColumn(
        modifier = Modifier
          .weight(0.52f)
          .fillMaxHeight(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Text(
            text = if (notifSettings.classRemindersEnabled) {
              "Next Scheduled Reminders (${upcomingReminders.size})"
            } else {
              "Class Reminder Schedule"
            },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        if (!notifSettings.classRemindersEnabled) {
          item {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            ) {
              Text(
                text = "Turn on Class Reminders on the left to automatically schedule push notifications 1 hour before every class for your kids.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else if (upcomingReminders.isEmpty()) {
          item { EmptyRemindersBanner() }
        } else {
          items(upcomingReminders, key = { it.weeklyClass.id }) { reminder ->
            UpcomingReminderCard(
              reminder = reminder,
              kid = kidsById[reminder.weeklyClass.kidId],
              triggerDateFmt = triggerDateFmt,
            )
          }
        }
      }
    }
  } else {
    Box(
      modifier = modifier.fillMaxSize(),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier
          .fillMaxHeight()
          .widthIn(max = 760.dp)
          .fillMaxWidth(),
        contentPadding = PaddingValues(
          start = horizontalPadding,
          end = horizontalPadding,
          top = 8.dp,
          bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        item {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Settings,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(22.dp),
            )
            Text(
              text = "App Settings",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.ExtraBold,
            )
          }
        }

        item {
          NotificationsSettingsCard(
            notifSettings = notifSettings,
            permissionDenied = permissionDenied,
            onToggleReminders = handleRemindersToggle,
            onToggleSkipSchoolOnHolidays = onToggleSkipSchoolOnHolidays,
            onOpenSystemSettings = onOpenSystemNotificationSettings,
            onSendTestNotification = onSendTestNotification,
          )
        }

        if (notifSettings.classRemindersEnabled) {
          item {
            Text(
              text = "Next Scheduled Reminders (${upcomingReminders.size})",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          if (upcomingReminders.isEmpty()) {
            item { EmptyRemindersBanner() }
          } else {
            items(upcomingReminders.take(8), key = { it.weeklyClass.id }) { reminder ->
              UpcomingReminderCard(
                reminder = reminder,
                kid = kidsById[reminder.weeklyClass.kidId],
                triggerDateFmt = triggerDateFmt,
              )
            }
          }
        }

        item {
          ParentVueSettingsCard(
            config = uiState.db.parentVueConfig,
            isSyncing = uiState.isSyncingParentVue,
            onToggleAutoSync = onToggleParentVueAutoSync,
            onSelectIntervalHours = onSelectParentVueSyncInterval,
            onToggleModules = onToggleParentVueModules,
            onSyncNow = onSyncParentVueNow,
            onConfigure = onOpenParentVueDialog,
          )
        }
        item {
          EmailAutoSyncSettingsCard(
            emailConfig = uiState.db.emailSyncConfig,
            trackedSenders = uiState.db.aiConfig.trackedSenders,
            isSyncing = uiState.isSyncingEmail,
            onToggleAutoSync = onToggleEmailAutoSync,
            onSelectIntervalHours = onSelectEmailSyncInterval,
            onSyncNow = onSyncEmailNow,
            onUpdateEmail = onOpenUpdateEmailDialog,
            onAddSenderFilter = onAddSenderFilter,
            onRemoveSenderFilter = onRemoveSenderFilter,
          )
        }
        item {
          OnDeviceAiSettingsCard(
            aiState = uiState.onDeviceAiState,
            preferGeminiNano = uiState.db.aiConfig.preferGeminiNano,
            onTogglePreferGeminiNano = onTogglePreferGeminiNano,
            onRefreshStatus = onRefreshAiStatus,
            onDownloadModel = onDownloadAiModel,
          )
        }

        item {
          SchoolCalendarOverviewCard(
            uiState = uiState,
            onAddKid = onAddKid,
            onEditKid = onEditKid,
            onDeleteKid = onDeleteKid,
            onLoadSampleData = onLoadSampleData,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParentVueSettingsCard(
  config: ParentVueSyncConfig,
  isSyncing: Boolean,
  onToggleAutoSync: (Boolean) -> Unit,
  onSelectIntervalHours: (Long) -> Unit,
  onToggleModules: (classes: Boolean, assignments: Boolean, calendar: Boolean, messages: Boolean) -> Unit,
  onSyncNow: () -> Unit,
  onConfigure: () -> Unit,
) {
  val intervals = listOf(2L to "2h", 6L to "6h", 12L to "12h", 24L to "24h")

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (config.isConfigured) BadgeBreakBg else MaterialTheme.colorScheme.primaryContainer,
          ) {
            Icon(
              imageVector = Icons.Default.School,
              contentDescription = null,
              tint = if (config.isConfigured) BadgeBreakFg else MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(10.dp),
            )
          }
          Column {
            Text(
              text = "LCPS ParentVUE Sync",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = if (config.isConfigured) "${config.username} • ${config.portalUrl.removePrefix("https://")}" else "portal.lcps.org (Not connected)",
              style = MaterialTheme.typography.bodySmall,
              color = if (config.isConfigured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = if (config.isConfigured && config.autoSyncEnabled) BadgeBreakBg else MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Text(
            text = when {
              !config.isConfigured -> "NOT SET"
              config.autoSyncEnabled -> "AUTO"
              else -> "MANUAL"
            },
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (config.isConfigured && config.autoSyncEnabled) BadgeBreakFg else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = config.lastSyncStatus,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (config.linkedChildrenSummary.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          config.linkedChildrenSummary.forEach { summary ->
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            ) {
              Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (config.isConfigured) {
          Button(
            onClick = onSyncNow,
            enabled = !isSyncing,
            modifier = Modifier.weight(1f),
          ) {
            if (isSyncing) {
              CircularProgressIndicator(
                modifier = Modifier.size(15.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            } else {
              Icon(
                imageVector = Icons.Default.Sync,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (isSyncing) "Syncing..." else "Sync Now")
          }
        }
        OutlinedButton(
          onClick = onConfigure,
          enabled = !isSyncing,
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Default.Edit,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (config.isConfigured) "Update Login" else "Connect ParentVUE")
        }
      }

      if (config.isConfigured) {
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
        Spacer(modifier = Modifier.height(10.dp))

        Text(
          text = "Synced ParentVUE Modules",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          FilterChip(
            selected = config.syncClasses,
            onClick = {
              onToggleModules(!config.syncClasses, config.syncAssignments, config.syncCalendar, config.syncMessages)
            },
            label = { Text("Classes") },
          )
          FilterChip(
            selected = config.syncAssignments,
            onClick = {
              onToggleModules(config.syncClasses, !config.syncAssignments, config.syncCalendar, config.syncMessages)
            },
            label = { Text("Assignments") },
          )
          FilterChip(
            selected = config.syncCalendar,
            onClick = {
              onToggleModules(config.syncClasses, config.syncAssignments, !config.syncCalendar, config.syncMessages)
            },
            label = { Text("Calendar") },
          )
          FilterChip(
            selected = config.syncMessages,
            onClick = {
              onToggleModules(config.syncClasses, config.syncAssignments, config.syncCalendar, !config.syncMessages)
            },
            label = { Text("Messages") },
          )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
              text = "Background Auto-Sync",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = "Refreshes LCPS ParentVUE every ${config.syncIntervalHours} hr(s) directly on-device.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = config.autoSyncEnabled,
            onCheckedChange = onToggleAutoSync,
          )
        }

        if (config.autoSyncEnabled) {
          Spacer(modifier = Modifier.height(8.dp))
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            intervals.forEach { (hours, label) ->
              FilterChip(
                selected = config.syncIntervalHours == hours,
                onClick = { onSelectIntervalHours(hours) },
                label = { Text("Every $label") },
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmailAutoSyncSettingsCard(
  emailConfig: EmailSyncConfig,
  trackedSenders: List<String>,
  isSyncing: Boolean,
  onToggleAutoSync: (Boolean) -> Unit,
  onSelectIntervalHours: (Long) -> Unit,
  onSyncNow: () -> Unit,
  onUpdateEmail: () -> Unit,
  onAddSenderFilter: (String) -> Unit,
  onRemoveSenderFilter: (String) -> Unit,
) {
  var newSenderText by remember { mutableStateOf("") }
  val intervals = listOf(2L to "2h", 6L to "6h", 12L to "12h", 24L to "24h")

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (emailConfig.isConfigured) BadgeBreakBg else BadgeActionBg,
          ) {
            Icon(
              imageVector = Icons.Default.Email,
              contentDescription = null,
              tint = if (emailConfig.isConfigured) BadgeBreakFg else BadgeActionFg,
              modifier = Modifier.padding(10.dp),
            )
          }
          Column {
            Text(
              text = "Email Auto-Sync (IMAP)",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = if (emailConfig.isConfigured) emailConfig.emailAddress else "No email account selected",
              style = MaterialTheme.typography.bodySmall,
              color = if (emailConfig.isConfigured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = if (emailConfig.isConfigured && emailConfig.autoSyncEnabled) BadgeBreakBg else MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Text(
            text = when {
              !emailConfig.isConfigured -> "NOT SET"
              emailConfig.autoSyncEnabled -> "AUTO"
              else -> "MANUAL"
            },
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (emailConfig.isConfigured && emailConfig.autoSyncEnabled) BadgeBreakFg else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = emailConfig.lastSyncStatus,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Spacer(modifier = Modifier.height(12.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (emailConfig.isConfigured) {
          Button(
            onClick = onSyncNow,
            enabled = !isSyncing,
            modifier = Modifier.weight(1f),
          ) {
            if (isSyncing) {
              CircularProgressIndicator(
                modifier = Modifier.size(15.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            } else {
              Icon(
                imageVector = Icons.Default.Sync,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (isSyncing) "Syncing..." else "Sync Now")
          }
        }
        OutlinedButton(
          onClick = onUpdateEmail,
          enabled = !isSyncing,
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Default.Edit,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (emailConfig.isConfigured) "Update Email" else "Select Email")
        }
      }

      if (emailConfig.isConfigured) {
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
        Spacer(modifier = Modifier.height(10.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
              text = "Background Auto-Sync",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = "Checks ${emailConfig.provider.displayName} every ${emailConfig.syncIntervalHours} hr(s) and parses locally with On-Device AI.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = emailConfig.autoSyncEnabled,
            onCheckedChange = onToggleAutoSync,
          )
        }

        if (emailConfig.autoSyncEnabled) {
          Spacer(modifier = Modifier.height(8.dp))
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            intervals.forEach { (hours, label) ->
              FilterChip(
                selected = emailConfig.syncIntervalHours == hours,
                onClick = { onSelectIntervalHours(hours) },
                label = { Text("Every $label") },
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
      Spacer(modifier = Modifier.height(10.dp))

      Text(
        text = "Monitored School Senders",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
      )
      Spacer(modifier = Modifier.height(6.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        trackedSenders.forEach { sender ->
          InputChip(
            selected = false,
            onClick = { onRemoveSenderFilter(sender) },
            label = { Text(sender, style = MaterialTheme.typography.labelSmall) },
            trailingIcon = {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove $sender",
                modifier = Modifier.size(14.dp),
              )
            },
          )
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = newSenderText,
          onValueChange = { newSenderText = it },
          label = { Text("Add school domain or teacher email") },
          placeholder = { Text("e.g., school.org") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        IconButton(
          onClick = {
            if (newSenderText.isNotBlank()) {
              onAddSenderFilter(newSenderText)
              newSenderText = ""
            }
          },
        ) {
          Icon(
            imageVector = Icons.Default.Add,
            contentDescription = "Add sender",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}

@Composable
private fun OnDeviceAiSettingsCard(
  aiState: OnDeviceAiState,
  preferGeminiNano: Boolean,
  onTogglePreferGeminiNano: (Boolean) -> Unit,
  onRefreshStatus: () -> Unit,
  onDownloadModel: () -> Unit,
) {
  val (pillBg, pillFg, pillLabel) = when (aiState.status) {
    OnDeviceAiStatus.READY -> Triple(BadgeBreakBg, BadgeBreakFg, "Gemini Nano")
    OnDeviceAiStatus.DOWNLOADABLE -> Triple(BadgeActionBg, BadgeActionFg, "Downloadable")
    OnDeviceAiStatus.DOWNLOADING -> Triple(BadgeProjectBg, BadgeProjectFg, "Downloading")
    OnDeviceAiStatus.CHECKING -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "Checking")
    OnDeviceAiStatus.LOCAL_FALLBACK -> Triple(BadgeProjectBg, BadgeProjectFg, "Local Engine")
  }

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = BadgeProjectBg,
          ) {
            Icon(
              imageVector = Icons.Default.Memory,
              contentDescription = null,
              tint = BadgeProjectFg,
              modifier = Modifier.padding(10.dp),
            )
          }
          Column {
            Text(
              text = "On-Device AI",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "100% local • No Cloud API or API keys",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = pillBg,
        ) {
          Text(
            text = pillLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = pillFg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = aiState.detail,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Spacer(modifier = Modifier.height(12.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
      Spacer(modifier = Modifier.height(12.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
          Text(
            text = "Use On-Device Gemini Nano",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "Runs via Android AICore to parse school notes and generate daily study briefs privately on-device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = preferGeminiNano,
          onCheckedChange = onTogglePreferGeminiNano,
        )
      }

      Spacer(modifier = Modifier.height(12.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (aiState.status == OnDeviceAiStatus.DOWNLOADABLE) {
          Button(
            onClick = onDownloadModel,
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = Icons.Default.Download,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Download Model")
          }
        }
        OutlinedButton(
          onClick = onRefreshStatus,
          enabled = aiState.status != OnDeviceAiStatus.DOWNLOADING,
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Check AI Status")
        }
      }
    }
  }
}

@Composable
private fun NotificationsSettingsCard(
  notifSettings: NotificationSettings,
  permissionDenied: Boolean,
  onToggleReminders: (Boolean) -> Unit,
  onToggleSkipSchoolOnHolidays: (Boolean) -> Unit,
  onOpenSystemSettings: () -> Unit,
  onSendTestNotification: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (notifSettings.classRemindersEnabled) {
              BadgeBreakBg
            } else {
              MaterialTheme.colorScheme.surfaceVariant
            },
          ) {
            Icon(
              imageVector = if (notifSettings.classRemindersEnabled) {
                Icons.Default.NotificationsActive
              } else {
                Icons.Default.NotificationsOff
              },
              contentDescription = null,
              tint = if (notifSettings.classRemindersEnabled) {
                BadgeBreakFg
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
              modifier = Modifier.padding(10.dp),
            )
          }
          Column {
            Text(
              text = "Notifications",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Push alerts 1 hour before every class",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(10.dp),
          color = if (notifSettings.classRemindersEnabled) BadgeBreakBg else MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Text(
            text = if (notifSettings.classRemindersEnabled) "ON" else "OFF",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (notifSettings.classRemindersEnabled) BadgeBreakFg else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
      Spacer(modifier = Modifier.height(12.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
          Text(
            text = "Class Reminders (1 hr before)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "Send a push notification 1 hour before each scheduled school, RSM, music, or activity class.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = notifSettings.classRemindersEnabled,
          onCheckedChange = onToggleReminders,
        )
      }

      Spacer(modifier = Modifier.height(12.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
      Spacer(modifier = Modifier.height(12.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
          Text(
            text = "Skip school alerts on LCPS holidays",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (notifSettings.classRemindersEnabled) {
              MaterialTheme.colorScheme.onSurface
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
          )
          Text(
            text = "Automatically pauses regular elementary school notifications on Loudoun County holidays, breaks, and teacher workdays.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = notifSettings.skipSchoolClassesOnLcpsHolidays,
          enabled = notifSettings.classRemindersEnabled,
          onCheckedChange = onToggleSkipSchoolOnHolidays,
        )
      }

      if (permissionDenied) {
        Spacer(modifier = Modifier.height(12.dp))
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = BadgeActionBg,
          border = BorderStroke(1.dp, BadgeActionFg.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Text(
              text = "Android notification permission is turned off.",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = BadgeActionFg,
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(onClick = onOpenSystemSettings) {
              Text("Open Android Notification Settings")
            }
          }
        }
      }

      if (notifSettings.classRemindersEnabled) {
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
          onClick = onSendTestNotification,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(
            imageVector = Icons.Default.NotificationsActive,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Send Test Class Notification")
        }
      }
    }
  }
}

@Composable
private fun UpcomingReminderCard(
  reminder: ScheduledClassReminder,
  kid: KidProfile?,
  triggerDateFmt: DateTimeFormatter,
) {
  val kidColor = Color(kid?.accentColorHex ?: 0xFF2563EB)
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Default.Schedule,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(15.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = "Alert: ${reminder.triggerDateTime.format(triggerDateFmt)}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = kidColor.copy(alpha = 0.14f),
        ) {
          Text(
            text = "${reminder.kidEmoji} ${reminder.kidName}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = kidColor,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = reminder.weeklyClass.title,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = "Class starts at ${DateFormatters.formatTime24To12(reminder.weeklyClass.startTime)} • ${reminder.weeklyClass.teacherOrLocation}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun EmptyRemindersBanner() {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
  ) {
    Text(
      text = "No recurring weekly classes found yet. Add classes in the Classes tab to schedule 1-hour-before alerts.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(14.dp),
    )
  }
}

@Composable
private fun SchoolCalendarOverviewCard(
  uiState: KidPlanUiState,
  onAddKid: () -> Unit,
  onEditKid: (KidProfile) -> Unit,
  onDeleteKid: (String) -> Unit,
  onLoadSampleData: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Text(
        text = "School Calendar & Students",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
      )
      Spacer(modifier = Modifier.height(10.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Default.CalendarMonth,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = LcpsCalendar.DISTRICT_NAME,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "Active calendars: ${LcpsCalendar.availableSchoolYears().joinToString(" & ")}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Default.School,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = "Students (${uiState.db.kids.size})",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
          )
        }
        OutlinedButton(onClick = onAddKid) {
          Icon(
            imageVector = Icons.Default.Add,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text("Add Kid")
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
      if (uiState.db.kids.isEmpty()) {
        Text(
          text = "No students added yet. Tap Add Kid to set up your children, schools, and teacher emails.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
          onClick = onLoadSampleData,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Load Sample Demo Schedule")
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          uiState.db.kids.forEach { kid ->
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${kid.avatarEmoji} ${kid.name}${kid.grade.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                  )
                  val details = listOf(kid.school, kid.homeroomTeacher, kid.teacherEmail)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                  if (details.isNotBlank()) {
                    Text(
                      text = details,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                IconButton(
                  onClick = { onEditKid(kid) },
                  modifier = Modifier.size(34.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit ${kid.name}",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                }
                IconButton(
                  onClick = { onDeleteKid(kid.id) },
                  modifier = Modifier.size(34.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete ${kid.name}",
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
}
